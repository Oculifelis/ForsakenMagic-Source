package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import com.forsakenmagic.ForsakenMagic;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Target helpers shared by the Forsaken Magic spell parts. */
final class FMSpell {
    private FMSpell() {
    }

    /** Optional {@code "sound"} field: a sound event id. */
    static final Codec<Holder<SoundEvent>> SOUND = BuiltInRegistries.SOUND_EVENT.holderByNameCodec();

    static void play(CastContext ctx, Optional<Holder<SoundEvent>> sound, Vec3 at, float volume, float pitch) {
        sound.ifPresent(s -> ctx.level().playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch));
    }

    /** Magic damage from the caster: ignores armour. */
    static net.minecraft.world.damagesource.DamageSource magic(CastContext ctx) {
        return ctx.level().damageSources().indirectMagic(ctx.caster(), ctx.caster());
    }

    /** Shadow spell damage: magic in Fundamentum's shadow element (ignores armour, as {@link #magic} does). */
    static final ResourceKey<DamageType> SHADOW = ResourceKey.create(Registries.DAMAGE_TYPE, ForsakenMagic.id("shadow_magic"));
    /** Arcane spell damage: magic in Fundamentum's arcane element. */
    static final ResourceKey<DamageType> ARCANE = ResourceKey.create(Registries.DAMAGE_TYPE, ForsakenMagic.id("arcane_magic"));

    static net.minecraft.world.damagesource.DamageSource shadow(CastContext ctx) {
        return ctx.level().damageSources().source(SHADOW, ctx.caster(), ctx.caster());
    }

    static net.minecraft.world.damagesource.DamageSource arcane(CastContext ctx) {
        return ctx.level().damageSources().source(ARCANE, ctx.caster(), ctx.caster());
    }

    /** Pushes an entity along {@code velocity}, making sure players get the motion too. */
    static void push(Entity e, Vec3 velocity) {
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
        e.fallDistance = 0;
    }

    /** Whether the target is the caster itself: the part sits right under the origin (or behind Self). */
    static boolean onCaster(CastContext ctx, SpellTarget target) {
        return target.entity().filter(e -> e == ctx.caster()).isPresent();
    }

    /**
     * The creature a harmful part acts on: the one reached, or (cast on the caster) the one looked at within
     * {@code reach}. Never the caster.
     */
    static Optional<LivingEntity> victim(CastContext ctx, SpellTarget target, double reach) {
        if (onCaster(ctx, target)) {
            return lookedAt(ctx, target, reach);
        }
        return target.entity().filter(e -> e instanceof LivingEntity l && l.isAlive()).map(e -> (LivingEntity) e);
    }

    /**
     * Claims an entity from the cast's budget. Thaumaturge has already claimed the target the part was sent to, and a second
     * claim in the same tick would spend budget twice and lift the victim's hurt cooldown.
     */
    static boolean claim(CastContext ctx, SpellTarget target, Entity found) {
        return target.entity().orElse(null) == found || ctx.budget().claim(found);
    }

    /** Claims a block, unless it is the one Thaumaturge already claimed for the target. */
    static boolean claim(CastContext ctx, SpellTarget target, BlockPos found) {
        return target.entity().isEmpty() && target.block().map(hit -> hit.getBlockPos().equals(found)).orElse(false)
                || ctx.budget().claim(found);
    }

    /** Any entity the part acts on (items included): the one reached, or the one looked at when cast on the caster. */
    static Optional<Entity> entity(CastContext ctx, SpellTarget target, double reach) {
        if (!onCaster(ctx, target)) {
            return target.entity();
        }
        LivingEntity caster = ctx.caster();
        Vec3 eye = target.position();
        Vec3 look = target.direction().normalize().scale(reach);
        Vec3 end = ctx.level().clip(new ClipContext(eye, eye.add(look),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(ctx.level(), caster, eye, end,
                caster.getBoundingBox().expandTowards(look).inflate(1), e -> e.isAlive() && e != caster && !e.isSpectator(), 0F);
        return hit == null ? Optional.empty() : Optional.of(hit.getEntity());
    }

    static Optional<LivingEntity> lookedAt(CastContext ctx, SpellTarget target, double reach) {
        return entity(ctx, target, reach).filter(e -> e instanceof LivingEntity).map(e -> (LivingEntity) e);
    }

    /** The block reached, or (cast on the caster) the block looked at within {@code reach}. */
    static Optional<BlockHitResult> block(CastContext ctx, SpellTarget target, double reach) {
        if (target.block().isPresent()) {
            return target.block();
        }
        if (!onCaster(ctx, target)) {
            return Optional.empty();
        }
        Vec3 from = target.position();
        BlockHitResult hit = ctx.level().clip(new ClipContext(from, from.add(target.direction().normalize().scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, ctx.caster()));
        return hit.getType() == HitResult.Type.BLOCK ? Optional.of(hit) : Optional.empty();
    }

    /** Where the spell landed, or (cast on the caster) the point the caster looks at within {@code reach}. */
    static Vec3 point(CastContext ctx, SpellTarget target, double reach) {
        if (!onCaster(ctx, target)) {
            return target.position();
        }
        return block(ctx, target, reach).map(BlockHitResult::getLocation)
                .orElseGet(() -> target.position().add(target.direction().normalize().scale(reach)));
    }
}
