package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import java.util.*;

public class DiskDriveScreen extends AbstractContainerScreen<DiskDriveMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/disk_drive.png");
    private static final String[] PRIORITY_NAMES = { "Lowest", "Low", "Normal", "High", "Highest" };
    private static final int BAR_X = 22, BAR_Y = 18, BAR_WIDTH = 24, BAR_HEIGHT = 70;

    private record BarColumn(int kind, int relX, int width, CapacityTotals totals) {} // 0=item, 1=fluid, 2=chem

    public DiskDriveScreen(DiskDriveMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 188);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos, y = this.topPos;
        this.addRenderableWidget(Button.builder(Component.literal("-"), _ -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0)).bounds(x + 123, y + 33, 20, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), _ -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 1)).bounds(x + 147, y + 33, 20, 16).build());
    }

    private List<BarColumn> getColumns() {
        DriveTotals t = getDriveTotals();
        List<int[]> active = new ArrayList<>();
        if (t.hasItems() || (!t.hasFluids() && !t.hasChemicals())) active.add(new int[]{0});
        if (t.hasFluids()) active.add(new int[]{1});
        if (t.hasChemicals()) active.add(new int[]{2});
        int n = active.size();
        List<BarColumn> cols = new ArrayList<>(n);
        if (n == 1) {
            int k = active.get(0)[0];
            cols.add(new BarColumn(k, 0, BAR_WIDTH, k == 0 ? t.items() : (k == 1 ? t.fluids() : t.chemicals())));
        } else if (n == 2) {
            int k0 = active.get(0)[0], k1 = active.get(1)[0];
            cols.add(new BarColumn(k0, 0, 11, k0 == 0 ? t.items() : (k0 == 1 ? t.fluids() : t.chemicals())));
            cols.add(new BarColumn(k1, 13, 11, k1 == 0 ? t.items() : (k1 == 1 ? t.fluids() : t.chemicals())));
        } else {
            cols.add(new BarColumn(0, 0, 7, t.items()));
            cols.add(new BarColumn(1, 8, 8, t.fluids()));
            cols.add(new BarColumn(2, 17, 7, t.chemicals()));
        }
        return cols;
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos, y = this.topPos;
        ModGuiHelper.drawRoundedPanel(graphics, x, y, this.imageWidth, this.imageHeight);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 4, y + 4, 4, 4, this.imageWidth - 8, this.imageHeight - 8, 256, 256);

        List<BarColumn> cols = getColumns();
        for (int i = 0; i < cols.size(); i++) {
            BarColumn c = cols.get(i);
            drawColumnFill(graphics, x + BAR_X + c.relX(), y + BAR_Y, c.width(), BAR_HEIGHT, c.totals(), c.kind());
            drawNotches(graphics, x + BAR_X + c.relX(), y + BAR_Y, c.width(), BAR_HEIGHT);
            if (i + 1 < cols.size()) {
                int sepX = x + BAR_X + c.relX() + c.width();
                int nextX = x + BAR_X + cols.get(i + 1).relX();
                graphics.fill(sepX, y + BAR_Y, nextX, y + BAR_Y + BAR_HEIGHT, 0xFF181A1E);
            }
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!this.menu.isOnline()) {
            String status = "Offline";
            int badgeW = this.font.width(status) + 8;
            int bx = this.imageWidth - badgeW - 7, by = 5;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
            graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
            graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
        }
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(this.font, Component.literal("Priority"), 126, 22, 0xFF404040, false);
        int idx = Math.max(0, Math.min(4, this.menu.getPriority()));
        String prioText = PRIORITY_NAMES[idx];
        graphics.text(this.font, Component.literal(prioText), 145 - (this.font.width(prioText) / 2), 57, 0xFFE8ECEF, true);

        List<BarColumn> cols = getColumns();
        float scale = cols.size() == 1 ? 0.75f : (cols.size() == 2 ? 0.55f : 0.42f);
        for (BarColumn c : cols) {
            drawColumnPercent(graphics, BAR_X + c.relX() + (c.width() / 2.0f), BAR_Y + (BAR_HEIGHT / 2.0f), scale, c.totals());
        }
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);
        int relX = mouseX - this.leftPos, relY = mouseY - this.topPos;
        if (relX >= BAR_X && relX < BAR_X + BAR_WIDTH && relY >= BAR_Y && relY < BAR_Y + BAR_HEIGHT) {
            List<BarColumn> cols = getColumns();
            BarColumn hit = cols.get(cols.size() - 1);
            for (BarColumn c : cols) {
                if (relX < BAR_X + c.relX() + c.width()) { hit = c; break; }
            }
            CapacityTotals col = hit.totals();
            String unit = hit.kind() == 0 ? " Items" : " Buckets";
            String capText = (col.hasCreative() ? "∞" : (hit.kind() == 0 ? String.format("%,d", col.capacity()) : FluidStorageDiskItem.formatBuckets(col.capacity()))) + unit;
            String storedText = hit.kind() == 0 ? String.format("%,d", col.stored()) : FluidStorageDiskItem.formatBuckets(col.stored());
            Component header = switch (hit.kind()) {
                case 1 -> Component.literal("Fluid Capacity").withStyle(ChatFormatting.AQUA);
                case 2 -> Component.literal("Chemical Capacity").withStyle(ChatFormatting.LIGHT_PURPLE);
                default -> Component.literal("Item Capacity").withStyle(ChatFormatting.GREEN);
            };
            graphics.setComponentTooltipForNextFrame(this.font, List.of(header, Component.translatable("tooltip.tomsdigitalstorage.stored", storedText, capText)), mouseX, mouseY);
        }
    }

    private static void drawColumnFill(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh, CapacityTotals col, int kind) {
        if (col.hasCreative()) {
            graphics.fill(bx, by, bx + bw, by + bh, 0xFF8E24AA);
        } else if (col.capacity() > 0) {
            float ratio = Math.min(1.0f, (float) col.stored() / col.capacity());
            int filledHeight = Math.round(bh * ratio);
            int base = kind == 0 ? 0xFF43A047 : (kind == 1 ? 0xFF1E88E5 : 0xFFC026D3);
            int color = ratio >= 1.0f ? 0xFFE53935 : (ratio >= 0.75f ? 0xFFFB8C00 : base);
            graphics.fill(bx, by + (bh - filledHeight), bx + bw, by + bh, color);
        }
    }

    private static void drawNotches(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh) {
        int notchDark = 0x88181A1E;
        int edge = Math.max(1, Math.min(3, bw / 4)), mid = Math.max(2, Math.min(4, bw / 3));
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
        long iStored = 0, iCap = 0, fStored = 0, fCap = 0, cStored = 0, cCap = 0;
        boolean iCreat = false, hasI = false, fCreat = false, hasF = false, cCreat = false, hasC = false;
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
} else if (stack.getItem() instanceof ChemicalStorageDiskItem cd) {
hasC = true;
ChemicalDiskStats s = stack.getOrDefault(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(0L, cd.getCapacityMb()));
cStored += s.storedMb();
if (s.capacityMb() >= Long.MAX_VALUE / 2) cCreat = true; else cCap += s.capacityMb();
}
}
return new DriveTotals(new CapacityTotals(iStored, iCap, iCreat), new CapacityTotals(fStored, fCap, fCreat), new CapacityTotals(cStored, cCap, cCreat), hasI, hasF, hasC);
}
private record CapacityTotals(long stored, long capacity, boolean hasCreative) {}
private record DriveTotals(CapacityTotals items, CapacityTotals fluids, CapacityTotals chemicals, boolean hasItems, boolean hasFluids, boolean hasChemicals) {}
}
