package com.forsakenmagic.wand;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The smogstem core (new, 0.10.0): smogstem grows over the Undergarden's smog vents and breathes what comes up. Every
 * {@code smogstem_core.interval_ticks} it counts the smoke near its holder (blocks in {@code #forsakenmagic:smoke_sources}
 * within {@code smogstem_core.radius}, lit ones only where a block can be unlit: smog vents, campfires, furnaces, fire,
 * lava) and gives aer, ignis and perditio one vis per source, up to {@code smogstem_core.max_sources} and never past
 * {@code smogstem_core.fill} of capacity.
 */
public final class SmokeCore implements IWandRodOnUpdate {
    public static final TagKey<Block> SOURCES = TagKey.create(Registries.BLOCK, ForsakenMagic.id("smoke_sources"));

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        Level level = player.level();
        if (level.isClientSide() || player.tickCount % (int) FMTuning.get("smogstem_core.interval_ticks") != 0) {
            return;
        }
        // Skip the scan entirely while every smoke primal is already at its share.
        int ceiling = (int) (WandVisHelper.capacityOf(wand) * FMTuning.get("smogstem_core.fill"));
        var aspects = PartRules.rod(wand).aspects();
        boolean hungry = false;
        for (ResourceKey<IAspect> primal : aspects) {
            hungry |= WandVisHelper.storedIn(wand, primal) < ceiling;
        }
        if (!hungry) {
            return;
        }
        int r = (int) FMTuning.get("smogstem_core.radius");
        int limit = (int) FMTuning.get("smogstem_core.max_sources");
        BlockPos at = player.blockPosition();
        int sources = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(SOURCES) && (!state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT))
                    && ++sources >= limit) {
                break;
            }
        }
        if (sources == 0) {
            return;
        }
        for (ResourceKey<IAspect> primal : aspects) {
            int room = ceiling - WandVisHelper.storedIn(wand, primal);
            if (room > 0) {
                WandVisHelper.topUpCentivis(wand, primal, Math.min(sources * 100, room), true);
            }
        }
    }
}
