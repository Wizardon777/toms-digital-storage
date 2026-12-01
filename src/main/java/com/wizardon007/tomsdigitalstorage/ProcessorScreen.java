package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class ProcessorScreen extends AbstractContainerScreen<ProcessorMenu> {
    private Button enableBtn;
    private Button waitOutputBtn;

    public ProcessorScreen(ProcessorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 176);
        this.inventoryLabelY = 82;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        this.enableBtn = addRenderableWidget(Button.builder(getEnableLabel(), b ->
            ProcessorActionPayload.send(ProcessorActionPayload.ACTION_TOGGLE_ENABLED)
        ).bounds(left + 94, top + 25, 48, 16).build());

        this.waitOutputBtn = addRenderableWidget(Button.builder(getWaitOutputLabel(), b ->
            ProcessorActionPayload.send(ProcessorActionPayload.ACTION_TOGGLE_WAIT_OUTPUT)
        ).bounds(left + 94, top + 44, 72, 16)
         .tooltip(Tooltip.create(Component.literal("Processing Cards: ON waits for machine output per batch; OFF continuously pushes all batches as space allows.")))
         .build());


    }

    private Component getEnableLabel() {
        return Component.literal(this.menu.isEnabled() ? "State: ON" : "State: OFF");
    }

    private Component getWaitOutputLabel() {
        return Component.literal(this.menu.isWaitForMachineOutput() ? "Wait: ON" : "Wait: OFF");
    }

    private Component getStatusLine() {
        return switch (this.menu.getStatusCode()) {
            case ProcessorBlockEntity.STATUS_OFFLINE -> Component.literal("Offline");
            case ProcessorBlockEntity.STATUS_NO_CARDS -> Component.literal("No Cards");
            case ProcessorBlockEntity.STATUS_MISSING_ITEMS -> Component.literal("Missing Items");
            case ProcessorBlockEntity.STATUS_NO_MACHINE -> Component.literal("Waiting for Machine");
            case ProcessorBlockEntity.STATUS_STORAGE_FULL -> Component.literal("Storage Full");
            case ProcessorBlockEntity.STATUS_CRAFTING -> Component.literal("Processing...");
            case ProcessorBlockEntity.STATUS_PAUSED -> Component.literal("Paused");
            default -> Component.literal("Ready (" + this.menu.getMaxProgress() + "t)");
        };
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.enableBtn != null) this.enableBtn.setMessage(getEnableLabel());
        if (this.waitOutputBtn != null) this.waitOutputBtn.setMessage(getWaitOutputLabel());

    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = this.leftPos;
        int top = this.topPos;

        // Window frame
        graphics.fill(left, top, left + this.imageWidth, top + this.imageHeight, 0xFFC6C6C6);
        graphics.fill(left, top, left + this.imageWidth, top + 1, 0xFFFFFFFF);
        graphics.fill(left, top, left + 1, top + this.imageHeight, 0xFFFFFFFF);
        graphics.fill(left + 1, top + this.imageHeight - 1, left + this.imageWidth, top + this.imageHeight, 0xFF555555);
        graphics.fill(left + this.imageWidth - 1, top + 1, left + this.imageWidth, top + this.imageHeight, 0xFF555555);

        // 2x4 Punch Card Slots (0..7)
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 4; c++) {
                drawSlotBox(graphics, left + 15 + c * 18, top + 25 + r * 18);
            }
        }

        // Overclock Upgrade Slot (8)
        drawSlotBox(graphics, left + 147, top + 25);

        // Progress Bar (x = 94..168, y = 65..77)
        int barX = left + 94;
        int barY = top + 65;
        int barW = 74;
        int barH = 12;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF373737);
        int fillW = (int) ((this.menu.getProgress() / (float) this.menu.getMaxProgress()) * (barW - 2));
        if (fillW > 0) {
            graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, 0xFF2EA8E5);
        }
        Component statusLine = getStatusLine();
        int textW = this.font.width(statusLine);
        int maxTextW = barW - 6;
        if (textW > maxTextW && textW > 0) {
            float sc = maxTextW / (float) textW;
            graphics.pose().pushMatrix();
            graphics.pose().translate(barX + 3, barY + 2 + (8 * (1.0f - sc)) * 0.5f);
            graphics.pose().scale(sc, sc);
            graphics.text(this.font, statusLine, 0, 0, 0xFFFFFFFF, true);
            graphics.pose().popMatrix();
        } else {
            graphics.text(this.font, statusLine, barX + 3, barY + 2, 0xFFFFFFFF, true);
        }

        // Player Inventory & Hotbar
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawSlotBox(graphics, left + 7 + c * 18, top + 93 + r * 18);
            }
        }
        for (int c = 0; c < 9; c++) {
            drawSlotBox(graphics, left + 7 + c * 18, top + 151);
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.menu.getStatusCode() == ProcessorBlockEntity.STATUS_OFFLINE) {
            String status = "Offline";
            int badgeW = this.font.width(status) + 8;
            int bx = this.imageWidth - badgeW - 7;
            int by = 5;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
            graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
            graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
        }
        super.extractLabels(graphics, mouseX, mouseY);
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
}
