package com.forsakenmagic.wand;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.compat.ArsMagicaCompat;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * FM ManaWandUpdate (witchwood core and staff): every interval each primal short of full gains one vis, paid with the
 * holder's Ars Magica Legacy mana. Vinteum caps lower the price. Without Ars Magica Legacy the core never refills.
 *
 * <p>Fixed from the original: it charged 1.4 mana per centivis of deficit, so an empty wand paid 140 mana for one vis
 * and a nearly full one paid 1.4. The price is now flat per vis gained.
 */
public final class ManaCore implements IWandRodOnUpdate {
    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("witchwood_core.interval_ticks") != 0) {
            return;
        }
        boolean vinteum = WandVisHelper.partsOf(wand).cap() == FMRegistry.CAP_VINTEUM.get();
        double mana = FMTuning.get(vinteum ? "witchwood_core.vinteum_mana_per_vis" : "witchwood_core.mana_per_vis");
        int max = WandVisHelper.capacityOf(wand);
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.storedIn(wand, primal) >= max) {
                continue;
            }
            if (!player.getAbilities().instabuild && !ArsMagicaCompat.drain(player, mana)) {
                return;
            }
            WandVisHelper.topUp(wand, primal, 1, true);
        }
    }
}
