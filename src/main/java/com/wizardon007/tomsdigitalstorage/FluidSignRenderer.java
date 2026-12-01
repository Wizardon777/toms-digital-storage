package com.wizardon007.tomsdigitalstorage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Locale;

public class FluidSignRenderer implements BlockEntityRenderer<FluidSignBlockEntity, FluidSignRenderState> {
    private static final Identifier WHITE_TEX =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/block/white_pixel.png");

    private final Font font;

    public FluidSignRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public FluidSignRenderState createRenderState() {
        return new FluidSignRenderState();
    }

    @Override
    public void extractRenderState(FluidSignBlockEntity be, FluidSignRenderState state, float partialTick, Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.displayFluid = be.getDisplayFluid();
        state.fluidAmountMb = be.getFluidAmountMb();
        state.online = be.isOnline();
    }

    @Override
    public void submit(FluidSignRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - state.facing.toYRot()));
        poseStack.translate(-0.5, -0.5, -0.5);

        final float frontZ = 0.873f;
        boolean hasFluid = state.displayFluid != null && state.displayFluid != Fluids.EMPTY;

        // 1. Glowing status LED at top-right corner of the screen
        int ledColor = !state.online ? 0xFFFF3B3B : (hasFluid ? 0xFF2CE865 : 0xFF36B8FF);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(WHITE_TEX), (pose, consumer) -> {
            Matrix4f m = pose.pose();
            float x1 = 2.0f / 16.0f, x2 = 3.0f / 16.0f;
            float y1 = 13.0f / 16.0f, y2 = 14.0f / 16.0f;
            consumer.addVertex(m, x2, y1, frontZ).setColor(ledColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            consumer.addVertex(m, x1, y1, frontZ).setColor(ledColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            consumer.addVertex(m, x1, y2, frontZ).setColor(ledColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            consumer.addVertex(m, x2, y2, frontZ).setColor(ledColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
        });

        if (hasFluid) {
            var fluidModel = Minecraft.getInstance().getModelManager()
                .getFluidStateModelSet()
                .get(state.displayFluid.defaultFluidState());
            TextureAtlasSprite sprite = fluidModel.stillMaterial().sprite();
            int tint = state.displayFluid.isSame(Fluids.WATER)
                ? 0xFF3F76E4
                : (fluidModel.tintSource() != null
                    ? (0xFF000000 | fluidModel.tintSource().color(state.displayFluid.defaultFluidState().createLegacyBlock()))
                    : 0xFFFFFFFF);

            // 2. Render framed fluid swatch in upper-center of the screen
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(WHITE_TEX), (pose, consumer) -> {
                Matrix4f m = pose.pose();
                float fx1 = 4.5f / 16.0f, fx2 = 11.5f / 16.0f;
                float fy1 = 6.2f / 16.0f, fy2 = 13.2f / 16.0f;
                int border = 0xFF4A5568;
                consumer.addVertex(m, fx2, fy1, frontZ).setColor(border).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, fx1, fy1, frontZ).setColor(border).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, fx1, fy2, frontZ).setColor(border).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, fx2, fy2, frontZ).setColor(border).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            });

            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(sprite.atlasLocation()), (pose, consumer) -> {
                Matrix4f m = pose.pose();
                float x1 = 5.0f / 16.0f, x2 = 11.0f / 16.0f;
                float y1 = 6.7f / 16.0f, y2 = 12.7f / 16.0f;
                float fz = frontZ - 0.002f;
                float u0 = sprite.getU0(), u1 = sprite.getU1();
                float v0 = sprite.getV0(), v1 = sprite.getV1();
                consumer.addVertex(m, x2, y1, fz).setColor(tint).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x1, y1, fz).setColor(tint).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x1, y2, fz).setColor(tint).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x2, y2, fz).setColor(tint).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            });

            // 3. Render live formatted fluid volume below the fluid swatch
            String volStr = state.online ? formatVolume(state.fluidAmountMb) : "OFFLINE";
            int textColor = !state.online ? 0xFFFF5555 : (state.fluidAmountMb > 0 ? 0xFFFFFFFF : 0xFFFFAA44);

            poseStack.pushPose();
            poseStack.translate(0.5, 0.25, frontZ - 0.005);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            float scale = 0.015f;
            poseStack.scale(scale, -scale, scale);
            Component comp = Component.literal(volStr);
            float textX = -this.font.width(comp) / 2.0f;
            collector.submitText(
                poseStack,
                textX,
                0.0f,
                comp.getVisualOrderText(),
                false,
                Font.DisplayMode.NORMAL,
                LightCoordsUtil.FULL_BRIGHT,
                textColor,
                0,
                0
            );
            poseStack.popPose();
        } else {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, frontZ - 0.005);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            float scale = 0.013f;
            poseStack.scale(scale, -scale, scale);
            Component comp = Component.literal("EMPTY");
            float textX = -this.font.width(comp) / 2.0f;
            collector.submitText(
                poseStack,
                textX,
                -4.0f,
                comp.getVisualOrderText(),
                false,
                Font.DisplayMode.NORMAL,
                LightCoordsUtil.FULL_BRIGHT,
                0xFF7A8599,
                0,
                0
            );
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static String formatVolume(long mb) {
        if (mb < 1_000L) return mb + "mB";
        if (mb < 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fB", mb / 1_000.0).replace(".0B", "B");
        }
        if (mb < 1_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fKB", mb / 1_000_000.0).replace(".0KB", "KB");
        }
        return String.format(Locale.ROOT, "%.1fMB", mb / 1_000_000_000.0).replace(".0MB", "MB");
    }
}
