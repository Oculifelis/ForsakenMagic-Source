package com.forsakenmagic.wand;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The wildwood core (new, 0.10.0): a druid's core that feeds on Roots herbs, each herb to the primal it belongs to.
 * Every {@code <key>.interval_ticks}, each primal under {@code <key>.fill} of capacity eats one item from
 * {@code #forsakenmagic:core_fuel/<key>/<primal>} (verdant sprig for terra, infernal bulb for ignis, berries for aqua,
 * bark for aer, dragon's eye for ordo, nightshade for perditio) and gains {@code <key>.vis_per_item} vis.
 * Creative players use nothing up.
 */
public final class HerbCore implements IWandRodOnUpdate {
    private final String key;

    public HerbCore(String key) {
        this.key = key;
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get(key + ".interval_ticks") != 0) {
            return;
        }
        int ceiling = (int) (WandVisHelper.capacityOf(wand) * FMTuning.get(key + ".fill"));
        int gain = (int) FMTuning.get(key + ".vis_per_item");
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int room = ceiling - WandVisHelper.storedIn(wand, primal);
            if (room <= 0) {
                continue;
            }
            TagKey<Item> herbs = TagKey.create(Registries.ITEM,
                    ForsakenMagic.id("core_fuel/" + key + "/" + primal.identifier().getPath()));
            if (player.getAbilities().instabuild || FuelCore.takeOne(player, herbs)) {
                WandVisHelper.topUpCentivis(wand, primal, Math.min(gain * 100, room), true);
            }
        }
    }
}
