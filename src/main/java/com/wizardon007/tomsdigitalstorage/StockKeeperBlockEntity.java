package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public class StockKeeperBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_COUNT = 9;

    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_STOCK_REACHED = 1;
    public static final int STATUS_PROCESSING = 2;
    public static final int STATUS_MISSING_ITEMS = 3;
    public static final int STATUS_OFFLINE = 4;

    public static final class StockEntry {
        public ItemStack item = ItemStack.EMPTY;
        public FluidStack fluid = FluidStack.EMPTY;
        public long targetAmount = 64;
        public int batchSize = 1;
        public boolean enabled = false;
        public int status = STATUS_DISABLED;
        public long currentStock = 0L;
        public String errorDetail = "Disabled";

        public boolean isEmpty() {
            return item.isEmpty() && fluid.isEmpty();
        }

        public boolean isFluid() {
            return item.isEmpty() && !fluid.isEmpty();
        }

        public void clear() {
            item = ItemStack.EMPTY;
            fluid = FluidStack.EMPTY;
            targetAmount = 64;
            batchSize = 1;
            enabled = false;
            status = STATUS_DISABLED;
            currentStock = 0L;
            errorDetail = "Disabled";
        }
    }

    private final StockEntry[] entries = new StockEntry[SLOT_COUNT];
    private int tickCounter = 0;
    private boolean online = false;

    public StockKeeperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STOCK_KEEPER.get(), pos, state);
        for (int i = 0; i < SLOT_COUNT; i++) {
            entries[i] = new StockEntry();
        }
    }

    public StockEntry getEntry(int index) {
        if (index < 0 || index >= SLOT_COUNT) return new StockEntry();
        return entries[index];
    }

    public boolean isOnline() {
        return online;
    }

    public void setGhostItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT) return;
        StockEntry e = entries[slot];
        if (stack.isEmpty()) {
            e.clear();
        } else {
            e.item = stack.copyWithCount(1);
            e.fluid = FluidStack.EMPTY;
            e.targetAmount = 64;
            e.batchSize = 1;
            e.enabled = false;
            e.status = STATUS_DISABLED;
            e.currentStock = 0L;
            e.errorDetail = "Disabled (toggle ON to activate)";
        }
        setChanged();
        syncToViewers();
    }

    public void setGhostFluid(int slot, FluidStack fluid) {
        if (slot < 0 || slot >= SLOT_COUNT) return;
        StockEntry e = entries[slot];
        if (fluid.isEmpty()) {
            e.clear();
        } else {
            e.item = ItemStack.EMPTY;
            e.fluid = fluid.copyWithAmount(1000);
            e.targetAmount = 16000;
            e.batchSize = 1000;
            e.enabled = false;
            e.status = STATUS_DISABLED;
            e.currentStock = 0L;
            e.errorDetail = "Disabled (toggle ON to activate)";
        }
        setChanged();
        syncToViewers();
    }

    public void configureSlot(int slot, long targetAmount, int batchSize, boolean enabled) {
        if (slot < 0 || slot >= SLOT_COUNT) return;
        StockEntry e = entries[slot];
        if (e.isEmpty()) return;
        e.targetAmount = Math.max(1L, Math.min(1_000_000_000L, targetAmount));
        e.batchSize = Math.max(1, Math.min(1_000_000, batchSize));
        e.enabled = enabled;
        if (!enabled) {
            e.status = STATUS_DISABLED;
            e.errorDetail = "Disabled (toggle ON to activate)";
        } else {
            e.status = STATUS_STOCK_REACHED;
            e.errorDetail = "Checking network...";
        }
        setChanged();
        if (this.level instanceof ServerLevel serverLevel) {
            evaluateNetwork(serverLevel);
        }
        syncToViewers();
    }

    public void serverTick(ServerLevel serverLevel) {
        if (++tickCounter < 20) return;
        tickCounter = 0;

        boolean changed = evaluateNetwork(serverLevel);
        boolean anyProcessing = false;
        for (StockEntry e : entries) {
            if (e.enabled && !e.isEmpty() && e.status == STATUS_PROCESSING) {
                anyProcessing = true;
                break;
            }
        }
        BlockState state = getBlockState();
        if (state.hasProperty(StockKeeperBlock.ACTIVE) && state.getValue(StockKeeperBlock.ACTIVE) != anyProcessing) {
            serverLevel.setBlock(worldPosition, state.setValue(StockKeeperBlock.ACTIVE, anyProcessing), 3);
        }
        if (changed) {
            setChanged();
        }
        syncToViewers();
    }

    private boolean evaluateNetwork(ServerLevel serverLevel) {
        Set<BlockPos> network = StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition);
        List<ProcessorBlockEntity> processors = new ArrayList<>();
        boolean hasStorageNode = false;
        for (BlockPos pos : network) {
            if (pos.equals(worldPosition)) continue;
            BlockEntity be = serverLevel.getBlockEntity(pos);
            if (be instanceof ProcessorBlockEntity proc && proc.isOnline()) {
                processors.add(proc);
                hasStorageNode = true;
            } else if (be instanceof DiskDriveBlockEntity || be instanceof com.tom.storagemod.block.entity.InventoryConnectorBlockEntity) {
                hasStorageNode = true;
            }
        }

        boolean prevOnline = this.online;
        this.online = hasStorageNode;
        boolean dirty = (prevOnline != this.online);

        if (!this.online) {
            for (StockEntry e : entries) {
                if (!e.isEmpty() && e.enabled) {
                    if (e.status != STATUS_OFFLINE) dirty = true;
                    e.status = STATUS_OFFLINE;
                    e.errorDetail = "Offline (not connected to storage network)";
                }
            }
            return dirty;
        }

        List<NetworkCraftingPayload.CraftablePatternData> allPatterns = collectPatterns(processors);
        ProcessorBlockEntity probe = processors.isEmpty() ? null : processors.get(0);

        for (StockEntry e : entries) {
            if (e.isEmpty()) {
                e.status = STATUS_DISABLED;
                e.currentStock = 0L;
                e.errorDetail = "";
                continue;
            }
            if (!e.enabled) {
                if (e.status != STATUS_DISABLED) dirty = true;
                e.status = STATUS_DISABLED;
                e.errorDetail = "Disabled (toggle ON to activate)";
                continue;
            }

            long stock = (probe != null)
                ? (e.isFluid()
                    ? countAvailableFluid(serverLevel, network, e.fluid)
                    : probe.countAvailableInNetwork(serverLevel, e.item))
                : countFallbackStock(serverLevel, network, e);
            if (e.currentStock != stock) dirty = true;
            e.currentStock = stock;

            if (stock >= e.targetAmount) {
                if (e.status != STATUS_STOCK_REACHED) dirty = true;
                e.status = STATUS_STOCK_REACHED;
                e.errorDetail = "Stock reached (" + formatAmount(stock, e.isFluid()) + " / " + formatAmount(e.targetAmount, e.isFluid()) + ")";
                continue;
            }

            if (hasActiveJobFor(processors, e)) {
                if (e.status != STATUS_PROCESSING) dirty = true;
                e.status = STATUS_PROCESSING;
                e.errorDetail = "Processing on Processor (" + formatAmount(stock, e.isFluid()) + " / " + formatAmount(e.targetAmount, e.isFluid()) + ")";
                continue;
            }

            if (processors.isEmpty() || probe == null) {
                if (e.status != STATUS_MISSING_ITEMS) dirty = true;
                e.status = STATUS_MISSING_ITEMS;
                e.errorDetail = "No enabled Processor found on network";
                continue;
            }

            NetworkCraftingPayload.CraftablePatternData rootPattern = findRootPattern(allPatterns, e);
            if (rootPattern == null) {
                if (e.status != STATUS_MISSING_ITEMS) dirty = true;
                e.status = STATUS_MISSING_ITEMS;
e.errorDetail = "No Processor has a Punch Card for this " + (e.isFluid() ? "fluid" : "item");
continue;
}
long deficit = e.targetAmount - stock;
long desiredUnits = Math.min(deficit, Math.max(1L, e.batchSize));
int yieldPerBatch = e.isFluid()
? Math.max(1, rootPattern.fluidOutput().getAmount())
: Math.max(1, rootPattern.output().getCount());
int batches = Math.max(1, (int) Math.ceil((double) desiredUnits / yieldPerBatch));
CraftingPlanHelper.CraftPlan plan = CraftingPlanHelper.computePlan(
rootPattern,
batches,
allPatterns,
req -> probe.countAvailableInNetwork(serverLevel, req)
);
String fluidMissing = checkFluidInputs(serverLevel, network, rootPattern, batches);
if (!plan.canCraft() || fluidMissing != null) {
if (e.status != STATUS_MISSING_ITEMS) dirty = true;
e.status = STATUS_MISSING_ITEMS;
e.errorDetail = buildMissingDetail(plan, fluidMissing);
continue;
}
boolean queuedAll = true;
for (CraftingPlanHelper.CraftStep step : plan.steps()) {
ProcessorBlockEntity targetProc = findBestProcessorFor(processors, step.pattern());
PunchCardData card = targetProc != null ? findCardOnProcessor(targetProc, step.pattern()) : null;
if (targetProc == null || card == null) {
queuedAll = false;
e.status = STATUS_MISSING_ITEMS;
e.errorDetail = "Missing enabled Processor for sub-craft";
break;
}
targetProc.queueCraft(card, step.batches());
}
if (queuedAll) {
if (e.status != STATUS_PROCESSING) dirty = true;
e.status = STATUS_PROCESSING;
e.errorDetail = "Processing batch (" + formatAmount(stock, e.isFluid()) + " / " + formatAmount(e.targetAmount, e.isFluid()) + ")";
}
}
return dirty;
}
private long countFallbackStock(ServerLevel serverLevel, Collection<BlockPos> network, StockEntry e) {
long total = 0L;
for (BlockPos pos : network) {
if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive) {
if (e.isFluid()) {
                    var fh = drive.getCombinedFluidHandler();
                    for (int s = 0; s < fh.size(); s++) {
                        if (fh.getResource(s).matches(e.fluid)) {
                            total += fh.getAmountAsLong(s);
                        }
                    }
                } else {
                    var ih = drive.getCombinedResourceHandler();
                    for (int s = 0; s < ih.size(); s++) {
                        if (ih.getResource(s).matches(e.item)) {
                            total += ih.getAmountAsLong(s);
                        }
                    }
                }
}
}
return total;
}
private static long countAvailableFluid(ServerLevel serverLevel, Collection<BlockPos> network, FluidStack target) {
    long total = 0L;
    for (BlockPos pos : network) {
        if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive) {
            var fh = drive.getCombinedFluidHandler();
            for (int s = 0; s < fh.size(); s++) {
                if (fh.getResource(s).matches(target)) {
                    total += fh.getAmountAsLong(s);
                }
            }
        }
    }
    return total;
}

