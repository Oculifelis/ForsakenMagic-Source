package com.forsakenmagic.golem;

import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealHandler;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The few container and seal lookups the sin seals need, kept in one place because they differ between game versions. */
public final class SealInv {
    private SealInv() {
    }

    public static boolean hasContainer(ServerLevel level, BlockPos pos, Direction side) {
        return level.getCapability(Capabilities.Item.BLOCK, pos, side) != null;
    }

    /** Puts as much of {@code stack} as fits; returns what is left. */
    public static ItemStack insert(ServerLevel level, BlockPos pos, Direction side, ItemStack stack) {
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (handler == null || stack.isEmpty()) {
            return stack;
        }
        int moved;
        try (Transaction tx = Transaction.openRoot()) {
            moved = ResourceHandlerUtil.insertStacking(handler, ItemResource.of(stack), stack.getCount(), tx);
            tx.commit();
        }
        return moved >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    /** Takes up to {@code max} of the first item matching {@code want}; empty when there is none. */
    public static ItemStack extract(ServerLevel level, BlockPos pos, Direction side, Predicate<ItemStack> want, int max) {
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (handler == null || max <= 0) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            var got = ResourceHandlerUtil.extractFirst(handler, r -> !r.isEmpty() && want.test(r.toStack(1)), max, tx);
            if (got == null || got.isEmpty() || got.amount() <= 0) {
                return ItemStack.EMPTY;
            }
            tx.commit();
            return got.resource().toStack(got.amount());
        }
    }

    /** Seals placed within {@code range} blocks of {@code pos}. */
    public static List<? extends ISealEntity> nearbySeals(ServerLevel level, BlockPos pos, int range) {
        return SealHandler.within(level, pos, range);
    }
}
