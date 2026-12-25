package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.forbiddenarcanus.DarkstonePedestals;
import com.leclowndu93150.thaumaturge.content.blockentity.AbstractSyncedBlockEntity;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The component pull: a component no Thaumaturge pedestal holds is looked for on darkstone pedestals, streams from there
 * with the usual effect, and is taken once the pull countdown ends.
 */
@Mixin(targets = "com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix$IngredientStage", remap = false)
public abstract class IngredientStageMixin {
    @Shadow
    private int countdown;

    @Inject(method = "findHolder", at = @At("RETURN"), cancellable = true, require = 0)
    private static void forsakenmagic$darkstoneHolder(ServerLevel level, List<BlockPos> pedestals, ItemStack wanted,
            CallbackInfoReturnable<BlockPos> cir) {
        if (cir.getReturnValue() != null || !DarkstonePedestals.loaded()) {
            return;
        }
        for (BlockPos pos : pedestals) {
            ItemStack held = DarkstonePedestals.item(level, pos);
            if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, wanted)) {
                cir.setReturnValue(pos);
                return;
            }
        }
    }

    @Inject(method = "pull", at = @At("RETURN"), require = 0)
    private void forsakenmagic$darkstonePull(CallbackInfo ci, @Local(argsOnly = true) BlockPos holder,
            @Local(argsOnly = true) List<ItemStack> ingredients, @Local(argsOnly = true) int index) {
        if (this.countdown > 0 || index >= ingredients.size()) {
            return;
        }
        AbstractSyncedBlockEntity matrix = DarkstonePedestals.activeMatrix();
        if (matrix == null || !(matrix.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (DarkstonePedestals.consume(level, holder, ingredients.get(index))) {
            ingredients.remove(index);
            matrix.setChangedAndSync();
        }
    }
}
