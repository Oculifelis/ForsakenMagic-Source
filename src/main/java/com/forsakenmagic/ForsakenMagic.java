package com.forsakenmagic;

import com.forsakenmagic.compat.NeoVitaeCompat;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.event.FMCurioEvents;
import com.forsakenmagic.event.FMEvents;
import com.forsakenmagic.event.WandBonusEvents;
import com.forsakenmagic.spell.FMSpellBehaviors;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import org.slf4j.Logger;

/** Forbidden Magic (GTNH 0.9.17), ported from the Thaumcraft 4 addon to Thaumaturge (NeoForge 26.1.2). */
@Mod(ForsakenMagic.MODID)
public final class ForsakenMagic {
    public static final String MODID = "forsakenmagic";
    /** The mod id before the 2026-11-14 rename; see {@link LegacyIds}. */
    public static final String LEGACY_MODID = "forbidden";
    public static final Logger LOG = LogUtils.getLogger();

    public ForsakenMagic(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        com.forsakenmagic.compat.FMCompat.register(container, modBus);
        LegacyIds.register(modBus);
        FMRegistry.register(modBus);
        SelfTest.register();
        FMComponents.register(modBus);
        FMEffects.register(modBus);
        com.forsakenmagic.loot.FMLootModifiers.register(modBus);
        NeoVitaeCompat.register(modBus);
        FMDataMaps.register(modBus);
        FMVillagers.register(modBus);
        FMEnchantments.register(modBus);
        FMSpellBehaviors.register(modBus);
        com.forsakenmagic.compat.castersgauntlet.GauntletCompat.init(modBus);
        com.forsakenmagic.compat.FundamentumContent.init(modBus);
        FMEvents.register();
        FMCurioEvents.register();
        WandBonusEvents.register();
        com.forsakenmagic.compat.TinkererCompat.register();
        com.forsakenmagic.compat.TwilightCompat.register();
        com.forsakenmagic.compat.UndergardenCompat.register();
        com.forsakenmagic.compat.WitcheryCompat.register();
        com.forsakenmagic.item.WarpPactItem.register();
        com.forsakenmagic.compat.apotheosis.ApotheosisCompat.register(modBus);
        com.forsakenmagic.loot.ExtraLoot.register();
        com.forsakenmagic.compat.apothicspawners.ApothicSpawnersCompat.register();
        com.forsakenmagic.block.CageDjinni.register();
        com.forsakenmagic.item.CorruptedPrimewell.register();
        com.forsakenmagic.item.DiscountTooltip.register();
        com.forsakenmagic.item.RobePerks.register();
        com.forsakenmagic.compat.VoidscapeCompat.register();
        com.forsakenmagic.spell.SpellParts.register();
        com.forsakenmagic.golem.FMGolems.register(modBus);
        if (net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT) {
            com.forsakenmagic.client.FMGolemClient.init(modBus);
            com.forsakenmagic.client.SporkPack.init(modBus);
            com.forsakenmagic.client.WrathCageRenderer.init(modBus);
            com.forsakenmagic.client.CropShaft.register();
            com.forsakenmagic.client.ViceRobeModels.init(modBus);
            modBus.addListener(com.forsakenmagic.client.RapierThrust::extensions);
        }
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent e) -> e.addListener(id("tuning"), new FMTuning.Listener()));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    /** The same path under the old mod id. */
    public static Identifier legacyId(String path) {
        return Identifier.fromNamespaceAndPath(LEGACY_MODID, path);
    }
}
