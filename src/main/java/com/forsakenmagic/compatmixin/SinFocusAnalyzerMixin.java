package com.forsakenmagic.compatmixin;

import com.forsakenmagic.spell.SinFoci;
import com.leclowndu93150.thaumaturge.api.spell.FocusTier;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellAnalyzer;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sin foci reprice the spells built in them after Thaumaturge's own analysis. */
@Mixin(value = SpellAnalyzer.class, remap = false)
public abstract class SinFocusAnalyzerMixin {
    @Inject(method = "analyze", at = @At("RETURN"), cancellable = true, require = 0)
    private static void forsakenmagic$sinFocus(Spell spell, FocusTier tier, HolderLookup.Provider registries, Player player,
                                               CallbackInfoReturnable<SpellSummary> cir) {
        cir.setReturnValue(SinFoci.adjust(spell, tier, registries, cir.getReturnValue()));
    }
}
