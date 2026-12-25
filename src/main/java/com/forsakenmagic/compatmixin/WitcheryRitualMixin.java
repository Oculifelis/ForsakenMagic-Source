package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.WitcheryRituals;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rituals tell essentia crystals apart by aspect and take an old vice shard as its crystal (compat.WitcheryRituals). */
@Mixin(targets = "dev.sterner.witchery.content.block.ritual.GoldenChalkBlockEntity", remap = false)
public abstract class WitcheryRitualMixin {
    private static final String SAME_ITEM = "Lnet/minecraft/world/item/ItemStack;isSameItem("
            + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z";

    @WrapOperation(method = {"tryConsumeFromItemEntity", "tryConsumeFromGrassper", "itemsMatchRecipe", "findBestMatchingRecipe"},
            at = @At(value = "INVOKE", target = SAME_ITEM), require = 0)
    private boolean forsakenmagic$crystalOrShard(ItemStack a, ItemStack b, Operation<Boolean> original) {
        return WitcheryRituals.fits(a, b, original.call(a, b));
    }

    /** Two different crystals must not merge into one stack while the ritual holds them. */
    @WrapOperation(method = "addItemToInventory", at = @At(value = "INVOKE", target = SAME_ITEM), require = 0)
    private boolean forsakenmagic$keepApart(ItemStack a, ItemStack b, Operation<Boolean> original) {
        return original.call(a, b) && WitcheryRituals.sameCrystal(a, b);
    }
}
