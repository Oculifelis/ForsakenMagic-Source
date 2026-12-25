package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

/**
 * Siphon: drains life from the creature reached, {@code damage + damage_per_power * power} magic damage, and heals
 * the caster by {@code heal_fraction} of the health it really lost.
 */
public final class SiphonEffect extends AbstractEffectBehavior {
    public static final MapCodec<SiphonEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 100).optionalFieldOf("damage", 2.0F).forGetter(e -> e.damage),
            Codec.floatRange(0, 100).optionalFieldOf("damage_per_power", 1.0F).forGetter(e -> e.perPower),
            Codec.floatRange(0, 4).optionalFieldOf("heal_fraction", 0.5F).forGetter(e -> e.healFraction),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, SiphonEffect::new));

    private final float damage;
    private final float perPower;
    private final float healFraction;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public SiphonEffect(float damage, float perPower, float healFraction, float reach, Optional<Holder<SoundEvent>> sound) {
        this.damage = damage;
        this.perPower = perPower;
        this.healFraction = healFraction;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.SIPHON.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        LivingEntity caster = ctx.caster();
        if (caster == null || victim == null || victim == caster || !FMSpell.claim(ctx, target, victim)) {
            return;
        }
        float before = victim.getHealth() + victim.getAbsorptionAmount();
        victim.hurtServer(ctx.level(), FMSpell.shadow(ctx), damage + perPower * power);
        float lost = Math.max(0, before - victim.getHealth() - victim.getAbsorptionAmount());
        if (lost > 0) {
            caster.heal(lost * healFraction);
            ctx.level().sendParticles(ParticleTypes.DAMAGE_INDICATOR, victim.getX(), victim.getY(0.6), victim.getZ(), Math.min(10, (int) lost), 0.3, 0.3, 0.3, 0.1);
            FMSpell.play(ctx, sound, victim.position(), 0.8F, 0.7F);
        }
    }
}
