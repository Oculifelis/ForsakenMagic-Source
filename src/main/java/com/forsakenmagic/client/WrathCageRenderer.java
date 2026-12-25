package com.forsakenmagic.client;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.block.WrathCageBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.SpawnerRenderer;
import net.minecraft.client.renderer.blockentity.state.SpawnerRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jspecify.annotations.Nullable;

/** FM TileEntityWrathCageRenderer: the imprinted mob turns slowly inside the cage, drawn the way a vanilla spawner draws its mob. */
public final class WrathCageRenderer implements BlockEntityRenderer<WrathCageBlockEntity, SpawnerRenderState> {
    /** Degrees a tick; a vanilla spawner idles at about the same pace. */
    private static final float SPIN = 4.0F;
    private final EntityRenderDispatcher entities;

    public WrathCageRenderer(BlockEntityRendererProvider.Context context) {
        this.entities = context.entityRenderer();
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(FMBlocks.WRATH_CAGE_BE.get(), WrathCageRenderer::new));
    }

    @Override
    public SpawnerRenderState createRenderState() {
        return new SpawnerRenderState();
    }

    @Override
    public void extractRenderState(WrathCageBlockEntity cage, SpawnerRenderState state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(cage, state, partialTicks, camera, breakProgress);
        state.displayEntity = null;
        Entity mob = cage.getLevel() == null ? null : cage.displayEntity();
        if (mob == null) {
            return;
        }
        state.displayEntity = entities.extractEntity(mob, partialTicks);
        state.displayEntity.lightCoords = state.lightCoords;
        state.spin = ((cage.getLevel().getGameTime() % 3600L) + partialTicks) * SPIN;
        float size = Math.max(mob.getBbWidth(), mob.getBbHeight());
        state.scale = size > 1.0F ? 0.53125F / size : 0.53125F;
    }

    @Override
    public void submit(SpawnerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.displayEntity != null) {
            SpawnerRenderer.submitEntityInSpawner(poseStack, collector, state.displayEntity, entities, state.spin, state.scale, camera);
        }
    }

    @Override
    public AABB getRenderBoundingBox(WrathCageBlockEntity cage) {
        return new AABB(cage.getBlockPos()).inflate(1.0);
    }
}
