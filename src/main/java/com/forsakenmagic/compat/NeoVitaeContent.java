package com.forsakenmagic.compat;

import com.breakinblocks.neovitae.common.item.BloodOrbItem;
import com.breakinblocks.neovitae.ritual.Ritual;
import com.breakinblocks.neovitae.ritual.RitualRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Content that only exists with Neo Vitae: the Eldritch Blood Orb (FM ItemDivineOrb) and the Ritual of Sanity (FM
 * RitualSanity). Only touched through {@link NeoVitaeCompat#register}, after Neo Vitae is known to be loaded.
 */
final class NeoVitaeContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ForsakenMagic.MODID);
    private static final DeferredRegister<Ritual> RITUALS = DeferredRegister.create(RitualRegistry.RITUAL_REGISTRY_KEY,
            ForsakenMagic.MODID);

    /**
     * FM ItemDivineOrb: a blood orb one tier past the transcendent orb (its tier and capacity are in Neo Vitae's
     * {@code blood_orb_stats} data map), warp 5 while carried.
     */
    static final DeferredItem<BloodOrbItem> ELDRITCH_ORB = ITEMS.registerItem("eldritch_orb", BloodOrbItem::new,
            p -> p.stacksTo(1).rarity(Rarity.EPIC).component(TTDataComponents.STACK_WARP.get(), 5));
    static final DeferredHolder<Ritual, Ritual> SANITY = RITUALS.register("sanity", SanityRitual::new);

    private NeoVitaeContent() {
    }

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        RITUALS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (NeoVitaeCompat.loaded() && e.getTabKey().equals(com.forsakenmagic.FMRegistry.TAB.getKey())) {
                e.accept(ELDRITCH_ORB.get());
            }
        });
    }
}
