package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Vice robes (new, 0.18): one chest-slot robe per sin, a little sturdier than leather and well enchantable, mended with
 * wool. Each sin has its own equipment asset, assets/forsakenmagic/equipment/robe_&lt;sin&gt;.json, which a resource pack can
 * point at its own worn texture; by default it is textures/entity/equipment/humanoid/robe_&lt;sin&gt;.png (tools/robe_worn.py).
 */
public final class FMArmor {
    /** Durability multiplier (leather 5, chain 15): a chest robe takes 192 hits. */
    public static final int ROBE_DURABILITY = 12;
    private static final TagKey<Item> ROBE_REPAIR = TagKey.create(Registries.ITEM, ForsakenMagic.id("repairs_vice_robe"));

    private FMArmor() {
    }

    /** The robe material for {@code sin}, worn as forsakenmagic:robe_&lt;sin&gt;. */
    public static ArmorMaterial robe(String sin) {
        Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
        for (ArmorType type : ArmorType.values()) {
            defense.put(type, type == ArmorType.CHESTPLATE ? 4 : 1);
        }
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, ForsakenMagic.id("robe_" + sin));
        return new ArmorMaterial(ROBE_DURABILITY, defense, 20, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, ROBE_REPAIR, asset);
    }
}
