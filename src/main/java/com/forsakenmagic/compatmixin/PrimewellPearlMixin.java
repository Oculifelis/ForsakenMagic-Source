package com.forsakenmagic.compatmixin;

import com.forsakenmagic.FMRegistry;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneShapelessCraftingRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forbidden Magic's Primewell recipe gave the primordial pearl back whole. Thaumaturge's pearl leaves itself behind one
 * charge lower, so the Primewell recipe hands back the pearl exactly as it went in.
 */
@Mixin(targets = "com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe", remap = false)
public abstract class PrimewellPearlMixin {
    @Inject(method = "getRemainingItems(Lcom/leclowndu93150/thaumaturge/api/recipe/IArcaneCraftingInput;)Lnet/minecraft/core/NonNullList;",
            at = @At("RETURN"), require = 0)
    private void forsakenmagic$keepPearl(IArcaneCraftingInput input, CallbackInfoReturnable<NonNullList<ItemStack>> cir) {
        if (!((Object) this instanceof ArcaneShapelessCraftingRecipe shapeless) || shapeless.result().create().getItem() != FMRegistry.PRIMEWELL.get()) {
            return;
        }
        var pearl = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("thaumaturge", "primordial_pearl"));
        NonNullList<ItemStack> left = cir.getReturnValue();
        for (int i = 0; i < input.size() && i < left.size(); i++) {
            ItemStack in = input.getItem(i);
            if (in.is(pearl)) {
                left.set(i, in.copyWithCount(1));
            }
        }
    }
}
