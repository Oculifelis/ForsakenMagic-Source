package com.forsakenmagic.golem;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.HeartElement;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.golem.seal.EnvySeal;
import com.forsakenmagic.golem.seal.GluttonySeal;
import com.forsakenmagic.golem.seal.GreedSeal;
import com.forsakenmagic.golem.seal.LustSeal;
import com.forsakenmagic.golem.seal.PrideSeal;
import com.forsakenmagic.golem.seal.SlothSeal;
import com.forsakenmagic.golem.seal.WrathSeal;
import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessories;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessory;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.content.golem.ItemSealPlacer;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealPlacements;
import com.leclowndu93150.thaumaturge.registry.TTBlockEntities;
import com.leclowndu93150.thaumaturge.registry.TTGolemTraits;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Golem content (new, 0.17): the seven sin seals, the tainted wood and stone golem materials, and the dragon heart golem
 * cores. Which item fits which accessory is the data map thaumaturge:golem_accessory; numbers are tuning.
 */
public final class FMGolems {
    public static final DeferredRegister<SealType> SEALS = DeferredRegister.create(SealType.REGISTRY_KEY, ForsakenMagic.MODID);
    public static final DeferredRegister<GolemMaterial> MATERIALS = DeferredRegister.create(GolemMaterial.REGISTRY_KEY, ForsakenMagic.MODID);

    public static final List<String> SINS = List.of("envy", "gluttony", "greed", "lust", "pride", "sloth", "wrath");

    public static final DeferredItem<ItemSealPlacer> SEAL_ENVY = sealItem("envy");
    public static final DeferredItem<ItemSealPlacer> SEAL_GLUTTONY = sealItem("gluttony");
    public static final DeferredItem<ItemSealPlacer> SEAL_GREED = sealItem("greed");
    public static final DeferredItem<ItemSealPlacer> SEAL_LUST = sealItem("lust");
    public static final DeferredItem<ItemSealPlacer> SEAL_PRIDE = sealItem("pride");
    public static final DeferredItem<ItemSealPlacer> SEAL_SLOTH = sealItem("sloth");
    public static final DeferredItem<ItemSealPlacer> SEAL_WRATH = sealItem("wrath");

    public static final DeferredHolder<SealType, SealType> ENVY = SEALS.register("envy",
            () -> SealType.builder(EnvySeal::new).area().placement(SealPlacements.ANYWHERE).placer(SEAL_ENVY).build());
    public static final DeferredHolder<SealType, SealType> GLUTTONY = SEALS.register("gluttony",
            () -> SealType.builder(GluttonySeal::new).area().forbids(TTGolemTraits.CLUMSY).placement(SealPlacements.CONTAINER).placer(SEAL_GLUTTONY).build());
    public static final DeferredHolder<SealType, SealType> GREED = SEALS.register("greed",
            () -> SealType.builder(GreedSeal::new).area().forbids(TTGolemTraits.CLUMSY).placement(SealPlacements.ANYWHERE).placer(SEAL_GREED).build());
    public static final DeferredHolder<SealType, SealType> LUST = SEALS.register("lust",
            () -> SealType.builder(LustSeal::new).area().forbids(TTGolemTraits.CLUMSY).placement(SealPlacements.CONTAINER).placer(SEAL_LUST).build());
    public static final DeferredHolder<SealType, SealType> PRIDE = SEALS.register("pride",
            () -> SealType.builder(PrideSeal::new).placement(SealPlacements.ANYWHERE).placer(SEAL_PRIDE).build());
    public static final DeferredHolder<SealType, SealType> SLOTH = SEALS.register("sloth",
            () -> SealType.builder(SlothSeal::new).area().requires(TTGolemTraits.DEFT).placer(SEAL_SLOTH).build());
    public static final DeferredHolder<SealType, SealType> WRATH = SEALS.register("wrath",
            () -> SealType.builder(WrathSeal::new).area().requires(TTGolemTraits.FIGHTER).placer(SEAL_WRATH).build());

