package com.forsakenmagic.compat.apotheosis;

import com.forsakenmagic.compat.FMCompat;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/**
 * Apotheosis links (new, 0.17). This class touches no Apotheosis type, so it is safe to call without the mod;
 * {@link ApotheosisContent} holds everything else and only loads once Apotheosis is known to be present.
 * <ul>
 *   <li>A {@code forsakenmagic:wand} loot category: every Thaumaturge wand, staff and scepter takes sockets.</li>
 *   <li>Three wand gem bonus types (spell power, vis discount, aspect potency) applied on each cast.</li>
 *   <li>Data only: Wand lines on Apotheosis gems, three sin gems, and category overrides for every Forsaken weapon
 *   and tool ({@code data/apotheosis/data_maps/item/loot_category_overrides.json}).</li>
 * </ul>
 */
public final class ApotheosisCompat {
    public static final String MODID = "apotheosis";

    private ApotheosisCompat() {
    }

    public static boolean loaded() {
        return FMCompat.enabled(MODID);
    }

    public static void register(IEventBus modBus) {
        if (loaded()) {
            ApotheosisContent.init(modBus);
        }
    }
}
