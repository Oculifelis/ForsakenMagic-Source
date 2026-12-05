package com.forsakenmagic.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * FM ItemRidingCrop. A smack makes a mount ({@code #forsakenmagic:crop_mounts}: horses, pigs and the like) gallop with Speed
 * VI for ten seconds; a player or golem gets Speed, Haste and Strength II instead. Used while riding, it whips the mount
 * for half a heart and the same gallop.
 */
public class RidingCropItem extends Item {
    public static final TagKey<EntityType<?>> MOUNTS = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("forsakenmagic",
            "crop_mounts"));

    public RidingCropItem(Properties props) {
        super(props);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (target.getType().builtInRegistryHolder().is(MOUNTS)) {
            target.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 5), attacker);
        } else if (target instanceof Player || target instanceof AbstractGolem) {
            target.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.HASTE, 200, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 1), attacker);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player.getVehicle() instanceof LivingEntity mount) || !mount.getType().builtInRegistryHolder().is(MOUNTS)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            player.getItemInHand(hand).hurtAndBreak(1, player, hand.asEquipmentSlot());
            mount.hurtServer((net.minecraft.server.level.ServerLevel) level, level.damageSources().generic(), 1.0F);
            mount.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 5), player);
        }
        player.swing(hand);
        return InteractionResult.SUCCESS;
    }
}
