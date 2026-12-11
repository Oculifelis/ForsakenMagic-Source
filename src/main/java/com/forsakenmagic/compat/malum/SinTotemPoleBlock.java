package com.forsakenmagic.compat.malum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * A Malum log carved with a sin. Looks and works like a Malum totem pole: the carving faces {@link #FACING}, an axe
 * strips it back to the log, and the pole directly on a Malum Totem Base runs the rite (see
 * {@link SinTotemPoleBlockEntity}).
 */
public class SinTotemPoleBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final ResourceLocation RUNEWOOD_LOG = ResourceLocation.fromNamespaceAndPath("malum", "runewood_log");
    private static final ResourceLocation SOULWOOD_LOG = ResourceLocation.fromNamespaceAndPath("malum", "soulwood_log");

    private final int sin;
    private final boolean soulwood;

    public SinTotemPoleBlock(BlockBehaviour.Properties properties, int sin, boolean soulwood) {
        super(properties);
        this.sin = sin;
        this.soulwood = soulwood;
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    public int sin() {
        return sin;
    }

    public boolean soulwood() {
        return soulwood;
    }

    /** The Malum log this carving was cut into, and goes back to when stripped. */
    public Block log() {
        return BuiltInRegistries.BLOCK.get(soulwood ? SOULWOOD_LOG : RUNEWOOD_LOG);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.canPerformAction(ItemAbilities.AXE_STRIP)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) {
            if (server.getBlockEntity(pos) instanceof SinTotemPoleBlockEntity pole) {
                pole.deactivate(server);
            }
            server.setBlockAndUpdate(pos, log().defaultBlockState());
            server.playSound(null, pos, com.sammy.malum.registry.common.MalumSoundEvents.TOTEM_ENGRAVE.get(),
                    SoundSource.BLOCKS, 1.0F, 0.7F);
            server.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(log());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof SinTotemPoleBlockEntity pole) {
            pole.deactivate(server);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SinTotemPoleBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != SinTotemContent.POLE.get()) {
            return null;
        }
        return level.isClientSide
                ? (l, p, s, be) -> ((SinTotemPoleBlockEntity) be).clientTick()
                : (l, p, s, be) -> ((SinTotemPoleBlockEntity) be).serverTick((ServerLevel) l);
    }
}
