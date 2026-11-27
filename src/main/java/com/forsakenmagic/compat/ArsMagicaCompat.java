package com.forsakenmagic.compat;

import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** Ars Magica Legacy (the Ars Magica 2 successor) mana. Safe to call without it: every call checks first. */
public final class ArsMagicaCompat {
    public static final String MODID = "arsmagicalegacy";
    private static Boolean loaded;

    private ArsMagicaCompat() {
    }

    public static boolean loaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(MODID);
        }
        return loaded;
    }

    /** Takes exactly {@code mana} from the player; false (and takes nothing) if they hold less. */
    public static boolean drain(Player player, double mana) {
        if (mana <= 0) {
            return true;
        }
        return loaded() && Impl.drain(player, mana);
    }

    /** Only loaded once Ars Magica Legacy is known to be present. */
    private static final class Impl {
        static boolean drain(Player player, double mana) {
            var helper = at.minecraftschurli.mods.arsmagicalegacy.api.ArsMagicaApi.manaHelper();
            return helper.getMana(player) > mana && helper.decreaseMana(player, mana);
        }
    }
}
