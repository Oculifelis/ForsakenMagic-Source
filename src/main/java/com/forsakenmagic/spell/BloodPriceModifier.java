package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Blood Price: part of the spell's vis cost is paid in health. Each level of the part takes {@code vis_per_level} of the
 * vis cost away (never more than all of it), costs {@code health_per_level} health and makes the whole spell
 * {@code power_per_level} stronger. Health is reserved before the wand pays vis and restored if the wand refuses the cast. A caster too weak to pay casts the spell unchanged.
 */
public final class BloodPriceModifier extends AbstractModifierBehavior {
    public static final MapCodec<BloodPriceModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 40).optionalFieldOf("health_per_level", 2.0F).forGetter(e -> e.healthPerLevel),
            Codec.floatRange(0, 1).optionalFieldOf("vis_per_level", 0.2F).forGetter(e -> e.visPerLevel),
            Codec.floatRange(0, 10).optionalFieldOf("power_per_level", 0.35F).forGetter(e -> e.powerPerLevel)).apply(i, BloodPriceModifier::new));

    private final float healthPerLevel;
    private final float visPerLevel;
    private final float powerPerLevel;

    public BloodPriceModifier(float healthPerLevel, float visPerLevel, float powerPerLevel) {
        this.healthPerLevel = healthPerLevel;
        this.visPerLevel = visPerLevel;
        this.powerPerLevel = powerPerLevel;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.BLOOD_PRICE.get();
    }

    /** The price is settled in {@link #reserve}; the spell itself passes through unchanged. */
    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        return state;
    }

    /** Takes {@code share} of the health price and returns what was taken. */
    public static float reserve(SpellCastEvent.Pre event, float share) {
        LivingEntity caster = event.caster();
        if (event.isCanceled() || !(caster.level() instanceof ServerLevel level)) {
            return 0;
        }
        float health = 0;
        float visCut = 0;
        float powerUp = 0;
        for (SpellNode node : event.spell().nodes()) {
            if (SpellParts.behavior(level, node) instanceof BloodPriceModifier price) {
                int lvl = Math.max(1, node.settings().getOrDefault("level", 1));
                health += price.healthPerLevel * lvl;
                visCut += price.visPerLevel * lvl;
                powerUp += price.powerPerLevel * lvl;
            }
        }
        health *= share;
        if (!payHealth(caster, health)) {
            return 0;
        }
        event.setVisCost(event.visCost() * Math.max(0, 1 - Math.min(1, visCut)));
        event.setPower(event.power() * (1 + powerUp));
        return health;
    }

    /** Health spent as a reagent has a one-health-point floor and is separate from combat damage. */
    static boolean payHealth(LivingEntity caster, float amount) {
        float health = caster.getHealth();
        if (!caster.isAlive() || amount <= 0 || health <= amount + 1 || health - amount == health) {
            return false;
        }
        caster.setHealth(health - amount);
        return true;
    }
}
