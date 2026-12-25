package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/**
 * FM ItemFocusBlink, the Hellblink: the caster vanishes in smoke and lands on the block they look at (up to
 * {@code range} blocks, 128 in FM), or on the spell's target when another part delivers it. The {@code mode} setting is
 * FM's upgrade choice: 1 Hellfire burns every other living thing within {@code base_radius + radius_per_widen x radius}
 * of the landing spot for {@code fire_damage x power} and as many seconds; 2 Pandemonium drags every monster in that
 * radius back to where the caster stood.
 */
public final class HellblinkEffect extends AbstractEffectBehavior {
    public static final MapCodec<HellblinkEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.doubleRange(1.0, 256.0).optionalFieldOf("range", 128.0).forGetter(e -> e.range),
            Codec.doubleRange(0.0, 32.0).optionalFieldOf("base_radius", 3.0).forGetter(e -> e.baseRadius),
            Codec.doubleRange(0.0, 16.0).optionalFieldOf("radius_per_widen", 1.5).forGetter(e -> e.radiusPerWiden),
            Codec.floatRange(0.0F, 100.0F).optionalFieldOf("fire_damage", 3.0F).forGetter(e -> e.fireDamage))
            .apply(i, HellblinkEffect::new));

    private static final int HEADROOM_TRIES = 3;

    private final double range;
    private final double baseRadius;
    private final double radiusPerWiden;
    private final float fireDamage;

    public HellblinkEffect(double range, double baseRadius, double radiusPerWiden, float fireDamage) {
        this.range = range;
        this.baseRadius = baseRadius;
        this.radiusPerWiden = radiusPerWiden;
        this.fireDamage = fireDamage;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.HELLBLINK.get();
    }

    @Override
    protected boolean widens() {
        return false;
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity caster = ctx.caster();
        if (index != 0 || caster == null || caster.isPassenger()) {
            return;
        }
        ServerLevel level = ctx.level();
        Vec3 landing = landing(level, caster, target);
        if (landing == null) {
            return;
        }
        Vec3 spot = null;
        for (int up = 0; up <= HEADROOM_TRIES && spot == null; up++) {
            Vec3 tryAt = landing.add(0, up, 0);
            if (level.noCollision(caster, caster.getDimensions(caster.getPose()).makeBoundingBox(tryAt))) {
                spot = tryAt;
            }
        }
        if (spot == null) {
            return;
        }
        // A teleport like any other: mods may stop or move it, and the Nebulous core feeds on it.
        EntityTeleportEvent move = NeoForge.EVENT_BUS.post(new EntityTeleportEvent(caster, level, spot.x, spot.y, spot.z));
        if (move.isCanceled()) {
            return;
        }
        spot = move.getTarget();
        Vec3 from = caster.position();
        int mode = ctx.setting("mode");
        double radius = baseRadius + radiusPerWiden * Math.max(0, ctx.setting("radius"));
        AABB area = new AABB(spot, spot).inflate(radius);
        if (mode == 1) {
            DamageSource source = caster instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(caster);
            int seconds = Math.round(3 * power);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != caster && !e.isSpectator() && !ctx.isAlly(e))) {
                victim.hurtServer(level, source, fireDamage * power);
                victim.igniteForSeconds(seconds);
                ctx.fx().impact(ctx.part().fx(), victim.position().add(0, victim.getBbHeight() / 2.0, 0), 0xFF5A1E);
            }
        } else if (mode == 2) {
            for (LivingEntity monster : level.getEntitiesOfClass(LivingEntity.class, area, e -> e instanceof Enemy && e != caster
                    && !e.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES))) {
                ctx.fx().impact(ctx.part().fx(), monster.position().add(0, monster.getBbHeight() / 2.0, 0), ctx.color());
                monster.teleportTo(from.x, from.y, from.z);
            }
        }
        ctx.fx().impact(ctx.part().fx(), from.add(0, caster.getBbHeight() / 2.0, 0), ctx.color());
        level.playSound(null, from.x, from.y, from.z, SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 0.6F, 1.0F);
        caster.teleportTo(spot.x, spot.y, spot.z);
        caster.resetFallDistance();
        ctx.fx().impact(ctx.part().fx(), spot.add(0, caster.getBbHeight() / 2.0, 0), ctx.color());
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 0.6F, 1.2F);
    }

    /** The spell's own target, or, when the caster targets themself (a Self delivery), the block they look at. */
    private Vec3 landing(ServerLevel level, LivingEntity caster, SpellTarget target) {
        BlockHitResult block;
        if (target.entity().filter(e -> e == caster).isPresent() || target.hit().getType() == HitResult.Type.MISS) {
            Vec3 eye = caster.getEyePosition();
            block = level.clip(new ClipContext(eye, eye.add(caster.getViewVector(1.0F).scale(range)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, caster));
            if (block.getType() != HitResult.Type.BLOCK) {
                return null;
            }
        } else if (target.block().isPresent()) {
            block = target.block().get();
        } else {
            return target.entity().map(e -> e.position()).orElse(target.position());
        }
        // FM: land on top of a floor, below a ceiling (two blocks down), or half a block out from a wall.
        Vec3 hit = block.getLocation();
        Direction face = block.getDirection();
        return switch (face) {
            case UP -> hit;
            case DOWN -> hit.add(0, -2.0, 0);
            default -> hit.add(face.getStepX() * 0.5, 0, face.getStepZ() * 0.5);
        };
    }
}
