package com.forsakenmagic.compat;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Added by mixin to the Thaumaturge Crucible and Thaumatorium: a Botania Exoflame in range counts as a heat source under
 * them until the game time stored here. Holds no Botania types, so the mixins load with or without Botania.
 */
public interface ExoflameHeated {
    /** Ticks of heat one Exoflame payment buys, the same as its furnace boost. */
    int BURN_TICKS = 200;

    long forsakenmagic$exoflameUntil();

    void forsakenmagic$setExoflameUntil(long gameTime);

    /** Ticks of Exoflame heat left, or 0 when the mixin is missing or the heat ran out. */
    static int remaining(BlockEntity be) {
        Level level = be.getLevel();
        if (!(((Object) be) instanceof ExoflameHeated heated) || level == null) {
            return 0;
        }
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, heated.forsakenmagic$exoflameUntil() - level.getGameTime()));
    }

    /** Adds one payment of heat on top of whatever is left. */
    static void extend(BlockEntity be) {
        Level level = be.getLevel();
        if (((Object) be) instanceof ExoflameHeated heated && level != null) {
            heated.forsakenmagic$setExoflameUntil(level.getGameTime() + remaining(be) + BURN_TICKS);
        }
    }

    /** True when the mixin applied, so an Exoflame never pays mana into a machine it cannot heat. */
    static boolean supported(BlockEntity be) {
        return ((Object) be) instanceof ExoflameHeated;
    }
}
