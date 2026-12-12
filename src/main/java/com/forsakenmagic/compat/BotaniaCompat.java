package com.forsakenmagic.compat;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/** Botania mana and flowers. Safe to call without Botania: every call checks first. */
public final class BotaniaCompat {
    public static final String MODID = "botania";
    private static Boolean loaded;
    private static Boolean revived;

    private BotaniaCompat() {
    }

    public static boolean loaded() {
        if (loaded == null) {
            loaded = FMCompat.enabled(MODID);
        }
        return loaded;
    }

    /** True when the Botania present is Botania Revived (same modid, API under velrondevs.botania). */
    public static boolean revived() {
        if (revived == null) {
            revived = hasClass("velrondevs.botania.api.BotaniaAPI") && !hasClass("vazkii.botania.api.BotaniaAPI");
        }
        return revived;
    }

    private static boolean hasClass(String name) {
        try {
            Class.forName(name, false, BotaniaCompat.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** Registers the Botania-only content (the four flowers) when Botania or Botania Revived is present. */
    public static void register(IEventBus bus) {
        if (!ModList.get().isLoaded(MODID)) {
            return;
        }
        if (revived()) {
            com.forsakenmagic.compat.botania_revived.BotaniaContent.register(bus);
        } else {
            com.forsakenmagic.compat.botania.BotaniaContent.register(bus);
        }
    }

    /** Takes exactly {@code mana} from the player's mana items (tablets, rings); false (and takes nothing) if they hold less. */
    public static boolean drain(ItemStack wand, Player player, int mana) {
        if (mana <= 0) {
            return true;
        }
        return loaded() && (revived() ? RevivedImpl.drain(wand, player, mana) : Impl.drain(wand, player, mana));
    }

    /** Only loaded once Botania is known to be present. */
    private static final class Impl {
        static boolean drain(ItemStack wand, Player player, int mana) {
            return vazkii.botania.api.mana.ManaItemHandler.instance().requestManaExact(wand, player, mana, true);
        }
    }

    /** Only loaded once Botania Revived is known to be present. */
    private static final class RevivedImpl {
        static boolean drain(ItemStack wand, Player player, int mana) {
            return velrondevs.botania.api.mana.ManaItemHandler.instance().requestManaExact(wand, player, mana, true);
        }
    }
}
