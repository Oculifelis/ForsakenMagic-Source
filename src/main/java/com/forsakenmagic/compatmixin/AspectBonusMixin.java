package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.AspectBonus;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Thaumaturge adds EquipmentAspects.bonusFor to every aspect list it works out from recipes. FM's aspect_bonus data map
 * rides on the same call, so vice aspects are added to the derived list and never replace it.
 */
@Mixin(targets = "com.leclowndu93150.thaumaturge.content.aspect.EquipmentAspects", remap = false)
public abstract class AspectBonusMixin {
    @Inject(method = "bonusFor", at = @At("RETURN"), cancellable = true, require = 0)
    private static void forsakenmagic$viceBonus(Item item, HolderLookup.Provider registries, CallbackInfoReturnable<AspectList> cir) {
        AspectList out = AspectBonus.apply(item, cir.getReturnValue());
        if (out != cir.getReturnValue()) {
            cir.setReturnValue(out);
        }
    }
}
