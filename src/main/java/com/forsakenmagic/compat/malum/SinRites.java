package com.forsakenmagic.compat.malum;

import com.forsakenmagic.block.SinCenser;
import com.forsakenmagic.data.FMTuning;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The seven sin rites. Every rite reaches {@code sin_totem.range} blocks out from the head pole and pulses every
 * {@code sin_totem.pulse_ticks}; each pulse shows a small mote in the sin's colour. Every number is tuning
 * ({@code sin_totem.*}), so packs can change them.
 * <ul>
 *   <li>Wrath: every {@code wrath_interval_ticks} one monster turns on the nearest other monster for
 *   {@code wrath_duration_ticks}.</li>
 *   <li>Envy: monsters killed in range roll their loot table once more, {@code envy_chance} of the time.</li>
 *   <li>Pride: players above {@code pride_health_fraction} of their health take {@code pride_reduction} less damage.</li>
 *   <li>Lust: experience orbs picked up in range are worth {@code lust_xp_bonus} more.</li>
 *   <li>Sloth: monsters get Slowness ({@code sloth_amplifier} 0 is Slowness I).</li>
 *   <li>Greed: dropped items within {@code greed_range} drift to the totem at {@code greed_pull} blocks a tick.</li>
 *   <li>Gluttony: players get back {@code gluttony_food} hunger every {@code gluttony_food_interval_ticks}; baby
 *   animals grow {@code gluttony_growth} faster.</li>
 * </ul>
 * Envy, Pride and Lust act through events ({@link SinTotemEvents}), which ask {@link #near} for a running totem.
 */
final class SinRites {
    /** A running totem as the events see it. {@code seen} is the game time of its last pulse. */
    private record Spot(int sin, boolean corrupted, long seen) {
    }

    private static final Map<ResourceKey<Level>, Map<BlockPos, Spot>> RUNNING = new HashMap<>();

    private SinRites() {
    }

    static double tuning(String key) {
        return FMTuning.get("sin_totem." + key);
    }

    private static int ticks(String key) {
        return Math.max(1, (int) tuning(key));
    }

    static double range() {
        return Math.max(0, tuning("range"));
    }

    static void mark(ServerLevel level, BlockPos pos, int sin, boolean corrupted) {
        RUNNING.computeIfAbsent(level.dimension(), k -> new HashMap<>())
                .put(pos.immutable(), new Spot(sin, corrupted, level.getGameTime()));
    }

    static void forget(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Spot> map = RUNNING.get(level.dimension());
        if (map != null) {
            map.remove(pos);
        }
    }

    /** True when a running totem of this sin (and corruption) has {@code at} in range. */
    static boolean near(Level level, Vec3 at, int sin, boolean corrupted) {
        Map<BlockPos, Spot> map = RUNNING.get(level.dimension());
        if (map == null || map.isEmpty()) {
            return false;
        }
        long now = level.getGameTime();
        long stale = 2L * ticks("pulse_ticks") + 20;
        double r = range();
        for (Iterator<Map.Entry<BlockPos, Spot>> it = map.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Spot> e = it.next();
            Spot spot = e.getValue();
            if (now - spot.seen() > stale) {
                it.remove();
                continue;
            }
            if (spot.sin() == sin && spot.corrupted() == corrupted && box(e.getKey(), r).contains(at)) {
                return true;
            }
        }
        return false;
    }

    private static AABB box(BlockPos pos, double r) {
        return new AABB(pos).inflate(r);
    }

    static boolean monster(Entity e) {
        return e instanceof Enemy && e instanceof LivingEntity living && living.isAlive();
    }

    static void tick(ServerLevel level, SinTotemPoleBlockEntity totem) {
        int sin = totem.sin();
        boolean corrupted = totem.corrupted();
        BlockPos pos = totem.getBlockPos();
        int age = totem.age;
        if (!corrupted && sin == SinCenser.GREED && age % 2 == 0) {
            greedPull(level, pos);
        }
        boolean pulse = age % ticks("pulse_ticks") == 0;
        if (pulse) {
            mark(level, pos, sin, corrupted);
            mote(level, pos, sin);
        }
        AABB box = box(pos, range());
        if (corrupted) {
            CorruptedRites.tick(level, totem, box, sin, age, pulse);
            return;
        }
        switch (sin) {
            case SinCenser.WRATH -> wrath(level, totem, box, age, pulse);
            case SinCenser.SLOTH -> {
                if (pulse) {
                    effect(level, box, new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks("pulse_ticks") + 20,
                            (int) tuning("sloth_amplifier"), true, true));
                }
            }
            case SinCenser.GLUTTONY -> gluttony(level, box, age, pulse);
            default -> {
                // Envy, Pride and Lust act through events.
            }
        }
    }

    private static void mote(ServerLevel level, BlockPos pos, int sin) {
        int c = SinCenser.color(sin);
        Vector3f rgb = new Vector3f(((c >> 16) & 0xFF) / 255F, ((c >> 8) & 0xFF) / 255F, (c & 0xFF) / 255F);
        level.sendParticles(new DustParticleOptions(rgb, 1.0F), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                2, 0.3, 0.3, 0.3, 0.0);
    }

    static void effect(ServerLevel level, AABB box, MobEffectInstance effect) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, SinRites::monster)) {
            e.addEffect(new MobEffectInstance(effect));
        }
    }

    // Wrath: one monster turns on the nearest other monster, then lets go.
    private static void wrath(ServerLevel level, SinTotemPoleBlockEntity totem, AABB box, int age, boolean pulse) {
        long now = level.getGameTime();
        if (pulse) {
            for (Iterator<Map.Entry<Integer, long[]>> it = totem.wrathTargets.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<Integer, long[]> e = it.next();
                Entity attacker = level.getEntity(e.getKey());
                Entity target = level.getEntity((int) e.getValue()[0]);
                boolean over = now >= e.getValue()[1] || !(attacker instanceof Mob mob) || !mob.isAlive()
                        || !(target instanceof LivingEntity living) || !living.isAlive();
                if (over) {
                    if (attacker instanceof Mob mob && mob.getTarget() == target) {
                        mob.setTarget(null);
                    }
                    it.remove();
                } else {
                    ((Mob) attacker).setTarget((LivingEntity) target);
                }
            }
        }
        if (age % ticks("wrath_interval_ticks") != 0) {
            return;
        }
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box, SinRites::monster);
        if (mobs.size() < 2) {
            return;
        }
        Mob angry = mobs.get(level.getRandom().nextInt(mobs.size()));
        Mob nearest = null;
        double best = Double.MAX_VALUE;
        for (Mob m : mobs) {
            double d = m.distanceToSqr(angry);
            if (m != angry && d < best) {
                best = d;
                nearest = m;
            }
        }
        if (nearest != null) {
            angry.setTarget(nearest);
            totem.wrathTargets.put(angry.getId(), new long[] {nearest.getId(), now + ticks("wrath_duration_ticks")});
        }
    }

    static void releaseWrath(ServerLevel level, SinTotemPoleBlockEntity totem) {
        for (Map.Entry<Integer, long[]> e : totem.wrathTargets.entrySet()) {
            Entity attacker = level.getEntity(e.getKey());
            Entity target = level.getEntity((int) e.getValue()[0]);
            if (attacker instanceof Mob mob && target != null && mob.getTarget() == target) {
                mob.setTarget(null);
            }
        }
        totem.wrathTargets.clear();
    }

    // Greed: loose items drift toward the totem.
    private static void greedPull(ServerLevel level, BlockPos pos) {
        double r = Math.max(0, tuning("greed_range"));
        double pull = tuning("greed_pull") * 2;
        if (r <= 0 || pull <= 0) {
            return;
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box(pos, r), Entity::isAlive)) {
            Vec3 to = centre.subtract(item.position());
            double dist = to.length();
            if (dist < 1.0 || dist > r) {
                continue;
            }
            item.setDeltaMovement(item.getDeltaMovement().add(to.scale(pull / dist)));
            item.hasImpulse = true;
        }
    }

    // Gluttony: a little food for players, faster growth for babies.
    private static void gluttony(ServerLevel level, AABB box, int age, boolean pulse) {
        if (age % ticks("gluttony_food_interval_ticks") == 0) {
            int food = (int) tuning("gluttony_food");
            if (food > 0) {
                for (Player p : level.getEntitiesOfClass(Player.class, box, Entity::isAlive)) {
                    p.getFoodData().eat(food, 0.0F);
                }
            }
        }
        if (pulse) {
            double grow = ticks("pulse_ticks") * Math.max(0, tuning("gluttony_growth"));
            int whole = (int) grow;
            double frac = grow - whole;
            for (AgeableMob baby : level.getEntitiesOfClass(AgeableMob.class, box, m -> m.isAlive() && m.getAge() < 0)) {
                int add = whole + (level.getRandom().nextDouble() < frac ? 1 : 0);
                if (add > 0) {
                    baby.setAge(Math.min(0, baby.getAge() + add));
                }
            }
        }
    }
}
