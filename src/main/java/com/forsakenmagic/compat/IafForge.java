package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.HeartElement;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Ice and Fire Dragonforge bridge, by reflection so the mod stays optional. A brazier "breathes" on an adjacent forge
 * input or core the way a dragon would: the input's onHitWithFlame, or the core's transferPower. The forge's element
 * comes from its block id, and a brazier only feeds a forge of its own element.
 */
public final class IafForge {
    private static final Map<Class<?>, Method> METHODS = new ConcurrentHashMap<>();
    private static final Method NONE;

    static {
        try {
            NONE = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private IafForge() {
    }

    /** True when the block at {@code pos} is an Ice and Fire Dragonforge part of this element. */
    public static boolean isForge(Level level, BlockPos pos, HeartElement element) {
        var key = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        return "iceandfire".equals(key.getNamespace()) && key.getPath().contains("forge") && key.getPath().contains(element.id());
    }

    /** Checks that a loaded forge part actually exposes a compatible receiver. */
    public static boolean canPush(Level level, BlockPos pos, HeartElement element) {
        return receiver(level, pos, element) != null;
    }

    private static BlockEntity receiver(Level level, BlockPos pos, HeartElement element) {
        if (!FMCompat.enabled("iceandfire") || !level.isLoaded(pos) || !isForge(level, pos, element)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && METHODS.computeIfAbsent(be.getClass(), IafForge::find) != NONE ? be : null;
    }

    /** Sends one tick of breath into the forge at the specified position. */
    public static boolean push(Level level, BlockPos pos, HeartElement element, double power) {
        BlockEntity be = receiver(level, pos, element);
        if (be == null) {
            return false;
        }
        Method m = METHODS.get(be.getClass());
        try {
            if (m.getParameterCount() == 0) {
                m.invoke(be);
            } else {
                Class<?> p = m.getParameterTypes()[0];
                Object arg = p == int.class ? (Object) Math.max(1, (int) Math.round(power))
                        : p == float.class ? (Object) (float) power : (Object) power;
                m.invoke(be, arg);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ForsakenMagic.LOG.debug("Wyrmheart Brazier could not feed {}: {}", be.getClass().getName(), e.toString());
            METHODS.put(be.getClass(), NONE);
            return false;
        }
    }

    private static Method find(Class<?> type) {
        String name = type.getSimpleName();
        if (!name.contains("DragonForge") && !name.contains("Forge")) {
            return NONE;
        }
        // Inputs relay to their core; a core takes power straight.
        String[] wanted = name.contains("Input") ? new String[]{"onHitWithFlame", "transferPower"} : new String[]{"transferPower", "onHitWithFlame"};
        for (String w : wanted) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (!m.getName().equals(w) || m.getParameterCount() > 1) {
                        continue;
                    }
                    if (m.getParameterCount() == 1) {
                        Class<?> p = m.getParameterTypes()[0];
                        if (p != int.class && p != double.class && p != float.class) {
                            continue;
                        }
                    }
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return NONE;
    }
}
