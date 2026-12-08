package com.forsakenmagic;

import com.forsakenmagic.block.ArcaneCakeBlock;
import com.forsakenmagic.block.UmbralBushBlock;
import com.forsakenmagic.block.SinLogCoreBlock;
import com.forsakenmagic.block.WrathCageBlock;
import com.forsakenmagic.block.WrathCageBlockEntity;
import com.forsakenmagic.block.HeartElement;
import com.forsakenmagic.block.WyrmheartBrazierBlock;
import com.forsakenmagic.block.WyrmheartBrazierBlockEntity;
import com.leclowndu93150.thaumaturge.content.essentia.smeltery.BlockSmelter;
import com.leclowndu93150.thaumaturge.content.infusion.BlockPillar;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.forsakenmagic.item.TaintCharcoalItem;
import com.forsakenmagic.item.TaintFruitItem;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * FM ForbiddenBlocks: the tainted tree (log, planks, leaves, sapling), tainted stone and bricks, the block of nether
 * stars, the ink flower and the umbral bush that seeds it. Drops, the tree's shape and the recipes are data.
 */
public final class FMBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ForsakenMagic.MODID);

    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> factory,
                                                            UnaryOperator<BlockBehaviour.Properties> props) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory, props);
        FMRegistry.tab(FMRegistry.ITEMS.registerSimpleBlockItem(block));
        return block;
    }

    // FM BlockLogTainted / BlockPlanksTainted: taint material, so the purifying shovel digs them fast.
    public static final DeferredBlock<RotatedPillarBlock> TAINT_LOG = block("taint_log", RotatedPillarBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<RotatedPillarBlock> TAINT_WOOD = block("taint_wood", RotatedPillarBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_TAINT_LOG = block("stripped_taint_log", RotatedPillarBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_TAINT_WOOD = block("stripped_taint_wood", RotatedPillarBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<Block> TAINT_PLANKS = block("taint_planks", Block::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 3.0F).sound(SoundType.WOOD));
    // FM BlockLeavesTainted: sapling 1 in 60, taint fruit 1 in 20 (loot table).
    public static final DeferredBlock<UntintedParticleLeavesBlock> TAINT_LEAVES = block("taint_leaves",
            p -> new UntintedParticleLeavesBlock(0.01F, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0x6A2C8A), p),
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(0.2F).randomTicks().sound(SoundType.SLIME_BLOCK).noOcclusion()
                    .isValidSpawn((s, l, pos, e) -> false).isSuffocating((s, l, pos) -> false).isViewBlocking((s, l, pos) -> false)
                    .pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, pos) -> false));
    public static final DeferredBlock<SaplingBlock> TAINT_SAPLING = block("taint_sapling",
            p -> new SaplingBlock(new TreeGrower(ForsakenMagic.MODID + ":taint_tree", Optional.empty(),
                    Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, ForsakenMagic.id("taint_tree"))), Optional.empty()), p),
            p -> p.mapColor(MapColor.COLOR_PURPLE).noCollision().randomTicks().instabreak().sound(SoundType.GRASS)
                    .pushReaction(PushReaction.DESTROY));

    // FM BlockStoneTainted: hardness 2, resistance 10, smooth (meta 0) and bricks (meta 1).
    public static final DeferredBlock<Block> TAINT_STONE = block("taint_stone", Block::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 10.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> TAINT_STONE_BRICKS = block("taint_stone_bricks", Block::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 10.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());

    // FM BlockResource "starblock": nine nether stars, a beacon base (minecraft:beacon_base_blocks).
    public static final DeferredBlock<Block> STAR_BLOCK = block("star_block", Block::new,
            p -> p.mapColor(MapColor.QUARTZ).strength(5.0F, 1200.0F).sound(SoundType.AMETHYST).requiresCorrectToolForDrops());

    // FM BlockBlackFlower: crafts into black ink. As a stew flower it blinds, like the wither rose withers.
    public static final DeferredBlock<FlowerBlock> INK_FLOWER = block("ink_flower",
            p -> new FlowerBlock(MobEffects.BLINDNESS, 8.0F, p),
            p -> p.mapColor(MapColor.COLOR_BLACK).noCollision().instabreak().sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY));
    // FM BlockRoseBush: a two-tall black rose bush that seeds ink flowers around itself (randomly and on bone meal).
    public static final DeferredBlock<UmbralBushBlock> UMBRAL_BUSH = BLOCKS.registerBlock("umbral_bush", UmbralBushBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).noCollision().instabreak().randomTicks().sound(SoundType.GRASS)
                    .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<DoubleHighBlockItem> UMBRAL_BUSH_ITEM = FMRegistry.tab(FMRegistry.ITEMS.registerItem("umbral_bush",
            p -> new DoubleHighBlockItem(UMBRAL_BUSH.get(), p), Item.Properties::useBlockDescriptionPrefix));

    // FM BlockArcaneCake: twelve slices that grow back.
    public static final DeferredBlock<ArcaneCakeBlock> ARCANE_CAKE = BLOCKS.registerBlock("arcane_cake", ArcaneCakeBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(0.5F).sound(SoundType.WOOL).randomTicks().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> ARCANE_CAKE_ITEM = FMRegistry.tab(FMRegistry.ITEMS.registerItem("arcane_cake",
            p -> new BlockItem(ARCANE_CAKE.get(), p), p -> p.useBlockDescriptionPrefix().stacksTo(1).rarity(Rarity.UNCOMMON)));

    // FM BlockWrathCage: iron-hard, blast-proof, and its block entity is the essentia-fed spawner.
    public static final DeferredBlock<WrathCageBlock> WRATH_CAGE = block("wrath_cage", WrathCageBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).strength(5.0F, 2000.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
    // Twilight Forest compat (new, 0.17): the Sin Log Core turns chunk vis into flux, feeds nearby Wrath Cages and
    // hurries the dark plants around it.
    public static final DeferredBlock<SinLogCoreBlock> SIN_LOG_CORE = block("sin_log_core", SinLogCoreBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(2.5F).sound(SoundType.WOOD));
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,
            ForsakenMagic.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WrathCageBlockEntity>> WRATH_CAGE_BE = BLOCK_ENTITIES.register(
            "wrath_cage", () -> new BlockEntityType<>(WrathCageBlockEntity::new, WRATH_CAGE.get()));

    // Ice and Fire compat (new, 0.17): dragon heart braziers, infusion pillars and smelters, one per element. The pillars'
    // infusion stats are the data map thaumaturge:infusion_pillar_set, the smelters' thaumaturge:smelter_stats.
    public static final DeferredBlock<WyrmheartBrazierBlock> WYRMHEART_BRAZIER_FIRE = brazier(HeartElement.FIRE, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<WyrmheartBrazierBlock> WYRMHEART_BRAZIER_ICE = brazier(HeartElement.ICE, MapColor.ICE);
    public static final DeferredBlock<WyrmheartBrazierBlock> WYRMHEART_BRAZIER_LIGHTNING = brazier(HeartElement.LIGHTNING, MapColor.COLOR_PURPLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WyrmheartBrazierBlockEntity>> WYRMHEART_BRAZIER_BE = BLOCK_ENTITIES.register(
            "wyrmheart_brazier", () -> new BlockEntityType<>(WyrmheartBrazierBlockEntity::new, WYRMHEART_BRAZIER_FIRE.get(),
                    WYRMHEART_BRAZIER_ICE.get(), WYRMHEART_BRAZIER_LIGHTNING.get()));
    public static final DeferredBlock<BlockPillar> HEART_PILLAR_FIRE = pillar(HeartElement.FIRE);
    public static final DeferredBlock<BlockPillar> HEART_PILLAR_ICE = pillar(HeartElement.ICE);
    public static final DeferredBlock<BlockPillar> HEART_PILLAR_LIGHTNING = pillar(HeartElement.LIGHTNING);
    public static final DeferredBlock<BlockSmelter> HEART_SMELTER_FIRE = smelter(HeartElement.FIRE);
    public static final DeferredBlock<BlockSmelter> HEART_SMELTER_ICE = smelter(HeartElement.ICE);
    public static final DeferredBlock<BlockSmelter> HEART_SMELTER_LIGHTNING = smelter(HeartElement.LIGHTNING);

    private static DeferredBlock<WyrmheartBrazierBlock> brazier(HeartElement element, MapColor color) {
        return block("wyrmheart_brazier_" + element.id(), p -> new WyrmheartBrazierBlock(element, p),
                p -> p.mapColor(color).strength(3.5F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()
                        .lightLevel(s -> 12));
    }

    private static DeferredBlock<BlockPillar> pillar(HeartElement element) {
        return block("heart_pillar_" + element.id(), BlockPillar::new,
                p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(2.5F, 10.0F).sound(SoundType.BONE_BLOCK).requiresCorrectToolForDrops()
                        .noOcclusion().lightLevel(s -> 6));
    }

    private static DeferredBlock<BlockSmelter> smelter(HeartElement element) {
        return block("heart_smelter_" + element.id(), BlockSmelter::new,
                p -> p.mapColor(MapColor.COLOR_GRAY).strength(2.0F, 10.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                        .lightLevel(s -> s.getValue(BlockSmelter.LIT) ? 13 : 0));
    }

    /** The heart smelters, for adding to Thaumaturge's smelter block entity type. */
    public static Block[] heartSmelters() {
        return new Block[]{HEART_SMELTER_FIRE.get(), HEART_SMELTER_ICE.get(), HEART_SMELTER_LIGHTNING.get()};
    }

    // Sin Censer (new, 0.17): burns vice crystals beside an infusion matrix; each sin gives the infusion its own bonus.
    public static final DeferredBlock<com.forsakenmagic.block.SinCenserBlock> SIN_CENSER = block("sin_censer",
            com.forsakenmagic.block.SinCenserBlock::new,
            p -> p.mapColor(MapColor.COLOR_YELLOW).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.forsakenmagic.block.SinCenserBlockEntity>> SIN_CENSER_BE =
            BLOCK_ENTITIES.register("sin_censer", () -> new BlockEntityType<>(com.forsakenmagic.block.SinCenserBlockEntity::new, SIN_CENSER.get()));

    // Undergarden compat (new, 0.17): set on a smog vent, it bottles Perditio and Vitium essentia for tubes.
    public static final DeferredBlock<com.forsakenmagic.block.SmogCenserBlock> SMOG_CENSER = block("smog_censer",
            com.forsakenmagic.block.SmogCenserBlock::new,
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.forsakenmagic.block.SmogCenserBlockEntity>> SMOG_CENSER_BE =
            BLOCK_ENTITIES.register("smog_censer", () -> new BlockEntityType<>(com.forsakenmagic.block.SmogCenserBlockEntity::new, SMOG_CENSER.get()));

    // Twilight Forest compat (new, 0.17): taint stone wired with carminite; redstone makes it vanish for a few seconds.
    public static final DeferredBlock<com.forsakenmagic.block.TwilightTaintWallBlock> TWILIGHT_TAINT_WALL = block("twilight_taint_wall",
            com.forsakenmagic.block.TwilightTaintWallBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 10.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()
                    .isSuffocating((s, l, pos) -> !s.getValue(com.forsakenmagic.block.TwilightTaintWallBlock.VANISHED))
                    .isViewBlocking((s, l, pos) -> !s.getValue(com.forsakenmagic.block.TwilightTaintWallBlock.VANISHED))
                    .isRedstoneConductor((s, l, pos) -> false)
                    .lightLevel(s -> s.getValue(com.forsakenmagic.block.TwilightTaintWallBlock.ACTIVE) ? 6 : 0));

    // FM ItemResource:1 black ink (dyeBlack), ItemFruitTainted, ItemTaintCoal.
    public static final DeferredItem<Item> BLACK_INK = FMRegistry.tab(FMRegistry.ITEMS.registerSimpleItem("black_ink"));
    public static final DeferredItem<TaintFruitItem> TAINT_FRUIT = FMRegistry.tab(FMRegistry.ITEMS.registerItem("taint_fruit",
            TaintFruitItem::new, p -> p.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.8F).build()).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<TaintCharcoalItem> TAINT_CHARCOAL = FMRegistry.tab(FMRegistry.ITEMS.registerItem("taint_charcoal",
            TaintCharcoalItem::new));

    private FMBlocks() {
    }

    /** Loads this class so its entries join the registers before they are attached to the bus. */
    static void init() {
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(EssentiaCapabilities.TRANSPORT, WRATH_CAGE_BE.get(), (be, side) -> be.sink()));
        bus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(EssentiaCapabilities.TRANSPORT, SMOG_CENSER_BE.get(), (be, side) -> be.source()));
    }
}
