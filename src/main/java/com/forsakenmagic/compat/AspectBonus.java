package com.forsakenmagic.compat;

import com.forsakenmagic.FMDataMaps;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

/**
 * forsakenmagic:aspect_bonus, added to the aspects Thaumaturge works out for an item from its recipes (never in place of
 * them). Items with a thaumaturge:base_aspects entry never reach this; Thaumaturge stops at the base value.
 */
public final class AspectBonus {
    private AspectBonus() {
    }

    /** Thaumaturge's equipment bonus for a recipe-derived item, plus this item's bonus if it has one. */
    public static AspectList apply(Item item, AspectList derived) {
        AspectList extra = item.builtInRegistryHolder().getData(FMDataMaps.ASPECT_BONUS);
        if (extra == null || extra.isEmpty()) {
            return derived;
        }
        return derived == null ? extra : derived.add(extra);
    }

    /** A stable text form of the whole map, so Thaumaturge's saved aspect index is rebuilt when a datapack changes it. */
    public static String fingerprint() {
        Map<String, String> sorted = new TreeMap<>();
        BuiltInRegistries.ITEM.getDataMap(FMDataMaps.ASPECT_BONUS).forEach((key, list) -> {
            Map<String, Integer> amounts = new TreeMap<>();
            for (AspectInstance a : list.entries()) {
                amounts.merge(a.aspect().unwrapKey().map(Object::toString).orElse("?"), a.amount(), Integer::sum);
            }
            sorted.put(key.toString(), amounts.toString());
        });
        return Integer.toHexString(sorted.toString().hashCode()) + "/" + sorted.size();
    }
}
