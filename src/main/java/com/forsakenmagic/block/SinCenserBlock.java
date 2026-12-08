package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.event.FMEvents;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
import org.joml.Vector3f;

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
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, FMBlocks.SIN_CENSER_BE.get(), SinCenserBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        int sin = SinCenser.sinOf(stack);
        if (sin < 0 || !(level.getBlockEntity(pos) instanceof SinCenserBlockEntity censer)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            if (censer.add(sin)) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
            player.displayClientMessage(censer.status(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SinCenserBlockEntity censer) {
            player.displayClientMessage(censer.status(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SinCenserBlockEntity censer) {
            for (int i = 0; i < SinCenser.SINS.length; i++) {
                if (censer.stock(i) > 0) {
                    ItemStack crystals = FMEvents.viceCrystal(level, SinCenser.aspect(i), censer.stock(i));
                    if (!crystals.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, crystals);
                    }
                }
            }
        }
        super.onRemove(state, level, pos, newState, moved);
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
                Vector3f color = new Vector3f(((c >> 16) & 0xFF) / 255.0F, ((c >> 8) & 0xFF) / 255.0F, (c & 0xFF) / 255.0F);
                level.addParticle(new DustParticleOptions(color, 1.0F), pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.7,
                        pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.04, 0.0);
            }
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 0.0, 0.03, 0.0);
        }
    }
}
