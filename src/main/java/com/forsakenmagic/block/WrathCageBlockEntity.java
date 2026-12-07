package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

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
            Identifier.fromNamespaceAndPath("thaumaturge", "desiderium"));
    private static final int BUCKET = 64;
    private static final int MIN_DELAY = 200;
    private static final int MAX_DELAY = 300;
    private static final int SPAWN_TRIES = 3;
    private static final int MAX_NEARBY = 6;
    private static final int RANGE = 4;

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

    private @Nullable Identifier mob;
    private boolean tainted;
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
        ItemStack old = mobCrystal();
        ResourceKey<IAspect> before = mobAspect();
        mob = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        this.tainted = tainted;
        if (!before.equals(mobAspect())) {
            special = 0;
        }
        setChanged();
        return old;
    }

    private ItemStack mobCrystal() {
        EntityType<?> type = type();
        return type == null ? ItemStack.EMPTY : MobCrystalItem.of(FMRegistry.MOB_CRYSTAL.get(), type, tainted);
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
        return Component.translatable("aspect." + key.identifier().getNamespace() + "." + key.identifier().getPath());
    }

    public Component status() {
        EntityType<?> type = type();
        Component name = type == null ? Component.translatable("message.forsakenmagic.wrath_cage.empty") : MobCrystalItem.mobName(type, tainted);
        return Component.translatable("message.forsakenmagic.wrath_cage.status", name, aspectName(modeAspect()), aspectName(mobAspect()),
                special, wrath, sloth);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WrathCageBlockEntity be) {
        ServerLevel server = (ServerLevel) level;
        EntityType<?> type = be.type();
        if (type == null || (be.tainted && type.builtInRegistryHolder().getData(FMDataMaps.TAINTED_CAGE_ASPECT) == null)) {
            return;
        }
        int cost = cost();
        if (!level.hasNeighborSignal(pos)) {
            be.spawnerTick(server, pos, type, cost);
        }
        if (cost > 0 && level.getGameTime() % 5 == 0 && (be.special < BUCKET || be.wrath < BUCKET || be.sloth < BUCKET)) {
            be.draw(server, pos, cost);
        }
        if ((be.fuel > 0 || cost <= 0) && level.getGameTime() % 10 == 0) {
            RandomSource r = level.getRandom();
            server.sendParticles(new DustParticleOptions(0x870404, 1.0F), pos.getX() + r.nextDouble(), pos.getY() + r.nextDouble(),
                    pos.getZ() + r.nextDouble(), 2, 0.1, 0.1, 0.1, 0.0);
        }
    }

    /** FM drawEssentia: one unit a pull, the mob's own aspect first, ira only while that is short, desidia last. */
    private void draw(ServerLevel level, BlockPos pos, int cost) {
        if (special < BUCKET && pull(level, pos, mobAspect())) {
            special++;
        } else if (special < cost && pull(level, pos, IRA)) {
            wrath++;
        } else if (special < cost && wrath < cost && pull(level, pos, DESIDIA)) {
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
        for (int i = 0; i < SPAWN_TRIES && (fuel > 0 || cost <= 0); i++) {
            AABB around = new AABB(pos).inflate(RANGE * 2, 4, RANGE * 2);
            if (level.getEntities(type, around, e -> true).size() >= MAX_NEARBY) {
                delay(level);
                return;
            }
            double x = pos.getX() + (random.nextDouble() - random.nextDouble()) * RANGE + 0.5;
            double y = pos.getY() + random.nextInt(3) - 1;
            double z = pos.getZ() + (random.nextDouble() - random.nextDouble()) * RANGE + 0.5;
            AABB box = type.getSpawnAABB(x, y, z);
            if (!level.noCollision(box) || level.containsAnyLiquid(box)) {
                continue;
            }
            Entity entity = type.create(level, EntitySpawnReason.SPAWNER);
            if (entity == null) {
                delay(level);
                return;
            }
            entity.snapTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
            if (entity instanceof Mob spawned) {
                spawned.finalizeSpawn(level, level.getCurrentDifficultyAt(entity.blockPosition()), EntitySpawnReason.SPAWNER, null);
            }
            if (tainted && (!(entity instanceof Mob living)
                    || (!MobTraits.isTainted(living) && !MobTraits.add(living, TTMobTraits.TAINTED)))) {
                delay(level);
                return;
            }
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
    }

    private void refuel(boolean sloth) {
        setFuel((int) FMTuning.get("wrath_cage.spawns_per_fuel"), sloth);
    }

    /** The one place the fuel changes: spent fuel is never slothful. */
    private void setFuel(int spawns, boolean sloth) {
        fuel = Math.max(0, spawns);
        slothful = fuel > 0 && sloth;
        setChanged();
    }

    private void delay(Level level) {
        spawnDelay = MIN_DELAY + level.getRandom().nextInt(MAX_DELAY - MIN_DELAY) + (slothful ? 200 : 0);
        setChanged();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            ItemStack crystal = mobCrystal();
            if (!crystal.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), crystal);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.storeNullable("Mob", Identifier.CODEC, mob);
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
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        mob = in.read("Mob", Identifier.CODEC).orElse(null);
        tainted = in.getBooleanOr("Tainted", false);
        special = in.getIntOr("Special", 0);
        wrath = in.getIntOr("Wrath", 0);
        sloth = in.getIntOr("Sloth", 0);
        mode = Mode.of(in.getStringOr("Mode", ""));
        fuel = Math.max(0, in.getIntOr("Fuel", 0));
        slothful = fuel > 0 && in.getBooleanOr("Slothful", false);
        spawnDelay = in.getIntOr("Delay", 20);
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
}
