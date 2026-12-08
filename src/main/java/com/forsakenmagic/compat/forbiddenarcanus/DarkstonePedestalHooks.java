package com.forsakenmagic.compat.forbiddenarcanus;

import com.stal111.forbidden_arcanus.common.block.entity.PedestalBlockEntity;
import com.stal111.forbidden_arcanus.common.block.pedestal.PedestalBlock;
import com.stal111.forbidden_arcanus.common.block.pedestal.effect.PedestalEffectTrigger;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/** Only loaded once Forbidden & Arcanus is present (through {@link DarkstonePedestals}). */
final class DarkstonePedestalHooks {
    private DarkstonePedestalHooks() {
    }

    static boolean isPedestal(Block block) {
        return block instanceof PedestalBlock;
    }

    static boolean isPedestal(@Nullable BlockEntity be) {
        return be instanceof PedestalBlockEntity;
    }

    static ItemStack item(@Nullable BlockEntity be) {
        return be instanceof PedestalBlockEntity pedestal ? pedestal.getStack() : ItemStack.EMPTY;
    }

    static boolean consume(@Nullable BlockEntity be, ItemStack wanted) {
        if (!(be instanceof PedestalBlockEntity pedestal)) {
            return false;
        }
        ItemStack held = pedestal.getStack();
        if (held.isEmpty() || !ItemStack.isSameItemSameComponents(held, wanted)) {
            return false;
        }
        ItemStackTemplate remainder = held.getItem().getCraftingRemainder(held);
        ItemStack next = remainder != null ? remainder.create() : ItemStack.EMPTY;
        // The remove trigger lets a Hephaestus Forge that shares the pedestal see the change, as when a player takes it.
        if (next.isEmpty()) {
            pedestal.clearStack(null, PedestalEffectTrigger.PLAYER_REMOVE_ITEM);
        } else {
            pedestal.setStack(next, null, PedestalEffectTrigger.PLAYER_REMOVE_ITEM);
        }
        return true;
    }
}
