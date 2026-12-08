package com.forsakenmagic.golem.seal;

import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.golem.SealInv;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealType;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import net.minecraft.server.level.ServerLevel;

/**
 * Seal of Envy: copies the job of the nearest other seal within {@code sin_seals.envy_scan_range} and does it in its
 * own area, so one well-set seal can be repeated anywhere. Golems still need the traits the copied seal asks for.
 */
public final class EnvySeal implements ISealBehavior {
    private SealType copied;
    private ISealBehavior inner;
    private int clock;

    private void rescan(ServerLevel level, ISealEntity seal) {
        int range = Math.max(1, (int) FMTuning.get("sin_seals.envy_scan_range"));
        ISealEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (ISealEntity other : SealInv.nearbySeals(level, seal.pos().pos(), range)) {
            if (other.type() == seal.type() || other.pos().equals(seal.pos())) {
                continue;
            }
            double d = other.pos().pos().distSqr(seal.pos().pos());
            if (d < bestDist) {
                bestDist = d;
                best = other;
            }
        }
        SealType next = best == null ? null : best.type();
        if (next != copied) {
            if (inner != null) {
                inner.onRemoved(level, seal);
            }
            copied = next;
            inner = next == null ? null : next.newBehavior();
        }
    }

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        if (clock++ % 100 == 0) {
            rescan(level, seal);
        }
        if (inner != null) {
            inner.tick(level, seal);
        }
    }

    @Override
    public void onTaskStarted(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        if (inner != null) {
            inner.onTaskStarted(level, seal, golem, task);
        }
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        if (inner == null) {
            task.end();
            return false;
        }
        for (var trait : copied.requiredTraits()) {
            if (!golem.properties().hasTrait(trait.value())) {
                return false;
            }
        }
        for (var trait : copied.forbiddenTraits()) {
            if (golem.properties().hasTrait(trait.value())) {
                return false;
            }
        }
        return inner.canPerform(seal, golem, task);
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        return inner == null || inner.completeTask(level, seal, golem, task);
    }

    @Override
    public void onTaskSuspended(ServerLevel level, ISealEntity seal, Task task) {
        if (inner != null) {
            inner.onTaskSuspended(level, seal, task);
        }
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        if (inner != null) {
            inner.onRemoved(level, seal);
        }
        inner = null;
        copied = null;
    }
}
