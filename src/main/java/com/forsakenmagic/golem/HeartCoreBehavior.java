package com.forsakenmagic.golem;

import com.forsakenmagic.block.HeartElement;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessoryBehavior;
import com.leclowndu93150.thaumaturge.api.golems.accessory.GolemAccessoryContext;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/**
 * A dragon heart golem core: the golem breathes its element at whatever it is fighting, on a cooldown. Fire sets the
 * target alight, ice slows it and freezes water around its feet, lightning arcs on to nearby monsters. All numbers
 * are tuning ({@code heart_core.*}).
 */
public final class HeartCoreBehavior implements GolemAccessoryBehavior<Integer> {
    private final HeartElement element;

    public HeartCoreBehavior(HeartElement element) {
        this.element = element;
    }

    public HeartElement element() {
        return element;
    }

    @Override
    public Codec<Integer> stateCodec() {
        return Codec.INT;
    }

    @Override
    public Integer initialState() {
        return 0;
    }

    @Override
    public Integer serverTick(GolemAccessoryContext context, Integer cooldown) {
        if (cooldown > 0) {
            return cooldown - 1;
        }
        if (!(context.golem().asEntity() instanceof Mob golem) || !(golem.level() instanceof ServerLevel level)) {
            return 0;
        }
        LivingEntity target = golem.getTarget();
        double range = FMTuning.get("heart_core.range");
        if (target == null || !target.isAlive() || golem.distanceToSqr(target) > range * range || !golem.hasLineOfSight(target)) {
            return 0;
        }
        breathe(level, golem, target);
        return Math.max(1, (int) FMTuning.get("heart_core.cooldown_ticks"));
    }

    private void breathe(ServerLevel level, Mob golem, LivingEntity target) {
        DamageSource source = level.damageSources().mobAttack(golem);
        trail(level, golem.getEyePosition(), target.getBoundingBox().getCenter());
        switch (element) {
            case FIRE -> {
                target.igniteForSeconds((float) FMTuning.get("heart_core.fire_seconds"));
                hurt(level, target, source, (float) FMTuning.get("heart_core.fire_damage"));
            }
            case ICE -> {
                int ticks = (int) FMTuning.get("heart_core.ice_slow_ticks");
                if (ticks > 0) {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 1), golem);
                }
                hurt(level, target, source, (float) FMTuning.get("heart_core.ice_damage"));
                freezeWater(level, target.blockPosition(), (int) FMTuning.get("heart_core.freeze_radius"));
            }
            case LIGHTNING -> {
                float damage = (float) FMTuning.get("heart_core.lightning_damage");
                hurt(level, target, source, damage);
                int jumps = (int) FMTuning.get("heart_core.chain_targets");
                double chain = FMTuning.get("heart_core.chain_range");
                LivingEntity from = target;
                for (LivingEntity next : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(chain),
                        e -> e instanceof Enemy && e != target && e != golem && e.isAlive())) {
                    if (jumps-- <= 0) {
                        break;
                    }
                    trail(level, from.getBoundingBox().getCenter(), next.getBoundingBox().getCenter());
                    hurt(level, next, source, damage * 0.5F);
                    from = next;
                }
            }
        }
    }

    private static void hurt(ServerLevel level, LivingEntity target, DamageSource source, float amount) {
        if (amount > 0) {
            target.hurtServer(level, source, amount);
        }
    }

    private static void freezeWater(ServerLevel level, BlockPos center, int radius) {
        if (radius <= 0) {
            return;
        }
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, -1, radius))) {
            if (pos.distSqr(center.below()) > radius * radius) {
                continue;
            }
            if (level.getFluidState(pos).is(Fluids.WATER) && level.getFluidState(pos).isSource() && level.getBlockState(pos).is(Blocks.WATER) && level.isEmptyBlock(pos.above())) {
                level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
                level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + level.getRandom().nextInt(60));
            }
        }
    }

    private void trail(ServerLevel level, Vec3 from, Vec3 to) {
        ParticleOptions p = switch (element) {
            case FIRE -> ParticleTypes.FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
        };
        Vec3 step = to.subtract(from).scale(1.0 / 8);
        for (int i = 0; i <= 8; i++) {
            Vec3 at = from.add(step.scale(i));
            level.sendParticles(p, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }
}
