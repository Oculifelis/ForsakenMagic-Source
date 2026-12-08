package com.forsakenmagic.block;

import com.forsakenmagic.ForsakenMagic;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** The three dragon elements a Wyrmheart Brazier, heart pillar, heart smelter or golem heart core carries. */
public enum HeartElement {
    FIRE,
    ICE,
    LIGHTNING;

    private final TagKey<Item> fuel = TagKey.create(Registries.ITEM, ForsakenMagic.id("wyrmheart_fuel/" + id()));

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Items a brazier of this element burns (dragon hearts by default; data). */
    public TagKey<Item> fuel() {
        return fuel;
    }
}
