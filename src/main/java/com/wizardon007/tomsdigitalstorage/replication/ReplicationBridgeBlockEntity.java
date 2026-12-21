package com.wizardon007.tomsdigitalstorage.replication;

import com.buuz135.replication.api.IMatterType;
import com.buuz135.replication.api.pattern.IMatterPatternHolder;
import com.buuz135.replication.api.pattern.MatterPattern;
import com.buuz135.replication.api.task.IReplicationTask;
import com.buuz135.replication.api.task.ReplicationTask;
import com.buuz135.replication.calculation.MatterCompound;
import com.buuz135.replication.calculation.MatterValue;
import com.buuz135.replication.calculation.ReplicationCalculation;
import com.buuz135.replication.network.DefaultMatterNetworkElement;
import com.buuz135.replication.network.MatterNetwork;
import com.hrznstudio.titanium.block_network.NetworkManager;
import com.hrznstudio.titanium.block_network.element.NetworkElement;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.wizardon007.tomsdigitalstorage.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ReplicationBridgeBlockEntity extends BlockEntity {
    private boolean unloaded = false;
    private int tickCounter = 0;

    private final ModItemStackHandler outputBuffer = new ModItemStackHandler(9) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final ResourceHandler<ItemResource> itemCapabilityHandler = new ResourceHandler<ItemResource>() {
        @Override public int size() { return outputBuffer.getSlots(); }
        @Override public ItemResource getResource(int index) { return ItemResource.of(outputBuffer.getStackInSlot(index)); }
        @Override public long getAmountAsLong(int index) { return outputBuffer.getStackInSlot(index).getCount(); }
        @Override public long getCapacityAsLong(int index, ItemResource res) { return res == null || res.isEmpty() ? 64 : Math.min(64, res.toStack(1).getMaxStackSize()); }
        @Override public boolean isValid(int index, ItemResource res) { return res != null && !res.isEmpty(); }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (resource == null || resource.isEmpty() || amount <= 0) return 0;
            if (level instanceof ServerLevel sl) {
                ItemStack leftover = pushToStorageNetwork(sl, resource.toStack(amount));
                int accepted = amount - leftover.getCount();
                if (leftover.isEmpty()) return amount;
                return accepted + outputBuffer.insert(index, ItemResource.of(leftover), leftover.getCount(), transaction);
            }
            return outputBuffer.insert(index, resource, amount, transaction);
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            if (resource == null || resource.isEmpty() || amount <= 0) return 0;
            if (level instanceof ServerLevel sl) {
                ItemStack leftover = pushToStorageNetwork(sl, resource.toStack(amount));
                int accepted = amount - leftover.getCount();
                if (leftover.isEmpty()) return amount;
                return accepted + outputBuffer.insert(ItemResource.of(leftover), leftover.getCount(), transaction);
            }
            return outputBuffer.insert(resource, amount, transaction);
        }

        @Override public int extract(int index, ItemResource res, int amt, TransactionContext tx) { return outputBuffer.extract(index, res, amt, tx); }
        @Override public int extract(ItemResource res, int amt, TransactionContext tx) { return outputBuffer.extract(res, amt, tx); }
    };

    public ReplicationBridgeBlockEntity(BlockPos pos, BlockState state) {
        super(ReplicationCompat.REPLICATION_BRIDGE_BE.get(), pos, state);
    }

    public ModItemStackHandler getBuffer() { return outputBuffer; }
    public ResourceHandler<ItemResource> getItemCapabilityHandler() { return itemCapabilityHandler; }

    @Override
    public void onLoad() {
        super.onLoad();
        unloaded = false;
        if (level instanceof ServerLevel sl) { ensureNetworkElement(); sl.scheduleTick(worldPosition, getBlockState().getBlock(), 1); }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloaded = true;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide() && !unloaded) {
            NetworkManager manager = NetworkManager.get(level);
            NetworkElement el = manager.getElement(worldPosition);
            if (el != null) {
                manager.removeElement(worldPosition);
                if (el.getNetwork() instanceof MatterNetwork mn) mn.removeElement(el);
            }
        }
    }

    private void ensureNetworkElement() {
        if (level == null || level.isClientSide()) return;
        NetworkManager manager = NetworkManager.get(level);
        if (manager.getElement(worldPosition) == null) {
            manager.addElement(new DefaultMatterNetworkElement(level, worldPosition));
        }
    }

    public @Nullable MatterNetwork getMatterNetwork() {
        if (level == null || level.isClientSide()) return null;
        ensureNetworkElement();
        NetworkElement el = NetworkManager.get(level).getElement(worldPosition);
        return (el != null && el.getNetwork() instanceof MatterNetwork mn) ? mn : null;
    }

    public boolean isStorageConnected() { return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition); }
    public boolean isMatterConnected() { return getMatterNetwork() != null; }

    public void serverTick() {
        if (!(level instanceof ServerLevel sl)) return;
        if (++tickCounter % 10 != 0) return;
        ensureNetworkElement();
        boolean changed = false;
        for (int i = 0; i < outputBuffer.getSlots(); i++) {
            ItemStack s = outputBuffer.getStackInSlot(i);
            if (s.isEmpty()) continue;
            ItemStack rem = pushToStorageNetwork(sl, s);
            if (rem.getCount() != s.getCount()) {
                outputBuffer.setStackInSlot(i, rem);
                changed = true;
            }
        }
        if (changed) setChanged();
        pullFromReplicators(sl);
    }

    private void pullFromReplicators(ServerLevel sl) {
        MatterNetwork mn = getMatterNetwork();
        if (mn == null) return;
        for (NetworkElement el : mn.getReplicators()) {
            BlockPos repPos = el.getPos();
            ResourceHandler<ItemResource> rh = sl.getCapability(Capabilities.Item.BLOCK, repPos, null);
            if (rh == null) {
                for (Direction dir : Direction.values()) {
                    rh = sl.getCapability(Capabilities.Item.BLOCK, repPos, dir);
                    if (rh != null) break;
                }
            }
            if (rh == null) continue;
            for (int slot = 0; slot < rh.size(); slot++) {
                ItemResource res = rh.getResource(slot);
                int avail = rh.getAmountAsInt(slot);
                if (res.isEmpty() || avail <= 0) continue;
                ItemStack toMove = res.toStack(avail);
                ItemStack leftover = pushToStorageNetwork(sl, toMove);
                int moved = avail - leftover.getCount();
                if (moved > 0) {
                    try (var tx = Transaction.openRoot()) {
                        int extracted = rh.extract(slot, res, moved, tx);
                        if (extracted > 0) tx.commit();
                    }
                }
            }
        }
    }

    private ItemStack pushToStorageNetwork(ServerLevel sl, ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ArrayList<DiskDriveBlockEntity> drives = new ArrayList<>();
        ArrayList<IInventoryAccess> connectors = new ArrayList<>();
        var seenAccess = Collections.newSetFromMap(new IdentityHashMap<IInventoryAccess, Boolean>());
        StorageNetworkHelper.forEachConnectedBlockEntity(sl, worldPosition, (lvl, be) -> {
            if (be instanceof DiskDriveBlockEntity drive) drives.add(drive);
            else if (be instanceof IInventoryConnector conn) {
                for (IInventoryAccess a : conn.getConnectedInventories()) if (seenAccess.add(a)) connectors.add(a);
            }
        });
        drives.sort(Comparator.comparing(DiskDriveBlockEntity::getPriority).reversed());
        ItemStack remaining = stack.copy();
        var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity drive : drives) {
            if (remaining.isEmpty()) break;
            CombinedDiskItemHandler combined = drive.getCombinedHandler();
            seenHandlers.add(drive.getCombinedResourceHandler());
            seenHandlers.add(combined);
            remaining = combined.insertItem(0, remaining, false);
        }
        for (IInventoryAccess conn : connectors) {
            if (remaining.isEmpty()) break;
            if (conn.getPlatformHandler() instanceof ResourceHandler rh && seenHandlers.add(rh)) {
                try (var tx = Transaction.openRoot()) {
                    int ins = rh.insert(ItemResource.of(remaining), remaining.getCount(), tx);
                    if (ins > 0) { tx.commit(); remaining.shrink(ins); }
                }
            }
        }
        return remaining;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public List<NetworkCraftingPayload.CraftablePatternData> collectReplicablePatterns() {
        MatterNetwork mn = getMatterNetwork();
        if (mn == null || level == null) return List.of();
        List<NetworkCraftingPayload.CraftablePatternData> out = new ArrayList<>();
        for (NetworkElement el : mn.getChipSuppliers()) {
            BlockEntity be = level.getBlockEntity(el.getPos());
            if (!(be instanceof IMatterPatternHolder holder)) continue;
            List<MatterPattern> pats = holder.getPatterns(level, be);
            if (pats == null) continue;
            for (MatterPattern pat : pats) {
                if (pat == null || pat.getStack().isEmpty() || pat.getCompletion() < 1.0f) continue;
                ItemStack stack = pat.getStack().copyWithCount(1);
                if (out.stream().anyMatch(ex -> !ex.output().isEmpty() && ItemStack.isSameItemSameComponents(ex.output(), stack))) continue;
                MatterCompound compound = ReplicationCalculation.getMatterCompound(stack);
                if (compound == null || compound.getValues().isEmpty()) continue;
List<NetworkCraftingPayload.MatterRequirementData> matterReqs = new ArrayList<>();
for (Map.Entry<IMatterType, MatterValue> entry : compound.getValues().entrySet()) {
IMatterType mType = entry.getKey();
MatterValue mVal = entry.getValue();
if (mType == null || mVal == null || mVal.getAmount() <= 0) continue;
long perItem = (long) Math.ceil(mVal.getAmount());
long avail = mn.calculateMatterAmount(mType);
float[] rgb = mType.getColor() != null ? mType.getColor().get() : new float[]{0.3f, 0.85f, 0.95f, 1.0f};
int r = rgb.length > 0 ? Math.max(0, Math.min(255, Math.round(rgb[0] * 255f))) : 80;
int g = rgb.length > 1 ? Math.max(0, Math.min(255, Math.round(rgb[1] * 255f))) : 210;
int b = rgb.length > 2 ? Math.max(0, Math.min(255, Math.round(rgb[2] * 255f))) : 240;
int color = 0xFF000000 | (r << 16) | (g << 8) | b;
matterReqs.add(new NetworkCraftingPayload.MatterRequirementData(mType.getName(), formatMatterName(mType.getName()), color, perItem, avail));
}
if (matterReqs.isEmpty()) continue;
out.add(new NetworkCraftingPayload.CraftablePatternData(stack, List.of(), FluidStack.EMPTY, List.of(), ChemicalAmount.EMPTY, List.of(), matterReqs, true, false));
}
}
return out;
}
public static String formatMatterName(String raw) {
if (raw == null || raw.isEmpty()) return "Matter";
String s = raw.contains(":") ? raw.substring(raw.indexOf(':') + 1) : raw;
StringBuilder sb = new StringBuilder();
for (String p : s.split("_")) {
if (p.isEmpty()) continue;
if (!sb.isEmpty()) sb.append(' ');
sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1).toLowerCase());
}
return sb.isEmpty() ? "Matter" : sb.toString();
}
public boolean startReplicationJob(ServerLevel sl, ItemStack target, int amount) {
if (target.isEmpty() || amount <= 0) return false;
MatterNetwork mn = getMatterNetwork();
if (mn == null) return false;
boolean hasPattern = collectReplicablePatterns().stream().anyMatch(p -> ItemStack.isSameItemSameComponents(p.output(), target));
if (!hasPattern) return false;
MatterCompound compound = ReplicationCalculation.getMatterCompound(target.copyWithCount(1));
if (compound == null || compound.getValues().isEmpty()) return false;
for (Map.Entry<IMatterType, MatterValue> entry : compound.getValues().entrySet()) {
long needed = (long) Math.ceil(entry.getValue().getAmount()) * (long) amount;
if (mn.calculateMatterAmount(entry.getKey()) < needed) return false;
}
ReplicationTask task = new ReplicationTask(target.copyWithCount(1), amount, IReplicationTask.Mode.MULTIPLE, worldPosition, false);
mn.getTaskManager().getPendingTasks().put(task.getUuid().toString(), task);
mn.onTaskValueChanged(task, sl);
return true;
}
public List<NetworkCraftingPayload.ActiveJobData> getActiveReplicationJobs() {
MatterNetwork mn = getMatterNetwork();
if (mn == null) return List.of();
List<NetworkCraftingPayload.ActiveJobData> list = new ArrayList<>();
for (IReplicationTask task : mn.getTaskManager().getPendingTasks().values()) {
if (task == null || !worldPosition.equals(task.getSource())) continue;
int total = Math.max(1, task.getTotalAmount());
int current = Math.max(0, Math.min(total, task.getCurrentAmount()));
int remaining = Math.max(1, total - current);
int permille = (int) Math.min(1000L, (current * 1000L) / total);
int status = !task.getReplicatorsOnTask().isEmpty() ? ProcessorBlockEntity.STATUS_CRAFTING : ProcessorBlockEntity.STATUS_IDLE;
list.add(new NetworkCraftingPayload.ActiveJobData(task.getReplicatingStack().copyWithCount(1), FluidStack.EMPTY, remaining, remaining, status, permille));
}
return list;
}
public boolean cancelMatchingReplicationJob(ServerLevel sl, ItemStack target) {
MatterNetwork mn = getMatterNetwork();
if (mn == null || target.isEmpty()) return false;
for (IReplicationTask task : mn.getTaskManager().getPendingTasks().values()) {
if (task != null && worldPosition.equals(task.getSource()) && ItemStack.isSameItemSameComponents(task.getReplicatingStack(), target)) {
mn.cancelTask(task.getUuid().toString(), sl);
return true;
}
}
return false;
}
public void cancelAllReplicationJobs(ServerLevel sl) {
MatterNetwork mn = getMatterNetwork();
if (mn == null) return;
var uuids = new ArrayList<String>();
for (IReplicationTask task : mn.getTaskManager().getPendingTasks().values()) {
if (task != null && worldPosition.equals(task.getSource())) uuids.add(task.getUuid().toString());
}
for (String id : uuids) mn.cancelTask(id, sl);
}
@Override
protected void saveAdditional(ValueOutput output) {
super.saveAdditional(output);
outputBuffer.serialize(output.child("OutputBuffer"));
}
@Override
protected void loadAdditional(ValueInput input) {
super.loadAdditional(input);
input.child("OutputBuffer").ifPresent(outputBuffer::deserialize);
}
}
