package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.compat.IafForge;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/** Burn time left, and whether the last vis draw paid for breath. See {@link WyrmheartBrazierBlock}. */
public class WyrmheartBrazierBlockEntity extends BlockEntity {
    private int fuel;
    private int visTimer;
    private boolean fed;

    public WyrmheartBrazierBlockEntity(BlockPos pos, BlockState state) {
        super(FMBlocks.WYRMHEART_BRAZIER_BE.get(), pos, state);
    }

    public HeartElement element() {
        return getBlockState().getBlock() instanceof WyrmheartBrazierBlock b ? b.element() : HeartElement.FIRE;
    }

    void addHeart() {
        fuel += Math.max(1, (int) FMTuning.get("wyrmheart_brazier.fuel_ticks"));
        setChanged();
    }

    Component status() {
        return Component.translatable("message.forsakenmagic.wyrmheart_brazier", WyrmheartBrazierBlock.elementName(element()), fuel / 20,
                Component.translatable(fed ? "message.forsakenmagic.wyrmheart_brazier.fed" : "message.forsakenmagic.wyrmheart_brazier.starved"));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WyrmheartBrazierBlockEntity be) {
        if (be.fuel <= 0) {
            return;
        }
        HeartElement element = be.element();
        if (--be.visTimer <= 0) {
            boolean connected = false;
            for (Direction direction : Direction.values()) {
                if (IafForge.canPush(level, pos.relative(direction), element)) {
                    connected = true;
                    break;
                }
            }
            if (!connected) {
                be.visTimer = 20;
                be.fed = false;
                be.setChanged();
                return;
            }
            be.visTimer = Math.max(20, (int) FMTuning.get("wyrmheart_brazier.vis_interval"));
            float want = (float) FMTuning.get("wyrmheart_brazier.vis_drain");
            be.fed = want <= 0 || AuraHelper.drainVis(level, pos, want, false) >= want * 0.5F;
            be.setChanged();
        }
        if (!be.fed) {
            return;
        }
        double power = FMTuning.get("wyrmheart_brazier.forge_power");
        boolean breathed = false;
        for (Direction d : Direction.values()) {
            breathed |= IafForge.push(level, pos.relative(d), element, power);
        }
        if (breathed) {
            be.fuel--;
            be.setChanged();
            if (level instanceof ServerLevel server && level.getGameTime() % 4 == 0) {
                ParticleOptions p = switch (element) {
                    case FIRE -> ParticleTypes.FLAME;
                    case ICE -> ParticleTypes.SNOWFLAKE;
                    case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
                };
                server.sendParticles(p, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0.01);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag out, HolderLookup.Provider registries) {
        super.saveAdditional(out, registries);
        out.putInt("Fuel", fuel);
        out.putInt("VisTimer", visTimer);
        out.putBoolean("Fed", fed);
    }

    @Override
    protected void loadAdditional(CompoundTag in, HolderLookup.Provider registries) {
        super.loadAdditional(in, registries);
        fuel = in.getInt("Fuel");
        visTimer = in.getInt("VisTimer");
        fed = in.getBoolean("Fed");
    }
}
