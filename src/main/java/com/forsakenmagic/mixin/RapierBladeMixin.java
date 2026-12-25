package com.forsakenmagic.mixin;

import com.forsakenmagic.client.RapierThrust;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the Rapier of the Strix pointing the same way while the arm thrusts. Players only. */
@Mixin(ItemInHandLayer.class)
public abstract class RapierBladeMixin {
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0, shift = At.Shift.AFTER))
    private void forsakenmagic$rapierBlade(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm,
            PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar && arm == state.attackArm && RapierThrust.is(stack) && !avatar.isUsingItem
                && avatar.swimAmount <= 0.0F && !avatar.isFallFlying) {
            RapierThrust.blade(pose, state.attackTime);
        }
    }
}
