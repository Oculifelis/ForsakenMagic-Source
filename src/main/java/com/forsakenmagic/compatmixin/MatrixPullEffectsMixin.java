package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.forbiddenarcanus.DarkstonePedestals;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client: the item drawn from a darkstone pedestal gets the same particle stream. Thaumaturge drops a source whose
 * block entity is not its own pedestal, so darkstone sources are drawn here, set aside for its pass and put back after.
 */
@Mixin(targets = "com.leclowndu93150.thaumaturge.content.infusion.MatrixPullEffects", remap = false)
public abstract class MatrixPullEffectsMixin {
    @Unique
    private static final List<Map.Entry<BlockPos, Integer>> forsakenmagic$aside = new ArrayList<>();

    @Shadow
    private static void spawn(Level level, BlockPos matrix, BlockPos pedestal, ItemStack stack) {
        throw new AssertionError();
    }

    @Inject(method = "tickSources", at = @At("HEAD"), require = 0)
    private static void forsakenmagic$drawDarkstone(Level level, BlockPos matrix, Map<BlockPos, Integer> sources, CallbackInfo ci) {
        forsakenmagic$aside.clear();
        if (sources.isEmpty() || !DarkstonePedestals.loaded()) {
            return;
        }
        Iterator<Map.Entry<BlockPos, Integer>> it = sources.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> entry = it.next();
            if (entry.getValue() <= 0 || !DarkstonePedestals.hasPedestal(level, entry.getKey())) {
                continue;
            }
            ItemStack held = DarkstonePedestals.item(level, entry.getKey());
            if (!held.isEmpty()) {
                spawn(level, matrix, entry.getKey(), held);
            }
            forsakenmagic$aside.add(Map.entry(entry.getKey(), entry.getValue() - 1));
            it.remove();
        }
    }

    @Inject(method = "tickSources", at = @At("TAIL"), require = 0)
    private static void forsakenmagic$restoreDarkstone(Level level, BlockPos matrix, Map<BlockPos, Integer> sources, CallbackInfo ci) {
        for (Map.Entry<BlockPos, Integer> entry : forsakenmagic$aside) {
            if (entry.getValue() > 0) {
                sources.put(entry.getKey(), entry.getValue());
            }
        }
        forsakenmagic$aside.clear();
    }
}
