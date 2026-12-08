package com.forsakenmagic.block;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Perditio and Vitium bottled from a smog vent, offered to tubes. See {@link SmogCenserBlock}. */
public class SmogCenserBlockEntity extends BlockEntity {
    public static final TagKey<Block> SMOG_VENTS = TagKey.create(Registries.BLOCK, ForsakenMagic.id("smog_vents"));
    private int perditio;
    private int vitium;
    private int timer;
    private final Source source = new Source();

    public SmogCenserBlockEntity(BlockPos pos, BlockState state) {
        super(FMBlocks.SMOG_CENSER_BE.get(), pos, state);
    }

    public IEssentiaTransport source() {
        return source;
    }

    static boolean onVent(Level level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(SMOG_VENTS);
    }

    private static int capacity() {
        return Math.max(1, (int) FMTuning.get("smog_censer.capacity"));
    }

    Component status() {
        if (level != null && !onVent(level, worldPosition)) {
            return Component.translatable("message.forsakenmagic.smog_censer.no_vent");
        }
        return Component.translatable("message.forsakenmagic.smog_censer.status", perditio, vitium, capacity());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SmogCenserBlockEntity be) {
        if (++be.timer < Math.max(1, (int) FMTuning.get("smog_censer.interval_ticks"))) {
            return;
        }
        be.timer = 0;
        if (!onVent(level, pos)) {
            return;
        }
        int cap = capacity();
        int each = Math.max(0, (int) FMTuning.get("smog_censer.essentia_per_fill"));
        int p = Math.min(cap, be.perditio + each);
        int v = Math.min(cap, be.vitium + each);
        if (p != be.perditio || v != be.vitium) {
            be.perditio = p;
            be.vitium = v;
            be.changed();
        }
    }

    /** Saves and shows the new tank level. */
    private void changed() {
        setChanged();
        if (level == null) {
            return;
        }
        BlockState state = getBlockState();
        int fill = Math.min(3, (int) Math.ceil(3.0 * (perditio + vitium) / (2.0 * capacity())));
        if (state.hasProperty(SmogCenserBlock.FILL) && state.getValue(SmogCenserBlock.FILL) != fill) {
            level.setBlock(worldPosition, state.setValue(SmogCenserBlock.FILL, fill), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Perditio", perditio);
        tag.putInt("Vitium", vitium);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        perditio = tag.getInt("Perditio");
        vitium = tag.getInt("Vitium");
    }

    /** What tubes see: an output-only end holding whichever of the two it has more of. */
    private final class Source implements IEssentiaTransport {
        private @Nullable Holder<IAspect> held() {
            if (level == null || perditio + vitium <= 0) {
                return null;
            }
            return Aspects.resolve(level, perditio >= vitium ? TTAspects.PERDITIO : TTAspects.VITIUM);
        }

        @Override
        public int addEssentia(Holder<IAspect> type, int count, Direction side) {
            return 0;
        }

        @Override
        public int takeEssentia(Holder<IAspect> type, int count, Direction side) {
            return takeEssentia(type, count, side, false);
        }

        @Override
        public int takeEssentia(Holder<IAspect> type, int count, Direction side, boolean simulate) {
            boolean isP = type.is(TTAspects.PERDITIO);
            if (!isP && !type.is(TTAspects.VITIUM)) {
                return 0;
            }
            int moved = Math.max(0, Math.min(count, isP ? perditio : vitium));
            if (!simulate && moved > 0) {
                if (isP) {
                    perditio -= moved;
                } else {
                    vitium -= moved;
                }
                changed();
            }
            return moved;
        }

        @Override
        public @Nullable Holder<IAspect> getEssentiaType(@Nullable Direction side) {
            return held();
        }

        @Override
        public int getEssentiaAmount(@Nullable Direction side) {
            return Math.max(perditio, vitium);
        }

        @Override
        public void setSuction(@Nullable Holder<IAspect> type, int count) {
        }

        @Override
        public @Nullable Holder<IAspect> getSuctionType(@Nullable Direction side) {
            return null;
        }

        @Override
        public int getSuctionAmount(@Nullable Direction side) {
            return 0;
        }

        @Override
        public int getMinimumSuction() {
            return 0;
        }

        @Override
        public boolean canOutputTo(Direction side) {
            return side != Direction.DOWN;
        }

        @Override
        public boolean canInputFrom(Direction side) {
            return false;
        }

        @Override
        public boolean isConnectable(Direction side) {
            return side != Direction.DOWN;
        }
    }
}
