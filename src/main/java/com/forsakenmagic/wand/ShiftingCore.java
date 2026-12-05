package com.forsakenmagic.wand;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Twilight Forest compat (new): the transformation core never settles on one element. Every
 * {@code <key>.interval_ticks} one primal, picked at random from those under {@code <key>.fill} of capacity, gains
 * {@code <key>.vis} vis.
 */
public final class ShiftingCore implements IWandRodOnUpdate {
    private final String key;

    public ShiftingCore(String key) {
        this.key = key;
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get(key + ".interval_ticks") != 0) {
            return;
        }
        int ceiling = (int) (WandVisHelper.capacityOf(wand) * FMTuning.get(key + ".fill"));
        List<ResourceKey<IAspect>> low = new ArrayList<>();
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.storedIn(wand, primal) < ceiling) {
                low.add(primal);
            }
        }
        if (!low.isEmpty()) {
            ResourceKey<IAspect> primal = low.get(player.getRandom().nextInt(low.size()));
            WandVisHelper.topUpCentivis(wand, primal,
                    Math.min((int) FMTuning.get(key + ".vis") * 100, ceiling - WandVisHelper.storedIn(wand, primal)), true);
        }
    }
}
