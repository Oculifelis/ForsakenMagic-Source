package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import velrondevs.botania.api.block_entity.GeneratingFlowerBlockEntity;
import velrondevs.botania.api.block_entity.RadiusDescriptor;

/**
 * FM SubTileTainthistle: every 80 ticks it eats the flux ({@code #forsakenmagic:tainthistle_fuel}) within 4 blocks and
 * burns it, making 3 mana every 2 ticks while it burns, up to 4000 ticks banked. Thaumaturge flux has no depth, so
 * each block is worth a flat {@code tainthistle.burn_per_block} ticks (FM: 20 per level of depth). It ignores redstone,
 * as in FM. The quiet drinking sound is left out.
 */
public final class TainthistleBlockEntity extends GeneratingFlowerBlockEntity {
    public static final TagKey<Block> FUEL = TagKey.create(Registries.BLOCK, ForsakenMagic.id("tainthistle_fuel"));
    private static final String TAG_BURN_TIME = "burnTime";
    private int burnTime;
    private int ticks;

    public TainthistleBlockEntity(BlockPos pos, BlockState state) {
        super(BotaniaContent.TAINTHISTLE_BE.get(), pos, state);
    }

    @Override
    public void tickFlower() {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            return;
        }
        super.tickFlower();
        ticks++;
        if (level == null || level.isClientSide()) {
            return;
        }
        if (ticks % (int) FMTuning.get("tainthistle.interval_ticks") == 0) {
            int range = (int) FMTuning.get("tainthistle.range");
            int max = (int) FMTuning.get("tainthistle.max_burn");
            int per = (int) FMTuning.get("tainthistle.burn_per_block");
            BlockPos centre = getEffectivePos();
            boolean ate = false;
            for (BlockPos p : BlockPos.betweenClosed(centre.offset(-range, -range, -range), centre.offset(range, range, range))) {
                if (level.getBlockState(p).is(FUEL)) {
                    level.removeBlock(p, false);
                    burnTime = Math.min(burnTime + per, max);
                    ate = true;
                }
            }
            if (ate) {
                setChanged();
            }
        }
        if (burnTime > 0) {
            if (ticks % 2 == 0) {
                addMana((int) FMTuning.get("tainthistle.mana_per_2_ticks"));
            }
            burnTime--;
        }
    }

    @Override
    public int getMaxMana() {
        return (int) FMTuning.get("tainthistle.max_mana");
    }

    @Override
    public int getColor() {
        return 0x4D00FF;
    }

    @Override
    public RadiusDescriptor getRadius() {
        return RadiusDescriptor.Rectangle.square(getEffectivePos(), (int) FMTuning.get("tainthistle.range"));
    }

    @Override
    public void writeToPacketNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToPacketNBT(tag, registries);
        tag.putInt(TAG_BURN_TIME, burnTime);
    }

    @Override
    public void readFromPacketNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromPacketNBT(tag, registries);
        burnTime = tag.getInt(TAG_BURN_TIME);
    }
}
