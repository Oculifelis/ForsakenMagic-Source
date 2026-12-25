package com.forsakenmagic.compat.botania;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.registry.TTMobEffects;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import vazkii.botania.api.BotaniaRegistries;
import vazkii.botania.api.block.WandBindable;
import vazkii.botania.api.brew.Brew;
import vazkii.botania.api.block_entity.SpecialFlowerBlockEntity;
import vazkii.botania.common.block.flower.PoweredSpecialFlowerBlock;
import vazkii.botania.common.block.flower.SpecialFlowerBlock;
import vazkii.botania.common.item.block.SpecialFlowerBlockItem;

/**
 * FM ForbiddenBotany: the four Botania flowers. Also the Sane Thoughts brew. Only touched through
 * {@link com.forsakenmagic.compat.BotaniaCompat#register}, after Botania is known to be loaded. Each also has Botania's floating
 * variant.
 */
public final class BotaniaContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ForsakenMagic.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ForsakenMagic.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(
            Registries.BLOCK_ENTITY_TYPE, ForsakenMagic.MODID);
    private static final DeferredRegister<Brew> BREWS = DeferredRegister.create(BotaniaRegistries.BREWS, ForsakenMagic.MODID);

    /**
     * Botania's 1.7.10 Thaumcraft brew "Sane Thoughts": Warp Ward for ten minutes (12000 ticks), 25000 mana, colour 0xFBBDFF.
     * Not for the Tainted Blood Pendant, so the ward never becomes permanent; an incense stick takes it as in 1.7.10 and
     * burns for Botania's usual duration times 60 (ten hours). Brewery recipe:
     * data/forsakenmagic/recipe/brew/sane_thoughts.json. Mob effects register before Botania's brew registry.
     */
    public static final DeferredHolder<Brew, Brew> SANE_THOUGHTS = BREWS.register("sane_thoughts",
            () -> new Brew(0xFBBDFF, 25000, new MobEffectInstance(TTMobEffects.WARP_WARD, 12000, 0))
                    .setNotBloodPendantInfusable());

    public static final DeferredBlock<SpecialFlowerBlock> BLOODTHORN = flower("bloodthorn", MobEffects.WEAKNESS, 120,
            () -> BotaniaContent.BLOODTHORN_BE.get());
    public static final DeferredBlock<SpecialFlowerBlock> EUCLIDAISY = flower("euclidaisy", MobEffects.LUCK, 240,
            () -> BotaniaContent.EUCLIDAISY_BE.get());
    public static final DeferredBlock<SpecialFlowerBlock> WHISPERWEED = flower("whisperweed", MobEffects.CONFUSION, 120,
            () -> BotaniaContent.WHISPERWEED_BE.get());
    public static final DeferredBlock<SpecialFlowerBlock> TAINTHISTLE = flower("tainthistle", MobEffects.POISON, 120,
            () -> BotaniaContent.TAINTHISTLE_BE.get());
    /** Botania's own floating flower block, holding each of the four flowers (Botania's floating_flower model loader). */
    public static final DeferredBlock<Block> FLOATING_BLOODTHORN = floating("bloodthorn", () -> BotaniaContent.BLOODTHORN_BE.get());
    public static final DeferredBlock<Block> FLOATING_EUCLIDAISY = floating("euclidaisy", () -> BotaniaContent.EUCLIDAISY_BE.get());
    public static final DeferredBlock<Block> FLOATING_WHISPERWEED = floating("whisperweed", () -> BotaniaContent.WHISPERWEED_BE.get());
    public static final DeferredBlock<Block> FLOATING_TAINTHISTLE = floating("tainthistle", () -> BotaniaContent.TAINTHISTLE_BE.get());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BloodthornBlockEntity>> BLOODTHORN_BE =
            BLOCK_ENTITIES.register("bloodthorn", () -> BlockEntityType.Builder.of(BloodthornBlockEntity::new, BLOODTHORN.get(), FLOATING_BLOODTHORN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EuclidaisyBlockEntity>> EUCLIDAISY_BE =
            BLOCK_ENTITIES.register("euclidaisy", () -> BlockEntityType.Builder.of(EuclidaisyBlockEntity::new, EUCLIDAISY.get(), FLOATING_EUCLIDAISY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WhisperweedBlockEntity>> WHISPERWEED_BE =
            BLOCK_ENTITIES.register("whisperweed", () -> BlockEntityType.Builder.of(WhisperweedBlockEntity::new, WHISPERWEED.get(), FLOATING_WHISPERWEED.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TainthistleBlockEntity>> TAINTHISTLE_BE =
            BLOCK_ENTITIES.register("tainthistle", () -> BlockEntityType.Builder.of(TainthistleBlockEntity::new, TAINTHISTLE.get(), FLOATING_TAINTHISTLE.get()).build(null));

    public static final DeferredItem<Item> BLOODTHORN_ITEM = ITEMS.register("bloodthorn",
            () -> new SpecialFlowerBlockItem(BLOODTHORN.get(), new Item.Properties()));
    public static final DeferredItem<Item> EUCLIDAISY_ITEM = ITEMS.register("euclidaisy",
            () -> new SpecialFlowerBlockItem(EUCLIDAISY.get(), new Item.Properties()));
    public static final DeferredItem<Item> WHISPERWEED_ITEM = ITEMS.register("whisperweed",
            () -> new SpecialFlowerBlockItem(WHISPERWEED.get(), new Item.Properties()));
    public static final DeferredItem<Item> TAINTHISTLE_ITEM = ITEMS.register("tainthistle",
            () -> new SpecialFlowerBlockItem(TAINTHISTLE.get(), new Item.Properties()));
    public static final DeferredItem<Item> FLOATING_BLOODTHORN_ITEM = ITEMS.register("floating_bloodthorn",
            () -> new SpecialFlowerBlockItem(FLOATING_BLOODTHORN.get(), new Item.Properties()));
    public static final DeferredItem<Item> FLOATING_EUCLIDAISY_ITEM = ITEMS.register("floating_euclidaisy",
            () -> new SpecialFlowerBlockItem(FLOATING_EUCLIDAISY.get(), new Item.Properties()));
    public static final DeferredItem<Item> FLOATING_WHISPERWEED_ITEM = ITEMS.register("floating_whisperweed",
            () -> new SpecialFlowerBlockItem(FLOATING_WHISPERWEED.get(), new Item.Properties()));
    public static final DeferredItem<Item> FLOATING_TAINTHISTLE_ITEM = ITEMS.register("floating_tainthistle",
            () -> new SpecialFlowerBlockItem(FLOATING_TAINTHISTLE.get(), new Item.Properties()));

    private BotaniaContent() {
    }

    private static DeferredBlock<SpecialFlowerBlock> flower(String name, Holder<MobEffect> stew, int stewTicks,
            Supplier<BlockEntityType<? extends SpecialFlowerBlockEntity>> type) {
        return BLOCKS.register(name, () -> new PoweredSpecialFlowerBlock(stew, stewTicks, BlockBehaviour.Properties.ofLegacyCopy(Blocks.POPPY), type));
    }

    private static DeferredBlock<Block> floating(String name, Supplier<BlockEntityType<? extends SpecialFlowerBlockEntity>> type) {
        return BLOCKS.register("floating_" + name, () -> new vazkii.botania.common.block.flower.PoweredFloatingSpecialFlowerBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.DIRT).strength(0.5F).sound(net.minecraft.world.level.block.SoundType.GRAVEL).lightLevel(st -> 15), type));
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        BREWS.register(bus);
        com.forsakenmagic.compat.RingCosmetic.register(bus, s -> s.getItem() instanceof vazkii.botania.api.item.CosmeticBauble);
        InkwellMana.register(bus);
        SmelterExoflame.register(bus);
        UrnApothecary.register();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey().equals(FMRegistry.TAB.getKey())) {
                e.accept(BLOODTHORN_ITEM.get());
                e.accept(EUCLIDAISY_ITEM.get());
                e.accept(WHISPERWEED_ITEM.get());
                e.accept(TAINTHISTLE_ITEM.get());
                e.accept(FLOATING_BLOODTHORN_ITEM.get());
                e.accept(FLOATING_EUCLIDAISY_ITEM.get());
                e.accept(FLOATING_WHISPERWEED_ITEM.get());
                e.accept(FLOATING_TAINTHISTLE_ITEM.get());
            }
        });
        // Lets the Wand of the Forest rebind the flowers; placing one still binds it to the nearest spreader or pool.
        bus.addListener((RegisterCapabilitiesEvent e) -> {
            var cap = BotaniaCaps.block(WandBindable.LOOKUP);
            e.registerBlockEntity(cap, BLOODTHORN_BE.get(), (be, side) -> be);
            e.registerBlockEntity(cap, EUCLIDAISY_BE.get(), (be, side) -> be);
            e.registerBlockEntity(cap, WHISPERWEED_BE.get(), (be, side) -> be);
            e.registerBlockEntity(cap, TAINTHISTLE_BE.get(), (be, side) -> be);
        });
    }
}
