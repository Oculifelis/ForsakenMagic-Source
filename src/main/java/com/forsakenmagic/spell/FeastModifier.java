package com.forsakenmagic.spell;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStat;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellEffectEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Feast (new, 0.17): the parts after it heal the caster by a share of the damage they deal, {@code heal_per_level} for
 * each level. Every cast of a spell holding it costs the caster {@code exhaustion_per_level} food exhaustion for each
 * level (4 exhaustion is one hunger point). A player with an empty food bar is not healed.
 */
public final class FeastModifier extends AbstractModifierBehavior {
    /** The share of damage dealt that heals the caster; 0 means none. */
    public static final SpellStat STAT = new SpellStat(ForsakenMagic.id("feast"), 0.0F);

    public static final MapCodec<FeastModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 1).optionalFieldOf("heal_per_level", 0.15F).forGetter(e -> e.healPerLevel),
            Codec.floatRange(0, 40).optionalFieldOf("exhaustion_per_level", 4.0F).forGetter(e -> e.exhaustionPerLevel))
            .apply(i, FeastModifier::new));

    /** {@code held}: what the victim had left to lose (health and absorption, as the damage event counts both); damage past it feeds nobody. */
    private record Mark(UUID caster, long tick, float share, float held) {
    }

    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();

    private final float healPerLevel;
    private final float exhaustionPerLevel;

    public FeastModifier(float healPerLevel, float exhaustionPerLevel) {
        this.healPerLevel = healPerLevel;
        this.exhaustionPerLevel = exhaustionPerLevel;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.FEAST.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        int level = Math.max(1, ctx.node().settings().getOrDefault("level", 1));
        return state.with(STAT, Math.min(1.0F, state.get(STAT) + healPerLevel * level));
    }

    /** The spell's effect is about to land: remember that its damage feeds the caster. */
    static void onEffect(SpellEffectEvent event) {
        if (event.isCanceled()) {
            return;
        }
        var ctx = event.context();
        LivingEntity caster = ctx.caster();
        float share = ctx.state().get(STAT);
        if (share <= 0 || caster == null || !(event.target().entity().orElse(null) instanceof LivingEntity victim) || victim == caster) {
            return;
        }
        MARKS.put(victim, new Mark(caster.getUUID(), ctx.level().getGameTime(), share, held(victim)));
    }

    private static float held(LivingEntity victim) {
        return victim.getHealth() + victim.getAbsorptionAmount();
    }

    /** The marked spell's own hit, dealt by the caster within a tick, heals the caster. */
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        Mark mark = MARKS.get(victim);
        if (mark == null) {
            return;
        }
        if (level.getGameTime() - mark.tick() > 1) {
            MARKS.remove(victim);
            return;
        }
        // Every hit in the window moves the mark, so the next one counts only what it takes itself.
        float left = held(victim);
        float lost = Math.min(event.getInflictedDamage(), Math.max(0, mark.held() - left));
        MARKS.put(victim, new Mark(mark.caster(), mark.tick(), mark.share(), left));
        if (!(event.getSource().getEntity() instanceof LivingEntity caster) || !caster.getUUID().equals(mark.caster())
                || caster == victim || !caster.isAlive() || lost <= 0) {
            return;
        }
        if (caster instanceof Player player && player.getFoodData().getFoodLevel() <= 0) {
            return;
        }
        caster.heal(lost * mark.share());
        level.sendParticles(ParticleTypes.HEART, caster.getX(), caster.getY(0.9), caster.getZ(), 2, 0.3, 0.2, 0.3, 0.02);
    }

    /** Hunger once per cast (a held spell's pulse owes its own share), for every Feast part's levels together. */
    static void onPost(SpellCastEvent.Post event) {
        if (!(event.caster() instanceof Player player) || !(player.level() instanceof ServerLevel level) || player.getAbilities().instabuild) {
            return;
        }
        float exhaustion = 0;
        for (SpellNode node : event.spell().nodes()) {
            if (SpellParts.behavior(level, node) instanceof FeastModifier feast) {
                exhaustion += feast.exhaustionPerLevel * Math.max(1, node.settings().getOrDefault("level", 1));
            }
        }
        if (exhaustion > 0) {
            player.causeFoodExhaustion(exhaustion * HeldPrice.share());
        }
    }
}
