package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class CombinedDiskItemHandler implements IItemHandler {
    private final DiskDriveBlockEntity drive;

    public CombinedDiskItemHandler(DiskDriveBlockEntity drive) {
        this.drive = drive;
    }

    private List<DiskDriveBlockEntity> getSortedConnectedDrives() {
        if (drive.getLevel() == null) return List.of(drive);

        List<DiskDriveBlockEntity> found = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        BlockPos start = drive.getBlockPos();
        visited.add(start);
        queue.add(start);

        while (!queue.isEmpty() && found.size() < 64) {
            BlockPos current = queue.poll();
            if (drive.getLevel().getBlockEntity(current) instanceof DiskDriveBlockEntity be) {
                found.add(be);
                for (Direction dir : Direction.values()) {
                    BlockPos next = current.relative(dir);
                    if (visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }

        // Sort highest priority first (HIGHEST -> HIGH -> NORMAL -> LOW -> LOWEST)
        found.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
        return found;
    }

    private boolean diskAllows(ItemStack diskStack, ItemStack candidate) {
        DiskFilter filter = diskStack.get(ModDataComponents.DISK_FILTER.get());
        return filter == null || filter.allows(candidate);
    }

    @Override
    public int getSlots() {
        if (!(drive.getLevel() instanceof ServerLevel serverLevel)) return 0;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);

        int totalEntries = 0;
        boolean hasAnyCapacity = false;

        for (DiskDriveBlockEntity d : getSortedConnectedDrives()) {
            IItemHandler disks = d.getDiskInventory();
            for (int i = 0; i < disks.getSlots(); i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (diskStack.getItem() instanceof StorageDiskItem diskItem) {
                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid != null) {
                        List<StoredEntry> entries = manager.getOrCreateDisk(uuid);
                        totalEntries += entries.size();
                        if (manager.getTotalStored(uuid) < diskItem.getCapacity()) {
                            hasAnyCapacity = true;
                        }
                    }
                }
            }
        }
        return hasAnyCapacity ? totalEntries + 1 : totalEntries;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        SlotTarget target = resolveSlot(slot);
        if (target == null) return ItemStack.EMPTY;
        int fullCount = (int) Math.min(Integer.MAX_VALUE, target.entry.getCount());
        return fullCount <= 0 ? ItemStack.EMPTY : target.entry.getTemplate().copyWithCount(fullCount);
    }

    public long getExactCountInSlot(int slot) {
        SlotTarget target = resolveSlot(slot);
        return target == null ? 0L : target.entry.getCount();
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !(drive.getLevel() instanceof ServerLevel serverLevel)) {
            return stack;
        }

        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        List<DiskDriveBlockEntity> sortedDrives = getSortedConnectedDrives();
        Set<DiskDriveBlockEntity> modifiedDrives = new HashSet<>();
        int remaining = stack.getCount();

        // Tier 1: Whitelisted disks first (Highest -> Lowest drive priority)
        // Tier 2: Unfiltered / Blacklisted disks second (Highest -> Lowest drive priority)
        for (boolean whitelistedPass : new boolean[] { true, false }) {
            for (DiskDriveBlockEntity d : sortedDrives) {
                if (remaining <= 0) break;
                IItemHandler disks = d.getDiskInventory();

                // 1. Merge into existing matching stacks on THIS drive
                for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof StorageDiskItem diskItem)) continue;
                    if (isWhitelisted(diskStack) != whitelistedPass) continue;
                    if (!diskAllows(diskStack, stack)) continue;

                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid == null) continue;

                    long freeSpace = diskItem.getCapacity() - manager.getTotalStored(uuid);
                    if (freeSpace <= 0) continue;

                    List<StoredEntry> entries = manager.getOrCreateDisk(uuid);
                    for (StoredEntry entry : entries) {
                        if (entry.matches(stack)) {
                            int toInsert = (int) Math.min(remaining, freeSpace);
                            if (!simulate) {
                                entry.grow(toInsert);
                                syncDiskState(manager, diskStack, diskItem, uuid);
                                modifiedDrives.add(d);
                            }
                            remaining -= toInsert;
                            break;
                        }
                    }
                }

                // 2. Allocate new entry on THIS drive
                for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof StorageDiskItem diskItem)) continue;
                    if (isWhitelisted(diskStack) != whitelistedPass) continue;
                    if (!diskAllows(diskStack, stack)) continue;

                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid == null) continue;

                    long freeSpace = diskItem.getCapacity() - manager.getTotalStored(uuid);
                    if (freeSpace <= 0) continue;

                    int toInsert = (int) Math.min(remaining, freeSpace);
                    if (!simulate) {
                        manager.getOrCreateDisk(uuid).add(new StoredEntry(stack, toInsert));
                        syncDiskState(manager, diskStack, diskItem, uuid);
                        modifiedDrives.add(d);
                    }
                    remaining -= toInsert;
                }
            }
        }

        // Pass 3: Void excess items if any disk in the priority order has Void Overflow enabled for this item
        if (remaining > 0) {
            outer:
            for (DiskDriveBlockEntity d : sortedDrives) {
                IItemHandler disks = d.getDiskInventory();
                for (int i = 0; i < disks.getSlots(); i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof StorageDiskItem)) continue;
                    DiskFilter filter = diskStack.get(ModDataComponents.DISK_FILTER.get());
                    if (filter != null && filter.shouldVoidOverflow(stack)) {
                        remaining = 0;
                        break outer;
                    }
                }
            }
        }

        if (!simulate && !modifiedDrives.isEmpty()) {
            for (DiskDriveBlockEntity d : modifiedDrives) {
                d.setChanged();
                d.refreshLedStates();
                serverLevel.invalidateCapabilities(d.getBlockPos());
            }
        }

        return remaining == 0 ? ItemStack.EMPTY : stack.copyWithCount(remaining);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0 || !(drive.getLevel() instanceof ServerLevel serverLevel)) {
            return ItemStack.EMPTY;
        }

        SlotTarget target = resolveSlot(slot);
        if (target == null) return ItemStack.EMPTY;

        int maxExtract = Math.min(amount, target.entry.getTemplate().getMaxStackSize());
        int extracted = (int) Math.min(maxExtract, target.entry.getCount());
        if (extracted <= 0) return ItemStack.EMPTY;

        ItemStack result = target.entry.getTemplate().copyWithCount(extracted);

        if (!simulate) {
            target.entry.shrink(extracted);
            boolean removedEntry = false;
            if (target.entry.getCount() <= 0) {
                target.diskEntries.remove(target.entryIndex);
                removedEntry = true;
            }

            DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            syncDiskState(manager, target.diskStack, target.diskItem, target.uuid);
            target.ownerDrive.setChanged();
            target.ownerDrive.refreshLedStates();

            if (removedEntry) {
                serverLevel.invalidateCapabilities(target.ownerDrive.getBlockPos());
            }
        }

        return result;
    }

    public void removeExact(ItemStack toRemove) {
        if (toRemove.isEmpty() || !(drive.getLevel() instanceof ServerLevel serverLevel)) return;

        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        Set<DiskDriveBlockEntity> modifiedDrives = new HashSet<>();
        int remaining = toRemove.getCount();
        boolean removedAnyEntry = false;

        for (DiskDriveBlockEntity d : getSortedConnectedDrives()) {
            if (remaining <= 0) break;
            IItemHandler disks = d.getDiskInventory();
            for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
            	ItemStack diskStack = disks.getStackInSlot(i);
            	if (!(diskStack.getItem() instanceof StorageDiskItem diskItem)) continue;
            	UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
            	if (uuid == null) continue;
            	List entries = manager.getOrCreateDisk(uuid);
            	for (int j = entries.size() - 1; j >= 0 && remaining > 0; j--) {
           		StoredEntry entry = (StoredEntry) entries.get(j);
            	if (entry.matches(toRemove)) {
            	int take = (int) Math.min(remaining, entry.getCount());
            	entry.shrink(take);
            	remaining -= take;
            	if (entry.getCount() <= 0) {
            	entries.remove(j);
            	removedAnyEntry = true;
            	}
            	syncDiskState(manager, diskStack, diskItem, uuid);
            	modifiedDrives.add(d);
            	}
            	}
            	}
            	}
            	for (DiskDriveBlockEntity d : modifiedDrives) {
            	d.setChanged();
            	d.refreshLedStates();
            	if (removedAnyEntry) {
            	serverLevel.invalidateCapabilities(d.getBlockPos());
            	}
            	}
            	}
            	@Override
            	public int getSlotLimit(int slot) {
            	return Integer.MAX_VALUE;
            	}
            	@Override
            	public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            	if (stack.isEmpty()) return false;
            	if (stack.getItem() instanceof StorageDiskItem) {
            	DiskStats stats = stack.get(ModDataComponents.DISK_STATS.get());
            	if (stats != null && stats.storedCount() > 0) return false;
            	}
            	for (DiskDriveBlockEntity d : getSortedConnectedDrives()) {
            	IItemHandler disks = d.getDiskInventory();
            	for (int i = 0; i < disks.getSlots(); i++) {
            	ItemStack diskStack = disks.getStackInSlot(i);
            	if (diskStack.getItem() instanceof StorageDiskItem) {
            	if (diskAllows(diskStack, stack)) return true;
            	DiskFilter filter = diskStack.get(ModDataComponents.DISK_FILTER.get());
            	if (filter != null && filter.shouldVoidOverflow(stack)) return true;
            	}
            	}
            	}
            	return false;
            	}
            	private void syncDiskState(DiskStorageManager manager, ItemStack diskStack, StorageDiskItem diskItem, UUID uuid) {
            	manager.markUpdated();
            	long total = manager.getTotalStored(uuid);
            	int clamped = (int) Math.min(Integer.MAX_VALUE, total);
            	diskStack.set(ModDataComponents.DISK_STATS.get(), new DiskStats(clamped, diskItem.getCapacity()));
            	}
            	private @Nullable SlotTarget resolveSlot(int virtualSlot) {
            	if (virtualSlot < 0 || !(drive.getLevel() instanceof ServerLevel serverLevel)) {
            	return null;
            	}
            	DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            	int cursor = 0;
            	for (DiskDriveBlockEntity d : getSortedConnectedDrives()) {
            	IItemHandler disks = d.getDiskInventory();
            	for (int i = 0; i < disks.getSlots(); i++) {
            	ItemStack diskStack = disks.getStackInSlot(i);
            	if (!(diskStack.getItem() instanceof StorageDiskItem diskItem)) continue;
            	UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
            	if (uuid == null) continue;
            	List entries = manager.getOrCreateDisk(uuid);
            	if (virtualSlot < cursor + entries.size()) {
            	int localIndex = virtualSlot - cursor;
            	return new SlotTarget(d, diskStack, diskItem, uuid, entries, localIndex, (StoredEntry) entries.get(localIndex));
            	}
            	cursor += entries.size();
            	}
            	}
            	return null;
            	}
            	private record SlotTarget(
            	DiskDriveBlockEntity ownerDrive,
            	ItemStack diskStack,
            	StorageDiskItem diskItem,
            	UUID uuid,
            	List diskEntries,
            	int entryIndex,
            	StoredEntry entry
            	) {}

            	private boolean isWhitelisted(ItemStack diskStack) {
                    DiskFilter filter = diskStack.get(ModDataComponents.DISK_FILTER.get());
                    return filter != null && !filter.blacklist() && !filter.items().isEmpty();
                }
}