package com.forsakenmagic.validation;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = "forsakenmagic")
public final class WandRuleChecks {
    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        String mode = System.getProperty("forsakenmagic.partRules");
        if (mode == null) return;
        var server = event.getServer();
        try {
            check(server.overworld(), mode.equals("override"));
            Files.writeString(Path.of("wand-rules.passed"), mode);
        } catch (Exception | AssertionError failure) {
            ForsakenMagic.LOG.error("Wand rule checks failed", failure);
        } finally {
            server.halt(false);
        }
    }

    private static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static ItemStack wand(WandCap cap, WandRod rod) {
        var stack = new ItemStack(TTItems.WAND.get());
        stack.set(TTDataComponents.WAND_PARTS.get(), new WandParts(cap, rod, false));
        return stack;
    }

    private static void check(ServerLevel level, boolean override) {
        var cap = FMRegistry.CAP_VOLUCITE.get();
        var rod = FMRegistry.ROD_SMOGSTEM.get();
        var wand = wand(cap, rod);
        require(rod.capacity() == (override ? 71 : 100) && rod.craftCost() == (override ? 3 : 8), "rod capacity and assembly cost");
        require(cap.baseCostModifier() == (override ? 0.75F : 0.9F) && cap.craftCost() == (override ? 2 : 6), "cap costs");
        require(cap.costModifier(TTAspects.AER) == (override ? 0.75F : 0.8F), "aer casting cost");
        require(cap.costModifier(TTAspects.TERRA) == (override ? 0.25F : 0.9F), "terra casting cost");

        var player = FakePlayerFactory.getMinecraft(level);
        var before = player.position();
        int previousTicks = player.tickCount;
        var pos = new BlockPos(8, 220, 8);
        level.getChunkAt(pos);
        var previous = level.getBlockState(pos);
        try {
            level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
            player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            player.tickCount = 0;
            rod.onUpdate().onUpdate(wand, player);
            var charged = override ? List.of(TTAspects.AQUA) : List.of(TTAspects.AER, TTAspects.IGNIS, TTAspects.PERDITIO);
            for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
                require((WandCharge.read(wand, aspect) > 0) == charged.contains(aspect), "smoke output " + aspect);
            }
            var stellar = FMRegistry.ROD_STELLAR.get();
            var regionalWand = wand(cap, stellar);
            stellar.onUpdate().onUpdate(regionalWand, player);
            require((WandCharge.read(regionalWand, TTAspects.ORDO) > 0) == override, "stellar core in the overworld");
            require(WandCharge.read(regionalWand, TTAspects.AER) == 0, "stellar output list");
        } finally {
            player.setPos(before.x, before.y, before.z);
            player.tickCount = previousTicks;
            level.setBlock(pos, previous, 2);
        }
    }
}
