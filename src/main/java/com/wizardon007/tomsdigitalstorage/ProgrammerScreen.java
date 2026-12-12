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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ProgrammerScreen extends AbstractContainerScreen<ProgrammerMenu> {
    private Button modeBtn;
    private Button tagSubstBtn;
    private Button encodeBtn;
    private Button clearBtn;

    // Inline Amount Editor state (middle-click any item or fluid slot in Processing mode)
    private boolean editingAmount = false;
    private boolean editingFluid = false;
    private boolean editingOutput = false;
    private int editingSlotIndex = 0;
    private EditBox amountBox;
    private final List<Button> popupButtons = new ArrayList<>();

    public ProgrammerScreen(ProgrammerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 224, 192);
        this.inventoryLabelX = 32;
        this.inventoryLabelY = 99;
    }

    public static int getFluidSlotX(boolean isOut, int idx) {
        return isOut ? 198 : (162 + (idx % 2) * 18);
    }

    public static int getFluidSlotY(boolean isOut, int idx) {
        return isOut ? (42 + idx * 18) : (42 + (idx / 2) * 18);
    }
    @Override
    protected void init() {
        super.init();
        int left = this.leftPos, top = this.topPos;
        this.modeBtn = addRenderableWidget(Button.builder(getModeLabel(), b -> {
            ProgrammerActionPayload.sendToggleMode(!this.menu.isProcessingMode());
        }).bounds(left + 124, top + 6, 70, 14).build());
        this.tagSubstBtn = addRenderableWidget(Button.builder(getTagSubstLabel(), b -> {
            ProgrammerActionPayload.sendToggleTagSubst(!this.menu.isAllowTagSubstitution());
        }).bounds(left + 7, top + 82, 58, 15).build());
        this.encodeBtn = addRenderableWidget(Button.builder(Component.literal("Encode"), b -> {
            ProgrammerActionPayload.sendEncode();
        }).bounds(left + 132, top + 82, 46, 15).build());
        this.clearBtn = addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
            ProgrammerActionPayload.sendClear();
        }).bounds(left + 180, top + 82, 36, 15).build());

        this.amountBox = new EditBox(this.font, left + 72, top + 46, 80, 16, Component.literal("Amount"));
        this.amountBox.setMaxLength(8);
        this.amountBox.setFilter(s -> s.matches("\\d*"));
        this.amountBox.visible = false;
        this.addRenderableWidget(this.amountBox);
        rebuildPopupButtons();
    }

    private void rebuildPopupButtons() {
        for (Button b : popupButtons) removeWidget(b);
        popupButtons.clear();
        if (!editingAmount) return;
        int left = this.leftPos, top = this.topPos;
        int[] steps = editingFluid ? new int[]{-1000, -100, 100, 1000} : new int[]{-64, -10, 10, 64};
        for (int i = 0; i < 4; i++) {
            final int delta = steps[i];
            String lbl = (delta > 0 ? "+" : "") + delta;
            Button stepBtn = addRenderableWidget(Button.builder(Component.literal(lbl), b -> adjustPopupAmount(delta))
                .bounds(left + 44 + i * 35, top + 65, 33, 14).build());
            popupButtons.add(stepBtn);
        }
        popupButtons.add(addRenderableWidget(Button.builder(Component.literal("Set"), b -> applyAmountEditor())
            .bounds(left + 72, top + 82, 38, 14).build()));
        popupButtons.add(addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> closeAmountEditor())
            .bounds(left + 114, top + 82, 42, 14).build()));
    }

    private void adjustPopupAmount(int delta) {
        int cur = 0;
        try { cur = Integer.parseInt(amountBox.getValue()); } catch (NumberFormatException ignored) {}
        int max = editingFluid ? 10000000 : 999999;
        amountBox.setValue(String.valueOf(Math.max(1, Math.min(max, cur + delta))));
    }

    private void openAmountEditor(boolean isFluid, boolean isOutput, int slotIdx, int currentAmt) {
        this.editingAmount = true;
        this.editingFluid = isFluid;
        this.editingOutput = isOutput;
        this.editingSlotIndex = slotIdx;
        this.amountBox.setValue(String.valueOf(Math.max(1, currentAmt)));
        this.amountBox.visible = true;
        if (this.tagSubstBtn != null) this.tagSubstBtn.visible = false;
        if (this.encodeBtn != null) this.encodeBtn.visible = false;
        if (this.clearBtn != null) this.clearBtn.visible = false;
        this.setFocused(this.amountBox);
        this.amountBox.setFocused(true);
        rebuildPopupButtons();
    }

    private void closeAmountEditor() {
        this.editingAmount = false;
        this.amountBox.visible = false;
        this.amountBox.setFocused(false);
        if (this.tagSubstBtn != null) this.tagSubstBtn.visible = true;
        if (this.encodeBtn != null) this.encodeBtn.visible = true;
        if (this.clearBtn != null) this.clearBtn.visible = true;
        rebuildPopupButtons();
    }

    private void applyAmountEditor() {
        int val = 0;
        try { val = Integer.parseInt(amountBox.getValue()); } catch (NumberFormatException ignored) {}
        if (val > 0) {
            if (editingFluid) {
                FluidStack cur = editingOutput ? menu.getFluidOutput(editingSlotIndex) : menu.getFluidInput(editingSlotIndex);
                if (!cur.isEmpty()) ProgrammerActionPayload.sendSetFluidSlot(editingOutput, editingSlotIndex, cur.copyWithAmount(Math.min(10000000, val)));
            } else {
                ProgrammerActionPayload.sendSetItemAmount(editingOutput, editingSlotIndex, Math.min(999999, val));
            }
        }
        closeAmountEditor();
    }
    private Component getTagSubstLabel() {
        return Component.literal(this.menu.isAllowTagSubstitution() ? "#Tags: ON" : "#Tags: OFF")
            .withStyle(this.menu.isAllowTagSubstitution() ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }
    private Component getModeLabel() {
        return Component.literal(this.menu.isProcessingMode() ? "Processing" : "Assembly");
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.modeBtn != null) this.modeBtn.setMessage(getModeLabel());
        if (this.tagSubstBtn != null) this.tagSubstBtn.setMessage(getTagSubstLabel());
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractMenuBackground(graphics);
        int left = this.leftPos, top = this.topPos;
        ModGuiHelper.drawRoundedPanel(graphics, left, top, this.imageWidth, this.imageHeight);

        if (this.menu.isProcessingMode()) {
            for (int i = 0; i < ProgrammerMenu.INPUT_SLOTS; i++) {
                drawSlotBox(graphics, left + 7 + (i % 6) * 18, top + 21 + (i / 6) * 18);
            }
            graphics.text(this.font, "→", left + 118, top + 44, 0xFF404040, false);
            for (int i = 0; i < ProgrammerMenu.OUTPUT_SLOTS; i++) {
                drawSlotBox(graphics, left + 131, top + 21 + i * 18);
            }
            for (int i = 0; i < ProgrammerMenu.FLUID_IN_SLOTS; i++) {
                drawFluidSlotBox(graphics, left + getFluidSlotX(false, i), top + getFluidSlotY(false, i), this.menu.getFluidInput(i), "IN" + (i + 1));
            }
            for (int i = 0; i < ProgrammerMenu.FLUID_OUT_SLOTS; i++) {
                drawFluidSlotBox(graphics, left + getFluidSlotX(true, i), top + getFluidSlotY(true, i), this.menu.getFluidOutput(i), "OUT" + (i + 1));
            }
        } else {
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    drawSlotBox(graphics, left + 33 + c * 18, top + 21 + r * 18);
                }
            }
            graphics.text(this.font, "→", left + 98, top + 44, 0xFF404040, false);
            drawSlotBox(graphics, left + 121, top + 39);
        }

        // Punch Card Slot
        drawSlotBox(graphics, left + 198, top + 19);

        // Player Inventory & Hotbar
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) drawSlotBox(graphics, left + 31 + c * 18, top + 109 + r * 18);
        }
        for (int c = 0; c < 9; c++) drawSlotBox(graphics, left + 31 + c * 18, top + 167);
    }
    private void drawFluidSlotBox(GuiGraphicsExtractor graphics, int x, int y, FluidStack fluid, String tag) {
        drawSlotBox(graphics, x, y);
        graphics.fill(x, y, x + 18, y + 1, 0xFF3182CE);
        graphics.fill(x, y + 17, x + 18, y + 18, 0xFF3182CE);
        if (!fluid.isEmpty()) {
            Fluid f = fluid.getFluid();
            var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(f.defaultFluidState());
            TextureAtlasSprite sprite = model.stillMaterial().sprite();
            int tint = f.isSame(Fluids.WATER) ? 0xFF3F76E4 : (model.tintSource() != null
                ? (0xFF000000 | model.tintSource().color(f.defaultFluidState().createLegacyBlock())) : 0xFFFFFFFF);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x + 1, y + 1, 16, 16, tint);
            String label = formatFluidAmount(fluid.getAmount());
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + 17, y + 11);
            graphics.pose().scale(0.55f, 0.55f);
            graphics.text(this.font, label, -this.font.width(label), 0, 0xFFFFFFFF, true);
            graphics.pose().popMatrix();
        } else {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + 9, y + 6);
            graphics.pose().scale(0.5f, 0.5f);
            graphics.text(this.font, tag, -this.font.width(tag) / 2, 0, 0xFF4A5568, false);
            graphics.pose().popMatrix();
        }
    }

    private static String formatFluidAmount(int mb) {
        if (mb >= 1000000) return (mb / 1000000) + "kB";
        if (mb >= 1000 && mb % 1000 == 0) return (mb / 1000) + "B";
        if (mb >= 10000) return (mb / 1000) + "B";
        return mb + "m";
    }

    private static String formatItemCount(int count) {
        if (count >= 100000) return (count / 1000) + "k";
        if (count >= 10000) return String.format("%.1fk", count / 1000.0);
        return String.valueOf(count);
    }

    private static void drawSlotBox(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        graphics.fill(x, y, x + 17, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + 17, 0xFF373737);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }
    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (editingAmount) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                applyAmountEditor();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                closeAmountEditor();
                return true;
            }
            if (this.amountBox.keyPressed(event)) return true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean doubleClick) {
        if (editingAmount) {
            return super.mouseClicked(event, doubleClick);
        }
        if (this.menu.isProcessingMode()) {
            double mx = event.x(), my = event.y();
            int btn = event.button();
            boolean openEditor = (btn == 2) || (btn == 0 && Minecraft.getInstance().hasShiftDown());

            // Check 4 Fluid Inputs & 2 Fluid Outputs
            for (int i = 0; i < ProgrammerMenu.FLUID_IN_SLOTS; i++) {
                int fx = leftPos + getFluidSlotX(false, i), fy = topPos + getFluidSlotY(false, i);
                if (mx >= fx && mx < fx + 18 && my >= fy && my < fy + 18) {
                    if (openEditor && !menu.getFluidInput(i).isEmpty()) openAmountEditor(true, false, i, menu.getFluidInput(i).getAmount());
                    else handleFluidSlotClick(false, i, btn);
                    return true;
                }
            }
            for (int i = 0; i < ProgrammerMenu.FLUID_OUT_SLOTS; i++) {
                int fx = leftPos + getFluidSlotX(true, i), fy = topPos + getFluidSlotY(true, i);
                if (mx >= fx && mx < fx + 18 && my >= fy && my < fy + 18) {
                    if (openEditor && !menu.getFluidOutput(i).isEmpty()) openAmountEditor(true, true, i, menu.getFluidOutput(i).getAmount());
                    else handleFluidSlotClick(true, i, btn);
                    return true;
                }
            }

            // Middle-click / Shift-click on any Item Input (0..17) or Item Output (18..20) opens Amount Editor
            if (openEditor && this.hoveredSlot != null && this.hoveredSlot.index >= 0 && this.hoveredSlot.index < 21 && this.hoveredSlot.hasItem()) {
                boolean isOut = this.hoveredSlot.index >= 18;
                int localIdx = isOut ? (this.hoveredSlot.index - 18) : this.hoveredSlot.index;
                int cur = isOut ? menu.getDisplayOutputCount(localIdx) : menu.getDisplayInputCount(localIdx);
                openAmountEditor(false, isOut, localIdx, cur);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
    private void handleFluidSlotClick(boolean isOutput, int slotIdx, int button) {
        ItemStack carried = this.menu.getCarried();
        FluidStack cur = isOutput ? this.menu.getFluidOutput(slotIdx) : this.menu.getFluidInput(slotIdx);
        if (carried.isEmpty()) {
            if (button == 1 && !cur.isEmpty()) {
                int next = cur.getAmount() - 1000;
                ProgrammerActionPayload.sendSetFluidSlot(isOutput, slotIdx, next > 0 ? cur.copyWithAmount(next) : FluidStack.EMPTY);
            } else {
                ProgrammerActionPayload.sendSetFluidSlot(isOutput, slotIdx, FluidStack.EMPTY);
            }
            return;
        }
        Fluid f = FluidHopperBlockEntity.extractFluidFromFilterItem(carried);
        if (f != null && f != Fluids.EMPTY) {
            int amt = (button == 1 && !cur.isEmpty() && cur.getFluid() == f) ? Math.min(10000000, cur.getAmount() + 1000) : 1000;
            ProgrammerActionPayload.sendSetFluidSlot(isOutput, slotIdx, new FluidStack(f, amt));
        }
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (this.menu.isProcessingMode()) {
            for (int i = 0; i < 21; i++) {
                Slot s = this.menu.slots.get(i);
                if (!s.hasItem() || s.x < 0) continue;
                int exact = (i < 18) ? menu.getDisplayInputCount(i) : menu.getDisplayOutputCount(i - 18);
                if (exact > 64) {
                    String lbl = formatItemCount(exact);
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(leftPos + s.x + 16, topPos + s.y + 9);
                    graphics.pose().scale(0.6f, 0.6f);
                    graphics.text(this.font, lbl, -this.font.width(lbl), 0, 0xFF55FF55, true);
                    graphics.pose().popMatrix();
                }
            }
        }
        if (this.menu.isAllowTagSubstitution()) {
            int maxIn = this.menu.isProcessingMode() ? 18 : 9;
            for (int i = 0; i < maxIn; i++) {
                Slot s = this.menu.slots.get(this.menu.isProcessingMode() ? i : (58 + i));
                if (!s.hasItem() || PunchCardData.resolvePrimaryTag(s.getItem()).isEmpty()) continue;
                graphics.pose().pushMatrix();
                graphics.pose().translate(leftPos + s.x + 1, topPos + s.y + 1);
                graphics.pose().scale(0.65f, 0.65f);
                graphics.text(this.font, "#", 0, 0, 0xFFFFD700, true);
                graphics.pose().popMatrix();
            }
        }

        if (editingAmount) {
            int px = leftPos + 38, py = topPos + 30, pw = 148, ph = 72;
            graphics.fill(px - 2, py - 2, px + pw + 2, py + ph + 2, 0xFF000000);
            graphics.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFFC6C6C6);
            graphics.fill(px - 1, py - 1, px + pw, py, 0xFFFFFFFF);
            graphics.fill(px - 1, py - 1, px, py + ph, 0xFFFFFFFF);
            graphics.fill(px, py + ph, px + pw + 1, py + ph + 1, 0xFF555555);
            graphics.fill(px + pw, py, px + pw + 1, py + ph + 1, 0xFF555555);
            String title = editingFluid ? "Fluid Amount (mB)" : "Item Count";
            graphics.text(this.font, title, px + (pw - this.font.width(title)) / 2, py + 5, 0xFF404040, false);
            this.amountBox.extractRenderState(graphics, mouseX, mouseY, partialTick);
            for (Button b : popupButtons) {
                b.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
            return;
        }

        if (this.menu.isProcessingMode()) {
            for (int i = 0; i < ProgrammerMenu.FLUID_IN_SLOTS; i++) {
                int fx = leftPos + getFluidSlotX(false, i), fy = topPos + getFluidSlotY(false, i);
                if (mouseX >= fx && mouseX < fx + 18 && mouseY >= fy && mouseY < fy + 18) {
                    renderFluidTooltip(graphics, mouseX, mouseY, menu.getFluidInput(i), "Fluid Input #" + (i + 1));
                    return;
                }
            }
            for (int i = 0; i < ProgrammerMenu.FLUID_OUT_SLOTS; i++) {
                int fx = leftPos + getFluidSlotX(true, i), fy = topPos + getFluidSlotY(true, i);
                if (mouseX >= fx && mouseX < fx + 18 && mouseY >= fy && mouseY < fy + 18) {
                    renderFluidTooltip(graphics, mouseX, mouseY, menu.getFluidOutput(i), "Fluid Output #" + (i + 1));
                    return;
                }
            }
        }
        if (this.menu.isProcessingMode() && this.hoveredSlot != null && this.hoveredSlot.index >= 0 && this.hoveredSlot.index < 21 && this.hoveredSlot.hasItem()) {
            int exact = (this.hoveredSlot.index < 18)
                ? menu.getDisplayInputCount(this.hoveredSlot.index)
                : menu.getDisplayOutputCount(this.hoveredSlot.index - 18);
            if (exact > 64) {
                List<Component> lines = new ArrayList<>(this.getTooltipFromContainerItem(this.hoveredSlot.getItem()));
                lines.add(Component.literal("Count: " + exact).withStyle(ChatFormatting.GREEN));
                lines.add(Component.literal("Middle-Click / Shift-Click to edit").withStyle(ChatFormatting.DARK_GRAY));
                graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                return;
            }
        }
        if (this.menu.isAllowTagSubstitution() && this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            int idx = this.hoveredSlot.index;
            boolean isInputSlot = (this.menu.isProcessingMode() && idx >= 0 && idx < 18) || (!this.menu.isProcessingMode() && idx >= 58 && idx <= 66);
            if (isInputSlot) {
                String tag = PunchCardData.resolvePrimaryTag(this.hoveredSlot.getItem());
                if (!tag.isEmpty()) {
                    List<Component> lines = new ArrayList<>(this.getTooltipFromContainerItem(this.hoveredSlot.getItem()));
                    lines.add(Component.literal("Accepts Tag: #" + tag).withStyle(ChatFormatting.GOLD));
                    graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                    return;
                }
            }
        }
        this.extractTooltip(graphics, mouseX, mouseY);
    }

    private void renderFluidTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, FluidStack fluid, String header) {
        List<Component> lines = new ArrayList<>();
        if (fluid.isEmpty()) {
            lines.add(Component.literal(header + ": Empty").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Drop fluid from JEI or click with bucket").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            lines.add(Component.literal(header + ": ").withStyle(ChatFormatting.GRAY).append(fluid.getHoverName().copy().withStyle(ChatFormatting.AQUA)));
            lines.add(Component.literal("Amount: " + fluid.getAmount() + " mB").withStyle(ChatFormatting.WHITE));
            lines.add(Component.literal("Middle-Click / Shift-Click to set mB").withStyle(ChatFormatting.GOLD));
            lines.add(Component.literal("Left-Click to clear, Right-Click +/- 1,000 mB").withStyle(ChatFormatting.DARK_GRAY));
        }
        graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
    }
}
