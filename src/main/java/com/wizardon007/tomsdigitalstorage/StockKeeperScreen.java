package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class StockKeeperScreen extends AbstractContainerScreen<StockKeeperMenu> {
    public static final int SLOT_X0 = 8;
    public static final int SLOT_Y0 = 30;

    private static StockKeeperSyncPayload latestSync = null;

    private boolean modalOpen = false;
    private int modalSlot = -1;
    private boolean modalEnabled = false;
    private EditBox targetBox;
    private EditBox batchBox;
    private Button toggleBtn;
    private Button saveBtn;
    private Button cancelBtn;

    public StockKeeperScreen(StockKeeperMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 152);
        this.inventoryLabelY = 59;
    }

    public static void updateClientSnapshot(StockKeeperSyncPayload payload) {
        latestSync = payload;
    }

    private StockKeeperSyncPayload getActiveSnapshot() {
        if (latestSync != null && latestSync.pos().equals(this.menu.getBlockEntity().getBlockPos())) {
            return latestSync;
        }
        return null;
    }

    private StockKeeperSyncPayload.SlotSnapshot getSlotSnapshot(int index) {
        StockKeeperSyncPayload snap = getActiveSnapshot();
        if (snap != null && index >= 0 && index < snap.slots().size()) {
            return snap.slots().get(index);
        }
        StockKeeperBlockEntity.StockEntry e = this.menu.getBlockEntity().getEntry(index);
        return new StockKeeperSyncPayload.SlotSnapshot(
            e.item, e.fluid, e.targetAmount, e.batchSize, e.enabled, e.status, e.currentStock, e.errorDetail
        );
    }

    private boolean isNetworkOnline() {
        StockKeeperSyncPayload snap = getActiveSnapshot();
        return snap != null ? snap.online() : this.menu.getBlockEntity().isOnline();
    }

    @Override
    protected void init() {
        super.init();

        int mw = 212;
        int mh = 186;
        int mx = (this.width - mw) / 2;
        int my = (this.height - mh) / 2;

        this.targetBox = new EditBox(this.font, mx + 7, my + 39, 198, 16, Component.literal("Target Amount"));
        this.targetBox.setMaxLength(11);
        this.targetBox.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        this.addRenderableWidget(this.targetBox);

        this.batchBox = new EditBox(this.font, mx + 7, my + 90, 198, 16, Component.literal("Batch Size"));
        this.batchBox.setMaxLength(8);
        this.batchBox.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        this.addRenderableWidget(this.batchBox);

        this.toggleBtn = Button.builder(Component.literal("Status: OFF"), _ -> {
            this.modalEnabled = !this.modalEnabled;
            updateToggleLabel();
        }).bounds(mx + 7, my + 162, 86, 16).build();
        this.addRenderableWidget(this.toggleBtn);

        this.saveBtn = Button.builder(Component.literal("Save"), _ -> saveModal())
            .bounds(mx + 101, my + 162, 48, 16).build();
        this.addRenderableWidget(this.saveBtn);

        this.cancelBtn = Button.builder(Component.literal("Cancel"), _ -> closeModal())
            .bounds(mx + 153, my + 162, 52, 16).build();
        this.addRenderableWidget(this.cancelBtn);

        setModalVisible(false);
    }

    private void setModalVisible(boolean visible) {
        this.modalOpen = visible;
        if (this.targetBox != null) this.targetBox.visible = visible;
        if (this.batchBox != null) this.batchBox.visible = visible;
        if (this.toggleBtn != null) this.toggleBtn.visible = visible;
        if (this.saveBtn != null) this.saveBtn.visible = visible;
        if (this.cancelBtn != null) this.cancelBtn.visible = visible;
    }

    private void updateToggleLabel() {
        if (this.toggleBtn != null) {
            this.toggleBtn.setMessage(Component.literal(this.modalEnabled ? "Status: ON" : "Status: OFF")
                .withStyle(this.modalEnabled ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }

    private void openModal(int slot) {
        StockKeeperSyncPayload.SlotSnapshot snap = getSlotSnapshot(slot);
        if (snap.isEmpty()) return;

        this.modalSlot = slot;
        this.modalEnabled = snap.enabled();
        this.targetBox.setValue(String.valueOf(Math.max(1L, snap.targetAmount())));
        this.batchBox.setValue(String.valueOf(Math.max(1, snap.batchSize())));
        updateToggleLabel();
        setModalVisible(true);
        this.setFocused(this.targetBox);
        this.targetBox.setFocused(true);
    }

    private void closeModal() {
        this.modalSlot = -1;
        setModalVisible(false);
    }

    private void saveModal() {
        if (this.modalSlot < 0 || this.modalSlot >= StockKeeperBlockEntity.SLOT_COUNT) {
            closeModal();
            return;
        }
        long target = 64L;
        int batch = 1;
        try {
            if (!this.targetBox.getValue().isEmpty()) {
                target = Math.max(1L, Long.parseLong(this.targetBox.getValue()));
            }
        } catch (NumberFormatException ignored) {}
        try {
            if (!this.batchBox.getValue().isEmpty()) {
                batch = Math.max(1, Integer.parseInt(this.batchBox.getValue()));
            }
        } catch (NumberFormatException ignored) {}

        StockKeeperSlotPayload.sendConfigure(this.modalSlot, target, batch, this.modalEnabled);
        closeModal();
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (this.modalOpen) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                saveModal();
                return true;
            }
            if (this.targetBox.keyPressed(event) || this.batchBox.keyPressed(event)) {
                return true;
            }
            return true;
        }
        return super.keyPressed(event);
    }

    private void adjustTarget(long delta) {
        long cur = 1L;
        try { if (!this.targetBox.getValue().isEmpty()) cur = Long.parseLong(this.targetBox.getValue()); } catch (NumberFormatException ignored) {}
        this.targetBox.setValue(String.valueOf(Math.max(1L, cur + delta)));
    }

    private void adjustBatch(int delta) {
        int cur = 1;
        try { if (!this.batchBox.getValue().isEmpty()) cur = Integer.parseInt(this.batchBox.getValue()); } catch (NumberFormatException ignored) {}
        this.batchBox.setValue(String.valueOf(Math.max(1, cur + delta)));
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean doubleClick) {
        if (this.modalOpen) {
            if (event.button() == 0) {
                int mw = 212, mh = 186, mx = (this.width - mw) / 2, my = (this.height - mh) / 2;
                int[] deltas = {-64, -10, -1, 1, 10, 64};
                int[] xs = {mx + 7, mx + 43, mx + 79, mx + 108, mx + 137, mx + 173};
                int[] ws = {34, 34, 27, 27, 34, 32};
                double px = event.x(), py = event.y();
                for (int i = 0; i < 6; i++) {
                    if (px >= xs[i] && px < xs[i] + ws[i] && py >= my + 58 && py < my + 74) { adjustTarget(deltas[i]); return true; }
                    if (px >= xs[i] && px < xs[i] + ws[i] && py >= my + 109 && py < my + 125) { adjustBatch(deltas[i]); return true; }
                }
            }
            return super.mouseClicked(event, doubleClick);
        }

        double mx = event.x();
        double my = event.y();
        int btn = event.button();

        for (int i = 0; i < StockKeeperBlockEntity.SLOT_COUNT; i++) {
            int sx = this.leftPos + SLOT_X0 + i * 18;
            int sy = this.topPos + SLOT_Y0;
            if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                StockKeeperSyncPayload.SlotSnapshot snap = getSlotSnapshot(i);
                if (btn == 1) {
                    if (!snap.isEmpty()) {
                        openModal(i);
                    }
                    return true;
                }
                if (btn == 0) {
                    ItemStack carried = this.menu.getCarried();
                    if (!carried.isEmpty()) {
                        if (Minecraft.getInstance().hasShiftDown()) {
                            Fluid f = FluidHopperBlockEntity.extractFluidFromFilterItem(carried);
                            if (f != Fluids.EMPTY) {
                                StockKeeperSlotPayload.sendSetFluid(i, new FluidStack(f, 1000));
                                return true;
                            }
                        }
                        StockKeeperSlotPayload.sendSetItem(i, carried);
                    } else if (!snap.isEmpty()) {
                        StockKeeperSlotPayload.sendClear(i);
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractMenuBackground(graphics);
        int left = this.leftPos;
        int top = this.topPos;

        // Standard panel background
        ModGuiHelper.drawRoundedPanel(graphics, left, top, this.imageWidth, this.imageHeight);

        // 9 Ghost Item/Fluid Slots
        for (int i = 0; i < StockKeeperBlockEntity.SLOT_COUNT; i++) {
            int sx = left + SLOT_X0 + i * 18;
            int sy = top + SLOT_Y0;
            drawSlotBox(graphics, sx, sy);

            StockKeeperSyncPayload.SlotSnapshot snap = getSlotSnapshot(i);
            if (!snap.isEmpty()) {
                // Status highlight: Green = Processing, Red = Missing Items, None = OFF or Stock Reached
if (snap.enabled()) {
if (snap.status() == StockKeeperBlockEntity.STATUS_PROCESSING) {
graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x6633DD44);
drawSlotBorder(graphics, sx, sy, 0xFF33DD44);
} else if (snap.status() == StockKeeperBlockEntity.STATUS_MISSING_ITEMS
|| snap.status() == StockKeeperBlockEntity.STATUS_OFFLINE) {
graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x66EE3333);
drawSlotBorder(graphics, sx, sy, 0xFFEE3333);
}
}
if (snap.isFluid()) {
renderFluidIcon(graphics, snap.fluid(), sx + 1, sy + 1);
} else {
graphics.item(snap.item(), sx + 1, sy + 1);
}
// Target count badge
String badge = formatCompactAmount(snap.targetAmount(), snap.isFluid());
graphics.pose().pushMatrix();
graphics.pose().translate(sx + 17, sy + 11);
graphics.pose().scale(0.55f, 0.55f);
graphics.text(this.font, badge, -this.font.width(badge), 0, snap.enabled() ? 0xFFFFFFFF : 0xFFBBBBBB, true);
graphics.pose().popMatrix();
}
}
// Player Inventory & Hotbar
for (int r = 0; r < 3; r++) {
for (int c = 0; c < 9; c++) {
drawSlotBox(graphics, left + 7 + c * 18, top + 69 + r * 18);
}
}
for (int c = 0; c < 9; c++) {
drawSlotBox(graphics, left + 7 + c * 18, top + 127);
}
}
@Override
public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
super.extractRenderState(graphics, mouseX, mouseY, partialTick);
if (this.modalOpen && this.modalSlot >= 0) {
renderConfigModal(graphics, mouseX, mouseY);
return;
}
this.extractTooltip(graphics, mouseX, mouseY);
for (int i = 0; i < StockKeeperBlockEntity.SLOT_COUNT; i++) {
int sx = this.leftPos + SLOT_X0 + i * 18;
int sy = this.topPos + SLOT_Y0;
if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
StockKeeperSyncPayload.SlotSnapshot snap = getSlotSnapshot(i);
List lines = new ArrayList<>();
if (snap.isEmpty()) {
lines.add(Component.literal("Empty Stock Slot").withStyle(ChatFormatting.GRAY));
lines.add(Component.literal("Click with an item or drag from JEI").withStyle(ChatFormatting.DARK_GRAY));
} else {
Component name = snap.isFluid() ? snap.fluid().getHoverName() : snap.item().getHoverName();
lines.add(name.copy().withStyle(ChatFormatting.WHITE));
lines.add(Component.literal("Stock: " + StockKeeperBlockEntity.formatAmount(snap.currentStock(), snap.isFluid())
+ " / " + StockKeeperBlockEntity.formatAmount(snap.targetAmount(), snap.isFluid())).withStyle(ChatFormatting.AQUA));
lines.add(Component.literal("Batch Size: " + StockKeeperBlockEntity.formatAmount(snap.batchSize(), snap.isFluid())).withStyle(ChatFormatting.GRAY));
ChatFormatting statusColor = switch (snap.status()) {
case StockKeeperBlockEntity.STATUS_PROCESSING -> ChatFormatting.GREEN;
case StockKeeperBlockEntity.STATUS_MISSING_ITEMS, StockKeeperBlockEntity.STATUS_OFFLINE -> ChatFormatting.RED;
case StockKeeperBlockEntity.STATUS_STOCK_REACHED -> ChatFormatting.YELLOW;
default -> ChatFormatting.DARK_GRAY;
};
lines.add(Component.literal(snap.errorDetail()).withStyle(statusColor));
lines.add(Component.literal("Right-click to configure | Left-click to clear").withStyle(ChatFormatting.DARK_GRAY));
}
graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
break;
}
}
}
private void renderConfigModal(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
StockKeeperSyncPayload.SlotSnapshot snap = getSlotSnapshot(this.modalSlot);
int mw = 212, mh = 186, mx = (this.width - mw) / 2, my = (this.height - mh) / 2;
ModGuiHelper.drawRoundedPanel(graphics, mx, my, mw, mh);

drawSlotBox(graphics, mx + 7, my + 6);
if (!snap.isEmpty()) {
if (snap.isFluid()) {
renderFluidIcon(graphics, snap.fluid(), mx + 8, my + 7);
graphics.text(this.font, snap.fluid().getHoverName(), mx + 29, my + 11, 0xFF404040, false);
} else {
graphics.item(snap.item(), mx + 8, my + 7);
graphics.text(this.font, snap.item().getHoverName(), mx + 29, my + 11, 0xFF404040, false);
}
}
String unitSuffix = snap.isFluid() ? " (mB)" : " (items)";
graphics.text(this.font, Component.literal("Keep in Network" + unitSuffix), mx + 7, my + 28, 0xFF404040, false);
drawStepRow(graphics, mx, my + 58, mouseX, mouseY);

graphics.text(this.font, Component.literal("Batch Size" + unitSuffix), mx + 7, my + 79, 0xFF404040, false);
drawStepRow(graphics, mx, my + 109, mouseX, mouseY);

int statusColor = switch (snap.status()) {
case StockKeeperBlockEntity.STATUS_PROCESSING -> 0xFF007A1F;
case StockKeeperBlockEntity.STATUS_MISSING_ITEMS, StockKeeperBlockEntity.STATUS_OFFLINE -> 0xFFB81D13;
case StockKeeperBlockEntity.STATUS_STOCK_REACHED -> 0xFF8A5A00;
default -> 0xFF555555;
};
String detail = snap.errorDetail() == null || snap.errorDetail().isEmpty()
? (this.modalEnabled ? "Ready" : "Disabled (toggle ON to activate)")
: snap.errorDetail();
if (this.font.width(detail) > mw - 14) detail = this.font.plainSubstrByWidth(detail, mw - 20) + "...";
graphics.text(this.font, Component.literal(detail), mx + 7, my + 131, statusColor, false);

this.targetBox.extractRenderState(graphics, mouseX, mouseY, 0);
this.batchBox.extractRenderState(graphics, mouseX, mouseY, 0);
this.toggleBtn.extractRenderState(graphics, mouseX, mouseY, 0);
this.saveBtn.extractRenderState(graphics, mouseX, mouseY, 0);
this.cancelBtn.extractRenderState(graphics, mouseX, mouseY, 0);
}

