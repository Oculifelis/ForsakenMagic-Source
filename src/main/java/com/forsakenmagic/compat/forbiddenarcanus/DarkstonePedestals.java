package com.forsakenmagic.compat.forbiddenarcanus;

import com.forsakenmagic.compat.FMCompat;

import com.leclowndu93150.thaumaturge.content.blockentity.AbstractSyncedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;

/**
 * Forbidden & Arcanus darkstone pedestals (plain and magnetized) as infusion pedestals (new, 0.17). The matrix hooks in
 * {@code com.forsakenmagic.compatmixin} call only this class, which touches no Forbidden & Arcanus type; those live in
 * {@link DarkstonePedestalHooks} and load only once that mod is present. Without it every method here is a no-op.
 */
public final class DarkstonePedestals {
    public static final String MODID = "forbidden_arcanus";
    private static @Nullable Boolean loaded;
    /** The matrix whose server tick is running, so an item taken from a darkstone pedestal can save and sync it. */
    private static @Nullable AbstractSyncedBlockEntity activeMatrix;

    private DarkstonePedestals() {
    }

    public static boolean loaded() {
        Boolean l = loaded;
        if (l == null) {
            ModList list = ModList.get();
            if (list == null) {
                return false;
            }
            l = loaded = list.isLoaded(MODID) && FMCompat.on(MODID);
        }
        return l;
    }

    public static boolean isPedestal(Block block) {
        return loaded() && DarkstonePedestalHooks.isPedestal(block);
    }

    /** True when {@code pos} holds a darkstone pedestal block entity. */
    public static boolean hasPedestal(Level level, BlockPos pos) {
        return loaded() && DarkstonePedestalHooks.isPedestal(level.getBlockEntity(pos));
    }

    /** The item on a darkstone pedestal at {@code pos}, or empty. */
    public static ItemStack item(Level level, BlockPos pos) {
        return loaded() ? DarkstonePedestalHooks.item(level.getBlockEntity(pos)) : ItemStack.EMPTY;
    }

    /** Takes {@code wanted} from a darkstone pedestal, leaving its crafting remainder. False when it is not there. */
    public static boolean consume(Level level, BlockPos pos, ItemStack wanted) {
        return loaded() && DarkstonePedestalHooks.consume(level.getBlockEntity(pos), wanted);
    }

    public static void setActiveMatrix(@Nullable AbstractSyncedBlockEntity matrix) {
        activeMatrix = matrix;
    }

    public static @Nullable AbstractSyncedBlockEntity activeMatrix() {
        return activeMatrix;
    }
}
