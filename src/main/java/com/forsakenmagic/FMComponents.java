package com.forsakenmagic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item state for Forsaken Magic gear (the original kept all of this in NBT). */
public final class FMComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,
            ForsakenMagic.MODID);

    /** FM ItemMorph*: the three enchantment sets a morphic tool shifts between, and which one is worn now. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Morph>> MORPH = COMPONENTS.registerComponentType("morph",
            b -> b.persistent(Morph.CODEC).networkSynchronized(Morph.STREAM_CODEC));
    /** FM ProfaneWandUpdate "contract": free vis the profane core still owes before it turns profaned. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CONTRACT = COMPONENTS.registerComponentType("contract",
            b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Free casts left in a wand whose core came from a Twilight Forest scepter (new, 0.17). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SCEPTER_CHARGES = COMPONENTS.registerComponentType("scepter_charges",
            b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Utheric charges a grongle-cored wand holds (new, 0.17): each makes one cast rot its targets (compat/UndergardenCompat). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> UTHERIC_CHARGE = COMPONENTS.registerComponentType("utheric_charge",
            b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Botanurgist's Inkwell (item.ManaInkwellItem): Botania mana it holds, spent in place of ink. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> INKWELL_MANA = COMPONENTS.registerComponentType("inkwell_mana",
            b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** FM ItemSubCollar: vis the collar holds, per primal, in hundredths (TC4 centivis). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<ResourceKey<IAspect>, Integer>>> COLLAR_VIS =
            COMPONENTS.registerComponentType("collar_vis", b -> b.persistent(Codec.unboundedMap(ResourceKey.codec(IAspect.REGISTRY_KEY),
                    Codec.intRange(0, Integer.MAX_VALUE))).networkSynchronized(ByteBufCodecs.map(HashMap::new,
                    ResourceKey.streamCodec(IAspect.REGISTRY_KEY), ByteBufCodecs.VAR_INT)));

    /** FM ItemRingNutrition "cosmeticItem": a Botania cosmetic worn over the ring (only filled while Botania is present). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> COSMETIC =
            COMPONENTS.registerComponentType("cosmetic", b -> b.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));

    /** FM ItemSubCollar "owner": the player who put the collar on someone else. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> COLLAR_OWNER =
            COMPONENTS.registerComponentType("collar_owner", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> TAINTED_IMPRINT =
            COMPONENTS.registerComponentType("tainted_imprint", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Apothic Spawners upgrades a Wrath Cage item carries (new, 0.17); see block.CageUpgrades. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<String, Float>>> CAGE_UPGRADES =
            COMPONENTS.registerComponentType("cage_upgrades", b -> b.persistent(com.forsakenmagic.block.CageUpgrades.CODEC)
                    .networkSynchronized(com.forsakenmagic.block.CageUpgrades.STREAM_CODEC));

    /** FM ItemMobCrystal "mob": the entity type a mob crystal holds. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> MOB = COMPONENTS.registerComponentType("mob",
            b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    /**
     * {@code phase} 0..2 is the active form; {@code stored} holds the enchantments each form had when it was last put away
     * (the active form's live enchantments sit in the stack's normal enchantment component).
     */
    public record Morph(int phase, List<ItemEnchantments> stored, List<Optional<net.minecraft.network.chat.Component>> names) {
        public static final int PHASES = 3;
        public static final Codec<Morph> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, PHASES - 1).fieldOf("phase").forGetter(Morph::phase),
                ItemEnchantments.CODEC.listOf(PHASES, PHASES).fieldOf("stored").forGetter(Morph::stored),
                net.minecraft.network.chat.ComponentSerialization.CODEC.optionalFieldOf("name").codec().listOf(0, PHASES).optionalFieldOf("names", List.of())
                        .forGetter(Morph::names)).apply(i, Morph::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Morph> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Morph::phase,
                ItemEnchantments.STREAM_CODEC.apply(ByteBufCodecs.list(PHASES)), Morph::stored,
                net.minecraft.network.chat.ComponentSerialization.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(PHASES)), Morph::names, Morph::new);
        public static final Morph EMPTY = new Morph(0, List.of(ItemEnchantments.EMPTY, ItemEnchantments.EMPTY, ItemEnchantments.EMPTY), List.of());

        /** The next form. {@code name} is the tool's name now or null; until a form gets its own name, all of them share it. */
        public Morph shift(ItemEnchantments current, net.minecraft.network.chat.Component name) {
            List<ItemEnchantments> next = new ArrayList<>(stored);
            next.set(phase, current);
            Optional<net.minecraft.network.chat.Component> now = Optional.ofNullable(name);
            List<Optional<net.minecraft.network.chat.Component>> named = new ArrayList<>(names.size() == PHASES ? names : List.of(now, now, now));
            named.set(phase, now);
            return new Morph((phase + 1) % PHASES, List.copyOf(next), List.copyOf(named));
        }
    }

    private FMComponents() {
    }

    static void register(IEventBus bus) {
        COMPONENTS.register(bus);
    }
}