private static String checkFluidInputs(ServerLevel serverLevel, Collection<BlockPos> network, NetworkCraftingPayload.CraftablePatternData pattern, int batches) {
    for (FluidStack fi : pattern.fluidInputs()) {
        if (fi.isEmpty()) continue;
        long needed = (long) fi.getAmount() * batches;
        long avail = countAvailableFluid(serverLevel, network, fi);
        if (avail < needed) {
            return (needed - avail) + " mB " + fi.getHoverName().getString();
        }
    }
    return null;
}
private static String buildMissingDetail(CraftingPlanHelper.CraftPlan plan, @Nullable String fluidMissing) {
List<String> missingParts = new ArrayList<>();
if (fluidMissing != null) {
missingParts.add(fluidMissing);
}
for (CraftingPlanHelper.RawRequirement req : plan.rawRequirements()) {
if (req.isMissing()) {
long shortBy = req.needed() - req.available();
missingParts.add(shortBy + "x " + req.stack().getHoverName().getString());
if (missingParts.size() >= 3) break;
}
}
if (missingParts.isEmpty()) {
return "Missing ingredients";
}
return "Missing: " + String.join(", ", missingParts);
}
private static boolean hasActiveJobFor(List<ProcessorBlockEntity> processors, StockEntry entry) {
for (ProcessorBlockEntity proc : processors) {
for (ProcessorBlockEntity.ActiveJobSnapshot snap : proc.getActiveJobSnapshots()) {
if (entry.isFluid()) {
if (snap.output().isEmpty() && !snap.fluidOutput().isEmpty()
&& FluidStack.isSameFluidSameComponents(snap.fluidOutput(), entry.fluid)) {
return true;
}
} else {
if (!snap.output().isEmpty() && ItemStack.isSameItemSameComponents(snap.output(), entry.item)) {
return true;
}
}
}
}
return false;
}
private static NetworkCraftingPayload.CraftablePatternData findRootPattern(
List<NetworkCraftingPayload.CraftablePatternData> patterns,
StockEntry entry
) {
for (NetworkCraftingPayload.CraftablePatternData p : patterns) {
if (entry.isFluid()) {
if (p.isFluidPattern() && FluidStack.isSameFluidSameComponents(p.fluidOutput(), entry.fluid)) {
return p;
}
} else {
if (!p.output().isEmpty() && ItemStack.isSameItemSameComponents(p.output(), entry.item)) {
return p;
}
}
}
return null;
}
private static List<NetworkCraftingPayload.CraftablePatternData> collectPatterns(List<ProcessorBlockEntity> processors) {
List<NetworkCraftingPayload.CraftablePatternData> result = new ArrayList<>();
for (ProcessorBlockEntity proc : processors) {
if (!proc.isEnabled()) continue;
for (PunchCardData card : proc.getEncodedCards()) {
if (!card.isEncoded()) continue;
boolean hasItemOut = !card.output().isEmpty();
FluidStack primaryFluidOut = FluidStack.EMPTY;
for (FluidStack fo : card.fluidOutputs()) {
if (!fo.isEmpty()) {
primaryFluidOut = fo.copy();
break;
}
}
if (!hasItemOut && primaryFluidOut.isEmpty()) continue;
List<ItemStack> nonEmptyInputs = new ArrayList<>();
for (ItemStack in : card.inputs()) {
if (!in.isEmpty()) nonEmptyInputs.add(in.copy());
}
List<FluidStack> nonEmptyFluidInputs = new ArrayList<>();
for (FluidStack fi : card.fluidInputs()) {
if (!fi.isEmpty()) nonEmptyFluidInputs.add(fi.copy());
}
result.add(new NetworkCraftingPayload.CraftablePatternData(
hasItemOut ? card.output().copy() : ItemStack.EMPTY,
nonEmptyInputs,
primaryFluidOut,
nonEmptyFluidInputs,
card.processing()
));
}
}
return result;
}
private static ProcessorBlockEntity findBestProcessorFor(
List<ProcessorBlockEntity> processors,
NetworkCraftingPayload.CraftablePatternData pattern
) {
ProcessorBlockEntity best = null;
int lowestQueue = Integer.MAX_VALUE;
for (ProcessorBlockEntity proc : processors) {
if (!proc.isEnabled()) continue;
if (findCardOnProcessor(proc, pattern) != null) {
int q = proc.getQueuedBatchCount();
if (q < lowestQueue) {
lowestQueue = q;
best = proc;
}
}
}
return best;
}
private static PunchCardData findCardOnProcessor(
ProcessorBlockEntity proc,
NetworkCraftingPayload.CraftablePatternData pattern
) {
for (PunchCardData card : proc.getEncodedCards()) {
if (!card.isEncoded()) continue;
if (!pattern.output().isEmpty() && ItemStack.isSameItemSameComponents(card.output(), pattern.output())) {
return card;
}
if (pattern.isFluidPattern() && card.output().isEmpty()) {
for (FluidStack fo : card.fluidOutputs()) {
if (!fo.isEmpty() && FluidStack.isSameFluidSameComponents(fo, pattern.fluidOutput())) {
return card;
}
}
}
}
return null;
}
public static String formatAmount(long amt, boolean isFluid) {
if (!isFluid) return String.valueOf(amt);
if (amt >= 1000 && amt % 1000 == 0) return (amt / 1000) + " B";
return amt + " mB";
}
public void syncToPlayer(ServerPlayer player) {
List<StockKeeperSyncPayload.SlotSnapshot> list = new ArrayList<>(SLOT_COUNT);
for (int i = 0; i < SLOT_COUNT; i++) {
StockEntry e = entries[i];
list.add(new StockKeeperSyncPayload.SlotSnapshot(
e.item.copy(),
e.fluid.copy(),
e.targetAmount,
e.batchSize,
e.enabled,
e.status,
e.currentStock,
e.errorDetail
));
}
player.connection.send(new StockKeeperSyncPayload(worldPosition, online, list));
}
public void syncToViewers() {
if (!(this.level instanceof ServerLevel serverLevel)) return;
for (ServerPlayer player : serverLevel.players()) {
if (player.containerMenu instanceof StockKeeperMenu menu && menu.getBlockEntity() == this) {
syncToPlayer(player);
}
}
}
@Override
protected void saveAdditional(@NotNull ValueOutput output) {
super.saveAdditional(output);
for (int i = 0; i < SLOT_COUNT; i++) {
StockEntry e = entries[i];
if (!e.item.isEmpty()) {
output.store("Item" + i, ItemStack.OPTIONAL_CODEC, e.item);
}
if (!e.fluid.isEmpty()) {
output.store("Fluid" + i, FluidStack.OPTIONAL_CODEC, e.fluid);
}
output.putLong("Target" + i, e.targetAmount);
output.putInt("Batch" + i, e.batchSize);
output.putBoolean("Enabled" + i, e.enabled);
}
}
@Override
protected void loadAdditional(@NotNull ValueInput input) {
super.loadAdditional(input);
for (int i = 0; i < SLOT_COUNT; i++) {
StockEntry e = entries[i];
e.item = input.read("Item" + i, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
e.fluid = input.read("Fluid" + i, FluidStack.OPTIONAL_CODEC).orElse(FluidStack.EMPTY);
e.targetAmount = Math.max(1L, input.getLongOr("Target" + i, e.isFluid() ? 16000L : 64L));
e.batchSize = Math.max(1, input.getIntOr("Batch" + i, e.isFluid() ? 1000 : 1));
e.enabled = input.getBooleanOr("Enabled" + i, false);
e.status = e.isEmpty() ? STATUS_DISABLED : (e.enabled ? STATUS_STOCK_REACHED : STATUS_DISABLED);
e.errorDetail = e.enabled ? "Checking network..." : "Disabled (toggle ON to activate)";
}
}
@Override
public @NotNull Component getDisplayName() {
return Component.translatable("block.tomsdigitalstorage.stock_keeper");
}
@Nullable
@Override
public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
if (player instanceof ServerPlayer sp) {
if (this.level instanceof ServerLevel sl) {
evaluateNetwork(sl);
}
syncToPlayer(sp);
}
return new StockKeeperMenu(containerId, playerInventory, this);
}
}
