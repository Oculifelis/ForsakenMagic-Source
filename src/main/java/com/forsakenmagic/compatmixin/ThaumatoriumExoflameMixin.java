package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.ExoflameHeated;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.BlockEntityThaumatorium;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Thaumatorium: a paid-up Botania Exoflame in range counts as the heat source two blocks below it. */
@Mixin(value = BlockEntityThaumatorium.class, remap = false)
public abstract class ThaumatoriumExoflameMixin implements ExoflameHeated {
    @Unique
    private long forsakenmagic$exoflameUntil;

    @Override
    public long forsakenmagic$exoflameUntil() {
        return forsakenmagic$exoflameUntil;
    }

    @Override
    public void forsakenmagic$setExoflameUntil(long gameTime) {
        forsakenmagic$exoflameUntil = gameTime;
    }

    @ModifyExpressionValue(method = "refresh", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"), require = 0)
    private boolean forsakenmagic$exoflameHeat(boolean heatBelow) {
        return heatBelow || ExoflameHeated.remaining((BlockEntity) (Object) this) > 0;
    }
}
