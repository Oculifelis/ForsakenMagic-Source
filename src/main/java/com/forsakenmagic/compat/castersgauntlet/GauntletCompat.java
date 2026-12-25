package com.forsakenmagic.compat.castersgauntlet;

import com.forsakenmagic.compat.FMCompat;

import com.forsakenmagic.ForsakenMagic;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Optional Caster's Gauntlet support. Nothing here touches Caster's Gauntlet classes unless that mod is loaded and its compat is on.
 * Its parts, recipes, research, models, textures and names live in the built-in pack
 * {@code resourcepacks/casters_gauntlet_compat}, which is only added when Caster's Gauntlet is present.
 */
public final class GauntletCompat {
    public static final String CG = "casters_gauntlet";
    private static final String PACK = "resourcepacks/casters_gauntlet_compat";

    private GauntletCompat() {}

    public static void init(IEventBus modBus) {
        if (!FMCompat.enabled(CG)) {
            return;
        }
        FMGauntletParts.register(modBus);
        modBus.addListener(GauntletCompat::addPacks);
    }

    private static void addPacks(AddPackFindersEvent event) {
        // Its data only adds files and entries, so it can sit at the bottom, where a world's own datapack still changes it.
        event.addPackFinders(ForsakenMagic.id(PACK), event.getPackType(), Component.literal("Forsaken Magic: Caster's Gauntlet"),
                PackSource.BUILT_IN, true, event.getPackType() == PackType.SERVER_DATA ? Pack.Position.BOTTOM : Pack.Position.TOP);
        if (event.getPackType() == PackType.SERVER_DATA) {
            GauntletAssemblyPack.addPackFinder(event, ForsakenMagic.MODID);
        }
    }
}
