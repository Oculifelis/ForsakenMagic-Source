package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.warp.IPlayerWarp;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

/**
 * Warp Transfer (with Warp Theory): pushes up to {@code warp + warp_per_power * power} of the caster's temporary warp
 * (then normal warp when {@code normal_too}) onto the creature reached. A player takes it as temporary warp; any other
 * creature takes {@code damage_per_warp} magic damage for each point instead. Only a player caster has warp to give.
 * The spell part file only loads when Warp Theory is installed.
 */
public final class WarpTransferEffect extends AbstractEffectBehavior {
    public static final MapCodec<WarpTransferEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 100).optionalFieldOf("warp", 1).forGetter(e -> e.warp),
            Codec.floatRange(0, 100).optionalFieldOf("warp_per_power", 1.0F).forGetter(e -> e.perPower),
            Codec.BOOL.optionalFieldOf("normal_too", false).forGetter(e -> e.normalToo),
            Codec.floatRange(0, 100).optionalFieldOf("damage_per_warp", 2.0F).forGetter(e -> e.damagePerWarp),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, WarpTransferEffect::new));

    private final int warp;
    private final float perPower;
    private final boolean normalToo;
    private final float damagePerWarp;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public WarpTransferEffect(int warp, float perPower, boolean normalToo, float damagePerWarp, float reach, Optional<Holder<SoundEvent>> sound) {
        this.warp = warp;
        this.perPower = perPower;
        this.normalToo = normalToo;
        this.damagePerWarp = damagePerWarp;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.WARP_TRANSFER.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        if (!(ctx.caster() instanceof ServerPlayer caster)) {
            return;
        }
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (victim == null || victim == caster || ctx.isAlly(victim) || !FMSpell.claim(ctx, target, victim)) {
            return;
        }
        IPlayerWarp own = WarpHelper.getWarp(caster);
        if (own == null) {
            return;
        }
        int want = Math.round(warp + perPower * power);
        int moved = take(caster, own, WarpType.TEMPORARY, want);
        if (normalToo && moved < want) {
            moved += take(caster, own, WarpType.NORMAL, want - moved);
        }
        if (moved <= 0) {
            return;
        }
        if (victim instanceof ServerPlayer other) {
            WarpHelper.addWarp(other, moved, WarpType.TEMPORARY);
        } else {
            victim.hurtServer(ctx.level(), FMSpell.arcane(ctx), moved * damagePerWarp);
        }
        ctx.level().sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getY(0.6), victim.getZ(), 8 + moved * 2, 0.3, 0.4, 0.3, 0.05);
        FMSpell.play(ctx, sound, victim.position(), 0.9F, 0.5F);
    }

    private static int take(ServerPlayer caster, IPlayerWarp warp, WarpType type, int amount) {
        int before = warp.get(type);
        int n = Math.min(before, amount);
        if (n > 0) {
            WarpHelper.addWarp(caster, -n, type);
        }
        return n;
    }
}
