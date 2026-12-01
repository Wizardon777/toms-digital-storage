package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class FluidTerminalBlockEntity extends BlockEntity implements MenuProvider {
    public FluidTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_TERMINAL.get(), pos, state);
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    public List<DiskDriveBlockEntity> getConnectedDrives(ServerLevel serverLevel) {
        if (!isOnline()) return List.of();
        List<DiskDriveBlockEntity> drives = new ArrayList<>();
        for (BlockPos nodePos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
            if (serverLevel.getBlockEntity(nodePos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
                drives.add(drive);
            }
        }
        drives.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
        return drives;
    }

    public List<StoredFluidEntry> getAggregatedFluids(ServerLevel serverLevel) {
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        List<StoredFluidEntry> merged = new ArrayList<>();

        for (DiskDriveBlockEntity drive : getConnectedDrives(serverLevel)) {
            IItemHandler disks = drive.getDiskInventory();
            for (int i = 0; i < disks.getSlots(); i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;

                for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                    if (entry.getAmount() <= 0) continue;
                    boolean combined = false;
                    for (StoredFluidEntry existing : merged) {
                        if (existing.matches(entry.getTemplate())) {
                            existing.grow(entry.getAmount());
                            combined = true;
                            break;
                        }
                    }
                    if (!combined) {
                        merged.add(new StoredFluidEntry(entry.getTemplate(), entry.getAmount()));
                    }
                }
            }
        }
        return merged;
    }

    public int insertFluid(ServerLevel serverLevel, FluidStack resource, int amountMb) {
        if (resource.isEmpty() || amountMb <= 0 || !isOnline()) return 0;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        int remaining = amountMb;

        for (DiskDriveBlockEntity drive : getConnectedDrives(serverLevel)) {
            if (remaining <= 0) break;
            boolean driveChanged = false;
            IItemHandler disks = drive.getDiskInventory();

            // 1. Merge into disks that already contain this fluid
            for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;

                long free = diskItem.getCapacityMb() == Long.MAX_VALUE
                    ? Long.MAX_VALUE
                    : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
                if (free <= 0) continue;

                for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                    if (entry.matches(resource)) {
                        int step = (int) Math.min(remaining, free);
                        entry.grow(step);
                        remaining -= step;
                        diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                        driveChanged = true;
                        break;
                    }
                }
            }

            // 2. Allocate on any fluid disk with free capacity
            for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;

                long free = diskItem.getCapacityMb() == Long.MAX_VALUE
                    ? Long.MAX_VALUE
                    : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
                if (free <= 0) continue;

                int step = (int) Math.min(remaining, free);
                manager.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource, step));
                remaining -= step;
                diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                driveChanged = true;
            }

            if (driveChanged) {
            	drive.setChanged();
            	drive.refreshLedStates();
            	}
            	}
            	int inserted = amountMb - remaining;
            	if (inserted > 0) manager.markUpdated();
            	return inserted;
            	}
            	public int extractFluid(ServerLevel serverLevel, FluidStack resource, int amountMb) {
            	if (resource.isEmpty() || amountMb <= 0 || !isOnline()) return 0;
            	DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            	int remaining = amountMb;
            	for (DiskDriveBlockEntity drive : getConnectedDrives(serverLevel)) {
            	if (remaining <= 0) break;
            	boolean driveChanged = false;
            	IItemHandler disks = drive.getDiskInventory();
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
            	int extracted = amountMb - remaining;
            	if (extracted > 0) manager.markUpdated();
            	return extracted;
            	}
            	@Override
            	public @NotNull Component getDisplayName() {
            	return Component.translatable("block.tomsdigitalstorage.fluid_storage_terminal");
            	}
            	@Nullable
            	@Override
            	public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
            	return new FluidTerminalMenu(containerId, playerInventory, this);
            	}
            	}