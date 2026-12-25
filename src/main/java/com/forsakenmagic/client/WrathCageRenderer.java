package com.forsakenmagic.client;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.block.WrathCageBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.SpawnerRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** FM TileEntityWrathCageRenderer: the imprinted mob turns slowly inside the cage, drawn the way a vanilla spawner draws its mob. */
public final class WrathCageRenderer implements BlockEntityRenderer<WrathCageBlockEntity> {
    /** Tenths of a degree a tick, in SpawnerRenderer's units (it multiplies by 10). */
    private static final double SPIN = 0.4;
    private final EntityRenderDispatcher entities;

    public WrathCageRenderer(BlockEntityRendererProvider.Context context) {
        this.entities = context.getEntityRenderer();
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(FMBlocks.WRATH_CAGE_BE.get(), WrathCageRenderer::new));
    }

    @Override
    public void render(WrathCageBlockEntity cage, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (cage.getLevel() == null) {
            return;
        }
        Entity mob = cage.displayEntity();
        if (mob == null) {
            return;
        }
        long t = cage.getLevel().getGameTime() % 3600L;
        SpawnerRenderer.renderEntityInSpawner(partialTicks, poseStack, buffers, light, mob, entities, t * SPIN, (t + 1) * SPIN);
    }

    @Override
    public AABB getRenderBoundingBox(WrathCageBlockEntity cage) {
        return new AABB(cage.getBlockPos()).inflate(1.0);
    }
}
