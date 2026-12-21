package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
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

public class ChemicalHopperScreen extends AbstractContainerScreen<ChemicalHopperMenu> {
    private Button modeButton, filterTypeButton;

    public ChemicalHopperScreen(ChemicalHopperMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 168);
        this.inventoryLabelY = 75;
    }

    @Override protected void init() {
        super.init();
        modeButton = addRenderableWidget(Button.builder(getModeLabel(), _ -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0)).bounds(leftPos + 76, topPos + 20, 90, 16).build());
        filterTypeButton = addRenderableWidget(Button.builder(getFilterTypeLabel(), _ -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1)).bounds(leftPos + 76, topPos + 39, 90, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Clear"), _ -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 2)).bounds(leftPos + 76, topPos + 58, 52, 16).build());
    }

    private Component getModeLabel() { return Component.literal(menu.isExportMode() ? "Mode: Export" : "Mode: Import"); }
    private Component getFilterTypeLabel() { return Component.literal(menu.isBlacklistMode() ? "Filter: Blacklist" : "Filter: Whitelist"); }

    @Override public void extractBackground(@NotNull GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractMenuBackground(g);
        ModGuiHelper.drawRoundedPanel(g, leftPos, topPos, imageWidth, imageHeight);
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
            int idx = r * 3 + c, sx = leftPos + 17 + c * 18, sy = topPos + 21 + r * 18;
            drawSlotBox(g, sx, sy);
            Identifier chemId = menu.getBlockEntity().getFilterChemical(idx);
            if (chemId != null && !menu.getSlot(idx).hasItem()) MekanismClientHelper.renderChemicalIcon(g, chemId, sx + 1, sy + 1, 16);
        }
        drawSlotBox(g, leftPos + 147, topPos + 57);
        if (!menu.getSlot(9).hasItem()) g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/overclock_upgrade.png"), leftPos + menu.getSlot(9).x, topPos + menu.getSlot(9).y, 0f, 0f, 16, 16, 16, 16, 0x35FFFFFF);
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) drawSlotBox(g, leftPos + 7 + c * 18, topPos + 85 + r * 18);
        for (int c = 0; c < 9; c++) drawSlotBox(g, leftPos + 7 + c * 18, topPos + 143);
        if (modeButton != null) modeButton.setMessage(getModeLabel());
        if (filterTypeButton != null) filterTypeButton.setMessage(getFilterTypeLabel());
        g.text(font, menu.isOnline() ? "ONLINE" : "OFFLINE", leftPos + 131, topPos + 45, menu.isOnline() ? 0xFF33AA44 : 0xFFCC3333, false);
    }

    private static void drawSlotBox(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B); g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737); g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF); g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    @Override public void extractRenderState(@NotNull GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && hoveredSlot.index >= 0 && hoveredSlot.index < 9) {
            Identifier chemId = menu.getBlockEntity().getFilterChemical(hoveredSlot.index);
            if (chemId != null) { g.setComponentTooltipForNextFrame(font, List.of(MekanismClientHelper.getChemicalName(chemId)), mouseX, mouseY); return; }
        }
        if (hoveredSlot != null && hoveredSlot.index == 9 && !hoveredSlot.hasItem()) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.literal("Overclock Upgrade Slot").withStyle(ChatFormatting.GOLD), Component.literal("Increases transfer rate").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else extractTooltip(g, mouseX, mouseY);
    }
}
