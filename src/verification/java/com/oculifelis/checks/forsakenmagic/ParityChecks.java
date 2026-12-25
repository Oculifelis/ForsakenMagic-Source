package com.oculifelis.checks.forsakenmagic;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.block.WrathCageBlockEntity;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Parity fixes of 2026-12-19: vice aspects added on top of recipe-derived ones, and the Wrath Cage telling clients its mob. */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class ParityChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;

    private ParityChecks() {
    }

    private static int amount(GameTestHelper h, AspectList list, String id) {
        ResourceKey<IAspect> key = ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(id));
        return list.amountOf(key, h.getLevel().registryAccess());
    }

    private static AspectList check(GameTestHelper h, Item item, String vice, int min) {
        AspectList list = AspectIndexAccess.of(item);
        h.assertTrue(list != null && amount(h, list, vice) >= min, item + " has " + vice + " >= " + min + ", got " + list);
        return list;
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_aspects", timeoutTicks = 100)
    public static void viceAspectBonus(GameTestHelper h) {
        AspectList star = check(h, Items.NETHER_STAR, "forsakenmagic:superbia", 8);
        check(h, Items.NETHER_STAR, "forsakenmagic:infernus", 8);
        check(h, Items.NETHER_STAR, "thaumaturge:alienis", 10);
        check(h, com.forsakenmagic.FMBlocks.STAR_BLOCK.get().asItem(), "forsakenmagic:superbia", 8);
        AspectList helm = check(h, Items.GOLDEN_HELMET, "forsakenmagic:superbia", 2);
        h.assertTrue(helm.size() >= 2, "golden helmet keeps its derived aspects as well, got " + helm);
        AspectList tnt = check(h, Items.TNT, "forsakenmagic:ira", 2);
        h.assertTrue(tnt.size() >= 2, "TNT keeps its derived aspects as well, got " + tnt);
        AspectList bed = check(h, Items.RED_BED, "forsakenmagic:desidia", 4);
        AspectList cake = check(h, Items.CAKE, "forsakenmagic:gula", 7);
        LOG.info("[ParityChecks] aspects: nether_star {} | golden_helmet {} | tnt {} | red_bed {} | cake {}", star, helm, tnt, bed, cake);
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_cage", timeoutTicks = 100)
    public static void wrathCageSync(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, FMBlocks.WRATH_CAGE.get());
        WrathCageBlockEntity cage = (WrathCageBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        h.assertTrue(cage != null, "Wrath Cage block entity placed");
        cage.swapMob(EntityType.ZOMBIE);
        CompoundTag tag = cage.getUpdateTag(h.getLevel().registryAccess());
        h.assertTrue("minecraft:zombie".equals(tag.getString("Mob")), "update tag carries the mob, got " + tag);
        h.assertTrue(cage.getUpdatePacket() != null, "cage sends an update packet");
        h.assertTrue(cage.displayEntity() != null && cage.displayEntity().getType() == EntityType.ZOMBIE, "display mob made");
        LOG.info("[ParityChecks] wrath cage: update tag {} display {}", tag, cage.displayEntity().getType());
        h.succeed();
    }

    private static boolean recipe(GameTestHelper h, String id) {
        return h.getLevel().getServer().getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent();
    }

    /** 1.21.1 compat targets: The Aether (in place of Aether II) and Roots Classic, checked only when installed. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_compat", timeoutTicks = 100)
    public static void compatTargets(GameTestHelper h) {
        StringBuilder seen = new StringBuilder();
        if (net.neoforged.fml.ModList.get().isLoaded("aether")) {
            for (String r : new String[]{"forsakenmagic:infusion/wand_rod_skyroot", "forsakenmagic:infusion/wand_rod_wisproot",
                    "forsakenmagic:infusion/wand_cap_zanite"}) {
                h.assertTrue(recipe(h, r), r + " loads with The Aether");
            }
            var moa = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("aether:moa"));
            h.assertTrue(moa.builtInRegistryHolder().getData(com.leclowndu93150.thaumaturge.api.aspect.AspectDataMaps.ENTITY_ASPECTS) != null,
                    "aether:moa has aspects");
            h.assertTrue(moa.builtInRegistryHolder().getData(com.forsakenmagic.FMDataMaps.CAGE_ASPECT) != null, "aether:moa fits a Wrath Cage");
            AspectList zanite = AspectIndexAccess.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("aether:zanite_gemstone")));
            h.assertTrue(zanite != null && !zanite.isEmpty(), "aether:zanite_gemstone has aspects");
            seen.append("aether ok; ");
        }
        if (net.neoforged.fml.ModList.get().isLoaded("rootsclassic")) {
            h.assertTrue(recipe(h, "forsakenmagic:infusion/wand_rod_wildwood"), "wildwood core recipe loads with Roots Classic");
            AspectList bark = AspectIndexAccess.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("rootsclassic:oak_bark")));
            h.assertTrue(bark != null && !bark.isEmpty(), "rootsclassic:oak_bark has aspects");
            seen.append("rootsclassic ok; ");
        }
        LOG.info("[ParityChecks] compat targets: {}", seen.length() == 0 ? "none installed" : seen);
        h.succeed();
    }

    /** Botania's floating flower block carries each of the four flowers and its flower block entity. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_floating", timeoutTicks = 100)
    public static void floatingFlowers(GameTestHelper h) {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            LOG.info("[ParityChecks] floating flowers: Botania absent");
            h.succeed();
            return;
        }
        int x = 1;
        for (String n : new String[]{"bloodthorn", "euclidaisy", "whisperweed", "tainthistle"}) {
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("forsakenmagic:floating_" + n));
            h.assertTrue(block != net.minecraft.world.level.block.Blocks.AIR, "floating_" + n + " registered");
            BlockPos pos = new BlockPos(x, 2, 1);
            x += 2;
            h.setBlock(pos, block);
            var be = h.getLevel().getBlockEntity(h.absolutePos(pos));
            h.assertTrue(be != null && be.getType() == net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.parse("forsakenmagic:" + n)),
                    "floating_" + n + " holds the " + n + " block entity, got " + be);
            h.assertTrue(recipe(h, "forsakenmagic:floating_" + n), "floating_" + n + " recipe loads");
        }
        LOG.info("[ParityChecks] floating flowers: 4 placed with their flower block entities, 4 recipes");
        h.succeed();
    }

    /** ProjectE reads data/forsakenmagic/pe_custom_conversions: the original's EE3 values. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_emc", timeoutTicks = 100)
    public static void projectEmc(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("projecte")) {
            LOG.info("[ParityChecks] EMC: ProjectE absent");
            h.succeed();
            return;
        }
        // ProjectE builds its EMC map on the datapack sync a joining player triggers; a GameTest server has no player, so sync once here.
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.OnDatapackSyncEvent(
                h.getLevel().getServer().getPlayerList(), null));
        try {
            Class<?> proxy = Class.forName("moze_intel.projecte.api.proxy.IEMCProxy");
            Object emc = proxy.getField("INSTANCE").get(null);
            java.lang.reflect.Method value = proxy.getMethod("getValue", net.minecraft.world.level.ItemLike.class);
            StringBuilder seen = new StringBuilder();
            for (Object[] row : new Object[][]{{"forsakenmagic:star_block", 221184L}, {"forsakenmagic:wrath_shard", 0L},
                    {"forsakenmagic:gluttony_shard", 0L}, {"thaumaturge:quicksilver", 64L}}) {
                Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse((String) row[0]));
                long got = (long) value.invoke(emc, item);
                h.assertTrue(got == (long) row[1], row[0] + " EMC " + row[1] + ", got " + got);
                seen.append(row[0]).append('=').append(got).append(' ');
            }
            LOG.info("[ParityChecks] EMC: {}", seen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ProjectE API", e);
        }
        h.succeed();
    }

    private static Item item(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** FM Primewell recipe hands the primordial pearl back whole, not one charge down. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_primewell", timeoutTicks = 100)
    public static void primewellPearl(GameTestHelper h) {
        var holder = h.getLevel().getServer().getRecipeManager().byKey(ResourceLocation.parse("forsakenmagic:arcane/primewell"));
        h.assertTrue(holder.isPresent(), "primewell recipe loads");
        var recipe = (com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe) holder.get().value();
        ItemStack pearl = new ItemStack(item("thaumaturge:primordial_pearl"));
        var input = com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingInput.of(3, 1,
                java.util.List.of(new ItemStack(net.minecraft.world.item.Items.FEATHER), pearl, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE)));
        var left = recipe.getRemainingItems(input);
        ItemStack back = ItemStack.EMPTY;
        for (ItemStack s : left) {
            if (s.is(pearl.getItem())) {
                back = s;
            }
        }
        h.assertTrue(!back.isEmpty() && back.getDamageValue() == pearl.getDamageValue(),
                "pearl comes back whole (damage " + pearl.getDamageValue() + "), got " + back + " damage " + back.getDamageValue());
        LOG.info("[ParityChecks] primewell: pearl back with damage {} (went in {})", back.getDamageValue(), pearl.getDamageValue());
        h.succeed();
    }

    /** A ServerPlayer that records system messages and whose connection drops every packet. */
    static net.minecraft.server.level.ServerPlayer quietPlayer(GameTestHelper h, String name, java.util.List<String> saw) {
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
            public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
            }
        };
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5));
        player.moveTo(at.x, at.y, at.z, 0, 0);
        return player;
    }

    /** FM ItemSubCollar: used on another player, it goes into their necklace slot with the user as owner. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_collar", timeoutTicks = 100)
    public static void collarOther(GameTestHelper h) {
        if (!com.forsakenmagic.compat.FMCompat.enabled("curios")) {
            LOG.info("[ParityChecks] collar: Curios absent");
            h.succeed();
            return;
        }
        // Real ServerPlayers on a connection that drops packets: The Aether's Accessories sends payloads a GameTest mock
        // connection refuses, and these players never join the player list. Messages are recorded instead of sent.
        java.util.List<String> ownerSaw = new java.util.ArrayList<>();
        java.util.List<String> subSaw = new java.util.ArrayList<>();
        var owner = quietPlayer(h, "collar_owner", ownerSaw);
        var sub = quietPlayer(h, "collar_sub", subSaw);
        ItemStack collar = new ItemStack(com.forsakenmagic.FMRegistry.SUB_COLLAR.get());
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, collar);
        var result = collar.interactLivingEntity(owner, sub, net.minecraft.world.InteractionHand.MAIN_HAND);
        ItemStack worn = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(sub)
                .flatMap(c -> c.findFirstCurio(com.forsakenmagic.FMRegistry.SUB_COLLAR.get())).map(r -> r.stack()).orElse(ItemStack.EMPTY);
        h.assertTrue(!worn.isEmpty(), "collar is around the other player's neck, result " + result);
        h.assertTrue(owner.getName().getString().equals(worn.get(com.forsakenmagic.FMComponents.COLLAR_OWNER.get())), "collar names its owner");
        h.assertTrue(collar.isEmpty(), "collar left the user's hand");
        h.assertTrue(subSaw.stream().anyMatch(m -> m.contains("message.forsakenmagic.collar.places")), "wearer told, got " + subSaw);
        h.assertTrue(ownerSaw.stream().anyMatch(m -> m.contains("message.forsakenmagic.collar.you_place")), "owner told, got " + ownerSaw);
        ItemStack second = new ItemStack(com.forsakenmagic.FMRegistry.SUB_COLLAR.get());
        second.interactLivingEntity(owner, sub, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(!second.isEmpty() && ownerSaw.stream().anyMatch(m -> m.contains("message.forsakenmagic.collar.already_wearing")),
                "a second collar is refused while the neck slot is full, got " + ownerSaw);
        LOG.info("[ParityChecks] collar: on {} with owner {}; messages wearer {} owner {}", sub.getName().getString(),
                worn.get(com.forsakenmagic.FMComponents.COLLAR_OWNER.get()), subSaw, ownerSaw);
        h.succeed();
    }

    /** FM ItemRingNutrition/ItemSubCollar take a Botania cosmetic and give it back; the Spork of Doom pack ships in the jar. */
    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "parity_cosmetic", timeoutTicks = 100)
    public static void cosmeticsAndSpork(GameTestHelper h) {
        h.assertTrue(com.forsakenmagic.ForsakenMagic.class.getResource("/resourcepacks/spork_of_doom/pack.mcmeta") != null,
                "Spork of Doom pack in the jar");
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            LOG.info("[ParityChecks] cosmetics: Botania absent; spork pack present");
            h.succeed();
            return;
        }
        var manager = h.getLevel().getServer().getRecipeManager();
        ItemStack ring = new ItemStack(com.forsakenmagic.FMRegistry.RING_NUTRITION.get());
        ItemStack bowtie = new ItemStack(item("botania:cosmetic_black_bowtie"));
        h.assertTrue(!bowtie.isEmpty(), "botania:cosmetic_black_bowtie exists");
        var attachIn = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(ring, bowtie));
        var attach = manager.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, attachIn, h.getLevel());
        h.assertTrue(attach.isPresent(), "attach recipe matches ring + cosmetic");
        ItemStack dressed = attach.get().value().assemble(attachIn, h.getLevel().registryAccess());
        h.assertTrue(dressed.is(ring.getItem()) && com.forsakenmagic.compat.RingCosmetic.of(dressed).is(bowtie.getItem()),
                "ring carries the bowtie, got " + dressed + " via " + attach.get().id());
        var removeIn = net.minecraft.world.item.crafting.CraftingInput.of(1, 1, java.util.List.of(dressed));
        var remove = manager.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, removeIn, h.getLevel());
        h.assertTrue(remove.isPresent(), "remove recipe matches a dressed ring");
        ItemStack bare = remove.get().value().assemble(removeIn, h.getLevel().registryAccess());
        var back = remove.get().value().getRemainingItems(removeIn);
        h.assertTrue(!bare.has(com.forsakenmagic.FMComponents.COSMETIC.get()) && back.get(0).is(bowtie.getItem()), "cosmetic comes back off");
        LOG.info("[ParityChecks] cosmetics: {} on and off the Ring of Nutrition; spork pack present", bowtie.getItem());
        h.succeed();
    }
}
