package com.forsakenmagic.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * FM ItemPrimewell: scribing tools that never run dry. Thaumaturge's research table and notes spend ink via
 * {@link ItemStack#setDamageValue}, which bypasses {@code DataComponents.UNBREAKABLE}, so this class pins damage at 0.
 */
public class PrimewellItem extends Item {
    public PrimewellItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getDamage(ItemStack stack) {
        return 0;
    }

    @Override
    public void setDamage(ItemStack stack, int damage) {
        // Endless ink: never takes damage.
    }
}
