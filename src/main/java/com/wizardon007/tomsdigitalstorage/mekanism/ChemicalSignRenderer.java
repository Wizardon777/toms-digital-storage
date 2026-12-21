package com.wizardon007.tomsdigitalstorage.mekanism;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wizardon007.tomsdigitalstorage.TomsDigitalStorageAddon;
import mekanism.api.chemical.Chemical;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import java.util.Locale;
public class ChemicalSignRenderer implements BlockEntityRenderer<ChemicalSignBlockEntity, ChemicalSignRenderState> {
    private static final Identifier WHITE_TEX = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/block/white_pixel.png");
    private final Font font;
    public ChemicalSignRenderer(BlockEntityRendererProvider.Context ctx) { this.font = ctx.font(); }
    @Override public ChemicalSignRenderState createRenderState() { return new ChemicalSignRenderState(); }
    @Override public void extractRenderState(ChemicalSignBlockEntity be, ChemicalSignRenderState st, float pt, Vec3 cam, @Nullable ModelFeatureRenderer.CrumblingOverlay cr) {
        BlockEntityRenderer.super.extractRenderState(be, st, pt, cam, cr);
        st.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        st.displayChemicalId = be.getDisplayChemicalId();
        st.chemicalAmountMb = be.getChemicalAmountMb();
        st.online = be.isOnline();
    }
    @Override public void submit(ChemicalSignRenderState st, PoseStack ps, SubmitNodeCollector col, CameraRenderState cam) {
        ps.pushPose(); ps.translate(0.5, 0.5, 0.5); ps.mulPose(Axis.YP.rotationDegrees(180.0f - st.facing.toYRot())); ps.translate(-0.5, -0.5, -0.5);
        final float z = 0.873f; Chemical chem = MekanismClientHelper.resolveChemical(st.displayChemicalId); boolean has = chem != null;
        int led = !st.online ? 0xFFFF3B3B : (has ? 0xFFD946EF : 0xFF36B8FF);
        col.submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(WHITE_TEX), (pose, c) -> { Matrix4f m = pose.pose(); float x1=2f/16f, x2=3f/16f, y1=13f/16f, y2=14f/16f; c.addVertex(m,x2,y1,z).setColor(led).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x1,y1,z).setColor(led).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x1,y2,z).setColor(led).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x2,y2,z).setColor(led).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); });
        if (has) {
            TextureAtlasSprite sp = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(chem.getIcon()); int tint = 0xFF000000 | chem.getTint();
            col.submitCustomGeometry(ps, RenderTypes.entityTranslucent(WHITE_TEX), (pose, c) -> { Matrix4f m = pose.pose(); float x1=4.5f/16f, x2=11.5f/16f, y1=6.2f/16f, y2=13.2f/16f; int b=0xFF4A5568; c.addVertex(m,x2,y1,z).setColor(b).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x1,y1,z).setColor(b).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x1,y2,z).setColor(b).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x2,y2,z).setColor(b).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); });
            col.submitCustomGeometry(ps, RenderTypes.entityTranslucent(sp.atlasLocation()), (pose, c) -> { Matrix4f m = pose.pose(); float x1=5f/16f, x2=11f/16f, y1=6.7f/16f, y2=12.7f/16f, fz=z-0.002f; c.addVertex(m,x2,y1,fz).setColor(tint).setUv(sp.getU0(),sp.getV1()).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x1,y1,fz).setColor(tint).setUv(sp.getU1(),sp.getV1()).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x1,y2,fz).setColor(tint).setUv(sp.getU1(),sp.getV0()).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); c.addVertex(m,x2,y2,fz).setColor(tint).setUv(sp.getU0(),sp.getV0()).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,0,0,-1); });
            String txt = st.online ? fmt(st.chemicalAmountMb) : "OFFLINE"; int tc = !st.online ? 0xFFFF5555 : (st.chemicalAmountMb > 0 ? 0xFFFFFFFF : 0xFFFFAA44);
            ps.pushPose(); ps.translate(0.5, 0.25, z-0.005); ps.mulPose(Axis.YP.rotationDegrees(180f)); ps.scale(0.015f, -0.015f, 0.015f); Component comp = Component.literal(txt); col.submitText(ps, -font.width(comp)/2f, 0f, comp.getVisualOrderText(), false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, tc, 0, 0); ps.popPose();
        } else {
            ps.pushPose(); ps.translate(0.5, 0.5, z-0.005); ps.mulPose(Axis.YP.rotationDegrees(180f)); ps.scale(0.013f, -0.013f, 0.013f); Component comp = Component.literal("EMPTY"); col.submitText(ps, -font.width(comp)/2f, -4f, comp.getVisualOrderText(), false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, 0xFF7A8599, 0, 0); ps.popPose();
        }
        ps.popPose();
    }
    private static String fmt(long mb) { if (mb >= 1_000_000_000_000L) return "∞"; if (mb < 1000L) return mb+"mB"; if (mb < 1_000_000L) return String.format(Locale.ROOT,"%.1fB",mb/1000.0).replace(".0B","B"); if (mb < 1_000_000_000L) return String.format(Locale.ROOT,"%.1fKB",mb/1e6).replace(".0KB","KB"); return String.format(Locale.ROOT,"%.1fMB",mb/1e9).replace(".0MB","MB"); }
}