package com.forsakenmagic.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Written by tools/vice_robes.py: the worn meshes of the vice robe sets (hood, robe, boots) on one 128x64 sheet. */
final class ViceRobeMeshes {
    static final int TEX_W = 128;
    static final int TEX_H = 64;

    private ViceRobeMeshes() {
    }

    static MeshDefinition hood() {
        MeshDefinition mesh = empty();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(27, 0).addBox(-4F, -8F, -4F, 8, 8, 8, new CubeDeformation(0.85F)).texOffs(0, 46).addBox(-2F, -9.4F, 1F, 4, 2, 4, new CubeDeformation(0.2F)),
                PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(23, 35).addBox(-4.5F, -1.6F, -3F, 9, 2, 6, new CubeDeformation(0.55F)),
                PartPose.ZERO);
        return mesh;
    }

    static MeshDefinition robe() {
        MeshDefinition mesh = empty();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(60, 0).addBox(-4F, 0F, -2F, 8, 12, 4, new CubeDeformation(0.7F)).texOffs(0, 21).addBox(-3F, -0.4F, -3.15F, 6, 12, 1, new CubeDeformation(0F)).texOffs(15, 21).addBox(-3F, -0.4F, 2.15F, 6, 12, 1, new CubeDeformation(0F)).texOffs(96, 35).addBox(-4F, 9F, -2F, 8, 2, 4, new CubeDeformation(1.4F)).texOffs(17, 46).addBox(-1F, 9F, -3.75F, 2, 2, 1, new CubeDeformation(0.2F)).texOffs(24, 46).addBox(1.6F, -0.9F, -3.75F, 2, 2, 1, new CubeDeformation(0.2F)),
                PartPose.ZERO);
        PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(85, 0).addBox(-3F, -2F, -2F, 4, 12, 4, new CubeDeformation(0.7F)).texOffs(54, 35).addBox(-3.5F, 6.5F, -2.5F, 5, 3, 5, new CubeDeformation(0.3F)),
                PartPose.offset(-5F, 2F, 0F));
        PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(85, 0).mirror().addBox(-1F, -2F, -2F, 4, 12, 4, new CubeDeformation(0.7F)).mirror(false).texOffs(54, 35).mirror().addBox(-1.5F, 6.5F, -2.5F, 5, 3, 5, new CubeDeformation(0.3F)).mirror(false).texOffs(60, 21).addBox(-2.2F, -3.2F, -3.2F, 6, 5, 6, new CubeDeformation(0.15F)),
                PartPose.offset(5F, 2F, 0F));
        PartDefinition skirtfront = body.addOrReplaceChild("skirt_front", CubeListBuilder.create().texOffs(102, 21).addBox(-5F, 0F, -2.9F, 10, 9, 1, new CubeDeformation(0F)),
                PartPose.offsetAndRotation(0F, 12F, 0F, -0.05F, 0F, 0F));
        PartDefinition skirtback = body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 35).addBox(-5F, 0F, 1.9F, 10, 9, 1, new CubeDeformation(0F)),
                PartPose.offsetAndRotation(0F, 12F, 0F, 0.06F, 0F, 0F));
        PartDefinition skirtright = body.addOrReplaceChild("skirt_right", CubeListBuilder.create().texOffs(102, 0).addBox(-5.6F, 0F, -3.4F, 1, 9, 7, new CubeDeformation(0F)),
                PartPose.offsetAndRotation(0F, 12F, 0F, 0F, 0F, 0.06F));
        PartDefinition skirtleft = body.addOrReplaceChild("skirt_left", CubeListBuilder.create().texOffs(102, 0).mirror().addBox(4.6F, 0F, -3.4F, 1, 9, 7, new CubeDeformation(0F)).mirror(false),
                PartPose.offsetAndRotation(0F, 12F, 0F, 0F, 0F, -0.06F));
        PartDefinition tabardfront = body.addOrReplaceChild("tabard_front", CubeListBuilder.create().texOffs(45, 21).addBox(-3F, 0F, -0.5F, 6, 11, 1, new CubeDeformation(0F)),
                PartPose.offsetAndRotation(0F, 11.6F, -3.65F, -0.03F, 0F, 0F));
        PartDefinition tabardback = body.addOrReplaceChild("tabard_back", CubeListBuilder.create().texOffs(30, 21).addBox(-3F, 0F, -0.5F, 6, 12, 1, new CubeDeformation(0F)),
                PartPose.offsetAndRotation(0F, 11.6F, 3.65F, 0.04F, 0F, 0F));
        PartDefinition cloak = body.addOrReplaceChild("cloak", CubeListBuilder.create().texOffs(0, 0).addBox(-6F, 0F, 0F, 12, 19, 1, new CubeDeformation(0F)),
                PartPose.offsetAndRotation(0F, -0.6F, 2.75F, 0.06F, 0F, 0F));
        return mesh;
    }

    static MeshDefinition boots() {
        MeshDefinition mesh = empty();
        PartDefinition root = mesh.getRoot();
        PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(85, 21).addBox(-2F, 5F, -2F, 4, 7, 4, new CubeDeformation(0.85F)).texOffs(75, 35).addBox(-2.5F, 4.3F, -2.5F, 5, 2, 5, new CubeDeformation(0.3F)),
                PartPose.offset(-1.9F, 12F, 0F));
        PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(85, 21).mirror().addBox(-2F, 5F, -2F, 4, 7, 4, new CubeDeformation(0.85F)).mirror(false).texOffs(75, 35).mirror().addBox(-2.5F, 4.3F, -2.5F, 5, 2, 5, new CubeDeformation(0.3F)).mirror(false),
                PartPose.offset(1.9F, 12F, 0F));
        return mesh;
    }

    /** Parts that swing with the legs: slot, parent, part, mode (front, back, right, left, cape), rest x. */
    static final Object[][] FOLLOW = {
            {"robe", "body", "skirt_front", "front", -0.05F},
            {"robe", "body", "skirt_back", "back", 0.06F},
            {"robe", "body", "skirt_right", "right", 0F},
            {"robe", "body", "skirt_left", "left", 0F},
            {"robe", "body", "tabard_front", "front", -0.03F},
            {"robe", "body", "tabard_back", "back", 0.04F},
            {"robe", "body", "cloak", "cape", 0.06F},
    };

    /** Every humanoid part present (the model needs them) but without cubes. */
    private static MeshDefinition empty() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
        return mesh;
    }
}
