package com.wizardon007.tomsdigitalstorage;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

public class PortableBackpackRenderer implements ICurioRenderer {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/entity/portable_backpack.png");

    private PortableBackpackModel model;

    private PortableBackpackModel getModel() {
        if (this.model == null) {
            this.model = new PortableBackpackModel(
                Minecraft.getInstance().getEntityModels().bakeLayer(PortableBackpackModel.LAYER_LOCATION)
            );
        }
        return this.model;
    }

    @Override
    public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(
        @NotNull ItemStack stack,
        @NotNull SlotContext slotContext,
        @NotNull PoseStack poseStack,
        @NotNull SubmitNodeCollector collector,
        int light,
        @NotNull S renderState,
        @NotNull RenderLayerParent<S, M> renderLayerParent,
        @NotNull EntityRendererProvider.Context context,
        float limbSwing,
        float limbSwingAmount
    ) {
        if (!(renderState instanceof HumanoidRenderState humanoidState)) return;
        PortableBackpackModel backpackModel = getModel();
        ICurioRenderer.setupHumanoidAnimations(backpackModel, renderState);
        collector.submitModel(
            backpackModel,
            humanoidState,
            poseStack,
            backpackModel.renderType(TEXTURE),
            light,
            OverlayTexture.NO_OVERLAY,
            -1,
            null
        );
    }
}
