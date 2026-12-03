package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.AbstractStorageTerminalBlock;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.block.InventoryConnectorBlock;
import com.tom.storagemod.block.entity.IInventoryConnector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class FluidHopperBlockEntity extends BlockEntity implements MenuProvider {
    private int cooldown = 0;
    private boolean exportMode = false;    // false = Import (Tank -> Network), true = Export (Network -> Tank)
    private boolean blacklistMode = false; // false = Whitelist, true = Blacklist

    private final SimpleContainer filterContainer = new SimpleContainer(9) {
        @Override
        public void setChanged() {
            super.setChanged();
            FluidHopperBlockEntity.this.setChanged();
        }
    };

    private final SimpleContainer upgradeContainer = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof OverclockUpgradeItem;
        }

        @Override
        public int getMaxStackSize() {
            return 4;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            FluidHopperBlockEntity.this.setChanged();
        }
    };

    public FluidHopperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_HOPPER.get(), pos, state);
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    public boolean isExportMode() {
        return exportMode;
    }

    public void toggleMode() {
        this.exportMode = !this.exportMode;
        this.setChanged();
    }

    public boolean isBlacklistMode() {
        return blacklistMode;
    }

    public void toggleBlacklistMode() {
        this.blacklistMode = !this.blacklistMode;
        this.setChanged();
    }

    public SimpleContainer getFilterContainer() {
        return filterContainer;
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }

    public int getOverclockCount() {
        ItemStack stack = upgradeContainer.getItem(0);
        return stack.getItem() instanceof OverclockUpgradeItem ? Math.min(4, stack.getCount()) : 0;
    }

    public int getIntervalTicks() {
        return switch (getOverclockCount()) {
            case 1 -> 8;
            case 2 -> 6;
            case 3 -> 4;
            case 4 -> 2;
            default -> 10;
        };
    }

    public int getTransferPerCycleMb() {
        return switch (getOverclockCount()) {
            case 1 -> 1000;
            case 2 -> 2000;
            case 3 -> 4000;
            case 4 -> 8000;
            default -> 500;
        };
    }

    public static Fluid extractFluidFromFilterItem(ItemStack filter) {
        if (filter.isEmpty()) return Fluids.EMPTY;
        if (filter.is(Items.MILK_BUCKET) && NeoForgeMod.MILK.isBound()) return NeoForgeMod.MILK.get();
        if (filter.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            return bucket.content;
        }
        ResourceHandler<FluidResource> handler = ItemAccess.forStack(filter).getCapability(Capabilities.Fluid.ITEM);
        if (handler != null) {
            for (int i = 0; i < handler.size(); i++) {
                FluidResource res = handler.getResource(i);
                if (!res.isEmpty()) {
                    return res.getFluid();
                }
            }
        }
        return Fluids.EMPTY;
    }

    public static ItemStack normalizeFilterStack(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        Fluid fluid = extractFluidFromFilterItem(stack);
        if (fluid == Fluids.EMPTY) return ItemStack.EMPTY;
        if (NeoForgeMod.MILK.isBound() && fluid.isSame(NeoForgeMod.MILK.get())) return new ItemStack(Items.MILK_BUCKET);
        if (stack.is(Items.MILK_BUCKET) || (stack.getItem() instanceof BucketItem b && b.content != Fluids.EMPTY)) {
            return stack.copyWithCount(1);
        }
        ItemStack bucket = fluid.getBucket().getDefaultInstance();
        return bucket.isEmpty() ? stack.copyWithCount(1) : bucket;
    }

    public int getActiveFilterCount() {
        int count = 0;
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            if (extractFluidFromFilterItem(filterContainer.getItem(i)) != Fluids.EMPTY) {
                count++;
            }
        }
        return count;
    }

    private boolean matchesFilter(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return false;
        boolean hasAny = false;
        boolean matched = false;
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            Fluid f = extractFluidFromFilterItem(filterContainer.getItem(i));
            if (f != Fluids.EMPTY) {
                hasAny = true;
                if (f.isSame(fluid)) {
                    matched = true;
                    break;
                }
            }
        }
        if (blacklistMode) {
            return !matched;
        }
        if (!hasAny) {
            return !exportMode;
        }
        return matched;
    }

    private static boolean isNetworkBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof IInventoryCable
            || state.getBlock() instanceof InventoryConnectorBlock
            || state.getBlock() instanceof AbstractStorageTerminalBlock
            || level.getBlockEntity(pos) instanceof IInventoryConnector
            || level.getBlockEntity(pos) instanceof DiskDriveBlockEntity
            || level.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (++cooldown < getIntervalTicks()) return;
        cooldown = 0;

        if (!isOnline()) return;

        Direction facing = getBlockState().getValue(FluidHopperBlock.FACING);
        BlockPos frontPos = worldPosition.relative(facing);
        BlockPos backPos = worldPosition.relative(facing.getOpposite());
        ResourceHandler<FluidResource> externalTank = null;
        if (!isNetworkBlock(serverLevel, frontPos)) {
            externalTank = serverLevel.getCapability(Capabilities.Fluid.BLOCK, frontPos, facing.getOpposite());
        }
        if (externalTank == null && !isNetworkBlock(serverLevel, backPos)) {
            externalTank = serverLevel.getCapability(Capabilities.Fluid.BLOCK, backPos, facing);
        }
        if (externalTank == null) return;

        List<DiskDriveBlockEntity> drives = getConnectedDrives(serverLevel);
        List<XpStorageUnitBlockEntity> xpUnits = getConnectedXpUnits(serverLevel);
        if (drives.isEmpty() && xpUnits.isEmpty()) return;

        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        int budget = getTransferPerCycleMb();

        if (!exportMode) {
            // IMPORT: External Tank -> Fluid Storage Disks
            for (int slot = 0; slot < externalTank.size() && budget > 0; slot++) {
                FluidResource res = externalTank.getResource(slot);
                if (res.isEmpty()) continue;
                if (!matchesFilter(res.getFluid())) continue;

                long avail = externalTank.getAmountAsLong(slot);
                int toPull = (int) Math.min(budget, avail);
                if (toPull <= 0) continue;

                try (var tx = Transaction.openRoot()) {
                    int pulled = externalTank.extract(slot, res, toPull, tx);
                    if (pulled > 0) {
                        int inserted = insertIntoNetwork(xpUnits, drives, manager, res.toStack(pulled), pulled, tx);
                        if (inserted == pulled) {
                            tx.commit();
                            budget -= inserted;
                        }
                    }
                }
            }
        } else {
            // EXPORT: Fluid Storage Disks -> External Tank
            if (!blacklistMode && getActiveFilterCount() == 0) return;

            for (XpStorageUnitBlockEntity unit : xpUnits) {
                if (budget <= 0) break;
                long availMb = unit.getStoredMb();
                if (availMb <= 0L) continue;
                Fluid xpFluid = ModFluids.LIQUID_XP_SOURCE.get();
                if (!matchesFilter(xpFluid)) continue;
                int toPush = (int) Math.min(budget, availMb);
                FluidResource res = FluidResource.of(xpFluid);
                try (var tx = Transaction.openRoot()) {
                    int accepted = externalTank.insert(res, toPush, tx);
                    if (accepted > 0) {
                        int taken = unit.getFluidHandler().extract(0, res, accepted, tx);
                        if (taken == accepted) {
                            tx.commit();
                            budget -= accepted;
                        }
                    }
                }
            }

            for (DiskDriveBlockEntity drive : drives) {
                if (budget <= 0) break;
                IItemHandler disks = drive.getDiskInventory();
                for (int i = 0; i < disks.getSlots() && budget > 0; i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
if (uuid == null) continue;
var snapshot = new ArrayList<>(manager.getOrCreateFluidDisk(uuid));
for (StoredFluidEntry entry : snapshot) {
if (budget <= 0) break;
if (entry.getAmount() <= 0) continue;
Fluid fluid = entry.getTemplate().getFluid();
if (!matchesFilter(fluid)) continue;
int toPush = (int) Math.min(budget, entry.getAmount());
FluidResource res = FluidResource.of(entry.getTemplate());
try (var tx = Transaction.openRoot()) {
int accepted = externalTank.insert(res, toPush, tx);
if (accepted > 0) {
int taken = extractFromDrives(drives, manager, entry.getTemplate(), accepted);
if (taken == accepted) {
tx.commit();
budget -= accepted;
}
}
}
}
}
}
}
}
private java.util.List<XpStorageUnitBlockEntity> getConnectedXpUnits(ServerLevel serverLevel) {
    var units = new java.util.ArrayList<XpStorageUnitBlockEntity>();
    for (BlockPos nodePos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
        if (serverLevel.getBlockEntity(nodePos) instanceof XpStorageUnitBlockEntity unit) {
            units.add(unit);
        }
    }
    return units;
}

