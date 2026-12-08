package com.forsakenmagic.golem.seal;

import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;

/** The tasks a seal has posted, each with the thing it is about. Ended tasks fall out on the next {@link #prune}. */
final class Ledger<T> {
    private final Map<Task, T> tasks = new HashMap<>();

    void post(ServerLevel level, ISealEntity seal, Task task, T value) {
        task.setPriority(seal.priority());
        GolemHelper.addGolemTask(level, task);
        tasks.put(task, value);
    }

    T get(Task task) {
        return tasks.get(task);
    }

    void forget(Task task) {
        tasks.remove(task);
    }

    boolean tracks(T value) {
        return tasks.containsValue(value);
    }

    boolean any(Predicate<T> test) {
        return tasks.values().stream().anyMatch(test);
    }

    int size() {
        return tasks.size();
    }

    void prune(Predicate<T> dead) {
        tasks.entrySet().removeIf(e -> e.getKey().isEnded() || dead.test(e.getValue()));
    }

    void endAll() {
        tasks.keySet().forEach(Task::end);
        tasks.clear();
    }
}
