package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.forbiddenarcanus.DarkstonePedestals;
import com.leclowndu93150.thaumaturge.content.blockentity.AbstractSyncedBlockEntity;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Items on darkstone pedestals join the matrix's components, and the running matrix is known while it ticks. */
@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
public abstract class InfusionMatrixMixin {
    @Shadow
    private MatrixEnvironment environment(ServerLevel level) {
        throw new AssertionError();
    }

    @Inject(method = "stagedInput", at = @At("RETURN"), require = 0)
    private void forsakenmagic$darkstoneComponents(ServerLevel level, CallbackInfoReturnable<InfusionInput> cir) {
        if (!DarkstonePedestals.loaded()) {
            return;
        }
        InfusionInput input = cir.getReturnValue();
        for (BlockPos pos : this.environment(level).pedestals()) {
            ItemStack held = DarkstonePedestals.item(level, pos);
            if (!held.isEmpty()) {
                input.components().add(held.copyWithCount(1));
            }
        }
    }

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void forsakenmagic$tickStart(ServerLevel level, CallbackInfo ci) {
        DarkstonePedestals.setActiveMatrix((AbstractSyncedBlockEntity) (Object) this);
    }

    @Inject(method = "tickServer", at = @At("RETURN"), require = 0)
    private void forsakenmagic$tickEnd(ServerLevel level, CallbackInfo ci) {
        DarkstonePedestals.setActiveMatrix(null);
    }
}
