package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class DiskManagerBlockEntity extends BlockEntity implements MenuProvider {
    private int initialBatchSize = 0;
    private int remainingToMove = 0;
    private boolean dumpToNetwork = false;
    private boolean unableToTransfer = false;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) return initialBatchSize;
            if (index == 1) return remainingToMove;
            if (index == 2) return isOnline() ? 1 : 0;
            if (index == 3) return dumpToNetwork ? 1 : 0;
            if (index == 4) return unableToTransfer ? 1 : 0;
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) initialBatchSize = value;
            if (index == 1) remainingToMove = value;
            if (index == 3) dumpToNetwork = (value == 1);
            if (index == 4) unableToTransfer = (value == 1);
        }

        @Override
        public int getCount() { return 5; }
    };

    private final ModItemStackHandler inventory = new ModItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof StorageDiskItem || stack.getItem() instanceof FluidStorageDiskItem || stack.getItem() instanceof ChemicalStorageDiskItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            initialBatchSize = 0;
            remainingToMove = 0;
            unableToTransfer = false;

            if (level instanceof ServerLevel serverLevel) {
                ItemStack stack = getStackInSlot(slot);
                if (!stack.isEmpty() && stack.getItem() instanceof StorageDiskItem diskItem) {
                    if (!stack.has(ModDataComponents.DISK_UUID.get())) {
                        UUID newId = UUID.randomUUID();
                        stack.set(ModDataComponents.DISK_UUID.get(), newId);
                        stack.set(ModDataComponents.DISK_STATS.get(), new DiskStats(0, diskItem.getCapacity()));
                        DiskStorageManager.get(serverLevel).getOrCreateDisk(newId);
                    }
                } else if (!stack.isEmpty() && stack.getItem() instanceof FluidStorageDiskItem fluidItem) {
                    if (!stack.has(ModDataComponents.DISK_UUID.get())) {
                        UUID newId = UUID.randomUUID();
                        stack.set(ModDataComponents.DISK_UUID.get(), newId);
                        stack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(0L, fluidItem.getCapacityMb()));
                        DiskStorageManager.get(serverLevel).getOrCreateFluidDisk(newId);
                    }
                } else if (!stack.isEmpty() && stack.getItem() instanceof ChemicalStorageDiskItem chemItem) {
                    if (!stack.has(ModDataComponents.DISK_UUID.get())) {
                        UUID newId = UUID.randomUUID();
                        stack.set(ModDataComponents.DISK_UUID.get(), newId);
                        stack.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(0L, chemItem.getCapacityMb()));
                        DiskStorageManager.get(serverLevel).getOrCreateChemicalDisk(newId);
                    }
                }
            }
        }
    };

    private final ModItemStackHandler upgrades = new ModItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof OverclockUpgradeItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 4;
        }
    };

    public DiskManagerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_MANAGER.get(), pos, state);
    }

    public ModItemStackHandler getInventory() {
        return inventory;
    }

    public ModItemStackHandler getUpgrades() {
        return upgrades;
    }

    public int getOverclockCount() {
        ItemStack stack = upgrades.getStackInSlot(0);
        return stack.getItem() instanceof OverclockUpgradeItem ? Math.min(4, stack.getCount()) : 0;
    }

    public int getItemTransferRate() {
        return 16 << getOverclockCount();
    }

    public int getFluidTransferRateMb() {
        return 4000 << getOverclockCount();
    }

    public ContainerData getContainerData() {
        return data;
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    public void toggleDumpToNetwork() {
        this.dumpToNetwork = !this.dumpToNetwork;
        this.initialBatchSize = 0;
        this.remainingToMove = 0;
            unableToTransfer = false;
        setChanged();
    }

    private void updateActiveState(ServerLevel level) {
        DiskManagerBlock.Status next = unableToTransfer
            ? DiskManagerBlock.Status.ERROR
            : ((initialBatchSize > 0 && remainingToMove > 0 && isOnline())
                ? DiskManagerBlock.Status.ACTIVE
                : DiskManagerBlock.Status.IDLE);
        BlockState state = getBlockState();
        if (state.hasProperty(DiskManagerBlock.STATUS) && state.getValue(DiskManagerBlock.STATUS) != next) {
            level.setBlock(worldPosition, state.setValue(DiskManagerBlock.STATUS, next), 3);
        }
    }

    public void serverTick(ServerLevel level) {
        serverTickInternal(level);
        updateActiveState(level);
    }

    private void serverTickInternal(ServerLevel level) {
        if (!isOnline()) {
            initialBatchSize = 0;
            remainingToMove = 0;
            unableToTransfer = false;
            return;
        }

        ItemStack src = inventory.getStackInSlot(0);
        ItemStack dst = inventory.getStackInSlot(1);

        if (dumpToNetwork) {
            if (src.isEmpty()) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = false; return;
            }
            if (src.getItem() instanceof ChemicalStorageDiskItem cItem) {
                ChemicalDiskStats cs = src.get(ModDataComponents.CHEMICAL_DISK_STATS.get());
                if (cs == null || cs.storedMb() <= 0) {
                    initialBatchSize = 0; remainingToMove = 0; unableToTransfer = false; return;
                }
                int movedMb = dumpChemicalDiskToNetwork(level, src, cItem, getFluidTransferRateMb());
                if (movedMb == 0) {
                    initialBatchSize = 0; remainingToMove = 0; unableToTransfer = true;
                } else {
                    unableToTransfer = false;
                    int buckets = (int) Math.max(1L, cs.storedMb() / 1000L);
                    if (initialBatchSize == 0) initialBatchSize = buckets;
                    remainingToMove = Math.max(0, buckets - Math.max(1, movedMb / 1000));
                    setChanged();
                }
                return;
            }
            if (src.getItem() instanceof FluidStorageDiskItem fItem) {
                FluidDiskStats fs = src.get(ModDataComponents.FLUID_DISK_STATS.get());
                if (fs == null || fs.storedMb() <= 0) {
                    initialBatchSize = 0; remainingToMove = 0; unableToTransfer = false; return;
                }
                int movedMb = dumpFluidDiskToNetwork(level, src, fItem, getFluidTransferRateMb());
                if (movedMb == 0) {
                    initialBatchSize = 0; remainingToMove = 0; unableToTransfer = true;
                } else {
                    unableToTransfer = false;
                    int buckets = (int) Math.max(1L, fs.storedMb() / 1000L);
                    if (initialBatchSize == 0) initialBatchSize = buckets;
                    remainingToMove = Math.max(0, buckets - Math.max(1, movedMb / 1000));
                    setChanged();
                }
                return;
            }
            DiskStats srcStats = src.get(ModDataComponents.DISK_STATS.get());
            if (srcStats == null || srcStats.storedCount() <= 0) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = false; return;
            }
            int moved = dumpDiskToNetwork(level, src, getItemTransferRate());
            if (moved == 0) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = true;
            } else {
                unableToTransfer = false;
                if (initialBatchSize == 0) initialBatchSize = srcStats.storedCount();
                remainingToMove = Math.max(0, srcStats.storedCount() - moved);
                setChanged();
            }
            return;
        }

        if (!src.isEmpty() && !dst.isEmpty() && src.getItem().getClass() != dst.getItem().getClass()) {
            initialBatchSize = 0; remainingToMove = 0; unableToTransfer = true; return;
        }
        if (src.isEmpty() || dst.isEmpty()) {
            initialBatchSize = 0;
            remainingToMove = 0;
            unableToTransfer = false;
            return;
        }

        if (src.getItem() instanceof ChemicalStorageDiskItem srcChem && dst.getItem() instanceof ChemicalStorageDiskItem dstChem) {
            ChemicalDiskStats cs = src.getOrDefault(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(0L, srcChem.getCapacityMb()));
            ChemicalDiskStats cd = dst.getOrDefault(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(0L, dstChem.getCapacityMb()));
            if (cs == null || cd == null || cs.storedMb() <= 0) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = false; return;
            }
            long freeMb = cd.capacityMb() - cd.storedMb();
            if (freeMb <= 0) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = true; return;
            }
            unableToTransfer = false;
            int buckets = (int) Math.max(1L, Math.min(cs.storedMb(), freeMb) / 1000L);
            if (initialBatchSize == 0) initialBatchSize = buckets;
            long movedMb = DiskStorageManager.get(level).transferChemicals(src, dst, getFluidTransferRateMb());
            remainingToMove = Math.max(0, buckets - (int) Math.max(1L, movedMb / 1000L));
            setChanged();
            return;
        }
        if (src.getItem() instanceof FluidStorageDiskItem srcFluid && dst.getItem() instanceof FluidStorageDiskItem dstFluid) {
            FluidDiskStats fs = src.getOrDefault(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(0L, srcFluid.getCapacityMb()));
            FluidDiskStats fd = dst.getOrDefault(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(0L, dstFluid.getCapacityMb()));
            if (fs == null || fd == null || fs.storedMb() <= 0) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = false; return;
            }
            long freeMb = fd.capacityMb() - fd.storedMb();
            if (freeMb <= 0) {
                initialBatchSize = 0; remainingToMove = 0; unableToTransfer = true; return;
            }
            unableToTransfer = false;
            int buckets = (int) Math.max(1L, Math.min(fs.storedMb(), freeMb) / 1000L);
            if (initialBatchSize == 0) initialBatchSize = buckets;
            remainingToMove = buckets;
            int movedMb = DiskStorageManager.get(level).transferFluids(src, dst, getFluidTransferRateMb());
            if (movedMb > 0) {
                remainingToMove = Math.max(0, buckets - Math.max(1, movedMb / 1000));
                setChanged();
            }
            return;
        }

        DiskStats srcStats = src.get(ModDataComponents.DISK_STATS.get());
        DiskStats dstStats = dst.get(ModDataComponents.DISK_STATS.get());

        if (srcStats == null || dstStats == null || srcStats.storedCount() <= 0) {
            initialBatchSize = 0;
            remainingToMove = 0;
            unableToTransfer = false;
            return;
        }

        int dstFree = dstStats.capacity() - dstStats.storedCount();
        int canMoveTotal = Math.min(srcStats.storedCount(), dstFree);

        if (canMoveTotal <= 0) {
            initialBatchSize = 0;
            remainingToMove = 0;
            unableToTransfer = true;
            return;
        }
        unableToTransfer = false;

        if (initialBatchSize == 0) {
            initialBatchSize = canMoveTotal;
        }
        remainingToMove = canMoveTotal;

        int moved = DiskStorageManager.get(level).transferItems(src, dst, getItemTransferRate());
        if (moved > 0) {
            remainingToMove = Math.max(0, canMoveTotal - moved);
            setChanged();
        }
    }

    private int dumpFluidDiskToNetwork(ServerLevel level, ItemStack srcDisk, FluidStorageDiskItem srcItem, int maxMb) {
        UUID srcUuid = srcDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcUuid == null) return 0;
        DiskStorageManager manager = DiskStorageManager.get(level);
        if (manager.getOrCreateFluidDisk(srcUuid).isEmpty()) return 0;
        int totalMoved = 0;
        for (DiskDriveBlockEntity drive : findConnectedDiskDrives(level)) {
            if (totalMoved >= maxMb) break;
            ModItemStackHandler disks = drive.getDiskInventory();
            for (int d = 0; d < disks.getSlots() && totalMoved < maxMb; d++) {
                ItemStack targetDisk = disks.getStackInSlot(d);
                if (!(targetDisk.getItem() instanceof FluidStorageDiskItem)) continue;
                UUID dstUuid = targetDisk.get(ModDataComponents.DISK_UUID.get());
                if (dstUuid == null || dstUuid.equals(srcUuid)) continue;
                int moved = manager.transferFluids(srcDisk, targetDisk, maxMb - totalMoved);
                if (moved > 0) { totalMoved += moved; drive.setChanged(); }
            }
        }
        if (totalMoved > 0) {
            srcDisk.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(srcUuid), srcItem.getCapacityMb()));
        }
        return totalMoved;
    }

    private int dumpDiskToNetwork(ServerLevel level, ItemStack srcDisk, int maxItems) {
        if (!(srcDisk.getItem() instanceof StorageDiskItem srcItem)) return 0;
        UUID srcUuid = srcDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcUuid == null) return 0;

        DiskStorageManager manager = DiskStorageManager.get(level);
        List<StoredEntry> entries = manager.getOrCreateDisk(srcUuid);
        if (entries.isEmpty()) return 0;

        int totalMoved = 0;

        // 1. Try pushing into Tom's Simple Storage Inventory Connector / Cable Connector first
        IInventoryAccess networkAccess = findConnectedNetworkInventory(level);
        if (networkAccess != null) {
            for (int i = 0; i < entries.size() && totalMoved < maxItems; i++) {
                StoredEntry entry = entries.get(i);
                if (entry.getCount() <= 0) continue;

                int toTry = (int) Math.min(maxItems - totalMoved, Math.min(entry.getTemplate().getMaxStackSize(), entry.getCount()));
                ItemStack candidate = entry.getTemplate().copyWithCount(toTry);
                ItemStack leftover = networkAccess.pushStack(candidate);
                int accepted = toTry - leftover.getCount();

                if (accepted > 0) {
                    entry.shrink(accepted);
                    if (entry.getCount() <= 0) {
                        entries.remove(i);
                        i--;
                    }
                    totalMoved += accepted;
                }
            }
        }

        // 2. Also push into any online Disk Drives on the cable network (sorted highest priority first)
        if (totalMoved < maxItems) {
            List<DiskDriveBlockEntity> drives = findConnectedDiskDrives(level);
            for (DiskDriveBlockEntity drive : drives) {
                if (totalMoved >= maxItems) break;
                CombinedDiskItemHandler handler = drive.getCombinedHandler();
                for (int i = 0; i < entries.size() && totalMoved < maxItems; i++) {
                    StoredEntry entry = entries.get(i);
                    if (entry.getCount() <= 0) continue;

                    int toTry = (int) Math.min(maxItems - totalMoved, Math.min(entry.getTemplate().getMaxStackSize(), entry.getCount()));
                    ItemStack candidate = entry.getTemplate().copyWithCount(toTry);
                    ItemStack leftover = insertIntoDriveHandler(handler, candidate);
                    int accepted = toTry - leftover.getCount();

                    if (accepted > 0) {
                        entry.shrink(accepted);
                        if (entry.getCount() <= 0) {
                            entries.remove(i);
                            i--;
                        }
                        totalMoved += accepted;
                    }
                }
            }
        }

        if (totalMoved > 0) {
            manager.markUpdated();
            int clamped = (int) Math.min(Integer.MAX_VALUE, manager.getTotalStored(srcUuid));
            srcDisk.set(ModDataComponents.DISK_STATS.get(), new DiskStats(clamped, srcItem.getCapacity()));
        }
        return totalMoved;
    }

    private static ItemStack insertIntoDriveHandler(CombinedDiskItemHandler handler, ItemStack stack) {
        return handler.insertItem(0, stack, false);
    }

    @Nullable
    private IInventoryAccess findConnectedNetworkInventory(ServerLevel level) {
        for (BlockPos nodePos : InventoryCableNetwork.getNetwork(level).getNetworkNodes(worldPosition)) {
            if (!nodePos.equals(worldPosition)
                && level.getBlockEntity(nodePos) instanceof IInventoryConnector connector
                && !(connector instanceof DiskDriveBlockEntity)) {
            	return connector.getMergedHandler();
            	}
            	}
            	for (Direction dir : Direction.values()) {
            	BlockPos adj = worldPosition.relative(dir);
            	if (level.getBlockEntity(adj) instanceof IInventoryConnector connector
            	&& !(connector instanceof DiskDriveBlockEntity)) {
            	return connector.getMergedHandler();
            	}
            	}
            	return null;
            	}
            	private List<DiskDriveBlockEntity> findConnectedDiskDrives(ServerLevel level) {
            	List drives = new ArrayList<>();
            	for (BlockPos nodePos : InventoryCableNetwork.getNetwork(level).getNetworkNodes(worldPosition)) {
            	if (level.getBlockEntity(nodePos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
            	drives.add(drive);
            	}
            	}
            	drives.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().ordinal()).reversed());
            	return drives;
            	}
            	@Override
            	protected void saveAdditional(@NotNull ValueOutput output) {
            	super.saveAdditional(output);
            	inventory.serialize(output.child("Disks"));
            	output.putBoolean("DumpToNetwork", dumpToNetwork);
            	}
            	@Override
            	protected void loadAdditional(@NotNull ValueInput input) {
            	super.loadAdditional(input);
            	input.child("Disks").ifPresent(inventory::deserialize);
            	this.dumpToNetwork = input.getBooleanOr("DumpToNetwork", false);
            	}
            	@Override
            	public @NotNull Component getDisplayName() {
            	return Component.translatable("block.tomsdigitalstorage.disk_manager");
            	}
            	@Nullable
            	@Override
            	public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
            	return new DiskManagerMenu(containerId, playerInventory, this);
            	}
            	
    private int dumpChemicalDiskToNetwork(ServerLevel level, ItemStack srcDisk, ChemicalStorageDiskItem srcItem, int maxMb) {
        UUID srcUuid = srcDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcUuid == null) return 0;
        DiskStorageManager manager = DiskStorageManager.get(level);
        if (manager.getOrCreateChemicalDisk(srcUuid).isEmpty()) return 0;
        int totalMoved = 0;
        for (DiskDriveBlockEntity drive : findConnectedDiskDrives(level)) {
            if (totalMoved >= maxMb) break;
            ModItemStackHandler disks = drive.getDiskInventory();
            for (int d = 0; d < disks.getSlots() && totalMoved < maxMb; d++) {
                ItemStack targetDisk = disks.getStackInSlot(d);
                if (!(targetDisk.getItem() instanceof ChemicalStorageDiskItem)) continue;
                UUID dstUuid = targetDisk.get(ModDataComponents.DISK_UUID.get());
                if (dstUuid == null || dstUuid.equals(srcUuid)) continue;
                long moved = manager.transferChemicals(srcDisk, targetDisk, maxMb - totalMoved);
                if (moved > 0) { totalMoved += (int) moved; drive.setChanged(); }
            }
        }
        if (totalMoved > 0) {
            srcDisk.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(manager.getTotalStoredChemicalMb(srcUuid), srcItem.getCapacityMb()));
        }
        return totalMoved;
    }
}
