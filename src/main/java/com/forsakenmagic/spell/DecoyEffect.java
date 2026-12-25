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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;

/**
 * Decoy: marks the creature reached as the target of every hostile mob within {@code radius + radius_per_power *
 * power} (at most {@code max_mobs}), and makes it glow for {@code glow_ticks}. Cast on the caster, the mark falls on
 * the creature looked at.
 */
public final class DecoyEffect extends AbstractEffectBehavior {
    public static final MapCodec<DecoyEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(1, 64).optionalFieldOf("radius", 8.0F).forGetter(e -> e.radius),
            Codec.floatRange(0, 64).optionalFieldOf("radius_per_power", 3.0F).forGetter(e -> e.perPower),
            Codec.intRange(1, 128).optionalFieldOf("max_mobs", 12).forGetter(e -> e.maxMobs),
            Codec.intRange(0, 12000).optionalFieldOf("glow_ticks", 120).forGetter(e -> e.glow),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 24.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, DecoyEffect::new));

    private final float radius;
    private final float perPower;
    private final int maxMobs;
    private final int glow;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public DecoyEffect(float radius, float perPower, int maxMobs, int glow, float reach, Optional<Holder<SoundEvent>> sound) {
        this.radius = radius;
        this.perPower = perPower;
        this.maxMobs = maxMobs;
        this.glow = glow;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.DECOY.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity decoy = FMSpell.victim(ctx, target, reach).orElse(null);
        if (decoy == null || !FMSpell.claim(ctx, target, decoy)) {
            return;
        }
        double r = radius + perPower * power;
        int n = 0;
        for (Mob mob : ctx.level().getEntitiesOfClass(Mob.class, decoy.getBoundingBox().inflate(r),
                m -> m instanceof Enemy && m != decoy && m.isAlive())) {
            if (n++ >= maxMobs) {
                break;
            }
            mob.setTarget(decoy);
            // Piglins and other brain-driven mobs read their target from memory.
            if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
                mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, decoy);
            }
        }
        if (glow > 0) {
            decoy.addEffect(new MobEffectInstance(MobEffects.GLOWING, glow, 0, false, false), ctx.caster());
        }
        FMSpell.play(ctx, sound, decoy.position(), 0.9F, 0.7F);
    }
}
