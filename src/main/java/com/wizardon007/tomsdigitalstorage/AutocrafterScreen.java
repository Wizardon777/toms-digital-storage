package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class AutocrafterScreen extends AbstractContainerScreen<AutocrafterMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/autocrafter.png");

    private Button modeButton;
    private Button stockButton;
    private Button powerButton;

    public AutocrafterScreen(AutocrafterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private Component getPowerLabel() {
        return this.menu.isEnabled()
            ? Component.literal("ON").withStyle(net.minecraft.ChatFormatting.GREEN)
            : Component.literal("OFF").withStyle(net.minecraft.ChatFormatting.RED);
    }

    @Override
    protected void init() {
        super.init();
        this.modeButton = this.addRenderableWidget(Button.builder(getModeLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(this.leftPos + 88, this.topPos + 14, 80, 14).build());

        this.stockButton = this.addRenderableWidget(Button.builder(getStockLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 1);
        }).bounds(this.leftPos + 88, this.topPos + 58, 48, 14).build());

        this.addRenderableWidget(Button.builder(Component.literal("Clear"), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 2);
        }).bounds(this.leftPos + 138, this.topPos + 58, 30, 14).build());

        this.powerButton = this.addRenderableWidget(Button.builder(getPowerLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 3);
        }).bounds(this.leftPos + 7, this.topPos + 36, 21, 14).build());
    }

    private Component getModeLabel() {
        return switch (this.menu.getMode()) {
            case AutocrafterBlockEntity.MODE_CONTINUOUS -> Component.literal("Mode: Auto");
            case AutocrafterBlockEntity.MODE_REDSTONE -> Component.literal("Mode: Redstone");
            default -> Component.literal("Mode: Stock");
        };
    }

    private Component getStockLabel() {
        return Component.literal("Keep: " + this.menu.getStockTarget());
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        if (this.modeButton != null) {
            this.modeButton.setMessage(getModeLabel());
        }
        if (this.stockButton != null) {
            this.stockButton.setMessage(getStockLabel());
            this.stockButton.visible = (this.menu.getMode() == AutocrafterBlockEntity.MODE_KEEP_STOCK);
        }
        if (this.powerButton != null) {
            this.powerButton.setMessage(getPowerLabel());
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        // Smooth left-to-right green crafting progress arrow
        int filledW = Math.round(24 * this.menu.getCraftProgress());
        if (filledW > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos + 90, this.topPos + 35, 176, 0, filledW, 16, 256, 256);
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        int code = this.menu.getStatusCode();
        String status = null;
        int borderCol = 0xFF2B0A0A;
        int bgCol = 0xFF551111;
        int textCol = 0xFFFF5555;

        if (!this.menu.isOnline() || code == AutocrafterBlockEntity.STATUS_OFFLINE) {
            status = "Offline";
        } else if (code == AutocrafterBlockEntity.STATUS_PAUSED || !this.menu.isEnabled()) {
            status = "Paused";
            borderCol = 0xFF222222;
            bgCol = 0xFF444444;
            textCol = 0xFFCCCCCC;
        } else if (code == AutocrafterBlockEntity.STATUS_STOCK_FULL) {
            status = "Stock Full";
            borderCol = 0xFF0B2E1A;
            bgCol = 0xFF165B33;
            textCol = 0xFF66FF99;
        } else if (code == AutocrafterBlockEntity.STATUS_MISSING_ITEMS) {
            status = "Missing Items";
            borderCol = 0xFF332005;
            bgCol = 0xFF66400A;
            textCol = 0xFFFFBB44;
        } else if (code == AutocrafterBlockEntity.STATUS_STORAGE_FULL) {
            status = "Storage Full";
        } else if (code == AutocrafterBlockEntity.STATUS_NO_REDSTONE) {
            status = "No Signal";
            borderCol = 0xFF222222;
            bgCol = 0xFF444444;
            textCol = 0xFFCCCCCC;
        }

        if (status != null) {
            int bx = 88;
            int badgeW = 80;
            int by = 3;
            int textX = bx + (badgeW - this.font.width(status)) / 2;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, borderCol);
            graphics.fill(bx, by, bx + badgeW, by + 10, bgCol);
            graphics.text(this.font, Component.literal(status), textX, by + 1, textCol, false);
        }

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int slot = c + r * 3;
                if (this.menu.isSlotMissing(slot)) {
                    int sx = 30 + c * 18;
                    int sy = 17 + r * 18;
                    graphics.fill(sx, sy, sx + 16, sy + 16, 0x55FF2222);
                    graphics.fill(sx, sy, sx + 16, sy + 1, 0xCCFF4444);
                    graphics.fill(sx, sy + 15, sx + 16, sy + 16, 0xCCFF4444);
                    graphics.fill(sx, sy, sx + 1, sy + 16, 0xCCFF4444);
                    graphics.fill(sx + 15, sy, sx + 16, sy + 16, 0xCCFF4444);
                }
            }
        }
    }
}
