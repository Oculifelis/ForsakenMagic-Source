package com.forsakenmagic.loot;

import com.forsakenmagic.ForsakenMagic;
import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** FM's own global loot modifier types. */
public final class FMLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ForsakenMagic.MODID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<ReplaceItemModifier>> REPLACE_ITEM =
            SERIALIZERS.register("replace_item", () -> ReplaceItemModifier.CODEC);

    private FMLootModifiers() {
    }

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }
}
