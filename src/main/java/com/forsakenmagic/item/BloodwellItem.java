package com.forsakenmagic.item;

import com.forsakenmagic.compat.NeoVitaeCompat;
import com.forsakenmagic.data.FMTuning;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;

/**
 * FM ItemBloodwell, Bloody Scrivener's Tools: scribing tools (five uses) that refill in their owner's inventory, one use
 * for {@code bloodwell.lp_per_use} LP from the soul network or, when it is dry, {@code bloodwell.health_cost} health while
 * above {@code bloodwell.health_floor}. They refill out of the research table, so the ink is the holder's own.
 */
public class BloodwellItem extends Item {
    public BloodwellItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (level.isClientSide()) {
            return;
        }
        if (!stack.isDamaged() || !(owner instanceof Player player)) {
            return;
        }
        if (player.getAbilities().instabuild) {
            stack.setDamageValue(0);
        } else if (NeoVitaeCompat.syphon(player, (int) FMTuning.get("bloodwell.lp_per_use"))) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        } else if (player.getHealth() > FMTuning.get("bloodwell.health_floor")) {
            player.setHealth(player.getHealth() - (float) FMTuning.get("bloodwell.health_cost"));
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }
}
