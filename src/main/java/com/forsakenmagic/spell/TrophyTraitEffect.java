package com.forsakenmagic.spell;

import com.forsakenmagic.compat.TwilightCompat;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Twilight Forest trophy traits (new, 0.17): spell effects that carry a boss's trick. Each part names the one-use
 * Trophy Charge it needs; inscribing a spell that holds the part uses up one charge per part from the inscriber's
 * inventory. The part JSON only loads with Twilight Forest.
 *
 * <p>{@code dash} (Naga) throws the caster toward the target. {@code shield} (Lich) gives the caster Twilight Forest's
 * fortification shields, as the Scepter of Fortification does: strength plus strength per power, rounded, at most
 * {@value #MAX_SHIELDS}. {@code burst} (Hydra, Ur-Ghast) burns every creature around the point the spell reaches.
 */
public final class TrophyTraitEffect extends AbstractEffectBehavior implements InscriptionCosts.Cost {
    /** Lich Ward never gives more shields than this; the Scepter of Fortification gives 5. */
    public static final int MAX_SHIELDS = 8;

    public enum Trait implements StringRepresentable {
        DASH, SHIELD, BURST;

        public static final Codec<Trait> CODEC = StringRepresentable.fromEnum(Trait::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final MapCodec<TrophyTraitEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Trait.CODEC.fieldOf("trait").forGetter(e -> e.trait),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("charge").forGetter(e -> e.charge),
            Codec.floatRange(0, 100).optionalFieldOf("strength", 1.5F).forGetter(e -> e.strength),
            Codec.floatRange(0, 100).optionalFieldOf("strength_per_power", 0.5F).forGetter(e -> e.perPower),
            Codec.floatRange(0, 32).optionalFieldOf("radius", 3.0F).forGetter(e -> e.radius),
            Codec.intRange(0, 600).optionalFieldOf("seconds", 4).forGetter(e -> e.seconds),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, TrophyTraitEffect::new));

    private final Trait trait;
    private final Item charge;
    private final float strength;
    private final float perPower;
    private final float radius;
    private final int seconds;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public TrophyTraitEffect(Trait trait, Item charge, float strength, float perPower, float radius, int seconds, float reach,
                             Optional<Holder<SoundEvent>> sound) {
        this.trait = trait;
        this.charge = charge;
        this.strength = strength;
        this.perPower = perPower;
        this.radius = radius;
        this.seconds = seconds;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.TROPHY_TRAIT.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity caster = ctx.caster();
        ServerLevel level = ctx.level();
        float amount = strength + perPower * power;
        switch (trait) {
            case DASH -> {
                if (index != 0 || caster == null || caster.isPassenger()) {
                    return;
                }
                Vec3 toward = FMSpell.point(ctx, target, reach).subtract(caster.position());
                if (toward.lengthSqr() < 0.25) {
                    toward = caster.getLookAngle();
                }
                FMSpell.push(caster, toward.normalize().scale(amount).add(0, 0.2, 0));
                level.sendParticles(ParticleTypes.CLOUD, caster.getX(), caster.getY(0.3), caster.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
                FMSpell.play(ctx, sound, caster.position(), 1.0F, 1.2F);
            }
            case SHIELD -> {
                if (index != 0 || caster == null) {
                    return;
                }
                int shields = Math.min(MAX_SHIELDS, Math.max(1, Math.round(amount)));
                if (!TwilightCompat.grantShields(caster, shields)) {
                    return;
                }
                level.sendParticles(ParticleTypes.ENCHANT, caster.getX(), caster.getY(0.5), caster.getZ(), 24, 0.5, 0.6, 0.5, 0.4);
                FMSpell.play(ctx, sound, caster.position(), 1.0F, 1.0F);
            }
            case BURST -> {
                Vec3 centre = FMSpell.point(ctx, target, reach);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius),
                        e -> e.isAlive() && e != caster && !e.isSpectator() && !ctx.isAlly(e))) {
                    if (victim.distanceToSqr(centre) > radius * radius || !FMSpell.claim(ctx, target, victim)) {
                        continue;
                    }
                    victim.hurtServer(level, level.damageSources().source(DamageTypes.ON_FIRE, caster), amount);
                    victim.igniteForSeconds(seconds);
                }
                level.sendParticles(ParticleTypes.FLAME, centre.x, centre.y + 0.5, centre.z, 30, radius / 2, 0.6, radius / 2, 0.03);
                level.sendParticles(ParticleTypes.DRIPPING_LAVA, centre.x, centre.y + 2.5, centre.z, 20, radius / 2, 0.4, radius / 2, 0);
                FMSpell.play(ctx, sound, centre, 1.0F, 0.8F);
            }
        }
    }

    @Override
    public Item inscriptionItem() {
        return charge;
    }

    @Override
    public String missingMessage() {
        return "message.forsakenmagic.trophy_charge.missing";
    }
}
