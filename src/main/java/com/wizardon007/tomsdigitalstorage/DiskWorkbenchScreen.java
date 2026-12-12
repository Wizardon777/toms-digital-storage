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
    private Button voidButton;
    private Button clearButton;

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
        this.modeButton = this.addRenderableWidget(Button.builder(getModeLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(x + 36, y + 20, 51, 18).build());

        // Button 3: Void / Void:ON (x: 90..131, width 41)
        this.voidButton = this.addRenderableWidget(Button.builder(getVoidLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 3);
        }).bounds(x + 90, y + 20, 41, 18).build());

        // Button 2: Clear (x: 134..169, width 35)
        this.clearButton = this.addRenderableWidget(Button.builder(Component.literal("Clear"), _ -> {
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
        boolean online = this.menu.isOnline();
        if (this.modeButton != null) {
            this.modeButton.setMessage(getModeLabel());
            this.modeButton.active = online;
        }
        if (this.voidButton != null) {
            this.voidButton.setMessage(getVoidLabel());
            this.voidButton.active = online;
        }
        if (this.clearButton != null) {
            this.clearButton.active = online;
        }
        ModGuiHelper.drawRoundedPanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos + 4, this.topPos + 4, 4, 4, this.imageWidth - 8, this.imageHeight - 8, 256, 256);
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        if (!this.menu.isOnline()) {
            String status = "Offline";
            int badgeW = this.font.width(status) + 8;
            int bx = this.imageWidth - badgeW - 7;
            int by = 5;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
            graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
            graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
        }
    }
}
