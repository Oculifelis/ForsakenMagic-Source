package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.mojang.serialization.MapCodec;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sin Censer (new, 0.17): holds vice crystals of the seven sins and burns one of each sin at a time while an infusion matrix
 * in range is crafting. Each burning sin gives that matrix its own bonus ({@link SinCenser}).
 */
public class SinCenserBlock extends BaseEntityBlock {
    public static final MapCodec<SinCenserBlock> CODEC = simpleCodec(SinCenserBlock::new);
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 11, 14);

    public SinCenserBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<SinCenserBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SinCenserBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, FMBlocks.SIN_CENSER_BE.get(), SinCenserBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        int sin = SinCenser.sinOf(stack);
        if (sin < 0 || !(level.getBlockEntity(pos) instanceof SinCenserBlockEntity censer)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            if (censer.add(sin)) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
            player.sendOverlayMessage(censer.status());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SinCenserBlockEntity censer) {
            player.sendOverlayMessage(censer.status());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof SinCenserBlockEntity censer) || censer.litMask() == 0) {
            return;
        }
        int mask = censer.litMask();
        for (int i = 0; i < SinCenser.SINS.length; i++) {
            if (SinCenser.has(mask, i) && random.nextInt(3) == 0) {
                int c = SinCenser.COLORS[i];
                level.addParticle(new DustParticleOptions(c, 1.0F), pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.7,
                        pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.04, 0.0);
            }
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 0.0, 0.03, 0.0);
        }
    }
}
