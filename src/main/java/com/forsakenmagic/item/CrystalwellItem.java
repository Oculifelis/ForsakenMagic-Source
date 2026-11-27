package com.forsakenmagic.item;

import com.forsakenmagic.data.FMTuning;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * FM ItemCrystalwell: scribing tools (in {@code #thaumaturge:scribing_tools}) whose crystal slowly refills the ink. Each
 * {@code crystalwell.refill_ticks} it spends in an inventory, one use comes back. Black dye does not refill it.
 */
public class CrystalwellItem extends Item {
    public CrystalwellItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (stack.isDamaged() && owner.tickCount % (int) FMTuning.get("crystalwell.refill_ticks") == 0) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }
}
