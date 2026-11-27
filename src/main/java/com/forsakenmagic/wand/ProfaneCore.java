package com.forsakenmagic.wand;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * FM ProfaneWandUpdate: the heretic's wand comes with a contract of free vis ({@code profane_core.contract}, centivis).
 * Once a second it tops every primal up from the contract, and each centivis it pays out risks sticky warp. When the
 * contract is spent the rod turns into the Profaned core, which holds the same vis but never refills on its own.
 */
public final class ProfaneCore implements IWandRodOnUpdate {
    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (!(player instanceof ServerPlayer server) || player.tickCount % 20 != 0) {
            return;
        }
        Integer stored = wand.get(FMComponents.CONTRACT.get());
        int contract;
        if (stored == null) {
            ResearchManager.complete(server, ForsakenMagic.id("rod_profane"));
            contract = (int) FMTuning.get("profane_core.contract");
        } else if (stored <= 0) {
            return;
        } else {
            contract = stored;
        }
        int max = WandVisHelper.capacityOf(wand);
        int warpIn = (int) FMTuning.get("profane_core.warp_in");
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int deficit = max - WandVisHelper.storedIn(wand, primal);
            if (deficit <= 0) {
                continue;
            }
            int restore = Math.min(contract, deficit);
            WandVisHelper.topUpCentivis(wand, primal, restore, true);
            contract -= restore;
            if (player.getRandom().nextInt(warpIn) < restore) {
                WarpHelper.addWarp(server, 1, WarpType.NORMAL);
            }
            if (contract <= 0) {
                break;
            }
        }
        if (contract <= 0) {
            WandParts parts = wand.get(TTDataComponents.WAND_PARTS.get());
            if (parts != null) {
                wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(parts.cap(), FMRegistry.ROD_PROFANED.get(), parts.sceptre()));
            }
            WarpHelper.addWarp(server, 1, WarpType.NORMAL);
            ((ServerLevel) player.level()).sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + player.getBbHeight() / 2.0,
                    player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        }
        wand.set(FMComponents.CONTRACT.get(), contract);
    }
}
