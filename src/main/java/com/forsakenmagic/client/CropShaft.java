package com.forsakenmagic.client;

import com.forsakenmagic.ForsakenMagic;
import com.fundamentum.whip.WhipStyle;
import com.fundamentum.whip.WhipsClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * The Riding Crop mid-swing: the held model drops to the handle and this draws the rest along the whip's cord, so the
 * cane flexes like a real crop. A tapered square cane from the collar, a red binding, then the flat leather keeper,
 * all at the held model's size and from its texture. Client only.
 */
public final class CropShaft implements WhipStyle {
    private static final Identifier TEXTURE = ForsakenMagic.id("textures/item/riding_crop_model.png");
    /** One model pixel in hand (the vanilla handheld scale). */
    private static final double PX = 0.85 / 16;
    private static final double KEEPER = 3.4 * PX, BINDING = 0.8 * PX;
    private static final int SHAFT_STEPS = 8;

    public static void register() {
        WhipsClient.style(ForsakenMagic.id("riding_crop"), new CropShaft());
    }

    @Override
    public boolean ribbon() {
        return false;
    }

    @Override
    public void draw(Cord cord, PoseStack pose, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (at, buffer) -> shaft(at, buffer, cord));
    }

    private static void shaft(PoseStack.Pose at, VertexConsumer buffer, Cord cord) {
        Vec3[] p = cord.points();
        if (p.length < 2) {
            return;
        }
        double[] s = new double[p.length];
        for (int i = 1; i < p.length; i++) {
            s[i] = s[i - 1] + p[i].distanceTo(p[i - 1]);
        }
        double total = s[p.length - 1];
        if (total < 1e-4) {
            return;
        }
        double keeper = Math.min(KEEPER, total * 0.3), binding = Math.min(BINDING, total * 0.08);
        double shaftEnd = total - keeper - binding;
        Geo g = new Geo(at, buffer, cord, p, s);
        for (int k = 0; k < SHAFT_STEPS; k++) {
            double a = shaftEnd * k / SHAFT_STEPS, b = shaftEnd * (k + 1) / SHAFT_STEPS;
            double wa = (0.6 - 0.2 * a / shaftEnd) * PX, wb = (0.6 - 0.2 * b / shaftEnd) * PX;
            float va = (float) (14.0 / 16 * a / shaftEnd), vb = (float) (14.0 / 16 * b / shaftEnd);
            g.box(a, b, wa, wa, wb, wb, 8 / 16F, 9 / 16F, va, vb, 9 / 16F, 0, 10 / 16F, 1 / 16F);
        }
        double w = 0.6 * PX;
        g.box(shaftEnd, shaftEnd + binding, w, w, w, w, 10 / 16F, 12 / 16F, 0, 1 / 16F, 10 / 16F, 1 / 16F, 12 / 16F, 3 / 16F);
        // the keeper: broad faces on the cord's up axis, thin on its side axis
        g.box(shaftEnd + binding, total, 0.2 * PX, 1.3 * PX, 0.2 * PX, 1.3 * PX,
            12 / 16F, 15 / 16F, 0, 4 / 16F, 15 / 16F, 0, 1F, 4 / 16F);
    }

    /** Boxes laid along the cord between two arc lengths, each end square to the cord there. */
    private record Geo(PoseStack.Pose at, VertexConsumer buffer, Cord cord, Vec3[] p, double[] s) {
        private int index(double at) {
            int i = 0;
            while (i < p.length - 2 && s[i + 1] < at) {
                i++;
            }
            return i;
        }

        private Vec3 point(double at) {
            int i = index(at);
            double len = s[i + 1] - s[i];
            double t = len < 1e-6 ? 0 : (at - s[i]) / len;
            return p[i].lerp(p[i + 1], Math.max(0, Math.min(1, t)));
        }

        private Vec3 dir(double at) {
            int i = index(at);
            Vec3 d = p[i + 1].subtract(p[i]);
            return d.lengthSqr() < 1e-10 ? new Vec3(0, 0, 1) : d.normalize();
        }

        /**
         * One box from arc length a to b. Half sizes: side axis then up axis at each end. Side faces use the uv
         * rect (u0, v0)..(u1, v1) running from a to b; the end caps use (c0, d0)..(c1, d1).
         */
        void box(double a, double b, double sa, double ua, double sb, double ub,
                 float u0, float u1, float v0, float v1, float c0, float d0, float c1, float d1) {
            Vec3[] ca = corners(point(a), dir(a), sa, ua), cb = corners(point(b), dir(b), sb, ub);
            int light = cord.light()[Math.min(cord.light().length - 1, index((a + b) / 2) + 1)];
            for (int k = 0; k < 4; k++) {
                int n = (k + 1) % 4;
                quad(ca[k], ca[n], cb[n], cb[k], u0, v0, u1, v0, u1, v1, u0, v1, light);
            }
            quad(ca[3], ca[2], ca[1], ca[0], c0, d0, c1, d0, c1, d1, c0, d1, light);
            quad(cb[0], cb[1], cb[2], cb[3], c0, d0, c1, d0, c1, d1, c0, d1, light);
        }

        private static Vec3[] corners(Vec3 c, Vec3 d, double side, double up) {
            Vec3 x = d.cross(Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 y = x.cross(d);
            Vec3 xs = x.scale(side), ys = y.scale(up);
            return new Vec3[] {c.add(xs).add(ys), c.subtract(xs).add(ys), c.subtract(xs).subtract(ys), c.add(xs).subtract(ys)};
        }

        private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float ua, float va, float ub, float vb, float uc, float vc,
                          float ud, float vd, int light) {
            Vec3 n = b.subtract(a).cross(d.subtract(a));
            n = n.lengthSqr() < 1e-12 ? new Vec3(0, 1, 0) : n.normalize();
            vertex(a, ua, va, light, n);
            vertex(b, ub, vb, light, n);
            vertex(c, uc, vc, light, n);
            vertex(d, ud, vd, light, n);
        }

        private void vertex(Vec3 v, float u, float w, int light, Vec3 n) {
            buffer.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(0xFFFFFFFF).setUv(u, w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, (float) n.x, (float) n.y, (float) n.z);
        }
    }
}
