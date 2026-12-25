package com.forsakenmagic.compat;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.wand.FuelCore;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellEffectEvent;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Twilight Forest links (new, 0.17). Everything keys on Forsaken Magic's own parts and on tags, so no Twilight Forest
 * class is needed at compile time; the listeners only exist when Twilight Forest is loaded.
 * <ul>
 *   <li>Fiery caps: a creature a spell from the wand hit dies while burning, and the wand gets vis back.</li>
 *   <li>Knightmetal caps: spells hit armored creatures harder, more for more armor.</li>
 *   <li>Steeleaf caps: held in a forest biome ({@code forsakenmagic:steeleaf_forests}), the wand slowly fills with
 *   terra.</li>
 *   <li>Scepter cores (lifedrain, twilight, zombie): casts are free while the wand holds charges; an empty wand eats a
 *   fuel item ({@code #forsakenmagic:core_fuel/<core>}) for more.</li>
 *   <li>Twilight Ward: carried in a locked biome ({@code forsakenmagic:twilight_locked_biomes}), it pays ordo vis to
 *   clear the biome's curse effects ({@code forsakenmagic:twilight_ward_clears}), its fire, and acid rain damage
 *   ({@code forsakenmagic:twilight_ward_blocks}).</li>
 *   <li>Lich Ward (spell effect): Twilight Forest's own fortification shields, the ones the Scepter of Fortification
 *   gives, reached by name at run time ({@code twilightforest:fortification_shields}).</li>
 * </ul>
 */
public final class TwilightCompat {
    public static final String MODID = "twilightforest";

    public static final TagKey<Biome> STEELEAF_FORESTS = TagKey.create(Registries.BIOME, ForsakenMagic.id("steeleaf_forests"));
    public static final TagKey<Biome> LOCKED_BIOMES = TagKey.create(Registries.BIOME, ForsakenMagic.id("twilight_locked_biomes"));
    public static final TagKey<MobEffect> WARD_CLEARS = TagKey.create(Registries.MOB_EFFECT, ForsakenMagic.id("twilight_ward_clears"));
    public static final TagKey<DamageType> WARD_BLOCKS = TagKey.create(Registries.DAMAGE_TYPE, ForsakenMagic.id("twilight_ward_blocks"));

    private TwilightCompat() {
    }

    public static boolean loaded() {
        return FMCompat.enabled(MODID);
    }

    public static void register() {
        if (!loaded()) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(TwilightCompat::onSpellEffect);
        NeoForge.EVENT_BUS.addListener(TwilightCompat::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(TwilightCompat::onDeath);
        NeoForge.EVENT_BUS.addListener(TwilightCompat::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, TwilightCompat::onCast);
    }

    // ---- caps ----

    /** A creature a spell from a fiery- or knightmetal-capped wand just touched. */
    private record Mark(UUID caster, long tick, WandCap cap) {
    }

    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();

    private static ItemStack heldWand(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof ItemWand ? entity.getMainHandItem()
                : entity.getOffhandItem().getItem() instanceof ItemWand ? entity.getOffhandItem() : ItemStack.EMPTY;
    }

    private static void onSpellEffect(SpellEffectEvent event) {
        var ctx = event.context();
        LivingEntity caster = ctx.caster();
        if (caster == null || !(event.target().entity().orElse(null) instanceof LivingEntity victim) || victim == caster
                || ctx.isAlly(victim) || victim.isAlliedTo(caster)
                || victim instanceof OwnableEntity pet && pet.getOwner() == caster) {
            return;
        }
        ItemStack wand = heldWand(caster);
        if (wand.isEmpty()) {
            return;
        }
        WandCap cap = WandVisHelper.getParts(wand).cap();
        if (cap == FMRegistry.CAP_FIERY.get() || cap == FMRegistry.CAP_KNIGHTMETAL.get()) {
            MARKS.put(victim, new Mark(caster.getUUID(), ctx.level().getGameTime(), cap));
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        if (victim instanceof Player player && event.getSource().is(WARD_BLOCKS) && wardActive(player)
                && WandVisHelper.consumeVisFromHotbar(player, (float) FMTuning.get("twilight_ward.vis_cost"), TTAspects.ORDO, true)) {
            event.setCanceled(true);
            return;
        }
        Mark mark = MARKS.get(victim);
        if (mark == null || mark.cap() != FMRegistry.CAP_KNIGHTMETAL.get() || level.getGameTime() - mark.tick() > 1) {
            return;
        }
        var attacker = event.getSource().getEntity();
        if (attacker == null || !attacker.getUUID().equals(mark.caster())) {
            return;
        }
        double bonus = Math.min(FMTuning.get("knightmetal_cap.max_bonus"), victim.getArmorValue() * FMTuning.get("knightmetal_cap.per_armor"));
        if (bonus > 0) {
            event.setAmount((float) (event.getAmount() * (1 + bonus)));
        }
    }

    /** Fiery caps: a marked creature that dies burning gives the caster's wand vis back. */
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        Mark mark = MARKS.remove(victim);
        if (mark == null || mark.cap() != FMRegistry.CAP_FIERY.get() || !victim.isOnFire()
                || level.getGameTime() - mark.tick() > FMTuning.get("fiery_cap.window_ticks")
                || !(level.getEntity(mark.caster()) instanceof Player caster)) {
            return;
        }
        ItemStack wand = heldWand(caster);
        if (wand.isEmpty() || WandVisHelper.getParts(wand).cap() != FMRegistry.CAP_FIERY.get()) {
            return;
        }
        fillAll(wand, (int) FMTuning.get("fiery_cap.refund_vis"));
        level.sendParticles(ParticleTypes.FLAME, caster.getX(), caster.getY(0.6), caster.getZ(), 6, 0.3, 0.3, 0.3, 0.01);
    }

    /** Up to {@code amount} vis to every primal, never past capacity. */
    private static void fillAll(ItemStack wand, int amount) {
        int max = WandVisHelper.getMaxVis(wand);
        for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
            int room = max - WandVisHelper.getVis(wand, primal);
            if (room > 0 && amount > 0) {
                WandVisHelper.addRealVis(wand, primal, Math.min(amount * 100, room), true);
            }
        }
    }

    // ---- per-tick: steeleaf caps and the Twilight Ward ----

    private static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        int steeleaf = Math.max(1, (int) FMTuning.get("steeleaf_cap.interval_ticks"));
        if (player.tickCount % steeleaf == 0) {
            steeleaf(player, level);
        }
        int ward = Math.max(1, (int) FMTuning.get("twilight_ward.interval_ticks"));
        if (player.tickCount % ward == 0) {
            ward(player);
        }
    }

    private static void steeleaf(Player player, ServerLevel level) {
        if (!level.getBiome(player.blockPosition()).is(STEELEAF_FORESTS)) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int slot = -1; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack wand = slot < 0 ? player.getOffhandItem() : inventory.getItem(slot);
            if (!(wand.getItem() instanceof ItemWand) || WandVisHelper.getParts(wand).cap() != FMRegistry.CAP_STEELEAF.get()) {
                continue;
            }
            int ceiling = (int) (WandVisHelper.getMaxVis(wand) * FMTuning.get("steeleaf_cap.max_fill"));
            int room = ceiling - WandVisHelper.getVis(wand, TTAspects.TERRA);
            if (room > 0) {
                WandVisHelper.addRealVis(wand, TTAspects.TERRA, Math.min((int) (FMTuning.get("steeleaf_cap.vis_per_pulse") * 100), room), true);
            }
        }
    }

    /** The player carries a Twilight Ward inside one of Twilight Forest's locked biomes. */
    private static boolean wardActive(Player player) {
        Level level = player.level();
        return level.dimension().location().getNamespace().equals(MODID)
                && level.getBiome(player.blockPosition()).is(LOCKED_BIOMES)
                && player.getInventory().countItem(FMRegistry.TWILIGHT_WARD.get()) > 0;
    }

    private static void ward(Player player) {
        List<Holder<MobEffect>> curses = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            if (effect.getEffect().is(WARD_CLEARS)) {
                curses.add(effect.getEffect());
            }
        }
        boolean burning = player.isOnFire() && !player.isInLava();
        if (curses.isEmpty() && !burning || !wardActive(player)
                || !WandVisHelper.consumeVisFromHotbar(player, (float) FMTuning.get("twilight_ward.vis_cost"), TTAspects.ORDO, true)) {
            return;
        }
        for (Holder<MobEffect> curse : curses) {
            player.removeEffect(curse);
        }
        if (burning) {
            player.clearFire();
        }
    }

    // ---- scepter cores ----

    private static String scepterCore(WandRod rod) {
        if (rod == FMRegistry.ROD_LIFEDRAIN.get()) {
            return "lifedrain";
        }
        if (rod == FMRegistry.ROD_TWILIGHT.get()) {
            return "twilight";
        }
        if (rod == FMRegistry.ROD_ZOMBIE.get()) {
            return "zombie";
        }
        return null;
    }

    /** Whether the wand's scepter core will pay for a cast (see {@link #onCast}): a charge left, or fuel to refill it. Takes nothing. */
    public static boolean paysForCast(Player player, ItemStack wand) {
        if (!loaded() || wand.isEmpty() || heldWand(player) != wand) {
            return false;
        }
        String core = scepterCore(WandVisHelper.getParts(wand).rod());
        if (core == null) {
            return false;
        }
        int charges = wand.getOrDefault(FMComponents.SCEPTER_CHARGES.get(), (int) FMTuning.get("scepter_cores.charges"));
        return charges > 0 || (int) FMTuning.get("scepter_cores.charges_per_fuel") > 0
                && FuelCore.has(player, TagKey.create(Registries.ITEM, ForsakenMagic.id("core_fuel/" + core)));
    }

    /** A scepter core casts free while it holds charges, and eats one fuel item for more when it runs dry. */
    private static void onCast(SpellCastEvent.Pre event) {
        if (event.isCanceled() || !(event.caster() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        ItemStack wand = heldWand(player);
        if (wand.isEmpty()) {
            return;
        }
        String core = scepterCore(WandVisHelper.getParts(wand).rod());
        if (core == null) {
            return;
        }
        int charges = wand.getOrDefault(FMComponents.SCEPTER_CHARGES.get(), (int) FMTuning.get("scepter_cores.charges"));
        if (charges <= 0) {
            TagKey<Item> fuel = TagKey.create(Registries.ITEM, ForsakenMagic.id("core_fuel/" + core));
            if (!FuelCore.takeOne(player, fuel)) {
                return;
            }
            charges = (int) FMTuning.get("scepter_cores.charges_per_fuel");
            player.displayClientMessage(Component.translatable("message.forsakenmagic.scepter_core.refuelled", charges), true);
        }
        if (charges <= 0) {
            return;
        }
        event.setVisCost(0);
        wand.set(FMComponents.SCEPTER_CHARGES.get(), charges - 1);
    }

    // ---- fortification shields (Lich Ward) ----

    private static final ResourceLocation SHIELDS = ResourceLocation.fromNamespaceAndPath(MODID, "fortification_shields");
    private static boolean shieldsLooked;
    private static AttachmentType<?> shieldType;
    private static Method temporaryShieldsLeft;
    private static Method setShields;

    private static synchronized boolean lookUpShields() {
        if (shieldsLooked) {
            return shieldType != null;
        }
        shieldsLooked = true;
        if (!loaded()) {
            return false;
        }
        try {
            AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(SHIELDS);
            if (type == null) {
                return false;
            }
            Class<?> attachment = Class.forName("twilightforest.components.entity.FortificationShieldAttachment");
            temporaryShieldsLeft = attachment.getMethod("temporaryShieldsLeft");
            setShields = attachment.getMethod("setShields", LivingEntity.class, int.class, boolean.class);
            shieldType = type;
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ForsakenMagic.LOG.warn("Twilight Forest fortification shields not found, Lich Ward gives none", e);
            return false;
        }
    }

    /**
     * Raises the entity's temporary fortification shields to {@code amount}, the same shields the Scepter of Fortification
     * gives (Twilight Forest runs them down over time and breaks one per hit). Never lowers shields already there.
     * False when Twilight Forest's shields can't be reached.
     */
    public static boolean grantShields(LivingEntity entity, int amount) {
        if (amount <= 0 || !lookUpShields()) {
            return false;
        }
        try {
            Object data = entity.getData(shieldType);
            int now = ((Number) temporaryShieldsLeft.invoke(data)).intValue();
            if (now < amount) {
                setShields.invoke(data, entity, amount, true);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
