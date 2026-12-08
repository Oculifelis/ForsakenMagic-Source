package com.forsakenmagic.compatmixin;

import com.leclowndu93150.thaumaturge.content.essentia.advancedfurnace.BlockEntityAdvancedAlchemicalFurnace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Advanced Alchemical Furnace heat store and cycle cooldown, for the Botania Exoflame. */
@Mixin(value = BlockEntityAdvancedAlchemicalFurnace.class, remap = false)
public interface AdvancedFurnaceAccess {
    @Accessor("heat")
    void forsakenmagic$setHeat(int heat);

    @Accessor("cooldown")
    int forsakenmagic$cooldown();

    @Accessor("cooldown")
    void forsakenmagic$setCooldown(int cooldown);
}
