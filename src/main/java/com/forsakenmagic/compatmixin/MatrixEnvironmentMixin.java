package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.forbiddenarcanus.DarkstonePedestals;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The matrix's pedestal scan also counts Forbidden & Arcanus darkstone pedestals. */
@Mixin(value = MatrixEnvironment.class, remap = false)
public abstract class MatrixEnvironmentMixin {
    @Inject(method = "isLoadedPedestal", at = @At("RETURN"), cancellable = true, require = 0)
    private static void forsakenmagic$darkstone(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && level.hasChunkAt(pos) && DarkstonePedestals.isPedestal(level.getBlockState(pos).getBlock())) {
            cir.setReturnValue(true);
        }
    }
}
