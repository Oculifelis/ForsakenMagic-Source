package com.forsakenmagic.spell;

import com.forsakenmagic.FMDataMaps;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.spell.FocusTier;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.SpellProblem;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.part.SettingSpec;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.content.spell.SpellText;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellAnalyzer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import javax.annotation.Nullable;

/**
 * Sin foci (new, 0.17): a focus whose item carries the {@code forsakenmagic:sin_focus} data map changes how Thaumaturge
 * prices spells built in it. Runs on the finished {@link SpellSummary} (see {@code SinFocusAnalyzerMixin}): favoured parts
 * cost less complexity or vis and may repeat more often, parts of the other sins cost more vis.
 */
public final class SinFoci {
    private static final String PROBLEM = "spell.thaumaturge.problem.";
    private static final float VIS_PER_COMPLEXITY = SpellAnalyzer.VIS_PER_COMPLEXITY;
    private static final float COOLDOWN_EXPONENT = 1.3F;

    private SinFoci() {
    }

    /** The sin focus rules of the item whose focus tier is exactly {@code tier}, or null for any other focus. */
    @Nullable
    public static SinFocusRules rulesFor(@Nullable FocusTier tier) {
        if (tier == null) {
            return null;
        }
        for (Map.Entry<ResourceKey<Item>, SinFocusRules> e : BuiltInRegistries.ITEM.getDataMap(FMDataMaps.SIN_FOCUS).entrySet()) {
            Optional<Holder.Reference<Item>> holder = BuiltInRegistries.ITEM.getHolder(e.getKey());
            // Identity, not equals: a sin focus may share its numbers with a plain Thaumaturge focus.
            if (holder.isPresent() && holder.get().getData(FocusTier.DATA_MAP) == tier) {
                return e.getValue();
            }
        }
        return null;
    }

    public static SpellSummary adjust(Spell spell, @Nullable FocusTier tier, HolderLookup.Provider registries, SpellSummary summary) {
        SinFocusRules rules = rulesFor(tier);
        if (rules == null) {
            return summary;
        }
        Set<ResourceKey<IAspect>> otherSins = new HashSet<>();
        for (SinFocusRules other : BuiltInRegistries.ITEM.getDataMap(FMDataMaps.SIN_FOCUS).values()) {
            if (!other.aspect().equals(rules.aspect())) {
                otherSins.add(other.aspect());
            }
        }
        Walk walk = new Walk(rules, otherSins, registries);
        for (SpellNode child : spell.root().children()) {
            walk.visit(child);
        }
        if (!walk.changed) {
            return summary;
        }

        int total = walk.adjusted == walk.original ? summary.complexity()
                : Math.max(0, Math.round(summary.complexity() + walk.adjusted - walk.original));
        float vis = Math.max(0.0F, summary.vis() + ((total - summary.complexity()) * VIS_PER_COMPLEXITY + walk.visDelta) * walk.visMultiplier);
        int xp = Math.max(1, Math.round(Mth.sqrt(total)));
        int cooldown = Math.round((5.0F + (float) Math.pow(total, COOLDOWN_EXPONENT) / 6.0F) * walk.cooldownMultiplier);
        int charge = 10 + total / 2;
        int pulse = Mth.clamp(4 + total / 8, 4, 12);

        List<SpellProblem> problems = new ArrayList<>();
        for (SpellProblem problem : summary.problems()) {
            String key = key(problem.message());
            if ((PROBLEM + "too_complex").equals(key)) {
                continue;
            }
            if ((PROBLEM + "repeated").equals(key) && problem.node().isPresent() && walk.raised.contains(problem.node().get().part())) {
                continue;
            }
            problems.add(problem);
        }
        problems.addAll(walk.problems);
        if (total > tier.complexity()) {
            problems.add(SpellProblem.of(SpellText.problem("too_complex", total, tier.complexity()), true));
        }
        problems.sort(Comparator.comparing(problem -> !problem.fatal()));
        return new SpellSummary(total, summary.budget(), vis, xp, summary.crystals(), summary.depth(), summary.branches(), summary.repeats(),
                cooldown, charge, pulse, problems);
    }

    @Nullable
    private static String key(Component message) {
        return message.getContents() instanceof TranslatableContents t ? t.getKey() : null;
    }

    private static final class Walk {
        private final SinFocusRules rules;
        private final Set<ResourceKey<IAspect>> otherSins;
        private final HolderLookup.Provider registries;
        private final Map<ResourceKey<SpellPart>, Integer> uses = new HashMap<>();
        private final Set<ResourceKey<SpellPart>> raised = new HashSet<>();
        private final List<SpellProblem> problems = new ArrayList<>();
        private float original;
        private float adjusted;
        private float visDelta;
        private float visMultiplier = 1.0F;
        private float cooldownMultiplier = 1.0F;
        private boolean changed;

        Walk(SinFocusRules rules, Set<ResourceKey<IAspect>> otherSins, HolderLookup.Provider registries) {
            this.rules = rules;
            this.otherSins = otherSins;
            this.registries = registries;
        }

        void visit(SpellNode node) {
            Optional<SpellPart> found = Spells.part(registries, node.part());
            if (found.isEmpty()) {
                return;
            }
            SpellPart part = found.get();
            int count = uses.merge(node.part(), 1, Integer::sum);
            float weight = (count + 1) / 2.0F;
            float base = SpellAnalyzer.nodeComplexity(node, part, registries);
            float cost = base;
            float factor = 1.0F;

            SinFocusRules.Rule rule = rules.ruleFor(node.part().location());
            if (rule != null) {
                float settings = 0.0F;
                for (SettingSpec spec : part.settings()) {
                    settings += spec.steps(node.settings().getOrDefault(spec.key(), spec.defaultValue())) * spec.complexity();
                }
                cost = (base - settings) * rule.complexity() + settings * rule.complexity() * rule.settingComplexity();
                factor *= rule.vis();
                if (rule.extraMax() > 0 && part.maxPerSpell() > 0) {
                    raised.add(node.part());
                    changed = true;
                    int cap = part.maxPerSpell() + rule.extraMax();
                    if (count == cap + 1) {
                        problems.add(SpellProblem.at(node, SpellText.problem("repeated", SpellText.partName(node.part()), cap), true));
                    }
                }
            }
            Optional<ResourceKey<IAspect>> aspect = part.aspect().resolve(node.aspect(), registries);
            if (aspect.isPresent() && otherSins.contains(aspect.get())) {
                factor *= rules.otherSinVis();
            }

            original += base * weight;
            adjusted += cost * weight;
            if (cost != base) {
                changed = true;
            }
            if (factor != 1.0F) {
                visDelta += (factor - 1.0F) * (cost * weight * VIS_PER_COMPLEXITY + SpellAnalyzer.nodeVis(node, part, registries));
                changed = true;
            }
            visMultiplier *= part.visMultiplier();
            cooldownMultiplier *= part.cooldownMultiplier();
            for (SpellNode child : node.children()) {
                visit(child);
            }
        }
    }
}
