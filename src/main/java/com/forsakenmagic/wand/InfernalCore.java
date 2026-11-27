package com.forsakenmagic.wand;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * FM InfernalWandUpdate: in the Nether every primal but ignis refills to a tenth of capacity; ignis refills to a fifth
 * anywhere. While carried, the core also puts out fire on the holder and strips wither.
 */
public final class InfernalCore implements IWandRodOnUpdate {
    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide()) {
            return;
        }
        if (player.tickCount % (int) FMTuning.get("infernal_core.interval_ticks") == 0) {
            int max = WandVisHelper.capacityOf(wand);
            var rules = PartRules.rod(wand);
            var primary = rules.passive().map(PartRules.Passive::aspect).orElse(null);
            if (player.level().dimension() == Level.NETHER) {
                int ceiling = (int) (max * FMTuning.get("infernal_core.nether_fill"));
                for (ResourceKey<IAspect> primal : rules.aspects()) {
                    if (primal != primary && WandVisHelper.storedIn(wand, primal) < ceiling) {
                        WandVisHelper.topUp(wand, primal, 1, true);
                    }
                }
            }
            if (primary != null && WandVisHelper.storedIn(wand, primary) < (int) (max * FMTuning.get("infernal_core.ignis_fill"))) {
                WandVisHelper.topUp(wand, primary, 1, true);
            }
        }
        if (FMTuning.get("infernal_core.ward") > 0) {
            if (player.isOnFire()) {
                player.clearFire();
            }
            if (player.hasEffect(MobEffects.WITHER)) {
                player.removeEffect(MobEffects.WITHER);
            }
        }
    }
}
