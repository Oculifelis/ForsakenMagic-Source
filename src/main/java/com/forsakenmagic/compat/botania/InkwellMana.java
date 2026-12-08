package com.forsakenmagic.compat.botania;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.item.ManaInkwellItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import vazkii.botania.api.mana.ManaItem;

/**
 * Botanurgist's Inkwell as a Botania mana item: a mana pool fills it, like a mana tablet. It only takes mana from pools
 * and never gives any back, so mana tools and rods never drain the ink.
 */
public final class InkwellMana implements ManaItem {
    private final ItemStack stack;

    private InkwellMana(ItemStack stack) {
        this.stack = stack;
    }

    public static void register(IEventBus bus) {
        bus.addListener((RegisterCapabilitiesEvent e) -> e.registerItem(
                BotaniaCaps.item(ManaItem.LOOKUP),
                (stack, ctx) -> new InkwellMana(stack), FMRegistry.MANA_INKWELL.get()));
    }

    @Override
    public int getMana() {
        return ManaInkwellItem.mana(stack);
    }

    @Override
    public int getMaxMana() {
        return ManaInkwellItem.maxMana();
    }

    @Override
    public void addMana(int mana) {
        ManaInkwellItem.setMana(stack, ManaInkwellItem.mana(stack) + mana);
    }

    @Override
    public boolean canReceiveManaFromPool(BlockEntity pool) {
        return true;
    }

    @Override
    public boolean acceptDispatchedManaFromItem(ItemStack other) {
        return false;
    }

    @Override
    public boolean refuseRequestedManaFromItem(ItemStack other) {
        return true;
    }

    @Override
    public boolean canDrainManaToPool(BlockEntity pool) {
        return false;
    }

    @Override
    public boolean canSendRequestedManaToItem(ItemStack other) {
        return false;
    }

    @Override
    public boolean isNoExport() {
        return true;
    }
}
