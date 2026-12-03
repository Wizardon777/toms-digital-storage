package com.wizardon007.tomsdigitalstorage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;
import java.util.UUID;

public class DiskFluidHandler implements ResourceHandler<FluidResource> {
    public static final int FIXED_FLUID_SLOTS = 64;
    private final DiskDriveBlockEntity drive;

    public DiskFluidHandler(DiskDriveBlockEntity drive) {
        this.drive = drive;
    }

    @Override
    public int size() {
        if (!(drive.getLevel() instanceof ServerLevel) || !drive.isOnline()) return 0;
        return FIXED_FLUID_SLOTS;
    }

    private record FluidSlotTarget(StoredFluidEntry entry) {}

    private FluidSlotTarget resolveSlot(int index) {
        if (!(drive.getLevel() instanceof ServerLevel serverLevel) || !drive.isOnline()) return null;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        IItemHandler disks = drive.getDiskInventory();

        int cursor = 0;
        for (int i = 0; i < disks.getSlots(); i++) {
            ItemStack diskStack = disks.getStackInSlot(i);
            if (diskStack.getItem() instanceof FluidStorageDiskItem) {
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid != null) {
                    List<StoredFluidEntry> entries = manager.getOrCreateFluidDisk(uuid);
                    if (index < cursor + entries.size()) {
                        return new FluidSlotTarget(entries.get(index - cursor));
                    }
                    cursor += entries.size();
                }
            }
        }
        return null;
    }

    @Override
    public FluidResource getResource(int index) {
        FluidSlotTarget target = resolveSlot(index);
        if (target == null || target.entry.getAmount() <= 0) return FluidResource.EMPTY;
        return FluidResource.of(target.entry.getTemplate());
    }

    @Override
    public long getAmountAsLong(int index) {
        FluidSlotTarget target = resolveSlot(index);
        return target == null ? 0L : target.entry.getAmount();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        if (!(drive.getLevel() instanceof ServerLevel serverLevel) || !drive.isOnline()) return 0L;
        if (index != 0 && resolveSlot(index) == null) return 0L;

        IItemHandler disks = drive.getDiskInventory();
        long totalCap = 0L;
        for (int i = 0; i < disks.getSlots(); i++) {
            ItemStack diskStack = disks.getStackInSlot(i);
            if (diskStack.getItem() instanceof FluidStorageDiskItem diskItem) {
                if (diskItem.getCapacityMb() == Long.MAX_VALUE) return Long.MAX_VALUE;
                totalCap += diskItem.getCapacityMb();
            }
        }
        return index == 0 ? totalCap : getAmountAsLong(index);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return !resource.isEmpty();
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0 || !(drive.getLevel() instanceof ServerLevel serverLevel) || !drive.isOnline()) {
            return 0;
        }

        int inserted = insertInternal(serverLevel, resource, amount);
        if (inserted <= 0) return 0;

        final int rollbackAmount = inserted;
        new SnapshotJournal<Boolean>() {
            @Override
            protected Boolean createSnapshot() {
                return Boolean.TRUE;
            }

            @Override
            protected void revertToSnapshot(Boolean snapshot) {
                extractExactInternal(serverLevel, resource, rollbackAmount);
            }
        }.updateSnapshots(transaction);

        return inserted;
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0 || !(drive.getLevel() instanceof ServerLevel serverLevel) || !drive.isOnline()) {
            return 0;
        }

        int extracted = extractExactInternal(serverLevel, resource, amount);
        if (extracted <= 0) return 0;

        final int rollbackAmount = extracted;
        new SnapshotJournal<Boolean>() {
            @Override
            protected Boolean createSnapshot() {
                return Boolean.TRUE;
            }

            @Override
            protected void revertToSnapshot(Boolean snapshot) {
                insertInternal(serverLevel, resource, rollbackAmount);
            }
        }.updateSnapshots(transaction);

        return extracted;
    }

    private int insertInternal(ServerLevel serverLevel, FluidResource resource, int amount) {
        if (XpHelper.isLiquidXp(resource)) return 0;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        IItemHandler disks = drive.getDiskInventory();
        int remaining = amount;
        boolean changed = false;

        // 1. Merge into existing fluid entries first
        for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
            ItemStack diskStack = disks.getStackInSlot(i);
            if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;

            UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
            if (uuid == null) continue;

            long freeMb = diskItem.getCapacityMb() == Long.MAX_VALUE
                ? Long.MAX_VALUE
                : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
            if (freeMb <= 0) continue;

            List<StoredFluidEntry> entries = manager.getOrCreateFluidDisk(uuid);
            for (StoredFluidEntry entry : entries) {
                if (entry.matches(resource)) {
                    int step = (int) Math.min(remaining, freeMb);
                    entry.grow(step);
                    remaining -= step;
                    syncFluidDisk(manager, diskStack, diskItem, uuid);
                    changed = true;
                    break;
                }
            }
        }

        // 2. Allocate new fluid entry on any disk with free capacity
        for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
            ItemStack diskStack = disks.getStackInSlot(i);
            if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;

            UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
            if (uuid == null) continue;

            long freeMb = diskItem.getCapacityMb() == Long.MAX_VALUE
                ? Long.MAX_VALUE
                : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
            if (freeMb <= 0) continue;

            int step = (int) Math.min(remaining, freeMb);
            manager.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource.toStack(1), step));
            remaining -= step;
            syncFluidDisk(manager, diskStack, diskItem, uuid);
            changed = true;
        }

        if (changed) {
            drive.setChanged();
            drive.refreshLedStates();
        }
        return amount - remaining;
    }

    private int extractExactInternal(ServerLevel serverLevel, FluidResource resource, int amount) {
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        IItemHandler disks = drive.getDiskInventory();
        int remaining = amount;
        boolean changed = false;

        for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
            ItemStack diskStack = disks.getStackInSlot(i);
            if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;

            UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
            if (uuid == null) continue;

            List<StoredFluidEntry> entries = manager.getOrCreateFluidDisk(uuid);
            for (int j = 0; j < entries.size() && remaining > 0; j++) {
                StoredFluidEntry entry = entries.get(j);
                if (entry.matches(resource)) {
                    int take = (int) Math.min(remaining, entry.getAmount());
                    entry.shrink(take);
                    remaining -= take;
                    if (entry.getAmount() <= 0) {
                        entries.remove(j);
                        j--;
                    }
                    syncFluidDisk(manager, diskStack, diskItem, uuid);
                    changed = true;
                }
            }
        }

        if (changed) {
            drive.setChanged();
            drive.refreshLedStates();
        }
        return amount - remaining;
    }

    private void syncFluidDisk(DiskStorageManager manager, ItemStack diskStack, FluidStorageDiskItem diskItem, UUID uuid) {
        manager.markUpdated();
        diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
    }
}
