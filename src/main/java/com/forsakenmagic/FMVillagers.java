package com.forsakenmagic;

import com.google.common.collect.ImmutableSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * FM VillagerHereticManager: the Heretic, a villager who trades in shards, skulls and a profane wand. FM gave him a
 * random profession id; here he works at a soul lantern. His trades are datapack trade sets
 * (data/forsakenmagic/trade_set/heretic/level_N.json), so packs can change them.
 */
public final class FMVillagers {
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, ForsakenMagic.MODID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION,
            ForsakenMagic.MODID);

    public static final DeferredHolder<PoiType, PoiType> HERETIC_POI = POI_TYPES.register("heretic",
            () -> new PoiType(ImmutableSet.copyOf(Blocks.SOUL_LANTERN.getStateDefinition().getPossibleStates()), 1, 1));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> HERETIC = PROFESSIONS.register("heretic",
            () -> new VillagerProfession(Component.translatable("entity.forsakenmagic.villager.heretic"),
                    poi -> poi.is(HERETIC_POI.getKey()), poi -> poi.is(HERETIC_POI.getKey()), ImmutableSet.of(), ImmutableSet.of(),
                    SoundEvents.VILLAGER_WORK_CLERIC, Int2ObjectMap.ofEntries(
                            Int2ObjectMap.entry(1, tradeSet(1)), Int2ObjectMap.entry(2, tradeSet(2)), Int2ObjectMap.entry(3, tradeSet(3)),
                            Int2ObjectMap.entry(4, tradeSet(4)), Int2ObjectMap.entry(5, tradeSet(5)))));

    private FMVillagers() {
    }

    private static ResourceKey<TradeSet> tradeSet(int level) {
        return ResourceKey.create(Registries.TRADE_SET, ForsakenMagic.id("heretic/level_" + level));
    }

    static void register(IEventBus bus) {
        POI_TYPES.register(bus);
        PROFESSIONS.register(bus);
    }
}
