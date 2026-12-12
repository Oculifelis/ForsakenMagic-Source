package com.forsakenmagic.client;

import com.forsakenmagic.FMRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Worn models of the vice robe sets: a pointed hood with a collar roll, a fitted robe with a front and back tabard, belt,
 * draped left shoulder, back cloak and short skirt panels, and tall cuffed boots. Meshes come from ViceRobeMeshes on one
 * 128x64 sheet per sin, textures/entity/equipment/humanoid/robe_&lt;sin&gt;.png. Skirt panels, the lower tabards and the
 * cloak swing with the legs (ViceRobeMeshes.FOLLOW), so walking opens the robe instead of cutting through it. The leggings
 * stay on the vanilla model with humanoid_leggings/robe_&lt;sin&gt;.png.
 */
public final class ViceRobeModels {
    private static RobeModel hood;
    private static RobeModel robe;
    private static RobeModel boots;

    private ViceRobeModels() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(ViceRobeModels::extensions);
    }

    private static void extensions(RegisterClientExtensionsEvent event) {
        for (DeferredItem<Item> piece : FMRegistry.VICE_PIECES) {
            String path = piece.getId().getPath();
            String kind = path.substring(0, path.indexOf('_'));
            if ("leggings".equals(kind)) {
                continue;
            }
            event.registerItem(new IClientItemExtensions() {
                @Override
                public Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType layerType, Model original) {
                    return layerType == EquipmentClientInfo.LayerType.HUMANOID ? model(kind) : original;
                }
            }, piece.get());
        }
    }

    private static Model model(String kind) {
        return switch (kind) {
            case "hood" -> hood != null ? hood : (hood = new RobeModel(bake(ViceRobeMeshes.hood()), "hood"));
            case "robe" -> robe != null ? robe : (robe = new RobeModel(bake(ViceRobeMeshes.robe()), "robe"));
            default -> boots != null ? boots : (boots = new RobeModel(bake(ViceRobeMeshes.boots()), "boots"));
        };
    }

    private static ModelPart bake(MeshDefinition mesh) {
        return LayerDefinition.create(mesh, ViceRobeMeshes.TEX_W, ViceRobeMeshes.TEX_H).bakeRoot();
    }

    /**
     * Humanoid pose, plus the armour stand's own pose when worn by one: the render calls setupAnim on the model it gets,
     * so a replaced armour model has to do what vanilla ArmorStandArmorModel does (stand pivots and pose angles).
     */
    static class PosedModel extends HumanoidModel<HumanoidRenderState> {
        PosedModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(HumanoidRenderState state) {
            super.setupAnim(state);
            if (state instanceof ArmorStandRenderState s) {
                float r = (float) (Math.PI / 180.0);
                head.y += 1;
                rightLeg.y = 11;
                leftLeg.y = 11;
                head.setRotation(r * s.headPose.x(), r * s.headPose.y(), r * s.headPose.z());
                body.setRotation(r * s.bodyPose.x(), r * s.bodyPose.y(), r * s.bodyPose.z());
                leftArm.setRotation(r * s.leftArmPose.x(), r * s.leftArmPose.y(), r * s.leftArmPose.z());
                rightArm.setRotation(r * s.rightArmPose.x(), r * s.rightArmPose.y(), r * s.rightArmPose.z());
                leftLeg.setRotation(r * s.leftLegPose.x(), r * s.leftLegPose.y(), r * s.leftLegPose.z());
                rightLeg.setRotation(r * s.rightLegPose.x(), r * s.rightLegPose.y(), r * s.rightLegPose.z());
            }
        }
    }

    /** One worn piece; its FOLLOW parts swing with the legs. */
    static final class RobeModel extends PosedModel {
        private final List<ModelPart> parts = new ArrayList<>();
        private final List<String> modes = new ArrayList<>();
        private final List<Float> rest = new ArrayList<>();

        RobeModel(ModelPart root, String slot) {
            super(root);
            for (Object[] row : ViceRobeMeshes.FOLLOW) {
                if (slot.equals(row[0])) {
                    parts.add(root.getChild((String) row[1]).getChild((String) row[2]));
                    modes.add((String) row[3]);
                    rest.add((Float) row[4]);
                }
            }
        }

        @Override
        public void setupAnim(HumanoidRenderState state) {
            super.setupAnim(state);
            follow(parts, modes, rest, body, rightLeg, leftLeg);
        }
    }

    /** Front parts take the most forward leg swing, back parts the most backward, side panels their own leg; all undo the body's lean. */
    static void follow(List<ModelPart> parts, List<String> modes, List<Float> rest, ModelPart body, ModelPart rightLeg, ModelPart leftLeg) {
        float r = rightLeg.xRot;
        float l = leftLeg.xRot;
        for (int i = 0; i < parts.size(); i++) {
            float add = switch (modes.get(i)) {
                case "front" -> Math.min(0, Math.min(r, l));
                case "back" -> Math.max(0, Math.max(r, l));
                case "right" -> r * 0.7F;
                case "left" -> l * 0.7F;
                case "cape" -> Math.max(0, Math.max(r, l)) * 0.45F;
                default -> 0;
            };
            parts.get(i).xRot = rest.get(i) + add - body.xRot;
        }
    }
}
