package com.forsakenmagic.mixin;

import com.forsakenmagic.client.RapierThrust;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The guard and the thrust of the Rapier of the Strix, once the vanilla pose (walk, crouch, swing) is set. Players only. */
@Mixin(HumanoidModel.class)
public abstract class RapierArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void forsakenmagic$rapierArm(HumanoidRenderState state, CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState) || state.isUsingItem || state.swimAmount > 0.0F || state.isFallFlying) {
            return;
        }
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (RapierThrust.is(state.getUseItemStackForArm(arm))) {
                RapierThrust.arm((HumanoidModel<?>) (Object) this, arm, arm == state.attackArm ? state.attackTime : 0.0F, state.ageInTicks);
            }
        }
    }
}
