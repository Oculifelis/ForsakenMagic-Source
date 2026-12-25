package com.forsakenmagic.compat;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * FM ItemRingNutrition and ItemSubCollar were Botania-cosmetic-attachable: a Botania cosmetic crafted onto the Ring of
 * Nutrition or the Sub Collar is worn over it, and crafting the ring alone takes the cosmetic back off. Registered only while Botania (either one) is loaded;
 * the cosmetic test comes from that Botania's CosmeticBauble.
 */
public final class RingCosmetic extends CustomRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ForsakenMagic.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RingCosmetic>> ATTACH =
            SERIALIZERS.register("ring_cosmetic_attach", () -> new SimpleCraftingRecipeSerializer<>(c -> new RingCosmetic(c, true)));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RingCosmetic>> REMOVE =
            SERIALIZERS.register("ring_cosmetic_remove", () -> new SimpleCraftingRecipeSerializer<>(c -> new RingCosmetic(c, false)));

    private static Predicate<ItemStack> cosmetic = s -> false;
    private final boolean attach;

    private RingCosmetic(CraftingBookCategory category, boolean attach) {
        super(category);
        this.attach = attach;
    }

    public static void register(IEventBus bus, Predicate<ItemStack> isCosmetic) {
        cosmetic = isCosmetic;
        SERIALIZERS.register(bus);
    }

    /** The cosmetic worn over a ring or collar, or empty. */
    public static ItemStack of(ItemStack stack) {
        var held = stack.get(FMComponents.COSMETIC.get());
        return held == null ? ItemStack.EMPTY : held.copyOne();
    }

    private static boolean ring(ItemStack s) {
        return s.is(FMRegistry.RING_NUTRITION.get()) || s.is(FMRegistry.SUB_COLLAR.get());
    }

    /** Slot of the ring, or -1 when the grid is not this recipe. */
    private int find(CraftingInput input) {
        int ring = -1;
        int other = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (ring(s) && ring < 0) {
                ring = i;
            } else if (attach && other == 0 && cosmetic.test(s)) {
                other++;
            } else {
                return -1;
            }
        }
        if (ring < 0) {
            return -1;
        }
        boolean has = input.getItem(ring).has(FMComponents.COSMETIC.get());
        return attach ? (other == 1 && !has ? ring : -1) : (has ? ring : -1);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return find(input) >= 0;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        int slot = find(input);
        if (slot < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack out = input.getItem(slot).copyWithCount(1);
        if (!attach) {
            out.remove(FMComponents.COSMETIC.get());
            return out;
        }
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (i != slot && !s.isEmpty()) {
                out.set(FMComponents.COSMETIC.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(s.copyWithCount(1))));
            }
        }
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = super.getRemainingItems(input);
        int slot = attach ? -1 : find(input);
        if (slot >= 0) {
            left.set(slot, of(input.getItem(slot)));
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= (attach ? 2 : 1);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return attach ? ATTACH.get() : REMOVE.get();
    }
}
