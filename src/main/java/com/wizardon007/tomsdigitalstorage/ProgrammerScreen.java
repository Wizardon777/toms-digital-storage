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
    private boolean draggingScrollbar = false;
    private boolean editingFluid = false;
    private boolean editingChemical = false;
    private boolean editingOutput = false;
    private int editingSlotIndex = 0;
    private EditBox amountBox;
    private final List<Button> popupButtons = new ArrayList<>();
    private boolean pickingResource = false;
    private boolean pickerOutput = false;
    private int pickerSlotIndex = 0;
    private int pickerScroll = 0;
    private EditBox pickerSearchBox;
    private Button pickerCancelBtn;
    private record PickerEntry(boolean isChem, Fluid fluid, net.minecraft.resources.Identifier chemId, String name) {}

    public ProgrammerScreen(ProgrammerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 192);
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 99;
    }

    public static int getUnifiedSlotX(boolean isOut, int visIdx) {
        return isOut ? 109 : (17 + (visIdx % 3) * 18);
    }

    public static int getUnifiedSlotY(boolean isOut, int visIdx) {
        return isOut ? (21 + visIdx * 18) : (21 + (visIdx / 3) * 18);
    }
    @Override
    protected void init() {
        super.init();
        int left = this.leftPos, top = this.topPos;
        this.modeBtn = addRenderableWidget(Button.builder(getModeLabel(), b -> {
            ProgrammerActionPayload.sendToggleMode(!this.menu.isProcessingMode());
        }).bounds(left + 98, top + 6, 70, 14).build());
        this.tagSubstBtn = addRenderableWidget(Button.builder(getTagSubstLabel(), b -> {
            ProgrammerActionPayload.sendToggleTagSubst(!this.menu.isAllowTagSubstitution());
        }).bounds(left + 8, top + 81, 72, 15).build());
        this.encodeBtn = addRenderableWidget(Button.builder(Component.literal("Encode"), b -> {
            ProgrammerActionPayload.sendEncode();
        }).bounds(left + 84, top + 81, 44, 15).build());
        this.clearBtn = addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
            ProgrammerActionPayload.sendClear();
        }).bounds(left + 130, top + 81, 38, 15).build());

        this.amountBox = new EditBox(this.font, left + 48, top + 46, 80, 16, Component.literal("Amount"));
        this.amountBox.setMaxLength(8);
        this.amountBox.setFilter(s -> s.matches("\\d*"));
        this.amountBox.visible = false;
        this.addRenderableWidget(this.amountBox);
        this.pickerSearchBox = new EditBox(this.font, left + 18, top + 20, 140, 14, Component.literal("Search"));
        this.pickerSearchBox.setMaxLength(40);
        this.pickerSearchBox.setResponder(q -> this.pickerScroll = 0);
        this.pickerSearchBox.visible = false;
        this.addRenderableWidget(this.pickerSearchBox);
        this.pickerCancelBtn = addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> closeResourcePicker())
            .bounds(left + 64, top + 114, 48, 14).build());
        this.pickerCancelBtn.visible = false;
        rebuildPopupButtons();
    }

    private void openResourcePicker(boolean isOutput, int slotIdx) {
        this.pickingResource = true;
        this.pickerOutput = isOutput;
        this.pickerSlotIndex = slotIdx;
        this.pickerScroll = 0;
        this.pickerSearchBox.setValue("");
        this.pickerSearchBox.visible = true;
        if (this.pickerCancelBtn != null) this.pickerCancelBtn.visible = true;
        if (this.tagSubstBtn != null) this.tagSubstBtn.visible = false;
        if (this.encodeBtn != null) this.encodeBtn.visible = false;
        if (this.clearBtn != null) this.clearBtn.visible = false;
        this.setFocused(this.pickerSearchBox);
        this.pickerSearchBox.setFocused(true);
    }

    private void closeResourcePicker() {
        this.pickingResource = false;
        if (this.pickerSearchBox != null) { this.pickerSearchBox.visible = false; this.pickerSearchBox.setFocused(false); }
        if (this.pickerCancelBtn != null) this.pickerCancelBtn.visible = false;
        if (this.tagSubstBtn != null) this.tagSubstBtn.visible = true;
        if (this.encodeBtn != null) this.encodeBtn.visible = true;
        if (this.clearBtn != null) this.clearBtn.visible = true;
    }

    private List<PickerEntry> getFilteredPickerEntries() {
        String q = pickerSearchBox != null ? pickerSearchBox.getValue().trim().toLowerCase(java.util.Locale.ROOT) : "";
        List<PickerEntry> out = new ArrayList<>();
        for (Fluid f : net.minecraft.core.registries.BuiltInRegistries.FLUID) {
            if (f == Fluids.EMPTY || !f.defaultFluidState().isSource()) continue;
            String name = new FluidStack(f, 1000).getHoverName().getString();
            String idStr = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(f).toString();
            if (q.isEmpty() || name.toLowerCase(java.util.Locale.ROOT).contains(q) || idStr.contains(q)) {
                out.add(new PickerEntry(false, f, null, name));
            }
        }
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            for (var cid : com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.getAllChemicalIds()) {
                String name = com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.getChemicalName(cid).getString();
                if (q.isEmpty() || name.toLowerCase(java.util.Locale.ROOT).contains(q) || cid.toString().contains(q)) {
                    out.add(new PickerEntry(true, Fluids.EMPTY, cid, name));
                }
            }
        }
        return out;
    }

    private void rebuildPopupButtons() {
        for (Button b : popupButtons) removeWidget(b);
        popupButtons.clear();
        if (!editingAmount) return;
        int left = this.leftPos, top = this.topPos;
        int[] steps = editingFluid ? new int[]{-1000, -100, -10, 10, 100, 1000} : new int[]{-64, -10, -1, 1, 10, 64};
        int[] xs = new int[]{left + 17, left + 42, left + 67, left + 89, left + 110, left + 135};
        int[] ws = new int[]{24, 24, 20, 20, 24, 24};
        for (int i = 0; i < 6; i++) {
            final int delta = steps[i];
            String lbl = (delta > 0 ? "+" : "") + delta;
            Button stepBtn = addRenderableWidget(Button.builder(Component.literal(lbl), b -> adjustPopupAmount(delta))
                .bounds(xs[i], top + 65, ws[i], 14).build());
            popupButtons.add(stepBtn);
        }
        popupButtons.add(addRenderableWidget(Button.builder(Component.literal("Set"), b -> applyAmountEditor())
            .bounds(left + 48, top + 82, 38, 14).build()));
        popupButtons.add(addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> closeAmountEditor())
            .bounds(left + 90, top + 82, 42, 14).build()));
    }

    private void adjustPopupAmount(int delta) {
        int cur = 0;
        try { cur = Integer.parseInt(amountBox.getValue()); } catch (NumberFormatException ignored) {}
        int max = editingFluid ? 10000000 : 999999;
        amountBox.setValue(String.valueOf(Math.max(1, Math.min(max, cur + delta))));
    }

    private void openAmountEditor(boolean isFluid, boolean isChem, boolean isOutput, int slotIdx, int currentAmt) { this.editingChemical = isChem; openAmountEditor(isFluid, isOutput, slotIdx, currentAmt); }
    private void openAmountEditor(boolean isFluid, boolean isOutput, int slotIdx, int currentAmt) {
        this.editingAmount = true;
        this.editingFluid = isFluid;
        if (!isFluid && !editingChemical) this.editingChemical = false;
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
            if (editingChemical) {
                ChemicalAmount cur = editingOutput ? menu.getChemicalOutput(editingSlotIndex) : menu.getChemicalInput(editingSlotIndex);
                if (!cur.isEmpty()) ProgrammerActionPayload.sendSetChemicalSlot(editingOutput, editingSlotIndex, cur.copyWithAmount(Math.min(10000000L, val)));
            } else if (editingFluid) {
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
            int base = this.menu.getScrollRow() * 3;
            for (int i = 0; i < 9; i++) {
                drawUnifiedSlotBox(graphics, left + getUnifiedSlotX(false, i), top + getUnifiedSlotY(false, i), this.menu.getFluidInput(base + i));
            }
            // Clickable & draggable scrollbar track & thumb (matching Processors GUI style)
            int sx = left + 73, sy = top + 21, sw = 12, sh = 54;
            graphics.fill(sx, sy, sx + sw, sy + sh, 0xFF373737);
            graphics.fill(sx + 1, sy + 1, sx + sw, sy + sh, 0xFFFFFFFF);
            graphics.fill(sx + 1, sy + 1, sx + sw - 1, sy + sh - 1, 0xFF8B8B8B);
            int thumbH = 15;
            int innerH = sh - 2;
            int thumbY = sy + 1 + (int) ((innerH - thumbH) * (this.menu.getScrollRow() / (float) ProgrammerMenu.MAX_SCROLL_ROW));
            int tx = sx + 1, tw = sw - 2;
            graphics.fill(tx, thumbY, tx + tw, thumbY + thumbH, 0xFFC6C6C6);
            graphics.fill(tx, thumbY, tx + tw - 1, thumbY + 1, 0xFFFFFFFF);
            graphics.fill(tx, thumbY, tx + 1, thumbY + thumbH - 1, 0xFFFFFFFF);
            graphics.fill(tx + 1, thumbY + thumbH - 1, tx + tw, thumbY + thumbH, 0xFF555555);
            graphics.fill(tx + tw - 1, thumbY + 1, tx + tw, thumbY + thumbH, 0xFF555555);
            for (int gy = thumbY + 4; gy <= thumbY + thumbH - 5; gy += 2) {
                graphics.fill(tx + 2, gy, tx + tw - 2, gy + 1, 0xFF555555);
            }

            graphics.text(this.font, "→", left + 91, top + 44, 0xFF404040, false);
            for (int i = 0; i < ProgrammerMenu.OUTPUT_SLOTS; i++) {
                drawUnifiedSlotBox(graphics, left + getUnifiedSlotX(true, i), top + getUnifiedSlotY(true, i), this.menu.getFluidOutput(i));
            }
        } else {
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    drawSlotBox(graphics, left + 17 + c * 18, top + 21 + r * 18);
                }
            }
            graphics.text(this.font, "→", left + 82, top + 44, 0xFF404040, false);
            drawSlotBox(graphics, left + 101, top + 39);
        }

        // Punch Card Slot
        drawSlotBox(graphics, left + 149, top + 21);

        // Player Inventory & Hotbar
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) drawSlotBox(graphics, left + 7 + c * 18, top + 109 + r * 18);
        }
        for (int c = 0; c < 9; c++) drawSlotBox(graphics, left + 7 + c * 18, top + 167);
    }
    private void drawUnifiedSlotBox(GuiGraphicsExtractor graphics, int x, int y, FluidStack fluid) {
        drawSlotBox(graphics, x, y);
        if (!fluid.isEmpty()) {
            graphics.fill(x, y, x + 18, y + 1, 0xFF3182CE);
            graphics.fill(x, y + 17, x + 18, y + 18, 0xFF3182CE);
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
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.menu.isProcessingMode() && !editingAmount) {
            int gx = leftPos + 17, gy = topPos + 21;
            if (mouseX >= gx && mouseX < gx + 68 && mouseY >= gy && mouseY < gy + 54) {
                int next = Math.max(0, Math.min(ProgrammerMenu.MAX_SCROLL_ROW, this.menu.getScrollRow() + (scrollY > 0 ? -1 : 1)));
                if (next != this.menu.getScrollRow()) {
                    this.menu.setScrollRow(next);
                    ProgrammerActionPayload.sendSetScroll(next);
                }
                return true;
            }
        }
        if (pickingResource) {
            int maxScroll = Math.max(0, getFilteredPickerEntries().size() - 5);
            int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
            pickerScroll = Math.max(0, Math.min(maxScroll, pickerScroll + delta));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (pickingResource) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) { closeResourcePicker(); return true; }
            if (this.pickerSearchBox.keyPressed(event)) return true;
            return true;
        }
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
        if (pickingResource) {
            int px = leftPos + 12, py = topPos + 6, pw = 152, ph = 126;
            if (event.button() == 0 && event.x() >= px + 6 && event.x() < px + pw - 6 && event.y() >= py + 36 && event.y() < py + 106) {
                int row = ((int) event.y() - (py + 36)) / 14;
                List<PickerEntry> list = getFilteredPickerEntries();
                int idx = pickerScroll + row;
                if (idx >= 0 && idx < list.size()) {
                    PickerEntry e = list.get(idx);
                    if (e.isChem()) ProgrammerActionPayload.sendSetChemicalSlot(pickerOutput, pickerSlotIndex, new ChemicalAmount(e.chemId().toString(), 1000L));
                    else ProgrammerActionPayload.sendSetFluidSlot(pickerOutput, pickerSlotIndex, new FluidStack(e.fluid(), 1000));
                    closeResourcePicker();
                    return true;
                }
            }
            if (event.x() < px || event.x() >= px + pw || event.y() < py || event.y() >= py + ph) {
                closeResourcePicker();
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }
        if (editingAmount) {
            return super.mouseClicked(event, doubleClick);
        }
        if (this.menu.isProcessingMode() && event.button() == 0) {
            int sx = leftPos + 73, sy = topPos + 21, sw = 12, sh = 54;
            if (event.x() >= sx && event.x() < sx + sw && event.y() >= sy && event.y() < sy + sh) {
                this.draggingScrollbar = true;
                updateScrollFromMouseY(event.y());
                return true;
            }
        }
        if (this.menu.isAllowTagSubstitution() && event.button() == 1 && Minecraft.getInstance().hasShiftDown() && this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            int idx = this.hoveredSlot.index;
            int inputIdx = (this.menu.isProcessingMode() && idx >= 0 && idx < 9) ? (this.menu.getScrollRow() * 3 + idx) : (!this.menu.isProcessingMode() && idx >= 58 && idx <= 66 ? (idx - 58) : -1);
            if (inputIdx >= 0 && PunchCardData.getCandidateTags(this.hoveredSlot.getItem()).size() > 1) {
                ProgrammerActionPayload.sendCycleTag(inputIdx);
                return true;
            }
        }
        if (this.menu.isProcessingMode()) {
            int slotNum = -1;
            if (this.hoveredSlot != null && ((this.hoveredSlot.index >= 0 && this.hoveredSlot.index < 9) || (this.hoveredSlot.index >= 18 && this.hoveredSlot.index < 21))) {
                slotNum = this.hoveredSlot.index;
            } else {
                for (int vis = 0; vis < 9; vis++) {
                    int sx = leftPos + getUnifiedSlotX(false, vis), sy = topPos + getUnifiedSlotY(false, vis);
                    if (event.x() >= sx - 1 && event.x() < sx + 17 && event.y() >= sy - 1 && event.y() < sy + 17) { slotNum = vis; break; }
                }
                if (slotNum < 0) {
                    for (int vis = 0; vis < 3; vis++) {
                        int sx = leftPos + getUnifiedSlotX(true, vis), sy = topPos + getUnifiedSlotY(true, vis);
                        if (event.x() >= sx - 1 && event.x() < sx + 17 && event.y() >= sy - 1 && event.y() < sy + 17) { slotNum = 18 + vis; break; }
                    }
                }
            }
            if (slotNum >= 0) {
                int btn = event.button();
                boolean isOut = slotNum >= 18;
                int localIdx = isOut ? (slotNum - 18) : (this.menu.getScrollRow() * 3 + slotNum);
                Slot targetSlot = this.menu.slots.get(slotNum);
                FluidStack curFluid = isOut ? menu.getFluidOutput(localIdx) : menu.getFluidInput(localIdx);
                ChemicalAmount curChem = isOut ? menu.getChemicalOutput(localIdx) : menu.getChemicalInput(localIdx);
                boolean openEditor = (btn == 2) || (btn == 0 && Minecraft.getInstance().hasShiftDown());

                if (openEditor) {
                    if (!curChem.isEmpty()) { openAmountEditor(false, true, isOut, localIdx, (int) Math.min(10000000L, curChem.amount())); return true; }
                    if (!curFluid.isEmpty()) { openAmountEditor(true, isOut, localIdx, curFluid.getAmount()); return true; }
                    if (targetSlot.hasItem()) {
                        openAmountEditor(false, isOut, localIdx, isOut ? menu.getDisplayOutputCount(localIdx) : menu.getDisplayInputCount(localIdx));
                        return true;
                    }
                }
                ItemStack carried = this.menu.getCarried();
                if (!carried.isEmpty()) {
                    Fluid extracted = FluidHopperBlockEntity.extractFluidFromFilterItem(carried);
                    if (extracted != null && extracted != Fluids.EMPTY) { handleFluidSlotClick(isOut, localIdx, btn); return true; }
                } else {
                    if (!curFluid.isEmpty()) { handleFluidSlotClick(isOut, localIdx, btn); return true; }
                    if (!curChem.isEmpty()) {
                        if (btn == 1) {
                            long next = curChem.amount() - 1000L;
                            ProgrammerActionPayload.sendSetChemicalSlot(isOut, localIdx, next > 0L ? curChem.copyWithAmount(next) : ChemicalAmount.EMPTY);
                        } else {
                            ProgrammerActionPayload.sendSetChemicalSlot(isOut, localIdx, ChemicalAmount.EMPTY);
                        }
                        return true;
                    }
                    if (!targetSlot.hasItem() && (btn == 0 || btn == 1)) {
                        openResourcePicker(isOut, localIdx);
                        return true;
                    }
                }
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
            int base = menu.getScrollRow() * 3;
            for (int i = 0; i < 21; i++) {
                if (i >= 9 && i < 18) continue;
                Slot s = this.menu.slots.get(i);
                if (!s.hasItem() || s.x < 0) continue;
                int exact = (i < 9) ? menu.getDisplayInputCount(base + i) : menu.getDisplayOutputCount(i - 18);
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
            for (int i = 0; i < 9; i++) {
                Slot s = this.menu.slots.get(this.menu.isProcessingMode() ? i : (58 + i));
                if (!s.hasItem() || PunchCardData.resolvePrimaryTag(s.getItem()).isEmpty()) continue;
                graphics.pose().pushMatrix();
                graphics.pose().translate(leftPos + s.x + 1, topPos + s.y + 1);
                graphics.pose().scale(0.65f, 0.65f);
                graphics.text(this.font, "#", 0, 0, 0xFFFFD700, true);
                graphics.pose().popMatrix();
            }
        }

        if (pickingResource) {
            int px = leftPos + 12, py = topPos + 6, pw = 152, ph = 126;
            ModGuiHelper.drawRoundedPanel(graphics, px, py, pw, ph);
            String title = "Select Fluid / Chemical";
            graphics.text(this.font, title, px + (pw - this.font.width(title)) / 2, py + 5, 0xFF404040, false);
            this.pickerSearchBox.extractRenderState(graphics, mouseX, mouseY, partialTick);
            List<PickerEntry> list = getFilteredPickerEntries();
            int maxScroll = Math.max(0, list.size() - 5);
            pickerScroll = Math.max(0, Math.min(maxScroll, pickerScroll));
            for (int r = 0; r < 5; r++) {
                int idx = pickerScroll + r;
                if (idx >= list.size()) break;
                PickerEntry e = list.get(idx);
                int ry = py + 36 + r * 14;
                boolean hov = mouseX >= px + 6 && mouseX < px + pw - 6 && mouseY >= ry && mouseY < ry + 14;
                graphics.fill(px + 6, ry, px + pw - 6, ry + 13, hov ? 0xFF5A78A8 : 0xFF8B8B8B);
                if (e.isChem()) {
                    com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.renderChemicalIcon(graphics, e.chemId(), px + 8, ry + 1, 11);
                } else {
                    ItemStack bucket = e.fluid().getBucket().getDefaultInstance();
                    if (!bucket.isEmpty()) {
                        graphics.pose().pushMatrix();
                        graphics.pose().translate(px + 8, ry + 1);
                        graphics.pose().scale(0.68f, 0.68f);
                        graphics.item(bucket, 0, 0);
                        graphics.pose().popMatrix();
                    }
                }
                String lbl = this.font.plainSubstrByWidth(e.name(), pw - 28);
                graphics.text(this.font, lbl, px + 22, ry + 3, 0xFFFFFFFF, true);
            }
            if (this.pickerCancelBtn != null) this.pickerCancelBtn.extractRenderState(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (editingAmount) {
            int px = leftPos + 12, py = topPos + 28, pw = 152, ph = 76;
            ModGuiHelper.drawRoundedPanel(graphics, px, py, pw, ph);
            String title = editingFluid ? "Fluid Amount (mB)" : "Item Count";
            graphics.text(this.font, title, px + (pw - this.font.width(title)) / 2, py + 6, 0xFF404040, false);
            this.amountBox.extractRenderState(graphics, mouseX, mouseY, partialTick);
            for (Button b : popupButtons) {
                b.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
            return;
        }

        if (this.menu.isProcessingMode() && this.hoveredSlot != null && ((this.hoveredSlot.index >= 0 && this.hoveredSlot.index < 9) || (this.hoveredSlot.index >= 18 && this.hoveredSlot.index < 21))) {
            boolean isOut = this.hoveredSlot.index >= 18;
            int localIdx = isOut ? (this.hoveredSlot.index - 18) : (menu.getScrollRow() * 3 + this.hoveredSlot.index);
            FluidStack fs = isOut ? menu.getFluidOutput(localIdx) : menu.getFluidInput(localIdx);
            if (!fs.isEmpty()) { renderFluidTooltip(graphics, mouseX, mouseY, fs, (isOut ? "Fluid Output #" : "Fluid Input #") + (localIdx + 1)); return; }
        }
        this.extractTooltip(graphics, mouseX, mouseY);
    }

    private void updateScrollFromMouseY(double mouseY) {
        int sy = topPos + 22, sh = 52, thumbH = 15;
        float ratio = (float) ((mouseY - sy - thumbH / 2.0) / (double) (sh - thumbH));
        int next = Math.max(0, Math.min(ProgrammerMenu.MAX_SCROLL_ROW, Math.round(ratio * ProgrammerMenu.MAX_SCROLL_ROW)));
        if (next != this.menu.getScrollRow()) {
            this.menu.setScrollRow(next);
            ProgrammerActionPayload.sendSetScroll(next);
        }
    }

    @Override
    public boolean mouseDragged(@NotNull MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggingScrollbar && this.menu.isProcessingMode()) {
            updateScrollFromMouseY(event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(@NotNull MouseButtonEvent event) {
        if (this.draggingScrollbar && event.button() == 0) {
            this.draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    protected void extractTooltip(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (editingAmount) return;
        super.extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected @NotNull List<Component> getTooltipFromContainerItem(@NotNull ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            int idx = this.hoveredSlot.index;
            if (this.menu.isProcessingMode() && ((idx >= 0 && idx < 9) || (idx >= 18 && idx < 21))) {
                boolean isOut = idx >= 18;
                int localIdx = isOut ? (idx - 18) : (menu.getScrollRow() * 3 + idx);
                int exact = isOut ? menu.getDisplayOutputCount(localIdx) : menu.getDisplayInputCount(localIdx);
                String header = (isOut ? "Item Output #" : "Item Input #") + (localIdx + 1) + ": ";
                lines.set(0, Component.literal(header).withStyle(ChatFormatting.GRAY)
                    .append(stack.getHoverName().copy().withStyle(ChatFormatting.AQUA)));
                lines.add(1, Component.literal("Amount: " + exact).withStyle(ChatFormatting.WHITE));
                lines.add(2, Component.literal("Middle-Click / Shift-Click to set count").withStyle(ChatFormatting.GOLD));
                lines.add(3, Component.literal("Left-Click to clear, Right-Click +/- 1").withStyle(ChatFormatting.DARK_GRAY));
            }
            int inputIdx = (this.menu.isProcessingMode() && idx >= 0 && idx < 9) ? (menu.getScrollRow() * 3 + idx) : (!this.menu.isProcessingMode() && idx >= 58 && idx <= 66 ? (idx - 58) : -1);
            if (this.menu.isAllowTagSubstitution() && inputIdx >= 0) {
                List<String> tags = PunchCardData.getCandidateTags(stack);
                if (!tags.isEmpty()) {
                    int selIdx = menu.getSelectedInputTagIndex(inputIdx);
                    String tag = tags.get(selIdx);
                    lines.add(Component.literal("Active Tag: #" + tag + (tags.size() > 1 ? " (" + (selIdx + 1) + "/" + tags.size() + ")" : "")).withStyle(ChatFormatting.GOLD));
                    if (tags.size() > 1) {
                        lines.add(Component.literal("Shift+Right-Click to cycle tag").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
            }
        }
        return lines;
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
