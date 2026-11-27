package com.forsakenmagic.mixin;

import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = WandRod.class, remap = false)
public interface RodAccess {
    @Mutable @Accessor("capacity")
    void forsakenmagic$setCapacity(int value);

    @Mutable @Accessor("craftCost")
    void forsakenmagic$setCraftCost(int value);
}
