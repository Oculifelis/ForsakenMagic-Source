package com.oculifelis.checks.forsakenmagic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Development checks loaded from the verification source set, separate from the ordinary mod jar. */
@Mod(VerificationChecks.ID)
public final class VerificationChecks {
    public static final String ID = "forsakenmagic_checks";
    private static final String TARGET = "forsakenmagic";
    private static final Logger LOG = LogUtils.getLogger();
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, ID);
    private static final List<String> TESTS = List.of("registered_items_have_names_and_models", "recipe_resources_load", "vice_robe_sets",
            "thaumic_twilight_overlap", "scepter_core_casts_free", "echo_never_copies_gear", "crushing_soulfire_respect_claims",
            "disarm_respects_pvp");
    static {
        FUNCTIONS.register(TESTS.get(0), () -> VerificationChecks::items);
        FUNCTIONS.register(TESTS.get(1), () -> VerificationChecks::recipes);
        FUNCTIONS.register(TESTS.get(2), () -> VerificationChecks::robes);
        FUNCTIONS.register(TESTS.get(3), () -> VerificationChecks::twilightOverlap);
        FUNCTIONS.register(TESTS.get(4), () -> HotfixChecks::freeCast);
        FUNCTIONS.register(TESTS.get(5), () -> HotfixChecks::echoNeverCopiesGear);
        FUNCTIONS.register(TESTS.get(6), () -> HotfixChecks::crushingSoulfireRespectClaims);
        FUNCTIONS.register(TESTS.get(7), () -> HotfixChecks::disarmRespectsPvp);
    }

    public VerificationChecks(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(VerificationChecks::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (String name : TESTS) {
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
            event.registerTest(id(name), new FunctionGameTestInstance(function, new TestData<>(environment, id("arena"), 40, 0, true)));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static JsonObject asset(String path) {
        try (InputStream stream = com.forsakenmagic.ForsakenMagic.class.getResourceAsStream("/assets/" + TARGET + "/" + path)) {
            if (stream == null) throw new IllegalStateException("Missing asset " + TARGET + ":" + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(path, ex);
        }
    }

    private static void items(GameTestHelper h) {
        JsonObject lang = asset("lang/en_us.json");
        int count = 0;
        for (var item : BuiltInRegistries.ITEM) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (!TARGET.equals(key.getNamespace())) continue;
            String description = item.getDescriptionId();
            h.assertTrue(lang.has(description) && !lang.get(description).getAsString().isBlank(), "English name for " + key + " (" + description + ")");
            JsonObject model = asset("items/" + key.getPath() + ".json");
            h.assertTrue(model.has("model"), "Item model definition for " + key);
            count++;
        }
        h.assertTrue(count > 0, "The mod registers items");
        LOG.info("CHECKS {} item registry, English names and model definitions: {} checked", TARGET, count);
        h.succeed();
    }

    private static void recipes(GameTestHelper h) {
        var manager = h.getLevel().getServer().getRecipeManager();
        int required = 0, conditionalLoaded = 0, conditionalAbsent = 0;
        var resources = h.getLevel().getServer().getResourceManager().listResources("recipe", key -> TARGET.equals(key.getNamespace()) && key.getPath().endsWith(".json"));
        for (var entry : resources.entrySet()) {
            Identifier file = entry.getKey();
            JsonObject json;
            try (var reader = entry.getValue().openAsReader()) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(file.toString(), ex);
            }
            String path = file.getPath().substring("recipe/".length(), file.getPath().length() - ".json".length());
            var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(TARGET, path));
            boolean loaded = manager.byKey(key).isPresent();
            if (json.has("neoforge:conditions")) {
                if (loaded) conditionalLoaded++; else conditionalAbsent++;
            } else {
                h.assertTrue(loaded, "Recipe decoded and loaded: " + file);
                required++;
            }
        }
        h.assertTrue(required > 0, "The mod has unconditional recipes to verify");
        LOG.info("CHECKS {} recipes: {} required loaded, {} conditional loaded, {} conditional absent (conditions left to the loader)", TARGET, required, conditionalLoaded, conditionalAbsent);
        h.succeed();
    }

    private static final String[] SINS = {"wrath", "envy", "gluttony", "greed", "lust", "pride", "sloth"};
    private static final String[] PIECES = {"hood", "robe", "leggings", "boots"};
    private static final net.minecraft.world.entity.EquipmentSlot[] SLOTS = {net.minecraft.world.entity.EquipmentSlot.HEAD,
            net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};

    /** Translation keys of a tooltip line and its translatable arguments. */
    private static void keys(net.minecraft.network.chat.Component c, java.util.Set<String> out) {
        if (c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t) {
            out.add(t.getKey());
        }
        for (var sib : c.getSiblings()) keys(sib, out);
    }

    /** Vice robe sets: every piece exists, goes in its armour slot, carries its share of the 3% discount and shows the
     * discount line; only the robe shows its sin perk line, and every line has English text. */
    private static void robes(GameTestHelper h) {
        JsonObject lang = asset("lang/en_us.json");
        java.util.Map<String, net.minecraft.world.item.Item> items = new java.util.HashMap<>();
        for (var item : BuiltInRegistries.ITEM) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (TARGET.equals(key.getNamespace())) items.put(key.getPath(), item);
        }
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        int lines = 0;
        for (String sin : SINS) {
            double total = 0;
            for (int i = 0; i < PIECES.length; i++) {
                String path = PIECES[i] + "_" + sin;
                var item = items.get(path);
                h.assertTrue(item != null, "Vice robe piece registered: " + path);
                var stack = item.getDefaultInstance();
                h.assertTrue(player.getEquipmentSlotForItem(stack) == SLOTS[i], path + " equips to " + SLOTS[i] + ", not " + player.getEquipmentSlotForItem(stack));
                var d = stack.typeHolder().getData(com.fundamentum.compat.discount.AspectDiscounts.ITEM_MAP);
                h.assertTrue(d != null && !d.aspects().isEmpty(), path + " has a vis discount");
                for (float v : d.aspects().values()) total += v;
                List<net.minecraft.network.chat.Component> tip = new java.util.ArrayList<>();
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.ItemTooltipEvent(stack, player, tip,
                        net.minecraft.world.item.TooltipFlag.NORMAL, net.minecraft.world.item.Item.TooltipContext.of(h.getLevel())));
                java.util.Set<String> keys = new java.util.HashSet<>();
                for (var c : tip) keys(c, keys);
                h.assertTrue(keys.contains("tooltip.forsakenmagic.aspect_discount"), path + " tooltip shows its vis discount, got " + keys);
                String perk = "tooltip.forsakenmagic.robe_perk." + sin;
                h.assertTrue(keys.contains(perk) == PIECES[i].equals("robe"), path + (PIECES[i].equals("robe") ? " tooltip shows " : " tooltip does not show ") + perk + ", got " + keys);
                for (String k : keys) {
                    if (k.startsWith("tooltip.forsakenmagic.")) h.assertTrue(lang.has(k) && !lang.get(k).getAsString().isBlank(), "English text for " + k);
                }
                lines += tip.size();
            }
            h.assertTrue(Math.abs(total - 3.0) < 1.0E-4, "the " + sin + " set saves 3% vis in total, got " + total);
        }
        LOG.info("CHECKS {} vice robe sets: {} sets, {} pieces, {} tooltip lines checked", TARGET, SINS.length, SINS.length * PIECES.length, lines);
        h.succeed();
    }

    private static final String[] TWILIGHT_OVERLAP = {"carminite_ghastguard", "carminite_ghastling", "dwarf_rabbit",
            "king_spider", "lich", "pinch_beetle", "ur_ghast"};

    /** With Thaumic Twilight loaded (and its compat switch on) its aspects and Transformation Powder result win the
     * entries both mods set, and our Fiery and Knightmetal caps take the "(Forsaken Magic)" name; without it, ours. */
    private static void twilightOverlap(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("twilightforest")) {
            LOG.info("CHECKS {} Thaumic Twilight overlap: Twilight Forest absent, nothing to check", TARGET);
            h.succeed();
            return;
        }
        boolean yield = com.forsakenmagic.compat.FMCompat.enabled("thaumictwilight");
        Identifier crepusculum = Identifier.fromNamespaceAndPath("thaumictwilight", "crepusculum");
        for (String mob : TWILIGHT_OVERLAP) {
            var holder = BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("twilightforest", mob)).orElseThrow();
            var list = holder.getData(com.leclowndu93150.thaumaturge.api.aspect.AspectDataMaps.ENTITY_ASPECTS);
            h.assertTrue(list != null, "twilightforest:" + mob + " has entity aspects");
            boolean theirs = list.aspects().stream().anyMatch(a -> a.is(crepusculum));
            h.assertTrue(theirs == yield, "twilightforest:" + mob + (yield ? " uses Thaumic Twilight's aspects" : " uses ours"));
        }
        var powder = net.neoforged.neoforge.registries.RegistryManager.getDataMap(Registries.ENTITY_TYPE,
                Identifier.fromNamespaceAndPath("twilightforest", "transformation_powder"));
        h.assertTrue(powder != null, "Transformation Powder data map exists");
        String to = String.valueOf(BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("thaumaturge", "brainy_zombie"))
                .orElseThrow().getData(powder));
        h.assertTrue(yield ? to.contains("loyal_zombie") : to.contains("zombie") && !to.contains("loyal_zombie"),
                "Brainy zombie powder result " + (yield ? "is Thaumic Twilight's" : "is ours") + ", got " + to);
        JsonObject lang = asset("lang/en_us.json");
        for (var cap : List.of(com.forsakenmagic.FMRegistry.WAND_CAP_FIERY, com.forsakenmagic.FMRegistry.WAND_CAP_KNIGHTMETAL)) {
            var name = new net.minecraft.world.item.ItemStack(cap.get()).getHoverName();
            String key = name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
            h.assertTrue(key.endsWith(".thaumictwilight") == yield && lang.has(key), cap.getId() + " name key " + key);
        }
        LOG.info("CHECKS {} Thaumic Twilight overlap: yield={}, {} mobs, powder, 2 cap names checked", TARGET, yield, TWILIGHT_OVERLAP.length);
        h.succeed();
    }
}
