package com.forsakenmagic.golem.seal;

import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.golem.SealInv;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Shared work of the Gluttony and Lust seals. The seal sits on a container; the golem takes food from it that some
 * creature in the area wants, walks over and feeds it, one item at a time.
 */
abstract class FeedSeal implements ISealBehavior {
    private final Ledger<LivingEntity> meals = new Ledger<>();
    private Task restock;
    private int clock;

    /** Creatures in the area this seal wants to feed right now. */
    protected abstract List<? extends LivingEntity> hungry(ServerLevel level, ISealEntity seal);

    protected abstract boolean accepts(LivingEntity target, ItemStack stack);

    /** Feeds one of {@code stack}; false when the target no longer wants it. */
    protected abstract boolean feed(ServerLevel level, LivingEntity target, ItemStack stack);

    protected boolean stillWants(ServerLevel level, LivingEntity target) {
        return target.isAlive();
    }

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        if (++clock % 10 != 0) {
            return;
        }
        meals.prune(e -> !e.isAlive());
        if (restock != null && restock.isEnded()) {
            restock = null;
        }
        if (restock == null && SealInv.hasContainer(level, seal.pos().pos(), seal.pos().face()) && meals.size() > 0) {
            restock = Task.atBlock(seal.pos(), seal.pos().pos());
            restock.setPriority(seal.priority());
            GolemHelper.addGolemTask(level, restock);
        }
        if (meals.size() >= 4) {
            return;
        }
        for (LivingEntity e : hungry(level, seal)) {
            if (!meals.tracks(e)) {
                meals.post(level, seal, Task.onEntity(seal.pos(), e), e);
                return;
            }
        }
    }

    private ItemStack heldFor(IGolemAPI golem, LivingEntity target) {
        for (ItemStack s : golem.hands().contents()) {
            if (!s.isEmpty() && accepts(target, s)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        if (task.equals(restock)) {
            return meals.any(t -> heldFor(golem, t).isEmpty());
        }
        LivingEntity target = meals.get(task);
        if (target == null || !target.isAlive()) {
            task.end();
            return false;
        }
        return !heldFor(golem, target).isEmpty();
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        if (task.equals(restock)) {
            int max = Math.max(1, (int) FMTuning.get("sin_seals.feed_stack"));
            ItemStack got = SealInv.extract(level, seal.pos().pos(), seal.pos().face(),
                    s -> meals.any(t -> accepts(t, s)) && golem.hands().canTake(s, true), max);
            if (!got.isEmpty()) {
                ItemStack left = golem.hands().hold(got);
                if (!left.isEmpty()) {
                    ItemStack back = SealInv.insert(level, seal.pos().pos(), seal.pos().face(), left);
                    if (!back.isEmpty()) {
                        golem.asEntity().spawnAtLocation(level, back);
                    }
                }
                golem.swingArm();
            }
            restock = null;
            return true;
        }
        LivingEntity target = meals.get(task);
        meals.forget(task);
        if (target == null || !stillWants(level, target)) {
            return true;
        }
        ItemStack held = heldFor(golem, target);
        if (!held.isEmpty()) {
            ItemStack one = golem.hands().release(held.copyWithCount(1));
            if (!one.isEmpty()) {
                if (feed(level, target, one)) {
                    golem.swingArm();
                    golem.addRankXp(1);
                } else {
                    golem.hands().hold(one);
                }
            }
        }
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        meals.endAll();
        if (restock != null) {
            restock.end();
        }
    }
}
