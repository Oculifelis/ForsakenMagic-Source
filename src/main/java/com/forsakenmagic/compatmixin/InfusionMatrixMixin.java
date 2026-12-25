package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.forbiddenarcanus.DarkstonePedestals;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionCraftJob;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionFx;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import javax.annotation.Nullable;

/**
 * Items on Forbidden & Arcanus darkstone pedestals count as infusion components: they are seen when a craft starts, pulled
 * with the usual stream and particles, and taken like items on Thaumaturge's own pedestals.
 */
@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
public abstract class InfusionMatrixMixin {
    @Shadow
    private @Nullable InfusionCraftJob job;
    @Shadow
    private float stability;
    @Shadow
    private int itemPullCountdown;
    @Shadow
    @Final
    private Map<BlockPos, Integer> clientSourceFX;
    @Unique
    private final List<Map.Entry<BlockPos, Integer>> forsakenmagic$aside = new ArrayList<>();

    @Shadow
    private void spawnPullFX(RandomSource rand, BlockPos loc, ItemStack stack) {
        throw new AssertionError();
    }

    /** Components and the catalyst check read pedestals through this one method. */
    @Inject(method = "pedestalItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void forsakenmagic$darkstoneItem(Level level, BlockPos pos, CallbackInfoReturnable<ItemStack> cir) {
        if (DarkstonePedestals.hasPedestal(level, pos)) {
            cir.setReturnValue(DarkstonePedestals.item(level, pos));
        }
    }

    /**
     * Thaumaturge's own pull cycle, run here when a darkstone pedestal is in reach so it can take from either kind. Same
     * order, timing and penalty for a missing component; without a darkstone pedestal the original runs untouched.
     */
    @Inject(method = "pullIngredientCycle", at = @At("HEAD"), cancellable = true, require = 0)
    private void forsakenmagic$pullWithDarkstone(ServerLevel level, MatrixEnvironment env, CallbackInfo ci) {
        InfusionCraftJob current = this.job;
        if (current == null || !DarkstonePedestals.loaded()) {
            return;
        }
        boolean any = false;
        for (BlockPos pos : env.pedestals()) {
            if (DarkstonePedestals.hasPedestal(level, pos)) {
                any = true;
                break;
            }
        }
        if (!any) {
            return;
        }
        ci.cancel();
        BlockEntityInfusionMatrix self = (BlockEntityInfusionMatrix) (Object) this;
        List<ItemStack> ingredients = current.ingredients();
        for (int a = 0; a < ingredients.size(); a++) {
            for (BlockPos pos : env.pedestals()) {
                BlockEntity be = level.getBlockEntity(pos);
                boolean darkstone = DarkstonePedestals.hasPedestal(level, pos);
                if (!darkstone && !(be instanceof BlockEntityPedestal)) {
                    continue;
                }
                ItemStack stack = darkstone ? DarkstonePedestals.item(level, pos) : ((BlockEntityPedestal) be).getItem();
                if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, ingredients.get(a))) {
                    continue;
                }
                if (this.itemPullCountdown == 0) {
                    this.itemPullCountdown = 5;
                    InfusionFx.itemStream(level, self.getBlockPos(), pos);
                } else if (--this.itemPullCountdown < 1) {
                    if (darkstone) {
                        if (!DarkstonePedestals.consume(level, pos, ingredients.get(a))) {
                            return;
                        }
                    } else {
                        ItemStack remainder = stack.getItem().hasCraftingRemainingItem(stack) ? stack.getItem().getCraftingRemainingItem(stack) : ItemStack.EMPTY;
                        ((BlockEntityPedestal) be).setItem(remainder == null ? ItemStack.EMPTY : remainder.copy());
                    }
                    ingredients.remove(a);
                    self.setChanged();
                }
                return;
            }
            RandomSource random = level.getRandom();
            if (random.nextInt(1 + a) == 0) {
                current.oweOneMore(random);
                this.stability -= 0.25F;
                self.syncToClient();
            }
        }
    }

    /**
     * Client: Thaumaturge drops a pull source whose block entity is not its own pedestal, so darkstone sources are drawn
     * here with its particles, set aside for its pass and put back after.
     */
    @Inject(method = "tickClientSourceFX", at = @At("HEAD"), require = 0)
    private void forsakenmagic$drawDarkstone(CallbackInfo ci) {
        this.forsakenmagic$aside.clear();
        Level level = ((BlockEntityInfusionMatrix) (Object) this).getLevel();
        if (level == null || this.clientSourceFX.isEmpty() || !DarkstonePedestals.loaded()) {
            return;
        }
        Iterator<Map.Entry<BlockPos, Integer>> it = this.clientSourceFX.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> entry = it.next();
            if (entry.getValue() <= 0 || !DarkstonePedestals.hasPedestal(level, entry.getKey())) {
                continue;
            }
            ItemStack held = DarkstonePedestals.item(level, entry.getKey());
            if (!held.isEmpty()) {
                this.spawnPullFX(level.getRandom(), entry.getKey(), held);
            }
            this.forsakenmagic$aside.add(Map.entry(entry.getKey(), entry.getValue() - 1));
            it.remove();
        }
    }

    @Inject(method = "tickClientSourceFX", at = @At("RETURN"), require = 0)
    private void forsakenmagic$restoreDarkstone(CallbackInfo ci) {
        for (Map.Entry<BlockPos, Integer> entry : this.forsakenmagic$aside) {
            if (entry.getValue() > 0) {
                this.clientSourceFX.put(entry.getKey(), entry.getValue());
            }
        }
        this.forsakenmagic$aside.clear();
    }
}
