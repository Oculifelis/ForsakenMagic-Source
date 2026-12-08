package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.forsakenmagic.event.FMEvents;

/** Stored vice crystals and burn time per sin. See {@link SinCenserBlock} and {@link SinCenser}. */
public class SinCenserBlockEntity extends BlockEntity {
    private static final int TICK = 20;
    private final int[] stock = new int[SinCenser.SINS.length];
    private final int[] burn = new int[SinCenser.SINS.length];
    private int lit;
    private int timer;
    private @Nullable BlockPos matrix;

    public SinCenserBlockEntity(BlockPos pos, BlockState state) {
        super(FMBlocks.SIN_CENSER_BE.get(), pos, state);
    }

    /** Bit mask of burning sins (synced to the client for the smoke). */
    public int litMask() {
        return lit;
    }

    /** Bit mask of sins burning or stored. */
    int readyMask() {
        int mask = lit;
        for (int i = 0; i < stock.length; i++) {
            if (stock[i] > 0) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    int stock(int sin) {
        return stock[sin];
    }

    boolean add(int sin) {
        if (stock[sin] >= Math.max(1, (int) FMTuning.get("sin_censer.max_stock"))) {
            return false;
        }
        stock[sin]++;
        setChanged();
        return true;
    }

    Component status() {
        MutableComponent list = null;
        for (int i = 0; i < SinCenser.SINS.length; i++) {
            if (stock[i] <= 0 && burn[i] <= 0) {
                continue;
            }
            Component name = Component.translatable("sin.forsakenmagic." + SinCenser.SINS[i]);
            Component entry = burn[i] > 0
                    ? Component.translatable("message.forsakenmagic.sin_censer.burning", name, stock[i], burn[i] / 20)
                    : Component.translatable("message.forsakenmagic.sin_censer.stored", name, stock[i]);
            list = list == null ? entry.copy() : list.append(", ").append(entry);
        }
        return list == null ? Component.translatable("message.forsakenmagic.sin_censer.empty") : list;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SinCenserBlockEntity be) {
        if (++be.timer < TICK) {
            return;
        }
        be.timer = 0;
        boolean dirty = false;
        boolean waiting = false;
        for (int i = 0; i < be.burn.length; i++) {
            if (be.burn[i] > 0) {
                be.burn[i] = Math.max(0, be.burn[i] - TICK);
                dirty = true;
            }
            waiting |= be.burn[i] == 0 && be.stock[i] > 0;
        }
        if (waiting && be.matrixCrafting(level, pos)) {
            int ticks = Math.max(TICK, (int) FMTuning.get("sin_censer.burn_ticks"));
            for (int i = 0; i < be.burn.length; i++) {
                if (be.burn[i] == 0 && be.stock[i] > 0) {
                    be.stock[i]--;
                    be.burn[i] = ticks;
                    dirty = true;
                }
            }
        }
        int mask = 0;
        for (int i = 0; i < be.burn.length; i++) {
            if (be.burn[i] > 0) {
                mask |= 1 << i;
            }
        }
        if (dirty) {
            be.setChanged();
        }
        if (mask != be.lit) {
            be.lit = mask;
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
            // The matrix caches its surroundings; make it look again so the new bonuses apply at once.
            if (be.matrix != null && level.isLoaded(be.matrix) && level.getBlockEntity(be.matrix) instanceof BlockEntityInfusionMatrix m) {
                m.refreshSurroundings();
            }
        }
    }

    /** True while an infusion matrix in range is crafting; remembers the last one found. */
    private boolean matrixCrafting(Level level, BlockPos pos) {
        if (matrix != null && level.isLoaded(matrix) && level.getBlockEntity(matrix) instanceof BlockEntityInfusionMatrix m && m.isCrafting()) {
            return true;
        }
        matrix = null;
        int r = SinCenser.rangeXZ();
        int ry = SinCenser.rangeY();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -ry, -r), pos.offset(r, ry, r))) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof BlockEntityInfusionMatrix m && m.isCrafting()) {
                matrix = p.immutable();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putIntArray("Stock", stock.clone());
        out.putIntArray("Burn", burn.clone());
        out.putInt("Lit", lit);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        in.getIntArray("Stock").ifPresent(a -> copy(a, stock));
        in.getIntArray("Burn").ifPresent(a -> copy(a, burn));
        lit = in.getIntOr("Lit", 0);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) {
            return;
        }
        for (int i = 0; i < SinCenser.SINS.length; i++) {
            if (stock[i] > 0) {
                ItemStack crystals = FMEvents.viceCrystal(level, SinCenser.aspect(i), stock[i]);
                if (!crystals.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, crystals);
                }
            }
        }
    }

    private static void copy(int[] from, int[] to) {
        if (from.length == to.length) {
            System.arraycopy(from, 0, to, 0, to.length);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Lit", lit);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
