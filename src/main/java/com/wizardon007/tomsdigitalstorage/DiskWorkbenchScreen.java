package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class DiskWorkbenchScreen extends AbstractContainerScreen<DiskWorkbenchMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/disk_workbench.png");

    private Button modeButton;

    public DiskWorkbenchScreen(DiskWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 178);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;

        // Button 0: Whitelist / Blacklist (x: 36..87, width 51)
        this.modeButton = this.addRenderableWidget(Button.builder(getModeLabel(), btn -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(x + 36, y + 20, 51, 18).build());

        // Button 3: Void / Void:ON (x: 90..131, width 41)
        this.voidButton = this.addRenderableWidget(Button.builder(getVoidLabel(), btn -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 3);
        }).bounds(x + 90, y + 20, 41, 18).build());

        // Button 2: Clear (x: 134..169, width 35)
        this.addRenderableWidget(Button.builder(Component.literal("Clear"), btn -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 2);
        }).bounds(x + 134, y + 20, 35, 18).build());
    }

    private Component getVoidLabel() {
        return this.menu.getBlockEntity().isVoidOverflow()
            ? Component.literal("Void:ON")
            : Component.literal("Void");
    }

    private Component getModeLabel() {
        return this.menu.getBlockEntity().isBlacklist()
            ? Component.literal("Blacklist")
            : Component.literal("Whitelist");
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        if (this.modeButton != null) this.modeButton.setMessage(getModeLabel());
        if (this.voidButton != null) this.voidButton.setMessage(getVoidLabel());
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
    }
    
    private Button voidButton;
}
