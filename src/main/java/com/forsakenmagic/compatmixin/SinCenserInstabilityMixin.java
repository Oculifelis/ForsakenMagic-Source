package com.forsakenmagic.compatmixin;

import com.forsakenmagic.block.SinCenser;
import com.leclowndu93150.thaumaturge.content.infusion.InstabilityEvents;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;

/** Sin Censer: Sloth may let an instability event fizzle; a burning censer makes its flux heavier. */
@Mixin(value = InstabilityEvents.class, remap = false)
public abstract class SinCenserInstabilityMixin {
    @WrapMethod(method = "trigger(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Ljava/util/List;F)V", require = 0)
    private static void forsakenmagic$sinCenser(ServerLevel level, BlockPos matrixPos, List<BlockPos> pedestals, float stability,
                                                Operation<Void> original) {
        SinCenser.instability(level, matrixPos, () -> original.call(level, matrixPos, pedestals, stability));
    }
}
