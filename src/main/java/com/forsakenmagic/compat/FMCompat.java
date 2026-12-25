package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * One switch per compat module in {@code config/forsakenmagic-common.toml}, section {@code [compat]}, all on by default.
 * The file is a startup config, so it is read before any module registers and a change needs a restart.
 * Code asks {@link #enabled}; data asks the {@code forsakenmagic:compat} condition, which does the same test.
 */
public final class FMCompat {
    /** Mod ids with compat in this mod, one config key each. */
    public static final List<String> MODULES = List.of(
            "aerialhell", "aether_ii", "alexsmobs", "apotheosis", "apothic_spawners", "architects_palette",
            "arsmagicalegacy", "betterend", "betternether", "bhc", "bloodmagic", "casters_gauntlet",
            "conjurer_illager", "curios", "eternalnether", "evilcraft", "forbidden_arcanus", "hauntedharvest",
            "iceandfire", "jade", "jei", "legendary_monsters", "mna", "neovitae", "netherex", "occultism",
            "reliquary", "rootsclassic", "taintedmagic", "tconstruct", "thaumaturgicconcilium", "thaumaturgictinkerer",
            "thaumictwilight", "twilightforest", "undergarden", "voidscape", "warptheory", "witchery");

    public static final String FILE = ForsakenMagic.MODID + "-common.toml";
    private static final Map<String, ModConfigSpec.BooleanValue> TOGGLES = new LinkedHashMap<>();
    private static final Map<String, ModConfigSpec.BooleanValue> FEATURES = new LinkedHashMap<>();
    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Compat with other mods. Set a mod to false to turn off everything this mod adds for it.",
                "Takes effect after a restart. Each key is that mod's id. Items and blocks that exist only for that mod",
                "are gone while it is off, also from worlds that already have them.").push("compat");
        for (String id : MODULES) {
            TOGGLES.put(id, b.define(id, true));
        }
        b.pop();
        b.comment("Parts of Forsaken Magic itself. Takes effect after a restart. Items already made stay and keep working.",
                "Players and the server should use the same settings, or the book can miss pages.").push("features");
        FEATURES.put("lust", b.comment("Luxuria crystals from mobs, breeding, blows, spells and enchantments, the Sub Collar, the Riding Crop and the whips",
                "made from it, and everything made from Luxuria alone. Chests in the Nether can still hold one.").define("lust", true));
        FEATURES.put("gluttony", b.comment("The Arcane Cake and the Ring of Nutrition.").define("gluttony", true));
        FEATURES.put("hardcore_gluttony", b.comment("Makes the Arcane Cake and the Ring of Nutrition cost Blocks of Nether Star.").define("hardcore_gluttony", false));
        FEATURES.put("emerald_transmutation", b.comment("The crucible recipe that multiplies emerald nuggets.").define("emerald_transmutation", true));
        b.pop();
        SPEC = b.build();
    }

    public static final MapCodec<Condition> CONDITION_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("modid").forGetter(Condition::modid)).apply(i, Condition::new));

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, ForsakenMagic.MODID);

    static {
        CONDITIONS.register("compat", () -> CONDITION_CODEC);
        CONDITIONS.register("feature", () -> Feature.CODEC);
    }

    private FMCompat() {
    }

    /** Called first in the mod constructor: loads the config file, so every later module check can read it. */
    public static void register(ModContainer container, IEventBus modBus) {
        container.registerConfig(ModConfig.Type.STARTUP, SPEC, FILE);
        CONDITIONS.register(modBus);
    }

    /** True when the mod is installed and its compat is switched on. */
    public static boolean enabled(String modid) {
        return ModList.get().isLoaded(modid) && on(modid);
    }

    /** The config switch alone (for compat that works through shared tags or other mods' blocks). */
    public static boolean on(String modid) {
        ModConfigSpec.BooleanValue v = TOGGLES.get(modid);
        if (v == null) {
            return true;
        }
        try {
            return v.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }

    /** A switch of the {@code [features]} section. */
    public static boolean feature(String name) {
        ModConfigSpec.BooleanValue v = FEATURES.get(name);
        if (v == null) {
            throw new IllegalArgumentException("Unknown Forsaken Magic feature " + name);
        }
        try {
            return v.getAsBoolean();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }

    /** {@code {"type": "forsakenmagic:feature", "feature": "lust"}}: that feature is switched on. */
    public record Feature(String feature) implements ICondition {
        static final MapCodec<Feature> CODEC = Codec.STRING.validate(s -> FEATURES.containsKey(s)
                ? com.mojang.serialization.DataResult.success(s) : com.mojang.serialization.DataResult.error(() -> "Unknown feature " + s))
                .fieldOf("feature").xmap(Feature::new, Feature::feature);

        @Override
        public boolean test(IContext context) {
            return FMCompat.feature(feature);
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    /** {@code {"type": "forsakenmagic:compat", "modid": "x"}}: the mod is installed and its compat is on. */
    public record Condition(String modid) implements ICondition {
        @Override
        public boolean test(IContext context) {
            return enabled(modid);
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CONDITION_CODEC;
        }
    }
}
