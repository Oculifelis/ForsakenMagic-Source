package com.forsakenmagic;

import com.leclowndu93150.thaumaturge.api.capability.IPlayerKnowledge;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.capability.ResearchFlag;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.research.PlayerKnowledge;
import java.util.ArrayList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Builds before the rename used the mod id "forbidden". Two things keep those worlds loading:
 * <ul>
 * <li>Every entry we register (blocks, items, block entities, entities, data components, attachments, menus, sounds...)
 * gets a registry alias from its old id, so chunks, inventories and saved data resolve to the new one.</li>
 * <li>Research and research points saved under the old namespace move to the new ids when a player logs in.</li>
 * </ul>
 * Datapack registry entries (enchantments, spell parts, worldgen) were renamed outright; they have no aliases.
 */
public final class LegacyIds {
    private LegacyIds() {}

    static void register(IEventBus modBus) {
        modBus.addListener(EventPriority.LOWEST, LegacyIds::aliasRegistry);
        NeoForge.EVENT_BUS.addListener(LegacyIds::migrateKnowledge);
        if (Boolean.getBoolean(ForsakenMagic.MODID + ".selftest")) {
            NeoForge.EVENT_BUS.addListener(LegacyIds::checkAliases);
        }
    }

    private static void aliasRegistry(RegisterEvent event) {
        Registry<?> registry = event.getRegistry();
        // Builds up to 0.19.0 had Ars Magica's Witchwood core and staff and the Vinteum and Sunstone caps on 1.21.1.
        // Wands, loose parts and Concilium trades saved with them take the nearest part that is still here; without this
        // the wand's parts fail to decode and it falls back to iron and wood.
        if (registry == BuiltInRegistries.ITEM) {
            retire(registry, "wand_rod_witchwood", ForsakenMagic.id("wand_rod_infernal"));
            retire(registry, "staff_rod_witchwood", thaumaturge("staff_rod_silverwood"));
            retire(registry, "wand_cap_vinteum", thaumaturge("wand_cap_thaumium"));
            retire(registry, "wand_cap_sunstone", thaumaturge("wand_cap_gold"));
        } else if (event.getRegistryKey().equals(WandRod.REGISTRY_KEY)) {
            retire(registry, "witchwood", ForsakenMagic.id("infernal"));
            retire(registry, "witchwood_staff", thaumaturge("silverwood_staff"));
        } else if (event.getRegistryKey().equals(WandCap.REGISTRY_KEY)) {
            retire(registry, "vinteum", thaumaturge("thaumium"));
            retire(registry, "sunstone", thaumaturge("gold"));
        }
        int count = 0;
        for (ResourceLocation id : new ArrayList<>(registry.keySet())) {
            if (id.getNamespace().equals(ForsakenMagic.MODID)) {
                registry.addAlias(ForsakenMagic.legacyId(id.getPath().replace(ForsakenMagic.MODID, ForsakenMagic.LEGACY_MODID)), id);
                count++;
            }
        }
        if (count > 0) {
            ForsakenMagic.LOG.debug("Aliased {} old ids in {}", count, event.getRegistryKey().location());
        }
    }

    /** Reads a removed id, under the current and the oldest namespace, as {@code now}. */
    private static void retire(Registry<?> registry, String path, ResourceLocation now) {
        registry.addAlias(ForsakenMagic.id(path), now);
        registry.addAlias(ForsakenMagic.legacyId(path), now);
    }

    private static ResourceLocation thaumaturge(String path) {
        return ResourceLocation.fromNamespaceAndPath("thaumaturge", path);
    }

