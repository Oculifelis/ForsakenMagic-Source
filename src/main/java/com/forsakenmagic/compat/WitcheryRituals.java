package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.forsakenmagic.event.FMEvents;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Witchery 1.21.1 compares ritual ingredients by item alone, so every essentia crystal would count as every other one and
 * the eight Rites of Sins could not be told apart. compatmixin.WitcheryRitualMixin asks this class instead: crystals must
 * hold the same aspect, and an old vice shard counts as its crystal.
 */
public final class WitcheryRituals {
    private static final Map<String, ResourceKey<IAspect>> SHARDS = Map.of("wrath_shard", FMEvents.IRA, "envy_shard", FMEvents.INVIDIA,
            "pride_shard", FMEvents.SUPERBIA, "lust_shard", FMEvents.LUXURIA, "sloth_shard", FMEvents.DESIDIA,
            "greed_shard", FMEvents.DESIDERIUM, "gluttony_shard", FMEvents.GULA, "taint_shard", TTAspects.VITIUM);

    private WitcheryRituals() {
    }

    /** Whether {@code a} can stand for {@code b} in a ritual, given that Witchery says their items are the same or not. */
    public static boolean fits(ItemStack a, ItemStack b, boolean sameItem) {
        if (!FMCompat.enabled("witchery") || a.isEmpty() || b.isEmpty()) {
            return sameItem;
        }
        return sameItem ? sameCrystal(a, b) : isShardOf(a, b) || isShardOf(b, a);
    }

    /** False only for two essentia crystals of different aspects. */
    public static boolean sameCrystal(ItemStack a, ItemStack b) {
        ResourceKey<IAspect> first = aspect(a);
        ResourceKey<IAspect> second = aspect(b);
        return first == null || second == null || first == second;
    }

    private static boolean isShardOf(ItemStack shard, ItemStack crystal) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(shard.getItem());
        ResourceKey<IAspect> vice = id.getNamespace().equals(ForsakenMagic.MODID) ? SHARDS.get(id.getPath()) : null;
        return vice != null && vice == aspect(crystal);
    }

    private static ResourceKey<IAspect> aspect(ItemStack stack) {
        if (!EssentiaCrystalAccess.isConfigured(stack)) {
            return null;
        }
        var held = EssentiaCrystalAccess.aspect(stack);
        return held == null ? null : held.unwrapKey().orElse(null);
    }
}
