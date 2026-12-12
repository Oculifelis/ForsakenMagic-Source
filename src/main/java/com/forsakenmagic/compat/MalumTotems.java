package com.forsakenmagic.compat;

import net.neoforged.bus.api.IEventBus;

/**
 * Sin totems (new, 0.19, with Malum). This class touches no Malum type, so it is safe to call without the mod;
 * {@link com.forsakenmagic.compat.malum.SinTotemContent} holds everything else and only loads once Malum is present.
 * <ul>
 *   <li>A sin shard carves a Malum runewood or soulwood log into a sin totem pole (research {@code sin_totems}).</li>
 *   <li>The pole stacked on a Malum Totem Base and started with a Malum totemic staff runs its sin's rite.</li>
 *   <li>A soulwood totem (soulwood base or soulwood carving) runs the corrupted rite of the same sin.</li>
 * </ul>
 */
public final class MalumTotems {
    private MalumTotems() {
    }

    public static void register(IEventBus modBus) {
        if (net.neoforged.fml.ModList.get().isLoaded(MalumCompat.MODID)) {
            com.forsakenmagic.compat.malum.SinTotemContent.init(modBus);
        }
    }
}
