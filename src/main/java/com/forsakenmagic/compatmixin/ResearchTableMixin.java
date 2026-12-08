package com.forsakenmagic.compatmixin;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.item.CorruptedPrimewell;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.research.note.HexGrid;
import com.leclowndu93150.thaumaturge.content.research.table.BlockEntityResearchTable;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Corrupted Primewell in the research table's tool slot: the table's aspect save chance (asked only when an aspect is about
 * to leave the player's pool, for inscribing and for combining) goes up, and that draw may give warp. The player is
 * remembered for the length of placeAspect / combineAspects, the only two callers.
 */
@Mixin(value = BlockEntityResearchTable.class, remap = false)
public abstract class ResearchTableMixin {
    @Unique
    private ServerPlayer forsakenmagic$scribe;

    @Inject(method = "placeAspect", at = @At("HEAD"), require = 0)
    private void forsakenmagic$placeStart(ServerPlayer player, HexGrid.Hex hex, Holder<IAspect> aspect, CallbackInfo ci) {
        this.forsakenmagic$scribe = player;
    }

    @Inject(method = "placeAspect", at = @At("RETURN"), require = 0)
    private void forsakenmagic$placeEnd(ServerPlayer player, HexGrid.Hex hex, Holder<IAspect> aspect, CallbackInfo ci) {
        this.forsakenmagic$scribe = null;
    }

    @Inject(method = "combineAspects", at = @At("HEAD"), require = 0)
    private void forsakenmagic$combineStart(ServerPlayer player, Holder<IAspect> first, Holder<IAspect> second,
                                            boolean firstFromBonus, boolean secondFromBonus, CallbackInfo ci) {
        this.forsakenmagic$scribe = player;
    }

    @Inject(method = "combineAspects", at = @At("RETURN"), require = 0)
    private void forsakenmagic$combineEnd(ServerPlayer player, Holder<IAspect> first, Holder<IAspect> second,
                                          boolean firstFromBonus, boolean secondFromBonus, CallbackInfo ci) {
        this.forsakenmagic$scribe = null;
    }

    @Inject(method = "aspectSaveChance", at = @At("RETURN"), cancellable = true, require = 0)
    private void forsakenmagic$corrupted(CallbackInfoReturnable<Float> cir) {
        BlockEntityResearchTable table = (BlockEntityResearchTable) (Object) this;
        if (table.items().getResource(BlockEntityResearchTable.SLOT_SCRIBE_TOOLS).is(FMRegistry.CORRUPTED_PRIMEWELL.get())) {
            cir.setReturnValue(CorruptedPrimewell.saveChance(cir.getReturnValueF(), this.forsakenmagic$scribe));
        }
    }
}
