package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class PortableTerminalScreen extends AbstractContainerScreen<PortableTerminalMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/portable_terminal.png");

    private static final Identifier DISK_PLACEHOLDER =
    	    Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/storage_housing.png");

    public PortableTerminalScreen(PortableTerminalMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 212, 204);
        this.titleLabelX = 30;
        this.titleLabelY = 6;
        this.inventoryLabelX = 30;
        this.inventoryLabelY = 111;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
            return true;
        } else if (scrollY < 0) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        ModGuiHelper.drawRoundedPanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);

        for (Slot slot : this.menu.slots) {
            drawSlotFrame(graphics, this.leftPos + slot.x - 1, this.topPos + slot.y - 1, 18, 18);
        }

        // Scrollbar track beside the 5x9 storage grid
        drawSlotFrame(graphics, this.leftPos + 195, this.topPos + 17, 10, 90);
    }

    private static void drawSlotFrame(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, 0xFF8B8B8B);
        graphics.fill(x, y, x + w - 1, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + h - 1, 0xFF373737);
        graphics.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        graphics.fill(x + w - 1, y + 1, x + w, y + h, 0xFFFFFFFF);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // Draw compact item counts for all 45 virtual storage slots (Slots 2..46)
        graphics.pose().pushMatrix();
        graphics.pose().scale(0.65f, 0.65f);
        for (int i = 2; i <= 46; i++) {
            Slot slot = this.menu.getSlot(i);
            int count = this.menu.getSlotCount(i - 2);
            if (slot.hasItem() && count > 1) {
                String label = formatCompactCount(count);
                int textX = (int) ((this.leftPos + slot.x + 16) / 0.65f) - this.font.width(label);
                int textY = (int) ((this.topPos + slot.y + 10) / 0.65f);
                graphics.text(this.font, Component.literal(label), textX, textY, 0xFFFFFFFF, true);
            }
        }
        graphics.pose().popMatrix();

     // Draw faded Storage Disk placeholder icon inside Slot 0 when empty
        if (!this.menu.getSlot(0).hasItem()) {
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                DISK_PLACEHOLDER,
                this.leftPos + 8,
                this.topPos + 18,
                0.0F,
                0.0F,
                16,
                16,
                16,
                16,
                0x30FFFFFF
            );
        }

        if (!this.menu.getSlot(1).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/auto_pickup_upgrade.png"), this.leftPos + this.menu.getSlot(1).x, this.topPos + this.menu.getSlot(1).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }

        // Tooltip for empty Upgrade Slot (Slot 1)
        if (this.hoveredSlot != null && this.hoveredSlot.index == 1 && !this.hoveredSlot.hasItem()) {
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(Component.literal("Upgrade Slot (Auto-Pickup Upgrade)").withStyle(ChatFormatting.GRAY)),
                mouseX,
                mouseY
            );
            return;
        }

        // Exact stored count tooltip when hovering any item in the virtual storage grid (Slots 2..46)
        if (this.hoveredSlot != null && this.hoveredSlot.index >= 2 && this.hoveredSlot.index <= 46 && this.hoveredSlot.hasItem()) {
            int exactCount = this.menu.getSlotCount(this.hoveredSlot.index - 2);
            String formatted = NumberFormat.getNumberInstance(Locale.US).format(exactCount);
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(
                    this.hoveredSlot.getItem().getHoverName(),
                    Component.literal("Stored: " + formatted).withStyle(ChatFormatting.AQUA)
                ),
                mouseX,
                mouseY
            );
        } else {
            this.extractTooltip(graphics, mouseX, mouseY);
        }
    }

    private static String formatCompactCount(int count) {
        if (count >= 1_000_000) return String.format(Locale.US, "%.1fM", count / 1_000_000.0);
        if (count >= 10_000) return (count / 1_000) + "K";
        if (count >= 1_000) return String.format(Locale.US, "%.1fK", count / 1_000.0);
        return String.valueOf(count);
    }
}
