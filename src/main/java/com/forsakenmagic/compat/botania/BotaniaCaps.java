package com.forsakenmagic.compat.botania;

import java.lang.reflect.Method;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import vazkii.botania.api.capability.BlockApiNoContext;
import vazkii.botania.api.capability.BlockApiWithContext;
import vazkii.botania.api.capability.ItemApiNoContext;

/**
 * Botania's capability lookups. Older Botania builds (454, 455) keep them in
 * {@code vazkii.botania.api.BotaniaForgeCapabilities}; newer ones (457) moved the same class to {@code vazkii.botania.api.neoforge.BotaniaNeoForgeCapabilities}. Both have the
 * same methods, so the class is found by name and works with either build.
 */
final class BotaniaCaps {
    private static final String[] HOLDERS = {
            "vazkii.botania.api.neoforge.BotaniaNeoForgeCapabilities",
            "vazkii.botania.api.BotaniaForgeCapabilities",
    };
    private static Class<?> holder;

    private BotaniaCaps() {
    }

    @SuppressWarnings("unchecked")
    static <A> BlockCapability<A, Void> block(BlockApiNoContext<A> id) {
        return (BlockCapability<A, Void>) call("getBlockApiLookupById", BlockApiNoContext.class, id);
    }

    @SuppressWarnings("unchecked")
    static <A, C> BlockCapability<A, C> block(BlockApiWithContext<A, C> id) {
        return (BlockCapability<A, C>) call("getBlockApiLookupById", BlockApiWithContext.class, id);
    }

    @SuppressWarnings("unchecked")
    static <A> ItemCapability<A, Void> item(ItemApiNoContext<A> id) {
        return (ItemCapability<A, Void>) call("getItemApiLookupById", ItemApiNoContext.class, id);
    }

    private static Object call(String name, Class<?> param, Object id) {
        try {
            Method m = holder().getMethod(name, param);
            return m.invoke(null, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Botania capability lookup " + name + " failed", e);
        }
    }

    private static Class<?> holder() throws ClassNotFoundException {
        if (holder == null) {
            for (String n : HOLDERS) {
                try {
                    holder = Class.forName(n, true, BotaniaCaps.class.getClassLoader());
                    break;
                } catch (ClassNotFoundException ignored) {
                    // try the next name
                }
            }
            if (holder == null) {
                throw new ClassNotFoundException(String.join(" or ", HOLDERS));
            }
        }
        return holder;
    }
}
