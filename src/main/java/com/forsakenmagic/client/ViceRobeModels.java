package com.forsakenmagic.client;

import com.forsakenmagic.FMRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Worn models of the vice robe sets: a pointed hood with a collar roll, a fitted robe with a front and back tabard, belt,
 * draped left shoulder, back cloak and short skirt panels, and tall cuffed boots. Meshes come from ViceRobeMeshes on one
 * 128x64 sheet per sin, textures/models/armor/robe_&lt;sin&gt;_layer_1.png. Skirt panels, the lower tabards and the cloak
 * swing with the legs (ViceRobeMeshes.FOLLOW), posed in setupModelAnimations, which runs after the armour layer copied
 * the wearer's pose. The leggings stay on the vanilla model with robe_&lt;sin&gt;_layer_2.png. Registered from
 * client/FMClient.
 */
public final class ViceRobeModels {
    private static RobeModel hood;
    private static RobeModel robe;
    private static RobeModel boots;

    private ViceRobeModels() {
    }

    static void extensions(RegisterClientExtensionsEvent event) {
        for (DeferredItem<ArmorItem> piece : FMRegistry.VICE_PIECES) {
            String path = piece.getId().getPath();
            String kind = path.substring(0, path.indexOf('_'));
            if ("leggings".equals(kind)) {
                continue;
            }
            event.registerItem(new IClientItemExtensions() {
                @Override
                public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                    return slot == EquipmentSlot.LEGS ? original : model(kind);
                }

                @Override
                public void setupModelAnimations(LivingEntity entity, ItemStack stack, EquipmentSlot slot, Model m, float limbSwing,
                        float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                    if (m instanceof RobeModel r) {
                        if (slot == EquipmentSlot.HEAD) {
                            r.body.visible = true; // the hood's collar roll sits on the body
                        }
                        r.follow();
                    }
                }
            }, piece.get());
        }
    }

    private static HumanoidModel<?> model(String kind) {
        return switch (kind) {
            case "hood" -> hood != null ? hood : (hood = new RobeModel(bake(ViceRobeMeshes.hood()), "hood"));
            case "robe" -> robe != null ? robe : (robe = new RobeModel(bake(ViceRobeMeshes.robe()), "robe"));
            default -> boots != null ? boots : (boots = new RobeModel(bake(ViceRobeMeshes.boots()), "boots"));
        };
    }

    private static ModelPart bake(MeshDefinition mesh) {
        return LayerDefinition.create(mesh, ViceRobeMeshes.TEX_W, ViceRobeMeshes.TEX_H).bakeRoot();
    }

    /** One worn piece; its FOLLOW parts swing with the legs. */
    static final class RobeModel extends HumanoidModel<LivingEntity> {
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

        /** Front parts take the most forward leg swing, back parts the most backward, side panels their own leg; all undo the body's lean. */
        void follow() {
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
}
