package com.forsakenmagic.compatmixin;

import com.forsakenmagic.block.SinCenser;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sin Censer: flux spilled by an instability event near a burning censer is heavier. */
@Mixin(value = AuraHelper.class, remap = false)
public abstract class SinCenserFluxMixin {
    @ModifyVariable(method = "polluteAura", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static float forsakenmagic$sinCenser(float amount) {
        return SinCenser.flux(amount);
    }
}
