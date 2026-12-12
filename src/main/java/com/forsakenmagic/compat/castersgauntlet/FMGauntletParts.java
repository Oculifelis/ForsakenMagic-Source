package com.forsakenmagic.compat.castersgauntlet;

import com.bocha.castersgauntlet.init.CastersGauntletModCreativeTabs;
import com.bocha.castersgauntlet.item.GauntletRodItem;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.wand.BalanceCore;
import com.forsakenmagic.wand.BloodCore;
import com.forsakenmagic.wand.HerbCore;
import com.forsakenmagic.wand.InfernalCore;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Circuit inlays for the Caster's Gauntlet, one per Forsaken core. Each gauntlet rod holds 0.8x its wand core (as
 * Caster's Gauntlet's own inlays hold 0.8x Thaumaturge's rods), costs the same, and runs the very same core update, so
 * the inlay refills under the same rules and the same tuning keys as the wand core.
 */
final class FMGauntletParts {
    static final DeferredRegister<WandRod> RODS = DeferredRegister.create(WandRod.REGISTRY_KEY, ForsakenMagic.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ForsakenMagic.MODID);
    private static final List<DeferredItem<GauntletRodItem>> INLAYS = new ArrayList<>();

    // Wand cores: blood 100 / 12, infernal 150 / 12 (glows), wildwood 100 / 8, dragonbone 200 / 14, rubeus 100 / 8.
    static final DeferredHolder<WandRod, WandRod> ROD_BLOOD = rod("blood", 80, 12, new BloodCore(), false);
    static final DeferredHolder<WandRod, WandRod> ROD_INFERNAL = rod("infernal", 120, 12, new InfernalCore(), true);
    static final DeferredHolder<WandRod, WandRod> ROD_WILDWOOD = rod("wildwood", 80, 8, new HerbCore("wildwood_core"), false);
    static final DeferredHolder<WandRod, WandRod> ROD_DRAGONBONE = rod("dragonbone", 160, 14, new HerbCore("dragonbone_core"), false);
    static final DeferredHolder<WandRod, WandRod> ROD_RUBEUS = rod("rubeus", 80, 8, new BalanceCore(), false);

    private FMGauntletParts() {}

    private static DeferredHolder<WandRod, WandRod> rod(String core, int capacity, int cost, IWandRodOnUpdate update, boolean glow) {
        DeferredHolder<WandRod, WandRod> rod = RODS.register("gauntlet_" + core, () -> new WandRod(capacity, cost,
                ForsakenMagic.id("textures/models/wand_rod_" + core + ".png"), update, glow, false, false,
                ForsakenMagic.id("inlay_" + core)));
        INLAYS.add(ITEMS.registerItem("magic_circuit_inlay_" + core, p -> new GauntletRodItem(p, rod), p -> p.rarity(Rarity.UNCOMMON)));
        return rod;
    }

    static void register(IEventBus modBus) {
        RODS.register(modBus);
        ITEMS.register(modBus);
        if (com.forsakenmagic.compat.FMCompat.enabled(GauntletCompat.CG)) {
            modBus.addListener(FMGauntletParts::fillTab);
        }
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CastersGauntletModCreativeTabs.CASTERS_GAUNTLET.getKey())) {
            INLAYS.forEach(event::accept);
        }
    }
}
