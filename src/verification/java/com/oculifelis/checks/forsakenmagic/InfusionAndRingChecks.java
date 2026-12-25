package com.oculifelis.checks.forsakenmagic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionCraftJob;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.content.research.ResearchGrants;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import com.mojang.logging.LogUtils;
import com.stal111.forbidden_arcanus.common.block.entity.PedestalBlockEntity;
import com.stal111.forbidden_arcanus.common.block.pedestal.effect.PedestalEffectTrigger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.slf4j.Logger;

/** Components on darkstone pedestals, and the two rings made from the same items. */
public final class InfusionAndRingChecks {
    private static final Logger LOG = LogUtils.getLogger();
    static final String DARKSTONE = "darkstone_component_used_once";
    /** The pull takes six matrix cycles and the finish three more, so this one needs longer than the others. */
    static final int DARKSTONE_TICKS = 400;
    static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put(DARKSTONE, InfusionAndRingChecks::darkstoneComponent);
        TESTS.put("gluttony_and_nutrition_rings_both_craft", InfusionAndRingChecks::ringGrids);
    }

    private InfusionAndRingChecks() {
    }

    private static Block block(String id) {
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
        if (block == net.minecraft.world.level.block.Blocks.AIR) {
            throw new IllegalStateException("no block " + id);
        }
        return block;
    }

    private static ItemStack stack(String id) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
        if (stack.isEmpty()) {
            throw new IllegalStateException("no item " + id);
        }
        return stack;
    }

    /**
     * A running infusion that needs one apple, with an apple on each of two darkstone pedestals and none anywhere else:
     * it ends with the result in the middle and exactly one apple gone.
     */
    static void darkstoneComponent(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos altar = new BlockPos(1, 0, 1);
        BlockPos matrixAt = altar.above(2);
        List<BlockPos> sides = List.of(altar.west(), altar.east());
        h.setBlock(altar, block("thaumaturge:pedestal_arcane"));
        for (BlockPos corner : List.of(altar.west().north(), altar.west().south(), altar.east().north(), altar.east().south())) {
            h.setBlock(corner, block("thaumaturge:pillar_arcane"));
        }
        for (BlockPos side : sides) {
            h.setBlock(side, block("forbidden_arcanus:darkstone_pedestal"));
            darkstone(h, side).setStack(new ItemStack(Items.APPLE), null, PedestalEffectTrigger.PLAYER_PLACE_ITEM);
        }
        h.setBlock(matrixAt, block("thaumaturge:infusion_matrix"));
        BlockEntityPedestal center = (BlockEntityPedestal) level.getBlockEntity(h.absolutePos(altar));
        center.setItem(new ItemStack(Items.STICK));

        BlockEntityInfusionMatrix matrix = (BlockEntityInfusionMatrix) level.getBlockEntity(h.absolutePos(matrixAt));
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        saved.putBoolean("Active", true);
        saved.putFloat("Stability", 25.0F);
        saved.store("Job", InfusionCraftJob.CODEC, new InfusionCraftJob(List.of(new ItemStack(Items.APPLE)), AspectList.EMPTY,
                AspectList.EMPTY, new ItemStack(Items.DIAMOND), new ItemStack(Items.STICK), 0, Optional.empty()));
        matrix.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
        h.assertTrue(matrix.isActive() && matrix.isCrafting(), "the infusion is running");

        h.succeedWhen(() -> {
            int apples = 0;
            for (BlockPos side : sides) {
                ItemStack held = darkstone(h, side).getStack();
                if (held.is(Items.APPLE)) {
                    apples += held.getCount();
                }
            }
            h.assertTrue(center.getItem().is(Items.DIAMOND) && !matrix.isCrafting(),
                    "the infusion finishes; middle " + center.getItem() + ", apples left " + apples);
            h.assertTrue(apples == 1, "exactly one apple is used, " + apples + " of 2 left");
            LOG.info("CHECKS forsakenmagic darkstone infusion: finished, one of two apples used");
        });
    }

    private static PedestalBlockEntity darkstone(GameTestHelper h, BlockPos at) {
        return (PedestalBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
    }

    /** With every research known, each ring's grid gives that ring and nothing else, and its research page names that recipe. */
    static void ringGrids(GameTestHelper h) {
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
        for (var holder : h.getLevel().recipeAccess().recipeMap().byType(TTRecipeTypes.ARCANE.get())) {
            if (holder.value().matches(input, h.getLevel()) && holder.value().doesPassGate(p)) {
                made.add(holder.id().identifier() + " -> " + BuiltInRegistries.ITEM.getKey(holder.value().assemble(input).getItem()));
            }
        }
        h.assertTrue(made.equals(List.of("forsakenmagic:arcane/" + name + " -> forsakenmagic:" + name)), name + " grid gives only that ring, got " + made);
        var file = Identifier.parse("forsakenmagic:thaumaturge/research_entry/" + research + ".json");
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
