package com.forsakenmagic.wand;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;

/** FM TaintedWandUpdate: while the holder stands in tainted land, every primal slowly refills to a tenth of capacity. */
public final class TaintedCore implements IWandRodOnUpdate {
    public static final TagKey<Biome> TAINTED = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("thaumaturge", "is_tainted"));

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("tainted_core.interval_ticks") != 0) {
            return;
        }
        if (!player.level().getBiome(player.blockPosition()).is(TAINTED)) {
            return;
        }
        int ceiling = (int) (WandVisHelper.getMaxVis(wand) * FMTuning.get("tainted_core.max_fill"));
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.getVis(wand, primal) < ceiling) {
                WandVisHelper.addVis(wand, primal, 1, true);
            }
        }
    }
}
