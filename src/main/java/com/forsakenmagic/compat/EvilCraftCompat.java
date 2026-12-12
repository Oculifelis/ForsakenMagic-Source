package com.forsakenmagic.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * EvilCraft (or any mod) blood as blood-core fuel: drains fluid tagged {@code c:blood} from a container the holder
 * carries (EvilCraft's Blood Extractor, Dark Tank, ...). No EvilCraft classes: only the fluid capability and the tag.
 */
public final class EvilCraftCompat {
    private static final TagKey<Fluid> BLOOD = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", "blood"));

    private EvilCraftCompat() {
    }

    /** Takes exactly {@code mb} of blood from one carried container; false (and takes nothing) if none holds enough. */
    public static boolean drain(Player player, int mb) {
        if (mb <= 0) {
            return true;
        }
        if (!FMCompat.on("evilcraft")) {
            return false;
        }
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                continue;
            }
            var handler = inventory.getItem(slot).getCapability(Capabilities.Fluid.ITEM, ItemAccess.forPlayerSlot(player, slot));
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.size(); i++) {
                var fluid = handler.getResource(i);
                if (fluid.isEmpty() || !fluid.typeHolder().is(BLOOD) || handler.getAmountAsLong(i) < mb) {
                    continue;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    if (handler.extract(i, fluid, mb, tx) == mb) {
                        tx.commit();
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
