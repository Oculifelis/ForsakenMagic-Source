package com.forsakenmagic;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.forsakenmagic.wand.PartRules;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Tables FM kept in Config, as datapack data maps (data/forsakenmagic/data_maps/...). */
public final class FMDataMaps {
    /**
     * FM Config.spawnerMobs: the mobs a Wrath Cage can spawn (and a Diabolist Fork can imprint), each with the essentia
     * that fuels it best. Synced so the mob crystal's tooltip can show it.
     */
    public static final DataMapType<EntityType<?>, ResourceKey<IAspect>> CAGE_ASPECT = cageAspect("cage_aspect");
    public static final DataMapType<EntityType<?>, ResourceKey<IAspect>> TAINTED_CAGE_ASPECT = cageAspect("tainted_cage_aspect");

    private static DataMapType<EntityType<?>, ResourceKey<IAspect>> cageAspect(String name) {
        return DataMapType.builder(ForsakenMagic.id(name),
                    Registries.ENTITY_TYPE, ResourceKey.codec(IAspect.REGISTRY_KEY))
            .synced(ResourceKey.codec(IAspect.REGISTRY_KEY), false)
            .build();
    }

    public static final DataMapType<WandRod, PartRules.Rod> CORE_RULES = DataMapType.builder(ForsakenMagic.id("core_rules"),
            WandRod.REGISTRY_KEY, PartRules.Rod.CODEC).synced(PartRules.Rod.CODEC, false).build();
    public static final DataMapType<WandCap, PartRules.Cap> CAP_RULES = DataMapType.builder(ForsakenMagic.id("cap_rules"),
            WandCap.REGISTRY_KEY, PartRules.Cap.CODEC).synced(PartRules.Cap.CODEC, false).build();

    /** Sin foci (new, 0.17): what each sin focus favours and taxes; read by com.forsakenmagic.spell.SinFoci. */
    public static final DataMapType<net.minecraft.world.item.Item, com.forsakenmagic.spell.SinFocusRules> SIN_FOCUS = DataMapType.builder(
            ForsakenMagic.id("sin_focus"), Registries.ITEM, com.forsakenmagic.spell.SinFocusRules.CODEC)
            .synced(com.forsakenmagic.spell.SinFocusRules.CODEC, false).build();

    /**
     * Axe of the Skulltaker heads (data map since 0.20): the head a mob drops and its odds, (base + per_looting x looting)
     * in 26. Player heads stay in code, since they carry the victim's profile.
     */
    public static final DataMapType<EntityType<?>, SkullDrop> SKULL_DROP = DataMapType.builder(ForsakenMagic.id("skull_drop"),
            Registries.ENTITY_TYPE, SkullDrop.CODEC).build();

    public record SkullDrop(net.minecraft.world.item.Item item, int base, int perLooting) {
        public static final com.mojang.serialization.Codec<SkullDrop> CODEC =
                com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(SkullDrop::item),
                        com.mojang.serialization.Codec.INT.fieldOf("base").forGetter(SkullDrop::base),
                        com.mojang.serialization.Codec.INT.optionalFieldOf("per_looting", 0).forGetter(SkullDrop::perLooting))
                        .apply(i, SkullDrop::new));
    }

    /**
     * Vice aspects that FM adds on top of what Thaumaturge works out from recipes (FM DarkAspects: TNT,
     * gold armour and so on). Read by com.forsakenmagic.compat.AspectBonus; items with their own base aspects take
     * the vice in thaumaturge:base_aspects instead.
     */
    public static final DataMapType<net.minecraft.world.item.Item, com.leclowndu93150.thaumaturge.api.aspect.AspectList> ASPECT_BONUS =
            DataMapType.builder(ForsakenMagic.id("aspect_bonus"), Registries.ITEM,
                    com.leclowndu93150.thaumaturge.api.aspect.AspectList.CODEC).build();

    private FMDataMaps() {
    }

    static void register(IEventBus bus) {
        bus.addListener((RegisterDataMapTypesEvent e) -> {
            e.register(CAGE_ASPECT);
            e.register(TAINTED_CAGE_ASPECT);
            e.register(CORE_RULES);
            e.register(CAP_RULES);
            e.register(SIN_FOCUS);
            e.register(SKULL_DROP);
            e.register(ASPECT_BONUS);
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PartRules::reload);
    }
}
