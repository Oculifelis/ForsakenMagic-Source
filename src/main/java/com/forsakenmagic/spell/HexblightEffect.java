package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Hexblight (with Tainted Magic): the caster's own warp spills onto the creature reached as {@code count +
 * count_per_power * power} different afflictions picked from the {@code effects} tag (Tainted Magic's warp afflictions
 * by default). Each lasts {@code seconds + seconds_per_warp} for every point of the caster's warp (at most
 * {@code max_seconds}). The spell part file only loads when Tainted Magic is installed.
 */
public final class HexblightEffect extends AbstractEffectBehavior {
    public static final MapCodec<HexblightEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            TagKey.codec(Registries.MOB_EFFECT).fieldOf("effects").forGetter(e -> e.effects),
            Codec.intRange(0, 16).optionalFieldOf("count", 1).forGetter(e -> e.count),
            Codec.floatRange(0, 16).optionalFieldOf("count_per_power", 0.5F).forGetter(e -> e.perPower),
            Codec.floatRange(0, 600).optionalFieldOf("seconds", 6.0F).forGetter(e -> e.seconds),
            Codec.floatRange(0, 60).optionalFieldOf("seconds_per_warp", 0.25F).forGetter(e -> e.perWarp),
            Codec.floatRange(0, 3600).optionalFieldOf("max_seconds", 30.0F).forGetter(e -> e.maxSeconds),
            Codec.intRange(0, 9).optionalFieldOf("amplifier", 0).forGetter(e -> e.amplifier),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, HexblightEffect::new));

    private final TagKey<MobEffect> effects;
    private final int count;
    private final float perPower;
    private final float seconds;
    private final float perWarp;
    private final float maxSeconds;
    private final int amplifier;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public HexblightEffect(TagKey<MobEffect> effects, int count, float perPower, float seconds, float perWarp, float maxSeconds, int amplifier,
            float reach, Optional<Holder<SoundEvent>> sound) {
        this.effects = effects;
        this.count = count;
        this.perPower = perPower;
        this.seconds = seconds;
        this.perWarp = perWarp;
        this.maxSeconds = maxSeconds;
        this.amplifier = amplifier;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.HEXBLIGHT.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (victim == null || victim == ctx.caster() || ctx.isAlly(victim) || !FMSpell.claim(ctx, target, victim)) {
            return;
        }
        List<Holder<MobEffect>> pool = new ArrayList<>();
        BuiltInRegistries.MOB_EFFECT.getTagOrEmpty(effects).forEach(pool::add);
        if (pool.isEmpty()) {
            return;
        }
        Collections.shuffle(pool, new java.util.Random(ctx.random().nextLong()));
        int warp = ctx.caster() instanceof Player p ? WarpHelper.getActualWarp(p) : 0;
        int ticks = Math.round(Math.min(maxSeconds, seconds + perWarp * warp) * 20);
        int n = Math.min(pool.size(), Math.round(count + perPower * power));
        for (int k = 0; k < n; k++) {
            victim.addEffect(new MobEffectInstance(pool.get(k), ticks, amplifier), ctx.caster());
        }
        FMSpell.play(ctx, sound, victim.position(), 0.9F, 0.6F);
    }
}
