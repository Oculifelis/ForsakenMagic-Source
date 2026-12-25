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
            "thaumic_twilight_overlap", "vice_aspect_bonus", "wrath_cage_sync",
            "primewell_pearl", "collar_other_player", "spork_pack");
    static {
        FUNCTIONS.register(TESTS.get(0), () -> VerificationChecks::items);
        FUNCTIONS.register(TESTS.get(1), () -> VerificationChecks::recipes);
        FUNCTIONS.register(TESTS.get(2), () -> VerificationChecks::robes);
        FUNCTIONS.register(TESTS.get(3), () -> VerificationChecks::twilightOverlap);
        FUNCTIONS.register(TESTS.get(4), () -> VerificationChecks::viceAspectBonus);
        FUNCTIONS.register(TESTS.get(5), () -> VerificationChecks::wrathCageSync);
        FUNCTIONS.register(TESTS.get(6), () -> VerificationChecks::primewellPearl);
        FUNCTIONS.register(TESTS.get(7), () -> VerificationChecks::collarOther);
        FUNCTIONS.register(TESTS.get(8), () -> VerificationChecks::sporkPack);
        MergeChecks.TESTS.forEach((name, test) -> FUNCTIONS.register(name, () -> test));
        HotfixChecks.TESTS.forEach((name, test) -> FUNCTIONS.register(name, () -> test));
        SpellRuleChecks.TESTS.forEach((name, test) -> FUNCTIONS.register(name, () -> test));
        InfusionAndRingChecks.TESTS.forEach((name, test) -> FUNCTIONS.register(name, () -> test));
    }

    public VerificationChecks(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(VerificationChecks::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
        List<String> all = new java.util.ArrayList<>(TESTS);
        all.addAll(MergeChecks.TESTS.keySet());
        all.addAll(HotfixChecks.TESTS.keySet());
        all.addAll(SpellRuleChecks.TESTS.keySet());
        all.addAll(InfusionAndRingChecks.TESTS.keySet());
        for (String name : all) {
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
            int ticks = name.equals(InfusionAndRingChecks.DARKSTONE) ? InfusionAndRingChecks.DARKSTONE_TICKS : 40;
            event.registerTest(id(name), new FunctionGameTestInstance(function, new TestData<>(environment, id("arena"), ticks, 0, true)));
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
                com.forsakenmagic.item.DiscountTooltip.lines(stack, tip);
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

    private static com.leclowndu93150.thaumaturge.api.aspect.AspectList viceCheck(GameTestHelper h, net.minecraft.world.item.Item item, String vice, int min) {
        var list = com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess.of(item);
        var key = ResourceKey.create(com.leclowndu93150.thaumaturge.api.aspect.IAspect.REGISTRY_KEY, Identifier.parse(vice));
        h.assertTrue(list != null && list.amountOf(key, h.getLevel().registryAccess()) >= min, item + " has " + vice + " >= " + min + ", got " + list);
        return list;
    }

    /** Vice aspects from forsakenmagic:aspect_bonus sit on top of the aspects Thaumaturge works out from recipes. */
    private static void viceAspectBonus(GameTestHelper h) {
        var star = viceCheck(h, net.minecraft.world.item.Items.NETHER_STAR, "forsakenmagic:superbia", 8);
        viceCheck(h, net.minecraft.world.item.Items.NETHER_STAR, "forsakenmagic:infernus", 8);
        viceCheck(h, net.minecraft.world.item.Items.NETHER_STAR, "thaumaturge:alienis", 10);
        viceCheck(h, com.forsakenmagic.FMBlocks.STAR_BLOCK.get().asItem(), "forsakenmagic:superbia", 8);
        var helm = viceCheck(h, net.minecraft.world.item.Items.GOLDEN_HELMET, "forsakenmagic:superbia", 2);
        h.assertTrue(helm.size() >= 2, "golden helmet keeps its derived aspects as well, got " + helm);
        var tnt = viceCheck(h, net.minecraft.world.item.Items.TNT, "forsakenmagic:ira", 2);
        h.assertTrue(tnt.size() >= 2, "TNT keeps its derived aspects as well, got " + tnt);
        var bed = viceCheck(h, net.minecraft.world.item.Items.RED_BED, "forsakenmagic:desidia", 4);
        var cake = viceCheck(h, net.minecraft.world.item.Items.CAKE, "forsakenmagic:gula", 7);
        LOG.info("CHECKS {} aspects: nether_star {} | golden_helmet {} | tnt {} | red_bed {} | cake {}", TARGET, star, helm, tnt, bed, cake);
        h.succeed();
    }

    /** The Wrath Cage tells clients its mob, so the renderer can spin it inside. */
    private static void wrathCageSync(GameTestHelper h) {
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(1, 1, 1);
        h.setBlock(pos, com.forsakenmagic.FMBlocks.WRATH_CAGE.get());
        var cage = (com.forsakenmagic.block.WrathCageBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        h.assertTrue(cage != null, "Wrath Cage block entity placed");
        cage.swapMob(net.minecraft.world.entity.EntityType.ZOMBIE);
        var tag = cage.getUpdateTag(h.getLevel().registryAccess());
        h.assertTrue("minecraft:zombie".equals(tag.getStringOr("Mob", "")), "update tag carries the mob, got " + tag);
        h.assertTrue(cage.getUpdatePacket() != null, "cage sends an update packet");
        h.assertTrue(cage.displayEntity() != null && cage.displayEntity().getType() == net.minecraft.world.entity.EntityType.ZOMBIE, "display mob made");
        LOG.info("CHECKS {} wrath cage: update tag {} display {}", TARGET, tag, cage.displayEntity().getType());
        h.succeed();
    }

    /** FM Primewell recipe hands the primordial pearl back whole, not one charge down. */
    private static void primewellPearl(GameTestHelper h) {
        var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(TARGET, "arcane/primewell"));
        var holder = h.getLevel().getServer().getRecipeManager().byKey(key);
        h.assertTrue(holder.isPresent(), "primewell recipe loads");
        var recipe = (com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe) holder.get().value();
        var pearl = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("thaumaturge", "primordial_pearl")));
        var input = com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingInput.of(3, 1, List.of(
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER), pearl,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE)));
        net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> left = recipe.getRemainingItems(input);
        var back = net.minecraft.world.item.ItemStack.EMPTY;
        for (var s : left) {
            if (s.is(pearl.getItem())) back = s;
        }
        h.assertTrue(!back.isEmpty() && back.getDamageValue() == pearl.getDamageValue(),
                "pearl comes back whole (damage " + pearl.getDamageValue() + "), got " + back + " damage " + back.getDamageValue());
        LOG.info("CHECKS {} primewell: pearl back with damage {} (went in {})", TARGET, back.getDamageValue(), pearl.getDamageValue());
        h.succeed();
    }

    /** A ServerPlayer that records system messages and whose connection drops every packet. */
    static net.minecraft.server.level.ServerPlayer quietPlayer(GameTestHelper h, String name, List<String> saw) {
        var server = h.getLevel().getServer();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name);
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new net.minecraft.server.level.ServerPlayer(server, h.getLevel(), profile, cookie.clientInformation()) {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message, boolean overlay) {
                saw.add(message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : message.getString());
            }
        };
        new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player, cookie) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet) {
            }

            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet, io.netty.channel.ChannelFutureListener listener) {
            }
        };
        player.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)), 0, 0);
        // Curios fills an entity's slots when it joins a level; these players never join, so fill them here.
        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).ifPresent(c -> c.reset());
        return player;
    }

    /** FM ItemSubCollar: used on another player, it goes into their necklace slot with the user as owner. */
    private static void collarOther(GameTestHelper h) {
        if (!com.forsakenmagic.compat.FMCompat.enabled("curios")) {
            LOG.info("CHECKS {} collar: Curios absent", TARGET);
            h.succeed();
            return;
        }
        // Real ServerPlayers on a connection that drops packets and outside the player list: other mods (Twilight
        // Forest) send payloads a GameTest mock connection refuses. Messages are recorded instead of sent.
        java.util.List<String> ownerSaw = new java.util.ArrayList<>();
        java.util.List<String> subSaw = new java.util.ArrayList<>();
        var owner = quietPlayer(h, "collar_owner", ownerSaw);
        var sub = quietPlayer(h, "collar_sub", subSaw);
        var collar = new net.minecraft.world.item.ItemStack(com.forsakenmagic.FMRegistry.SUB_COLLAR.get());
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, collar);
        var subCurios = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(sub);
        int neckSlots = subCurios.flatMap(c -> c.getStacksHandler("necklace")).map(n -> n.getSlots()).orElse(-1);
        h.assertTrue(neckSlots > 0, "the other player has a Curios necklace slot, got " + neckSlots + " in "
                + subCurios.map(c -> c.getCurios().keySet().toString()).orElse("no Curios inventory"));
        var result = collar.interactLivingEntity(owner, sub, net.minecraft.world.InteractionHand.MAIN_HAND);
        var worn = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(sub)
                .flatMap(c -> c.findFirstCurio(com.forsakenmagic.FMRegistry.SUB_COLLAR.get())).map(r -> r.stack())
                .orElse(net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(!worn.isEmpty(), "collar is around the other player's neck, result " + result);
        h.assertTrue(owner.getName().getString().equals(worn.get(com.forsakenmagic.FMComponents.COLLAR_OWNER.get())), "collar names its owner");
        h.assertTrue(collar.isEmpty(), "collar left the user's hand");
        h.assertTrue(subSaw.stream().anyMatch(m -> m.contains("message.forsakenmagic.collar.places")), "wearer told, got " + subSaw);
        h.assertTrue(ownerSaw.stream().anyMatch(m -> m.contains("message.forsakenmagic.collar.you_place")), "owner told, got " + ownerSaw);
        var second = new net.minecraft.world.item.ItemStack(com.forsakenmagic.FMRegistry.SUB_COLLAR.get());
        second.interactLivingEntity(owner, sub, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(!second.isEmpty() && ownerSaw.stream().anyMatch(m -> m.contains("message.forsakenmagic.collar.already_wearing")),
                "a second collar is refused while the neck slot is full, got " + ownerSaw);
        LOG.info("CHECKS {} collar: on {} with owner {}", TARGET, sub.getName().getString(), worn.get(com.forsakenmagic.FMComponents.COLLAR_OWNER.get()));
        h.succeed();
    }

    /** The optional Spork of Doom resource pack ships in the jar. */
    private static void sporkPack(GameTestHelper h) {
        h.assertTrue(com.forsakenmagic.ForsakenMagic.class.getResource("/resourcepacks/spork_of_doom/pack.mcmeta") != null, "Spork of Doom pack in the jar");
        h.assertTrue(com.forsakenmagic.ForsakenMagic.class.getResource("/resourcepacks/spork_of_doom/assets/forsakenmagic/textures/item/diabolist_fork.png") != null, "spork sprite in the pack");
        LOG.info("CHECKS {} spork pack: present", TARGET);
        h.succeed();
    }
}
