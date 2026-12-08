package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellInscribeEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Items that spell parts use up when a spell is inscribed (Trophy Charges, spell tomes). One listener gathers every
 * part's cost, checks all of them and only then takes any, so a spell refused for one missing item keeps the others.
 * It runs last, after any other listener that may refuse the inscription, and Thaumaturge takes its own crystals and
 * levels only when nothing refused it.
 */
public final class InscriptionCosts {
    /** A spell part behaviour that costs one item per part each time a spell holding it is inscribed. */
    public interface Cost {
        Item inscriptionItem();

        /** Translation key shown when the item is missing; takes the count and the item name. */
        String missingMessage();
    }

    private InscriptionCosts() {
    }

    static void onInscribe(SpellInscribeEvent event) {
        if (event.isCanceled() || !(event.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)
                || player.getAbilities().instabuild) {
            return;
        }
        Map<Item, Integer> needed = new LinkedHashMap<>();
        Map<Item, String> messages = new LinkedHashMap<>();
        for (SpellNode node : event.spell().nodes()) {
            if (SpellParts.behavior(level, node) instanceof Cost cost) {
                needed.merge(cost.inscriptionItem(), 1, Integer::sum);
                messages.putIfAbsent(cost.inscriptionItem(), cost.missingMessage());
            }
        }
        if (needed.isEmpty()) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (Map.Entry<Item, Integer> need : needed.entrySet()) {
            if (inventory.countItem(need.getKey()) < need.getValue()) {
                event.setCanceled(true);
                player.displayClientMessage(Component.translatable(messages.get(need.getKey()),
                        need.getValue(), need.getKey().getName(new ItemStack(need.getKey()))), true);
                return;
            }
        }
        for (Map.Entry<Item, Integer> need : needed.entrySet()) {
            int left = need.getValue();
            for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(need.getKey())) {
                    int take = Math.min(left, stack.getCount());
                    stack.shrink(take);
                    left -= take;
                }
            }
        }
    }
}
