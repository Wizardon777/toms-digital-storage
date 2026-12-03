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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Locale;

public class XpStorageUnitRenderer implements BlockEntityRenderer<XpStorageUnitBlockEntity, XpStorageUnitRenderState> {
    private static final Identifier WHITE_TEX =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/block/white_pixel.png");

    private final Font font;

    public XpStorageUnitRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public XpStorageUnitRenderState createRenderState() {
        return new XpStorageUnitRenderState();
    }

    @Override
    public void extractRenderState(XpStorageUnitBlockEntity be, XpStorageUnitRenderState state, float partialTick, Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.storedXp = be.getStoredXp();
    }

    @Override
    public void submit(XpStorageUnitRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - state.facing.toYRot()));
        poseStack.translate(-0.5, -0.5, -0.5);

        final float fluidZ = -0.002f;
        final float textZ = -0.005f;

        if (state.storedXp > 0L) {
            float ratio = Math.min(1.0f, Math.max(0.04f, (float) state.storedXp / (float) XpStorageUnitBlockEntity.MAX_XP));
            // Inner tank window spans x = 4..12 (width 8/16), y = 4..11 (height 7/16)
            final float x1 = 4.0f / 16.0f;
            final float x2 = 12.0f / 16.0f;
            final float yBottom = 4.0f / 16.0f;
            final float maxHeight = 7.0f / 16.0f;
            final float fillHeight = maxHeight * ratio;
            final float yTop = yBottom + fillHeight;

            var fluidModel = Minecraft.getInstance().getModelManager()
                .getFluidStateModelSet()
                .get(ModFluids.LIQUID_XP_SOURCE.get().defaultFluidState());
            TextureAtlasSprite sprite = fluidModel.stillMaterial().sprite();

            int tintColor = 0xFF7CE83A;
            // 1. Rising animated Liquid XP fill from bottom of tank window
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(sprite.atlasLocation()), (pose, consumer) -> {
                Matrix4f m = pose.pose();
                float u0 = sprite.getU0();
                float u1 = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * 0.5f;
                float v1 = sprite.getV1();
                float v0 = sprite.getV1() - (sprite.getV1() - sprite.getV0()) * (0.4375f * ratio);

                consumer.addVertex(m, x2, yBottom, fluidZ).setColor(tintColor).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x1, yBottom, fluidZ).setColor(tintColor).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x1, yTop, fluidZ).setColor(tintColor).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x2, yTop, fluidZ).setColor(tintColor).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            });

            // 2. Bright surface meniscus highlight line at the top edge of the liquid
            float meniscusH = Math.min(0.45f / 16.0f, fillHeight);
            float meniscusBottom = yTop - meniscusH;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(WHITE_TEX), (pose, consumer) -> {
                Matrix4f m = pose.pose();
                int meniscusColor = 0xCCBEFF55;
                float mz = fluidZ - 0.0005f;
                consumer.addVertex(m, x2, meniscusBottom, mz).setColor(meniscusColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x1, meniscusBottom, mz).setColor(meniscusColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x1, yTop, mz).setColor(meniscusColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
                consumer.addVertex(m, x2, yTop, mz).setColor(meniscusColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            });

            // 3. XP amount & equivalent player level centered over the tank window
            String xpStr = formatXp(state.storedXp) + " XP";
            int approxLevels = XpHelper.getLevelForXp(state.storedXp);
            String lvlStr = "Lvl " + approxLevels;

            renderLine(poseStack, collector, xpStr, 0.5f, 8.2f / 16.0f, textZ, 0.0115f, 0xFF98FF40);
            renderLine(poseStack, collector, lvlStr, 0.5f, 5.8f / 16.0f, textZ, 0.0090f, 0xFFFFE066);
        } else {
            renderLine(poseStack, collector, "0 XP", 0.5f, 7.2f / 16.0f, textZ, 0.0115f, 0xFF9AA5B4);
        }

        poseStack.popPose();
    }

    private void renderLine(PoseStack poseStack, SubmitNodeCollector collector, String text, float x, float y, float z, float scale, int color) {
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        poseStack.scale(scale, -scale, scale);
        Component comp = Component.literal(text);
        float textX = -this.font.width(comp) / 2.0f;
        collector.submitText(
            poseStack,
            textX,
            -4.0f,
            comp.getVisualOrderText(),
            true,
            Font.DisplayMode.NORMAL,
            LightCoordsUtil.FULL_BRIGHT,
            color,
            0,
            0
        );
        poseStack.popPose();
    }

    private static String formatXp(long xp) {
        if (xp < 10_000L) {
            return String.format(Locale.ROOT, "%,d", xp);
        }
        if (xp < 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fK", xp / 1_000.0).replace(".0K", "K");
        }
        return String.format(Locale.ROOT, "%.2fM", xp / 1_000_000.0).replace(".00M", "M");
    }
}
