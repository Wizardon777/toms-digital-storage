package com.wizardon007.tomsdigitalstorage;

import java.util.List;

import org.jetbrains.annotations.NotNull;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class DiskDriveScreen extends AbstractContainerScreen<DiskDriveMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/disk_drive.png");

    private static final String[] PRIORITY_NAMES = { "Lowest", "Low", "Normal", "High", "Highest" };

    private static final int BAR_X = 16;
    private static final int BAR_Y = 18;
    private static final int BAR_WIDTH = 12;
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

        this.addRenderableWidget(Button.builder(Component.literal("-"), btn -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(x + 124, y + 44, 18, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("+"), btn -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 1);
        }).bounds(x + 148, y + 44, 18, 16).build());
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        CapacityTotals totals = getCapacityTotals();
        if (totals.capacity() > 0) {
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

        int notchDark = 0x88181A1E;
        int notchHighlight = 0x44FFFFFF;

        int y75 = y + BAR_Y + (BAR_HEIGHT / 4);
        graphics.fill(x + BAR_X, y75, x + BAR_X + 3, y75 + 1, notchDark);
        graphics.fill(x + BAR_X + BAR_WIDTH - 3, y75, x + BAR_X + BAR_WIDTH, y75 + 1, notchDark);

        int y50 = y + BAR_Y + (BAR_HEIGHT / 2);
        graphics.fill(x + BAR_X, y50, x + BAR_X + 4, y50 + 1, notchDark);
        graphics.fill(x + BAR_X + BAR_WIDTH - 4, y50, x + BAR_X + BAR_WIDTH, y50 + 1, notchDark);
        graphics.fill(x + BAR_X + 4, y50, x + BAR_X + BAR_WIDTH - 4, y50 + 1, notchHighlight);

        int y25 = y + BAR_Y + (BAR_HEIGHT * 3 / 4);
        graphics.fill(x + BAR_X, y25, x + BAR_X + 3, y25 + 1, notchDark);
        graphics.fill(x + BAR_X + BAR_WIDTH - 3, y25, x + BAR_X + BAR_WIDTH, y25 + 1, notchDark);
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(this.font, Component.literal("Priority"), 124, 22, 0xFF404040, false);
        int idx = Math.max(0, Math.min(4, this.menu.getPriority()));
        String prioText = PRIORITY_NAMES[idx];
        int textX = 145 - (this.font.width(prioText) / 2);
        graphics.text(this.font, Component.literal(prioText), textX, 33, 0xFF202020, false);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);

        int relX = mouseX - this.leftPos;
        int relY = mouseY - this.topPos;
        if (relX >= BAR_X && relX < BAR_X + BAR_WIDTH && relY >= BAR_Y && relY < BAR_Y + BAR_HEIGHT) {
            CapacityTotals totals = getCapacityTotals();
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(
                    Component.translatable("tooltip.tomsdigitalstorage.drive_capacity"),
                    Component.translatable(
                        "tooltip.tomsdigitalstorage.stored",
                        String.format("%,d", totals.stored()),
                        String.format("%,d", totals.capacity())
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
        for (int i = 0; i < 8; i++) {
            ItemStack stack = this.menu.getSlot(i).getItem();
            if (!stack.isEmpty() && stack.getItem() instanceof StorageDiskItem diskItem) {
                DiskStats stats = stack.getOrDefault(
                    ModDataComponents.DISK_STATS.get(),
                    new DiskStats(0, diskItem.getCapacity())
                );
                stored += stats.storedCount();
                capacity += stats.capacity();
            }
        }
        return new CapacityTotals(stored, capacity);
    }

    private record CapacityTotals(long stored, long capacity) {}
}
