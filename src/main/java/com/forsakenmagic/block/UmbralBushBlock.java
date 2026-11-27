package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * FM BlockRoseBush, the umbral bush: a two-tall black rose. On a random tick (3 in 10) or bone meal it takes a short random
 * walk from its root and plants an ink flower where the walk ends, if that spot is free and the flower can grow there.
 */
public class UmbralBushBlock extends DoublePlantBlock implements BonemealableBlock {
    public UmbralBushBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(10) <= 2) {
            spread(level, pos, random);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        spread(level, state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos, random);
    }

    /** FM spreadFlowers: eight hops of up to one block each way, stepping only onto free spots a flower could hold. */
    private static void spread(ServerLevel level, BlockPos root, RandomSource random) {
        BlockState flower = FMBlocks.INK_FLOWER.get().defaultBlockState();
        BlockPos at = root;
        BlockPos next = hop(at, random);
        for (int i = 0; i < 8; i++) {
            if (level.isEmptyBlock(next) && flower.canSurvive(level, next)) {
                at = next;
            }
            next = hop(at, random);
        }
        if (level.isEmptyBlock(next) && flower.canSurvive(level, next)) {
            level.setBlock(next, flower, Block.UPDATE_CLIENTS);
        }
    }

    private static BlockPos hop(BlockPos from, RandomSource random) {
        return from.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
    }
}
