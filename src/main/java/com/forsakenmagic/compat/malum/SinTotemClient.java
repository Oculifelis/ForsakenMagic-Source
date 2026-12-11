package com.forsakenmagic.compat.malum;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.SinCenser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/** Client side of the sin totems: the glowing carving drawn over a lit pole, like Malum's own. */
final class SinTotemClient {
    private static final ResourceLocation[] GLOW = new ResourceLocation[SinCenser.SINS.length];

    static {
        for (int i = 0; i < GLOW.length; i++) {
            GLOW[i] = ForsakenMagic.id("textures/vfx/totem_poles/" + SinCenser.SINS[i] + "_glow.png");
        }
    }

    private SinTotemClient() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(SinTotemClient::onRenderers);
    }

    private static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SinTotemContent.POLE.get(), Renderer::new);
    }

    static final class Renderer implements BlockEntityRenderer<SinTotemPoleBlockEntity> {
        Renderer(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(SinTotemPoleBlockEntity pole, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
            float glow = pole.glow(partialTick);
            if (glow <= 0.01F) {
                return;
            }
            int sin = pole.sin();
            int c = SinCenser.color(sin);
            int r = Math.round(((c >> 16) & 0xFF) * glow);
            int g = Math.round(((c >> 8) & 0xFF) * glow);
            int b = Math.round((c & 0xFF) * glow);
            float yRot = pole.getBlockState().getValue(SinTotemPoleBlock.FACING).toYRot();

            pose.pushPose();
            pose.translate(0.5F, 0.0F, 0.5F);
            pose.mulPose(Axis.YN.rotationDegrees(yRot));
            PoseStack.Pose last = pose.last();
            Matrix4f m = last.pose();
            VertexConsumer vc = buffers.getBuffer(RenderType.eyes(GLOW[Math.floorMod(sin, GLOW.length)]));
            float h = 0.5125F;
            vertex(vc, last, m, -h, 0, h, 0, 1, r, g, b);
            vertex(vc, last, m, h, 0, h, 1, 1, r, g, b);
            vertex(vc, last, m, h, 1, h, 1, 0, r, g, b);
            vertex(vc, last, m, -h, 1, h, 0, 0, r, g, b);
            pose.popPose();
        }

        private static void vertex(VertexConsumer vc, PoseStack.Pose last, Matrix4f m, float x, float y, float z,
                                   float u, float v, int r, int g, int b) {
            vc.addVertex(m, x, y, z).setColor(r, g, b, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xF000F0).setNormal(last, 0, 0, 1);
        }
    }
}
