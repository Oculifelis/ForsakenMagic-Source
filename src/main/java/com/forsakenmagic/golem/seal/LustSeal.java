package com.forsakenmagic.golem.seal;

import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;

/**
 * Seal of Lust: on a container of animal food. The golem breeds the grown animals in the area, but only kinds with at
 * least two ready to breed, so no food is wasted on a lone animal.
 */
public final class LustSeal extends FeedSeal {
    private static boolean ready(Animal a) {
        return a.isAlive() && !a.isBaby() && a.getAge() == 0 && a.canFallInLove();
    }

    @Override
    protected List<? extends LivingEntity> hungry(ServerLevel level, ISealEntity seal) {
        Map<EntityType<?>, List<Animal>> byType = new HashMap<>();
        for (Animal a : level.getEntitiesOfClass(Animal.class, SealArea.bounds(seal), LustSeal::ready)) {
            byType.computeIfAbsent(a.getType(), t -> new ArrayList<>()).add(a);
        }
        List<Animal> out = new ArrayList<>();
        byType.values().stream().filter(l -> l.size() >= 2).forEach(out::addAll);
        return out;
    }

    @Override
    protected boolean accepts(LivingEntity target, ItemStack stack) {
        return target instanceof Animal a && a.isFood(stack);
    }

    @Override
    protected boolean stillWants(ServerLevel level, LivingEntity target) {
        return target instanceof Animal a && ready(a);
    }

    @Override
    protected boolean feed(ServerLevel level, LivingEntity target, ItemStack stack) {
        if (target instanceof Animal a && ready(a) && a.isFood(stack)) {
            a.setInLove(null);
            return true;
        }
        return false;
    }
}
