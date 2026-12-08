package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import velrondevs.botania.api.block.PetalApothecary;

/**
 * Right-clicking an empty Petal Apothecary with Thaumaturge's Everfull Urn fills it with water; the urn loses nothing.
 * Turned off by tuning {@code everfull_urn.fills_apothecary = 0}.
 */
public final class UrnApothecary {
    private UrnApothecary() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(UrnApothecary::onUseBlock);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getItemStack().is(TTItems.EVERFULL_URN.get()) || FMTuning.get("everfull_urn.fills_apothecary") < 0.5) {
            return;
        }
        Level level = e.getLevel();
        if (!(level.getBlockEntity(e.getPos()) instanceof PetalApothecary apothecary)
                || apothecary.getFluid() != PetalApothecary.State.EMPTY) {
            return;
        }
        if (!level.isClientSide()) {
            apothecary.setFluid(PetalApothecary.State.WATER);
            level.playSound(null, e.getPos(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
    }
}
