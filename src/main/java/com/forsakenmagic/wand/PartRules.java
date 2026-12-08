package com.forsakenmagic.wand;

import com.forsakenmagic.FMDataMaps;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.mixin.CapAccess;
import com.forsakenmagic.mixin.RodAccess;
import com.google.gson.JsonParser;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandRodPrimalOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;

public final class PartRules {
    private static final Codec<ResourceKey<IAspect>> ASPECT = ResourceKey.codec(IAspect.REGISTRY_KEY);

    public record Passive(ResourceKey<IAspect> aspect, WandRodPrimalOnUpdate update) {
        private Passive(ResourceKey<IAspect> aspect) {
            this(aspect, new WandRodPrimalOnUpdate(aspect));
        }
        private static final Codec<Passive> CODEC = ASPECT.xmap(Passive::new, Passive::aspect);
    }

    public record Rod(int capacity, int craftCost, List<ResourceKey<IAspect>> aspects, Optional<Passive> passive,
                      List<String> namespaces, List<ResourceKey<Level>> dimensions) {
        public static final Codec<Rod> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 1_000_000).fieldOf("capacity").forGetter(Rod::capacity),
                Codec.intRange(0, 1_000_000).fieldOf("craft_cost").forGetter(Rod::craftCost),
                ASPECT.listOf().fieldOf("aspects").forGetter(Rod::aspects),
                Passive.CODEC.optionalFieldOf("passive").forGetter(Rod::passive),
                Codec.STRING.listOf().optionalFieldOf("dimension_namespaces", List.of()).forGetter(Rod::namespaces),
                ResourceKey.codec(Registries.DIMENSION).listOf().optionalFieldOf("dimensions", List.of()).forGetter(Rod::dimensions)
        ).apply(i, Rod::new));

        public boolean allows(Level level) {
            return (namespaces.isEmpty() && dimensions.isEmpty()) || dimensions.contains(level.dimension())
                    || namespaces.contains(level.dimension().identifier().getNamespace());
        }
    }

    /** The element a cap puts on creatures its wand's damaging spells hit. */
    public enum Element implements StringRepresentable {
        FIRE, ICE, LIGHTNING, VOID;

        public static final Codec<Element> CODEC = StringRepresentable.fromEnum(Element::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * What a creature hit by a damaging spell from a wand with this cap suffers. {@code duration} is in ticks.
     * {@code strength}: fire and lightning deal that much extra damage of their element, ice slows by that level.
     * {@code mob_effect}: an extra effect from another mod (Ice and Fire's frozen), skipped when it is not registered.
     * {@code stronger_in} / {@code stronger_factor} (new, 0.17): in that dimension, duration and strength are multiplied
     * by the factor (Froststeel caps in the Undergarden).
     */
    public record HitEffect(Element type, int duration, float strength, Optional<Identifier> mobEffect,
                            Optional<ResourceKey<Level>> strongerIn, float strongerFactor) {
        public static final Codec<HitEffect> CODEC = RecordCodecBuilder.create(i -> i.group(
                Element.CODEC.fieldOf("type").forGetter(HitEffect::type),
                Codec.intRange(1, 6000).fieldOf("duration").forGetter(HitEffect::duration),
                Codec.floatRange(0, 100).fieldOf("strength").forGetter(HitEffect::strength),
                Identifier.CODEC.optionalFieldOf("mob_effect").forGetter(HitEffect::mobEffect),
                ResourceKey.codec(Registries.DIMENSION).optionalFieldOf("stronger_in").forGetter(HitEffect::strongerIn),
                Codec.floatRange(0, 10).optionalFieldOf("stronger_factor", 1.0F).forGetter(HitEffect::strongerFactor)
        ).apply(i, HitEffect::new));

        /** The multiplier for a hit landing in {@code level}. */
        public float factorIn(Level level) {
            return strongerIn.isPresent() && strongerIn.get().equals(level.dimension()) ? strongerFactor : 1.0F;
        }
    }

    public record Cap(float base, float special, List<ResourceKey<IAspect>> aspects, int craftCost,
                      List<ResourceKey<IAspect>> chargeAspects, Optional<HitEffect> hitEffect) {
        public static final Codec<Cap> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0, 100).fieldOf("base").forGetter(Cap::base),
                Codec.floatRange(0, 100).fieldOf("special").forGetter(Cap::special),
                ASPECT.listOf().fieldOf("aspects").forGetter(Cap::aspects),
                Codec.intRange(0, 1_000_000).fieldOf("craft_cost").forGetter(Cap::craftCost),
                ASPECT.listOf().optionalFieldOf("charge_aspects", List.of()).forGetter(Cap::chargeAspects),
                HitEffect.CODEC.optionalFieldOf("hit_effect").forGetter(Cap::hitEffect)
        ).apply(i, Cap::new));
    }

    // Wand parts exist before the server loads pack data. Initialize them from the same shipped files.
    private static final class Bundled {
        static final Map<String, Rod> RODS = read("wand_rod/core_rules", Rod.CODEC);
        static final Map<String, Cap> CAPS = read("wand_cap/cap_rules", Cap.CODEC);
        static final Rod FOREIGN = new Rod(1, 0, TTAspects.PRIMALS, Optional.empty(), List.of(), List.of());

        private static <T> Map<String, T> read(String name, Codec<T> codec) {
            String path = "/data/forsakenmagic/data_maps/thaumaturge/" + name + ".json";
            var stream = PartRules.class.getResourceAsStream(path);
            if (stream == null) throw new IllegalStateException("Missing " + path);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                var values = JsonParser.parseReader(reader).getAsJsonObject().get("values");
                return Codec.unboundedMap(Codec.STRING, codec).parse(JsonOps.INSTANCE, values).getOrThrow();
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot read " + path, ex);
            }
        }
    }

    public static Rod initialRod(String name) {
        return Bundled.RODS.get(ForsakenMagic.id(name).toString());
    }

    public static Cap initialCap(String name) {
        return Bundled.CAPS.get(ForsakenMagic.id(name).toString());
    }

    public static Rod rod(ItemStack wand) {
        var registry = FMRegistry.RODS.getRegistry().get();
        var rod = WandVisHelper.partsOf(wand).rod();
        Rod rules = registry.wrapAsHolder(rod).getData(FMDataMaps.CORE_RULES);
        return rules != null ? rules : Bundled.RODS.getOrDefault(registry.getKey(rod).toString(), Bundled.FOREIGN);
    }

    public static Cap cap(WandCap cap) {
        var registry = FMRegistry.CAPS.getRegistry().get();
        Cap rules = registry.wrapAsHolder(cap).getData(FMDataMaps.CAP_RULES);
        return rules != null ? rules : Bundled.CAPS.get(registry.getKey(cap).toString());
    }

    public static void passive(ItemStack wand, Player player) {
        if (!player.level().isClientSide()) {
            rod(wand).passive().ifPresent(passive -> passive.update().onUpdate(wand, player));
        }
    }

    public static void reload(DataMapsUpdatedEvent event) {
        event.ifRegistry(WandRod.REGISTRY_KEY, registry -> {
            for (var entry : registry.entrySet()) {
                if (!ForsakenMagic.MODID.equals(entry.getKey().identifier().getNamespace())) {
                    continue;
                }
                var holder = registry.wrapAsHolder(entry.getValue());
                Rod rules = holder.getData(FMDataMaps.CORE_RULES);
                if (rules == null) rules = Bundled.RODS.get(entry.getKey().identifier().toString());
                if (rules == null) continue;
                var part = (RodAccess) (Object) entry.getValue();
                part.forsakenmagic$setCapacity(rules.capacity());
                part.forsakenmagic$setCraftCost(rules.craftCost());
            }
        });
        event.ifRegistry(WandCap.REGISTRY_KEY, registry -> {
            for (var entry : FMRegistry.CAPS.getEntries()) {
                Cap rules = cap(entry.get());
                if (rules == null) continue;
                var part = (CapAccess) (Object) entry.get();
                part.forsakenmagic$setBase(rules.base());
                part.forsakenmagic$setSpecial(rules.special());
                part.forsakenmagic$setAspects(rules.aspects());
                part.forsakenmagic$setCraftCost(rules.craftCost());
            }
        });
    }

    private PartRules() {}
}
