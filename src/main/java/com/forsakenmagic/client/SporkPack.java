package com.forsakenmagic.client;

import com.forsakenmagic.ForsakenMagic;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Forbidden Magic's "Spork of Doom" joke option: a built-in resource pack, off until the player turns it on, that
 * renames the Diabolist Fork and gives it the original spork sprite.
 */
public final class SporkPack {
    private SporkPack() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(SporkPack::addPack);
    }

    private static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES) {
            event.addPackFinders(ForsakenMagic.id("resourcepacks/spork_of_doom"), PackType.CLIENT_RESOURCES,
                    Component.literal("Forsaken Magic: Spork of Doom"), PackSource.BUILT_IN, false, Pack.Position.TOP);
        }
    }
}
