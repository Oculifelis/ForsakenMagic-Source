package com.forsakenmagic.client;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.HeartElement;
import com.forsakenmagic.golem.FMGolems;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemAccessoryAnchor;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemAccessoryRenderContext;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemAccessoryRenderer;
import com.leclowndu93150.thaumaturge.api.client.golems.RegisterGolemAccessoryRenderersEvent;
import com.leclowndu93150.thaumaturge.client.golem.GolemSkins;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client side of the golem content: the glowing overlay a dragon heart core puts on the golem's body, and the full
 * golem skins for the tainted wood and stone materials (Thaumaturge only knows the block swatch for those).
 */
public final class FMGolemClient {
    private static final Map<ResourceLocation, ResourceLocation> SKINS = Map.of(
            ForsakenMagic.id("textures/block/taint_planks.png"), ForsakenMagic.id("textures/entity/golem/taint_wood.png"),
            ForsakenMagic.id("textures/block/taint_stone_bricks.png"), ForsakenMagic.id("textures/entity/golem/taint_stone.png"));
    private static Field cacheField;
    private static boolean cacheBroken;
    private static int clock;

    private FMGolemClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(FMGolemClient::renderers);
        NeoForge.EVENT_BUS.addListener(FMGolemClient::tick);
    }

    private static void renderers(RegisterGolemAccessoryRenderersEvent event) {
        for (HeartElement e : HeartElement.values()) {
            event.register(FMGolems.HEART_ACCESSORIES.get(e), GolemAccessoryAnchor.BODY,
                    new HeartOverlay(ForsakenMagic.id("textures/entity/golem/heart_core_" + e.id() + ".png")));
        }
    }

    private static void tick(ClientTickEvent.Post event) {
        if (cacheBroken || ++clock % 20 != 0) {
            return;
        }
        try {
            if (cacheField == null) {
                cacheField = GolemSkins.class.getDeclaredField("CACHE");
                cacheField.setAccessible(true);
            }
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, ResourceLocation> cache = (Map<ResourceLocation, ResourceLocation>) cacheField.get(null);
            cache.putAll(SKINS);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            cacheBroken = true;
            ForsakenMagic.LOG.warn("Tainted golem skins unavailable; the block swatch is used instead ({})", ex.toString());
        }
    }

    /** A thin glowing shell over the golem's chest, drawn from a 64x64 texture. */
    private static final class HeartOverlay implements GolemAccessoryRenderer {
        private final ResourceLocation texture;
        private final ModelPart part;

        HeartOverlay(ResourceLocation texture) {
            this.texture = texture;
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 15)
                    .addBox(-4.0F, -6.0F, -3.0F, 8.0F, 6.0F, 6.0F, new CubeDeformation(0.05F)), PartPose.ZERO);
            this.part = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, GolemAccessoryRenderContext ctx) {
            part.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), ctx.lightCoords(),
                    OverlayTexture.NO_OVERLAY);
        }
    }
}
