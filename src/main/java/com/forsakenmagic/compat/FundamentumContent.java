package com.forsakenmagic.compat;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.fundamentum.spear.Spears;
import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.WhipHit;
import com.fundamentum.whip.WhipHooks;
import com.fundamentum.whip.Whips;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Forsaken Magic's Fundamentum weapons. The Diabolist Fork is a spear and the Reaper of Sins a scythe through tags and
 * data; the Riding Crop is a short, stiff whip registered here, with FM ItemRidingCrop's buffs on what it lands on.
 * 1.21.1 has no vanilla spear draw, so sneak + use throws the fork at full strength.
 */
public final class FundamentumContent {
    /** Mounts the crop spurs on: horses, pigs and the like. */
    public static final TagKey<EntityType<?>> MOUNTS = TagKey.create(Registries.ENTITY_TYPE, ForsakenMagic.id("crop_mounts"));

    private FundamentumContent() {}

    public static void init(IEventBus modBus) {
        Whips.register(ForsakenMagic.id("riding_crop"), WhipDefinition.builder(ForsakenMagic.id("riding_crop"))
            // a riding crop: a short shaft that barely bends, light, with a little leather keeper at the end
            .tuning(t -> t.length(0.9).segments(5).stiffness(0.95).guide(0.96).gravity(2).arc(80).tilt(15)
                .windupTicks(2).strokeTicks(3).recoverTicks(4).cooldownTicks(8)
                .damage(2).rootDamage(0.6).tipFraction(0.3).tipCritMultiplier(1.25).crackSpeed(40)
                .sweep(false).maxTargets(1).knockback(0.15))
            .color(0xFF3A2416).tipColor(0xFF1C110A)
            .width(0.05F, 0.035F)
            .idle(0)
            .hipCoil(false)
            // the cord leaves the held model at the top of the collar
            .handleEnd(6.87F, 9.13F)
            .hooks(new WhipHooks() {
                @Override
                public void landed(WhipHit hit, boolean hurt) {
                    LivingEntity target = hit.living();
                    if (target != null) {
                        spur(target, hit.player);
                        if (hurt && !(target instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
                            com.forsakenmagic.event.FMEvents.lustCrystal(target, "lust.crop_chance");
                        }
                    }
                }
            })
            .build());
        demonicWhips();
        NeoForge.EVENT_BUS.addListener(FundamentumContent::onRightClick);
    }

    /**
     * The three demonic whips (0.18), a step above the crop: longer, a little harder, each leaving a mark on what it lands
     * on. Their numbers are also in data/forsakenmagic/fundamentum/whips, which packs can change.
     */
    private static void demonicWhips() {
        // barbed tail: a flexible tail with a bone collar; its barbs wither what they catch
        Whips.register(ForsakenMagic.id("barbed_tail"), WhipDefinition.builder(ForsakenMagic.id("barbed_tail"))
            .tuning(t -> t.length(2.6).segments(10).stiffness(0.55).gravity(4).arc(100).tilt(20)
                .windupTicks(3).strokeTicks(4).recoverTicks(5).cooldownTicks(12)
                .damage(3).rootDamage(0.4).tipFraction(0.3).tipCritMultiplier(1.5).crackSpeed(32)
                .sweep(false).maxTargets(1).knockback(0.25))
            .color(0xFF4A1A22).tipColor(0xFFD8CCB0)
            .width(0.06F, 0.03F)
            .hooks(mark(t -> t.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0))))
            .build());
        // spine lash: a jointed bone spine with a talon tip; long and stiff, it hobbles what it strikes
        Whips.register(ForsakenMagic.id("spine_lash"), WhipDefinition.builder(ForsakenMagic.id("spine_lash"))
            .tuning(t -> t.length(3.2).segments(12).stiffness(0.75).gravity(4).arc(90).tilt(15)
                .windupTicks(3).strokeTicks(4).recoverTicks(6).cooldownTicks(14)
                .damage(3).rootDamage(0.5).tipFraction(0.25).tipCritMultiplier(1.4).crackSpeed(36)
                .sweep(true).maxTargets(2).knockback(0.3))
            .color(0xFFCFC3A4).tipColor(0xFF2A1E1A)
            .width(0.07F, 0.035F)
            .hooks(mark(t -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0))))
            .build());
        // ember scourge: three short ember-barbed tails; they set what they catch alight
        Whips.register(ForsakenMagic.id("ember_scourge"), WhipDefinition.builder(ForsakenMagic.id("ember_scourge"))
            .tuning(t -> t.length(2.2).segments(8).stiffness(0.5).gravity(4).arc(95).tilt(20)
                .windupTicks(3).strokeTicks(4).recoverTicks(5).cooldownTicks(14)
                .damage(2).rootDamage(0.4).tipFraction(0.3).tipCritMultiplier(1.25).crackSpeed(32)
                .strands(3).strandSpread(10).sweep(true).maxTargets(3).knockback(0.2))
            .color(0xFF3A1410).tipColor(0xFFFF7A1C)
            .width(0.045F, 0.025F)
            .hooks(mark(t -> t.igniteForSeconds(3)))
            .build());
    }

    /** Whip hooks that run {@code effect} on every creature a swing lands on and hurts. */
    private static WhipHooks mark(java.util.function.Consumer<LivingEntity> effect) {
        return new WhipHooks() {
            @Override
            public void landed(WhipHit hit, boolean hurt) {
                LivingEntity target = hit.living();
                if (hurt && target != null) {
                    effect.accept(target);
                }
            }
        };
    }

    /** FM ItemRidingCrop's smack: a mount gallops with Speed VI; a player or golem gets Speed, Haste and Strength II. */
    static void spur(LivingEntity target, LivingEntity by) {
        if (target.getType().builtInRegistryHolder().is(MOUNTS)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 5), by);
        } else if (target instanceof Player || target instanceof AbstractGolem) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1), by);
            target.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1), by);
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1), by);
        }
    }

    private static void onRightClick(PlayerInteractEvent.RightClickItem e) {
        Player player = e.getEntity();
        ItemStack stack = e.getItemStack();
        if (stack.is(FMRegistry.RIDING_CROP.get())) {
            cropMount(e, player, stack);
        } else if (player.isShiftKeyDown() && stack.is(FMRegistry.DIABOLIST_FORK.get())) {
            Spears.SpearThrow def = Spears.throwOf(stack);
            if (def == null) {
                return;
            }
            if (!player.level().isClientSide()) {
                Spears.throwSpear(player, stack, def, def.chargeTicks());
            }
            player.swing(e.getHand());
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide()));
        }
    }

    /** Using the crop while riding a crop mount whips it for half a heart and the same gallop (the whip spares its rider's mount). */
    private static void cropMount(PlayerInteractEvent.RightClickItem e, Player player, ItemStack stack) {
        if (!(player.getVehicle() instanceof LivingEntity mount) || !mount.getType().builtInRegistryHolder().is(MOUNTS)) {
            return;
        }
        if (!player.level().isClientSide()) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(e.getHand()));
            mount.hurt(player.level().damageSources().generic(), 1.0F);
            mount.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 5), player);
        }
        player.swing(e.getHand());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide()));
    }
}
