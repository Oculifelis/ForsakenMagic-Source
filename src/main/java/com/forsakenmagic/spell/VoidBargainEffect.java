package com.forsakenmagic.spell;

import com.forsakenmagic.compat.VoidscapeCompat;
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;

/**
 * Void Bargain (new, 0.17 on 26.1.2, 0.19 on 1.21.1, Voidscape): once per cast, a player caster trades Voidscape Infusion for temporary warp,
 * up to {@code warp + warp_per_power * power} warp at {@code infusion_per_warp} Infusion each. Sneaking runs it the
 * other way: temporary warp leaves and Infusion comes back at the same rate. The part file only loads with Voidscape.
 */
public final class VoidBargainEffect extends AbstractEffectBehavior {
    public static final MapCodec<VoidBargainEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(1, 600).optionalFieldOf("infusion_per_warp", 30.0F).forGetter(e -> e.infusionPerWarp),
            Codec.intRange(0, 100).optionalFieldOf("warp", 1).forGetter(e -> e.warp),
            Codec.floatRange(0, 100).optionalFieldOf("warp_per_power", 1.0F).forGetter(e -> e.perPower),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, VoidBargainEffect::new));

    private final float infusionPerWarp;
    private final int warp;
    private final float perPower;
    private final Optional<Holder<SoundEvent>> sound;

    public VoidBargainEffect(float infusionPerWarp, int warp, float perPower, Optional<Holder<SoundEvent>> sound) {
        this.infusionPerWarp = infusionPerWarp;
        this.warp = warp;
        this.perPower = perPower;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.VOID_BARGAIN.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        if (index != 0 || !(ctx.caster() instanceof ServerPlayer caster)) {
            return;
        }
        IPlayerWarp own = WarpHelper.getWarp(caster);
        if (own == null) {
            return;
        }
        int want = Math.round(warp + perPower * power);
        if (want <= 0) {
            return;
        }
        float infusion = VoidscapeCompat.infusion(caster);
        int moved;
        if (caster.isShiftKeyDown()) {
            int room = (int) Math.floor((VoidscapeCompat.MAX_METER - infusion) / infusionPerWarp);
            moved = Math.min(Math.min(want, room), own.get(WarpType.TEMPORARY));
            if (moved <= 0 || !VoidscapeCompat.setInfusion(caster, infusion + moved * infusionPerWarp)) {
                caster.displayClientMessage(Component.translatable("message.forsakenmagic.void_bargain.nothing"), true);
                return;
            }
            WarpHelper.addWarp(caster, -moved, WarpType.TEMPORARY);
        } else {
            moved = Math.min(want, (int) Math.floor(infusion / infusionPerWarp));
            if (moved <= 0 || !VoidscapeCompat.setInfusion(caster, infusion - moved * infusionPerWarp)) {
                caster.displayClientMessage(Component.translatable("message.forsakenmagic.void_bargain.nothing"), true);
                return;
            }
            WarpHelper.addWarp(caster, moved, WarpType.TEMPORARY);
        }
        ServerLevel level = ctx.level();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, caster.getX(), caster.getY(0.5), caster.getZ(), 10 + moved * 4, 0.4, 0.6, 0.4, 0.05);
        level.sendParticles(ParticleTypes.WITCH, caster.getX(), caster.getY(0.8), caster.getZ(), 4 + moved * 2, 0.3, 0.3, 0.3, 0.02);
        FMSpell.play(ctx, sound, caster.position(), 0.9F, caster.isShiftKeyDown() ? 1.3F : 0.6F);
    }
}
