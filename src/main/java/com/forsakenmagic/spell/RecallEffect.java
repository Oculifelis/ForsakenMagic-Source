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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Recall: yanks the creature or dropped item reached back toward the caster at {@code speed + speed_per_power * power}
 * blocks a tick (at most {@code max_speed}), with a small lift so it clears the ground. {@code affects_players} false
 * leaves players alone.
 */
public final class RecallEffect extends AbstractEffectBehavior {
    public static final MapCodec<RecallEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 10).optionalFieldOf("speed", 0.8F).forGetter(e -> e.speed),
            Codec.floatRange(0, 10).optionalFieldOf("speed_per_power", 0.3F).forGetter(e -> e.perPower),
            Codec.floatRange(0, 10).optionalFieldOf("max_speed", 3.0F).forGetter(e -> e.maxSpeed),
            Codec.floatRange(0, 2).optionalFieldOf("lift", 0.35F).forGetter(e -> e.lift),
            Codec.BOOL.optionalFieldOf("affects_players", true).forGetter(e -> e.players),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 24.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, RecallEffect::new));

    private final float speed;
    private final float perPower;
    private final float maxSpeed;
    private final float lift;
    private final boolean players;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public RecallEffect(float speed, float perPower, float maxSpeed, float lift, boolean players, float reach, Optional<Holder<SoundEvent>> sound) {
        this.speed = speed;
        this.perPower = perPower;
        this.maxSpeed = maxSpeed;
        this.lift = lift;
        this.players = players;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.RECALL.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        Entity e = FMSpell.entity(ctx, target, reach).orElse(null);
        if (ctx.caster() == null || e == null || e == ctx.caster() || (e instanceof Player && !players) || !FMSpell.claim(ctx, target, e)) {
            return;
        }
        Vec3 toward = ctx.caster().position().subtract(e.position());
        double dist = toward.length();
        if (dist < 1.5) {
            return;
        }
        double v = Math.min(maxSpeed, Math.min(speed + perPower * power, dist * 0.3));
        double give = e instanceof LivingEntity living
                ? Math.max(0, 1 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) : 1;
        if (give <= 0) {
            return;
        }
        FMSpell.push(e, toward.normalize().scale(v).add(0, lift, 0).scale(give));
        FMSpell.play(ctx, sound, e.position(), 0.8F, 1.3F);
    }
}
