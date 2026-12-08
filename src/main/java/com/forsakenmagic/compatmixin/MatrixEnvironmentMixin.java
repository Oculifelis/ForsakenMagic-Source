package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.forbiddenarcanus.DarkstonePedestals;
import com.leclowndu93150.thaumaturge.content.infusion.BlockPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;

/** The matrix's pedestal scan also counts Forbidden & Arcanus darkstone pedestals. */
@Mixin(value = MatrixEnvironment.class, remap = false)
public abstract class MatrixEnvironmentMixin {
    @WrapOperation(method = "survey", constant = @Constant(classValue = BlockPedestal.class), require = 0)
    private static boolean forsakenmagic$darkstone(Object block, Operation<Boolean> original) {
        return original.call(block) || block instanceof Block b && DarkstonePedestals.isPedestal(b);
    }
}
