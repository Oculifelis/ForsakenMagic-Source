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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** The few container and seal lookups the sin seals need, kept in one place because they differ between game versions. */
public final class SealInv {
    private SealInv() {
    }

    public static boolean hasContainer(ServerLevel level, BlockPos pos, Direction side) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) != null;
    }

    /** Puts as much of {@code stack} as fits; returns what is left. */
    public static ItemStack insert(ServerLevel level, BlockPos pos, Direction side, ItemStack stack) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (handler == null || stack.isEmpty()) {
            return stack;
        }
        return ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
    }

    /** Takes up to {@code max} of the first item matching {@code want}; empty when there is none. */
    public static ItemStack extract(ServerLevel level, BlockPos pos, Direction side, Predicate<ItemStack> want, int max) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (handler == null || max <= 0) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack in = handler.getStackInSlot(slot);
            if (!in.isEmpty() && want.test(in)) {
                ItemStack got = handler.extractItem(slot, max, false);
                if (!got.isEmpty()) {
                    return got;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** Seals placed within {@code range} blocks of {@code pos}. */
    public static List<? extends ISealEntity> nearbySeals(ServerLevel level, BlockPos pos, int range) {
        return SealHandler.getSealsInRange(level, pos, range);
    }
}
