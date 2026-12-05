package com.forsakenmagic.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * FM ItemRidingCrop. A smack makes a mount ({@code #forsakenmagic:crop_mounts}: horses, pigs and the like) gallop with Speed
 * VI for ten seconds; a player or golem gets Speed, Haste and Strength II instead. Used while riding, it whips the mount
 * for half a heart and the same gallop.
 */
public class RidingCropItem extends SwordItem {
    public static final TagKey<EntityType<?>> MOUNTS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("forsakenmagic",
            "crop_mounts"));

    public RidingCropItem(Properties props) {
        super(FMMaterials.CROP, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (target.getType().builtInRegistryHolder().is(MOUNTS)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 5), attacker);
        } else if (target instanceof Player || target instanceof AbstractGolem) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1), attacker);
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!(player.getVehicle() instanceof LivingEntity mount) || !mount.getType().builtInRegistryHolder().is(MOUNTS)) {
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
        if (!level.isClientSide()) {
            player.getItemInHand(hand).hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            mount.hurt(level.damageSources().generic(), 1.0F);
            mount.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 5), player);
        }
        player.swing(hand);
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }
}
