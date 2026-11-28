package com.soulinchains.arcaneartifacts.client.astral;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.astral.Drifter;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The Drifter: a round, enormous belly on two short stumps of legs, a small head sunk into the shoulders, thick arms hanging
 * to the knees - and on its back a pack bigger than itself, a rolled bedding on top and pouches at the sides.
 */
public class DrifterModel extends HierarchicalModel<Drifter> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ArcaneArtifacts.id("drifter"), "main");

    private final ModelPart root;
    public final ModelPart body;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;

    public DrifterModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = root.getChild("head");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
        leftLeg = root.getChild("left_leg");
        rightLeg = root.getChild("right_leg");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-11F, -18F, -10F, 22F, 18F, 18F)          // the belly and chest
                .texOffs(80, 0).addBox(-9F, -12F, -13F, 18F, 11F, 3F),          // the paunch hanging out in front
                PartPose.offset(0F, 16F, 0F));
        body.addOrReplaceChild("pack", CubeListBuilder.create()
                .texOffs(0, 58).addBox(-12F, -26F, 8F, 24F, 28F, 14F)           // the pack
                .texOffs(0, 100).addBox(-12.5F, -28F, 7.5F, 25F, 3F, 15F)       // its flap
                .texOffs(52, 36).addBox(-13F, -33F, 10F, 26F, 5F, 6F)           // the rolled bedding on top
                .texOffs(80, 58).addBox(-15F, -14F, 10F, 3F, 10F, 8F)           // a pouch on the right
                .texOffs(80, 58).mirror().addBox(12F, -14F, 10F, 3F, 10F, 8F),  // and one on the left
                PartPose.ZERO);
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(80, 14).addBox(-5F, -9F, -5F, 10F, 9F, 10F),
                PartPose.offset(0F, -1F, -4F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(28, 36).addBox(-3F, -2F, -3F, 6F, 16F, 6F),
                PartPose.offset(-13.5F, 1F, -1F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(28, 36).mirror().addBox(-3F, -2F, -3F, 6F, 16F, 6F),
                PartPose.offset(13.5F, 1F, -1F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 36).addBox(-3.5F, 0F, -3.5F, 7F, 8F, 7F),
                PartPose.offset(-5F, 16F, 0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 36).mirror().addBox(-3.5F, 0F, -3.5F, 7F, 8F, 7F),
                PartPose.offset(5F, 16F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Drifter entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = Mth.clamp(netHeadYaw, -40F, 40F) * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD * 0.5F;
        float step = Mth.cos(limbSwing * 0.45F);
        rightLeg.xRot = step * 0.9F * limbSwingAmount;
        leftLeg.xRot = -step * 0.9F * limbSwingAmount;
        // a heavy waddle: the whole bulk rolls from foot to foot, and breathes
        body.zRot = Mth.sin(limbSwing * 0.45F) * 0.07F * limbSwingAmount;
        body.y += Mth.sin(ageInTicks * 0.07F) * 0.35F - Math.abs(step) * limbSwingAmount * 0.8F;
        head.y = body.y - 17F;
        head.zRot = body.zRot * 0.6F;
        rightArm.xRot = -step * 0.5F * limbSwingAmount;
        leftArm.xRot = step * 0.5F * limbSwingAmount;
        rightArm.zRot = 0.18F + Mth.sin(ageInTicks * 0.07F) * 0.03F;
        leftArm.zRot = -rightArm.zRot;
        if (entity.isAggressive()) {
            rightArm.xRot -= 0.7F;
            leftArm.xRot -= 0.7F;
        }
        if (attackTime > 0) {
            float swing = Mth.sin(attackTime * Mth.PI);
            rightArm.xRot -= swing * 1.8F;
            leftArm.xRot -= swing * 1.8F;
            body.xRot = swing * 0.15F;
        }
    }
}
