package com.forsakenmagic.compat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Neo Vitae (the Blood Magic successor) soul network. Safe to call without Neo Vitae: every call checks first. */
public final class NeoVitaeCompat {
    public static final String MODID = "neovitae";
    private static Boolean loaded;
    /** FM FMEventHandler.lastLP: the network a Blood Seal froze, and the game tick it was last checked on. */
    private static final Map<UUID, long[]> SEALED = new ConcurrentHashMap<>();

    private NeoVitaeCompat() {
    }

    public static boolean loaded() {
        if (loaded == null) {
            loaded = FMCompat.enabled(MODID);
        }
        return loaded;
    }

    /** Registers the Neo Vitae-only content (the Eldritch Blood Orb, the Ritual of Sanity) when Neo Vitae is present. */
    public static void register(IEventBus bus) {
        if (ModList.get().isLoaded(MODID)) {
            NeoVitaeContent.register(bus);
        }
        if (loaded()) {
            NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> SEALED.clear());
            NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SEALED.remove(e.getEntity().getUUID()));
        }
    }

    /** Takes exactly {@code lp} from the player's soul network; false (and takes nothing) if it holds less. */
    public static boolean syphon(Player player, int lp) {
        if (lp <= 0) {
            return true;
        }
        return loaded() && Impl.syphon(player, lp);
    }

    /** Takes {@code lp} from the network, and whatever the network lacks from the player's health (Neo Vitae's rule). */
    public static boolean syphonAndDamage(Player player, int lp) {
        return loaded() && Impl.syphonAndDamage(player, lp);
    }

    /** FM ItemBloodRapier: drains {@code max(floor, ev / 4)} from the victim's network (down to zero). */
    public static void drain(Player victim, int floor) {
        if (loaded()) {
            Impl.drain(victim, floor);
        }
    }

    /** FM onEntityUpdate under Blood Seal: the network may fall but not rise. Called every tick while sealed. */
    public static void seal(Player player, long gameTime) {
        if (loaded()) {
            Impl.seal(player, gameTime);
        }
    }

    /** Only loaded once Neo Vitae is known to be present. */
    private static final class Impl {
        static boolean syphon(Player player, int lp) {
            var anima = com.breakinblocks.neovitae.util.helper.AnimaHelper.getAnima(player);
            if (anima == null || anima.getCurrentEV() < lp) {
                return false;
            }
            return anima.syphon(com.breakinblocks.neovitae.api.soul.AnimaTicket.create(lp)) >= lp;
        }

        static boolean syphonAndDamage(Player player, int lp) {
            var anima = com.breakinblocks.neovitae.util.helper.AnimaHelper.getAnima(player);
            if (anima == null) {
                return false;
            }
            var paid = anima.syphonAndDamage(player, com.breakinblocks.neovitae.api.soul.AnimaTicket.create(lp));
            if (!paid.success() && paid.amount() > 0 && player.isAlive()) {
                set(anima, (int) Math.min(Integer.MAX_VALUE, (long) anima.getCurrentEV() + paid.amount()));
            }
            return paid.success() && player.isAlive();
        }

        static void drain(Player victim, int floor) {
            var anima = com.breakinblocks.neovitae.util.helper.AnimaHelper.getAnima(victim);
            if (anima == null) {
                return;
            }
            int ev = anima.getCurrentEV();
            set(anima, Math.max(0, ev - Math.max(floor, ev / 4)));
        }

        static void seal(Player player, long gameTime) {
            var anima = com.breakinblocks.neovitae.util.helper.AnimaHelper.getAnima(player);
            if (anima == null) {
                return;
            }
            int ev = anima.getCurrentEV();
            long[] last = SEALED.get(player.getUUID());
            if (last == null || gameTime < last[1] || gameTime - last[1] > 1) {
                SEALED.put(player.getUUID(), new long[] {ev, gameTime});  // a fresh seal: freeze what is there now
                return;
            }
            if (ev > last[0]) {
                set(anima, (int) last[0]);
            } else {
                last[0] = ev;
            }
            last[1] = gameTime;
        }

        private static void set(com.breakinblocks.neovitae.common.datacomponent.Anima anima, int ev) {
            // Anima.set(ticket, max) stores min(ticket amount, max).
            anima.set(com.breakinblocks.neovitae.api.soul.AnimaTicket.create(ev), Integer.MAX_VALUE);
        }
    }
}
