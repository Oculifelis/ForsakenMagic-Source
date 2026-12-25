package com.forsakenmagic;

import com.google.common.collect.ImmutableSet;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * FM VillagerHereticManager: the Heretic, a villager who trades in shards, skulls and a profane wand. FM gave him a
 * random profession id; here he works at a soul lantern. His trades are datapack JSON, the same files the 26.1 build
 * reads: data/forsakenmagic/trade_set/heretic/level_N.json lists the trades of each level and
 * data/forsakenmagic/villager_trade/heretic/*.json defines each one. 1.21.1 has no trade set registry, so this class
 * loads both folders itself and hands the trades to NeoForge's villager trade event.
 */
public final class FMVillagers {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, ForsakenMagic.MODID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION,
            ForsakenMagic.MODID);

    public static final DeferredHolder<PoiType, PoiType> HERETIC_POI = POI_TYPES.register("heretic",
            () -> new PoiType(ImmutableSet.copyOf(Blocks.SOUL_LANTERN.getStateDefinition().getPossibleStates()), 1, 1));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> HERETIC = PROFESSIONS.register("heretic",
            () -> new VillagerProfession(ForsakenMagic.id("heretic").toString(), poi -> poi.is(HERETIC_POI.getKey()),
                    poi -> poi.is(HERETIC_POI.getKey()), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CLERIC));

    /** Trade id -> trade JSON; level -> trade ids. Filled on every data load, read when the trade event fires. */
    private static final Map<ResourceLocation, JsonObject> TRADES = new HashMap<>();
    /** Trades whose neoforge:conditions do not hold. */
    private static final java.util.Set<ResourceLocation> OFF = new java.util.HashSet<>();
    private static final Map<Integer, List<ResourceLocation>> LEVELS = new HashMap<>();

    private FMVillagers() {
    }

    static void register(IEventBus bus) {
        POI_TYPES.register(bus);
        PROFESSIONS.register(bus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(new TradeListener());
            e.addListener(new TradeSetListener());
        });
        NeoForge.EVENT_BUS.addListener(FMVillagers::onTrades);
    }

    private static void onTrades(VillagerTradesEvent e) {
        if (e.getType() != HERETIC.get()) {
            return;
        }
        for (int level = 1; level <= 5; level++) {
            List<VillagerTrades.ItemListing> list = e.getTrades().get(level);
            for (ResourceLocation id : LEVELS.getOrDefault(level, List.of())) {
                JsonObject trade = TRADES.get(id);
                if (trade == null && OFF.contains(id)) {
                    continue;
                }
                if (trade == null) {
                    LOGGER.warn("Heretic trade set names a missing trade {}", id);
                } else {
                    list.add(new Listing(trade));
                }
            }
        }
    }

    /** One trade file: wants, optional additional_wants, gives (with components), max_uses, xp, reputation_discount. */
    private record Listing(JsonObject json) implements VillagerTrades.ItemListing {
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            JsonObject wants = GsonHelper.getAsJsonObject(json, "wants");
            ItemCost cost = cost(wants, trader, random);
            Optional<ItemCost> extra = json.has("additional_wants")
                    ? Optional.of(cost(GsonHelper.getAsJsonObject(json, "additional_wants"), trader, random)) : Optional.empty();
            JsonObject gives = GsonHelper.getAsJsonObject(json, "gives").deepCopy();
            int count = gives.has("count") ? number(gives.get("count"), random) : 1;
            if (json.has("given_item_modifiers")) {
                for (JsonElement m : GsonHelper.getAsJsonArray(json, "given_item_modifiers")) {
                    JsonObject mod = m.getAsJsonObject();
                    if ("minecraft:set_count".equals(GsonHelper.getAsString(mod, "function", ""))) {
                        count = number(mod.get("count"), random);
                    }
                }
            }
            gives.addProperty("count", Math.max(1, count));
            ItemStack result = ItemStack.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, trader.registryAccess()), gives)
                    .resultOrPartial(err -> LOGGER.warn("Bad heretic trade result: {}", err)).orElse(ItemStack.EMPTY);
            if (result.isEmpty()) {
                return null;
            }
            return new MerchantOffer(cost, extra, result, Math.round(GsonHelper.getAsFloat(json, "max_uses", 12)),
                    Math.round(GsonHelper.getAsFloat(json, "xp", 1)), GsonHelper.getAsFloat(json, "reputation_discount", 0.05F));
        }

        private static ItemCost cost(JsonObject o, Entity trader, RandomSource random) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(o, "id")));
            int count = o.has("count") ? number(o.get("count"), random) : 1;
            DataComponentPredicate predicate = DataComponentPredicate.EMPTY;
            if (o.has("components")) {
                predicate = DataComponentPredicate.CODEC
                        .parse(RegistryOps.create(JsonOps.INSTANCE, trader.registryAccess()), o.get("components"))
                        .resultOrPartial(err -> LOGGER.warn("Bad heretic trade cost components: {}", err))
                        .orElse(DataComponentPredicate.EMPTY);
            }
            return new ItemCost(item.builtInRegistryHolder(), Math.max(1, count), predicate);
        }

        /** A plain number, or a constant or uniform number provider. */
        private static int number(JsonElement e, RandomSource random) {
            if (e.isJsonPrimitive()) {
                return Math.round(e.getAsFloat());
            }
            JsonObject o = e.getAsJsonObject();
            String type = GsonHelper.getAsString(o, "type", "minecraft:uniform");
            if (type.endsWith("constant")) {
                return Math.round(GsonHelper.getAsFloat(o, "value"));
            }
            float min = GsonHelper.getAsFloat(o, "min"), max = GsonHelper.getAsFloat(o, "max");
            return Math.round(Mth.randomBetween(random, min, max));
        }
    }

    private static final class TradeListener extends SimpleJsonResourceReloadListener {
        TradeListener() {
            super(new Gson(), "villager_trade");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> map, ResourceManager manager, ProfilerFiller profiler) {
            TRADES.clear();
            OFF.clear();
            map.forEach((id, json) -> {
                if (id.getNamespace().equals(ForsakenMagic.MODID) && json.isJsonObject()) {
                    if (net.neoforged.neoforge.common.conditions.ICondition.conditionsMatched(makeConditionalOps(), json)) {
                        TRADES.put(id, json.getAsJsonObject());
                    } else {
                        OFF.add(id);
                    }
                }
            });
        }
    }

    private static final class TradeSetListener extends SimpleJsonResourceReloadListener {
        TradeSetListener() {
            super(new Gson(), "trade_set");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> map, ResourceManager manager, ProfilerFiller profiler) {
            LEVELS.clear();
            for (int level = 1; level <= 5; level++) {
                JsonElement json = map.get(ForsakenMagic.id("heretic/level_" + level));
                List<ResourceLocation> ids = new ArrayList<>();
                if (json != null && json.isJsonObject()) {
                    for (JsonElement t : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "trades")) {
                        ids.add(ResourceLocation.parse(t.getAsString()));
                    }
                }
                LEVELS.put(level, ids);
            }
        }
    }
}
