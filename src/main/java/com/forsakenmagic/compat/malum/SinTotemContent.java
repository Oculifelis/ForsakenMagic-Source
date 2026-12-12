package com.forsakenmagic.compat.malum;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.SinCenser;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sin totem poles: seven carvings on Malum runewood and seven on soulwood ({@code <sin>_runewood_totem_pole},
 * {@code <sin>_soulwood_totem_pole}). Registered only when Malum is loaded. No items: breaking a pole drops the log, and
 * the shard is spent, like Malum's own poles.
 */
public final class SinTotemContent {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ForsakenMagic.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ForsakenMagic.MODID);

    /** Index = sin (see {@link SinCenser#SINS}). */
    public static final List<DeferredBlock<SinTotemPoleBlock>> RUNEWOOD = poles(false);
    public static final List<DeferredBlock<SinTotemPoleBlock>> SOULWOOD = poles(true);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SinTotemPoleBlockEntity>> POLE =
            BLOCK_ENTITIES.register("sin_totem_pole", () -> BlockEntityType.Builder.of(SinTotemPoleBlockEntity::new,
                    allBlocks()).build(null));

    private SinTotemContent() {
    }

    private static List<DeferredBlock<SinTotemPoleBlock>> poles(boolean soulwood) {
        List<DeferredBlock<SinTotemPoleBlock>> out = new ArrayList<>();
        String wood = soulwood ? "soulwood" : "runewood";
        for (int i = 0; i < SinCenser.SINS.length; i++) {
            int sin = i;
            out.add(BLOCKS.registerBlock(SinCenser.SINS[i] + "_" + wood + "_totem_pole",
                    p -> new SinTotemPoleBlock(p, sin, soulwood),
                    BlockBehaviour.Properties.of()
                            .mapColor(soulwood ? MapColor.COLOR_PURPLE : MapColor.WOOD)
                            .strength(2.0F)
                            .sound(SoundType.WOOD)));
        }
        return List.copyOf(out);
    }

    private static Block[] allBlocks() {
        List<Block> all = new ArrayList<>();
        RUNEWOOD.forEach(b -> all.add(b.get()));
        SOULWOOD.forEach(b -> all.add(b.get()));
        return all.toArray(new Block[0]);
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        if (com.forsakenmagic.compat.MalumCompat.loaded()) {
            SinTotemEvents.register();
        }
        if (FMLEnvironment.dist == Dist.CLIENT) {
            SinTotemClient.register(modBus);
        }
    }
}
