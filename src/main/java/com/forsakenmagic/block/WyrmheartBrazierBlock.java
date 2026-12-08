package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Wyrmheart Brazier (new, 0.17): burns a dragon heart of its element and, fed by chunk vis, breathes into any adjacent
 * Ice and Fire Dragonforge part of the same element, so the forge runs without a dragon. Fuel is the item tag
 * {@code forsakenmagic:wyrmheart_fuel/<element>}; burn time, vis and power are tuning ({@code wyrmheart_brazier.*}).
 */
public class WyrmheartBrazierBlock extends BaseEntityBlock {
    private final HeartElement element;
    private final MapCodec<WyrmheartBrazierBlock> codec;

    public WyrmheartBrazierBlock(HeartElement element, Properties properties) {
        super(properties);
        this.element = element;
        this.codec = simpleCodec(p -> new WyrmheartBrazierBlock(element, p));
    }

    public HeartElement element() {
        return element;
    }

    @Override
    protected MapCodec<WyrmheartBrazierBlock> codec() {
        return codec;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WyrmheartBrazierBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, FMBlocks.WYRMHEART_BRAZIER_BE.get(), WyrmheartBrazierBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (!stack.is(element.fuel()) || !(level.getBlockEntity(pos) instanceof WyrmheartBrazierBlockEntity brazier)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            brazier.addHeart();
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.8F, 0.8F);
            player.displayClientMessage(brazier.status(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WyrmheartBrazierBlockEntity brazier) {
            player.displayClientMessage(brazier.status(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    static Component elementName(HeartElement element) {
        return Component.translatable("element.forsakenmagic." + element.id());
    }
}
