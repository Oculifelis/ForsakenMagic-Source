package com.forsakenmagic.wand;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A core that eats something from its holder's inventory to refill (new; since 0.10.0's second round no rod uses it
 * directly, but {@link #takeOne} feeds the blood and wildwood cores). Every {@code <key>.interval_ticks}, if a
 * primal is under {@code <key>.fill} of capacity, one item from {@code #forsakenmagic:core_fuel/<key>} is used up and each such primal gains
 * {@code <key>.vis_per_item} vis (never past that share). Creative players use nothing up.
 */
public final class FuelCore implements IWandRodOnUpdate {
    private final String key;
    private final TagKey<Item> fuel;

    public FuelCore(String key) {
        this.key = key;
        this.fuel = TagKey.create(Registries.ITEM, ForsakenMagic.id("core_fuel/" + key));
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get(key + ".interval_ticks") != 0) {
            return;
        }
        int ceiling = (int) (WandVisHelper.capacityOf(wand) * FMTuning.get(key + ".fill"));
        boolean hungry = false;
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            hungry |= WandVisHelper.storedIn(wand, primal) < ceiling;
        }
        if (!hungry || !(player.getAbilities().instabuild || takeOne(player, fuel))) {
            return;
        }
        int gain = (int) FMTuning.get(key + ".vis_per_item");
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int room = ceiling - WandVisHelper.storedIn(wand, primal);
            if (room > 0) {
                WandVisHelper.topUpCentivis(wand, primal, Math.min(gain * 100, room), true);
            }
        }
    }

    /** Whether {@link #takeOne} would find an item. */
    public static boolean has(Player player, TagKey<Item> tag) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(tag)) {
                return true;
            }
        }
        return false;
    }

    /** Uses up one item with the tag from anywhere in the player's inventory. */
    public static boolean takeOne(Player player, TagKey<Item> tag) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(tag)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
