package com.wizardon007.tomsdigitalstorage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.tom.storagemod.block.AbstractStorageTerminalBlock;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.block.InventoryConnectorBlock;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.InventoryCableNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public class ProcessorBlockEntity extends BlockEntity implements MenuProvider {
    private static final boolean MEKANISM_LOADED = net.neoforged.fml.ModList.get().isLoaded("mekanism");
    private long cachedNetTick = Long.MIN_VALUE;
    private ArrayList<DiskDriveBlockEntity> cachedDrives = new ArrayList<>();
    private ArrayList<IInventoryAccess> cachedConnectors = new ArrayList<>();
    public static final int STATUS_IDLE = 0;
    public static final int STATUS_OFFLINE = 1;
    public static final int STATUS_NO_CARDS = 2;
    public static final int STATUS_MISSING_ITEMS = 3;
    public static final int STATUS_NO_MACHINE = 4;
    public static final int STATUS_STORAGE_FULL = 5;
    public static final int STATUS_CRAFTING = 6;
    public static final int STATUS_PAUSED = 7;

    public record CraftJob(PunchCardData card, int batchesRemaining, java.util.UUID notifyPlayerId, int totalOutput) {}
    private record CompletionNotice(ItemStack output, int totalOutput, java.util.UUID playerId) {}
    private final ArrayList<CompletionNotice> pendingNotices = new ArrayList<>();

    private final ArrayList<CraftJob> jobQueue = new ArrayList<>();
    private boolean enabled = true;
    private String customName = "";
    private boolean waitForMachineOutput = true;
    private int progress = 0;
    private int statusCode = STATUS_IDLE;
    private boolean awaitingMachineOutput = false;
    private ItemStack pendingMachineOutput = ItemStack.EMPTY;
    private int pendingMachineCount = 0;
    private FluidStack pendingMachineFluid = FluidStack.EMPTY;
    private int pendingMachineFluidMb = 0;
    private ChemicalAmount pendingMachineChem = ChemicalAmount.EMPTY;
    private long pendingMachineChemMb = 0L;
    private final ArrayList<ItemStack> inFlightOutputs = new ArrayList<>();
    private final ArrayList<Long> inFlightBaselineCounts = new ArrayList<>();
    private final ArrayList<FluidStack> inFlightFluids = new ArrayList<>();
    private final ArrayList<Long> inFlightFluidBaselineMb = new ArrayList<>();
    private final ArrayList<ChemicalAmount> inFlightChemicals = new ArrayList<>();
    private final ArrayList<Long> inFlightChemBaselineMb = new ArrayList<>();

    private final boolean advanced;
    private final ModItemStackHandler cards;
    public ProcessorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PROCESSOR.get(), pos, state);
        this.advanced = state.getBlock() instanceof ProcessorBlock pb && pb.isAdvanced();
        this.cards = new ModItemStackHandler(this.advanced ? 16 : 8) {
            @Override
            protected void onContentsChanged(int slot) { setChanged(); }
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) { return stack.getItem() instanceof PunchCardItem; }
            @Override
            public int getSlotLimit(int slot) { return 1; }
        };
    }

    private final ModItemStackHandler upgrades = new ModItemStackHandler(3) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack s) {
            return switch (slot) {
                case 0 -> s.getItem() instanceof OverclockUpgradeItem;
                case 1 -> s.getItem() instanceof ParallelUpgradeItem;
                case 2 -> s.getItem() instanceof InductionCardItem;
                default -> false;
            };
        }
        @Override public int getSlotLimit(int slot) { return slot == 2 ? 1 : 4; }
    };
    public boolean hasInductionCard() { return upgrades.getSlots() > 2 && upgrades.getStackInSlot(2).getItem() instanceof InductionCardItem; }
    public int getParallelBatchMultiplier() { ItemStack s = upgrades.getStackInSlot(1); return 1 + (s.getItem() instanceof ParallelUpgradeItem ? Math.min(4, s.getCount()) : 0); }

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> getCraftTicks();
                case 2 -> isOnline() ? 1 : 0;
                case 3 -> getQueuedBatchCount();
                case 4 -> getEncodedCards().size();
                case 5 -> statusCode;
                case 6 -> enabled ? 1 : 0;
                case 7 -> getOverclockCount();
                case 8 -> waitForMachineOutput ? 1 : 0;
                default -> 0;
            };
        }
        @Override
        public void set(int index, int value) {
            if (index == 0) progress = value;
            if (index == 5) statusCode = value;
            if (index == 6) enabled = (value == 1);
            if (index == 8) waitForMachineOutput = (value == 1);
        }
        @Override
        public int getCount() { return 9; }
    };

    public boolean isAdvanced() { return advanced; }

    public ModItemStackHandler getCards() {
        return cards;
    }

    public ModItemStackHandler getUpgrades() {
        return upgrades;
    }

    public ContainerData getContainerData() {
        return data;
    }

    public int getOverclockCount() {
        ItemStack stack = upgrades.getStackInSlot(0);
        return stack.getItem() instanceof OverclockUpgradeItem ? Math.min(4, stack.getCount()) : 0;
    }

    public int getCraftTicks() {
        int base = switch (getOverclockCount()) {
            case 1 -> 15;
            case 2 -> 10;
            case 3 -> 5;
            case 4 -> 2;
            default -> 20;
        };
        return advanced ? Math.max(1, (int) Math.round(base / 1.5)) : base;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggleEnabled() {
        this.enabled = !this.enabled;
        if (!this.enabled) {
            this.progress = 0;
        }
        setChanged();
    }

    public boolean isWaitForMachineOutput() {
        return waitForMachineOutput;
    }

    public void toggleWaitForMachineOutput() {
        this.waitForMachineOutput = !this.waitForMachineOutput;
        if (!this.waitForMachineOutput) {
            this.awaitingMachineOutput = false;
            this.pendingMachineOutput = ItemStack.EMPTY;
            this.pendingMachineCount = 0;
        }
        setChanged();
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    public ArrayList<PunchCardData> getEncodedCards() {
        ArrayList<PunchCardData> list = new ArrayList<>();
        for (int i = 0; i < cards.getSlots(); i++) {
            ItemStack s = cards.getStackInSlot(i);
            if (s.getItem() instanceof PunchCardItem) {
                PunchCardData d = s.get(ModDataComponents.PUNCH_CARD_DATA.get());
                if (d != null && d.isEncoded()) {
                    list.add(d);
                }
            }
        }
        return list;
    }

    public record ActiveJobSnapshot(
        ItemStack output,
        FluidStack fluidOutput,
        int batchesRemaining,
        int statusCode,
        int initialTotal,
        int currentBatchPermille
    ) {}

    public List<ActiveJobSnapshot> getActiveJobSnapshots() {
        List<ActiveJobSnapshot> list = new ArrayList<>();
        int tickPermille = getCraftTicks() > 0 ? Math.min(999, (progress * 1000) / getCraftTicks()) : 0;
        for (ItemStack inflight : inFlightOutputs) {
            if (!inflight.isEmpty() && inflight.getCount() > 0) {
                list.add(new ActiveJobSnapshot(inflight.copy(), FluidStack.EMPTY, 1, STATUS_CRAFTING, inflight.getCount(), 500));
            }
        }
        for (FluidStack infF : inFlightFluids) if (!infF.isEmpty() && infF.getAmount() > 0) list.add(new ActiveJobSnapshot(ItemStack.EMPTY, infF.copy(), 1, STATUS_CRAFTING, infF.getAmount(), 500));
        if (inFlightFluids.isEmpty() && awaitingMachineOutput && !pendingMachineFluid.isEmpty()) {
            int mb = Math.max(1, pendingMachineFluidMb);
            list.add(new ActiveJobSnapshot(ItemStack.EMPTY, pendingMachineFluid.copyWithAmount(mb), 1, STATUS_CRAFTING, mb, 500));
        }
        for (int i = 0; i < jobQueue.size(); i++) {
            CraftJob job = jobQueue.get(i);
            int rowStatus = (i == 0 && !awaitingMachineOutput) ? statusCode : STATUS_IDLE;
            boolean isFluid = job.card().output().isEmpty() && !job.card().fluidOutputs().isEmpty();
            FluidStack fOut = isFluid ? job.card().fluidOutputs().get(0).copyWithAmount(Math.max(1, job.card().fluidOutputs().get(0).getAmount())) : FluidStack.EMPTY;
            int perBatch = isFluid ? Math.max(1, fOut.getAmount()) : Math.max(1, job.card().output().getCount());
            int remUnits = perBatch * job.batchesRemaining();
            int initTotal = Math.max(remUnits, job.totalOutput());
            list.add(new ActiveJobSnapshot(job.card().output().copy(), fOut, job.batchesRemaining(), rowStatus, initTotal, (i == 0 && rowStatus == STATUS_CRAFTING) ? tickPermille : 0));
        }
        return list;
    }

    public boolean cancelMatchingChemicalJob(String id) {
        if (id == null || id.isEmpty()) return false;
        for (int i = inFlightChemicals.size() - 1; i >= 0; i--) if (id.equals(inFlightChemicals.get(i).chemicalId())) { inFlightChemicals.remove(i); if (i < inFlightChemBaselineMb.size()) inFlightChemBaselineMb.remove(i); }
        if (awaitingMachineOutput && !pendingMachineChem.isEmpty() && id.equals(pendingMachineChem.chemicalId())) { awaitingMachineOutput = false; pendingMachineChem = ChemicalAmount.EMPTY; pendingMachineChemMb = 0L; progress = 0; statusCode = STATUS_IDLE; setChanged(); return true; }
        for (int i = 0; i < jobQueue.size(); i++) {
            PunchCardData c = jobQueue.get(i).card();
            if (c.output().isEmpty() && c.fluidOutputs().isEmpty() && !c.chemicalOutputs().isEmpty() && id.equals(c.chemicalOutputs().get(0).chemicalId())) {
                jobQueue.remove(i); if (i == 0) { progress = 0; statusCode = jobQueue.isEmpty() ? STATUS_IDLE : STATUS_CRAFTING; } setChanged(); return true;
            }
        }
        return false;
    }

    public boolean cancelMatchingFluidJob(FluidStack targetFluid) {
        if (targetFluid.isEmpty()) return false;
        for (int i = inFlightFluids.size() - 1; i >= 0; i--) if (FluidStack.isSameFluidSameComponents(inFlightFluids.get(i), targetFluid)) { inFlightFluids.remove(i); if (i < inFlightFluidBaselineMb.size()) inFlightFluidBaselineMb.remove(i); }
        if (awaitingMachineOutput && !pendingMachineFluid.isEmpty()
            && FluidStack.isSameFluidSameComponents(pendingMachineFluid, targetFluid)) {
            awaitingMachineOutput = false;
            pendingMachineFluid = FluidStack.EMPTY;
            pendingMachineFluidMb = 0; pendingMachineChem = ChemicalAmount.EMPTY; pendingMachineChemMb = 0L;
            progress = 0;
            statusCode = STATUS_IDLE;
            setChanged();
            return true;
        }
        for (int i = 0; i < jobQueue.size(); i++) {
            PunchCardData card = jobQueue.get(i).card();
            if (card.output().isEmpty() && !card.fluidOutputs().isEmpty() && FluidStack.isSameFluidSameComponents(card.fluidOutputs().get(0), targetFluid)) {
                jobQueue.remove(i);
                if (i == 0) {
                    progress = 0;
                    statusCode = jobQueue.isEmpty() ? STATUS_IDLE : STATUS_CRAFTING;
                }
                setChanged();
                return true;
            }
        }
        return false;
    }

    public boolean cancelMatchingJob(ItemStack targetOutput) {
        if (targetOutput.isEmpty()) return false;
        for (int i = inFlightOutputs.size() - 1; i >= 0; i--) if (ItemStack.isSameItemSameComponents(inFlightOutputs.get(i), targetOutput)) { inFlightOutputs.remove(i); if (i < inFlightBaselineCounts.size()) inFlightBaselineCounts.remove(i); }
        if (awaitingMachineOutput && !pendingMachineOutput.isEmpty()
            && ItemStack.isSameItemSameComponents(pendingMachineOutput, targetOutput)) {
            awaitingMachineOutput = false;
            pendingMachineOutput = ItemStack.EMPTY;
            pendingMachineCount = 0;
            progress = 0;
            statusCode = STATUS_IDLE;
            setChanged();
            return true;
        }
        for (int i = 0; i < jobQueue.size(); i++) {
            if (ItemStack.isSameItemSameComponents(jobQueue.get(i).card().output(), targetOutput)) {
                jobQueue.remove(i);
                if (i == 0) {
                    progress = 0;
                    statusCode = jobQueue.isEmpty() ? STATUS_IDLE : STATUS_CRAFTING;
                }
                setChanged();
                return true;
            }
        }
        return false;
    }

    public void clearAllJobs() {
        jobQueue.clear();
        inFlightOutputs.clear();
        inFlightBaselineCounts.clear(); inFlightFluids.clear(); inFlightFluidBaselineMb.clear(); inFlightChemicals.clear(); inFlightChemBaselineMb.clear();
        pendingNotices.clear();
        awaitingMachineOutput = false;
        pendingMachineOutput = ItemStack.EMPTY;
        pendingMachineCount = 0;
        pendingMachineFluid = FluidStack.EMPTY;
        pendingMachineFluidMb = 0; pendingMachineChem = ChemicalAmount.EMPTY; pendingMachineChemMb = 0L;
        progress = 0;
        statusCode = STATUS_IDLE;
        setChanged();
    }

    private void addInFlightOutput(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> conns, ItemStack out) {
        for (ItemStack ex : inFlightOutputs) {
            if (ItemStack.isSameItemSameComponents(ex, out)) { ex.grow(out.getCount()); return; }
        }
        inFlightOutputs.add(out.copy());
        inFlightBaselineCounts.add(countInNetwork(drives, conns, out));
    }

    private long countChemicalInNetwork(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, ChemicalAmount target) {
        if (target == null || target.isEmpty()) return 0L;
        long total = 0L;
        DiskStorageManager mgr = DiskStorageManager.get(level);
        for (DiskDriveBlockEntity d : drives) {
            ModItemStackHandler inv = d.getDiskInventory();
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack ds = inv.getStackInSlot(i);
                if (ds.getItem() instanceof ChemicalStorageDiskItem) {
                    UUID u = ds.get(ModDataComponents.DISK_UUID.get());
                    if (u != null) for (StoredChemicalEntry e : mgr.getOrCreateChemicalDisk(u)) if (e.matches(target.getIdentifier())) total += e.getAmount();
                }
            }
        }
        return total;
    }

    private void addInFlightFluid(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, FluidStack out) {
        if (out == null || out.isEmpty() || out.getAmount() <= 0) return;
        for (FluidStack ex : inFlightFluids) if (FluidStack.isSameFluidSameComponents(ex, out)) { ex.grow(out.getAmount()); return; }
        inFlightFluids.add(out.copy());
        inFlightFluidBaselineMb.add(countFluidInNetwork(level, drives, out));
    }

    private void addInFlightChemical(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, ChemicalAmount out) {
        if (out == null || out.isEmpty() || out.amount() <= 0L) return;
        for (int i = 0; i < inFlightChemicals.size(); i++) {
            ChemicalAmount ex = inFlightChemicals.get(i);
            if (ex.chemicalId().equals(out.chemicalId())) { inFlightChemicals.set(i, ex.copyWithAmount(ex.amount() + out.amount())); return; }
        }
        inFlightChemicals.add(out.copy());
        inFlightChemBaselineMb.add(countChemicalInNetwork(level, drives, out));
    }

    private void reconcileInFlightOutputs(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> conns) {
        boolean changed = false;
        for (int i = 0; i < inFlightOutputs.size(); i++) {
            ItemStack exp = inFlightOutputs.get(i);
            long before = countInNetwork(drives, conns, exp);
            long base = i < inFlightBaselineCounts.size() ? inFlightBaselineCounts.get(i) : before;
            int gain = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, before - base));
            if (gain > 0) { exp.shrink(Math.min(exp.getCount(), gain)); changed = true; }
            if (exp.getCount() > 0) {
                int pulled = pullFromAdjacentMachine(level, drives, conns, exp.copyWithCount(1), exp.getCount());
                if (pulled > 0) { exp.shrink(pulled); changed = true; }
            }
            if (i < inFlightBaselineCounts.size()) inFlightBaselineCounts.set(i, countInNetwork(drives, conns, exp));
            if (exp.getCount() <= 0) {
                ItemStack finishedItem = exp.copy();
                inFlightOutputs.remove(i);
                if (i < inFlightBaselineCounts.size()) inFlightBaselineCounts.remove(i);
                i--; changed = true;
                checkAndSendCompletionNotice(level, finishedItem);
            }
        }
        for (int i = 0; i < inFlightFluids.size(); i++) {
            FluidStack exp = inFlightFluids.get(i);
            long before = countFluidInNetwork(level, drives, exp);
            long base = i < inFlightFluidBaselineMb.size() ? inFlightFluidBaselineMb.get(i) : before;
            int gain = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, before - base));
            if (gain > 0) {
                exp.shrink(Math.min(exp.getAmount(), gain));
                if (pendingMachineFluidMb > 0 && !pendingMachineFluid.isEmpty() && FluidStack.isSameFluidSameComponents(pendingMachineFluid, exp)) {
                    pendingMachineFluidMb = Math.max(0, pendingMachineFluidMb - gain);
                    if (pendingMachineFluidMb <= 0) pendingMachineFluid = FluidStack.EMPTY;
                }
                changed = true;
            }
            if (i < inFlightFluidBaselineMb.size()) inFlightFluidBaselineMb.set(i, countFluidInNetwork(level, drives, exp));
            if (exp.getAmount() <= 0) { inFlightFluids.remove(i); if (i < inFlightFluidBaselineMb.size()) inFlightFluidBaselineMb.remove(i); i--; changed = true; }
        }
        for (int i = 0; i < inFlightChemicals.size(); i++) {
            ChemicalAmount exp = inFlightChemicals.get(i);
            long before = countChemicalInNetwork(level, drives, exp);
            long base = i < inFlightChemBaselineMb.size() ? inFlightChemBaselineMb.get(i) : before;
            long gain = Math.max(0L, before - base);
            if (gain > 0L) {
                inFlightChemicals.set(i, exp.copyWithAmount(Math.max(0L, exp.amount() - gain)));
                if (pendingMachineChemMb > 0L && !pendingMachineChem.isEmpty() && pendingMachineChem.chemicalId().equals(exp.chemicalId())) {
                    pendingMachineChemMb = Math.max(0L, pendingMachineChemMb - gain);
                    if (pendingMachineChemMb <= 0L) pendingMachineChem = ChemicalAmount.EMPTY;
                }
                changed = true;
            }
            if (i < inFlightChemBaselineMb.size()) inFlightChemBaselineMb.set(i, countChemicalInNetwork(level, drives, inFlightChemicals.get(i)));
            if (inFlightChemicals.get(i).amount() <= 0L) { inFlightChemicals.remove(i); if (i < inFlightChemBaselineMb.size()) inFlightChemBaselineMb.remove(i); i--; changed = true; }
        }
        if (changed) setChanged();
    }

    public int getExpectedItemNeed(ItemStack target) {
        if (target == null || target.isEmpty()) return 0;
        int need = 0;
        for (ItemStack inf : inFlightOutputs) if (!inf.isEmpty() && ItemStack.isSameItemSameComponents(inf, target)) need += inf.getCount();
        if (awaitingMachineOutput && !pendingMachineOutput.isEmpty() && ItemStack.isSameItemSameComponents(pendingMachineOutput, target)) need += Math.max(1, pendingMachineCount);
        for (CraftJob job : jobQueue) {
            PunchCardData c = job.card();
            int b = Math.max(1, job.batchesRemaining());
            if (!c.output().isEmpty() && ItemStack.isSameItemSameComponents(c.output(), target)) need += c.output().getCount() * b;
            for (ItemStack ex : c.extraOutputs()) if (!ex.isEmpty() && ItemStack.isSameItemSameComponents(ex, target)) need += ex.getCount() * b;
        }
        return need;
    }

    public int getExpectedFluidNeed(FluidStack target) {
        if (target == null || target.isEmpty()) return 0;
        int need = 0;
        for (FluidStack inf : inFlightFluids) if (!inf.isEmpty() && FluidStack.isSameFluidSameComponents(inf, target)) need += inf.getAmount();
        if (inFlightFluids.isEmpty() && awaitingMachineOutput && !pendingMachineFluid.isEmpty() && FluidStack.isSameFluidSameComponents(pendingMachineFluid, target)) need += Math.max(1, pendingMachineFluidMb);
        for (CraftJob job : jobQueue) {
            int b = Math.max(1, job.batchesRemaining());
            for (FluidStack fOut : job.card().fluidOutputs()) if (!fOut.isEmpty() && FluidStack.isSameFluidSameComponents(fOut, target)) need += fOut.getAmount() * b;
        }
        return need;
    }

    public long getExpectedChemicalNeed(net.minecraft.resources.Identifier chemId) {
        if (chemId == null) return 0L;
        String idStr = chemId.toString();
        long need = 0L;
        for (ChemicalAmount inf : inFlightChemicals) if (!inf.isEmpty() && idStr.equals(inf.chemicalId())) need += inf.amount();
        if (inFlightChemicals.isEmpty() && awaitingMachineOutput && !pendingMachineChem.isEmpty() && idStr.equals(pendingMachineChem.chemicalId())) need += Math.max(1L, pendingMachineChemMb);
        for (CraftJob job : jobQueue) {
            int b = Math.max(1, job.batchesRemaining());
            for (ChemicalAmount cOut : job.card().chemicalOutputs()) if (!cOut.isEmpty() && idStr.equals(cOut.chemicalId())) need += cOut.amount() * b;
        }
        return need;
    }

    public int getTotalExpectedItemCount() {
        int total = 0;
        for (ItemStack inf : inFlightOutputs) if (!inf.isEmpty()) total += inf.getCount();
        if (awaitingMachineOutput && !pendingMachineOutput.isEmpty()) total += Math.max(1, pendingMachineCount);
        for (CraftJob job : jobQueue) {
            PunchCardData c = job.card();
            int b = Math.max(1, job.batchesRemaining());
            if (!c.output().isEmpty()) total += c.output().getCount() * b;
            for (ItemStack ex : c.extraOutputs()) if (!ex.isEmpty()) total += ex.getCount() * b;
            for (FluidStack fOut : c.fluidOutputs()) if (!fOut.isEmpty()) total += fOut.getAmount() * b;
            for (ChemicalAmount cOut : c.chemicalOutputs()) if (!cOut.isEmpty()) total += (int) Math.min(Integer.MAX_VALUE, cOut.amount() * b);
        }
        for (FluidStack inf : inFlightFluids) if (!inf.isEmpty()) total += inf.getAmount();
        for (ChemicalAmount inf : inFlightChemicals) if (!inf.isEmpty()) total += (int) Math.min(Integer.MAX_VALUE, inf.amount());
        return total;
    }

    public int getQueuedBatchCount() {
        int total = 0;
        for (CraftJob j : jobQueue) total += j.batchesRemaining();
        return total;
    }

    public void queueCraft(PunchCardData card, int batches) {
        queueCraft(card, batches, null, card != null ? card.output().getCount() * batches : 0);
    }

    public void queueCraft(PunchCardData card, int batches, java.util.UUID notifyPlayerId, int totalOutput) {
        if (card == null || !card.isEncoded() || batches <= 0) return;
        jobQueue.add(new CraftJob(card, batches, notifyPlayerId, totalOutput));
        setChanged();
    }

    private void sendJobFinishedPopup(ServerLevel level, java.util.UUID playerId, ItemStack output, int totalOutput) {
        if (playerId == null || output.isEmpty()) return;
        var sp = level.getServer().getPlayerList().getPlayer(playerId);
        if (sp != null) {
            var msg = net.minecraft.network.chat.Component.literal("[Digital Storage] Finished ")
                .append(net.minecraft.network.chat.Component.literal(totalOutput + "x ").withStyle(net.minecraft.ChatFormatting.AQUA))
                .append(output.getHoverName())
                .withStyle(net.minecraft.ChatFormatting.GREEN);
            sp.sendSystemMessage(msg, true);
        }
    }

    private void checkAndSendCompletionNotice(ServerLevel level, ItemStack finishedItem) {
        for (ItemStack rem : inFlightOutputs) {
            if (ItemStack.isSameItemSameComponents(rem, finishedItem)) return;
        }
        for (CraftJob j : jobQueue) {
            if (ItemStack.isSameItemSameComponents(j.card().output(), finishedItem)) return;
        }
        for (int i = 0; i < pendingNotices.size(); i++) {
            CompletionNotice n = pendingNotices.get(i);
            if (ItemStack.isSameItemSameComponents(n.output(), finishedItem)) {
                pendingNotices.remove(i);
                i--;
                sendJobFinishedPopup(level, n.playerId(), n.output(), n.totalOutput());
            }
        }
    }

    private void setActiveLight(ServerLevel serverLevel, boolean active) {
        BlockState state = getBlockState();
        if (state.hasProperty(ProcessorBlock.ACTIVE) && state.getValue(ProcessorBlock.ACTIVE) != active) {
            serverLevel.setBlock(worldPosition, state.setValue(ProcessorBlock.ACTIVE, active), 3);
        }
    }

    public void serverTick(ServerLevel serverLevel) {
        if (!isOnline()) {
            progress = 0;
            statusCode = STATUS_OFFLINE;
            setActiveLight(serverLevel, false);
            return;
        }

        if (!enabled) {
            progress = 0;
            statusCode = STATUS_PAUSED;
            setActiveLight(serverLevel, false);
            return;
        }

        if (hasInductionCard()) { transferNetworkEnergy(serverLevel); }
        boolean hasAnyCard = !getEncodedCards().isEmpty();
        if (jobQueue.isEmpty() && !awaitingMachineOutput && inFlightOutputs.isEmpty() && inFlightFluids.isEmpty() && inFlightChemicals.isEmpty()) {
            progress = 0;
            statusCode = hasAnyCard ? STATUS_IDLE : STATUS_NO_CARDS;
            setActiveLight(serverLevel, false);
            return;
        }

        ArrayList<DiskDriveBlockEntity> drives = getConnectedDrives(serverLevel);
        ArrayList<IInventoryAccess> connectors = getConnectedConnectors(serverLevel);
        reconcileInFlightOutputs(serverLevel, drives, connectors);

        // 1. If waiting on an external processing machine, pull finished outputs back into storage
        if (awaitingMachineOutput && (!pendingMachineOutput.isEmpty() || !pendingMachineFluid.isEmpty() || !pendingMachineChem.isEmpty())) {
            setActiveLight(serverLevel, true);
            statusCode = STATUS_CRAFTING;
            int pulled = !pendingMachineOutput.isEmpty() ? pullFromAdjacentMachine(serverLevel, drives, connectors, pendingMachineOutput, pendingMachineCount) : 0;
            int pulledMb = !pendingMachineFluid.isEmpty() ? pullFluidFromAdjacentMachine(serverLevel, drives, pendingMachineFluid, pendingMachineFluidMb) : 0;
            long pulledChem = (!pendingMachineChem.isEmpty() && MEKANISM_LOADED) ? com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.pullChemicalFromAdjacentMachine(serverLevel, worldPosition, getMachineSearchOrder(), pendingMachineChem.getIdentifier(), pendingMachineChemMb) : 0L;
            if (pulledChem > 0L) { pendingMachineChemMb -= pulledChem; if (pendingMachineChemMb <= 0L) { pendingMachineChem = ChemicalAmount.EMPTY; pendingMachineChemMb = 0L; } setChanged(); }
            if (pulledMb > 0) { pendingMachineFluidMb -= pulledMb; if (pendingMachineFluidMb <= 0) { pendingMachineFluid = FluidStack.EMPTY; pendingMachineFluidMb = 0; } setChanged(); }
            if (pulled > 0) { pendingMachineCount -= pulled; if (pendingMachineCount <= 0) { pendingMachineOutput = ItemStack.EMPTY; pendingMachineCount = 0; } setChanged(); }
            if (pendingMachineCount <= 0 && pendingMachineFluidMb <= 0 && pendingMachineChemMb <= 0L) {
                awaitingMachineOutput = false; pendingMachineOutput = ItemStack.EMPTY; pendingMachineCount = 0;
                pendingMachineFluid = FluidStack.EMPTY; pendingMachineFluidMb = 0;
                pendingMachineChem = ChemicalAmount.EMPTY; pendingMachineChemMb = 0L;
                progress = 0; statusCode = STATUS_IDLE; setChanged();
            }
            return;
        }

        // 2. Pull next runnable Punch Card from the On-Demand Network Queue without tick-thrashing
        if (jobQueue.isEmpty()) {
            progress = 0;
            statusCode = STATUS_IDLE;
            setActiveLight(serverLevel, false);
            return;
        }
        int runnableIdx = -1;
        int fallbackStatus = STATUS_MISSING_ITEMS;
        for (int i = 0; i < jobQueue.size(); i++) {
            PunchCardData c = jobQueue.get(i).card();
            if (!hasInputsInNetwork(serverLevel, drives, connectors, c)) {
                if (i == 0) fallbackStatus = STATUS_MISSING_ITEMS;
                continue;
            }
            if (c.processing()) {
                if ((!c.condensedInputs().isEmpty() && !canInsertAllIntoMachine(serverLevel, c.condensedInputs())) || !canInsertAllFluidsIntoMachine(serverLevel, c.condensedFluidInputs()) || (!c.condensedChemicalInputs().isEmpty() && (!MEKANISM_LOADED || !com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.canInsertAllChemicalsIntoMachine(serverLevel, worldPosition, getMachineSearchOrder(), c.condensedChemicalInputs())))) {
                    if (i == 0) fallbackStatus = STATUS_NO_MACHINE;
                    continue;
                }
            } else if (!canInsertIntoNetwork(drives, connectors, c.output())) {
                if (i == 0) fallbackStatus = STATUS_STORAGE_FULL;
                continue;
            }
            runnableIdx = i;
            break;
        }
        if (runnableIdx < 0) {
            progress = 0;
            statusCode = fallbackStatus;
            setActiveLight(serverLevel, false);
            return;
        }
        if (runnableIdx > 0) {
            CraftJob readyJob = jobQueue.remove(runnableIdx);
            jobQueue.add(0, readyJob);
            progress = 0;
            setChanged();
        }
        PunchCardData targetCard = jobQueue.get(0).card();
        boolean fromQueue = true;
                // Advance progress
                setActiveLight(serverLevel, true);
                statusCode = STATUS_CRAFTING;
                progress++;
                int requiredTicks = getCraftTicks();
                if (progress < requiredTicks) {
                return;
                }
                progress = 0;
                int maxBatches = Math.min(getParallelBatchMultiplier(), jobQueue.get(0).batchesRemaining());
                int done = 0;
                if (!targetCard.processing()) {
                    while (done < maxBatches && !jobQueue.isEmpty()) {
                        if (!canInsertIntoNetwork(drives, connectors, targetCard.output())) { if (done == 0) statusCode = STATUS_STORAGE_FULL; break; }
                        if (!consumeInputsFromNetwork(serverLevel, drives, connectors, targetCard)) { if (done == 0) statusCode = STATUS_MISSING_ITEMS; break; }
                        ItemStack leftover = insertIntoNetwork(drives, connectors, targetCard.output().copy());
                        if (!leftover.isEmpty()) Containers.dropItemStack(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, leftover);
                        done++;
                        if (fromQueue) decrementQueueHead(serverLevel);
                    }
                    if (done > 0) setChanged();
                } else {
                    int totItems = 0, totFluidMb = 0; long totChemMb = 0L;
                    while (done < maxBatches && !jobQueue.isEmpty()) {
                        ArrayList<ItemStack> condensed = targetCard.condensedInputs();
                        if ((!condensed.isEmpty() && !canInsertAllIntoMachine(serverLevel, condensed)) || !canInsertAllFluidsIntoMachine(serverLevel, targetCard.condensedFluidInputs()) || (!targetCard.condensedChemicalInputs().isEmpty() && (!MEKANISM_LOADED || !com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.canInsertAllChemicalsIntoMachine(serverLevel, worldPosition, getMachineSearchOrder(), targetCard.condensedChemicalInputs())))) { if (done == 0) statusCode = STATUS_NO_MACHINE; break; }
                        List<ItemStack> consumed = consumeInputsCollecting(serverLevel, drives, connectors, targetCard);
                        if (consumed == null) { if (done == 0) statusCode = STATUS_MISSING_ITEMS; break; }
                        for (ItemStack actual : consumed) insertIntoAdjacentMachine(serverLevel, actual);
                        for (FluidStack fReq : targetCard.condensedFluidInputs()) insertFluidIntoAdjacentMachine(serverLevel, fReq.copy());
                        if (!targetCard.condensedChemicalInputs().isEmpty() && MEKANISM_LOADED) for (ChemicalAmount cReq : targetCard.condensedChemicalInputs()) com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.insertChemicalIntoAdjacentMachine(serverLevel, worldPosition, getMachineSearchOrder(), cReq.copy());
                        for (ItemStack cOut : targetCard.condensedOutputs()) addInFlightOutput(serverLevel, drives, connectors, cOut.copy());
                        for (FluidStack fOut : targetCard.condensedFluidOutputs()) addInFlightFluid(serverLevel, drives, fOut.copy());
                        for (ChemicalAmount cOut : targetCard.condensedChemicalOutputs()) addInFlightChemical(serverLevel, drives, cOut.copy());
                        totItems += targetCard.output().getCount();
                        if (!targetCard.condensedFluidOutputs().isEmpty()) totFluidMb += targetCard.condensedFluidOutputs().get(0).getAmount();
                        if (!targetCard.condensedChemicalOutputs().isEmpty()) totChemMb += targetCard.condensedChemicalOutputs().get(0).amount();
                        done++;
                        if (fromQueue) decrementQueueHead(serverLevel);
                    }
                    if (done > 0) {
                        if (waitForMachineOutput) {
                            awaitingMachineOutput = true;
                            pendingMachineOutput = targetCard.output().copyWithCount(1);
                            pendingMachineCount = totItems;
                            if (!targetCard.condensedFluidOutputs().isEmpty()) { FluidStack fOut = targetCard.condensedFluidOutputs().get(0); pendingMachineFluid = fOut.copyWithAmount(1); pendingMachineFluidMb = totFluidMb; }
                            if (!targetCard.condensedChemicalOutputs().isEmpty()) { ChemicalAmount cOut = targetCard.condensedChemicalOutputs().get(0); pendingMachineChem = cOut.copyWithAmount(1L); pendingMachineChemMb = totChemMb; }
                        } else { awaitingMachineOutput = false; pendingMachineOutput = ItemStack.EMPTY; pendingMachineCount = 0; }
                        setChanged();
                    }
                }
                }
                private void decrementQueueHead(ServerLevel serverLevel) {
                if (jobQueue.isEmpty()) return;
                CraftJob head = jobQueue.get(0);
                if (head.batchesRemaining() <= 1) {
                jobQueue.remove(0);
                if (head.notifyPlayerId() != null) {
                boolean stillInFlight = false;
                for (ItemStack inf : inFlightOutputs) {
                if (ItemStack.isSameItemSameComponents(inf, head.card().output())) { stillInFlight = true; break; }
                }
                if (stillInFlight) {
                pendingNotices.add(new CompletionNotice(head.card().output().copy(), head.totalOutput(), head.notifyPlayerId()));
                } else {
                sendJobFinishedPopup(serverLevel, head.notifyPlayerId(), head.card().output(), head.totalOutput());
                }
                }
                } else {
                jobQueue.set(0, new CraftJob(head.card(), head.batchesRemaining() - 1, head.notifyPlayerId(), head.totalOutput()));
                }
                }
                // --- Adjacent Machine Helpers (Processing Mode) ---
                private ArrayList<Direction> getMachineSearchOrder() {
                ArrayList<Direction> dirs = new ArrayList<>();
                Direction facing = getBlockState().hasProperty(ProcessorBlock.FACING) ? getBlockState().getValue(ProcessorBlock.FACING) : Direction.NORTH;
                dirs.add(facing);
                for (Direction d : Direction.values()) {
                if (d != facing) dirs.add(d);
                }
                return dirs;
                }
                private boolean isStorageCableOrConnector(ServerLevel level, BlockPos pos) {
                BlockState st = level.getBlockState(pos);
                return st.getBlock() instanceof IInventoryCable
                || st.getBlock() instanceof InventoryConnectorBlock
                || st.getBlock() instanceof AbstractStorageTerminalBlock
                || level.getBlockEntity(pos) instanceof DiskDriveBlockEntity
                || level.getBlockEntity(pos) instanceof ProcessorBlockEntity
                || level.getBlockEntity(pos) instanceof StockKeeperBlockEntity;
                }
                private boolean hasAdjacentMachine(ServerLevel level) {
                for (Direction dir : getMachineSearchOrder()) {
                BlockPos adj = worldPosition.relative(dir);
                if (isStorageCableOrConnector(level, adj)) continue;
                if (level.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite()) != null) {
                return true;
                }
                }
                return false;
                }
                private boolean canInsertAllIntoMachine(ServerLevel level, ArrayList<ItemStack> stacks) {
                for (Direction dir : getMachineSearchOrder()) {
                BlockPos adj = worldPosition.relative(dir);
                if (isStorageCableOrConnector(level, adj)) continue;
                ResourceHandler rh = level.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite());
                if (rh != null) {
                try (var tx = Transaction.openRoot()) {
                boolean allFit = true;
                for (ItemStack s : stacks) {
                int inserted = rh.insert(ItemResource.of(s), s.getCount(), tx);
                if (inserted < s.getCount()) {
                allFit = false;
                break;
                }
                }
                if (allFit) return true;
                }
                }
                }
                return false;
                }
                private void insertIntoAdjacentMachine(ServerLevel level, ItemStack stack) {
                for (Direction dir : getMachineSearchOrder()) {
                BlockPos adj = worldPosition.relative(dir);
                if (isStorageCableOrConnector(level, adj)) continue;
                ResourceHandler rh = level.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite());
                if (rh != null) {
                try (var tx = Transaction.openRoot()) {
                int inserted = rh.insert(ItemResource.of(stack), stack.getCount(), tx);
                if (inserted > 0) {
                tx.commit();
                stack.shrink(inserted);
                }
                }
                if (stack.isEmpty()) return;
                }
                }
                }
                private int pullFromAdjacentMachine(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack target, int maxCount) {
                int pulledTotal = 0;
                ItemResource targetRes = ItemResource.of(target);
                for (Direction dir : getMachineSearchOrder()) {
                if (pulledTotal >= maxCount) break;
                BlockPos adj = worldPosition.relative(dir);
                if (isStorageCableOrConnector(level, adj)) continue;
                ResourceHandler rh = level.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite());
                if (rh != null) {
                try (var tx = Transaction.openRoot()) {
                int extracted = rh.extract(targetRes, maxCount - pulledTotal, tx);
                if (extracted > 0) {
                ItemStack toStore = target.copyWithCount(extracted);
                ItemStack leftover = insertIntoNetwork(drives, connectors, toStore);
                int actuallyStored = extracted - leftover.getCount();
                if (actuallyStored > 0) {
                tx.commit();
                pulledTotal += actuallyStored;
                }
                }
                }
                }
                }
                return pulledTotal;
                }
            
    private boolean canInsertAllFluidsIntoMachine(ServerLevel level, ArrayList<FluidStack> fluids) {
        if (fluids.isEmpty()) return true;
        for (Direction dir : getMachineSearchOrder()) {
            BlockPos adj = worldPosition.relative(dir);
            if (isStorageCableOrConnector(level, adj)) continue;
            ResourceHandler<FluidResource> rh = level.getCapability(Capabilities.Fluid.BLOCK, adj, dir.getOpposite());
            if (rh != null) {
                try (var tx = Transaction.openRoot()) {
                    boolean allFit = true;
                    for (FluidStack fs : fluids) {
                        if (rh.insert(FluidResource.of(fs), fs.getAmount(), tx) < fs.getAmount()) { allFit = false; break; }
                    }
                    if (allFit) return true;
                }
            }
        }
        return false;
    }

    private void insertFluidIntoAdjacentMachine(ServerLevel level, FluidStack stack) {
        int rem = stack.getAmount();
        for (Direction dir : getMachineSearchOrder()) {
            if (rem <= 0) return;
            BlockPos adj = worldPosition.relative(dir);
            if (isStorageCableOrConnector(level, adj)) continue;
            ResourceHandler<FluidResource> rh = level.getCapability(Capabilities.Fluid.BLOCK, adj, dir.getOpposite());
            if (rh != null) {
                try (var tx = Transaction.openRoot()) {
                    int ins = rh.insert(FluidResource.of(stack), rem, tx);
                    if (ins > 0) { tx.commit(); rem -= ins; }
                }
            }
        }
    }

    private int pullFluidFromAdjacentMachine(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, FluidStack target, int maxMb) {
        int pulled = 0;
        FluidResource res = FluidResource.of(target);
        for (Direction dir : getMachineSearchOrder()) {
            if (pulled >= maxMb) break;
            BlockPos adj = worldPosition.relative(dir);
            if (isStorageCableOrConnector(level, adj)) continue;
            ResourceHandler<FluidResource> rh = level.getCapability(Capabilities.Fluid.BLOCK, adj, dir.getOpposite());
            if (rh != null) {
                try (var tx = Transaction.openRoot()) {
                    int ext = rh.extract(res, maxMb - pulled, tx);
                    if (ext > 0) {
                        int stored = insertFluidIntoNetwork(level, drives, target, ext);
                        if (stored > 0) {
                            try (var tx2 = Transaction.openRoot()) {
                                int actual = rh.extract(res, stored, tx2);
                                if (actual > 0) { tx2.commit(); pulled += actual; }
                            }
                        }
                    }
                }
            }
        }
        return pulled;
    }

    private int insertFluidIntoNetwork(ServerLevel level, ArrayList<DiskDriveBlockEntity> drives, FluidStack resource, int amountMb) {
        int rem = amountMb;
        DiskStorageManager mgr = DiskStorageManager.get(level);
        for (DiskDriveBlockEntity drive : drives) {
            if (rem <= 0) break;
            boolean changed = false;
            ModItemStackHandler disks = drive.getDiskInventory();
            for (int i = 0; i < disks.getSlots() && rem > 0; i++) {
                ItemStack ds = disks.getStackInSlot(i);
                if (!(ds.getItem() instanceof FluidStorageDiskItem di)) continue;
                UUID uuid = ds.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                long free = di.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : di.getCapacityMb() - mgr.getTotalStoredMb(uuid);
                if (free <= 0) continue;
                boolean merged = false;
                for (StoredFluidEntry e : mgr.getOrCreateFluidDisk(uuid)) {
                    if (e.matches(resource)) {
                        int step = (int) Math.min(rem, free);
                        e.grow(step); rem -= step; merged = true; break;
                    }
                }
                if (!merged && rem > 0) {
                    int step = (int) Math.min(rem, free);
                    mgr.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource, step));
                    rem -= step;
                }
                ds.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(mgr.getTotalStoredMb(uuid), di.getCapacityMb()));
                changed = true;
            }
            if (changed) { drive.setChanged(); drive.refreshLedStates(); }
        }
        if (amountMb - rem > 0) mgr.markUpdated();
        return amountMb - rem;
    }

    // --- Network Input Check & Extraction ---
    public long countAvailableInNetwork(ServerLevel serverLevel, ItemStack target) {
        return countAvailableInNetwork(serverLevel, target, false);
    }

    public long countAvailableInNetwork(ServerLevel serverLevel, ItemStack target, boolean allowTagSubst) {
        if (target.isEmpty()) return 0L;
        ArrayList<DiskDriveBlockEntity> drives = getConnectedDrives(serverLevel);
        ArrayList<IInventoryAccess> connectors = getConnectedConnectors(serverLevel);
        long count = allowTagSubst ? countInNetworkMatching(drives, connectors, target, true, "") : countInNetwork(drives, connectors, target);
        FluidStack fluid = getBucketFluid(target);
        if (!fluid.isEmpty()) {
            long emptyBuckets = countInNetwork(drives, connectors, new ItemStack(Items.BUCKET));
            long fluidBuckets = countFluidInNetwork(serverLevel, drives, fluid) / 1000L;
            count += Math.min(emptyBuckets, fluidBuckets);
        }
        return count;
    }

    public boolean hasInputsForBatches(ServerLevel serverLevel, PunchCardData card, int batches) {
        if (batches <= 0) return false;
        ArrayList<DiskDriveBlockEntity> drives = getConnectedDrives(serverLevel);
        ArrayList<IInventoryAccess> connectors = getConnectedConnectors(serverLevel);
        for (FluidStack fReq : card.condensedFluidInputs()) {
            if (countFluidInNetwork(serverLevel, drives, fReq) < (long) fReq.getAmount() * batches) return false;
        }
        if (!card.condensedChemicalInputs().isEmpty()) { if (!MEKANISM_LOADED) return false; for (ChemicalAmount cReq : card.condensedChemicalInputs()) if (com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.countChemicalInNetwork(serverLevel, worldPosition, cReq.getIdentifier()) < cReq.amount() * batches) return false; }
        long emptyBuckets = countInNetwork(drives, connectors, new ItemStack(Items.BUCKET));
        for (PunchCardData.TaggedIngredient ti : card.condensedTaggedInputs()) {
            ItemStack req = ti.template();
            long needed = (long) ti.count() * batches;
            long have = countInNetworkMatching(drives, connectors, req, card.allowTagSubstitution(), ti.tagId());
            if (have >= needed) continue;
            long deficit = needed - have;
            FluidStack fluid = getBucketFluid(req);
            if (!fluid.isEmpty() && emptyBuckets >= deficit && countFluidInNetwork(serverLevel, drives, fluid) >= deficit * 1000L) {
                emptyBuckets -= deficit;
                continue;
            }
            return false;
        }
        return true;
    }

    private boolean hasInputsInNetwork(ServerLevel serverLevel, ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, PunchCardData card) {
        for (FluidStack fReq : card.condensedFluidInputs()) {
            if (countFluidInNetwork(serverLevel, drives, fReq) < fReq.getAmount()) return false;
        }
        if (!card.condensedChemicalInputs().isEmpty()) { if (!MEKANISM_LOADED) return false; for (ChemicalAmount cReq : card.condensedChemicalInputs()) if (com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.countChemicalInNetwork(serverLevel, worldPosition, cReq.getIdentifier()) < cReq.amount()) return false; }
        long emptyBuckets = countInNetwork(drives, connectors, new ItemStack(Items.BUCKET));
        for (PunchCardData.TaggedIngredient ti : card.condensedTaggedInputs()) {
            ItemStack req = ti.template();
            long have = countInNetworkMatching(drives, connectors, req, card.allowTagSubstitution(), ti.tagId());
            if (have >= ti.count()) continue;
            long deficit = ti.count() - have;
            FluidStack fluid = getBucketFluid(req);
            if (!fluid.isEmpty() && emptyBuckets >= deficit && countFluidInNetwork(serverLevel, drives, fluid) >= deficit * 1000L) {
                emptyBuckets -= deficit;
                continue;
            }
            return false;
        }
        return true;
    }
    private List<ItemStack> consumeInputsCollecting(ServerLevel serverLevel, ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, PunchCardData card) {
        if (!hasInputsInNetwork(serverLevel, drives, connectors, card)) return null;
        for (FluidStack fReq : card.condensedFluidInputs()) {
            extractFluidFromNetwork(serverLevel, drives, fReq, fReq.getAmount());
        }
        if (!card.condensedChemicalInputs().isEmpty() && MEKANISM_LOADED) for (ChemicalAmount cReq : card.condensedChemicalInputs()) com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.consumeChemicalInNetwork(serverLevel, worldPosition, cReq.getIdentifier(), cReq.amount());
        List<ItemStack> collected = new ArrayList<>();
        for (PunchCardData.TaggedIngredient ti : card.condensedTaggedInputs()) {
            ItemStack req = ti.template();
            long have = countInNetworkMatching(drives, connectors, req, card.allowTagSubstitution(), ti.tagId());
            int fromItems = (int) Math.min(ti.count(), have);
            if (fromItems > 0) collected.addAll(extractFromNetworkMatching(drives, connectors, req, fromItems, card.allowTagSubstitution(), ti.tagId()));
            int deficit = ti.count() - fromItems;
            if (deficit > 0) {
                FluidStack fluid = getBucketFluid(req);
                if (!fluid.isEmpty()) {
                    extractFromNetwork(drives, connectors, new ItemStack(Items.BUCKET), deficit);
                    extractFluidFromNetwork(serverLevel, drives, fluid, deficit * 1000);
                    collected.add(req.copyWithCount(deficit));
                }
            }
        }
        return collected;
    }

    private boolean consumeInputsFromNetwork(ServerLevel serverLevel, ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, PunchCardData card) {
        if (!hasInputsInNetwork(serverLevel, drives, connectors, card)) return false;
        for (FluidStack fReq : card.condensedFluidInputs()) {
            extractFluidFromNetwork(serverLevel, drives, fReq, fReq.getAmount());
        }
        if (!card.condensedChemicalInputs().isEmpty() && MEKANISM_LOADED) for (ChemicalAmount cReq : card.condensedChemicalInputs()) com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.consumeChemicalInNetwork(serverLevel, worldPosition, cReq.getIdentifier(), cReq.amount());
        for (PunchCardData.TaggedIngredient ti : card.condensedTaggedInputs()) {
            ItemStack req = ti.template();
            long have = countInNetworkMatching(drives, connectors, req, card.allowTagSubstitution(), ti.tagId());
            int fromItems = (int) Math.min(ti.count(), have);
            if (fromItems > 0) extractFromNetworkMatching(drives, connectors, req, fromItems, card.allowTagSubstitution(), ti.tagId());
            int deficit = ti.count() - fromItems;
            if (deficit > 0) {
                FluidStack fluid = getBucketFluid(req);
                if (!fluid.isEmpty()) {
                    extractFromNetwork(drives, connectors, new ItemStack(Items.BUCKET), deficit);
                    extractFluidFromNetwork(serverLevel, drives, fluid, deficit * 1000);
                }
            }
        }
        return true;
    }
                private boolean canInsertIntoNetwork(ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack stack) {
                for (DiskDriveBlockEntity drive : drives) {
                CombinedDiskItemHandler combined = drive.getCombinedHandler();
                ItemStack sim = combined.insertItem(0, stack.copy(), true);
                if (sim.isEmpty()) return true;
                }
                for (IInventoryAccess conn : connectors) {
                if (conn.getPlatformHandler() instanceof ResourceHandler rh) {
                try (var tx = Transaction.openRoot()) {
                int ins = rh.insert(ItemResource.of(stack), stack.getCount(), tx);
                if (ins >= stack.getCount()) return true;
                }
                }
                }
                return false;
                }
    public static FluidStack getBucketFluid(ItemStack stack) {
        if (stack.isEmpty()) return FluidStack.EMPTY;
        if (stack.is(Items.MILK_BUCKET) && NeoForgeMod.MILK.isBound()) return new FluidStack(NeoForgeMod.MILK.get(), 1000);
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) return new FluidStack(bucket.content, 1000);
        var handler = stack.getCapability(Capabilities.Fluid.ITEM, net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack));
        if (handler != null && handler.size() == 1) {
            FluidResource res = handler.getResource(0);
            if (!res.isEmpty() && handler.getAmountAsLong(0) == 1000L) return res.toStack(1000);
        }
        return FluidStack.EMPTY;
    }
                // --- Network Traversal ---
                private HashSet<BlockPos> getAllNetworkPositions(ServerLevel serverLevel) {
                HashSet<BlockPos> visited = new HashSet<>();
                ArrayDeque<BlockPos> queue = new ArrayDeque<>();
                visited.add(worldPosition);
                queue.add(worldPosition);
                while (!queue.isEmpty()) {
                BlockPos curr = queue.poll();
                for (BlockPos cablePos : InventoryCableNetwork.getNetwork(serverLevel).getNetworkNodes(curr)) {
                if (visited.add(cablePos)) {
                queue.add(cablePos);
                }
                }
                for (Direction dir : Direction.values()) {
                BlockPos adj = curr.relative(dir);
                if (visited.contains(adj)) continue;
                BlockState adjState = serverLevel.getBlockState(adj);
                if (adjState.getBlock() instanceof IInventoryCable
                || adjState.getBlock() instanceof InventoryConnectorBlock
                || adjState.getBlock() instanceof AbstractStorageTerminalBlock
                || serverLevel.getBlockEntity(adj) instanceof IInventoryConnector
                || serverLevel.getBlockEntity(adj) instanceof DiskDriveBlockEntity) {
                visited.add(adj);
                queue.add(adj);
                }
                }
                }
                return visited;
                }
    private void transferNetworkEnergy(ServerLevel serverLevel) {
        BlockPos targetPos = getPointedInventoryPos();
        if (targetPos == null) return;
        Direction facing = getBlockState().getValue(ProcessorBlock.FACING);
        var targetEnergy = serverLevel.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, targetPos, facing.getOpposite());
        if (targetEnergy == null) return;
        int remaining = 32_000 << getOverclockCount();
        ArrayList<NetworkEnergizerBlockEntity> energizers = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, worldPosition, (lvl, be) -> {
            if (be instanceof NetworkEnergizerBlockEntity e && e.getEnergyStored() > 0) energizers.add(e);
        });
        for (NetworkEnergizerBlockEntity e : energizers) {
            if (remaining <= 0) break;
            int moved = net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil.move(e.getInternalEnergyHandler(), targetEnergy, remaining, null);
            if (moved > 0) {
                e.recordCommittedExtraction(moved);
                remaining -= moved;
            }
        }
    }

                private void refreshPerTickNetworkCache(ServerLevel serverLevel) {
                    long now = serverLevel.getGameTime();
                    if (now == cachedNetTick) return;
                    cachedNetTick = now;
                    ArrayList<DiskDriveBlockEntity> drives = new ArrayList<>();
                    ArrayList<IInventoryAccess> connectors = new ArrayList<>();
                    var seenAccess = Collections.newSetFromMap(new IdentityHashMap<IInventoryAccess, Boolean>());
                    StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, worldPosition, (lvl, blockEntity) -> {
                        if (blockEntity instanceof DiskDriveBlockEntity drive) {
                            drives.add(drive);
                        } else if (blockEntity instanceof IInventoryConnector conn) {
                            for (IInventoryAccess access : conn.getConnectedInventories()) {
                                if (seenAccess.add(access)) connectors.add(access);
                            }
                        }
                    });
                    drives.sort(Comparator.comparing(DiskDriveBlockEntity::getPriority).reversed());
                    cachedDrives = drives;
                    cachedConnectors = connectors;
                }

                private ArrayList<DiskDriveBlockEntity> getConnectedDrives(ServerLevel serverLevel) {
                    refreshPerTickNetworkCache(serverLevel);
                    return cachedDrives;
                }

                private ArrayList<IInventoryAccess> getConnectedConnectors(ServerLevel serverLevel) {
                    refreshPerTickNetworkCache(serverLevel);
                    return cachedConnectors;
                }
                private long countInNetworkMatching(ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack target, boolean allowTagSubst, String specificTagId) {
        if (!allowTagSubst) return countInNetwork(drives, connectors, target);
        long count = 0;
        var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity drive : drives) {
            var handler = drive.getCombinedResourceHandler();
            if (!seenHandlers.add(handler)) continue;
            for (int i = 0; i < handler.size(); i++) {
                ItemResource res = handler.getResource(i);
                if (!res.isEmpty() && PunchCardData.matchesIngredient(target, res.toStack(1), true, specificTagId)) {
                    count += handler.getAmountAsLong(i);
                }
            }
        }
        for (IInventoryAccess conn : connectors) {
            if (!seenHandlers.add(conn)) continue;
            Object raw = conn.getPlatformHandler();
            if (raw instanceof ResourceHandler rh) {
                if (!seenHandlers.add(rh)) continue;
                for (int i = 0; i < rh.size(); i++) {
                    if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty() && PunchCardData.matchesIngredient(target, res.toStack(1), true, specificTagId)) {
                        count += rh.getAmountAsLong(i);
                    }
                }
            } else if (raw instanceof ModItemStackHandler ih) {
                if (!seenHandlers.add(ih)) continue;
                for (int i = 0; i < ih.getSlots(); i++) {
                    ItemStack s = ih.getStackInSlot(i);
                    if (!s.isEmpty() && PunchCardData.matchesIngredient(target, s, true, specificTagId)) count += s.getCount();
                }
            }
        }
        return count;
    }

    private List<ItemStack> extractFromNetworkMatching(ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack target, int amount, boolean allowTagSubst, String specificTagId) {
        List<ItemStack> extractedStacks = new ArrayList<>();
        if (!allowTagSubst) {
            int taken = extractFromNetwork(drives, connectors, target, amount);
            if (taken > 0) extractedStacks.add(target.copyWithCount(taken));
            return extractedStacks;
        }
        int remaining = amount;
        var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity drive : drives) {
            if (remaining <= 0) break;
            var handler = drive.getCombinedResourceHandler();
            CombinedDiskItemHandler combined = drive.getCombinedHandler();
            if (!seenHandlers.add(handler)) continue;
            seenHandlers.add(combined);
            for (int i = 0; i < handler.size() && remaining > 0; i++) {
                ItemResource res = handler.getResource(i);
                if (!res.isEmpty() && PunchCardData.matchesIngredient(target, res.toStack(1), true, specificTagId)) {
                    int take = (int) Math.min(remaining, handler.getAmountAsLong(i));
                    if (take > 0) {
                        ItemStack proto = res.toStack(take);
                        combined.removeExact(proto);
                        extractedStacks.add(proto);
                        remaining -= take;
                    }
                }
            }
        }
        for (IInventoryAccess conn : connectors) {
            if (remaining <= 0) break;
            Object raw = conn.getPlatformHandler();
            if (raw instanceof ResourceHandler rh) {
                if (!seenHandlers.add(rh)) continue;
                for (int i = 0; i < rh.size() && remaining > 0; i++) {
                    if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty() && PunchCardData.matchesIngredient(target, res.toStack(1), true, specificTagId)) {
                        int take = (int) Math.min(remaining, rh.getAmountAsLong(i));
                        if (take > 0) {
                            try (var tx = Transaction.openRoot()) {
                                int actual = rh.extract(res, take, tx);
                                if (actual > 0) { tx.commit(); extractedStacks.add(res.toStack(actual)); remaining -= actual; }
                            }
                        }
                    }
                }
            } else if (raw instanceof ModItemStackHandler ih) {
                if (!seenHandlers.add(ih)) continue;
                for (int i = 0; i < ih.getSlots() && remaining > 0; i++) {
                    ItemStack s = ih.getStackInSlot(i);
                    if (!s.isEmpty() && PunchCardData.matchesIngredient(target, s, true, specificTagId)) {
                        int take = Math.min(remaining, s.getCount());
                        ItemStack taken = s.split(take);
                        ih.setStackInSlot(i, s);
                        if (!taken.isEmpty()) { extractedStacks.add(taken); remaining -= taken.getCount(); }
                    }
                }
            }
        }
        return extractedStacks;
    }

    private long countInNetwork(ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack target) {
                long count = 0;
                var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
                for (DiskDriveBlockEntity drive : drives) {
                var handler = drive.getCombinedResourceHandler();
                if (!seenHandlers.add(handler)) continue;
                for (int i = 0; i < handler.size(); i++) {
                ItemResource res = handler.getResource(i);
                if (!res.isEmpty() && res.matches(target)) {
                count += handler.getAmountAsLong(i);
                }
                }
                }
                for (IInventoryAccess conn : connectors) {
                if (!seenHandlers.add(conn)) continue;
                Object raw = conn.getPlatformHandler();
                if (raw instanceof ResourceHandler rh) {
                if (!seenHandlers.add(rh)) continue;
                for (int i = 0; i < rh.size(); i++) {
                if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty() && res.matches(target)) {
                count += rh.getAmountAsLong(i);
                }
                }
                } else if (raw instanceof ModItemStackHandler ih) {
                if (!seenHandlers.add(ih)) continue;
                for (int i = 0; i < ih.getSlots(); i++) {
                ItemStack s = ih.getStackInSlot(i);
                if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) {
                count += s.getCount();
                }
                }
                }
                }
                return count;
                }
                private int extractFromNetwork(ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack target, int amount) {
                int remaining = amount;
                var seenDriveHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
                for (DiskDriveBlockEntity drive : drives) {
                if (remaining <= 0) break;
                CombinedDiskItemHandler combined = drive.getCombinedHandler();
                seenDriveHandlers.add(drive.getCombinedResourceHandler());
                seenDriveHandlers.add(combined);
                long avail = 0;
                for (int i = 0; i < combined.getSlots(); i++) {
                ItemStack s = combined.getStackInSlot(i);
                if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) {
                avail += combined.getExactCountInSlot(i);
                }
                }
                int toTake = (int) Math.min(remaining, avail);
                if (toTake > 0) {
                combined.removeExact(target.copyWithCount(toTake));
                remaining -= toTake;
                }
                }
                ItemResource res = ItemResource.of(target);
                for (IInventoryAccess conn : connectors) {
                if (remaining <= 0) break;
                Object raw = conn.getPlatformHandler();
                if (raw instanceof ResourceHandler rh) {
                if (!seenDriveHandlers.add(rh)) continue;
                try (var tx = Transaction.openRoot()) {
                int taken = rh.extract(res, remaining, tx);
                if (taken > 0) {
                tx.commit();
                remaining -= taken;
                }
                }
                }
                }
                return amount - remaining;
                }
                private ItemStack insertIntoNetwork(ArrayList<DiskDriveBlockEntity> drives, ArrayList<IInventoryAccess> connectors, ItemStack stack) {
                if (stack.isEmpty()) return ItemStack.EMPTY;
                ItemStack remaining = stack.copy();
                var seenDriveHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
                for (DiskDriveBlockEntity drive : drives) {
                if (remaining.isEmpty()) break;
                CombinedDiskItemHandler combined = drive.getCombinedHandler();
                seenDriveHandlers.add(drive.getCombinedResourceHandler());
                seenDriveHandlers.add(combined);
                remaining = combined.insertItem(0, remaining, false);
                }
                for (IInventoryAccess conn : connectors) {
                if (remaining.isEmpty()) break;
                Object raw = conn.getPlatformHandler();
                if (raw instanceof ResourceHandler rh) {
                if (!seenDriveHandlers.add(rh)) continue;
                try (var tx = Transaction.openRoot()) {
                int inserted = rh.insert(ItemResource.of(remaining), remaining.getCount(), tx);
                if (inserted > 0) {
                tx.commit();
                remaining.shrink(inserted);
                }
                }
                }
                }
                return remaining;
                }
                private long countFluidInNetwork(ServerLevel serverLevel, ArrayList<DiskDriveBlockEntity> drives, FluidStack target) {
                if (target.isEmpty()) return 0;
                long totalMb = 0;
                DiskStorageManager manager = DiskStorageManager.get(serverLevel);
                for (DiskDriveBlockEntity drive : drives) {
                var disks = drive.getDiskInventory();
                for (int i = 0; i < disks.getSlots(); i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                if (entry.matches(target)) {
                totalMb += entry.getAmount();
                }
                }
                }
                }
                final long[] totalBox = new long[]{totalMb};
                boolean isXp = target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get());
                StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, worldPosition, (lvl, blockEntity) -> {
                if (lvl instanceof ServerLevel sl && blockEntity instanceof FluidConnectorBlockEntity fc) {
                totalBox[0] += fc.countFluidInAttachedTank(sl, target);
                } else if (isXp && blockEntity instanceof XpStorageUnitBlockEntity unit) {
                totalBox[0] += unit.getStoredXp() * XpHelper.MB_PER_XP;
                }
                });
                totalMb = totalBox[0];
                return totalMb;
                }
                private int extractFluidFromNetwork(ServerLevel serverLevel, ArrayList<DiskDriveBlockEntity> drives, FluidStack target, int amountMb) {
                if (target.isEmpty() || amountMb <= 0) return 0;
                int remaining = amountMb;
                DiskStorageManager manager = DiskStorageManager.get(serverLevel);
                for (DiskDriveBlockEntity drive : drives) {
                if (remaining <= 0) break;
                var disks = drive.getDiskInventory();
                boolean driveChanged = false;
                for (int i = 0; i < disks.getSlots(); i++) {
                if (remaining <= 0) break;
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                var entries = manager.getOrCreateFluidDisk(uuid);
                for (int j = 0; j < entries.size(); j++) {
                if (remaining <= 0) break;
                StoredFluidEntry entry = entries.get(j);
                if (entry.matches(target)) {
                int take = (int) Math.min(remaining, entry.getAmount());
                entry.shrink(take);
                remaining -= take;
                if (entry.getAmount() <= 0) {
                entries.remove(j);
                j--;
                }
                diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                driveChanged = true;
                }
                }
                }
                if (driveChanged) {
                drive.setChanged();
                drive.refreshLedStates();
                }
                }
                if (amountMb - remaining > 0) {
                manager.markUpdated();
                }
                final int[] remMb = new int[]{remaining};
                boolean isXpExt = target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get());
                var xpRes = FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
                StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, worldPosition, (lvl, blockEntity) -> {
                if (remMb[0] > 0 && lvl instanceof ServerLevel sl && blockEntity instanceof FluidConnectorBlockEntity fc) {
                remMb[0] -= fc.extractFluidFromAttachedTank(sl, target, remMb[0]);
                } else if (remMb[0] > 0 && isXpExt && blockEntity instanceof XpStorageUnitBlockEntity unit) {
                try (var tx = Transaction.openRoot()) {
                int taken = unit.getFluidHandler().extract(0, xpRes, remMb[0], tx);
                if (taken > 0) { tx.commit(); remMb[0] -= taken; }
                }
                }
                });
                remaining = remMb[0];
                return amountMb - remaining;
                }
                    public String getCustomName() {
        if (customName != null && !customName.isEmpty()) return customName;
        Component compName = this.components().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return compName != null ? compName.getString() : "";
    }
    public void setCustomName(String name) {
        String trimmed = name == null ? "" : name.trim();
        this.customName = trimmed.length() > 32 ? trimmed.substring(0, 32) : trimmed;
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
    @Nullable
    public BlockPos getPointedInventoryPos() {
        if (level == null) return null;
        for (Direction dir : getMachineSearchOrder()) {
            BlockPos adj = worldPosition.relative(dir);
            BlockState st = level.getBlockState(adj);
            if (st.isAir() || st.getBlock() instanceof IInventoryCable || st.getBlock() instanceof InventoryConnectorBlock || st.getBlock() instanceof AbstractStorageTerminalBlock
                || level.getBlockEntity(adj) instanceof DiskDriveBlockEntity || level.getBlockEntity(adj) instanceof ProcessorBlockEntity || level.getBlockEntity(adj) instanceof StockKeeperBlockEntity) continue;
            if (level.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite()) != null || level.getBlockEntity(adj) instanceof net.minecraft.world.Container) return adj;
        }
        return null;
    }
    @Override public @NotNull net.minecraft.nbt.CompoundTag getUpdateTag(@NotNull net.minecraft.core.HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Nullable @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() { return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this); }
    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
                super.saveAdditional(output);
                cards.serialize(output.child("Cards"));
                upgrades.serialize(output.child("Upgrades"));
                output.putBoolean("Enabled", enabled);
                output.putBoolean("WaitForMachineOutput", waitForMachineOutput);
        output.putString("CustomName", customName == null ? "" : customName);
                }
                @Override
                protected void loadAdditional(@NotNull ValueInput input) {
                super.loadAdditional(input);
                input.child("Cards").ifPresent(cards::deserialize);
                input.child("Upgrades").ifPresent(upgIn -> {
                    upgrades.deserialize(upgIn);
                    if (upgrades.getSlots() < 3) {
                        ItemStack s0 = upgrades.getSlots() > 0 ? upgrades.getStackInSlot(0).copy() : ItemStack.EMPTY;
                        ItemStack s1 = upgrades.getSlots() > 1 ? upgrades.getStackInSlot(1).copy() : ItemStack.EMPTY;
                        upgrades.setSize(3);
                        upgrades.setStackInSlot(0, s0);
                        upgrades.setStackInSlot(1, s1);
                    }
                });
                enabled = input.getBooleanOr("Enabled", true);
                waitForMachineOutput = input.getBooleanOr("WaitForMachineOutput", true);
        customName = input.getStringOr("CustomName", "");
                }
                @Override
                public @NotNull Component getDisplayName() {
                return (customName != null && !customName.isEmpty()) ? Component.literal(customName) : Component.translatable(advanced ? "block.tomsdigitalstorage.advanced_processor" : "block.tomsdigitalstorage.processor");
                }
                @Nullable
                @Override
                public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
                return new ProcessorMenu(containerId, playerInventory, this);
                }
                }
