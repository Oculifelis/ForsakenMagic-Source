package com.forsakenmagic.client;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.item.BloodRapierItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * How a player holds and swings the Rapier of the Strix: on guard with the point forward, and a straight thrust in place of
 * the sword sweep. Visual only. Everything is read from the vanilla swing (which hand, how far along), so every player who
 * sees the swing sees the thrust, a new swing starts it over and another item in the hand ends it. The resting angles of
 * the blade are the display settings of models/item/blood_rapier_in_hand.json.
 */
public final class RapierThrust {
    /** The arm on guard and at full stretch, in the model's degrees (0 hangs down, -90 is level). */
    private static final float GUARD = -68.0F, STRETCHED = -88.0F, INWARD = -10.0F;
    /** How far the shoulder goes with a full thrust, in model pixels. */
    private static final float SHOULDER = 2.0F;
    /** The middle of the grip in the hand's frame, in pixels: the blade turns about it. */
    private static final float GRIP_Y = -1.68F, GRIP_Z = 1.5F;
    /** Along the blade in first person (right hand), and how far a full thrust goes, in blocks. */
    private static final float ALONG_X = -0.171F, ALONG_Y = 0.174F, ALONG_Z = -0.970F, LUNGE = 0.3F;

    private static final Hand RIGHT = new Hand(), LEFT = new Hand();

    /** What first person remembers of one hand between frames. */
    private static final class Hand {
        boolean struck;
        int seen = Integer.MIN_VALUE;
        float shown;
        float from;
        float since;
    }

    private RapierThrust() {
    }

    public static void extensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick,
                    float equip, float swing) {
                return firstPerson(pose, player, arm, stack, partialTick, equip, swing);
            }
        }, FMRegistry.BLOOD_RAPIER.get());
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof BloodRapierItem;
    }

    /** How far the point is out, for the vanilla swing's progress: a short pull back, a quick jab, a moment held, an easy return. */
    static float reach(float swing) {
        if (swing <= 0.0F || swing >= 1.0F) {
            return 0.0F;
        }
        if (swing < 0.12F) {
            return -0.3F * Mth.sin(swing / 0.12F * Mth.HALF_PI);
        }
        if (swing < 0.32F) {
            float left = 1.0F - (swing - 0.12F) / 0.2F;
            return 1.0F - 1.3F * left * left * left;
        }
        if (swing < 0.45F) {
            return 1.0F;
        }
        float back = (swing - 0.45F) / 0.55F;
        return 1.0F - back * back * (3.0F - 2.0F * back);
    }

    /**
     * In place of the vanilla hold and swing. The hand also sinks after every attack while the attack charges; for a thrust
     * it stays up, or the blade would leave the screen on its way out. Bringing the item up or putting it away is untouched.
     */
    private static boolean firstPerson(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick, float equip,
            float swing) {
        if (player.isUsingItem() || player.isAutoSpinAttack()) {
            return false;
        }
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Hand h = arm == HumanoidArm.RIGHT ? RIGHT : LEFT;
        boolean held = ItemStack.isSameItem(player.getItemInHand(hand), stack);
        int gap = player.tickCount - h.seen;
        if (!held || gap < 0 || gap > 5) {
            h.struck = false;
        }
        h.seen = player.tickCount;
        float now = player.tickCount + partialTick;
        boolean swinging = held && player.swinging && (player.swingingArm == InteractionHand.OFF_HAND) == (hand == InteractionHand.OFF_HAND);
        if (swinging && !h.struck) {
            h.struck = true;
            h.from = gap < 0 || gap > 5 ? equip : h.shown;
            h.since = now;
        } else if (!swinging && equip <= 0.0F) {
            h.struck = false;
        }
        h.shown = h.struck ? h.from * Mth.clamp(1.0F - (now - h.since) / 2.0F, 0.0F, 1.0F) : equip;
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float out = LUNGE * reach(swing);
        pose.translate(side * (0.56F + ALONG_X * out), -0.52F + ALONG_Y * out - 0.6F * h.shown, -0.72F + ALONG_Z * out);
        return true;
    }

    /** Third person, after the vanilla pose is set: replaces the arm's hold and swing. {@code swing} is 0 for the arm that is not swinging. */
    public static void arm(HumanoidModel<?> model, HumanoidArm side, float swing, float age) {
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        float mirror = right ? 1.0F : -1.0F;
        float reach = reach(swing);
        float look = Mth.clamp(model.head.xRot, -1.2F, 1.2F) * 0.5F;
        arm.xRot = angle(reach) * Mth.DEG_TO_RAD + look + mirror * Mth.sin(age * 0.067F) * 0.03F;
        arm.yRot = mirror * INWARD * Mth.DEG_TO_RAD;
        arm.zRot = mirror * (Mth.cos(age * 0.09F) * 0.03F + 0.03F);
        arm.z -= SHOULDER * reach;
    }

    /** Third person, in the hand's frame: turns the blade back by what the arm rose, so it travels straight. */
    public static void blade(PoseStack pose, float swing) {
        float reach = reach(swing);
        if (reach == 0.0F) {
            return;
        }
        pose.translate(0.0F, GRIP_Y / 16.0F, GRIP_Z / 16.0F);
        pose.mulPose(Axis.XP.rotationDegrees(angle(reach) - GUARD));
        pose.translate(0.0F, -GRIP_Y / 16.0F, -GRIP_Z / 16.0F);
    }

    private static float angle(float reach) {
        return Mth.lerp(reach, GUARD, STRETCHED);
    }
}
