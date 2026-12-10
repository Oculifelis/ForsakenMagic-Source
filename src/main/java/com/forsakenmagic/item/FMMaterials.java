package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;

/**
 * Tool materials. FM built its tools on TC4's materials: elemental (harvest 3, 1500 uses, speed 10, +3 damage, enchantability
 * 18), thaumium (400, 7, +2, 22) and wood. Harvest levels above 3 mine everything, so those use the netherite tier. Each
 * material repairs with what the original accepted, listed in an item tag.
 */
public final class FMMaterials {
    /** Taint shovel and pickaxe, Axe of the Skulltaker: elemental numbers, repaired with thaumium. */
    public static final Tier TAINTED = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 1500, 10.0F, 3.0F, 18,
            repair("repairs_thaumium"));
    /** Ichorium Skulltaker (Thaumaturgic Tinkerer compat): Tinkerer's ichorium numbers, repaired with ichorium ingots. */
    public static final Tier ICHORIUM = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2500, 10.0F, 4.0F, 25,
            repair("repairs_ichorium"));
    /** Morphic tools: elemental numbers, repaired with envy shards. */
    public static final Tier MORPHIC = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 1500, 10.0F, 3.0F, 18,
            repair("repairs_morphic"));
    /** Diabolist fork: thaumium numbers, repaired with quartz. */
    public static final Tier FORK = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 400, 7.0F, 2.0F, 22,
            repair("repairs_fork"));
    /** Riding crop: wood numbers, repaired with leather. */
    public static final Tier CROP = new SimpleTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 59, 2.0F, 0.0F, 15,
            repair("repairs_crop"));
    /** Demonic whips (new, 0.18): stone-tool uses, repaired with leather. */
    public static final Tier DEMONIC_WHIP = new SimpleTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 250, 2.0F, 0.0F, 15,
            repair("repairs_demonic_whip"));

    /**
     * Rapier of the Strix: FM's BLOODSUCKER material (harvest 3, 700 uses, speed 10, -3 damage, enchantability 18). TC4 had
     * no attack cooldown, so the rapier's speed came from shortening its victims' hurt time; here it also swings fast.
     * Repaired with a primal charm, as the original was.
     */
    public static final Tier BLOODSUCKER = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 700, 10.0F, 0.0F, 18,
            repair("repairs_rapier"));

    private FMMaterials() {
    }

    private static java.util.function.Supplier<Ingredient> repair(String name) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ForsakenMagic.id(name));
        return () -> Ingredient.of(tag);
    }
}
