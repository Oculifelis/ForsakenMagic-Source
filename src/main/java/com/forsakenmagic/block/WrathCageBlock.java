package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.FMDataMaps;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.compat.TinkererCompat;
import com.forsakenmagic.compat.apothicspawners.ApothicSpawnersCompat;
import com.forsakenmagic.item.MobCrystalItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import javax.annotation.Nullable;

/**
 * FM BlockWrathCage: use a filled mob crystal on it to set its mob (the old crystal comes back), the Diabolist Fork to
 * cycle which essentia it asks tubes for, an empty hand to read it. Breaking it drops its crystal.
 */
public class WrathCageBlock extends BaseEntityBlock {
    public static final MapCodec<WrathCageBlock> CODEC = simpleCodec(WrathCageBlock::new);

    public WrathCageBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<WrathCageBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WrathCageBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, FMBlocks.WRATH_CAGE_BE.get(), WrathCageBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WrathCageBlockEntity cage)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(FMRegistry.MOB_CRYSTAL.get())) {
            var type = MobCrystalItem.mob(stack);
            if (type.isEmpty()) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            // A tainted crystal only fits when the tainted_cage_aspect data names its mob; otherwise the cage would sit idle.
            if (MobCrystalItem.isTainted(stack) && type.get().builtInRegistryHolder().getData(FMDataMaps.TAINTED_CAGE_ASPECT) == null) {
                if (!level.isClientSide()) {
                    player.displayClientMessage(Component.translatable("message.forsakenmagic.wrath_cage.tainted_refused", MobCrystalItem.mobName(type.get(), true)), true);
                }
                return ItemInteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                player.setItemInHand(hand, cage.swapMob(type.get(), MobCrystalItem.isTainted(stack), stack));
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.6F);
                player.displayClientMessage(cage.status(), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (stack.is(FMRegistry.DIABOLIST_FORK.get())) {
            if (!level.isClientSide()) {
                cage.cycleMode();
                player.displayClientMessage(cage.status(), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        // Apothic Spawners modifier items (sugar, clocks, chorus fruit...), with quartz in the off hand for the inverse.
        if (hand == InteractionHand.MAIN_HAND) {
            Boolean upgraded = ApothicSpawnersCompat.useOnCage(stack, player.getOffhandItem(), level, pos, player, cage);
            if (upgraded != null) {
                return upgraded ? ItemInteractionResult.sidedSuccess(level.isClientSide()) : ItemInteractionResult.FAIL;
            }
        }
        Boolean djinni = CageDjinni.useOnCage(stack, level, pos, player, cage);
        if (djinni != null) {
            return djinni ? ItemInteractionResult.sidedSuccess(level.isClientSide()) : ItemInteractionResult.FAIL;
        }
        Boolean tinkerer = TinkererCompat.useOnCage(stack, level, pos, player, cage);
        if (tinkerer != null) {
            return tinkerer ? ItemInteractionResult.sidedSuccess(level.isClientSide()) : ItemInteractionResult.FAIL;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WrathCageBlockEntity cage) {
            player.displayClientMessage(cage.status(), true);
            var lines = CageUpgrades.lines(cage.upgrades());
            if (!lines.isEmpty()) {
                player.sendSystemMessage(Component.translatable("tooltip.forsakenmagic.wrath_cage.upgrades").append(" ")
                        .append(net.minecraft.network.chat.ComponentUtils.formatList(lines, Component.literal(", "))));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WrathCageBlockEntity cage) {
            ItemStack crystal = cage.mobCrystal();
            if (!crystal.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), crystal);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
