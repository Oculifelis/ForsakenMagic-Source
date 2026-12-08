package com.forsakenmagic.golem.seal;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Seal of Pride: one golem goes to stand on the seal and show off. While it stands there, every golem within
 * {@code sin_seals.pride_radius} works faster, takes less damage and mends.
 */
public final class PrideSeal implements ISealBehavior {
    private Task pose;
    private int clock;

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        if (++clock % 20 != 0) {
            return;
        }
        if (pose == null || pose.isEnded()) {
            pose = Task.atBlock(seal.pos(), seal.pos().pos());
            pose.setPriority(seal.priority());
            GolemHelper.addGolemTask(level, pose);
        }
        BlockPos at = seal.pos().pos();
        boolean posing = !level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(2.0), e -> e instanceof IGolemAPI && e.isAlive()).isEmpty();
        if (!posing) {
            return;
        }
        double r = FMTuning.get("sin_seals.pride_radius");
        int ticks = Math.max(20, (int) FMTuning.get("sin_seals.pride_buff_ticks"));
        for (LivingEntity golem : level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(r), e -> e instanceof IGolemAPI && e.isAlive())) {
            golem.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0, true, false));
            golem.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0, true, false));
            golem.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 0, true, false));
        }
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        return true;
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        // Standing on the seal is the job; finishing leaves the golem there until it is called away.
        golem.swingArm();
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        if (pose != null) {
            pose.end();
        }
    }
}
