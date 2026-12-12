package com.forsakenmagic.event;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.forsakenmagic.wand.PartRules;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.forsakenmagic.compat.MalumCompat;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Compat wand parts whose effect depends on where and how they are used (new, 0.10.0).
 *
 * <p>Situational caps: Thaumaturge caps have fixed cost multipliers, so these caps are plain (every cost as gold caps)
 * and, while the wand is in hand and their condition holds, add a transient modifier to Thaumaturge's vis discount
 * attribute, the one goggles and the Vis Exhaust effects use. Utherium is cheaper underground, voidic crystal over the
 * void, zanite the emptier the wand (zanite tools in the Aether work better the more worn they are), arsonist metal
 * while burning or in the Nether, lunatic crystal under the night sky (most at full moon), shadow crystal in the dark.
 *
 * <p>Phase 9 caps (0.11.0): cincinnasite in bright light, terminite the lower your health, thallasium in water or rain,
 * luminous crystal with Luck, sunstone by day under open sky, sinwoven (Thaumaturgic Tinkerer) with warp.
 *
 * <p>Cores fed by events rather than by ticking: the golden beech core takes a share of the experience its holder gains,
 * the jellyshroom core turns falls into vis and softens them, the dreadwood core feeds on undead kills and the nebulous
 * core on teleports. Each works from anywhere in the hotbar or the off hand.
 */
public final class WandBonusEvents {
    private static final ResourceLocation CAP_BONUS = ForsakenMagic.id("cap_bonus");

