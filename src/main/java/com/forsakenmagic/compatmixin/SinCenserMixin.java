package com.forsakenmagic.compatmixin;

import com.forsakenmagic.block.SinCenser;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sin Censer: Wrath, Greed and Pride change the surveyed matrix environment. */
@Mixin(value = MatrixEnvironment.class, remap = false)
public abstract class SinCenserMixin {
    @Inject(method = "survey", at = @At("RETURN"), cancellable = true, require = 0)
    private static void forsakenmagic$sinCenser(Level level, BlockPos matrixPos, CallbackInfoReturnable<MatrixEnvironment> cir) {
        cir.setReturnValue(SinCenser.adjust(level, matrixPos, cir.getReturnValue()));
    }
}
