package com.wizardon007.tomsdigitalstorage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Locale;

public class ItemSignRenderer implements BlockEntityRenderer<ItemSignBlockEntity, ItemSignRenderState> {
    private static final Identifier WHITE_TEX =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/block/white_pixel.png");

    private final ItemModelResolver itemModelResolver;
    private final Font font;

    public ItemSignRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
        this.font = context.font();
    }

    @Override
    public ItemSignRenderState createRenderState() {
        return new ItemSignRenderState();
    }

    @Override
    public void extractRenderState(ItemSignBlockEntity be, ItemSignRenderState state, float partialTick, Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.stockCount = be.getStockCount();
        state.online = be.isOnline();
        ItemStack stack = be.getDisplayItem();
        state.hasItem = !stack.isEmpty();
        state.itemRenderState.clear();
        if (state.hasItem) {
            this.itemModelResolver.updateForTopItem(state.itemRenderState, stack, ItemDisplayContext.GUI, be.getLevel(), null, 0);
        }
    }

    @Override
    public void submit(ItemSignRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - state.facing.toYRot()));
        poseStack.translate(-0.5, -0.5, -0.5);

        // Front screen face sits at z = 14/16 = 0.875 facing -Z (outward toward viewer)
        final float frontZ = 0.873f;

        // 1. Glowing status LED at top-right corner of the screen
        int ledColor = !state.online ? 0xFFFF3B3B : (state.hasItem ? 0xFF2CE865 : 0xFF36B8FF);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(WHITE_TEX), (pose, consumer) -> {
            Matrix4f m = pose.pose();
            float x1 = 2.0f / 16.0f, x2 = 3.0f / 16.0f;
            float y1 = 13.0f / 16.0f, y2 = 14.0f / 16.0f;
            consumer.addVertex(m, x2, y1, frontZ).setColor(ledColor).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            consumer.addVertex(m, x1, y1, frontZ).setColor(ledColor).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            consumer.addVertex(m, x1, y2, frontZ).setColor(ledColor).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
            consumer.addVertex(m, x2, y2, frontZ).setColor(ledColor).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
        });

        if (state.hasItem) {
            // 2. Render Isometric GUI Item Icon in upper-center of the screen
            poseStack.pushPose();
            poseStack.translate(0.5, 0.59, frontZ - 0.015);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            poseStack.scale(0.46f, 0.46f, 0.04f);
            state.itemRenderState.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            // 3. Render live formatted stock count below the item icon
            String countStr = state.online ? formatCount(state.stockCount) : "OFFLINE";
            int textColor = !state.online ? 0xFFFF5555 : (state.stockCount > 0 ? 0xFFFFFFFF : 0xFFFFAA44);

            poseStack.pushPose();
            poseStack.translate(0.5, 0.25, frontZ - 0.005);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            float scale = 0.016f;
            poseStack.scale(scale, -scale, scale);
            Component comp = Component.literal(countStr);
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

    private static String formatCount(long count) {
        if (count < 1_000L) return String.valueOf(count);
        if (count < 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fK", count / 1_000.0).replace(".0K", "K");
        }
        if (count < 1_000_000_000L) {
            return String.format(Locale.ROOT, "%.1fM", count / 1_000_000.0).replace(".0M", "M");
        }
        return String.format(Locale.ROOT, "%.1fB", count / 1_000_000_000.0).replace(".0B", "B");
    }
}
