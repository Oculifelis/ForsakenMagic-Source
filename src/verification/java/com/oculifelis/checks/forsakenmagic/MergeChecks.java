package com.oculifelis.checks.forsakenmagic;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Checks for the 0.21.0 work of 2026-12-22: saved data from older builds, retired shards, the Corpus aspect and drops. */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class MergeChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;
    private static final String FLOOR = "totem_floor";

    private MergeChecks() {
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** A stack read from the text it was saved as. */
    private static ItemStack saved(GameTestHelper h, String snbt) {
        try {
            CompoundTag tag = TagParser.parseTag(snbt);
            return ItemStack.parse(h.getLevel().registryAccess(), tag).orElse(ItemStack.EMPTY);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(snbt, e);
        }
    }

    /** Wands and loose parts saved by 0.19.0 and older with the Ars Magica parts this version no longer has. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_saves", timeoutTicks = 100)
    public static void oldWandParts(GameTestHelper h) {
        String[][] wands = {
                // saved cap, saved rod, cap now, rod now
                {"thaumaturge:gold", "forsakenmagic:witchwood", "thaumaturge:gold", "forsakenmagic:infernal"},
                {"forsakenmagic:vinteum", "forsakenmagic:witchwood_staff", "thaumaturge:thaumium", "thaumaturge:silverwood_staff"},
                {"forsakenmagic:sunstone", "forbidden:witchwood", "thaumaturge:gold", "forsakenmagic:infernal"},
                {"forbidden:vinteum", "thaumaturge:silverwood", "thaumaturge:thaumium", "thaumaturge:silverwood"}};
        for (String[] w : wands) {
            ItemStack wand = saved(h, "{id:\"thaumaturge:wand\",count:1,components:{\"thaumaturge:wand_parts\":{cap:\"" + w[0] + "\",rod:\"" + w[1] + "\"}}}");
            WandParts parts = wand.get(TTDataComponents.WAND_PARTS.get());
            h.assertTrue(parts != null, "wand saved with " + w[0] + " and " + w[1] + " keeps its parts, got " + wand.getComponentsPatch());
            String cap = String.valueOf(TTWandParts.caps().getKey(parts.cap()));
            String rod = String.valueOf(TTWandParts.rods().getKey(parts.rod()));
            h.assertTrue(cap.equals(w[2]) && rod.equals(w[3]), "wand saved with " + w[0] + " and " + w[1] + " reads " + cap + " and " + rod);
        }
        for (String rod : new String[]{"wand_rod_witchwood", "staff_rod_witchwood"}) {
            h.assertTrue(saved(h, "{id:\"forsakenmagic:" + rod + "\",count:1}").getItem() instanceof ItemWandRod, rod + " still reads as a core");
        }
        for (String cap : new String[]{"wand_cap_vinteum", "wand_cap_sunstone"}) {
            h.assertTrue(saved(h, "{id:\"forsakenmagic:" + cap + "\",count:1}").getItem() instanceof ItemWandCap, cap + " still reads as a cap");
        }
        // A ring dressed with a cosmetic from a Botania that is gone keeps everything but the cosmetic.
        ItemStack ring = saved(h, "{id:\"forsakenmagic:ring_nutrition\",count:1,components:{\"forsakenmagic:cosmetic\":[{slot:0,item:{id:\"botania:gone\",count:1}}],\"minecraft:custom_name\":'\"Mine\"'}}");
        h.assertTrue(ring.is(item("forsakenmagic:ring_nutrition")) && ring.getHoverName().getString().equals("Mine"),
                "ring survives a cosmetic that no longer exists, got " + ring);
        LOG.info("[MergeChecks] old wand parts: {} wands and 4 loose parts keep a core and caps", wands.length);
        h.succeed();
    }

    private static int amount(GameTestHelper h, AspectList list, String id) {
        ResourceKey<IAspect> key = ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(id));
        return list == null ? 0 : list.amountOf(key, h.getLevel().registryAccess());
    }

    /** Corpus is Thaumcraft 4's Flesh: Mortuus and Bestia, colour EE478D. Luxuria is made from it and meat holds it. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_corpus", timeoutTicks = 100)
    public static void corpusAspect(GameTestHelper h) {
        var aspects = h.getLevel().registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
        IAspect corpus = aspects.getHolder(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse("forsakenmagic:corpus"))).orElseThrow().value();
        IAspect luxuria = aspects.getHolder(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse("forsakenmagic:luxuria"))).orElseThrow().value();
        String parts = corpus.components().stream().map(c -> c.getRegisteredName()).toList().toString();
        h.assertTrue(corpus.color() == 0xEE478D && parts.equals("[thaumaturge:mortuus, thaumaturge:bestia]"), "Corpus is made of " + parts);
        String lust = luxuria.components().stream().map(c -> c.getRegisteredName()).toList().toString();
        h.assertTrue(lust.equals("[forsakenmagic:corpus, thaumaturge:desiderium]"), "Luxuria is made of " + lust);
        for (Object[] row : new Object[][]{{"minecraft:rotten_flesh", 2}, {"minecraft:bone", 1}, {"minecraft:zombie_head", 4}, {"minecraft:cod", 3},
                {"minecraft:beef", 4}, {"minecraft:porkchop", 3}, {"thaumaturge:brain", 2}}) {
            AspectList list = AspectIndexAccess.of(item((String) row[0]));
            h.assertTrue(amount(h, list, "forsakenmagic:corpus") == (int) row[1] && list.size() > 1, row[0] + " holds " + row[1] + " Corpus on top of its own aspects, got " + list);
        }
        h.assertTrue(amount(h, AspectIndexAccess.of(item("minecraft:porkchop")), "forsakenmagic:gula") == 2, "raw porkchop keeps its Gula");
        LOG.info("[MergeChecks] corpus: {}, luxuria {}, 7 items", parts, lust);
        h.succeed();
    }

    /** A wand saves its cap and core by id, so every id a released jar had must still be registered or have an alias. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_saves", timeoutTicks = 100)
    public static void releasedWandParts(GameTestHelper h) {
        com.google.gson.JsonObject released;
        try (var in = MergeChecks.class.getResourceAsStream("/data/forsakenmagic_checks/released_wand_parts.json")) {
            released = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        java.util.List<String> lost = new java.util.ArrayList<>();
        int seen = 0;
        for (var group : java.util.Map.of("rods", TTWandParts.rods(), "caps", TTWandParts.caps(), "items", BuiltInRegistries.ITEM).entrySet()) {
            for (var id : released.getAsJsonArray(group.getKey())) {
                for (String space : new String[]{"forsakenmagic", "forbidden"}) {
                    seen++;
                    if (group.getValue().getHolder(ResourceLocation.fromNamespaceAndPath(space, id.getAsString())).isEmpty()) {
                        lost.add(group.getKey() + " " + space + ":" + id.getAsString());
                    }
                }
            }
        }
        h.assertTrue(seen > 200 && lost.isEmpty(), "every released wand part still loads; add an alias in LegacyIds for " + lost);
        LOG.info("[MergeChecks] released wand parts: {} ids still load", seen);
        h.succeed();
    }

    private static final String[][] SHARDS = {{"wrath_shard", "forsakenmagic:ira"}, {"envy_shard", "forsakenmagic:invidia"}, {"pride_shard", "forsakenmagic:superbia"},
            {"lust_shard", "forsakenmagic:luxuria"}, {"sloth_shard", "forsakenmagic:desidia"}, {"greed_shard", "thaumaturge:desiderium"},
            {"gluttony_shard", "forsakenmagic:gula"}, {"taint_shard", "thaumaturge:vitium"}, {"tainted_blood_shard", "thaumaturge:vitium"}};

    /** Retired shards (0.21.0): an old shard still turns into its crystal, and no menu or recipe viewer lists it. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_shards", timeoutTicks = 100)
    public static void oldShards(GameTestHelper h) {
        var tab = com.forsakenmagic.FMRegistry.TAB.get();
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(h.getLevel().enabledFeatures(), true, h.getLevel().registryAccess()));
        h.assertTrue(tab.getIconItem().is(item("forsakenmagic:skull_axe")), "the creative tab shows the Skulltaker Axe");
        var hidden = net.minecraft.tags.ItemTags.create(ResourceLocation.parse("c:hidden_from_recipe_viewers"));
        for (String[] row : SHARDS) {
            Item shard = item("forsakenmagic:" + row[0]);
            h.assertTrue(shard != net.minecraft.world.item.Items.AIR, row[0] + " stays registered");
            h.assertTrue(tab.getDisplayItems().stream().noneMatch(s -> s.is(shard)), row[0] + " is not in the creative tab");
            h.assertTrue(new net.minecraft.world.item.ItemStack(shard).is(hidden), row[0] + " is hidden from recipe viewers");
            var in = net.minecraft.world.item.crafting.CraftingInput.of(1, 1, java.util.List.of(new net.minecraft.world.item.ItemStack(shard)));
            var out = h.getLevel().getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, h.getLevel())
                    .map(r -> r.value().assemble(in, h.getLevel().registryAccess())).orElse(net.minecraft.world.item.ItemStack.EMPTY);
            var held = com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess.aspect(out);
            h.assertTrue(held != null && held.getRegisteredName().equals(row[1]) && out.getCount() == 1, row[0] + " crafts into a " + row[1] + " crystal, got " + out);
        }
        LOG.info("[MergeChecks] old shards: {} turn into crystals, none listed", SHARDS.length);
        h.succeed();
    }

    /** No data of ours makes a shard, and everything that takes one takes its crystal as well. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_shards", timeoutTicks = 100)
    public static void crystalsReplaceShards(GameTestHelper h) {
        java.util.List<String> bad = new java.util.ArrayList<>();
        int files = 0;
        int uses = 0;
        for (String folder : new String[]{"recipe", "forbidden_arcanus", "loot_table", "villager_trade", "enchantment"}) {
            boolean takes = folder.equals("recipe") || folder.equals("forbidden_arcanus");
            for (var file : h.getLevel().getServer().getResourceManager().listResources(folder, id -> id.getNamespace().equals("forsakenmagic") && id.getPath().endsWith(".json")).entrySet()) {
                com.google.gson.JsonElement json;
                try (var reader = file.getValue().openAsReader()) {
                    json = com.google.gson.JsonParser.parseReader(reader);
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(file.getKey().toString(), e);
                }
                files++;
                if (takes && file.getKey().getPath().endsWith("_shard_to_crystal.json")) {
                    continue;
                }
                uses += shardUses(json, null, takes, file.getKey().toString(), bad);
            }
        }
        h.assertTrue(files > 200 && uses > 100 && bad.isEmpty(), "shards only beside their crystal, never made (" + files + " files, " + uses + " uses), wrong: " + bad);
        LOG.info("[MergeChecks] crystals replace shards: {} files, {} shard uses, all beside their crystal", files, uses);
        h.succeed();
    }

    private static int shardUses(com.google.gson.JsonElement json, com.google.gson.JsonArray children, boolean takes, String file, java.util.List<String> bad) {
        int uses = 0;
        if (json.isJsonObject()) {
            for (var e : json.getAsJsonObject().entrySet()) {
                uses += shardUses(e.getValue(), e.getKey().equals("children") ? e.getValue().getAsJsonArray() : children, takes, file, bad);
            }
        } else if (json.isJsonArray()) {
            for (var e : json.getAsJsonArray()) {
                uses += shardUses(e, children, takes, file, bad);
            }
        } else if (json.isJsonPrimitive()) {
            for (String[] row : SHARDS) {
                if (json.getAsString().equals("forsakenmagic:" + row[0])) {
                    uses++;
                    if (!takes || children == null || !children.toString().contains("{\"aspect\":\"" + row[1] + "\"}")) {
                        bad.add(file + " " + row[0]);
                    }
                }
            }
        }
        return uses;
    }

    /** Witchery compares ritual items by item alone; crystals must still differ by aspect and an old shard counts as its crystal. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_shards", timeoutTicks = 100)
    public static void ritualCrystals(GameTestHelper h) {
        var aspects = h.getLevel().registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
        java.util.function.Function<String, ItemStack> crystal = id -> com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess.create(
                aspects.getHolder(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(id))).orElseThrow(), 1);
        ItemStack envy = crystal.apply("forsakenmagic:invidia");
        h.assertTrue(com.forsakenmagic.compat.WitcheryRituals.sameCrystal(envy, envy.copy()), "an envy crystal is an envy crystal");
        h.assertTrue(!com.forsakenmagic.compat.WitcheryRituals.sameCrystal(envy, crystal.apply("forsakenmagic:ira")), "envy and wrath crystals differ");
        if (com.forsakenmagic.compat.FMCompat.enabled("witchery")) {
            ItemStack shard = new ItemStack(item("forsakenmagic:envy_shard"));
            h.assertTrue(com.forsakenmagic.compat.WitcheryRituals.fits(shard, envy, false), "an old envy shard stands for an envy crystal");
            h.assertTrue(!com.forsakenmagic.compat.WitcheryRituals.fits(shard, crystal.apply("forsakenmagic:ira"), false), "and for no other");
        }
        LOG.info("[MergeChecks] ritual crystals told apart; Witchery loaded: {}", com.forsakenmagic.compat.FMCompat.enabled("witchery"));
        h.succeed();
    }

    private static com.forsakenmagic.loot.WeaponOdds odds(GameTestHelper h, String modifier) {
        try (var in = com.forsakenmagic.ForsakenMagic.class.getResourceAsStream("/data/forsakenmagic/loot_modifiers/" + modifier + ".json")) {
            for (var c : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("conditions")) {
                if (c.getAsJsonObject().get("condition").getAsString().equals("forsakenmagic:weapon_odds")) {
                    var ops = h.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                    return com.forsakenmagic.loot.WeaponOdds.CODEC.codec().parse(ops, c).getOrThrow();
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException(modifier + " has no weapon odds");
    }

    private static net.minecraft.world.item.ItemStack enchanted(GameTestHelper h, Item item, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key, int level) {
        var stack = new net.minecraft.world.item.ItemStack(item);
        stack.enchant(h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key), level);
        return stack;
    }

    /** FM onLivingDrops: wrath + 1 in 61 with the weapon counted, and greed + 1 in 20 only with Looting. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_drops", timeoutTicks = 100)
    public static void originalDropOdds(GameTestHelper h) {
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, new net.minecraft.core.BlockPos(1, 2, 1));
        var blaze = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.BLAZE, new net.minecraft.core.BlockPos(2, 2, 2));
        var wrath = odds(h, "wrath_shard");
        var greed = odds(h, "greed_shard");
        var none = net.minecraft.world.item.ItemStack.EMPTY;
        var iron = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        var sharp = enchanted(h, net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 5);
        var smite = enchanted(h, net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.enchantment.Enchantments.SMITE, 5);
        var fire = enchanted(h, net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT, 2);
        int[] got = {wrath.odds(none, zombie), wrath.odds(iron, zombie), wrath.odds(sharp, zombie), wrath.odds(smite, zombie), wrath.odds(smite, blaze),
                wrath.odds(fire, zombie), wrath.odds(fire, blaze)};
        int[] want = {3, 9, 14, 14, 9, 11, 9};
        h.assertTrue(wrath.in() == 61 && java.util.Arrays.equals(got, want), "wrath odds in 61, got " + java.util.Arrays.toString(got) + " of " + wrath.in());
        var looting = enchanted(h, net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.enchantment.Enchantments.LOOTING, 3);
        h.assertTrue(greed.in() == 20 && greed.odds(iron, blaze) == 0 && greed.odds(looting, blaze) == 4, "greed needs Looting and gives 4 in 20 at Looting III, got "
                + greed.odds(iron, blaze) + " and " + greed.odds(looting, blaze) + " in " + greed.in());
        // Educational multiplies the mob's own experience: a zombie is worth 5, a cow nothing.
        var cow = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.COW, new net.minecraft.core.BlockPos(2, 2, 1));
        int zombieXp = ((com.forsakenmagic.mixin.MobXpAccess) zombie).forsakenmagic$xpReward();
        int cowXp = ((com.forsakenmagic.mixin.MobXpAccess) cow).forsakenmagic$xpReward();
        h.assertTrue(zombieXp == 5 && cowXp == 0, "own experience of a zombie and a cow, got " + zombieXp + " and " + cowXp);
        LOG.info("[MergeChecks] original odds: wrath {} in 61, greed 4 in 20 with Looting III", java.util.Arrays.toString(got));
        h.succeed();
    }

    /** FM ItemCrystalwell: spent, it gives 4 to 7 of every primal aspect and leaves empty scribing tools. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_added", timeoutTicks = 100)
    public static void crystalwell(GameTestHelper h) {
        var player = ParityChecks.quietPlayer(h, "well_reader", new java.util.ArrayList<>());
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var well = new net.minecraft.world.item.ItemStack(item("forsakenmagic:crystalwell"));
        player.setItemInHand(hand, well);
        well.use(h.getLevel(), player, hand);
        h.assertTrue(player.getItemInHand(hand).is(well.getItem()), "a full well stays a well");
        well.setDamageValue(50);
        well.getItem().inventoryTick(well, h.getLevel(), player, 0, false);
        h.assertTrue(well.getDamageValue() == 50, "the well does not refill itself");
        well.setDamageValue(well.getMaxDamage());
        java.util.Map<String, Integer> before = new java.util.HashMap<>();
        for (var primal : com.leclowndu93150.thaumaturge.api.aspect.TTAspects.PRIMALS) {
            var a = com.leclowndu93150.thaumaturge.api.aspect.Aspects.resolve(h.getLevel(), primal);
            com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess.grant(player, a, 1); // Thaumaturge adds 2 the first time an aspect is met
            before.put(a.getRegisteredName(), com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess.amount(player, a));
        }
        var result = well.use(h.getLevel(), player, hand);
        for (var primal : com.leclowndu93150.thaumaturge.api.aspect.TTAspects.PRIMALS) {
            var a = com.leclowndu93150.thaumaturge.api.aspect.Aspects.resolve(h.getLevel(), primal);
            int gained = com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess.amount(player, a) - before.get(a.getRegisteredName());
            h.assertTrue(gained >= 4 && gained <= 7, "4 to 7 " + a.getRegisteredName() + ", got " + gained);
        }
        var left = result.getObject();
        h.assertTrue(left.is(item("thaumaturge:scribing_tools")) && left.getDamageValue() == left.getMaxDamage(), "empty scribing tools are left, got " + left);
        LOG.info("[MergeChecks] crystalwell: aspects granted, {} left", left);
        h.succeed();
    }

    /** Each form of a morphic tool keeps its own name; a tool named before 0.21 shares it until a form is renamed. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_added", timeoutTicks = 100)
    public static void morphNames(GameTestHelper h) {
        var none = net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY;
        var old = net.minecraft.network.chat.Component.literal("Old");
        var digger = net.minecraft.network.chat.Component.literal("Digger");
        var form = com.forsakenmagic.FMComponents.Morph.EMPTY.shift(none, old);
        h.assertTrue(form.phase() == 1 && form.names().get(1).orElseThrow().equals(old), "the second form starts with the shared name");
        form = form.shift(none, digger);
        form = form.shift(none, old);
        h.assertTrue(form.phase() == 0 && form.names().get(0).orElseThrow().equals(old) && form.names().get(1).orElseThrow().equals(digger), "forms keep their own names, got " + form.names());
        var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var saved = com.forsakenmagic.FMComponents.Morph.CODEC.encodeStart(ops, form).getOrThrow();
        h.assertTrue(com.forsakenmagic.FMComponents.Morph.CODEC.parse(ops, saved).getOrThrow().names().equals(form.names()), "names survive a save");
        LOG.info("[MergeChecks] morphic names: {}", form.names());
        h.succeed();
    }

    /** The features of the config start switched on, hardcore gluttony off, and the emerald nugget bonus is known to Thaumaturge. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_added", timeoutTicks = 100)
    public static void featuresAndBonus(GameTestHelper h) {
        for (String f : new String[]{"lust", "gluttony", "emerald_transmutation"}) {
            h.assertTrue(com.forsakenmagic.compat.FMCompat.feature(f), f + " is on by default");
        }
        h.assertTrue(!com.forsakenmagic.compat.FMCompat.feature("hardcore_gluttony"), "hardcore gluttony is off by default");
        var type = net.neoforged.neoforge.registries.RegistryManager.getDataMap(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("thaumaturge:infernal_bonus"));
        Object bonus = type == null ? null : new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD_ORE).getItem().builtInRegistryHolder().getData(type);
        h.assertTrue(String.valueOf(bonus).contains("emerald_nugget"), "emerald ore gives nuggets in the infernal furnace, got " + bonus);
        for (String lang : new String[]{"en_us", "fr_fr", "ja_jp", "ko_kr", "ru_ru", "zh_cn"}) {
            try (var in = com.forsakenmagic.ForsakenMagic.class.getResourceAsStream("/assets/forsakenmagic/lang/" + lang + ".json")) {
                int size = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().size();
                h.assertTrue(size >= 30, lang + " has " + size + " lines");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }
        LOG.info("[MergeChecks] features on, infernal bonus {}, 6 languages", bonus);
        h.succeed();
    }

    /** Botania: inert parts wake in a mana pool, and the four flowers stand in pots. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_added", timeoutTicks = 100)
    public static void botaniaParts(GameTestHelper h) {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            h.assertTrue(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("forsakenmagic:wand_rod_livingwood_inert")).isEmpty(), "no inert parts without Botania");
            LOG.info("[MergeChecks] Botania absent: no inert parts registered");
            h.succeed();
            return;
        }
        var recipes = h.getLevel().getServer().getRecipeManager();
        for (String part : new String[]{"wand_rod_livingwood", "wand_rod_dreamwood", "wand_cap_manasteel"}) {
            h.assertTrue(item("forsakenmagic:" + part + "_inert") != net.minecraft.world.item.Items.AIR, part + "_inert registered");
            h.assertTrue(recipes.byKey(ResourceLocation.parse("forsakenmagic:mana_infusion/" + part)).isPresent(), part + " wakes in a mana pool");
        }
        h.assertTrue(recipes.byKey(ResourceLocation.parse("forsakenmagic:arcane/wand_cap_elementium_inert")).isPresent(), "inert elementium cap recipe loads");
        var pot = (net.minecraft.world.level.block.FlowerPotBlock) net.minecraft.world.level.block.Blocks.FLOWER_POT;
        for (String flower : new String[]{"bloodthorn", "euclidaisy", "whisperweed", "tainthistle"}) {
            var potted = pot.getFullPotsView().get(ResourceLocation.parse("forsakenmagic:" + flower));
            h.assertTrue(potted != null && potted.get() == BuiltInRegistries.BLOCK.get(ResourceLocation.parse("forsakenmagic:potted_" + flower)), flower + " goes into a pot");
        }
        LOG.info("[MergeChecks] Botania: 3 mana infusions, inert elementium cap, 4 potted flowers");
        h.succeed();
    }

    /** Collar doses round down, stop at the health there is, and a /kill does not count to two billion. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_drops", timeoutTicks = 100)
    public static void collarDoses(GameTestHelper h) {
        int[] got = {com.forsakenmagic.event.FMCurioEvents.doses(2.9F, 20, false), com.forsakenmagic.event.FMCurioEvents.doses(0.9F, 20, false),
                com.forsakenmagic.event.FMCurioEvents.doses(30, 2, false), com.forsakenmagic.event.FMCurioEvents.doses(2, 20, true),
                com.forsakenmagic.event.FMCurioEvents.doses(Float.MAX_VALUE, 20, false)};
        h.assertTrue(java.util.Arrays.equals(got, new int[]{6, 0, 6, 9, 60}), "doses of a blow, got " + java.util.Arrays.toString(got));
        LOG.info("[MergeChecks] collar doses {}", java.util.Arrays.toString(got));
        h.succeed();
    }

    /** The Greed robe adds to experience, and a gain near the largest whole number stops there instead of turning negative. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_added", timeoutTicks = 100)
    public static void greedRobeExperience(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (int amount : new int[]{1000, Integer.MAX_VALUE - 1, Integer.MAX_VALUE}) {
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
            var bare = new net.neoforged.neoforge.event.entity.player.PlayerXpEvent.XpChange(player, amount);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(bare);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(item("forsakenmagic:robe_greed")));
            var robed = new net.neoforged.neoforge.event.entity.player.PlayerXpEvent.XpChange(player, amount);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(robed);
            h.assertTrue(bare.getAmount() == amount, "no robe leaves " + amount + " alone, got " + bare.getAmount());
            boolean right = amount == 1000 ? robed.getAmount() > amount : robed.getAmount() == Integer.MAX_VALUE;
            h.assertTrue(right, "the Greed robe makes " + amount + " into " + robed.getAmount());
        }
        h.succeed();
    }

    /**
     * The pack list of a new world that already has a datapack in its folder: that datapack beats every pack this mod adds,
     * and the hardcore Gluttony recipes load only while the switch is on.
     */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_packs", timeoutTicks = 100)
    public static void worldDatapackWins(GameTestHelper h) throws Exception {
        String ring = "forsakenmagic:recipe/arcane/ring_nutrition.json";
        String cake = "forsakenmagic:recipe/infusion/arcane_cake.json";
        String rules = "forsakenmagic:data_maps/thaumaturge/wand_rod/core_rules.json";
        var empty = java.nio.file.Files.createTempDirectory("fm-no-packs");
        var folder = java.nio.file.Files.createTempDirectory("fm-packs");
        for (String id : new String[]{ring, rules}) {
            var file = folder.resolve("mine/data/" + id.replace(':', '/'));
            java.nio.file.Files.createDirectories(file.getParent());
            java.nio.file.Files.writeString(file, "{\"mine\": true}");
        }
        java.nio.file.Files.writeString(folder.resolve("mine/pack.mcmeta"), "{\"pack\": {\"description\": \"mine\", \"pack_format\": 48}}");
        var field = com.forsakenmagic.compat.FMCompat.class.getDeclaredField("FEATURES");
        field.setAccessible(true);
        var hardcore = (net.neoforged.neoforge.common.ModConfigSpec.BooleanValue) ((java.util.Map<?, ?>) field.get(null)).get("hardcore_gluttony");
        boolean before = hardcore.get();
        try {
            for (boolean on : new boolean[]{false, true}) {
                hardcore.set(on);
                h.assertTrue(com.forsakenmagic.compat.FMCompat.feature("hardcore_gluttony") == on, "the switch follows the test");
                for (String id : new String[]{ring, cake}) {
                    String text = top(newWorld(empty), id);
                    h.assertTrue(text.contains("star_block") == on, id + " with hardcore Gluttony " + on + " reads " + text);
                }
                h.assertTrue(top(newWorld(folder), ring).contains("mine"), "a world's datapack changes the ring with hardcore Gluttony " + on);
                h.assertTrue(top(newWorld(folder), rules).contains("mine"), "a world's datapack has the last word on the wand cores");
            }
        } finally {
            hardcore.set(before);
        }
        var order = newWorld(folder).stream().map(net.minecraft.server.packs.repository.Pack::getId).toList();
        int mine = order.indexOf("file/mine");
        h.assertTrue(mine >= 0, "the world's datapack is on, got " + order);
        for (int i = mine + 1; i < order.size(); i++) {
            h.assertTrue(!order.get(i).contains("forsakenmagic"), order.get(i) + " sits above the world's datapack");
        }
        LOG.info("[MergeChecks] new world pack order {}", order);
        h.succeed();
    }

    private static java.util.List<net.minecraft.server.packs.repository.Pack> newWorld(java.nio.file.Path folder) {
        var packs = net.minecraft.server.packs.repository.ServerPacksSource.createPackRepository(folder,
                new net.minecraft.world.level.validation.DirectoryValidator(p -> true));
        net.minecraft.server.MinecraftServer.configurePackRepository(packs, net.minecraft.world.level.WorldDataConfiguration.DEFAULT, true, false);
        return java.util.List.copyOf(packs.getSelectedPacks());
    }

    private static String top(java.util.List<net.minecraft.server.packs.repository.Pack> packs, String id) throws java.io.IOException {
        var open = packs.stream().map(net.minecraft.server.packs.repository.Pack::open).toList();
        try (var files = new net.minecraft.server.packs.resources.MultiPackResourceManager(net.minecraft.server.packs.PackType.SERVER_DATA, open);
                var in = files.getResourceOrThrow(ResourceLocation.parse(id)).open()) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
