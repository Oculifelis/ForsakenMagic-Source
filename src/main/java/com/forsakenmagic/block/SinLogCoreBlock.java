package com.forsakenmagic.block;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sin Log Core (new, 0.17, Twilight Forest compat): a dark core block that works without fuel. Every few seconds it
 * turns some of the chunk's vis into flux, adds spawns to Wrath Cages around it and gives the dark plants around it
 * extra growth ticks. Numbers live in tuning ({@code sin_log_core.*}); the plants are the block tag
 * {@code forsakenmagic:sin_log_core_growables}.
 */
public class SinLogCoreBlock extends Block {
    public static final TagKey<Block> GROWABLES = TagKey.create(Registries.BLOCK, ForsakenMagic.id("sin_log_core_growables"));

    public SinLogCoreBlock(Properties properties) {
        super(properties);
    }

    private static int interval() {
        return Math.max(20, (int) FMTuning.get("sin_log_core.interval_ticks"));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this)) {
            level.scheduleTick(pos, this, interval());
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, interval());
        int radius = Math.max(1, (int) FMTuning.get("sin_log_core.radius"));
        float drained = AuraHelper.drainVis(level, pos, (float) FMTuning.get("sin_log_core.vis_drain"), false);
        if (drained > 0) {
            AuraHelper.addFlux(level, pos, drained);
        }
        int spawns = (int) FMTuning.get("sin_log_core.cage_spawns");
        int max = (int) FMTuning.get("sin_log_core.cage_max_spawns");
        boolean fed = false;
        if (spawns > 0) {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))) {
                BlockEntity entity = level.getBlockEntity(at);
                if (entity instanceof WrathCageBlockEntity cage && cage.addSpawns(spawns, max)) {
                    fed = true;
                }
            }
        }
        int tries = (int) FMTuning.get("sin_log_core.growth_tries");
        for (int i = 0; i < tries; i++) {
            BlockPos at = pos.offset(random.nextInt(radius * 2 + 1) - radius, random.nextInt(radius * 2 + 1) - radius,
                    random.nextInt(radius * 2 + 1) - radius);
            BlockState plant = level.getBlockState(at);
            if (plant.is(GROWABLES) && plant.isRandomlyTicking()) {
                plant.randomTick(level, at, random);
                level.sendParticles(ParticleTypes.SMOKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.0);
            }
        }
        if (drained > 0 || fed) {
            level.sendParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.25, 0.05, 0.25, 0.01);
        }
    }
}
