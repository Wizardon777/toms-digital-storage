package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

import java.util.List;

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
        }).bounds(this.leftPos + 76, this.topPos + 58, 46, 16).build());
    }

    private Component getModeLabel() {
        return Component.literal(this.menu.isExportMode() ? "Mode: Export" : "Mode: Import");
    }

    private Component getFilterTypeLabel() {
        return Component.literal(this.menu.isBlacklistMode() ? "Filter: Blacklist" : "Filter: Whitelist");
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractMenuBackground(graphics);
        int left = this.leftPos;
        int top = this.topPos;

        ModGuiHelper.drawRoundedPanel(graphics, left, top, this.imageWidth, this.imageHeight);

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                drawSlotBox(graphics, left + 17 + c * 18, top + 21 + r * 18);
            }
        }

        drawSlotBox(graphics, left + 129, top + 57);
        if (!this.menu.getSlot(9).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/overclock_upgrade.png"), left + this.menu.getSlot(9).x, top + this.menu.getSlot(9).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }

        drawSlotBox(graphics, left + 147, top + 57);
        if (!this.menu.getSlot(10).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/auto_pickup_upgrade.png"), left + this.menu.getSlot(10).x, top + this.menu.getSlot(10).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawSlotBox(graphics, left + 7 + c * 18, top + 85 + r * 18);
            }
        }
        for (int c = 0; c < 9; c++) {
            drawSlotBox(graphics, left + 7 + c * 18, top + 143);
        }

        if (this.modeButton != null) this.modeButton.setMessage(getModeLabel());
        if (this.filterTypeButton != null) this.filterTypeButton.setMessage(getFilterTypeLabel());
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
        if (this.hoveredSlot != null && this.hoveredSlot.index == 9 && !this.hoveredSlot.hasItem()) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                Component.literal("Overclock Upgrade Slot").withStyle(ChatFormatting.GOLD),
                Component.literal("Increases transfer rate").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (this.hoveredSlot != null && this.hoveredSlot.index == 10 && !this.hoveredSlot.hasItem()) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                Component.literal("Auto-Pickup Upgrade Slot").withStyle(ChatFormatting.AQUA),
                Component.literal("Collects dropped items in a 5x5x5 area").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else {
            this.extractTooltip(graphics, mouseX, mouseY);
        }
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
