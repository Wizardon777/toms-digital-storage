package com.wizardon007.tomsdigitalstorage;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class XpStorageUnitScreen extends AbstractContainerScreen<XpStorageUnitMenu> {

    public XpStorageUnitScreen(XpStorageUnitMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 176);
        this.inventoryLabelY = 82;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        addRenderableWidget(Button.builder(Component.literal("+1 Lvl"), b ->
            XpStorageActionPayload.send(XpStorageActionPayload.DEPOSIT_1_LVL)
        ).bounds(left + 8, top + 44, 50, 16)
         .tooltip(Tooltip.create(Component.literal("Deposit 1 Level into storage")))
         .build());

        addRenderableWidget(Button.builder(Component.literal("+10 Lvl"), b ->
            XpStorageActionPayload.send(XpStorageActionPayload.DEPOSIT_10_LVL)
        ).bounds(left + 62, top + 44, 52, 16)
         .tooltip(Tooltip.create(Component.literal("Deposit 10 Levels into storage")))
         .build());

        addRenderableWidget(Button.builder(Component.literal("Store All"), b ->
            XpStorageActionPayload.send(XpStorageActionPayload.DEPOSIT_ALL)
        ).bounds(left + 118, top + 44, 50, 16)
         .tooltip(Tooltip.create(Component.literal("Deposit all player XP into storage")))
         .build());

        addRenderableWidget(Button.builder(Component.literal("-1 Lvl"), b ->
            XpStorageActionPayload.send(XpStorageActionPayload.WITHDRAW_1_LVL)
        ).bounds(left + 8, top + 63, 50, 16)
         .tooltip(Tooltip.create(Component.literal("Withdraw 1 Level from storage")))
         .build());

        addRenderableWidget(Button.builder(Component.literal("-10 Lvl"), b ->
            XpStorageActionPayload.send(XpStorageActionPayload.WITHDRAW_10_LVL)
        ).bounds(left + 62, top + 63, 52, 16)
         .tooltip(Tooltip.create(Component.literal("Withdraw 10 Levels from storage")))
         .build());

        addRenderableWidget(Button.builder(Component.literal("Take All"), b ->
            XpStorageActionPayload.send(XpStorageActionPayload.WITHDRAW_ALL)
        ).bounds(left + 118, top + 63, 50, 16)
         .tooltip(Tooltip.create(Component.literal("Withdraw all stored XP")))
         .build());
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractMenuBackground(graphics);
        int left = this.leftPos;
        int top = this.topPos;

        ModGuiHelper.drawRoundedPanel(graphics, left, top, this.imageWidth, this.imageHeight);

        int bx = left + 8, by = top + 20, bw = 134, bh = 20;
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF373737);
graphics.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, 0xFF1A2218);
long xp = menu.getStoredXp();
long maxXp = menu.getMaxXp();
float ratio = maxXp > 0L ? Math.min(1.0f, (float) xp / (float) maxXp) : 0.0f;
int fillW = (int) ((bw - 2) * ratio);
if (fillW > 0) {
graphics.fill(bx + 1, by + 1, bx + 1 + fillW, by + bh - 1, 0xFF43B82A);
graphics.fill(bx + 1, by + 1, bx + 1 + fillW, by + 4, 0xFF7CE83A);
graphics.fill(bx + 1, by + bh - 3, bx + 1 + fillW, by + bh - 1, 0xFF287A18);
}
drawSlotBg(graphics, left + 147, top + 21);
if (!this.menu.getSlot(0).hasItem()) {
    graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/auto_pickup_upgrade.png"), left + this.menu.getSlot(0).x, top + this.menu.getSlot(0).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
}
for (int r = 0; r < 3; r++) {
for (int c = 0; c < 9; c++) {
drawSlotBg(graphics, left + 7 + c * 18, top + 93 + r * 18);
}
}
for (int c = 0; c < 9; c++) {
drawSlotBg(graphics, left + 7 + c * 18, top + 151);
}
}
private void drawSlotBg(GuiGraphicsExtractor graphics, int x, int y) {
graphics.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
graphics.fill(x, y, x + 17, y + 1, 0xFF373737);
graphics.fill(x, y, x + 1, y + 17, 0xFF373737);
graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
}
@Override
public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
super.extractRenderState(graphics, mouseX, mouseY, partialTick);
long xp = menu.getStoredXp();
int levels = XpHelper.getLevelForXp(xp);
String line1 = String.format("Level %d (%,d XP)", levels, xp);
String line2 = String.format("Liquid XP: %,d mB", xp * XpHelper.MB_PER_XP);
int bx = this.leftPos + 8;
int by = this.topPos + 20;
int bw = 134;
graphics.pose().pushMatrix();
graphics.pose().translate(bx + bw / 2.0f, by + 3.0f);
graphics.pose().scale(0.85f, 0.85f);
graphics.text(this.font, line1, -this.font.width(line1) / 2, 0, 0xFFFFFFFF, true);
graphics.pose().popMatrix();
graphics.pose().pushMatrix();
graphics.pose().translate(bx + bw / 2.0f, by + 12.0f);
graphics.pose().scale(0.75f, 0.75f);
graphics.text(this.font, line2, -this.font.width(line2) / 2, 0, 0xFFBBFFAA, true);
graphics.pose().popMatrix();
if (this.hoveredSlot != null && this.hoveredSlot.index == 0 && !this.hoveredSlot.hasItem()) {
    graphics.setComponentTooltipForNextFrame(this.font, List.of(
        Component.literal("Upgrade Slot (Auto-Pickup Upgrade)").withStyle(ChatFormatting.GRAY)
    ), mouseX, mouseY);
} else {
    this.extractTooltip(graphics, mouseX, mouseY);
}
}
}
