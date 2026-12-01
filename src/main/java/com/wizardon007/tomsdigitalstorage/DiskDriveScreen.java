package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class DiskDriveScreen extends AbstractContainerScreen<DiskDriveMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/disk_drive.png");

    private static final String[] PRIORITY_NAMES = { "Lowest", "Low", "Normal", "High", "Highest" };

    private static final int BAR_X = 22;
    private static final int BAR_Y = 18;
    private static final int BAR_WIDTH = 24;
    private static final int BAR_HEIGHT = 70;

    public DiskDriveScreen(DiskDriveMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 188);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;

        // Placed between "Priority" label (y=22) and the recessed state box (y=54..68)
        this.addRenderableWidget(Button.builder(Component.literal("-"), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(x + 123, y + 33, 20, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("+"), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 1);
        }).bounds(x + 147, y + 33, 20, 16).build());
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        CapacityTotals totals = getCapacityTotals();
        if (totals.hasCreative()) {
            graphics.fill(x + BAR_X, y + BAR_Y, x + BAR_X + BAR_WIDTH, y + BAR_Y + BAR_HEIGHT, 0xFF8E24AA);
        } else if (totals.capacity() > 0) {
            float ratio = Math.min(1.0f, (float) totals.stored() / totals.capacity());
            int filledHeight = Math.round(BAR_HEIGHT * ratio);
            int color = ratio >= 1.0f ? 0xFFE53935 : (ratio >= 0.75f ? 0xFFFB8C00 : 0xFF43A047);

            graphics.fill(
                x + BAR_X,
                y + BAR_Y + (BAR_HEIGHT - filledHeight),
                x + BAR_X + BAR_WIDTH,
                y + BAR_Y + BAR_HEIGHT,
                color
            );
        }

        // Subtle gauge tick notches on edges
        int notchDark = 0x88181A1E;
        int y75 = y + BAR_Y + (BAR_HEIGHT / 4);
        graphics.fill(x + BAR_X, y75, x + BAR_X + 3, y75 + 1, notchDark);
        graphics.fill(x + BAR_X + BAR_WIDTH - 3, y75, x + BAR_X + BAR_WIDTH, y75 + 1, notchDark);

        int y50 = y + BAR_Y + (BAR_HEIGHT / 2);
        graphics.fill(x + BAR_X, y50, x + BAR_X + 4, y50 + 1, notchDark);
        graphics.fill(x + BAR_X + BAR_WIDTH - 4, y50, x + BAR_X + BAR_WIDTH, y50 + 1, notchDark);

        int y25 = y + BAR_Y + (BAR_HEIGHT * 3 / 4);
        graphics.fill(x + BAR_X, y25, x + BAR_X + 3, y25 + 1, notchDark);
        graphics.fill(x + BAR_X + BAR_WIDTH - 3, y25, x + BAR_X + BAR_WIDTH, y25 + 1, notchDark);
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    	if (!this.menu.isOnline()) {
    	    String status = "Offline";
    	    int badgeW = this.font.width(status) + 8;
    	    int bx = this.imageWidth - badgeW - 7;
    	    int by = 5;
    	    graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
    	    graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
    	    graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
    	}
        super.extractLabels(graphics, mouseX, mouseY);

        // 1. "Priority" header above the +/- buttons
        graphics.text(this.font, Component.literal("Priority"), 126, 22, 0xFF404040, false);

        // 2. Priority state centered inside the recessed textarea box (x=122..168, y=54..68)
        int idx = Math.max(0, Math.min(4, this.menu.getPriority()));
        String prioText = PRIORITY_NAMES[idx];
        int textX = 145 - (this.font.width(prioText) / 2);
        graphics.text(this.font, Component.literal(prioText), textX, 57, 0xFFE8ECEF, true);

        // 3. Smaller (0.75x) fill percentage centered directly on the capacity gauge bar
        CapacityTotals totals = getCapacityTotals();
        String pctText;
        if (totals.hasCreative()) {
            pctText = "∞";
        } else if (totals.capacity() > 0) {
            int percent = (int) Math.min(100, (totals.stored() * 100) / totals.capacity());
            pctText = percent + "%";
        } else {
            pctText = "0%";
        }

        float scale = 0.75f;
        float centerX = BAR_X + (BAR_WIDTH / 2.0f);
        float centerY = BAR_Y + (BAR_HEIGHT / 2.0f);

        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, centerY);
        graphics.pose().scale(scale, scale);
        int textW = this.font.width(pctText);
        graphics.text(this.font, Component.literal(pctText), -textW / 2, -4, 0xFFFFFFFF, true);
        graphics.pose().popMatrix();
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);

        int relX = mouseX - this.leftPos;
        int relY = mouseY - this.topPos;
        if (relX >= BAR_X && relX < BAR_X + BAR_WIDTH && relY >= BAR_Y && relY < BAR_Y + BAR_HEIGHT) {
            CapacityTotals totals = getCapacityTotals();
            String capText = totals.hasCreative() ? "∞" : String.format("%,d", totals.capacity());
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(
                    Component.translatable("tooltip.tomsdigitalstorage.drive_capacity"),
                    Component.translatable(
                        "tooltip.tomsdigitalstorage.stored",
                        String.format("%,d", totals.stored()),
                        capText
                    )
                ),
                mouseX,
                mouseY
            );
        }
    }

    private CapacityTotals getCapacityTotals() {
        long stored = 0;
        long capacity = 0;
        boolean hasCreative = false;
        for (int i = 0; i < 8; i++) {
            ItemStack stack = this.menu.getSlot(i).getItem();
            if (!stack.isEmpty() && stack.getItem() instanceof StorageDiskItem diskItem) {
                DiskStats stats = stack.getOrDefault(
                    ModDataComponents.DISK_STATS.get(),
                    new DiskStats(0, diskItem.getCapacity())
                );
                stored += stats.storedCount();
                if (stats.capacity() == Integer.MAX_VALUE) {
                    hasCreative = true;
                } else {
                    capacity += stats.capacity();
                }
            }
        }
        return new CapacityTotals(stored, capacity, hasCreative);
    }

    private record CapacityTotals(long stored, long capacity, boolean hasCreative) {}
}
