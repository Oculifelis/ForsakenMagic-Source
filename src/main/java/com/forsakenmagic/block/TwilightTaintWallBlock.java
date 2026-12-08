package com.forsakenmagic.block;

import com.forsakenmagic.data.FMTuning;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Twilight Taint Wall (Twilight Forest compat, new, 0.17): taint stone wired with carminite. A redstone signal makes it
 * vanish and pass the signal on to the walls touching it; a few seconds later it flickers and comes back, like Twilight
 * Forest's reappearing block. It waits while something stands in its space.
 */
public class TwilightTaintWallBlock extends Block {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty VANISHED = BooleanProperty.create("vanished");
    private static final VoxelShape CORE = box(6, 6, 6, 10, 10, 10);
    private static final int COLOR = 0xB04BD8;

    public TwilightTaintWallBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(VANISHED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, VANISHED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(VANISHED) ? CORE : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(VANISHED) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
                                   boolean movedByPiston) {
        if (!level.isClientSide() && level.hasNeighborSignal(pos)) {
            trigger(level, pos, state);
        }
    }

    /** Starts the vanish of a solid, resting wall. */
    static void trigger(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(ACTIVE) || state.getValue(VANISHED)) {
            return;
        }
        level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), ticks("twilight_taint_wall.chain_delay"));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean active = state.getValue(ACTIVE);
        if (!state.getValue(VANISHED)) {
            if (!active) {
                return;
            }
            // Solid and lit: vanish now and pass the signal on.
            level.setBlock(pos, state.setValue(VANISHED, true).setValue(ACTIVE, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.4F, 0.6F + random.nextFloat() * 0.2F);
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                BlockState other = level.getBlockState(next);
                if (other.getBlock() == this) {
                    trigger(level, next, other);
                }
            }
            int warn = ticks("twilight_taint_wall.warn_ticks");
            level.scheduleTick(pos, this, Math.max(1, ticks("twilight_taint_wall.vanish_ticks") - warn));
            return;
        }
        if (!active) {
            // Gone: light up as a warning before coming back.
            level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
            level.scheduleTick(pos, this, ticks("twilight_taint_wall.warn_ticks"));
            return;
        }
        if (!level.getEntitiesOfClass(Entity.class, new AABB(pos), Entity::isAlive).isEmpty()) {
            level.scheduleTick(pos, this, 10);
            return;
        }
        level.setBlock(pos, state.setValue(VANISHED, false).setValue(ACTIVE, false), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.4F, 0.6F + random.nextFloat() * 0.2F);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE) && random.nextInt(2) == 0) {
            level.addParticle(new DustParticleOptions(COLOR, 1.0F), pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }

    private static int ticks(String key) {
        return Math.max(1, (int) FMTuning.get(key));
    }
}
