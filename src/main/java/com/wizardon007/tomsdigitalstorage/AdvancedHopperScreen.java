package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class AdvancedHopperScreen extends AbstractContainerScreen<AdvancedHopperMenu> {
    private Button modeButton;
    private Button filterTypeButton;

    public AdvancedHopperScreen(AdvancedHopperMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 168);
        this.inventoryLabelY = 75;
    }

    @Override
    protected void init() {
        super.init();
        this.modeButton = Button.builder(getModeLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(this.leftPos + 76, this.topPos + 20, 90, 16).build();
        this.addRenderableWidget(this.modeButton);

        this.filterTypeButton = Button.builder(getFilterTypeLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 1);
        }).bounds(this.leftPos + 76, this.topPos + 39, 90, 16).build();
        this.addRenderableWidget(this.filterTypeButton);

        this.addRenderableWidget(Button.builder(Component.literal("Clear"), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 2);
        }).bounds(this.leftPos + 76, this.topPos + 58, 52, 16).build());
    }

    private Component getModeLabel() {
        return Component.literal(this.menu.isExportMode() ? "Mode: Export" : "Mode: Import");
    }

    private Component getFilterTypeLabel() {
        return Component.literal(this.menu.isBlacklistMode() ? "Filter: Blacklist" : "Filter: Whitelist");
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = this.leftPos;
        int top = this.topPos;

        graphics.fill(left, top, left + this.imageWidth, top + this.imageHeight, 0xFFC6C6C6);
        graphics.fill(left, top, left + this.imageWidth, top + 1, 0xFFFFFFFF);
        graphics.fill(left, top, left + 1, top + this.imageHeight, 0xFFFFFFFF);
        graphics.fill(left + 1, top + this.imageHeight - 1, left + this.imageWidth, top + this.imageHeight, 0xFF555555);
        graphics.fill(left + this.imageWidth - 1, top + 1, left + this.imageWidth, top + this.imageHeight, 0xFF555555);

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                drawSlotBox(graphics, left + 17 + c * 18, top + 21 + r * 18);
            }
        }

        drawSlotBox(graphics, left + 147, top + 57);

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawSlotBox(graphics, left + 7 + c * 18, top + 85 + r * 18);
            }
        }
        for (int c = 0; c < 9; c++) {
            drawSlotBox(graphics, left + 7 + c * 18, top + 143);
        }

        if (this.modeButton != null) {
            this.modeButton.setMessage(getModeLabel());
        }
        if (this.filterTypeButton != null) {
            this.filterTypeButton.setMessage(getFilterTypeLabel());
        }
    }

    private static void drawSlotBox(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        graphics.fill(x, y, x + 17, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + 17, 0xFF373737);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);

        if (this.menu.isExportMode() && !this.menu.isBlacklistMode() && this.menu.getActiveFilterCount() == 0) {
            graphics.text(this.font, Component.literal("Set filter"), 78, 76, 0xFFAA3333, false);
        }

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
