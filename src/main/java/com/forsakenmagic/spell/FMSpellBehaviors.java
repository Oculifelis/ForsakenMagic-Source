package com.forsakenmagic.spell;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPartKind;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Forbidden Magic's focus, as a Thaumaturge spell effect. FM's Blink Focus was one fixed spell with two exclusive
 * upgrades; here Hellblink is an effect part any delivery can carry, its upgrade is the part's {@code mode} setting, and
 * an infusion makes a ready-made focus holding the classic spell (data/forsakenmagic/thaumaturge/spell_part/hellblink.json).
 * The other parts replace the old foci and add cross-mod parts; a cross-mod part's JSON only loads with its mod.
 */
public final class FMSpellBehaviors {
    public static final DeferredRegister<SpellBehaviorType<?>> BEHAVIORS = DeferredRegister.create(SpellBehaviorType.REGISTRY_KEY,
            ForsakenMagic.MODID);

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<HellblinkEffect>> HELLBLINK = BEHAVIORS.register("hellblink",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, HellblinkEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<DisarmEffect>> DISARM = BEHAVIORS.register("disarm",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, DisarmEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<DecoyEffect>> DECOY = BEHAVIORS.register("decoy",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, DecoyEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<InverseEffect>> INVERSE = BEHAVIORS.register("inverse",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, InverseEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<SoulfireEffect>> SOULFIRE = BEHAVIORS.register("soulfire",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, SoulfireEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<RecallEffect>> RECALL = BEHAVIORS.register("recall",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, RecallEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<GravitasEffect>> GRAVITAS = BEHAVIORS.register("gravitas",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, GravitasEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<SiphonEffect>> SIPHON = BEHAVIORS.register("siphon",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, SiphonEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<CrushingEffect>> CRUSHING = BEHAVIORS.register("crushing",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, CrushingEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<WarpTransferEffect>> WARP_TRANSFER = BEHAVIORS.register("warp_transfer",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, WarpTransferEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<TitheModifier>> TITHE = BEHAVIORS.register("tithe",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, TitheModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<HexblightEffect>> HEXBLIGHT = BEHAVIORS.register("hexblight",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, HexblightEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<SpiritReapEffect>> SPIRIT_REAP = BEHAVIORS.register("spirit_reap",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, SpiritReapEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<ManaDrainEffect>> MANA_DRAIN = BEHAVIORS.register("mana_drain",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, ManaDrainEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<LifeEssenceModifier>> LIFE_ESSENCE = BEHAVIORS.register("life_essence",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, LifeEssenceModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<ViceBrandEffect>> VICE_BRAND = BEHAVIORS.register("vice_brand",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, ViceBrandEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<BloodPriceModifier>> BLOOD_PRICE = BEHAVIORS.register("blood_price",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, BloodPriceModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<WarpSurgeModifier>> WARP_SURGE = BEHAVIORS.register("warp_surge",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, WarpSurgeModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<PossessionDelivery>> POSSESSION = BEHAVIORS.register("possession",
            () -> new SpellBehaviorType<>(SpellPartKind.DELIVERY, PossessionDelivery.CODEC));

    /** Malum runes as modifiers; the rune_*.json part files only load with Malum. */
    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<RuneModifier>> RUNE = BEHAVIORS.register("rune",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, RuneModifier.CODEC));

    private FMSpellBehaviors() {
    }

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<TrophyTraitEffect>> TROPHY_TRAIT = BEHAVIORS.register("trophy_trait",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, TrophyTraitEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<RotbaneModifier>> ROTBANE = BEHAVIORS.register("rotbane",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, RotbaneModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<VoidBargainEffect>> VOID_BARGAIN = BEHAVIORS.register("void_bargain",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, VoidBargainEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<TomeBindingModifier>> TOME_BINDING = BEHAVIORS.register("tome_binding",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, TomeBindingModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<TaglockHexModifier>> TAGLOCK_HEX = BEHAVIORS.register("taglock_hex",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, TaglockHexModifier.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<CovetEffect>> COVET = BEHAVIORS.register("covet",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, CovetEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<SlothfulSigilDelivery>> SLOTHFUL_SIGIL = BEHAVIORS.register("slothful_sigil",
            () -> new SpellBehaviorType<>(SpellPartKind.DELIVERY, SlothfulSigilDelivery.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<EchoOfEnvyEffect>> ECHO_OF_ENVY = BEHAVIORS.register("echo_of_envy",
            () -> new SpellBehaviorType<>(SpellPartKind.EFFECT, EchoOfEnvyEffect.CODEC));

    public static final DeferredHolder<SpellBehaviorType<?>, SpellBehaviorType<FeastModifier>> FEAST = BEHAVIORS.register("feast",
            () -> new SpellBehaviorType<>(SpellPartKind.MODIFIER, FeastModifier.CODEC));

    public static void register(IEventBus bus) {
        BEHAVIORS.register(bus);
    }
}
