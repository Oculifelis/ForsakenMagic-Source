package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.FMComponents;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.NbtOps;
import com.leclowndu93150.thaumaturge.api.entity.trait.MobTraits;
import com.leclowndu93150.thaumaturge.registry.TTMobTraits;
import com.forsakenmagic.FMDataMaps;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.item.MobCrystalItem;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import javax.annotation.Nullable;

/**
 * FM TileEntityWrathCage + WrathSpawnerLogic: a spawner for the mob in its crystal, fuelled by essentia. Every
 * {@code wrath_cage.cost} essentia buys {@code wrath_cage.spawns_per_fuel} spawns. It takes the mob's own aspect first
 * (the {@code forsakenmagic:cage_aspect} data map), then ira, then desidia, which also slows it (200 more ticks a wait).
 * Each bucket holds up to 64. A redstone signal pauses it; the Diabolist Fork picks which essentia it asks tubes for.
 */
public class WrathCageBlockEntity extends BlockEntity {
    public static final ResourceKey<IAspect> IRA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("ira"));
    public static final ResourceKey<IAspect> DESIDIA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("desidia"));
    /** FM's aspect for a mob missing from the table (Aspect.GREED). */
    public static final ResourceKey<IAspect> FALLBACK = ResourceKey.create(IAspect.REGISTRY_KEY,
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "desiderium"));
    private static final int BUCKET = 64;
    // The spawner's own delay, spawn count, mob cap and range live in CageUpgrades.CAGE_DEFAULTS (200-300, 3, 6, 4);
    // Apothic Spawners upgrades change them per cage.

    /** Which essentia the Diabolist Fork has the cage ask tubes for. Saved by name. */
    public enum Mode {
        MOB, IRA, DESIDIA;

        String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        static Mode of(String id) {
            for (Mode m : values()) {
                if (m.id().equals(id)) {
                    return m;
                }
            }
            return MOB;
        }

        Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private @Nullable ResourceLocation mob;
    private boolean tainted;
    private ItemStack crystal = ItemStack.EMPTY;
    private int special;
    private int wrath;
    private int sloth;
    private Mode mode = Mode.MOB;
    /**
     * Spawns left on the fuel bought last, and whether that fuel was desidia (slower waits). {@code slothful} only
     * means something while {@code fuel > 0}: both change together in {@link #setFuel} and are saved together.
     */
    private int fuel;
    private boolean slothful;
    private int spawnDelay = 20;
    /** Apothic Spawners upgrades (new, 0.17), stat path to value; see {@link CageUpgrades}. */
    private final Map<String, Float> upgrades = new HashMap<>();
    /** A Bound Djinni gathers the drops of this cage's spawns (new, 0.17); see {@link CageDjinni}. Ends when the cage breaks. */
    private boolean djinni;
    private String djinniBinding = "";
    private final Sink sink = new Sink();

    public WrathCageBlockEntity(BlockPos pos, BlockState state) {
        super(FMBlocks.WRATH_CAGE_BE.get(), pos, state);
    }

    public IEssentiaTransport sink() {
        return sink;
    }

    private static int cost() {
        return (int) FMTuning.get("wrath_cage.cost");
    }

    public @Nullable EntityType<?> type() {
        return mob == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(mob).orElse(null);
    }

    /** The mob's fuel aspect: FM's spawnerMobs entry, or greed. */
    public ResourceKey<IAspect> mobAspect() {
        EntityType<?> type = type();
        ResourceKey<IAspect> key = type == null ? null : BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).getData(tainted ? FMDataMaps.TAINTED_CAGE_ASPECT : FMDataMaps.CAGE_ASPECT);
        return key == null ? FALLBACK : key;
    }

    /** Sets the cage's mob and returns the crystal of the one it had, or empty. FM empties the special bucket on a new aspect. */
    public ItemStack swapMob(EntityType<?> type) {
        return swapMob(type, false);
    }

    public ItemStack swapMob(EntityType<?> type, boolean tainted) {
        return swapMob(type, tainted, ItemStack.EMPTY);
    }

    public ItemStack swapMob(EntityType<?> type, boolean tainted, ItemStack stack) {
        ItemStack old = mobCrystal();
        ResourceKey<IAspect> before = mobAspect();
        if (mob != null && (type() != type || this.tainted != tainted)) {
            setFuel(0, false); // spawns were paid for with the old mob's price
        }
        mob = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        this.tainted = tainted;
        crystal = stack.copyWithCount(1);
        if (!before.equals(mobAspect())) {
            special = 0;
        }
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        return old;
    }

    ItemStack mobCrystal() {
        if (!crystal.isEmpty()) {
            return crystal.copy();
        }
        EntityType<?> type = type();
        return type == null ? ItemStack.EMPTY : MobCrystalItem.of(FMRegistry.MOB_CRYSTAL.get(), type, tainted);
    }

    public Map<String, Float> upgrades() {
        return java.util.Collections.unmodifiableMap(upgrades);
    }

    public void setUpgrades(Map<String, Float> next) {
        upgrades.clear();
        upgrades.putAll(next);
        setChanged();
    }

    public boolean djinni() {
        return djinni;
    }

    String djinniBinding() {
        if (djinni && djinniBinding.isEmpty()) {
            // Existing bound cages get an identity before they next mark a spawn.
            djinniBinding = java.util.UUID.randomUUID().toString();
            setChanged();
        }
        return djinniBinding;
    }

    /** False when a djinni already serves this cage. */
    public boolean bindDjinni() {
        if (djinni) {
            return false;
        }
        djinni = true;
        setChanged();
        return true;
    }

    public void cycleMode() {
        mode = mode.next();
        setChanged();
    }

    private ResourceKey<IAspect> modeAspect() {
        return switch (mode) {
            case IRA -> IRA;
            case DESIDIA -> DESIDIA;
            case MOB -> mobAspect();
        };
    }

    private int modeAmount() {
        return switch (mode) {
            case IRA -> wrath;
            case DESIDIA -> sloth;
            case MOB -> special;
        };
    }

    private static Component aspectName(ResourceKey<IAspect> key) {
        return Component.translatable("aspect." + key.location().getNamespace() + "." + key.location().getPath());
    }

    public Component status() {
        EntityType<?> type = type();
        Component name = type == null ? Component.translatable("message.forsakenmagic.wrath_cage.empty") : MobCrystalItem.mobName(type, tainted);
        Component line = Component.translatable("message.forsakenmagic.wrath_cage.status", name, aspectName(modeAspect()), aspectName(mobAspect()),
                special, wrath, sloth);
        return djinni ? Component.empty().append(line).append(Component.translatable("message.forsakenmagic.wrath_cage.djinni_line")) : line;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WrathCageBlockEntity be) {
        ServerLevel server = (ServerLevel) level;
        EntityType<?> type = be.type();
        if (type == null || (be.tainted && type.builtInRegistryHolder().getData(FMDataMaps.TAINTED_CAGE_ASPECT) == null)) {
            return;
        }
        int cost = cost();
        if (level.hasNeighborSignal(pos) == CageUpgrades.flag(be.upgrades, CageUpgrades.REDSTONE_CONTROL)) {
            be.spawnerTick(server, pos, type, cost);
        }
        if (cost > 0 && level.getGameTime() % 5 == 0 && (be.special < BUCKET || be.wrath < BUCKET || be.sloth < BUCKET)) {
            be.draw(server, pos, cost);
        }
        if ((be.fuel > 0 || cost <= 0) && level.getGameTime() % 10 == 0) {
            RandomSource r = level.getRandom();
            server.sendParticles(new DustParticleOptions(Vec3.fromRGB24(0x870404).toVector3f(), 1.0F), pos.getX() + r.nextDouble(), pos.getY() + r.nextDouble(),
                    pos.getZ() + r.nextDouble(), 2, 0.1, 0.1, 0.1, 0.0);
        }
        // A bound djinni shows as a slow curl of blue flame over the cage.
        if (be.djinni && level.getGameTime() % 20 == 0) {
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        }
    }

    /** FM drawEssentia: one unit a pull, the mob's own aspect first, ira only while that is short, desidia last. */
    private void draw(ServerLevel level, BlockPos pos, int cost) {
        if (special < BUCKET && pull(level, pos, mobAspect())) {
            special++;
        } else if (special < cost && wrath < BUCKET && pull(level, pos, IRA)) {
            wrath++;
        } else if (special < cost && wrath < cost && sloth < BUCKET && pull(level, pos, DESIDIA)) {
            sloth++;
        } else {
            return;
        }
        setChanged();
    }

    private static boolean pull(ServerLevel level, BlockPos pos, ResourceKey<IAspect> key) {
        Holder<IAspect> wanted = Aspects.resolve(level, key);
        if (wanted == null) {
            return false;
        }
        for (Direction d : Direction.values()) {
            Direction face = d.getOpposite();
            IEssentiaTransport source = level.getCapability(EssentiaCapabilities.TRANSPORT, pos.relative(d), face);
            if (source == null || source instanceof Sink || !source.canOutputTo(face) || source.getEssentiaAmount(face) <= 0) {
                continue;
            }
            Holder<IAspect> type = source.getEssentiaType(face);
            if (type != null && type.is(key) && source.takeEssentia(wanted, 1, face) > 0) {
                return true;
            }
        }
        return false;
    }

    private void spawnerTick(ServerLevel level, BlockPos pos, EntityType<?> type, int cost) {
        if (cost > 0 && fuel <= 0) {
            if (special >= cost) {
                special -= cost;
                refuel(false);
            } else if (wrath >= cost) {
                wrath -= cost;
                refuel(false);
            } else if (sloth >= cost) {
                sloth -= cost;
                refuel(true);
            }
        }
        if (spawnDelay == -1) {
            delay(level);
        }
        if (cost > 0 && fuel <= 0) {
            return;
        }
        if (spawnDelay > 0) {
            spawnDelay--;
            return;
        }
        RandomSource random = level.getRandom();
        int tries = Math.max(1, CageUpgrades.getInt(upgrades, CageUpgrades.SPAWN_COUNT));
        int range = Math.max(0, CageUpgrades.getInt(upgrades, CageUpgrades.SPAWN_RANGE));
        int maxNearby = Math.max(1, CageUpgrades.getInt(upgrades, CageUpgrades.MAX_NEARBY));
        for (int i = 0; i < tries && (fuel > 0 || cost <= 0); i++) {
            AABB around = new AABB(pos).inflate(range * 2, 4, range * 2);
            if (level.getEntities(type, around, e -> true).size() >= maxNearby) {
                delay(level);
                return;
            }
            double x = pos.getX() + (random.nextDouble() - random.nextDouble()) * range + 0.5;
            double y = pos.getY() + random.nextInt(3) - 1;
            double z = pos.getZ() + (random.nextDouble() - random.nextDouble()) * range + 0.5;
            AABB box = type.getSpawnAABB(x, y, z);
            if (!level.noCollision(box) || level.containsAnyLiquid(box)) {
                continue;
            }
            Entity entity = type.create(level);
            if (entity == null) {
                delay(level);
                return;
            }
            entity.moveTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
            if (entity instanceof Mob spawned) {
                spawned.finalizeSpawn(level, level.getCurrentDifficultyAt(entity.blockPosition()), MobSpawnType.SPAWNER, null);
            }
            if (tainted && (!(entity instanceof Mob living)
                    || (!MobTraits.isTainted(living) && !MobTraits.add(living, TTMobTraits.TAINTED)))) {
                delay(level);
                return;
            }
            CageUpgrades.applyToSpawn(upgrades, entity);
            CageDjinni.mark(level, pos, this, entity);
            if (!level.tryAddFreshEntityWithPassengers(entity)) {
                continue;
            }
            level.levelEvent(2004, pos, 0);
            level.gameEvent(entity, GameEvent.ENTITY_PLACE, entity.blockPosition());
            if (entity instanceof Mob spawned) {
                spawned.spawnAnim();
            }
            delay(level); // the wait after a spawn still follows the fuel that paid for it
            if (cost > 0) {
                setFuel(fuel - 1, slothful);
            }
        }
        if (spawnDelay <= 0) {
            delay(level);
        }
    }

    private void refuel(boolean sloth) {
        setFuel((int) FMTuning.get("wrath_cage.spawns_per_fuel"), sloth);
    }

    /**
     * Thaumaturgic Tinkerer soul aspects (new, 0.17): spawns on top of the fuel left, up to {@code max}. False when the
     * cage is already that full.
     */
    public boolean addSpawns(int spawns, int max) {
        if (spawns <= 0 || fuel >= max) {
            return false;
        }
        setFuel(Math.min(max, fuel + spawns), slothful);
        return true;
    }

    /** The one place the fuel changes: spent fuel is never slothful. */
    private void setFuel(int spawns, boolean sloth) {
        fuel = Math.max(0, spawns);
        slothful = fuel > 0 && sloth;
        setChanged();
    }

    private void delay(Level level) {
        int min = CageUpgrades.minDelay(upgrades);
        spawnDelay = min + level.getRandom().nextInt(CageUpgrades.maxDelay(upgrades) - min) + (slothful ? 200 : 0);
        if (totemBoosted(level)) {
            spawnDelay = (int) Math.round(spawnDelay * (1 - SinTotems.cageBoost()));
        }
        setChanged();
    }

    /**
     * A sin totem (Malum, 0.17) touching the cage shortens its waits when it matches the cage: wrath always, sloth while
     * the fuel is desidia, or the sin of the mob's own fuel aspect when that is a vice aspect.
     */
    private boolean totemBoosted(Level level) {
        return SinTotems.touching(level, worldPosition, SinCenser.WRATH)
                || (slothful && SinTotems.touching(level, worldPosition, SinCenser.SLOTH))
                || (type() != null && SinTotems.touching(level, worldPosition, SinTotems.sinOf(mobAspect())));
    }

    @Override
    protected void saveAdditional(CompoundTag out, HolderLookup.Provider registries) {
        super.saveAdditional(out, registries);
        if (mob != null) {
            out.putString("Mob", mob.toString());
        }
        if (tainted) {
            out.putBoolean("Tainted", true);
        }
        out.putInt("Special", special);
        out.putInt("Wrath", wrath);
        out.putInt("Sloth", sloth);
        out.putString("Mode", mode.id());
        if (fuel > 0) {
            out.putInt("Fuel", fuel);
            out.putBoolean("Slothful", slothful);
        }
        out.putInt("Delay", spawnDelay);
        if (!upgrades.isEmpty()) {
            CageUpgrades.CODEC.encodeStart(NbtOps.INSTANCE, upgrades).result().ifPresent(t -> out.put("Upgrades", t));
        }
        if (!crystal.isEmpty()) {
            out.put("Crystal", crystal.save(registries));
        }
        if (djinni) {
            out.putBoolean("Djinni", true);
            out.putString("DjinniBinding", djinniBinding);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag in, HolderLookup.Provider registries) {
        super.loadAdditional(in, registries);
        mob = in.contains("Mob", Tag.TAG_STRING) ? ResourceLocation.tryParse(in.getString("Mob")) : null;
        tainted = in.getBoolean("Tainted");
        special = in.getInt("Special");
        wrath = in.getInt("Wrath");
        sloth = in.getInt("Sloth");
        mode = Mode.of(in.getString("Mode"));
        fuel = Math.max(0, in.getInt("Fuel"));
        slothful = fuel > 0 && in.getBoolean("Slothful");
        spawnDelay = in.contains("Delay", Tag.TAG_INT) ? in.getInt("Delay") : 20;
        upgrades.clear();
        if (in.contains("Upgrades", Tag.TAG_COMPOUND)) {
            CageUpgrades.CODEC.parse(NbtOps.INSTANCE, in.get("Upgrades")).result().ifPresent(upgrades::putAll);
        }
        djinni = in.getBoolean("Djinni");
        djinniBinding = in.getString("DjinniBinding");
        crystal = ItemStack.parseOptional(registries, in.getCompound("Crystal"));
    }

    /** Upgrades ride on the dropped cage (loot table copy_components) and come back when it is placed. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!upgrades.isEmpty()) {
            components.set(FMComponents.CAGE_UPGRADES.get(), Map.copyOf(upgrades));
        }
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        Map<String, Float> held = components.get(FMComponents.CAGE_UPGRADES.get());
        if (held != null) {
            upgrades.clear();
            upgrades.putAll(held);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Upgrades");
    }

    /** What tubes see: an input-only end asking for the essentia the fork picked, while that bucket has room. */
    private final class Sink implements IEssentiaTransport {
        private int stored(Holder<IAspect> type) {
            if (type.is(mobAspect())) {
                return special;
            }
            return type.is(IRA) ? wrath : type.is(DESIDIA) ? sloth : BUCKET;
        }

        @Override
        public int addEssentia(Holder<IAspect> type, int count, Direction side) {
            return addEssentia(type, count, side, false);
        }

        @Override
        public int addEssentia(Holder<IAspect> type, int count, Direction side, boolean simulate) {
            if (cost() <= 0 || type() == null) {
                return 0;
            }
            int moved = Math.max(0, Math.min(count, BUCKET - stored(type)));
            if (!simulate && moved > 0) {
                if (type.is(mobAspect())) {
                    special += moved;
                } else if (type.is(IRA)) {
                    wrath += moved;
                } else {
                    sloth += moved;
                }
                setChanged();
            }
            return moved;
        }

        @Override
        public int takeEssentia(Holder<IAspect> type, int count, Direction side) {
            return 0;
        }

        @Override
        public @Nullable Holder<IAspect> getEssentiaType(@Nullable Direction side) {
            return null;
        }

        @Override
        public int getEssentiaAmount(@Nullable Direction side) {
            return 0;
        }

        @Override
        public void setSuction(@Nullable Holder<IAspect> type, int count) {
        }

        @Override
        public @Nullable Holder<IAspect> getSuctionType(@Nullable Direction side) {
            return level == null || cost() <= 0 || type() == null ? null : Aspects.resolve(level, modeAspect());
        }

        @Override
        public int getSuctionAmount(@Nullable Direction side) {
            return cost() > 0 && type() != null && modeAmount() < BUCKET ? 128 : 0;
        }

        @Override
        public int getMinimumSuction() {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canOutputTo(Direction side) {
            return false;
        }

        @Override
        public boolean canInputFrom(Direction side) {
            return true;
        }

        @Override
        public boolean isConnectable(Direction side) {
            return cost() > 0;
        }
    }

    /** Client only: the cage's mob, made once per type, for WrathCageRenderer to spin inside the cage. */
    private @Nullable Entity display;

    public @Nullable Entity displayEntity() {
        EntityType<?> type = type();
        if (type == null || level == null) {
            display = null;
            return null;
        }
        if (display == null || display.getType() != type) {
            display = type.create(level);
        }
        return display;
    }

    /** Clients learn only the cage's mob, so it can be drawn inside. Every other field keeps its default in the client's copy. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        if (mob != null) {
            tag.putString("Mob", mob.toString());
        }
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
