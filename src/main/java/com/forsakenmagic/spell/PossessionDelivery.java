package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

/**
 * Possession: the rest of the spell starts from the creature the caster last branded with Vice Brand, aimed the way
 * the caster looks, so a spell can reach around corners. The brand must still hold and the creature must be within
 * {@code range} blocks; otherwise the spell fizzles. A part right after Possession acts on the possessed creature;
 * a delivery after it (a bolt, a cloud) sets out from the creature.
 */
public final class PossessionDelivery implements SpellBehavior {
    public static final MapCodec<PossessionDelivery> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(1, 256).optionalFieldOf("range", 64.0F).forGetter(e -> e.range),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, PossessionDelivery::new));

    private final float range;
    private final Optional<Holder<SoundEvent>> sound;

    public PossessionDelivery(float range, Optional<Holder<SoundEvent>> sound) {
        this.range = range;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.POSSESSION.get();
    }

    @Override
    public void execute(CastContext ctx, List<SpellTarget> targets) {
        LivingEntity caster = ctx.caster();
        if (caster == null || !ctx.hasNext()) {
            return;
        }
        LivingEntity host = ViceBrandEffect.marked(caster, ctx.level(), range).orElse(null);
        if (host == null) {
            ctx.level().sendParticles(ParticleTypes.SMOKE, caster.getX(), caster.getEyeY(), caster.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
            return;
        }
        ctx.level().sendParticles(ParticleTypes.SOUL, host.getX(), host.getY(0.8), host.getZ(), 10, 0.3, 0.4, 0.3, 0.03);
        FMSpell.play(ctx, sound, host.position(), 0.7F, 0.6F);
        ctx.proceed(List.of(SpellTarget.entity(host, caster.getLookAngle())));
    }
}
