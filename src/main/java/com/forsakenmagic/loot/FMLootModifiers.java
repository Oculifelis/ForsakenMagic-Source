package com.forsakenmagic.loot;

import com.forsakenmagic.ForsakenMagic;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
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

    public static final DeferredRegister<MapCodec<? extends LootItemCondition>> CONDITIONS = DeferredRegister.create(net.minecraft.core.registries.Registries.LOOT_CONDITION_TYPE, ForsakenMagic.MODID);

    /** The original's wrath and greed rolls, scaled by the weapon in hand. */
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<WeaponOdds>> WEAPON_ODDS =
            CONDITIONS.register("weapon_odds", () -> WeaponOdds.CODEC);

    private FMLootModifiers() {
    }

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
        CONDITIONS.register(bus);
    }
}