    // Tainted wood and stone: cheap and quick to make, light on their feet, and they rot away over time.
    public static final DeferredHolder<GolemMaterial, GolemMaterial> TAINT_WOOD = MATERIALS.register("taint_wood",
            () -> new GolemMaterial(List.of(ResourceLocation.fromNamespaceAndPath("thaumaturge", "mat_stud_wood")),
                    ForsakenMagic.id("textures/block/taint_planks.png"), 0x6A2C8A, 4, 1, 1,
                    () -> new ItemStack(FMBlocks.TAINT_PLANKS.get()), () -> new ItemStack(TTItems.MECHANISM_SIMPLE.get()),
                    List.<Holder<GolemTrait>>of(TTGolemTraits.LIGHT, TTGolemTraits.FRAGILE)));
    public static final DeferredHolder<GolemMaterial, GolemMaterial> TAINT_STONE = MATERIALS.register("taint_stone",
            () -> new GolemMaterial(List.of(ResourceLocation.fromNamespaceAndPath("thaumaturge", "mat_stud_clay")),
                    ForsakenMagic.id("textures/block/taint_stone_bricks.png"), 0x4E2A66, 7, 2, 2,
                    () -> new ItemStack(FMBlocks.TAINT_STONE_BRICKS.get()), () -> new ItemStack(TTItems.MECHANISM_SIMPLE.get()),
                    List.<Holder<GolemTrait>>of(TTGolemTraits.LIGHT)));

    public static final GolemAccessory.Group HEART_GROUP = new GolemAccessory.Group(ForsakenMagic.id("heart_core"));
    public static final Map<HeartElement, DeferredItem<Item>> HEART_CORES = new EnumMap<>(HeartElement.class);
    public static final Map<HeartElement, GolemAccessory> HEART_ACCESSORIES = new EnumMap<>(HeartElement.class);

    static {
        for (HeartElement e : HeartElement.values()) {
            HEART_CORES.put(e, FMRegistry.tab(FMRegistry.ITEMS.registerItem("dragon_heart_golem_core_" + e.id(), Item::new,
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
            // Fire hits hardest, ice armours, lightning keeps the golem quick on its feet.
            HEART_ACCESSORIES.put(e, new GolemAccessory(ForsakenMagic.id("heart_core_" + e.id()), HEART_GROUP,
                    e == HeartElement.FIRE ? 6 : 4, 1.0F, e == HeartElement.LIGHTNING ? 1.15F : 1.0F, 1.0F,
                    e == HeartElement.ICE ? 4 : 2, true, Optional.of(new HeartCoreBehavior(e))));
        }
    }

    private FMGolems() {
    }

    private static DeferredItem<ItemSealPlacer> sealItem(String sin) {
        return FMRegistry.tab(FMRegistry.ITEMS.registerItem("seal_" + sin, p -> new ItemSealPlacer(ForsakenMagic.id(sin), p),
                new Item.Properties().stacksTo(16)));
    }

    /** True for the tainted golem materials. */
    public static boolean rots(GolemMaterial material) {
        return material != null && (material == TAINT_WOOD.get() || material == TAINT_STONE.get());
    }

    public static void register(IEventBus modBus) {
        SEALS.register(modBus);
        MATERIALS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> HEART_ACCESSORIES.values().forEach(GolemAccessories::register)));
        modBus.addListener((BlockEntityTypeAddBlocksEvent e) -> e.modify(TTBlockEntities.SMELTER.get(), FMBlocks.heartSmelters()));
        NeoForge.EVENT_BUS.addListener(FMGolems::rot);
        NeoForge.EVENT_BUS.addListener(FMGolems::grudge);
    }

    private static void rot(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof IGolemAPI golem) || !(event.getEntity() instanceof LivingEntity body)
                || !(body.level() instanceof ServerLevel level)) {
            return;
        }
        int interval = Math.max(20, (int) FMTuning.get("taint_golem.rot_interval"));
        if (body.tickCount % interval != 0 || !rots(golem.properties().material())) {
            return;
        }
        float damage = (float) FMTuning.get("taint_golem.rot_damage");
        if (damage > 0) {
            body.hurt(level.damageSources().wither(), damage);
        }
    }

    private static void grudge(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player victim && !victim.level().isClientSide()
                && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
            WrathSeal.noteAttack(attacker, victim.level().getGameTime());
        }
    }

}
