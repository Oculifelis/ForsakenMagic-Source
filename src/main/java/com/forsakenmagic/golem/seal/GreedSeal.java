package com.forsakenmagic.golem.seal;

import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.golem.SealInv;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import java.util.ArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Seal of Greed: the golem grabs every loose item in a wider-than-usual area, ignoring filters, and when the seal sits
 * on a container it carries the haul back and stuffs it in. Reach is tuning {@code sin_seals.greed_reach}.
 */
public final class GreedSeal implements ISealBehavior {
    private final Ledger<ItemEntity> grabs = new Ledger<>();
    private Task deposit;
    private int clock;

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        if (++clock % 5 != 0) {
            return;
        }
        grabs.prune(i -> i.isRemoved() || !i.isAlive());
        if (deposit != null && deposit.isEnded()) {
            deposit = null;
        }
        if (deposit == null && SealInv.hasContainer(level, seal.pos().pos(), seal.pos().face())) {
            deposit = Task.atBlock(seal.pos(), seal.pos().pos());
            deposit.setPriority(seal.priority());
            GolemHelper.addGolemTask(level, deposit);
        }
        if (grabs.size() >= 4) {
            return;
        }
        double reach = FMTuning.get("sin_seals.greed_reach");
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, SealArea.bounds(seal).inflate(reach))) {
            if (item.onGround() && !item.hasPickUpDelay() && !item.getItem().isEmpty() && !grabs.tracks(item)) {
                grabs.post(level, seal, Task.onEntity(seal.pos(), item), item);
                return;
            }
        }
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        if (task.equals(deposit)) {
            return golem.hands().contents().stream().anyMatch(s -> !s.isEmpty());
        }
        ItemEntity item = grabs.get(task);
        if (item == null || !item.isAlive()) {
            task.end();
            return false;
        }
        return golem.hands().canTake(item.getItem(), true);
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        if (task.equals(deposit)) {
            for (ItemStack held : new ArrayList<>(golem.hands().contents())) {
                if (held.isEmpty()) {
                    continue;
                }
                ItemStack taken = golem.hands().release(held.copy());
                ItemStack left = SealInv.insert(level, seal.pos().pos(), seal.pos().face(), taken);
                if (!left.isEmpty()) {
                    golem.hands().hold(left);
                }
            }
            golem.swingArm();
            deposit = null;
            return true;
        }
        ItemEntity item = grabs.get(task);
        if (item != null && !item.isRemoved() && !item.getItem().isEmpty()) {
            ItemStack rest = golem.hands().hold(item.getItem().copy());
            if (rest.isEmpty()) {
                item.discard();
            } else {
                item.setItem(rest);
            }
            golem.swingArm();
        }
        grabs.forget(task);
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        grabs.endAll();
        if (deposit != null) {
            deposit.end();
        }
    }
}
