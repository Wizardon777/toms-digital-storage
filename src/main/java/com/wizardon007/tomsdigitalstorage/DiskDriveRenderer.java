package com.wizardon007.tomsdigitalstorage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
        System.arraycopy(be.getDiskTypes(), 0, state.diskTypes, 0, 8);
        long posSeed = be.getBlockPos().asLong() * 6364136223846793005L;
        long now = System.currentTimeMillis() + ((posSeed >>> 48) & 0xFFFL);
        long cycleLen = 2500L;
        long epoch = now / cycleLen;
        long phase = now % cycleLen;
        if (phase < 160L) {
            int[] active = new int[8];
            int count = 0;
            for (int i = 0; i < 8; i++) {
                if (state.leds[i] != DiskLedState.EMPTY) active[count++] = i;
            }
            if (count > 0) {
                long mix = (epoch * 0x9E3779B97F4A7C15L) ^ posSeed;
                mix ^= (mix >>> 30);
                mix *= 0xBF58476D1CE4E5B9L;
                mix ^= (mix >>> 27);
                state.blinkSlot = active[(int) Math.floorMod(mix, count)];
            } else {
                state.blinkSlot = -1;
            }
        } else {
            state.blinkSlot = -1;
        }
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
                    int idx = row * 2 + col;
                    DiskLedState led = state.leds[idx];
                    int diskType = state.diskTypes[idx];

                    float y1 = (12.0f - row * 3.0f) / 16.0f;

                    // 1. Render glowing LED in line with the bay
                    if (led != DiskLedState.EMPTY) {
                        float lx1 = (col == 0 ? 3.0f : 9.0f) / 16.0f;
                        float lx2 = lx1 + (1.0f / 16.0f);
                        float ly2 = y1 + (1.0f / 16.0f);
                        float lz = 1.002f;

                        int color = (idx == state.blinkSlot) ? 0xFF14181C : led.getColor();
                        consumer.addVertex(matrix, lx1, y1, lz).setColor(color).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                        consumer.addVertex(matrix, lx2, y1, lz).setColor(color).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                        consumer.addVertex(matrix, lx2, ly2, lz).setColor(color).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                        consumer.addVertex(matrix, lx1, ly2, lz).setColor(color).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                    }

                    // 2. Render protruding 3D Disk Cartridge flush & pixel-aligned with its LED
                    if (diskType != 0) {
                        float dx1 = (col == 0 ? 4.0f : 10.0f) / 16.0f;
                        float dx2 = dx1 + (3.0f / 16.0f);
                        float dy1 = y1;
                        float dy2 = y1 + (1.0f / 16.0f);
                        float dz1 = 1.000f;
                        float dz2 = 1.035f;

                        boolean isFluid = (diskType == 2);
                        boolean isChem  = (diskType == 3);
                        int bodyColor   = isChem ? 0xFF353B45 : (isFluid ? 0xFF8C4B2E : 0xFF2B303A);
                        int sideColor   = isChem ? 0xFF21262D : (isFluid ? 0xFF63321D : 0xFF1C2027);
                        int stripeColor = isChem ? 0xFFFFC125 : (isFluid ? 0xFF36B8FF : 0xFFB8C6D4);

                        drawBox(pose, consumer, matrix, dx1, dy1, dz1, dx2, dy2, dz2, bodyColor, sideColor);

                        // Distinctive front label/fluid window strip on the disk face
                        float sx1 = dx1 + (0.45f / 16.0f);
                        float sx2 = dx2 - (0.45f / 16.0f);
                        float sy1 = dy1 + (0.35f / 16.0f);
                        float sy2 = dy2 - (0.35f / 16.0f);
                        float sz = dz2 + 0.001f;
                        consumer.addVertex(matrix, sx1, sy1, sz).setColor(stripeColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                        consumer.addVertex(matrix, sx2, sy1, sz).setColor(stripeColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                        consumer.addVertex(matrix, sx2, sy2, sz).setColor(stripeColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                        consumer.addVertex(matrix, sx1, sy2, sz).setColor(stripeColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
                    }
                }
            }
        });

        poseStack.popPose();
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer consumer, Matrix4f matrix,
                                float x1, float y1, float z1, float x2, float y2, float z2,
                                int frontColor, int sideColor) {
        // Front (+Z)
        consumer.addVertex(matrix, x1, y1, z2).setColor(frontColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        consumer.addVertex(matrix, x2, y1, z2).setColor(frontColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        consumer.addVertex(matrix, x2, y2, z2).setColor(frontColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        consumer.addVertex(matrix, x1, y2, z2).setColor(frontColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        // Top (+Y)
        consumer.addVertex(matrix, x1, y2, z2).setColor(sideColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        consumer.addVertex(matrix, x2, y2, z2).setColor(sideColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        consumer.addVertex(matrix, x2, y2, z1).setColor(sideColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        consumer.addVertex(matrix, x1, y2, z1).setColor(sideColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        // Bottom (-Y)
        consumer.addVertex(matrix, x1, y1, z1).setColor(sideColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        consumer.addVertex(matrix, x2, y1, z1).setColor(sideColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        consumer.addVertex(matrix, x2, y1, z2).setColor(sideColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        consumer.addVertex(matrix, x1, y1, z2).setColor(sideColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        // Left (-X)
        consumer.addVertex(matrix, x1, y1, z1).setColor(sideColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, -1, 0, 0);
        consumer.addVertex(matrix, x1, y1, z2).setColor(sideColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, -1, 0, 0);
        consumer.addVertex(matrix, x1, y2, z2).setColor(sideColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, -1, 0, 0);
        consumer.addVertex(matrix, x1, y2, z1).setColor(sideColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, -1, 0, 0);
        // Right (+X)
        consumer.addVertex(matrix, x2, y1, z2).setColor(sideColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 1, 0, 0);
        consumer.addVertex(matrix, x2, y1, z1).setColor(sideColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 1, 0, 0);
        consumer.addVertex(matrix, x2, y2, z1).setColor(sideColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 1, 0, 0);
        consumer.addVertex(matrix, x2, y2, z2).setColor(sideColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 1, 0, 0);
    }
}