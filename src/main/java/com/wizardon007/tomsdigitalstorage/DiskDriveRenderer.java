package com.wizardon007.tomsdigitalstorage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public class DiskDriveRenderer implements BlockEntityRenderer<DiskDriveBlockEntity, DiskDriveRenderState> {
    private static final Identifier WHITE_TEX =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/block/white_pixel.png");

    public DiskDriveRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public DiskDriveRenderState createRenderState() {
        return new DiskDriveRenderState();
    }

    @Override
    public void extractRenderState(DiskDriveBlockEntity be, DiskDriveRenderState state, float partialTick, Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        System.arraycopy(be.getLedStates(), 0, state.leds, 0, 8);
    }

    @Override
    public void submit(DiskDriveRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();

        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        poseStack.translate(-0.5, -0.5, -0.5);

        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(WHITE_TEX), (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            for (int row = 0; row < 4; row++) {
                for (int col = 0; col < 2; col++) {
                    DiskLedState led = state.leds[row * 2 + col];
                    if (led == DiskLedState.EMPTY) continue;

                    float x1 = (col == 0 ? 3.0f : 9.0f) / 16.0f;
                    float x2 = x1 + (1.0f / 16.0f);
                    float y1 = (12.0f - row * 3.0f) / 16.0f;
                    float y2 = y1 + (1.0f / 16.0f);
                    float z = 1.001f;

                    int color = led.getColor();
                    consumer.addVertex(matrix, x1, y1, z).setColor(color).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                    consumer.addVertex(matrix, x2, y1, z).setColor(color).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                    consumer.addVertex(matrix, x2, y2, z).setColor(color).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                    consumer.addVertex(matrix, x1, y2, z).setColor(color).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                }
            }
        });

        poseStack.popPose();
    }
}
