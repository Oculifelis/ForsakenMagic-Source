package com.forsakenmagic.golem.seal;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Seal of Wrath: fighter golems hunt down anything in the area that has hurt a player in the last
 * {@code sin_seals.wrath_memory_ticks}, monster, animal or player alike, and nothing else.
 */
public final class WrathSeal implements ISealBehavior {
    private static final Map<LivingEntity, Long> GRUDGES = new WeakHashMap<>();
    private final Ledger<LivingEntity> hunts = new Ledger<>();
    private int clock;

    /** Called when {@code attacker} hurts a player. */
    public static void noteAttack(LivingEntity attacker, long gameTime) {
        synchronized (GRUDGES) {
            GRUDGES.put(attacker, gameTime);
        }
    }

    private static boolean holdsGrudge(LivingEntity e, long now) {
        Long when;
        synchronized (GRUDGES) {
            when = GRUDGES.get(e);
        }
        return when != null && now - when <= FMTuning.get("sin_seals.wrath_memory_ticks") && e.isAlive();
    }

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        if (++clock % 10 != 0) {
            return;
        }
        hunts.prune(e -> !e.isAlive());
        long now = level.getGameTime();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, SealArea.bounds(seal), e -> holdsGrudge(e, now))) {
            if (!hunts.tracks(e)) {
                Task task = Task.onEntity(seal.pos(), e);
                task.setLife(10);
                hunts.post(level, seal, task, e);
                return;
            }
        }
    }

    @Override
    public void onTaskStarted(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        if (task.entity() instanceof LivingEntity quarry && golem.asEntity() instanceof Mob hunter
                && holdsGrudge(quarry, level.getGameTime()) && quarry != hunter) {
            hunter.setTarget(quarry);
            golem.addRankXp(1);
        }
        task.end();
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        return task.entity() instanceof LivingEntity e && e.isAlive();
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        hunts.forget(task);
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        hunts.endAll();
    }
}
