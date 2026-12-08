package com.forsakenmagic.block;

import com.forsakenmagic.data.FMTuning;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Apothic Spawners upgrades a Wrath Cage holds (new, 0.17). Plain data keyed by the Apothic Spawners stat path
 * ({@code min_delay}, {@code no_ai}, ...), so the cage, its item and this class never touch an Apothic Spawners type;
 * {@code compat.ApothicSpawnersHooks} turns that mod's modifier recipes into changes here. Only values that differ from
 * the cage's own are stored, so an empty map is a plain cage.
 */
public final class CageUpgrades {
    public static final String MIN_DELAY = "min_delay";
    public static final String MAX_DELAY = "max_delay";
    public static final String SPAWN_COUNT = "spawn_count";
    public static final String MAX_NEARBY = "max_nearby_entities";
    public static final String SPAWN_RANGE = "spawn_range";
    public static final String INITIAL_HEALTH = "initial_health";
    public static final String ECHOING = "echoing";
    public static final String REDSTONE_CONTROL = "redstone_control";
    public static final String NO_AI = "no_ai";
    public static final String SILENT = "silent";
    public static final String YOUTHFUL = "youthful";
    public static final String BURNING = "burning";
    /** Persistent data on a caged spawn: how many extra copies of its drops and experience it gives. */
    public static final String ECHO_TAG = "forsakenmagic:cage_echo";

    /**
     * Stats the cage has no use for: it never needs a player nearby and never checks light or a mob's spawn rules, so
     * player range, ignore players, ignore light and ignore conditions would change nothing. They are refused, not faked.
     */
    public static final Set<String> NO_MEANING = Set.of("req_player_range", "ignore_players", "ignore_light", "ignore_conditions");

    /** The cage's own values (its spawner constants), in display order. Booleans are 0 or 1. */
    public static final Map<String, Float> CAGE_DEFAULTS = new LinkedHashMap<>();
    private static final Set<String> BOOLEANS = Set.of(REDSTONE_CONTROL, NO_AI, SILENT, YOUTHFUL, BURNING);

    static {
        CAGE_DEFAULTS.put(MIN_DELAY, 200F);
        CAGE_DEFAULTS.put(MAX_DELAY, 300F);
        CAGE_DEFAULTS.put(SPAWN_COUNT, 3F);
        CAGE_DEFAULTS.put(MAX_NEARBY, 6F);
        CAGE_DEFAULTS.put(SPAWN_RANGE, 4F);
        CAGE_DEFAULTS.put(INITIAL_HEALTH, 1F);
        CAGE_DEFAULTS.put(ECHOING, 0F);
        CAGE_DEFAULTS.put(REDSTONE_CONTROL, 0F);
        CAGE_DEFAULTS.put(NO_AI, 0F);
        CAGE_DEFAULTS.put(SILENT, 0F);
        CAGE_DEFAULTS.put(YOUTHFUL, 0F);
        CAGE_DEFAULTS.put(BURNING, 0F);
    }

    public static final Codec<Map<String, Float>> CODEC = Codec.unboundedMap(Codec.STRING, Codec.FLOAT);
    public static final StreamCodec<ByteBuf, Map<String, Float>> STREAM_CODEC = ByteBufCodecs.map(HashMap::new,
            ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT);

    private CageUpgrades() {
    }

    public static boolean known(String stat) {
        return CAGE_DEFAULTS.containsKey(stat);
    }

    public static boolean isBoolean(String stat) {
        return BOOLEANS.contains(stat);
    }

    /** Whole-number stats (everything but initial health). */
    public static boolean isInteger(String stat) {
        return !INITIAL_HEALTH.equals(stat) && !isBoolean(stat);
    }

    public static float get(Map<String, Float> upgrades, String stat) {
        Float v = upgrades.get(stat);
        return v != null ? v : CAGE_DEFAULTS.getOrDefault(stat, 0F);
    }

    public static int getInt(Map<String, Float> upgrades, String stat) {
        return Math.round(get(upgrades, stat));
    }

    public static boolean flag(Map<String, Float> upgrades, String stat) {
        return get(upgrades, stat) > 0.5F;
    }

    /** Stores {@code value}, or drops the entry when it is back at the cage's own value. */
    public static void put(Map<String, Float> upgrades, String stat, float value) {
        float v = isBoolean(stat) ? (value > 0.5F ? 1F : 0F) : isInteger(stat) ? Math.round(value) : Math.round(value * 100F) / 100F;
        if (v == CAGE_DEFAULTS.getOrDefault(stat, Float.NaN)) {
            upgrades.remove(stat);
        } else {
            upgrades.put(stat, v);
        }
    }

    /** Delays, with the max never under the min. */
    public static int minDelay(Map<String, Float> upgrades) {
        return Math.max(0, Math.min(getInt(upgrades, MIN_DELAY), getInt(upgrades, MAX_DELAY)));
    }

    public static int maxDelay(Map<String, Float> upgrades) {
        return Math.max(minDelay(upgrades) + 1, getInt(upgrades, MAX_DELAY));
    }

    /** Apothic Spawners' own name for a stat (its lang file), or the stat path when that mod is gone. */
    public static MutableComponent name(String stat) {
        return Component.translatableWithFallback("stat.apothic_spawners." + stat, stat);
    }

    /** One line a stat: "Spawn Count 5", "Initial Health 80%", "Silent". */
    public static Component line(Map<String, Float> upgrades, String stat) {
        if (isBoolean(stat)) {
            return flag(upgrades, stat) ? name(stat)
                    : Component.translatable("message.forsakenmagic.wrath_cage.upgrade_off", name(stat));
        }
        String value = INITIAL_HEALTH.equals(stat) ? Math.round(get(upgrades, stat) * 100F) + "%" : String.valueOf(getInt(upgrades, stat));
        return Component.translatable("message.forsakenmagic.wrath_cage.upgrade_line", name(stat), value);
    }

    /** Every stored upgrade, in display order. */
    public static List<Component> lines(Map<String, Float> upgrades) {
        List<Component> out = new ArrayList<>();
        for (String stat : CAGE_DEFAULTS.keySet()) {
            if (upgrades.containsKey(stat)) {
                out.add(line(upgrades, stat));
            }
        }
        return out;
    }

    /** Applied to each cage spawn before it joins the world (after finalizeSpawn, so health follows any change it made). */
    public static void applyToSpawn(Map<String, Float> upgrades, Entity entity) {
        if (upgrades.isEmpty()) {
            return;
        }
        if (entity instanceof LivingEntity living && upgrades.containsKey(INITIAL_HEALTH)) {
            living.setHealth(Math.max(1F, living.getMaxHealth() * get(upgrades, INITIAL_HEALTH)));
        }
        if (entity instanceof Mob mob) {
            if (flag(upgrades, NO_AI)) {
                mob.setNoAi(true);
                // Apothic Spawners' own key: with it, that mod still lets frozen spawns fall and stops them teleporting.
                mob.getPersistentData().putBoolean("apotheosis:movable", true);
            }
            if (flag(upgrades, YOUTHFUL)) {
                mob.setBaby(true);
            }
        }
        if (flag(upgrades, SILENT)) {
            entity.setSilent(true);
        }
        if (flag(upgrades, BURNING)) {
            entity.igniteForSeconds((float) FMTuning.get("apothic_spawners.burning_seconds"));
        }
        int echo = getInt(upgrades, ECHOING);
        if (echo > 0) {
            entity.getPersistentData().putInt(ECHO_TAG, echo);
        }
    }
}
