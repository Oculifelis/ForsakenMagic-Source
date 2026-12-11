package com.forsakenmagic.block;

import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.event.FMEvents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Sin Censer (new, 0.17): what the burning crystals do to an infusion matrix in range. Each sin gives its own bonus, and
 * any burning censer makes the matrix's instability flux heavier. Every number is tuning ({@code sin_censer.*}). Several
 * censers around one matrix do not stack: a sin burns or it does not.
 */
public final class SinCenser {
    public static final String[] SINS = {"wrath", "envy", "pride", "lust", "sloth", "greed", "gluttony"};
    public static final int WRATH = 0;
    public static final int ENVY = 1;
    public static final int PRIDE = 2;
    public static final int LUST = 3;
    public static final int SLOTH = 4;
    public static final int GREED = 5;
    public static final int GLUTTONY = 6;
    static final int[] COLORS = {0xB81E1E, 0x3B9E3B, 0x7A2DC8, 0xE0559A, 0x5A6E8C, 0xE0B020, 0xD07020};
    private static final ThreadLocal<Float> FLUX = new ThreadLocal<>();

    private SinCenser() {
    }

    /** The sin's colour as 0xRRGGBB. */
    public static int color(int sin) {
        return COLORS[Math.floorMod(sin, COLORS.length)];
    }

    public static ResourceKey<IAspect> aspect(int sin) {
        return switch (sin) {
            case WRATH -> FMEvents.IRA;
            case ENVY -> FMEvents.INVIDIA;
            case PRIDE -> FMEvents.SUPERBIA;
            case LUST -> FMEvents.LUXURIA;
            case SLOTH -> FMEvents.DESIDIA;
            case GREED -> FMEvents.DESIDERIUM;
            default -> FMEvents.GULA;
        };
    }

    /** Which sin a vice crystal holds, or -1. */
    public static int sinOf(ItemStack stack) {
        if (!EssentiaCrystalAccess.isConfigured(stack)) {
            return -1;
        }
        Holder<IAspect> held = EssentiaCrystalAccess.aspect(stack);
        if (held == null) {
            return -1;
        }
        for (int i = 0; i < SINS.length; i++) {
            if (held.is(aspect(i))) {
                return i;
            }
        }
        return -1;
    }

    static int rangeXZ() {
        return Math.max(0, (int) FMTuning.get("sin_censer.range"));
    }

    static int rangeY() {
        return Math.max(0, (int) FMTuning.get("sin_censer.range_y"));
    }

    public static boolean has(int mask, int sin) {
        return (mask & (1 << sin)) != 0;
    }

    /** Bit mask of the sins burning in any censer in range of the matrix at {@code matrix}. */
    public static int burning(Level level, BlockPos matrix) {
        return scan(level, matrix, false);
    }

    /** Like {@link #burning}, but also counts sins stored and waiting to burn. */
    static int ready(Level level, BlockPos matrix) {
        return scan(level, matrix, true);
    }

    private static int scan(Level level, BlockPos matrix, boolean stored) {
        int r = rangeXZ();
        int ry = rangeY();
        int mask = 0;
        for (BlockPos p : BlockPos.betweenClosed(matrix.offset(-r, -ry, -r), matrix.offset(r, ry, r))) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof SinCenserBlockEntity censer) {
                mask |= stored ? censer.readyMask() : censer.litMask();
            }
        }
        return mask;
    }

    /**
     * Wrath speeds the cycles, Greed lowers the essentia cost, Pride steadies the matrix. The matrix fixes its essentia cost
     * when a craft starts, before the censer lights, so a stored Greed crystal already counts (it lights on that craft).
     */
    public static MatrixEnvironment adjust(Level level, BlockPos matrix, MatrixEnvironment env) {
        if (level == null || env == null) {
            return env;
        }
        int mask = burning(level, matrix) | (ready(level, matrix) & (1 << GREED));
        if ((mask & ((1 << WRATH) | (1 << GREED) | (1 << PRIDE))) == 0) {
            return env;
        }
        int cycle = env.cycleTime();
        float cost = env.costMult();
        float stability = env.stabilityReplenish();
        if (has(mask, WRATH)) {
            cycle = Math.max(1, Math.round(cycle / (float) Math.max(0.01, FMTuning.get("sin_censer.wrath_speed"))));
        }
        if (has(mask, GREED)) {
            cost *= (float) FMTuning.get("sin_censer.greed_cost");
        }
        if (has(mask, PRIDE)) {
            stability += (float) FMTuning.get("sin_censer.pride_stability");
        }
        return new MatrixEnvironment(env.pedestals(), cycle, cost, stability, env.problemBlocks());
    }

    /**
     * Wraps one instability event of the matrix at {@code matrix}. Sloth may let it fizzle; any burning sin makes the flux it
     * spills heavier. Returns false when the event fizzled.
     */
    public static boolean instability(ServerLevel level, BlockPos matrix, Runnable event) {
        int mask = burning(level, matrix);
        if (has(mask, SLOTH) && level.getRandom().nextFloat() < FMTuning.get("sin_censer.sloth_fizzle")) {
            return false;
        }
        if (mask == 0) {
            event.run();
            return true;
        }
        Float before = FLUX.get();
        FLUX.set((float) FMTuning.get("sin_censer.flux_mult"));
        try {
            event.run();
        } finally {
            if (before == null) {
                FLUX.remove();
            } else {
                FLUX.set(before);
            }
        }
        return true;
    }

    /** Flux an instability event spills, scaled while a censer burns near its matrix. */
    public static float flux(float amount) {
        Float mult = FLUX.get();
        return mult == null ? amount : amount * mult;
    }

    /** Envy may copy the result, Gluttony eats flux, Lust pays the crafter in experience. */
    public static void onInfusion(InfusionCraftedEvent event) {
        ServerLevel level = event.getLevel();
        BlockPos matrix = event.getMatrixPos();
        int mask = burning(level, matrix);
        if (mask == 0) {
            return;
        }
        ItemStack result = event.getResult();
        if (has(mask, ENVY) && result.isStackable() && result.getCount() < result.getMaxStackSize()
                && level.getRandom().nextFloat() < FMTuning.get("sin_censer.envy_chance")) {
            ItemStack more = result.copy();
            more.grow(1);
            event.setResult(more);
        }
        if (has(mask, GLUTTONY)) {
            float eat = (float) FMTuning.get("sin_censer.gluttony_flux");
            if (eat > 0) {
                AuraHelper.drainFlux(level, matrix, eat, false);
            }
        }
        ServerPlayer player = event.getPlayer();
        if (has(mask, LUST) && player != null) {
            int xp = (int) FMTuning.get("sin_censer.lust_xp");
            if (xp > 0) {
                ExperienceOrb.award(level, player.position(), xp);
            }
        }
    }
}
