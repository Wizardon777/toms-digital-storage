package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class WirelessConnectorScreen extends AbstractContainerScreen<WirelessConnectorMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/wireless_connector.png");

    public WirelessConnectorScreen(WirelessConnectorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 176, 166);
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        String status;
        int color;
        if (this.menu.isLinked()) {
            int dist = this.menu.getDistanceBlocks();
            int max = this.menu.getMaxRange();
            String rangeStr = this.menu.hasInterdimensionalUpgrade()
            	    ? " (Interdimensional)"
            	    : ((dist >= 0 && max > 0) ? " (" + dist + "/" + max + "m)" : "");
            status = "Linked: " + this.menu.getTargetX() + ", " + this.menu.getTargetY() + ", " + this.menu.getTargetZ() + rangeStr;
            color = 0xFF1F7A3F;
        } else if (this.menu.hasBoundTarget() && !this.menu.isInRange()) {
            int dist = this.menu.getDistanceBlocks();
            int max = this.menu.getMaxRange();
            status = dist >= 0 ? "Out of Range (" + dist + " / " + max + "m)" : "Wrong Dimension";
            color = 0xFFB82929;
        } else if (this.menu.hasBoundTarget()) {
            status = "Target Unloaded / Invalid";
            color = 0xFFB85C00;
        } else {
            status = "Insert Bound Wireless Terminal";
            color = 0xFF555555;
        }
        int w = this.font.width(status);
        graphics.text(this.font, Component.literal(status), (this.imageWidth - w) / 2, 58, color, false);
    }
}
