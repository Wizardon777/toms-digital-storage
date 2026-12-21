package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ProgrammerMenu extends AbstractContainerMenu {
    public static final int INPUT_SLOTS = 81;
    public static final int OUTPUT_SLOTS = 3;
    public static final int MAX_SCROLL_ROW = 24;
    private int scrollRow = 0;
    public static final int FLUID_IN_SLOTS = 81;
    public static final int FLUID_OUT_SLOTS = 3;

    private final int handheldSlotIndex;
    private final SimpleContainer ghostContainer = new SimpleContainer(84); // 0..80 inputs, 81..83 outputs
    private final SimpleContainer visibleInputs = new SimpleContainer(9);
    private final SimpleContainer visibleOutputs = new SimpleContainer(3);
    private final SimpleContainer cardContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            loadFromCardIfPresent();
        }
    };
    private boolean processingMode = false;
    private boolean allowTagSubstitution = false;
    private final int[] customInputCounts = new int[INPUT_SLOTS];
    private final int[] selectedTagIndices = new int[INPUT_SLOTS];
    private final int[] customOutputCounts = new int[OUTPUT_SLOTS];
    private final FluidStack[] fluidInputs = new FluidStack[FLUID_IN_SLOTS];
    private final FluidStack[] fluidOutputs = new FluidStack[FLUID_OUT_SLOTS];
    private final ChemicalAmount[] chemicalInputs = new ChemicalAmount[INPUT_SLOTS];
    private final ChemicalAmount[] chemicalOutputs = new ChemicalAmount[OUTPUT_SLOTS];
    private final int[] syncedFInIds = new int[FLUID_IN_SLOTS];
    private final int[] syncedFInAmts = new int[FLUID_IN_SLOTS];
    private final int[] syncedFOutIds = new int[FLUID_OUT_SLOTS];
    private final int[] syncedFOutAmts = new int[FLUID_OUT_SLOTS];
    private final Player player;
    public ProgrammerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readInt());
    }

    public ProgrammerMenu(int containerId, Inventory playerInv, int handheldSlotIndex) {
        super(ModMenus.PROGRAMMER_MENU.get(), containerId);
        this.player = playerInv.player;
        this.handheldSlotIndex = handheldSlotIndex;
        Arrays.fill(fluidInputs, FluidStack.EMPTY);
        Arrays.fill(fluidOutputs, FluidStack.EMPTY);
        Arrays.fill(chemicalInputs, ChemicalAmount.EMPTY);
        Arrays.fill(chemicalOutputs, ChemicalAmount.EMPTY);
        this.scrollRow = 0;
        Arrays.fill(syncedFInIds, -1);
        Arrays.fill(syncedFOutIds, -1);

        // 0..17: Processing Input Ghost Slots (0..8 visible 3x3 window backed by visibleInputs, 9..17 inactive)
        for (int i = 0; i < 18; i++) {
            final int visIdx = i;
            this.addSlot(new GhostSlot(visibleInputs, i % 9, 18 + (i % 3) * 18, 22 + (i / 3) * 18, () -> processingMode && visIdx < 9));
        }

        // 18..20: Processing Output Ghost Slots (backed by visibleOutputs)
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            this.addSlot(new GhostSlot(visibleOutputs, i, 110, 22 + i * 18, () -> processingMode));
        }

        // 21: Real Punch Card Slot
        this.addSlot(new Slot(cardContainer, 0, 150, 22) {
            @Override public boolean mayPlace(@NotNull ItemStack stack) { return stack.getItem() instanceof PunchCardItem; }
            @Override public int getMaxStackSize() { return 1; }
        });

        // Player Inventory (22..48) & Hotbar (49..57)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInv, c + r * 9 + 9, 8 + c * 18, 110 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            final int slotIdx = c;
            this.addSlot(new Slot(playerInv, c, 8 + c * 18, 168) {
                @Override public boolean mayPickup(@NotNull Player p) { return slotIdx != handheldSlotIndex; }
            });
        }

        // 58..66: Assembly 3x3 Input Ghost Slots (active in Assembly mode, backed by ghostContainer 0..8)
        for (int i = 0; i < 9; i++) {
            this.addSlot(new GhostSlot(visibleInputs, i, 18 + (i % 3) * 18, 22 + (i / 3) * 18, () -> !processingMode));
        }
        // 67: Assembly Output Ghost Slot (active in Assembly mode, backed by ghostContainer 18)
        this.addSlot(new GhostSlot(visibleOutputs, 0, 102, 40, () -> !processingMode));
        registerDataSlots();
        updateSlotPositions();
    }
    private void registerDataSlots() {
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return processingMode ? 1 : 0; }
            @Override public void set(int v) { processingMode = (v == 1); updateSlotPositions(); }
        });
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return allowTagSubstitution ? 1 : 0; }
            @Override public void set(int v) { allowTagSubstitution = (v == 1); }
        });
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return scrollRow; }
            @Override public void set(int v) { scrollRow = Math.max(0, Math.min(MAX_SCROLL_ROW, v)); }
        });
        for (int i = 0; i < INPUT_SLOTS; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return customInputCounts[idx]; }
                @Override public void set(int v) { customInputCounts[idx] = v; }
            });
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return selectedTagIndices[idx]; }
                @Override public void set(int v) { selectedTagIndices[idx] = v; }
            });
        }
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return customOutputCounts[idx]; }
                @Override public void set(int v) { customOutputCounts[idx] = v; }
            });
        }
        for (int i = 0; i < FLUID_IN_SLOTS; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return fluidInputs[idx].isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(fluidInputs[idx].getFluid()); }
                @Override public void set(int v) { syncedFInIds[idx] = v; rebuildSyncedFluid(false, idx); }
            });
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return fluidInputs[idx].isEmpty() ? 0 : fluidInputs[idx].getAmount(); }
                @Override public void set(int v) { syncedFInAmts[idx] = v; rebuildSyncedFluid(false, idx); }
            });
        }
        for (int i = 0; i < FLUID_OUT_SLOTS; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return fluidOutputs[idx].isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(fluidOutputs[idx].getFluid()); }
                @Override public void set(int v) { syncedFOutIds[idx] = v; rebuildSyncedFluid(true, idx); }
            });
            this.addDataSlot(new DataSlot() {
                @Override public int get() { return fluidOutputs[idx].isEmpty() ? 0 : fluidOutputs[idx].getAmount(); }
                @Override public void set(int v) { syncedFOutAmts[idx] = v; rebuildSyncedFluid(true, idx); }
            });
        }
    }
    private void updateSlotPositions() {}
    public void toggleProcessingMode() { setProcessingMode(!processingMode); }
    public void encodeCard(Player p) { encodeCard(); }
    public void applyPattern(List<ItemStack> inputs, ItemStack output) {
        setFullPattern(processingMode, inputs, List.of(), output.isEmpty() ? List.of() : List.of(output), List.of(), List.of(), List.of());
    }

    private void rebuildSyncedFluid(boolean isOut, int idx) {
        int id = isOut ? syncedFOutIds[idx] : syncedFInIds[idx];
        int amt = isOut ? syncedFOutAmts[idx] : syncedFInAmts[idx];
        FluidStack fs = FluidStack.EMPTY;
        if (id >= 0 && amt > 0) {
            Fluid f = BuiltInRegistries.FLUID.byId(id);
            if (f != null && f != Fluids.EMPTY) fs = new FluidStack(f, amt);
        }
        if (isOut) fluidOutputs[idx] = fs;
        else fluidInputs[idx] = fs;
    }

    public boolean isProcessingMode() { return processingMode; }
    public int getScrollRow() { return scrollRow; }
    public void setScrollRow(int r) {
        this.scrollRow = Math.max(0, Math.min(MAX_SCROLL_ROW, r));
        syncVisibleWindow();
    }

    private void syncVisibleWindow() {
        int base = processingMode ? (scrollRow * 3) : 0;
        for (int i = 0; i < 9; i++) {
            visibleInputs.setItem(i, ghostContainer.getItem(base + i).copy());
        }
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            visibleOutputs.setItem(i, ghostContainer.getItem(81 + i).copy());
        }
    }
    public boolean isAllowTagSubstitution() { return allowTagSubstitution; }
    public String getSelectedInputTag(int idx) {
        if (idx < 0 || idx >= INPUT_SLOTS) return "";
        List<String> tags = PunchCardData.getCandidateTags(ghostContainer.getItem(idx));
        return tags.isEmpty() ? "" : tags.get(Math.floorMod(selectedTagIndices[idx], tags.size()));
    }
    public int getSelectedInputTagIndex(int idx) {
        if (idx < 0 || idx >= INPUT_SLOTS) return 0;
        List<String> tags = PunchCardData.getCandidateTags(ghostContainer.getItem(idx));
        return tags.isEmpty() ? 0 : Math.floorMod(selectedTagIndices[idx], tags.size());
    }
    public boolean cycleInputTag(int idx) {
        if (!allowTagSubstitution || idx < 0 || idx >= INPUT_SLOTS) return false;
        ItemStack clicked = ghostContainer.getItem(idx);
        List<String> tags = PunchCardData.getCandidateTags(clicked);
        if (tags.size() <= 1) return false;
        int nextSel = (Math.floorMod(selectedTagIndices[idx], tags.size()) + 1) % tags.size();
        String chosenTag = tags.get(nextSel);
        selectedTagIndices[idx] = nextSel;
        int maxIn = processingMode ? INPUT_SLOTS : 9;
        for (int i = 0; i < maxIn; i++) {
            if (i == idx) continue;
            ItemStack other = ghostContainer.getItem(i);
            if (other.isEmpty()) continue;
            List<String> otherTags = PunchCardData.getCandidateTags(other);
            int matchIdx = otherTags.indexOf(chosenTag);
            if (matchIdx >= 0) {
                selectedTagIndices[i] = matchIdx;
            } else if (ItemStack.isSameItemSameComponents(other, clicked) && nextSel < otherTags.size()) {
                selectedTagIndices[i] = nextSel;
            }
        }
        ItemStack card = cardContainer.getItem(0);
        if (card.getItem() instanceof PunchCardItem) {
            PunchCardData existing = card.get(ModDataComponents.PUNCH_CARD_DATA.get());
            if (existing != null && existing.isEncoded()) {
                card.set(ModDataComponents.PUNCH_CARD_DATA.get(), new PunchCardData(
                    existing.processing(), existing.inputs(), existing.output(),
                    existing.fluidInputs(), existing.fluidOutputs(), existing.inputCounts(),
                    existing.extraOutputs(), existing.outputCounts(), allowTagSubstitution,
                    buildCurrentInputTags(existing.inputs().size()), existing.chemicalInputs(), existing.chemicalOutputs()
                ));
                cardContainer.setChanged();
            }
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
        return true;
    }
    private List<String> buildCurrentInputTags(int count) {
        if (!allowTagSubstitution) return List.of();
        List<String> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) list.add(getSelectedInputTag(i));
        return list;
    }
    public void setAllowTagSubstitution(boolean allow) {
        this.allowTagSubstitution = allow;
        ItemStack card = cardContainer.getItem(0);
        if (card.getItem() instanceof PunchCardItem) {
            PunchCardData existing = card.get(ModDataComponents.PUNCH_CARD_DATA.get());
            if (existing != null && existing.isEncoded()) {
                card.set(ModDataComponents.PUNCH_CARD_DATA.get(), new PunchCardData(
                    existing.processing(), existing.inputs(), existing.output(),
                    existing.fluidInputs(), existing.fluidOutputs(), existing.inputCounts(),
                    existing.extraOutputs(), existing.outputCounts(), allow,
                    allow ? buildCurrentInputTags(existing.inputs().size()) : List.of(), existing.chemicalInputs(), existing.chemicalOutputs()
                ));
                cardContainer.setChanged();
            }
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }
    public int getDisplayInputCount(int idx) { return (idx >= 0 && idx < INPUT_SLOTS) ? Math.max(1, customInputCounts[idx]) : 1; }
    public int getDisplayOutputCount(int idx) { return (idx >= 0 && idx < OUTPUT_SLOTS) ? Math.max(1, customOutputCounts[idx]) : 1; }
    public FluidStack getFluidInput(int idx) { return (idx >= 0 && idx < FLUID_IN_SLOTS) ? fluidInputs[idx] : FluidStack.EMPTY; }
    public FluidStack getFluidOutput(int idx) { return (idx >= 0 && idx < FLUID_OUT_SLOTS) ? fluidOutputs[idx] : FluidStack.EMPTY; }
    public FluidStack getFluidInput() { return fluidInputs[0]; }
    public FluidStack getFluidOutput() { return fluidOutputs[0]; }
    public ChemicalAmount getChemicalInput(int idx) { return (idx >= 0 && idx < INPUT_SLOTS) ? chemicalInputs[idx] : ChemicalAmount.EMPTY; }
    public ChemicalAmount getChemicalOutput(int idx) { return (idx >= 0 && idx < OUTPUT_SLOTS) ? chemicalOutputs[idx] : ChemicalAmount.EMPTY; }
    public void applySyncedChemicals(List<ChemicalAmount> cIns, List<ChemicalAmount> cOuts) {
        Arrays.fill(chemicalInputs, ChemicalAmount.EMPTY); Arrays.fill(chemicalOutputs, ChemicalAmount.EMPTY);
        for (int i = 0; i < Math.min(INPUT_SLOTS, cIns.size()); i++) chemicalInputs[i] = cIns.get(i).copy();
        for (int i = 0; i < Math.min(OUTPUT_SLOTS, cOuts.size()); i++) chemicalOutputs[i] = cOuts.get(i).copy();
    }
    private void syncChemicalsToClient() {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new ProgrammerActionPayload(
                ProgrammerActionPayload.ACTION_SYNC_CHEMICALS, processingMode, 0, 0,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                Arrays.asList(chemicalInputs), Arrays.asList(chemicalOutputs)));
        }
    }
    public void setChemicalInput(int index, ChemicalAmount chem) {
        if (index < 0 || index >= INPUT_SLOTS) return;
        chemicalInputs[index] = (chem == null || chem.isEmpty()) ? ChemicalAmount.EMPTY : chem.copy();
        if (!chemicalInputs[index].isEmpty()) { processingMode = true; ghostContainer.setItem(index, ItemStack.EMPTY); customInputCounts[index] = 0; selectedTagIndices[index] = 0; fluidInputs[index] = FluidStack.EMPTY; updateSlotPositions(); }
        syncVisibleWindow(); broadcastFullState(); syncChemicalsToClient();
    }
    public void setChemicalOutput(int index, ChemicalAmount chem) {
        if (index < 0 || index >= OUTPUT_SLOTS) return;
        chemicalOutputs[index] = (chem == null || chem.isEmpty()) ? ChemicalAmount.EMPTY : chem.copy();
        if (!chemicalOutputs[index].isEmpty()) { processingMode = true; ghostContainer.setItem(81 + index, ItemStack.EMPTY); customOutputCounts[index] = 0; fluidOutputs[index] = FluidStack.EMPTY; updateSlotPositions(); }
        syncVisibleWindow(); broadcastFullState(); syncChemicalsToClient();
    }
    public void setGhostItemDirect(boolean isOutput, int slotIndex, ItemStack stack) {
        if (isOutput && slotIndex >= 0 && slotIndex < OUTPUT_SLOTS) {
            int cSlot = 81 + slotIndex;
            ghostContainer.setItem(cSlot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            customOutputCounts[slotIndex] = stack.isEmpty() ? 0 : 1;
            fluidOutputs[slotIndex] = FluidStack.EMPTY; chemicalOutputs[slotIndex] = ChemicalAmount.EMPTY;
        } else if (!isOutput && slotIndex >= 0 && slotIndex < INPUT_SLOTS) {
            ghostContainer.setItem(slotIndex, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            customInputCounts[slotIndex] = stack.isEmpty() ? 0 : 1;
            selectedTagIndices[slotIndex] = 0;
            fluidInputs[slotIndex] = FluidStack.EMPTY; chemicalInputs[slotIndex] = ChemicalAmount.EMPTY;
        }
        if (!processingMode) recomputeAssemblyOutput();
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }

    public void setCustomItemAmount(boolean isOutput, int slotIndex, int amount) {
        int clamped = Math.max(1, Math.min(999999, amount));
        if (isOutput && slotIndex >= 0 && slotIndex < OUTPUT_SLOTS) {
            if (!ghostContainer.getItem(81 + slotIndex).isEmpty()) {
                customOutputCounts[slotIndex] = clamped;
                ghostContainer.getItem(81 + slotIndex).setCount(clamped > 64 ? 1 : clamped);
            }
        } else if (!isOutput && slotIndex >= 0 && slotIndex < INPUT_SLOTS) {
            if (!ghostContainer.getItem(slotIndex).isEmpty()) {
                customInputCounts[slotIndex] = clamped;
                ghostContainer.getItem(slotIndex).setCount(clamped > 64 ? 1 : clamped);
            }
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }

    public void setFluidInput(int index, FluidStack stack) {
        if (index < 0 || index >= FLUID_IN_SLOTS) return;
        fluidInputs[index] = (stack == null || stack.isEmpty()) ? FluidStack.EMPTY : stack.copy();
        if (!fluidInputs[index].isEmpty()) { chemicalInputs[index] = ChemicalAmount.EMPTY;
            processingMode = true;
            ghostContainer.setItem(index, ItemStack.EMPTY);
            customInputCounts[index] = 0;
            selectedTagIndices[index] = 0;
            updateSlotPositions();
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }

    public void setFluidOutput(int index, FluidStack stack) {
        if (index < 0 || index >= FLUID_OUT_SLOTS) return;
        fluidOutputs[index] = (stack == null || stack.isEmpty()) ? FluidStack.EMPTY : stack.copy();
        if (!fluidOutputs[index].isEmpty()) { chemicalOutputs[index] = ChemicalAmount.EMPTY;
            processingMode = true;
            ghostContainer.setItem(81 + index, ItemStack.EMPTY);
            customOutputCounts[index] = 0;
            updateSlotPositions();
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }

    public void setProcessingMode(boolean processing) {
        this.processingMode = processing;
        updateSlotPositions();
        if (!processing) {
            Arrays.fill(fluidInputs, FluidStack.EMPTY);
            Arrays.fill(fluidOutputs, FluidStack.EMPTY);
        Arrays.fill(chemicalInputs, ChemicalAmount.EMPTY);
        Arrays.fill(chemicalOutputs, ChemicalAmount.EMPTY);
            for (int i = 9; i < INPUT_SLOTS; i++) { ghostContainer.setItem(i, ItemStack.EMPTY); customInputCounts[i] = 0; }
            for (int i = 0; i < 9; i++) { if (!ghostContainer.getItem(i).isEmpty()) { ghostContainer.getItem(i).setCount(1); customInputCounts[i] = 1; } }
            for (int i = 1; i < OUTPUT_SLOTS; i++) { ghostContainer.setItem(81 + i, ItemStack.EMPTY); customOutputCounts[i] = 0; }
            recomputeAssemblyOutput();
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }
    public void setFullPattern(boolean processing, List<ItemStack> inputs, List<Integer> inCounts, List<ItemStack> outputs, List<Integer> outCounts, List<FluidStack> fIns, List<FluidStack> fOuts) {
        setFullPattern(processing, inputs, inCounts, outputs, outCounts, fIns, fOuts, List.of(), List.of());
    }
    public void setFullPattern(boolean processing, List<ItemStack> inputs, List<Integer> inCounts, List<ItemStack> outputs, List<Integer> outCounts, List<FluidStack> fIns, List<FluidStack> fOuts, List<ChemicalAmount> cIns, List<ChemicalAmount> cOuts) {
        boolean hasFluids = (fIns != null && fIns.stream().anyMatch(s -> !s.isEmpty())) || (fOuts != null && fOuts.stream().anyMatch(s -> !s.isEmpty()));
        boolean hasChems = (cIns != null && cIns.stream().anyMatch(s -> s != null && !s.isEmpty())) || (cOuts != null && cOuts.stream().anyMatch(s -> s != null && !s.isEmpty()));
        this.processingMode = processing || hasFluids || hasChems || inputs.size() > 9 || outputs.size() > 1;
        updateSlotPositions();
        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack in = (i < inputs.size()) ? inputs.get(i).copy() : ItemStack.EMPTY;
            int cnt = in.isEmpty() ? 0 : ((inCounts != null && i < inCounts.size() && inCounts.get(i) > 0) ? inCounts.get(i) : in.getCount());
            if (!processingMode && !in.isEmpty()) cnt = 1;
            customInputCounts[i] = cnt;
            ghostContainer.setItem(i, in.isEmpty() ? ItemStack.EMPTY : in.copyWithCount(cnt > 64 ? 1 : cnt));
        }
        Arrays.fill(fluidInputs, FluidStack.EMPTY);
        Arrays.fill(fluidOutputs, FluidStack.EMPTY);
        Arrays.fill(chemicalInputs, ChemicalAmount.EMPTY);
        Arrays.fill(chemicalOutputs, ChemicalAmount.EMPTY);
        if (processingMode) {
            for (int i = 0; i < OUTPUT_SLOTS; i++) {
                ItemStack out = (outputs != null && i < outputs.size()) ? outputs.get(i).copy() : ItemStack.EMPTY;
                int cnt = out.isEmpty() ? 0 : ((outCounts != null && i < outCounts.size() && outCounts.get(i) > 0) ? outCounts.get(i) : out.getCount());
                customOutputCounts[i] = cnt;
                ghostContainer.setItem(81 + i, out.isEmpty() ? ItemStack.EMPTY : out.copyWithCount(cnt > 64 ? 1 : cnt));
            }
            if (fIns != null) {
                int fIdx = 0;
                for (int i = 0; i < INPUT_SLOTS && fIdx < fIns.size(); i++) {
                    if (ghostContainer.getItem(i).isEmpty()) {
                        fluidInputs[i] = fIns.get(fIdx++).copy();
                    }
                }
            }
            if (fOuts != null) {
                int fIdx = 0;
                for (int i = 0; i < OUTPUT_SLOTS && fIdx < fOuts.size(); i++) {
                    if (ghostContainer.getItem(81 + i).isEmpty()) { fluidOutputs[i] = fOuts.get(fIdx++).copy(); } } }
            if (cIns != null) { int cIdx = 0; for (int i = 0; i < INPUT_SLOTS && cIdx < cIns.size(); i++) if (ghostContainer.getItem(i).isEmpty() && fluidInputs[i].isEmpty()) chemicalInputs[i] = cIns.get(cIdx++).copy(); }
            if (cOuts != null) { int cIdx = 0; for (int i = 0; i < OUTPUT_SLOTS && cIdx < cOuts.size(); i++) if (ghostContainer.getItem(81 + i).isEmpty() && fluidOutputs[i].isEmpty()) chemicalOutputs[i] = cOuts.get(cIdx++).copy(); }
        } else {
            for (int i = 0; i < OUTPUT_SLOTS; i++) { ghostContainer.setItem(81 + i, ItemStack.EMPTY); customOutputCounts[i] = 0; }
            recomputeAssemblyOutput();
            if (ghostContainer.getItem(81).isEmpty() && outputs != null && !outputs.isEmpty() && !outputs.get(0).isEmpty()) {
                ghostContainer.setItem(81, outputs.get(0).copy());
                customOutputCounts[0] = Math.max(1, outputs.get(0).getCount());
            }
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }

    public void clearPattern() {
        for (int i = 0; i < 84; i++) ghostContainer.setItem(i, ItemStack.EMPTY);
        Arrays.fill(customInputCounts, 0);
        Arrays.fill(selectedTagIndices, 0);
        Arrays.fill(customOutputCounts, 0);
        Arrays.fill(fluidInputs, FluidStack.EMPTY);
        Arrays.fill(fluidOutputs, FluidStack.EMPTY);
        Arrays.fill(chemicalInputs, ChemicalAmount.EMPTY);
        Arrays.fill(chemicalOutputs, ChemicalAmount.EMPTY);
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }
    private int findUnencodedCardSlot() {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof PunchCardItem) {
                PunchCardData d = s.get(ModDataComponents.PUNCH_CARD_DATA.get());
                if (d == null || !d.isEncoded()) return i;
            }
        }
        return -1;
    }

    public void encodeCard() {
        ItemStack slotCard = cardContainer.getItem(0);
        boolean fromInventory = false;
        int invSlot = -1;
        if (!(slotCard.getItem() instanceof PunchCardItem)) {
            invSlot = findUnencodedCardSlot();
            if (invSlot < 0) return;
            fromInventory = true;
        }
        List<ItemStack> ins = new ArrayList<>();
        List<Integer> inCnts = new ArrayList<>();
        int maxIn = processingMode ? INPUT_SLOTS : 9;
        for (int i = 0; i < maxIn; i++) {
            ItemStack s = ghostContainer.getItem(i);
            ins.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(Math.min(64, Math.max(1, customInputCounts[i]))));
            inCnts.add(s.isEmpty() ? 0 : Math.max(1, customInputCounts[i]));
        }
        List<FluidStack> fIns = new ArrayList<>();
        if (processingMode) for (FluidStack fs : fluidInputs) if (!fs.isEmpty()) fIns.add(fs.copy());
        List cIns = new ArrayList<>(); if (processingMode) for (ChemicalAmount ca : chemicalInputs) if (!ca.isEmpty()) cIns.add(ca.copy());
        if (ins.stream().allMatch(ItemStack::isEmpty) && fIns.isEmpty() && cIns.isEmpty()) return;

        ItemStack mainOut = ghostContainer.getItem(81);
        int mainOutCnt = mainOut.isEmpty() ? 0 : Math.max(1, customOutputCounts[0]);
        ItemStack encodedMainOut = mainOut.isEmpty() ? ItemStack.EMPTY : mainOut.copyWithCount(Math.min(64, mainOutCnt));
        List<ItemStack> extraOuts = new ArrayList<>();
        List<Integer> outCnts = new ArrayList<>();
        outCnts.add(mainOutCnt);
        if (processingMode) {
            for (int i = 1; i < OUTPUT_SLOTS; i++) {
                ItemStack ex = ghostContainer.getItem(81 + i);
                int cnt = ex.isEmpty() ? 0 : Math.max(1, customOutputCounts[i]);
                if (!ex.isEmpty()) { extraOuts.add(ex.copyWithCount(cnt > 64 ? 1 : cnt)); outCnts.add(cnt); }
            }
        }
        List<FluidStack> fOuts = new ArrayList<>();
        if (processingMode) for (FluidStack fs : fluidOutputs) if (!fs.isEmpty()) fOuts.add(fs.copy());
        List cOuts = new ArrayList<>(); if (processingMode) for (ChemicalAmount ca : chemicalOutputs) if (!ca.isEmpty()) cOuts.add(ca.copy());
        if (encodedMainOut.isEmpty() && extraOuts.isEmpty() && fOuts.isEmpty() && cOuts.isEmpty()) return;
        PunchCardData encodedData = new PunchCardData(processingMode, ins, encodedMainOut, fIns, fOuts, inCnts, extraOuts, outCnts, allowTagSubstitution, buildCurrentInputTags(maxIn), cIns, cOuts);
        if (fromInventory) {
            ItemStack blank = player.getInventory().getItem(invSlot).split(1);
            blank.set(ModDataComponents.PUNCH_CARD_DATA.get(), encodedData);
            if (!player.getInventory().add(blank)) {
                cardContainer.setItem(0, blank);
                cardContainer.setChanged();
            }
            player.getInventory().setChanged();
        } else {
            slotCard.set(ModDataComponents.PUNCH_CARD_DATA.get(), encodedData);
            cardContainer.setChanged();
        }
        syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
    }

    private void loadFromCardIfPresent() {
        ItemStack card = cardContainer.getItem(0);
        if (card.isEmpty()) return;
        PunchCardData data = card.get(ModDataComponents.PUNCH_CARD_DATA.get());
        if (data != null && data.isEncoded()) {
            List<ItemStack> outs = data.allOutputs();
            List<Integer> outCnts = outs.stream().map(ItemStack::getCount).toList();
            this.allowTagSubstitution = data.allowTagSubstitution();
            setFullPattern(data.processing(), data.inputs(), data.inputCounts(), outs, outCnts, data.fluidInputs(), data.fluidOutputs(), data.chemicalInputs(), data.chemicalOutputs());
        }
    }

    private void recomputeAssemblyOutput() {
        if (processingMode || !(player.level() instanceof ServerLevel sl)) return;
        List<ItemStack> grid = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) { ItemStack s = ghostContainer.getItem(i); grid.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1)); }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        var opt = sl.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, sl);
        ItemStack res = opt.isPresent() ? opt.get().value().assemble(input) : ItemStack.EMPTY;
        ghostContainer.setItem(81, res);
        customOutputCounts[0] = res.isEmpty() ? 0 : res.getCount();
    }
    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput clickType, @NotNull Player p) {
        if ((slotId >= 0 && slotId < 21) || (slotId >= 58 && slotId <= 67)) {
            if (slotId >= 9 && slotId < 18) return;
            if (slotId >= 18 && slotId < 21 && !processingMode) return;
            boolean isOut = (slotId >= 18 && slotId < 21) || slotId == 67;
            int localIdx = isOut ? (slotId == 67 ? 0 : (slotId - 18)) : (slotId >= 58 ? (slotId - 58) : (scrollRow * 3 + slotId));
            int containerSlot = isOut ? (81 + localIdx) : localIdx;
            ItemStack carried = getCarried();
            if (carried.isEmpty()) {
                if (button == 1 && processingMode) {
                    int cur = isOut ? customOutputCounts[localIdx] : customInputCounts[localIdx];
                    if (cur > 1) setCustomItemAmount(isOut, localIdx, cur - 1);
                    else { ghostContainer.setItem(containerSlot, ItemStack.EMPTY); if (isOut) customOutputCounts[localIdx] = 0; else customInputCounts[localIdx] = 0; }
                } else {
                    ghostContainer.setItem(containerSlot, ItemStack.EMPTY);
                    if (isOut) customOutputCounts[localIdx] = 0; else { customInputCounts[localIdx] = 0; selectedTagIndices[localIdx] = 0; }
                }
            } else {
                int add = (button == 1) ? 1 : carried.getCount();
                if (!processingMode) add = 1;
                ItemStack existing = ghostContainer.getItem(containerSlot);
                int cur = isOut ? customOutputCounts[localIdx] : customInputCounts[localIdx];
                int next = (processingMode && !existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, carried)) ? Math.min(999999, cur + add) : add;
                if (!isOut && (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, carried))) selectedTagIndices[localIdx] = 0;
                ghostContainer.setItem(containerSlot, carried.copyWithCount(next > 64 ? 1 : next));
                if (isOut) { customOutputCounts[localIdx] = next; fluidOutputs[localIdx] = FluidStack.EMPTY; chemicalOutputs[localIdx] = ChemicalAmount.EMPTY; }
                else { customInputCounts[localIdx] = next; fluidInputs[localIdx] = FluidStack.EMPTY; chemicalInputs[localIdx] = ChemicalAmount.EMPTY; }
            }
            if (!processingMode) recomputeAssemblyOutput();
            syncVisibleWindow();
        broadcastFullState(); syncChemicalsToClient();
            return;
        }
        super.clicked(slotId, button, clickType, p);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player p, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 21) {
            if (!this.moveItemStackTo(stack, 22, 58, true)) return ItemStack.EMPTY;
        } else if (index >= 22) {
            if (stack.getItem() instanceof PunchCardItem) {
                if (!this.moveItemStackTo(stack, 21, 22, false)) return ItemStack.EMPTY;
            } else return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public void removed(@NotNull Player p) {
        super.removed(p);
        this.clearContainer(p, this.cardContainer);
    }

    @Override
    public boolean stillValid(@NotNull Player p) {
        return handheldSlotIndex < 0 || p.getInventory().getItem(handheldSlotIndex).getItem() instanceof ProgrammerItem;
    }

    private static class GhostSlot extends Slot {
        private final java.util.function.BooleanSupplier activeSupplier;
        public GhostSlot(Container container, int slot, int x, int y, java.util.function.BooleanSupplier activeSupplier) {
            super(container, slot, x, y);
            this.activeSupplier = activeSupplier;
        }
        @Override public boolean isActive() { return activeSupplier.getAsBoolean(); }
        @Override public int getMaxStackSize() { return 999999; }
        @Override public boolean mayPlace(@NotNull ItemStack stack) { return false; }
        @Override public boolean mayPickup(@NotNull Player player) { return false; }
    }
}