    /** Development check: every item and block must still resolve from its old id. */
    private static void checkAliases(ServerStartedEvent event) {
        int ok = 0;
        java.util.List<String> bad = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (!id.getNamespace().equals(ForsakenMagic.MODID)) {
                continue;
            }
            ResourceLocation old = ForsakenMagic.legacyId(id.getPath().replace(ForsakenMagic.MODID, ForsakenMagic.LEGACY_MODID));
            if (BuiltInRegistries.ITEM.get(old) == BuiltInRegistries.ITEM.get(id)) {
                ok++;
            } else {
                bad.add(old.toString());
            }
        }
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet()) {
            if (id.getNamespace().equals(ForsakenMagic.MODID)) {
                ResourceLocation old = ForsakenMagic.legacyId(id.getPath().replace(ForsakenMagic.MODID, ForsakenMagic.LEGACY_MODID));
                if (BuiltInRegistries.BLOCK.get(old) == BuiltInRegistries.BLOCK.get(id)) {
                    ok++;
                } else {
                    bad.add(old.toString());
                }
            }
        }
        if (bad.isEmpty() && ok > 0) {
            ForsakenMagic.LOG.info("LEGACY ALIAS PASS: {} old item and block ids resolve", ok);
        } else {
            ForsakenMagic.LOG.error("LEGACY ALIAS FAIL: {} ok, unresolved {}", ok, bad);
        }
    }

    private static ResourceLocation renamed(ResourceLocation old) {
        boolean legacy = old.getNamespace().equals(ForsakenMagic.LEGACY_MODID);
        if (!legacy && !old.getNamespace().equals(ForsakenMagic.MODID)) {
            return null;
        }
        String path = legacy ? old.getPath().replace(ForsakenMagic.LEGACY_MODID, ForsakenMagic.MODID) : old.getPath();
        String merged = switch (path) {
            case "cap_aeternium", "cap_terminite", "cap_thallasium" -> "caps_betterend";
            case "cap_arsonist", "cap_lunatic", "cap_shadow", "cap_volucite" -> "caps_aerialhell";
            case "cap_froststeel", "cap_utherium" -> "caps_undergarden";
            case "cap_voidic" -> "caps_voidscape";
            case "cap_elementium", "cap_manasteel", "cap_terrasteel" -> "caps_botania";
            case "rod_darkwood" -> "rods_trees_of_power";
            case "rod_dragonbone", "rod_dreadwood" -> "rods_iceandfire";
            case "rod_golden_beech", "rod_shadow_pine", "rod_stellar" -> "rods_aerialhell";
            case "rod_grongle", "rod_smogstem" -> "rods_undergarden";
            case "rod_infernal", "rod_tainted" -> "rods_forsaken";
            case "rod_skyroot", "rod_wisproot" -> "rods_aether";
            default -> path;
        };
        return legacy || !merged.equals(path) ? ForsakenMagic.id(merged) : null;
    }

    private static void migrateKnowledge(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        IPlayerKnowledge knowledge = KnowledgeAccess.of(player);
        if (knowledge == null) {
            return;
        }
        Object backing = PlayerResearchAccess.of(player);
        int moved = migrate(knowledge, id -> {
            if (backing instanceof PlayerKnowledge impl) {
                impl.markComplete(id);
            }
        });
        if (moved > 0) {
            knowledge.sync(player);
            ForsakenMagic.LOG.info("Moved {} research records of {} to current ids", moved,
                    player.getScoreboardName());
        }
    }

    /** Moves research, stages, flags and completion from retired IDs and transfers legacy research points. Returns records moved. */
    static int migrate(IPlayerKnowledge knowledge, java.util.function.Consumer<ResourceLocation> complete) {
        int moved = 0;
        for (ResourceLocation old : new ArrayList<>(knowledge.researchList())) {
            ResourceLocation now = renamed(old);
            if (now == null) {
                continue;
            }
            knowledge.addResearch(now);
            int stage = knowledge.researchStage(old);
            if (stage > 0) {
                knowledge.setResearchStage(now, Math.max(stage, knowledge.researchStage(now)));
            }
            for (ResearchFlag flag : ResearchFlag.values()) {
                if (knowledge.hasResearchFlag(old, flag)) {
                    knowledge.setResearchFlag(now, flag);
                }
            }
            // Either completed predecessor grandfathers the shared entry and its recipes.
            if (knowledge.isResearchComplete(old) && !knowledge.isResearchComplete(now)) {
                complete.accept(now);
                if (!knowledge.isResearchComplete(now)) {
                    continue;
                }
            }
            knowledge.removeResearch(old);
            moved++;
        }
        // Research points are kept per category; the category was forbidden:forbidden.
        ResourceKey<IResearchCategory> oldCategory = ResourceKey.create(IResearchCategory.REGISTRY_KEY,
                ResourceLocation.fromNamespaceAndPath(ForsakenMagic.LEGACY_MODID, "forbidden"));
        ResourceKey<IResearchCategory> newCategory = ResourceKey.create(IResearchCategory.REGISTRY_KEY,
                ForsakenMagic.id("forsakenmagic"));
        for (KnowledgeType type : KnowledgeType.values()) {
            int raw = knowledge.rawKnowledge(type, oldCategory);
            if (raw > 0) {
                knowledge.addKnowledge(type, newCategory, raw);
                knowledge.addKnowledge(type, oldCategory, -raw);
                moved++;
            }
        }
        return moved;
    }
}
