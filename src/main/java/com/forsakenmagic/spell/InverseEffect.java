package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/**
 * Inverse: turns each effect on the creature reached into its opposite, keeping the time left and the level. The
 * {@code pairs} map lists the opposites and works both ways (speed and slowness, strength and weakness, and so on).
 * It turns at most {@code count + count_per_power * power} effects. Cast on the caster, it works on the caster.
 */
public final class InverseEffect extends AbstractEffectBehavior {
    public static final MapCodec<InverseEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).fieldOf("pairs").forGetter(e -> e.pairs),
            Codec.intRange(0, 64).optionalFieldOf("count", 1).forGetter(e -> e.count),
            Codec.floatRange(0, 64).optionalFieldOf("count_per_power", 1.0F).forGetter(e -> e.perPower),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, InverseEffect::new));

    private final Map<ResourceLocation, ResourceLocation> pairs;
    private final Map<ResourceLocation, ResourceLocation> both = new HashMap<>();
    private final int count;
    private final float perPower;
    private final Optional<Holder<SoundEvent>> sound;

    public InverseEffect(Map<ResourceLocation, ResourceLocation> pairs, int count, float perPower, Optional<Holder<SoundEvent>> sound) {
        this.pairs = pairs;
        this.count = count;
        this.perPower = perPower;
        this.sound = sound;
        pairs.forEach((a, b) -> {
            both.put(a, b);
            both.putIfAbsent(b, a);
        });
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.INVERSE.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        if (!(target.entity().orElse(null) instanceof LivingEntity living) || !FMSpell.claim(ctx, target, living)) {
            return;
        }
        int left = Math.round(count + perPower * power);
        List<MobEffectInstance> active = new ArrayList<>(living.getActiveEffects());
        List<MobEffectInstance> remove = new ArrayList<>();
        List<MobEffectInstance> add = new ArrayList<>();
        for (MobEffectInstance e : active) {
            if (remove.size() >= left) {
                break;
            }
            ResourceLocation from = e.getEffect().unwrapKey().map(k -> k.location()).orElse(null);
            ResourceLocation to = from == null ? null : both.get(from);
            Optional<Holder.Reference<MobEffect>> opposite = to == null ? Optional.empty() : BuiltInRegistries.MOB_EFFECT.getHolder(to);
            if (opposite.isEmpty()) {
                continue;
            }
            remove.add(e);
            add.add(new MobEffectInstance(opposite.get(), e.getDuration(), e.getAmplifier(),
                    e.isAmbient(), e.isVisible(), e.showIcon()));
        }
        remove.forEach(e -> living.removeEffect(e.getEffect()));
        add.forEach(e -> living.addEffect(e, ctx.caster()));
        int turned = add.size();
        if (turned > 0) {
            ctx.level().sendParticles(ParticleTypes.REVERSE_PORTAL, living.getX(), living.getY(0.6), living.getZ(), 12 * turned, 0.3, 0.4, 0.3, 0.05);
            FMSpell.play(ctx, sound, living.position(), 0.8F, 0.6F);
        }
    }
}
