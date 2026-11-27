package com.forsakenmagic.item;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.FuelValues;
import org.jspecify.annotations.Nullable;

/** FM ItemTaintCoal: smelted from tainted logs, it burns for a random 1 to 2400 ticks each time a furnace takes one. */
public class TaintCharcoalItem extends Item {
    private static final RandomSource RANDOM = RandomSource.createThreadSafe();

    public TaintCharcoalItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType, FuelValues fuelValues) {
        return 1 + RANDOM.nextInt(2400);
    }
}
