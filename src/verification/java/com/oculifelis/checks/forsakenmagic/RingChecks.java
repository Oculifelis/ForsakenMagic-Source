package com.oculifelis.checks.forsakenmagic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.content.research.ResearchGrants;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** The two rings made from the same items. */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class RingChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;

    private RingChecks() {
    }

    private static ItemStack stack(String id) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
        if (stack.isEmpty()) {
            throw new IllegalStateException("no item " + id);
        }
        return stack;
    }

    /** With every research known, each ring's grid gives that ring and nothing else, and its research page names that recipe. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "ring_grids", timeoutTicks = 100)
    public static void gluttonyAndNutritionRingsBothCraft(GameTestHelper h) {
        ItemStack none = ItemStack.EMPTY;
        ItemStack shard = stack("forsakenmagic:gluttony_shard");
        ItemStack ring = stack("thaumaturge:ring_mundane");
        ItemStack gem = new ItemStack(Items.DIAMOND);
        ServerPlayer p = HotfixChecks.player(h, new BlockPos(1, 1, 1));
        try {
            ResearchGrants.grantAll(p);
            only(h, p, "ring_gluttony", "sin_rings", List.of(none, shard, none, shard, ring, shard, none, gem, none));
            only(h, p, "ring_nutrition", "ring_nutrition", List.of(none, gem, none, shard, ring, shard, none, shard, none));
        } finally {
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    private static void only(GameTestHelper h, ServerPlayer p, String name, String research, List<ItemStack> grid) {
        var input = ArcaneCraftingInput.of(3, 3, grid);
        List<String> made = new ArrayList<>();
        for (var holder : h.getLevel().getRecipeManager().getAllRecipesFor(TTRecipeTypes.ARCANE.get())) {
            if (holder.value().matches(input, h.getLevel()) && holder.value().doesPassGate(p)) {
                made.add(holder.id() + " -> " + BuiltInRegistries.ITEM.getKey(holder.value().assemble(input, h.getLevel().registryAccess()).getItem()));
            }
        }
        h.assertTrue(made.equals(List.of("forsakenmagic:arcane/" + name + " -> forsakenmagic:" + name)), name + " grid gives only that ring, got " + made);
        var file = ResourceLocation.parse("forsakenmagic:thaumaturge/research_entry/" + research + ".json");
        JsonObject entry;
        try (var reader = h.getLevel().getServer().getResourceManager().getResourceOrThrow(file).openAsReader()) {
            entry = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        h.assertTrue(entry.get("stages").toString().contains("\"forsakenmagic:arcane/" + name + "\""), "the " + research + " page shows arcane/" + name);
        LOG.info("CHECKS forsakenmagic ring grid: {}", made);
    }
}
