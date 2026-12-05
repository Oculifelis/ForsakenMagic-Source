package com.forsakenmagic.wand;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.compat.BotaniaCompat;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * FM YandereWandUpdate (livingwood and dreamwood cores, dreamwood staff): every interval, while the wand sits in the
 * hotbar or offhand, each primal short of full gains one vis, paid with Botania mana from the holder's mana items.
 * Manasteel and elementium caps lower the price. Without Botania the core never refills. Creative players pay nothing.
 *
 * <p>Fixed from the original: it charged 8 mana per centivis of deficit (6 with manasteel or elementium caps), so an
 * empty wand paid 800 for one vis and a nearly full one paid 8. The price is now flat per vis gained.
 */
public final class LivingwoodCore implements IWandRodOnUpdate {
    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("livingwood_core.interval_ticks") != 0) {
            return;
        }
        if (!BloodCore.inHotbar(wand, player)) {
            return;
        }
        WandCap cap = WandVisHelper.getParts(wand).cap();
        boolean cheap = cap == FMRegistry.CAP_MANASTEEL.get() || cap == FMRegistry.CAP_ELEMENTIUM.get();
        int mana = (int) FMTuning.get(cheap ? "livingwood_core.cheap_mana_per_vis" : "livingwood_core.mana_per_vis");
        int max = WandVisHelper.getMaxVis(wand);
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.getVis(wand, primal) >= max) {
                continue;
            }
            if (!player.getAbilities().instabuild && !BotaniaCompat.drain(wand, player, mana)) {
                return;
            }
            WandVisHelper.addVis(wand, primal, 1, true);
        }
    }
}
