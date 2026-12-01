package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public class PortableBackpackModel extends HumanoidModel<HumanoidRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "portable_backpack"),
        "main"
    );

    public PortableBackpackModel(ModelPart root) {
        super(root);
        this.head.visible = false;
        this.hat.visible = false;
        this.body.visible = true;
        this.rightArm.visible = false;
        this.leftArm.visible = false;
        this.rightLeg.visible = false;
        this.leftLeg.visible = false;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.getChild("body");

        // 1. Diagonal Crossbody Carrying Strap running from left shoulder across chest & back to right hip
        body.addOrReplaceChild(
            "sling_strap",
            CubeListBuilder.create()
                .texOffs(0, 0)
                .addBox(-0.85F, -6.2F, -2.25F, 1.7F, 12.6F, 4.5F, new CubeDeformation(0.18F)),
            PartPose.offsetAndRotation(-0.1F, 5.4F, 0.0F, 0.0F, 0.0F, 0.56F)
        );

        // 2. Portable Storage Disk Terminal hanging on the right hip at the base of the strap
        body.addOrReplaceChild(
            "sling_terminal",
            CubeListBuilder.create()
                .texOffs(16, 0)
                .addBox(-1.1F, -0.5F, -1.5F, 2.0F, 5.0F, 3.0F, CubeDeformation.NONE),
            PartPose.offsetAndRotation(-4.4F, 8.8F, 0.2F, 0.0F, 0.0F, 0.08F)
        );

        return LayerDefinition.create(mesh, 64, 64);
    }
}
