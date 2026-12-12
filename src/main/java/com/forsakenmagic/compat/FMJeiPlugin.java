package com.forsakenmagic.compat;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMDataMaps;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.item.MobCrystalItem;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/**
 * JEI: a Wrath Cage category from the synced {@code cage_aspect} data map (the bound mob crystal and the essentia that
 * fuels it best), and information pages for the items that work in the world, reusing their research text. Arcane,
 * crucible and infusion recipes are Thaumaturge's types and the Neo Vitae ones are Neo Vitae's. Loaded only with JEI.
 */
@JeiPlugin
public final class FMJeiPlugin implements IModPlugin {
    record Cage(EntityType<?> mob, Holder<IAspect> fuel, boolean tainted) {
    }

    static final RecipeType<Cage> WRATH_CAGE = RecipeType.create(ForsakenMagic.MODID, "wrath_cage", Cage.class);

    /** Item -> the research entry whose second page explains it. */
    private static final Map<String, String> INFO = Map.ofEntries(
            Map.entry("wrath_shard", "forsakenmagic_basics"), Map.entry("envy_shard", "forsakenmagic_basics"),
            Map.entry("pride_shard", "forsakenmagic_basics"), Map.entry("lust_shard", "forsakenmagic_basics"),
            Map.entry("sloth_shard", "forsakenmagic_basics"), Map.entry("greed_shard", "forsakenmagic_basics"),
            Map.entry("gluttony_shard", "forsakenmagic_basics"), Map.entry("taint_shard", "taint_shovel"),
            Map.entry("tainted_blood_shard", "blood_seal"), Map.entry("emerald_nugget", "emerald_nugget"),
            Map.entry("umbral_bush", "ink_flower"), Map.entry("ink_flower", "ink_flower"),
            Map.entry("taint_sapling", "taint_tree"), Map.entry("taint_log", "taint_tree"),
            Map.entry("taint_leaves", "taint_tree"), Map.entry("taint_fruit", "taint_tree"),
            Map.entry("taint_charcoal", "taint_tree"), Map.entry("taint_stone", "taint_stone"),
            Map.entry("taint_stone_bricks", "taint_stone"), Map.entry("black_ink", "ink_flower"),
            Map.entry("arcane_cake", "arcane_cake"), Map.entry("wrath_cage", "wrath_cage"),
            Map.entry("mob_crystal", "wrath_cage"), Map.entry("diabolist_fork", "diabolist_fork"),
            Map.entry("morph_pickaxe", "morph_tools"), Map.entry("morph_axe", "morph_tools"),
            Map.entry("morph_shovel", "morph_tools"), Map.entry("morph_sword", "morph_tools"),
            Map.entry("taint_shovel", "taint_shovel"), Map.entry("taint_pickaxe", "taint_pickaxe"),
            Map.entry("skull_axe", "skull_axe"), Map.entry("riding_crop", "riding_crop"),
            Map.entry("sub_collar", "sub_collar"), Map.entry("ring_nutrition", "ring_nutrition"),
            Map.entry("ring_wrath", "sin_rings"), Map.entry("ring_envy", "sin_rings"), Map.entry("ring_pride", "sin_rings"), Map.entry("ring_lust", "sin_rings"),
            Map.entry("ring_sloth", "sin_rings"), Map.entry("ring_greed", "sin_rings"), Map.entry("ring_gluttony", "sin_rings"), Map.entry("reaper_of_sins", "reaper_of_sins"),
            Map.entry("crystalwell", "crystalwell"), Map.entry("primewell", "primewell"),
            Map.entry("corrupted_primewell", "hephaestus_rites"),
            Map.entry("bloodwell", "bloodwell"), Map.entry("boundwell", "bloodwell"),
            Map.entry("eldritch_orb", "eldritch_orb"), Map.entry("wand_rod_blood_inert", "rod_blood"));

    @Override
    public ResourceLocation getPluginUid() {
        return ForsakenMagic.id("jei");
    }

    /** Mob crystals differ only by their mob and taint, so JEI keeps each imprint apart. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        if (!FMCompat.on("jei")) {
            return;
        }
        registration.registerSubtypeInterpreter(FMRegistry.MOB_CRYSTAL.get(), new ISubtypeInterpreter<ItemStack>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) {
                ResourceLocation mob = stack.get(FMComponents.MOB.get());
                return mob == null ? null : mob + (MobCrystalItem.isTainted(stack) ? "/tainted" : "");
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                Object data = getSubtypeData(stack, context);
                return data == null ? "" : data.toString();
            }
        });
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        if (!FMCompat.on("jei")) {
            return;
        }
        registration.addRecipeCategories(new WrathCageCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (!FMCompat.on("jei")) {
            return;
        }
        registration.addRecipeCatalyst(new ItemStack(FMBlocks.WRATH_CAGE.get()), WRATH_CAGE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (!FMCompat.on("jei")) {
            return;
        }
        List<Cage> cages = new ArrayList<>();
        var level = Minecraft.getInstance().level;
        if (level != null) {
            HolderLookup.RegistryLookup<IAspect> aspects = level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY);
            for (var map : List.of(FMDataMaps.CAGE_ASPECT, FMDataMaps.TAINTED_CAGE_ASPECT)) {
                boolean tainted = map == FMDataMaps.TAINTED_CAGE_ASPECT;
                BuiltInRegistries.ENTITY_TYPE.getDataMap(map).forEach((mob, aspect) ->
                        BuiltInRegistries.ENTITY_TYPE.getOptional(mob).ifPresent(type ->
                                aspects.get(aspect).ifPresent(fuel -> cages.add(new Cage(type, fuel, tainted)))));
            }
        }
        cages.sort((a, b) -> BuiltInRegistries.ENTITY_TYPE.getKey(a.mob()).compareTo(BuiltInRegistries.ENTITY_TYPE.getKey(b.mob())));
        registration.addRecipes(WRATH_CAGE, cages);
        INFO.forEach((name, research) -> BuiltInRegistries.ITEM.getOptional(ForsakenMagic.id(name)).ifPresent(item ->
                registration.addIngredientInfo(item, Component.translatable("research.forsakenmagic." + research + ".stage_1"))));
    }

    private static final class WrathCageCategory extends AbstractRecipeCategory<Cage> {
        WrathCageCategory(IGuiHelper gui) {
            super(WRATH_CAGE, Component.translatable("jei.forsakenmagic.wrath_cage"), gui.createDrawableItemLike(FMBlocks.WRATH_CAGE.get()), 150, 46);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Cage recipe, IFocusGroup focuses) {
            builder.addInputSlot(4, 4).setStandardSlotBackground().addItemStack(MobCrystalItem.of(FMRegistry.MOB_CRYSTAL.get(), recipe.mob(), recipe.tainted()));
            builder.addInputSlot(24, 4).setStandardSlotBackground().addItemStack(EssentiaCrystalAccess.create(recipe.fuel(), 1));
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, Cage recipe, IFocusGroup focuses) {
            builder.addText(Component.translatable("jei.forsakenmagic.wrath_cage.spawns", MobCrystalItem.mobName(recipe.mob(), recipe.tainted())), 106, 10)
                    .setPosition(46, 8).setColor(0xFF404040);
            ResourceKey<IAspect> key = recipe.fuel().unwrapKey().orElseThrow();
            builder.addText(Component.translatable("jei.forsakenmagic.wrath_cage.fuel",
                    Component.translatable("aspect." + key.location().getNamespace() + "." + key.location().getPath())), 146, 10)
                    .setPosition(4, 28).setColor(0xFF707070);
        }
    }
}
