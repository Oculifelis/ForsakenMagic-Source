package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * What a sin focus changes about the spells built in it (data map {@code forsakenmagic:sin_focus} on items, read by
 * {@link SinFoci}). The focus's own limits (complexity, depth, branches, repeats) stay in Thaumaturge's
 * {@code thaumaturge:spell_focus} data map.
 *
 * @param aspect        the focus's sin; parts of the other sins' aspects cost {@code otherSinVis} times the vis
 * @param otherSinVis   vis multiplier for a part whose aspect is another sin focus's aspect
 * @param rules         part rules; the first rule naming a part applies, a rule with no parts covers every part
 */
public record SinFocusRules(ResourceKey<IAspect> aspect, float otherSinVis, List<Rule> rules) {
    public static final Codec<SinFocusRules> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceKey.codec(IAspect.REGISTRY_KEY).fieldOf("aspect").forGetter(SinFocusRules::aspect),
            Codec.floatRange(0, 100).optionalFieldOf("other_sin_vis", 1.0F).forGetter(SinFocusRules::otherSinVis),
            Rule.CODEC.listOf().optionalFieldOf("rules", List.of()).forGetter(SinFocusRules::rules)
    ).apply(i, SinFocusRules::new));

    /**
     * @param parts              spell part ids this rule covers; empty means every part
     * @param complexity         multiplier on the part's whole complexity
     * @param settingComplexity  multiplier on the complexity its settings add (longer, wider, stronger)
     * @param vis                multiplier on the vis the part costs
     * @param extraMax           added to the part's per-spell cap (parts with no cap stay uncapped)
     */
    public record Rule(List<ResourceLocation> parts, float complexity, float settingComplexity, float vis, int extraMax) {
        public static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(Rule::parts),
                Codec.floatRange(0, 100).optionalFieldOf("complexity", 1.0F).forGetter(Rule::complexity),
                Codec.floatRange(0, 100).optionalFieldOf("setting_complexity", 1.0F).forGetter(Rule::settingComplexity),
                Codec.floatRange(0, 100).optionalFieldOf("vis", 1.0F).forGetter(Rule::vis),
                Codec.intRange(0, 64).optionalFieldOf("extra_max", 0).forGetter(Rule::extraMax)
        ).apply(i, Rule::new));

        public boolean covers(ResourceLocation part) {
            return parts.isEmpty() || parts.contains(part);
        }
    }

    /** The first rule covering {@code part}, or null. */
    public Rule ruleFor(ResourceLocation part) {
        for (Rule rule : rules) {
            if (rule.covers(part)) {
                return rule;
            }
        }
        return null;
    }
}
