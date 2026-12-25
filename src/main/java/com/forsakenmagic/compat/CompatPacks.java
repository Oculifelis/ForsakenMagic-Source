package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Data that another mod reads with its own loader, which skips NeoForge conditions. Each set sits in a built-in data pack
 * {@code resourcepacks/<mod>_compat} that is only added while the mod is installed and its compat is switched on. The packs
 * go at the bottom of the list, so a world's own datapacks still override them.
 */
public final class CompatPacks {
    private static final Map<String, String> PACKS = Map.of("malum", "Malum", "projecte", "ProjectE");

    private CompatPacks() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(CompatPacks::add);
    }

    private static void add(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        PACKS.forEach((mod, name) -> {
            if (FMCompat.enabled(mod)) {
                event.addPackFinders(ForsakenMagic.id("resourcepacks/" + mod + "_compat"), PackType.SERVER_DATA,
                        Component.literal("Forsaken Magic: " + name), PackSource.BUILT_IN, true, Pack.Position.BOTTOM);
            }
        });
    }
}