private void drawStepRow(GuiGraphicsExtractor graphics, int mx, int y, int mouseX, int mouseY) {
String[] labels = {"-64", "-10", "-1", "+1", "+10", "+64"};
int[] xs = {mx + 7, mx + 43, mx + 79, mx + 108, mx + 137, mx + 173};
int[] ws = {34, 34, 27, 27, 34, 32};
for (int i = 0; i < 6; i++) {
int x = xs[i], w = ws[i], h = 16;
boolean hov = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
int fill = hov ? 0xFF8B8B8B : 0xFF757575;
graphics.fill(x, y, x + w, y + h, 0xFF000000);
graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
graphics.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFFAFAFAF);
graphics.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFFAFAFAF);
graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF454545);
graphics.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, 0xFF454545);
graphics.text(this.font, Component.literal(labels[i]), x + (w - this.font.width(labels[i])) / 2, y + 4, 0xFFFFFFFF, true);
}
}
@Override
protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
super.extractLabels(graphics, mouseX, mouseY);
graphics.text(this.font, Component.literal("Right-click slot to configure").withStyle(ChatFormatting.DARK_GRAY), 8, 19, 0xFF404040, false);
if (!isNetworkOnline()) {
String status = "Offline";
int badgeW = this.font.width(status) + 8;
int bx = this.imageWidth - badgeW - 7;
int by = 5;
graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
}
}
private static void renderFluidIcon(GuiGraphicsExtractor graphics, FluidStack fluid, int x, int y) {
if (fluid.isEmpty()) return;
Fluid f = fluid.getFluid();
var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(f.defaultFluidState());
TextureAtlasSprite sprite = model.stillMaterial().sprite();
int tint = f.isSame(Fluids.WATER) ? 0xFF3F76E4 : (model.tintSource() != null
? (0xFF000000 | model.tintSource().color(f.defaultFluidState().createLegacyBlock())) : 0xFFFFFFFF);
graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 16, 16, tint);
}
private static String formatCompactAmount(long amt, boolean isFluid) {
if (isFluid) {
if (amt >= 1_000_000L) return (amt / 1_000_000L) + "kB";
if (amt >= 1000L && amt % 1000L == 0) return (amt / 1000L) + "B";
if (amt >= 10000L) return (amt / 1000L) + "B";
return amt + "m";
}
if (amt >= 1_000_000L) return (amt / 1_000_000L) + "M";
if (amt >= 1000L) return (amt / 1000L) + "k";
return String.valueOf(amt);
}
private static void drawSlotBox(GuiGraphicsExtractor graphics, int x, int y) {
graphics.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
graphics.fill(x, y, x + 17, y + 1, 0xFF373737);
graphics.fill(x, y, x + 1, y + 17, 0xFF373737);
graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
}
private static void drawSlotBorder(GuiGraphicsExtractor graphics, int x, int y, int color) {
drawSlotBorder(graphics, x, y, 18, 18, color);
}
private static void drawSlotBorder(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
graphics.fill(x, y, x + w, y + 1, color);
graphics.fill(x, y + h - 1, x + w, y + h, color);
graphics.fill(x, y, x + 1, y + h, color);
graphics.fill(x + w - 1, y, x + w, y + h, color);
}
}
