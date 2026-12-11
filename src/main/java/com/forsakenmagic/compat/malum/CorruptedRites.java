package com.forsakenmagic.compat.malum;

import com.forsakenmagic.block.SinCenser;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;

/**
 * The corrupted rites, run by a sin totem on a soulwood Totem Base or carved into soulwood. They turn the sin outward on
 * monsters and the land, and every {@code corrupt_warp_interval_ticks} each player in range has a
 * {@code corrupt_warp_chance} of one temporary warp.
 * <ul>
 *   <li>Wrath: {@code corrupt_wrath_damage} magic damage to monsters every {@code corrupt_wrath_interval_ticks}.</li>
 *   <li>Envy: monsters lose their good effects.</li>
 *   <li>Pride: monsters take {@code corrupt_pride_bonus} more damage (event).</li>
 *   <li>Lust: every {@code corrupt_lust_interval_ticks} two adult animals of one kind fall in love, while fewer than
 *   {@code corrupt_lust_max_animals} animals are in range.</li>
 *   <li>Sloth: monsters get Weakness.</li>
 *   <li>Greed: monsters killed in range drop {@code corrupt_greed_xp} more experience (event).</li>
 *   <li>Gluttony: eats {@code corrupt_gluttony_flux} flux from the aura every
 *   {@code corrupt_gluttony_interval_ticks}.</li>
 * </ul>
 */
final class CorruptedRites {
    private CorruptedRites() {
    }

    private static int ticks(String key) {
        return Math.max(1, (int) SinRites.tuning(key));
    }

    static void tick(ServerLevel level, SinTotemPoleBlockEntity totem, AABB box, int sin, int age, boolean pulse) {
        if (age % ticks("corrupt_warp_interval_ticks") == 0) {
            double chance = SinRites.tuning("corrupt_warp_chance");
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box, Entity::isAlive)) {
                if (level.getRandom().nextDouble() < chance) {
                    WarpHelper.addWarp(p, 1, WarpType.TEMPORARY);
                }
            }
        }
        switch (sin) {
            case SinCenser.WRATH -> {
                if (age % ticks("corrupt_wrath_interval_ticks") == 0) {
                    float dmg = (float) SinRites.tuning("corrupt_wrath_damage");
                    if (dmg > 0) {
                        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, SinRites::monster)) {
                            e.hurt(level.damageSources().magic(), dmg);
                        }
                    }
                }
            }
            case SinCenser.ENVY -> {
                if (pulse) {
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, SinRites::monster)) {
                        List<Holder<MobEffect>> good = new ArrayList<>();
                        for (MobEffectInstance inst : e.getActiveEffects()) {
                            if (inst.getEffect().value().isBeneficial()) {
                                good.add(inst.getEffect());
                            }
                        }
                        good.forEach(e::removeEffect);
                    }
                }
            }
            case SinCenser.LUST -> {
                if (age % ticks("corrupt_lust_interval_ticks") == 0) {
                    lust(level, box);
                }
            }
            case SinCenser.SLOTH -> {
                if (pulse) {
                    SinRites.effect(level, box, new MobEffectInstance(MobEffects.WEAKNESS, ticks("pulse_ticks") + 20,
                            (int) SinRites.tuning("corrupt_sloth_amplifier"), true, true));
                }
            }
            case SinCenser.GLUTTONY -> {
                if (age % ticks("corrupt_gluttony_interval_ticks") == 0) {
                    float flux = (float) SinRites.tuning("corrupt_gluttony_flux");
                    if (flux > 0) {
                        AuraHelper.drainFlux(level, totem.getBlockPos(), flux, false);
                    }
                }
            }
            default -> {
                // Pride and Greed act through events.
            }
        }
    }

    private static void lust(ServerLevel level, AABB box) {
        List<Animal> animals = level.getEntitiesOfClass(Animal.class, box, Entity::isAlive);
        if (animals.size() >= (int) SinRites.tuning("corrupt_lust_max_animals")) {
            return;
        }
        Map<EntityType<?>, List<Animal>> byKind = new HashMap<>();
        for (Animal a : animals) {
            if (a.getAge() == 0 && a.canFallInLove()) {
                byKind.computeIfAbsent(a.getType(), k -> new ArrayList<>()).add(a);
            }
        }
        List<List<Animal>> pairs = new ArrayList<>();
        for (List<Animal> kind : byKind.values()) {
            if (kind.size() >= 2) {
                pairs.add(kind);
            }
        }
        if (pairs.isEmpty()) {
            return;
        }
        List<Animal> kind = pairs.get(level.getRandom().nextInt(pairs.size()));
        kind.get(0).setInLove(null);
        kind.get(1).setInLove(null);
    }
}
