package com.forsakenmagic.mixin;

import com.forsakenmagic.client.RapierThrust;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The guard and the thrust of the Rapier of the Strix, once the vanilla pose (walk, crouch, swing) is set. Players only. */
@Mixin(HumanoidModel.class)
public abstract class RapierArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void forsakenmagic$rapierArm(LivingEntity entity, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch,
            CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (!(entity instanceof Player) || entity.isUsingItem() || model.swimAmount > 0.0F || entity.getFallFlyingTicks() > 4) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            if (RapierThrust.is(entity.getItemInHand(hand))) {
                boolean off = hand == InteractionHand.OFF_HAND;
                HumanoidArm arm = off ? entity.getMainArm().getOpposite() : entity.getMainArm();
                RapierThrust.arm(model, arm, off == (entity.swingingArm == InteractionHand.OFF_HAND) ? model.attackTime : 0.0F, age);
            }
        }
    }
}
