package com.forsakenmagic.golem.seal;

import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/**
 * Seal of Gluttony: on a container of food. The golem feeds baby animals in the area until they grow up, and hands
 * food to any hungry player standing in it.
 */
public final class GluttonySeal extends FeedSeal {
    @Override
    protected List<? extends LivingEntity> hungry(ServerLevel level, ISealEntity seal) {
        List<LivingEntity> out = new ArrayList<>();
        out.addAll(level.getEntitiesOfClass(Player.class, SealArea.bounds(seal), p -> p.isAlive() && !p.isSpectator() && p.getFoodData().needsFood()));
        out.addAll(level.getEntitiesOfClass(Animal.class, SealArea.bounds(seal), a -> a.isAlive() && a.isBaby()));
        return out;
    }

    @Override
    protected boolean accepts(LivingEntity target, ItemStack stack) {
        if (target instanceof Player) {
            return stack.get(DataComponents.FOOD) != null;
        }
        return target instanceof Animal a && a.isFood(stack);
    }

    @Override
    protected boolean stillWants(ServerLevel level, LivingEntity target) {
        if (target instanceof Player p) {
            return p.isAlive() && p.getFoodData().needsFood();
        }
        return target.isAlive() && target instanceof Animal a && a.isBaby();
    }

    @Override
    protected boolean feed(ServerLevel level, LivingEntity target, ItemStack stack) {
        if (target instanceof Player p) {
            FoodProperties food = stack.get(DataComponents.FOOD);
            if (food == null || !p.getFoodData().needsFood()) {
                return false;
            }
            ItemStack remainder = stack.finishUsingItem(level, p);
            // Creative consumption can return the original food, which the golem already supplied.
            if (!remainder.isEmpty() && !ItemStack.isSameItemSameComponents(remainder, stack)
                    && !p.getInventory().add(remainder)) {
                p.drop(remainder, false);
            }
            return true;
        }
        if (target instanceof Animal a && a.isBaby() && a.isFood(stack)) {
            a.ageUp(AgeableMob.getSpeedUpSecondsWhenFeeding(-a.getAge()), true);
            return true;
        }
        return false;
    }
}
