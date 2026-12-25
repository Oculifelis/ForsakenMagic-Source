package com.forsakenmagic.client;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.item.MorphTools;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Client hooks that 26.1 does in assets/forsakenmagic/items: the morphic tools tint their second layer with the colour
 * of their form, and a mob crystal with a bound mob uses the filled model (models/item/mob_crystal.json override).
 */
@EventBusSubscriber(modid = ForsakenMagic.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FMClient {
    private FMClient() {
    }

    @SubscribeEvent
    static void colours(RegisterColorHandlersEvent.Item e) {
        e.register((stack, layer) -> layer == 1 ? MorphTools.colour(stack) : -1, FMRegistry.MORPH_PICKAXE.get(),
                FMRegistry.MORPH_AXE.get(), FMRegistry.MORPH_SHOVEL.get(), FMRegistry.MORPH_SWORD.get());
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> ItemProperties.register(FMRegistry.MOB_CRYSTAL.get(), ForsakenMagic.id("filled"),
                (stack, level, entity, seed) -> stack.has(FMComponents.MOB.get()) ? 1.0F : 0.0F));
    }

    @SubscribeEvent
    static void extensions(RegisterClientExtensionsEvent e) {
        ViceRobeModels.extensions(e);
        RapierThrust.extensions(e);
    }
}
