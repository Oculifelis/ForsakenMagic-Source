package com.forsakenmagic.client;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.client.screen.research.EntryDetailScreen;
import com.leclowndu93150.thaumaturge.client.screen.research.ThaumonomiconBrowserScreen;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Development check, inert in play: it only arms when the hidden client test kit has written hiddentest.properties
 * for this mod into the game folder. Once in the test world it opens the Thaumonomicon, then the Hellblink focus
 * entry, and checks that the always-on spell parts and a focus recipe loaded. Logs FMTEST lines; a failure is an ERROR.
 */
final class HiddenTestProbe {
    private static final Logger LOG = LogUtils.getLogger();
    private static final List<String> PARTS = List.of("crushing", "decoy", "disarm", "gravitas", "hellblink", "inverse", "recall",
            "siphon", "soulfire");
    private static int ticks;

    private HiddenTestProbe() {
    }

    static void arm() {
        try {
            var f = Minecraft.getInstance().gameDirectory.toPath().resolve("hiddentest.properties");
            if (Files.exists(f) && Files.readString(f).contains("mod=" + ForsakenMagic.MODID)) {
                LOG.info("FMTEST armed");
                NeoForge.EVENT_BUS.addListener(HiddenTestProbe::tick);
            }
        } catch (Exception e) {
            LOG.warn("FMTEST could not read hiddentest.properties", e);
        }
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || ticks > 200) {
            return;
        }
        ticks++;
        try {
            switch (ticks) {
                case 90 -> checkData(mc);
                case 100 -> mc.setScreen(new ThaumonomiconBrowserScreen());
                case 130 -> {
                    report(mc.screen instanceof ThaumonomiconBrowserScreen, "Thaumonomicon open: " + name(mc));
                    ResourceKey<IResearchEntry> key = ResourceKey.create(IResearchEntry.REGISTRY_KEY, ForsakenMagic.id("focus_hellblink"));
                    Holder<IResearchEntry> entry = mc.level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).getHolderOrThrow(key);
                    mc.setScreen(new EntryDetailScreen(entry, ForsakenMagic.id("forsakenmagic"), mc.screen));
                }
                case 160 -> {
                    report(mc.screen instanceof EntryDetailScreen, "Hellblink entry open: " + name(mc));
                    mc.setScreen(null);
                }
                default -> { }
            }
        } catch (Throwable t) {
            LOG.error("FMTEST FAIL step {} threw forsakenmagic", ticks, t);
        }
    }

    private static void checkData(Minecraft mc) {
        Registry<SpellPart> parts = mc.level.registryAccess().registryOrThrow(SpellPart.REGISTRY_KEY);
        long ours = parts.keySet().stream().filter(id -> id.getNamespace().equals(ForsakenMagic.MODID)).count();
        boolean all = PARTS.stream().allMatch(p -> parts.containsKey(ForsakenMagic.id(p)));
        report(all, "spell parts: " + ours + " forsakenmagic parts loaded, " + PARTS.size() + " always-on present=" + all);
        var server = mc.getSingleplayerServer();
        ResourceLocation recipe = ForsakenMagic.id("infusion/focus_hellblink");
        report(server != null && server.getRecipeManager().byKey(recipe).isPresent(), "recipe " + recipe + " loaded");
        long entries = mc.level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).keySet().stream()
                .filter(id -> id.getNamespace().equals(ForsakenMagic.MODID)).count();
        report(entries > 0, "research entries: " + entries);
    }

    private static String name(Minecraft mc) {
        return mc.screen == null ? "no screen" : mc.screen.getClass().getSimpleName();
    }

    private static void report(boolean ok, String what) {
        if (ok) {
            LOG.info("FMTEST PASS {}", what);
        } else {
            LOG.error("FMTEST FAIL {} (forsakenmagic)", what);
        }
    }
}
