package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ProcessorScreen extends AbstractContainerScreen<ProcessorMenu> {
    private Button enableBtn;
    private Button waitOutputBtn;
    private Button editNameBtn;
    private Button saveNameBtn;
    private EditBox nameBox;
    private boolean editingName = false;
    private String lastSyncedCustomName = "";

    public ProcessorScreen(ProcessorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, menu.isAdvanced() ? 212 : 176);
        this.inventoryLabelY = menu.isAdvanced() ? 118 : 82;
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
        ).bounds(left + 94, top + 44, 48, 16)
         .tooltip(Tooltip.create(Component.literal("Processing Cards: ON waits for machine output per batch; OFF continuously pushes all batches as space allows.")))
         .build());

        this.editNameBtn = addRenderableWidget(Button.builder(Component.literal("✎"), b -> beginEditingName())
            .bounds(left + 64, top + 4, 13, 12)
            .tooltip(Tooltip.create(Component.literal("Edit Processor Name")))
            .build());

        this.nameBox = new EditBox(this.font, left + 8, top + 5, 136, 12, Component.literal("Processor Name"));
        this.nameBox.setMaxLength(32);
        this.nameBox.setVisible(false);
        this.addRenderableWidget(this.nameBox);

        this.saveNameBtn = addRenderableWidget(Button.builder(Component.literal("✓"), b -> commitEditingName())
            .bounds(left + 147, top + 4, 20, 13)
            .tooltip(Tooltip.create(Component.literal("Save Name (leave empty for default)")))
            .build());
        this.saveNameBtn.visible = false;

        ProcessorBlockEntity be = this.menu.getBlockEntity();
        this.lastSyncedCustomName = be != null ? be.getCustomName() : "";
        updateHeaderButtonPositions();
    }

    private void beginEditingName() {
        this.editingName = true;
        ProcessorBlockEntity be = this.menu.getBlockEntity();
        this.nameBox.setValue(be != null ? be.getCustomName() : "");
        this.nameBox.setVisible(true);
        this.saveNameBtn.visible = true;
        this.editNameBtn.visible = false;
        this.setFocused(this.nameBox);
        this.nameBox.setFocused(true);
    }

    private void commitEditingName() {
        if (!this.editingName) return;
        String entered = this.nameBox.getValue().trim();
        this.editingName = false;
        this.nameBox.setVisible(false);
        this.nameBox.setFocused(false);
        this.saveNameBtn.visible = false;
        this.editNameBtn.visible = true;
        ProcessorBlockEntity be = this.menu.getBlockEntity();
        if (be != null) {
            be.setCustomName(entered);
            this.lastSyncedCustomName = entered;
            SetProcessorNamePayload.send(be.getBlockPos(), entered);
        }
        updateHeaderButtonPositions();
    }

    private void cancelEditingName() {
        this.editingName = false;
        this.nameBox.setVisible(false);
        this.nameBox.setFocused(false);
        this.saveNameBtn.visible = false;
        this.editNameBtn.visible = true;
        updateHeaderButtonPositions();
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (this.editingName) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                commitEditingName();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                cancelEditingName();
                return true;
            }
            this.nameBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private record TargetInfo(ItemStack icon, Component blockName) {}

    private TargetInfo getPointedTargetInfo() {
        ProcessorBlockEntity be = this.menu.getBlockEntity();
        if (be == null || this.minecraft == null || this.minecraft.level == null) return null;
        Level level = this.minecraft.level;
        BlockPos targetPos = be.getPointedInventoryPos();
        if (targetPos == null) return null;
        BlockState state = level.getBlockState(targetPos);
        ItemStack icon = new ItemStack(state.getBlock().asItem());
        Component name = state.getBlock().getName();
        BlockEntity targetBe = level.getBlockEntity(targetPos);
        if (targetBe instanceof Nameable nameable && nameable.hasCustomName()) {
            name = nameable.getCustomName();
        }
        return new TargetInfo(icon, name);
    }

    private Component getHeaderDisplayTitle(TargetInfo target) {
        ProcessorBlockEntity be = this.menu.getBlockEntity();
        if (be != null && !be.getCustomName().isEmpty()) return Component.literal(be.getCustomName());
        if (target != null) return target.blockName();
        return this.title;
    }

    private void updateHeaderButtonPositions() {
        if (this.editNameBtn == null) return;
        TargetInfo target = getPointedTargetInfo();
        Component header = getHeaderDisplayTitle(target);
        int textX = target != null && !target.icon().isEmpty() ? 22 : 8;
        int maxTextW = this.imageWidth - textX - 22;
        int renderedW = Math.min(maxTextW, this.font.width(header));
        this.editNameBtn.setX(this.leftPos + textX + renderedW + 4);
        this.editNameBtn.setY(this.topPos + 4);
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
        ProcessorBlockEntity be = this.menu.getBlockEntity();
        if (be != null && !this.editingName && !be.getCustomName().equals(this.lastSyncedCustomName)) {
            this.lastSyncedCustomName = be.getCustomName();
        }
        if (!this.editingName) updateHeaderButtonPositions();
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractMenuBackground(graphics);
        int left = this.leftPos;
        int top = this.topPos;

        ModGuiHelper.drawRoundedPanel(graphics, left, top, this.imageWidth, this.imageHeight);

        if (!this.editingName) {
            TargetInfo target = getPointedTargetInfo();
            if (target != null && !target.icon().isEmpty()) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(left + 7, top + 4);
                graphics.pose().scale(0.75f, 0.75f);
                graphics.item(target.icon(), 0, 0);
                graphics.pose().popMatrix();
            }
        }

        int rows = this.menu.isAdvanced() ? 4 : 2;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < 4; c++) {
                drawSlotBox(graphics, left + 15 + c * 18, top + 25 + r * 18);
            }
        }
        drawSlotBox(graphics, left + 147, top + 25);
        drawSlotBox(graphics, left + 147, top + 43);
        drawSlotBox(graphics, left + 147, top + 61);
        int upgBase = this.menu.isAdvanced() ? 16 : 8;
        if (!this.menu.getSlot(upgBase).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/overclock_upgrade.png"), left + this.menu.getSlot(upgBase).x, top + this.menu.getSlot(upgBase).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }
        if (!this.menu.getSlot(upgBase + 1).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/parallel_upgrade.png"), left + this.menu.getSlot(upgBase + 1).x, top + this.menu.getSlot(upgBase + 1).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }
        if (!this.menu.getSlot(upgBase + 2).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/induction_card.png"), left + this.menu.getSlot(upgBase + 2).x, top + this.menu.getSlot(upgBase + 2).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }

        int barX = left + 94, barY = top + 65, barW = 50, barH = 12;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF373737);
        int fillW = (int) ((this.menu.getProgress() / (float) this.menu.getMaxProgress()) * (barW - 2));
        if (fillW > 0) graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, 0xFF2EA8E5);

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

        int invOff = this.menu.isAdvanced() ? 36 : 0;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawSlotBox(graphics, left + 7 + c * 18, top + 93 + invOff + r * 18);
            }
        }
        for (int c = 0; c < 9; c++) {
            drawSlotBox(graphics, left + 7 + c * 18, top + 151 + invOff);
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!this.editingName) {
            TargetInfo target = getPointedTargetInfo();
            Component header = getHeaderDisplayTitle(target);
            int textX = target != null && !target.icon().isEmpty() ? 22 : 8;
            int maxW = this.imageWidth - textX - 22;
            String clipped = this.font.plainSubstrByWidth(header.getString(), maxW);
            graphics.text(this.font, Component.literal(clipped), textX, 6, 0xFF404040, false);
        }
        graphics.text(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (!this.editingName && mouseY >= this.topPos + 4 && mouseY <= this.topPos + 17
            && mouseX >= this.leftPos + 7 && mouseX < this.editNameBtn.getX()) {
            TargetInfo target = getPointedTargetInfo();
            List<Component> lines = new ArrayList<>();
            if (target != null) lines.add(Component.literal("Pointed at: " + target.blockName().getString()));
            lines.add(Component.literal("Click ✎ to set a custom Processor name"));
            graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else {
            int upgBase = this.menu.isAdvanced() ? 16 : 8;
            if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.hoveredSlot.index == upgBase) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Overclock Upgrade Slot").withStyle(ChatFormatting.GOLD),
                    Component.literal("Increases processing speed").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            } else if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.hoveredSlot.index == upgBase + 1) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Parallel Upgrade Slot").withStyle(ChatFormatting.AQUA),
                    Component.literal("Processes multiple batches simultaneously").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            } else if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.hoveredSlot.index == upgBase + 2) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Induction Card Slot").withStyle(ChatFormatting.GOLD),
                    Component.literal("Transfers FE from connected Network Energizers").withStyle(ChatFormatting.GRAY),
                    Component.literal("into the machine this Processor points at").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            } else {
                this.extractTooltip(graphics, mouseX, mouseY);
            }
        }
    }

    private static void drawSlotBox(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        graphics.fill(x, y, x + 17, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + 17, 0xFF373737);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }
}
