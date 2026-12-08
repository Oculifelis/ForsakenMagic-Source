package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.item.ManaInkwellItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import velrondevs.botania.api.mana.ManaItem;
import velrondevs.botania.api.BotaniaCapabilities;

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
                BotaniaCapabilities.MANA_ITEM,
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
    public boolean canReceiveManaFromItem(ItemStack other) {
        return false;
    }

    @Override
    public boolean canExportManaToPool(BlockEntity pool) {
        return false;
    }

    @Override
    public boolean canExportManaToItem(ItemStack other) {
        return false;
    }

    @Override
    public boolean isNoExport() {
        return true;
    }
}
