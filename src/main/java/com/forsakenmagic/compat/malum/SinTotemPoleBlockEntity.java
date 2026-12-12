package com.forsakenmagic.compat.malum;

import com.sammy.malum.common.block.curiosities.totem.TotemBaseBlock;
import com.sammy.malum.registry.common.MalumSoundEvents;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A sin totem pole. The pole that sits directly on a Malum Totem Base is the head: a totemic staff on the base starts or
 * stops it, and while it runs it pulses its sin's rite ({@link SinRites}). Poles of the same sin stacked above the head
 * light up with it, like a Malum totem. A head whose base is gone stops.
 */
public class SinTotemPoleBlockEntity extends BlockEntity {
    /** How far up a lit totem reaches, the same as the tallest Malum totem players build. */
    private static final int MAX_HEIGHT = 8;

    private boolean active;
    private boolean lit;
    int age;
    /** Wrath rite: monster id to {target id, game time the turn ends}. Not saved; a reload just ends the turn. */
    final Map<Integer, long[]> wrathTargets = new HashMap<>();
    private float glow;
    private float glowOld;

    public SinTotemPoleBlockEntity(BlockPos pos, BlockState state) {
        super(SinTotemContent.POLE.get(), pos, state);
    }

    public SinTotemPoleBlock block() {
        return (SinTotemPoleBlock) getBlockState().getBlock();
    }

    public int sin() {
        return block().sin();
    }

    public boolean active() {
        return active;
    }

    /** True when this pole stands directly on a Malum Totem Base. */
    public boolean onBase() {
        return level != null && level.getBlockState(worldPosition.below()).getBlock() instanceof TotemBaseBlock<?>;
    }

    /**
     * Soulwood runs the corrupted rite: a soulwood Totem Base (Malum's own rule for corrupted rites) or a carving cut
     * into soulwood.
     */
    public boolean corrupted() {
        if (block().soulwood()) {
            return true;
        }
        return level != null && level.getBlockState(worldPosition.below()).getBlock() instanceof TotemBaseBlock<?> base
                && base.corrupted;
    }

    /** Totemic staff on the base: start the rite, or stop it when it runs. */
    public void toggle(ServerLevel server) {
        if (active) {
            deactivate(server);
            return;
        }
        if (!onBase()) {
            return;
        }
        active = true;
        age = 0;
        wrathTargets.clear();
        setChain(server, true);
        play(server, MalumSoundEvents.TOTEM_ACTIVATED.get());
        SinRites.mark(server, worldPosition, sin(), corrupted());
        sync();
    }

    public void deactivate(ServerLevel server) {
        boolean was = active;
        active = false;
        SinRites.forget(server, worldPosition);
        SinRites.releaseWrath(server, this);
        if (was || lit) {
            setChain(server, false);
        }
        if (was) {
            play(server, MalumSoundEvents.TOTEM_CANCELLED.get());
        }
        sync();
    }

    private void setChain(ServerLevel server, boolean on) {
        int sin = sin();
        for (int i = 0; i < MAX_HEIGHT; i++) {
            if (server.getBlockEntity(worldPosition.above(i)) instanceof SinTotemPoleBlockEntity pole && pole.sin() == sin) {
                pole.setLit(on);
            } else {
                break;
            }
        }
    }

    private void setLit(boolean on) {
        if (lit != on) {
            lit = on;
            sync();
        }
    }

    private void play(ServerLevel server, SoundEvent sound) {
        server.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    void serverTick(ServerLevel server) {
        if (!com.forsakenmagic.compat.MalumCompat.loaded() || !active) {
            return;
        }
        if (server.getGameTime() % 20 == 0 && !onBase()) {
            deactivate(server);
            return;
        }
        age++;
        if (age % 20 == 0) {
            setChain(server, true);
        }
        SinRites.tick(server, this);
    }

    void clientTick() {
        glowOld = glow;
        glow = lit && com.forsakenmagic.compat.MalumCompat.loaded() ? Math.min(1.0F, glow + 0.05F) : Math.max(0.0F, glow - 0.05F);
    }

    /** 0 dark to 1 fully lit, for the renderer. */
    public float glow(float partialTick) {
        return glowOld + (glow - glowOld) * partialTick;
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) {
            SinRites.forget(server, worldPosition);
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("active", active);
        tag.putBoolean("lit", lit);
        tag.putInt("age", age);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        active = tag.getBoolean("active");
        lit = tag.getBoolean("lit");
        age = tag.getInt("age");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("lit", lit);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
