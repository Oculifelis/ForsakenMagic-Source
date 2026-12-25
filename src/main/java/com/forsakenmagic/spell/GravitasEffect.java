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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gravitas: a heavy well where the spell lands. Creatures (never the caster or allies) and dropped items within
 * {@code radius + radius_per_power * power} are dragged toward its centre and slowed for {@code slow_ticks}.
 */
public final class GravitasEffect extends AbstractEffectBehavior {
    public static final MapCodec<GravitasEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(1, 32).optionalFieldOf("radius", 5.0F).forGetter(e -> e.radius),
            Codec.floatRange(0, 16).optionalFieldOf("radius_per_power", 1.0F).forGetter(e -> e.radiusPerPower),
            Codec.floatRange(0, 5).optionalFieldOf("strength", 0.6F).forGetter(e -> e.strength),
            Codec.floatRange(0, 5).optionalFieldOf("strength_per_power", 0.15F).forGetter(e -> e.strengthPerPower),
            Codec.intRange(0, 1200).optionalFieldOf("slow_ticks", 60).forGetter(e -> e.slowTicks),
            Codec.intRange(0, 9).optionalFieldOf("slow_level", 1).forGetter(e -> e.slowLevel),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 24.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, GravitasEffect::new));

    private final float radius;
    private final float radiusPerPower;
    private final float strength;
    private final float strengthPerPower;
    private final int slowTicks;
    private final int slowLevel;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public GravitasEffect(float radius, float radiusPerPower, float strength, float strengthPerPower, int slowTicks, int slowLevel, float reach,
            Optional<Holder<SoundEvent>> sound) {
        this.radius = radius;
        this.radiusPerPower = radiusPerPower;
        this.strength = strength;
        this.strengthPerPower = strengthPerPower;
        this.slowTicks = slowTicks;
        this.slowLevel = slowLevel;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.GRAVITAS.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        Vec3 centre = FMSpell.point(ctx, target, reach);
        double r = radius + radiusPerPower * power;
        double pull = strength + strengthPerPower * power;
        LivingEntity caster = ctx.caster();
        for (Entity e : ctx.level().getEntities((Entity) null, new AABB(centre, centre).inflate(r),
                e -> e.isAlive() && e != caster && !e.isSpectator() && (e instanceof ItemEntity || (e instanceof LivingEntity l && !ctx.isAlly(l))))) {
            Vec3 toward = centre.subtract(e.position());
            double dist = toward.length();
            if (dist > r || dist < 0.5 || !FMSpell.claim(ctx, target, e)) {
                continue;
            }
            FMSpell.push(e, e.getDeltaMovement().add(toward.normalize().scale(Math.min(pull, dist * 0.4))));
            if (e instanceof LivingEntity living && slowTicks > 0) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, slowLevel), caster);
            }
        }
        ctx.level().sendParticles(ParticleTypes.PORTAL, centre.x, centre.y + 0.5, centre.z, 40, r / 3, 0.5, r / 3, 0.6);
        FMSpell.play(ctx, sound, centre, 1.0F, 0.5F);
    }
}
