package com.forsakenmagic.compat;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Botania content that needs neither Botania's classes: the inert wand parts (FM WandCores 8 and 12, WandCaps 4 and 6), which
 * a mana pool wakes, and the four flowers in pots. Registered only with Botania installed and switched on.
 */
final class BotaniaParts {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ForsakenMagic.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ForsakenMagic.MODID);
    private static final List<DeferredItem<Item>> INERT = new ArrayList<>();
    private static final List<DeferredBlock<FlowerPotBlock>> POTS = new ArrayList<>();
    private static final String[] FLOWERS = {"bloodthorn", "euclidaisy", "whisperweed", "tainthistle"};

    private BotaniaParts() {
    }

    static void register(IEventBus bus) {
        for (String part : new String[]{"wand_rod_livingwood", "wand_rod_dreamwood", "wand_cap_manasteel", "wand_cap_elementium"}) {
            INERT.add(ITEMS.registerSimpleItem(part + "_inert"));
        }
        for (String flower : FLOWERS) {
            POTS.add(BLOCKS.register("potted_" + flower, () -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, () -> flower(flower),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWER_POT))));
        }
        ITEMS.register(bus);
        BLOCKS.register(bus);
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            for (int i = 0; i < FLOWERS.length; i++) {
                ((FlowerPotBlock) Blocks.FLOWER_POT).addPlant(ForsakenMagic.id(FLOWERS[i]), POTS.get(i));
            }
        }));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey().equals(FMRegistry.TAB.getKey())) {
                INERT.forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static Block flower(String name) {
        return BuiltInRegistries.BLOCK.get(ForsakenMagic.id(name));
    }
}
