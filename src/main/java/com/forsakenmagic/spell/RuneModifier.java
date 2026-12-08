package com.forsakenmagic.spell;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStat;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStats;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellEffectEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.LivingEntity;

/**
 * Malum runes as spell modifiers (new, with Malum). One part type; each rune's spell part file
 * (data/forsakenmagic/thaumaturge/spell_part/rune_*.json, loaded only with Malum) sets what it changes:
 * {@code power}, {@code duration}, {@code radius} and {@code speed} multiply those stats for the parts after it,
 * {@code power_spread} makes the power random within that fraction either way, and {@code culling} adds that fraction
 * of power to effects that reach a creature at or under {@code culling_below} of its health.
 */
public final class RuneModifier extends AbstractModifierBehavior {
    public static final MapCodec<RuneModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 10).optionalFieldOf("power", 1.0F).forGetter(e -> e.power),
            Codec.floatRange(0, 10).optionalFieldOf("duration", 1.0F).forGetter(e -> e.duration),
            Codec.floatRange(0, 10).optionalFieldOf("radius", 1.0F).forGetter(e -> e.radius),
            Codec.floatRange(0, 10).optionalFieldOf("speed", 1.0F).forGetter(e -> e.speed),
            Codec.floatRange(0, 1).optionalFieldOf("power_spread", 0.0F).forGetter(e -> e.spread),
            Codec.floatRange(0, 10).optionalFieldOf("culling", 0.0F).forGetter(e -> e.culling),
            Codec.floatRange(0, 1).optionalFieldOf("culling_below", 0.5F).forGetter(e -> e.cullingBelow))
            .apply(i, RuneModifier::new));

    /** Extra power, as a fraction, against wounded creatures; carried in the spell state to the effects. */
    static final SpellStat CULLING = new SpellStat(ForsakenMagic.id("culling"), 0.0F);
    /** The health fraction at or under which culling applies. */
    static final SpellStat CULLING_BELOW = new SpellStat(ForsakenMagic.id("culling_below"), 0.0F);

    private final float power;
    private final float duration;
    private final float radius;
    private final float speed;
    private final float spread;
    private final float culling;
    private final float cullingBelow;

    public RuneModifier(float power, float duration, float radius, float speed, float spread, float culling, float cullingBelow) {
        this.power = power;
        this.duration = duration;
        this.radius = radius;
        this.speed = speed;
        this.spread = spread;
        this.culling = culling;
        this.cullingBelow = cullingBelow;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.RUNE.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        float p = power;
        if (spread > 0) {
            p *= 1 + spread * (2 * ctx.random().nextFloat() - 1);
        }
        SpellState out = state;
        if (p != 1) {
            out = out.multiply(SpellStats.POWER, p);
        }
        if (duration != 1) {
            out = out.multiply(SpellStats.DURATION, duration);
        }
        if (radius != 1) {
            out = out.multiply(SpellStats.RADIUS, radius);
        }
        if (speed != 1) {
            out = out.multiply(SpellStats.SPEED, speed);
        }
        if (culling > 0) {
            out = out.add(CULLING, culling).with(CULLING_BELOW, Math.max(cullingBelow, out.get(CULLING_BELOW)));
        }
        return out;
    }

    /** Culling: an effect reaching a wounded creature works at more power. */
    static void onEffect(SpellEffectEvent event) {
        SpellState state = event.context().state();
        float bonus = state.get(CULLING);
        if (bonus <= 0 || !(event.target().entity().orElse(null) instanceof LivingEntity victim) || victim.getMaxHealth() <= 0) {
            return;
        }
        if (victim.getHealth() <= victim.getMaxHealth() * state.get(CULLING_BELOW)) {
            event.setPower(event.power() * (1 + bonus));
        }
    }
}
