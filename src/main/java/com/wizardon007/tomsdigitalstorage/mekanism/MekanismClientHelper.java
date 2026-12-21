package com.wizardon007.tomsdigitalstorage.mekanism;

import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public final class MekanismClientHelper {
    private MekanismClientHelper() {}

    public static java.util.List<Identifier> getAllChemicalIds() {
        return MekanismAPI.CHEMICAL_REGISTRY.keySet().stream()
            .filter(id -> !id.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier()))
            .toList();
    }

    public static @Nullable Chemical resolveChemical(@Nullable Identifier id) {
        if (id == null || id.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) return null;
        return MekanismAPI.CHEMICAL_REGISTRY.get(id).map(Holder::value).orElse(null);
    }

    public static void renderChemicalIcon(GuiGraphicsExtractor graphics, @Nullable Identifier chemId, int x, int y, int size) {
        Chemical chem = resolveChemical(chemId);
        if (chem == null) return;
        int tint = 0xFF000000 | chem.getTint();
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(chem.getIcon());
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, size, size, tint);
    }

    public static Component getChemicalName(@Nullable Identifier chemId) {
        Chemical chem = resolveChemical(chemId);
        return chem != null ? chem.getTextComponent() : Component.literal(chemId != null ? chemId.toString() : "Empty");
    }
}
