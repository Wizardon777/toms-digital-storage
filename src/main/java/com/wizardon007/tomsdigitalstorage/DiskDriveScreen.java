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

import net.minecraft.ChatFormatting;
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
        ModGuiHelper.drawRoundedPanel(graphics, x, y, this.imageWidth, this.imageHeight);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 4, y + 4, 4, 4, this.imageWidth - 8, this.imageHeight - 8, 256, 256);

        DriveTotals totals = getDriveTotals();
        if (totals.hasBoth()) {
            drawColumnFill(graphics, x + BAR_X, y + BAR_Y, 11, BAR_HEIGHT, totals.items(), true);
            graphics.fill(x + BAR_X + 11, y + BAR_Y, x + BAR_X + 13, y + BAR_Y + BAR_HEIGHT, 0xFF181A1E);
            drawColumnFill(graphics, x + BAR_X + 13, y + BAR_Y, 11, BAR_HEIGHT, totals.fluids(), false);
            drawNotches(graphics, x + BAR_X, y + BAR_Y, 11, BAR_HEIGHT);
            drawNotches(graphics, x + BAR_X + 13, y + BAR_Y, 11, BAR_HEIGHT);
        } else if (totals.hasFluids()) {
            drawColumnFill(graphics, x + BAR_X, y + BAR_Y, BAR_WIDTH, BAR_HEIGHT, totals.fluids(), false);
            drawNotches(graphics, x + BAR_X, y + BAR_Y, BAR_WIDTH, BAR_HEIGHT);
        } else {
            drawColumnFill(graphics, x + BAR_X, y + BAR_Y, BAR_WIDTH, BAR_HEIGHT, totals.items(), true);
            drawNotches(graphics, x + BAR_X, y + BAR_Y, BAR_WIDTH, BAR_HEIGHT);
        }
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

        DriveTotals totals = getDriveTotals();
        if (totals.hasBoth()) {
            drawColumnPercent(graphics, BAR_X + 5.5f, BAR_Y + (BAR_HEIGHT / 2.0f), 0.55f, totals.items());
            drawColumnPercent(graphics, BAR_X + 18.5f, BAR_Y + (BAR_HEIGHT / 2.0f), 0.55f, totals.fluids());
        } else if (totals.hasFluids()) {
            drawColumnPercent(graphics, BAR_X + (BAR_WIDTH / 2.0f), BAR_Y + (BAR_HEIGHT / 2.0f), 0.75f, totals.fluids());
        } else {
            drawColumnPercent(graphics, BAR_X + (BAR_WIDTH / 2.0f), BAR_Y + (BAR_HEIGHT / 2.0f), 0.75f, totals.items());
        }
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);

        int relX = mouseX - this.leftPos;
        int relY = mouseY - this.topPos;
        if (relX >= BAR_X && relX < BAR_X + BAR_WIDTH && relY >= BAR_Y && relY < BAR_Y + BAR_HEIGHT) {
            DriveTotals totals = getDriveTotals();
            boolean hoverFluid = totals.hasBoth() ? (relX >= BAR_X + 12) : totals.hasFluids();
            CapacityTotals col = hoverFluid ? totals.fluids() : totals.items();
            String unit = hoverFluid ? " Buckets" : " Items";
            String capText = (col.hasCreative() ? "∞" : (hoverFluid ? FluidStorageDiskItem.formatBuckets(col.capacity()) : String.format("%,d", col.capacity()))) + unit;
            String storedText = hoverFluid ? FluidStorageDiskItem.formatBuckets(col.stored()) : String.format("%,d", col.stored());
            Component header = hoverFluid
                ? Component.literal("Fluid Capacity").withStyle(ChatFormatting.AQUA)
                : Component.literal("Item Capacity").withStyle(ChatFormatting.GREEN);
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(header, Component.translatable("tooltip.tomsdigitalstorage.stored", storedText, capText)),
                mouseX,
                mouseY
            );
        }
    }

    private static void drawColumnFill(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh, CapacityTotals col, boolean isItem) {
        if (col.hasCreative()) {
            graphics.fill(bx, by, bx + bw, by + bh, 0xFF8E24AA);
        } else if (col.capacity() > 0) {
            float ratio = Math.min(1.0f, (float) col.stored() / col.capacity());
            int filledHeight = Math.round(bh * ratio);
            int color = ratio >= 1.0f ? 0xFFE53935 : (ratio >= 0.75f ? 0xFFFB8C00 : (isItem ? 0xFF43A047 : 0xFF1E88E5));
            graphics.fill(bx, by + (bh - filledHeight), bx + bw, by + bh, color);
        }
    }

    private static void drawNotches(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh) {
        int notchDark = 0x88181A1E;
        int edge = Math.min(3, bw / 4), mid = Math.min(4, bw / 3);
        for (int[] row : new int[][]{{bh / 4, edge}, {bh / 2, mid}, {bh * 3 / 4, edge}}) {
            graphics.fill(bx, by + row[0], bx + row[1], by + row[0] + 1, notchDark);
            graphics.fill(bx + bw - row[1], by + row[0], bx + bw, by + row[0] + 1, notchDark);
        }
    }

    private void drawColumnPercent(GuiGraphicsExtractor graphics, float cx, float cy, float scale, CapacityTotals col) {
        String pctText = col.hasCreative() ? "∞" : (col.capacity() > 0 ? Math.min(100, (col.stored() * 100) / col.capacity()) + "%" : "0%");
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(scale, scale);
        graphics.text(this.font, Component.literal(pctText), -this.font.width(pctText) / 2, -4, 0xFFFFFFFF, true);
        graphics.pose().popMatrix();
    }

    private DriveTotals getDriveTotals() {
        long iStored = 0, iCap = 0, fStored = 0, fCap = 0;
        boolean iCreat = false, hasI = false, fCreat = false, hasF = false;
        for (int i = 0; i < 8; i++) {
            ItemStack stack = this.menu.getSlot(i).getItem();
            if (stack.getItem() instanceof StorageDiskItem d) {
                hasI = true;
                DiskStats s = stack.getOrDefault(ModDataComponents.DISK_STATS.get(), new DiskStats(0, d.getCapacity()));
                iStored += s.storedCount();
                if (s.capacity() == Integer.MAX_VALUE) iCreat = true; else iCap += s.capacity();
            } else if (stack.getItem() instanceof FluidStorageDiskItem fd) {
                hasF = true;
                FluidDiskStats s = stack.getOrDefault(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(0L, fd.getCapacityMb()));
                fStored += s.storedMb();
                if (s.capacityMb() >= Long.MAX_VALUE / 2) fCreat = true; else fCap += s.capacityMb();
            }
        }
        return new DriveTotals(new CapacityTotals(iStored, iCap, iCreat), new CapacityTotals(fStored, fCap, fCreat), hasI, hasF);
    }

    private record CapacityTotals(long stored, long capacity, boolean hasCreative) {}
    private record DriveTotals(CapacityTotals items, CapacityTotals fluids, boolean hasItems, boolean hasFluids) {
        boolean hasBoth() { return hasItems && hasFluids; }
    }
}
