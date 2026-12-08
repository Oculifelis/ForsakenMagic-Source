package com.forsakenmagic.item;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

/**
 * Corrupted Primewell (new, 0.17): endless scribing tools like the Primewell. In a research table's tool slot, Thaumaturge's
 * aspect save chance rises by {@code corrupted_primewell.save_chance} (total capped at {@code save_cap}), and every aspect
 * the table draws from the player's pool rolls {@code warp_chance} for {@code warp} temporary warp. compatmixin.ResearchTableMixin
 * calls {@link #saveChance} from the table's own save-chance method, so inscribing and combining both count.
 */
public final class CorruptedPrimewell {
    private CorruptedPrimewell() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CorruptedPrimewell::tooltip);
    }

    /** The table's save chance with the Corrupted Primewell in its tool slot; {@code scribe} is the player drawing the aspect. */
    public static float saveChance(float base, @Nullable ServerPlayer scribe) {
        if (scribe != null) {
            double chance = FMTuning.get("corrupted_primewell.warp_chance");
            int warp = (int) FMTuning.get("corrupted_primewell.warp");
            if (warp > 0 && chance > 0 && scribe.getRandom().nextDouble() < chance) {
                WarpHelper.addWarp(scribe, warp, WarpType.TEMPORARY);
            }
        }
        float raised = base + (float) FMTuning.get("corrupted_primewell.save_chance");
        return Math.max(base, Math.min((float) FMTuning.get("corrupted_primewell.save_cap"), raised));
    }

    private static void tooltip(ItemTooltipEvent event) {
        if (event.getItemStack().is(FMRegistry.CORRUPTED_PRIMEWELL.get())) {
            event.getToolTip().add(Component.translatable("item.forsakenmagic.corrupted_primewell.desc").withStyle(ChatFormatting.GRAY));
            event.getToolTip().add(Component.translatable("item.forsakenmagic.corrupted_primewell.warp").withStyle(ChatFormatting.DARK_PURPLE));
        }
    }
}
