package com.forsakenmagic.golem.seal;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Seal of Sloth: a lazy harvester. Deft golems reap ripe crops in the area and replant them, but only while no player
 * is within {@code sin_seals.sloth_player_range}; the moment someone shows up they stop and idle.
 */
public final class SlothSeal implements ISealBehavior {
    private final Ledger<BlockPos> reaps = new Ledger<>();
    private int cursor;

    private static boolean watched(Level level, BlockPos pos) {
        double r = FMTuning.get("sin_seals.sloth_player_range");
        return r > 0 && level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, r);
    }

    private static boolean ripe(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        reaps.prune(p -> false);
        if (watched(level, seal.pos().pos()) || reaps.size() >= 4) {
            return;
        }
        BlockPos size = seal.area();
        int cells = Math.max(1, size.getX() * size.getY() * size.getZ());
        for (int i = 0; i < 2; i++) {
            cursor = (cursor + 1) % cells;
            BlockPos pos = SealArea.cell(seal, cursor);
            if (ripe(level, pos) && !reaps.tracks(pos)) {
                reaps.post(level, seal, Task.atBlock(seal.pos(), pos), pos.immutable());
            }
        }
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        BlockPos pos = reaps.get(task);
        if (pos == null || !ripe(golem.level(), pos)) {
            task.end();
            return false;
        }
        return !watched(golem.level(), pos);
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        BlockPos pos = reaps.get(task);
        reaps.forget(task);
        if (pos == null || !ripe(level, pos) || watched(level, pos)) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        CropBlock crop = (CropBlock) state.getBlock();
        List<ItemStack> drops = Block.getDrops(state, level, pos, null);
        boolean replanted = false;
        for (ItemStack drop : drops) {
            if (!replanted && drop.is(crop.asItem())) {
                drop.shrink(1);
                replanted = true;
            }
            ItemStack left = drop.isEmpty() ? ItemStack.EMPTY : golem.hands().hold(drop);
            if (!left.isEmpty()) {
                Block.popResource(level, pos, left);
            }
        }
        level.setBlock(pos, replanted ? crop.getStateForAge(0) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        golem.swingArm();
        golem.addRankXp(1);
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        reaps.endAll();
    }
}