private static int insertIntoNetwork(java.util.List<XpStorageUnitBlockEntity> xpUnits, java.util.List<DiskDriveBlockEntity> drives, DiskStorageManager manager, FluidStack resource, int amountMb, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
    int remaining = amountMb;
    if (!resource.isEmpty() && (resource.is(ModFluids.LIQUID_XP_SOURCE.get()) || resource.is(ModFluids.LIQUID_XP_FLOWING.get()))) {
        FluidResource res = FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
        for (XpStorageUnitBlockEntity unit : xpUnits) {
            if (remaining <= 0) break;
            int accepted = unit.getFluidHandler().insert(0, res, remaining, tx);
            if (accepted > 0) {
                remaining -= accepted;
            }
        }
    }
    if (remaining > 0) {
        remaining -= insertIntoDrives(drives, manager, resource, remaining);
    }
    return amountMb - remaining;
}

private java.util.List<DiskDriveBlockEntity> getConnectedDrives(ServerLevel serverLevel) {
var drives = new java.util.ArrayList<DiskDriveBlockEntity>();
for (BlockPos nodePos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
if (serverLevel.getBlockEntity(nodePos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
drives.add(drive);
}
}
drives.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
return drives;
}
private static int insertIntoDrives(java.util.List<DiskDriveBlockEntity> drives, DiskStorageManager manager, FluidStack resource, int amountMb) {
if (XpHelper.isLiquidXp(resource)) return 0;
int remaining = amountMb;
for (DiskDriveBlockEntity drive : drives) {
if (remaining <= 0) break;
boolean changed = false;
IItemHandler disks = drive.getDiskInventory();
for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
ItemStack diskStack = disks.getStackInSlot(i);
if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
if (uuid == null) continue;
long free = diskItem.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
if (free <= 0) continue;
for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
if (entry.matches(resource)) {
int step = (int) Math.min(remaining, free);
entry.grow(step);
remaining -= step;
diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
changed = true;
break;
}
}
}
for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
ItemStack diskStack = disks.getStackInSlot(i);
if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
if (uuid == null) continue;
long free = diskItem.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
if (free <= 0) continue;
int step = (int) Math.min(remaining, free);
manager.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource, step));
remaining -= step;
diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
changed = true;
}
if (changed) {
drive.setChanged();
drive.refreshLedStates();
}
}
int inserted = amountMb - remaining;
if (inserted > 0) manager.markUpdated();
return inserted;
}
private static int extractFromDrives(java.util.List<DiskDriveBlockEntity> drives, DiskStorageManager manager, FluidStack resource, int amountMb) {
int remaining = amountMb;
for (DiskDriveBlockEntity drive : drives) {
if (remaining <= 0) break;
boolean changed = false;
IItemHandler disks = drive.getDiskInventory();
for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
ItemStack diskStack = disks.getStackInSlot(i);
if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
if (uuid == null) continue;
var entries = manager.getOrCreateFluidDisk(uuid);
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
changed = true;
}
}
}
if (changed) {
drive.setChanged();
drive.refreshLedStates();
}
}
int extracted = amountMb - remaining;
if (extracted > 0) manager.markUpdated();
return extracted;
}
@Override
protected void saveAdditional(@NotNull ValueOutput output) {
super.saveAdditional(output);
output.putBoolean("ExportMode", exportMode);
output.putBoolean("BlacklistMode", blacklistMode);
for (int i = 0; i < filterContainer.getContainerSize(); i++) {
ItemStack filter = filterContainer.getItem(i);
if (!filter.isEmpty()) {
output.store("FilterItem" + i, ItemStack.CODEC, filter);
}
}
ItemStack upgrade = upgradeContainer.getItem(0);
if (!upgrade.isEmpty()) {
output.store("UpgradeItem", ItemStack.CODEC, upgrade);
}
}
@Override
protected void loadAdditional(@NotNull ValueInput input) {
super.loadAdditional(input);
exportMode = input.getBooleanOr("ExportMode", false);
blacklistMode = input.getBooleanOr("BlacklistMode", false);
for (int i = 0; i < filterContainer.getContainerSize(); i++) {
ItemStack loaded = input.read("FilterItem" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY);
if (i == 0 && loaded.isEmpty()) {
loaded = input.read("FilterItem", ItemStack.CODEC).orElse(ItemStack.EMPTY);
}
filterContainer.setItem(i, loaded);
}
upgradeContainer.setItem(0, input.read("UpgradeItem", ItemStack.CODEC).orElse(ItemStack.EMPTY));
}
@Override
public @NotNull Component getDisplayName() {
return Component.translatable("block.tomsdigitalstorage.fluid_inventory_hopper");
}
@Nullable
@Override
public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
return new FluidHopperMenu(containerId, playerInventory, this);
}
}
