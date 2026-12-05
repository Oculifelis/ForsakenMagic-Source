package com.forsakenmagic.wand;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The wither bone core (new, 0.11.0, NetherEx): tops up perditio like an elemental rod, and while its holder is withered
 * it drinks the Wither instead: every {@code wither_bone_core.interval_ticks} the effect ends and each primal gains
 * {@code wither_bone_core.vis_per_wither} vis.
 */
public final class WitherCore implements IWandRodOnUpdate {
    @Override
    public void onUpdate(ItemStack wand, Player player) {
        PartRules.passive(wand, player);
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("wither_bone_core.interval_ticks") != 0
                || !player.hasEffect(MobEffects.WITHER)) {
            return;
        }
        player.removeEffect(MobEffects.WITHER);
        int gain = (int) FMTuning.get("wither_bone_core.vis_per_wither");
        int max = WandVisHelper.capacityOf(wand);
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int room = max - WandVisHelper.storedIn(wand, primal);
            if (room > 0) {
                WandVisHelper.topUpCentivis(wand, primal, Math.min(gain * 100, room), true);
            }
        }
    }
}
