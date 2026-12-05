package com.forsakenmagic.wand;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The rubeus core (new, 0.11.0): rubeus grain splits light evenly, like a cut gem. Every
 * {@code rubeus_core.interval_ticks} it moves one vis from its fullest primal to its emptiest, and the emptiest gains one
 * more while it is under {@code rubeus_core.fill} of capacity.
 */
public final class BalanceCore implements IWandRodOnUpdate {
    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("rubeus_core.interval_ticks") != 0) {
            return;
        }
        balance(wand);
    }

    public static void balance(ItemStack wand) {
        ResourceKey<IAspect> low = null;
        ResourceKey<IAspect> high = null;
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int vis = WandVisHelper.getVis(wand, primal);
            if (low == null || vis < WandVisHelper.getVis(wand, low)) {
                low = primal;
            }
            if (high == null || vis > WandVisHelper.getVis(wand, high)) {
                high = primal;
            }
        }
        if (low == null) return;
        int lowVis = WandVisHelper.getVis(wand, low);
        int highVis = WandVisHelper.getVis(wand, high);
        if (highVis - lowVis >= 200) {
            WandVisHelper.addRealVis(wand, high, -100, true);
            WandVisHelper.addRealVis(wand, low, 100, true);
            lowVis += 100;
        }
        int ceiling = (int) (WandVisHelper.getMaxVis(wand) * FMTuning.get("rubeus_core.fill"));
        if (lowVis < ceiling) {
            WandVisHelper.addRealVis(wand, low, Math.min(100, ceiling - lowVis), true);
        }
    }
}
