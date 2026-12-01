package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class ProgrammerScreen extends AbstractContainerScreen<ProgrammerMenu> {
    private Button modeBtn;

    public ProgrammerScreen(ProgrammerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 176);
        this.inventoryLabelY = 82;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        this.modeBtn = addRenderableWidget(Button.builder(getModeLabel(), b -> {
            ProgrammerActionPayload.sendToggleMode(!this.menu.isProcessingMode());
        }).bounds(left + 84, top + 16, 84, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Encode"), b -> {
            ProgrammerActionPayload.sendEncode();
        }).bounds(left + 84, top + 62, 48, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
            ProgrammerActionPayload.sendClear();
        }).bounds(left + 134, top + 62, 34, 16).build());
    }

    private Component getModeLabel() {
        return Component.literal(this.menu.isProcessingMode() ? "Mode: Processing" : "Mode: Assembly");
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.modeBtn != null) {
            this.modeBtn.setMessage(getModeLabel());
        }
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = this.leftPos;
        int top = this.topPos;

        // Clean vanilla-style metallic grey window
        graphics.fill(left, top, left + this.imageWidth, top + this.imageHeight, 0xFFC6C6C6);
        graphics.fill(left, top, left + this.imageWidth, top + 1, 0xFFFFFFFF);
        graphics.fill(left, top, left + 1, top + this.imageHeight, 0xFFFFFFFF);
        graphics.fill(left + 1, top + this.imageHeight - 1, left + this.imageWidth, top + this.imageHeight, 0xFF555555);
        graphics.fill(left + this.imageWidth - 1, top + 1, left + this.imageWidth, top + this.imageHeight, 0xFF555555);

        // 3x3 Ghost Pattern Grid (Slots 0..8)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                drawSlotBox(graphics, left + 25 + c * 18, top + 19 + r * 18);
            }
        }

        // Arrow -> Output Ghost Slot (Slot 9)
        graphics.text(this.font, "→", left + 92, top + 41, 0xFF404040, false);
        drawSlotBox(graphics, left + 115, top + 37);

        // Punch Card Slot (Slot 10)
        drawSlotBox(graphics, left + 147, top + 37);

        // Player Inventory (11..37) & Hotbar (38..46)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawSlotBox(graphics, left + 7 + c * 18, top + 93 + r * 18);
            }
        }
        for (int c = 0; c < 9; c++) {
            drawSlotBox(graphics, left + 7 + c * 18, top + 151);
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
}
