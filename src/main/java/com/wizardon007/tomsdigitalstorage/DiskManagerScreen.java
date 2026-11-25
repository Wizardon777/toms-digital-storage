package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class DiskManagerScreen extends AbstractContainerScreen<DiskManagerMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/disk_manager.png");

    public DiskManagerScreen(DiskManagerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        // Proportional green transfer bar (0px -> 24px wide based on % of items moved)
        float progress = this.menu.getTransferProgress();
        if (progress > 0.0f) {
            int barWidth = Math.round(24 * progress);
            graphics.fill(x + 76, y + 40, x + 76 + barWidth, y + 46, 0xFF43A047);
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(this.font, Component.translatable("gui.tomsdigitalstorage.source"), 39, 56, 0xFF404040, false);
        graphics.text(this.font, Component.translatable("gui.tomsdigitalstorage.dest"), 108, 56, 0xFF404040, false);
    }

}