    private WandBonusEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onTick);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onXp);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onFall);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onKill);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onTeleport);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onSpellDamage);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0) {
            return;
        }
        AttributeInstance discount = player.getAttribute(TTAttributes.VIS_DISCOUNT);
        if (discount == null) {
            return;
        }
        ItemStack wand = player.getMainHandItem().getItem() instanceof ItemWand ? player.getMainHandItem()
                : player.getOffhandItem().getItem() instanceof ItemWand ? player.getOffhandItem() : ItemStack.EMPTY;
        if (MalumCompat.loaded()) {
            boolean soulCap = !wand.isEmpty() && WandVisHelper.getParts(wand).cap() == FMRegistry.CAP_SOUL_STAINED_STEEL.get();
            MalumCompat.capacityBonus(player, soulCap ? FMTuning.get("soul_stained_steel_cap.ward_capacity") : 0);
        }
        double bonus = wand.isEmpty() ? 0 : bonus(player, wand);
        if (bonus > 0) {
            discount.addOrUpdateTransientModifier(new AttributeModifier(CAP_BONUS, bonus, AttributeModifier.Operation.ADD_VALUE));
        } else if (discount.hasModifier(CAP_BONUS)) {
            discount.removeModifier(CAP_BONUS);
        }
    }

    /** The extra vis discount, in percent, this wand's caps give right now. */
    private static double bonus(Player player, ItemStack wand) {
        WandCap cap = WandVisHelper.getParts(wand).cap();
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        if (cap == FMRegistry.CAP_UTHERIUM.get()) {
            boolean underground = inMod(level, "undergarden") || pos.getY() < level.getSeaLevel() && !level.canSeeSky(pos);
            return underground ? FMTuning.get("utherium_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_VOIDIC.get()) {
            return inMod(level, "voidscape") || overVoid(level, pos) ? FMTuning.get("voidic_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_ZANITE.get()) {
            int max = WandVisHelper.getMaxVis(wand);
            if (max <= 0) {
                return 0;
            }
            var aspects = PartRules.cap(cap).chargeAspects();
            if (aspects.isEmpty()) return 0;
            double held = 0;
            for (ResourceKey<IAspect> primal : aspects) {
                held += Math.min(max, WandVisHelper.getVis(wand, primal));
            }
            return FMTuning.get("zanite_cap.max_discount") * (1 - held / ((double) max * aspects.size()));
        }
        if (cap == FMRegistry.CAP_ARSONIST.get()) {
            boolean burning = player.isOnFire() || player.isInLava() || level.dimension() == Level.NETHER;
            return burning ? FMTuning.get("arsonist_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_LUNATIC.get()) {
            if (!(level instanceof ServerLevel server) || !level.isNight() || !level.canSeeSky(pos)) {
                return 0;
            }
            return FMTuning.get("lunatic_cap.discount") + FMTuning.get("lunatic_cap.full_moon_bonus") * server.getMoonBrightness();
        }
        if (cap == FMRegistry.CAP_CINCINNASITE.get()) {
            return level.getMaxLocalRawBrightness(pos) >= FMTuning.get("cincinnasite_cap.min_light")
                    ? FMTuning.get("cincinnasite_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_TERMINITE.get()) {
            return FMTuning.get("terminite_cap.max_discount") * (1 - player.getHealth() / player.getMaxHealth());
        }
        if (cap == FMRegistry.CAP_TITANITE.get()) {
            return FMTuning.get("titanite_cap.max_discount") * com.forsakenmagic.compat.VoidscapeCompat.paranoia(player)
                    / com.forsakenmagic.compat.VoidscapeCompat.MAX_METER;
        }
        if (cap == FMRegistry.CAP_THALLASIUM.get()) {
            return player.isInWaterOrRain() ? FMTuning.get("thallasium_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_SINWOVEN.get()) {
            return Math.min(FMTuning.get("sinwoven_cap.max_discount"),
                    WarpHelper.getActualWarp(player) * FMTuning.get("sinwoven_cap.per_warp"));
        }
        if (cap == FMRegistry.CAP_LUMINOUS.get()) {
            return Math.min(FMTuning.get("luminous_cap.max_discount"),
                    Math.max(0, player.getAttributeValue(Attributes.LUCK)) * FMTuning.get("luminous_cap.per_luck"));
        }
        if (cap == FMRegistry.CAP_SUNSTONE.get()) {
            return level.isDay() && level.canSeeSky(pos) ? FMTuning.get("sunstone_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_SHADOW.get()) {
            return level.getMaxLocalRawBrightness(pos) <= FMTuning.get("shadow_cap.max_light") ? FMTuning.get("shadow_cap.discount") : 0;
        }
        return 0;
    }

    private static boolean inMod(Level level, String modid) {
        return level.dimension().location().getNamespace().equals(modid);
    }

    /** Near the bottom of the world, or with nothing at all between the player and it. */
    private static boolean overVoid(Level level, BlockPos pos) {
        int bottom = level.getMinBuildHeight();
        if (pos.getY() < bottom + FMTuning.get("voidic_cap.bottom_margin")) {
            return true;
        }
        BlockPos.MutableBlockPos at = pos.mutable();
        for (int y = pos.getY() - 1; y >= bottom; y--) {
            if (!level.getBlockState(at.setY(y)).isAir()) {
                return false;
            }
        }
        return true;
    }

    /** Golden beech: part of every experience gain goes into the lowest primals of a golden beech wand in the hotbar. */
    private static void onXp(PlayerXpEvent.XpChange event) {
        Player player = event.getEntity();
        int amount = event.getAmount();
        if (amount <= 0 || player.level().isClientSide()) {
            return;
        }
        ItemStack wand = goldenBeechWand(player);
        if (wand.isEmpty()) {
            return;
        }
        double share = amount * FMTuning.get("golden_beech_core.xp_share");
        int taken = (int) share + (player.getRandom().nextDouble() < share - (int) share ? 1 : 0);
        int visPerXp = (int) FMTuning.get("golden_beech_core.vis_per_xp");
        if (taken <= 0 || visPerXp <= 0) {
            return;
        }
        int max = WandVisHelper.getMaxVis(wand);
        int given = 0;
        for (int i = 0; i < taken * visPerXp; i++) {
            ResourceKey<IAspect> lowest = null;
            for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
                if (lowest == null || WandVisHelper.getVis(wand, primal) < WandVisHelper.getVis(wand, lowest)) {
                    lowest = primal;
                }
            }
            if (lowest == null || WandVisHelper.getVis(wand, lowest) >= max) {
                break;
            }
            WandVisHelper.addVis(wand, lowest, 1, true);
            given++;
        }
        if (given > 0) {
            int spent = Math.min(taken, (given + visPerXp - 1) / visPerXp);
            event.setAmount(amount - spent);
        }
    }

    private static ItemStack goldenBeechWand(Player player) {
        return wandWith(player, FMRegistry.ROD_GOLDEN_BEECH.get());
    }

    /** A wand with this rod in the off hand or the hotbar. */
    private static ItemStack wandWith(Player player, WandRod rod) {
        Inventory inventory = player.getInventory();
        for (int slot = -1; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = slot < 0 ? player.getOffhandItem() : inventory.getItem(slot);
            if (stack.getItem() instanceof ItemWand && WandVisHelper.getParts(stack).rod() == rod) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Up to {@code amount} vis to every primal, never past capacity. */
    private static void fillAll(ItemStack wand, int amount) {
        int max = WandVisHelper.getMaxVis(wand);
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int room = max - WandVisHelper.getVis(wand, primal);
            if (room > 0 && amount > 0) {
                WandVisHelper.addRealVis(wand, primal, Math.min(amount * 100, room), true);
            }
        }
    }

    /** Jellyshroom: a fall is softened and turned into vis. */
    private static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide() || event.getDistance() < 3) {
            return;
        }
        ItemStack wand = wandWith(player, FMRegistry.ROD_JELLYSHROOM.get());
        if (wand.isEmpty()) {
            return;
        }
        event.setDamageMultiplier(event.getDamageMultiplier() * (float) (1 - FMTuning.get("jellyshroom_core.cushion")));
        fillAll(wand, (int) Math.min(FMTuning.get("jellyshroom_core.max_vis"),
                event.getDistance() / FMTuning.get("jellyshroom_core.blocks_per_vis")));
    }

    /** Dreadwood: every undead its holder kills feeds it. */
    private static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player) || player.level().isClientSide()
                || !event.getEntity().getType().is(EntityTypeTags.UNDEAD)) {
            return;
        }
        ItemStack wand = wandWith(player, FMRegistry.ROD_DREADWOOD.get());
        if (!wand.isEmpty()) {
            fillAll(wand, (int) FMTuning.get("dreadwood_core.vis_per_kill"));
        }
    }

    /** Nebulous: every teleport feeds it, by distance (commands do not count). */
    private static void onTeleport(EntityTeleportEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()
                || event instanceof EntityTeleportEvent.TeleportCommand || event instanceof EntityTeleportEvent.SpreadPlayersCommand) {
            return;
        }
        ItemStack wand = wandWith(player, FMRegistry.ROD_NEBULOUS.get());
        if (!wand.isEmpty()) {
            fillAll(wand, (int) Math.min(FMTuning.get("nebulous_core.max_vis"),
                    event.getPrev().distanceTo(event.getTarget()) / FMTuning.get("nebulous_core.blocks_per_vis")));
        }
    }
    /** A creature a spell from a capped wand was just aimed at; the cap's element lands only if that spell hurts it. */
    private record SpellMark(LivingEntity caster, LivingEntity victim, PartRules.HitEffect effect) {
    }

    private static final ThreadLocal<SpellMark> SPELL_MARK = new ThreadLocal<>();

    /** When each caster last gained soul ward from a soul-stained cap. */
    private static final Map<LivingEntity, Long> SOUL_WARD_TIMES = new WeakHashMap<>();

    /** Elemental caps: note each creature a spell from the wand is about to touch, never the caster or its allies. */
    private static SpellMark mark(CastContext ctx, SpellTarget target) {
        LivingEntity caster = ctx.caster();
        if (caster == null || !(target.entity().orElse(null) instanceof LivingEntity victim) || victim == caster
                || ctx.isAlly(victim) || victim.isAlliedTo(caster)
                || victim instanceof OwnableEntity pet && pet.getOwner() == caster) {
            return null;
        }
        ItemStack wand = caster.getMainHandItem().getItem() instanceof ItemWand ? caster.getMainHandItem()
                : caster.getOffhandItem().getItem() instanceof ItemWand ? caster.getOffhandItem() : ItemStack.EMPTY;
        if (wand.isEmpty()) {
            return null;
        }
        PartRules.Cap rules = PartRules.cap(WandVisHelper.getParts(wand).cap());
        if (rules != null && rules.hitEffect().isPresent()) {
            return new SpellMark(caster, victim, rules.hitEffect().get());
        }
        return null;
    }

    public static void applySpellEffect(CastContext ctx, SpellTarget target, Runnable apply) {
        SpellMark previous = SPELL_MARK.get();
        SPELL_MARK.set(mark(ctx, target));
        try {
            apply.run();
        } finally {
            if (previous == null) {
                SPELL_MARK.remove();
            } else {
                SPELL_MARK.set(previous);
            }
        }
    }

    /** The marked spell did damage: burn, freeze or shock the creature once, or ward the caster. Heals and buffs never get here. */
    private static void onSpellDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getNewDamage() <= 0) {
            return;
        }
        SpellMark mark = SPELL_MARK.get();
        if (mark == null || mark.victim() != victim || event.getSource().getEntity() != mark.caster()) {
            return;
        }
        SPELL_MARK.remove();
        LivingEntity caster = mark.caster();
        PartRules.HitEffect effect = mark.effect();
        float factor = effect.factorIn(level);
        int ticks = Math.round(effect.duration() * factor);
        float strength = effect.strength() * factor;
        switch (effect.type()) {
            case FIRE -> {
                victim.setRemainingFireTicks(Math.max(victim.getRemainingFireTicks(), ticks));
                extraHit(level, victim, level.damageSources().source(DamageTypes.ON_FIRE, caster), strength);
                level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
            }
            case ICE -> {
                if (victim.canFreeze()) {
                    victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + 2 * ticks));
                }
                int level0 = Math.max(0, Math.round(strength) - 1);
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, level0), caster);
                level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY(0.5), victim.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
            }
            case SOUL -> {
                long now = level.getGameTime();
                Long last = SOUL_WARD_TIMES.get(caster);
                if (last == null || now - last >= ticks) {
                    SOUL_WARD_TIMES.put(caster, now);
                    MalumCompat.ward(caster, strength);
                    level.sendParticles(ParticleTypes.SOUL, victim.getX(), victim.getY(0.5), victim.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
                }
                return;
            }
            case LIGHTNING -> {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 3), caster);
                extraHit(level, victim, level.damageSources().source(DamageTypes.LIGHTNING_BOLT, caster), strength);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY(0.5), victim.getZ(), 20, 0.3, 0.5, 0.3, 0.2);
            }
            case VOID -> {
                extraHit(level, victim, com.forsakenmagic.compat.VoidscapeCompat.voidicSource(level, caster), strength);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, victim.getX(), victim.getY(0.5), victim.getZ(), 16, 0.3, 0.5, 0.3, 0.05);
            }
        }
        effect.mobEffect().flatMap(BuiltInRegistries.MOB_EFFECT::getHolder)
                .ifPresent(extra -> victim.addEffect(new MobEffectInstance(extra, ticks), caster));
    }

    /** A small extra hit right after the spell's own, past the hurt cooldown it just started. */
    private static void extraHit(ServerLevel level, LivingEntity victim, net.minecraft.world.damagesource.DamageSource source,
                                 float amount) {
        if (amount > 0 && victim.isAlive()) {
            victim.invulnerableTime = 0;
            victim.hurt(source, amount);
        }
    }
}
