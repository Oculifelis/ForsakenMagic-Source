package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Vice robes (new, 0.18; full sets 0.19): hood, robe, leggings and boots per sin (8 armour for the set), a little sturdier
 * than leather and well enchantable, mended with wool. Each sin has one armour material, forsakenmagic:robe_&lt;sin&gt;, shared
 * by its four pieces: textures/models/armor/robe_&lt;sin&gt;_layer_1.png (128x64: hood, robe and boots, drawn on
 * client/ViceRobeModels) and robe_&lt;sin&gt;_layer_2.png (64x32, vanilla leggings).
 */
public final class FMArmor {
    /** Durability multiplier (leather 5, chain 15): a chest robe takes 192 hits. */
    public static final int ROBE_DURABILITY = 12;

    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ForsakenMagic.MODID);

    private FMArmor() {
    }

    private static final Map<String, DeferredHolder<ArmorMaterial, ArmorMaterial>> BY_SIN = new java.util.HashMap<>();

    /** The material of every piece of the {@code sin} set, registered on first ask (class init of FMRegistry). */
    public static DeferredHolder<ArmorMaterial, ArmorMaterial> robe(String sin) {
        return BY_SIN.computeIfAbsent(sin, s -> MATERIALS.register("robe_" + s, () -> {
            Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
            for (ArmorItem.Type type : ArmorItem.Type.values()) {
                defense.put(type, type == ArmorItem.Type.CHESTPLATE ? 4 : type == ArmorItem.Type.LEGGINGS ? 2 : 1);
            }
            TagKey<Item> repair = TagKey.create(Registries.ITEM, ForsakenMagic.id("repairs_vice_robe"));
            return new ArmorMaterial(defense, 20, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(repair),
                    List.of(new ArmorMaterial.Layer(ForsakenMagic.id("robe_" + sin))), 0.0F, 0.0F);
        }));
    }

    public static void register(IEventBus bus) {
        MATERIALS.register(bus);
    }
}
