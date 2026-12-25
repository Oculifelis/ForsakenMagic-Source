package com.forsakenmagic.mixin;

import com.forsakenmagic.client.RapierThrust;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the Rapier of the Strix pointing the same way while the arm thrusts. Players only. */
@Mixin(ItemInHandLayer.class)
public abstract class RapierBladeMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0, shift = At.Shift.AFTER))
    private void forsakenmagic$rapierBlade(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack pose,
            MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof Player) || !RapierThrust.is(stack) || entity.isUsingItem() || entity.getFallFlyingTicks() > 4
                || (arm == entity.getMainArm()) == (entity.swingingArm == InteractionHand.OFF_HAND)
                || !(((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> model) || model.swimAmount > 0.0F) {
            return;
        }
        RapierThrust.blade(pose, model.attackTime);
    }
}
