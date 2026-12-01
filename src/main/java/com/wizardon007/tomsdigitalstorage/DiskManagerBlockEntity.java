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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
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

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) return initialBatchSize;
            if (index == 1) return remainingToMove;
            if (index == 2) return isOnline() ? 1 : 0;
            if (index == 3) return dumpToNetwork ? 1 : 0;
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) initialBatchSize = value;
            if (index == 1) remainingToMove = value;
            if (index == 3) dumpToNetwork = (value == 1);
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof StorageDiskItem;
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

            if (level instanceof ServerLevel serverLevel) {
                ItemStack stack = getStackInSlot(slot);
                if (!stack.isEmpty() && stack.getItem() instanceof StorageDiskItem diskItem) {
                    if (!stack.has(ModDataComponents.DISK_UUID.get())) {
                        UUID newId = UUID.randomUUID();
                        stack.set(ModDataComponents.DISK_UUID.get(), newId);
                        stack.set(ModDataComponents.DISK_STATS.get(), new DiskStats(0, diskItem.getCapacity()));
                        DiskStorageManager.get(serverLevel).getOrCreateDisk(newId);
                    }
                }
            }
        }
    };

    public DiskManagerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_MANAGER.get(), pos, state);
    }

    public IItemHandler getInventory() {
        return inventory;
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
        setChanged();
    }

    public void serverTick(ServerLevel level) {
        if (!isOnline()) {
            initialBatchSize = 0;
            remainingToMove = 0;
            return;
        }

        ItemStack src = inventory.getStackInSlot(0);
        ItemStack dst = inventory.getStackInSlot(1);

        if (dumpToNetwork) {
            if (src.isEmpty()) {
                initialBatchSize = 0;
                remainingToMove = 0;
                return;
            }
            DiskStats srcStats = src.get(ModDataComponents.DISK_STATS.get());
            if (srcStats == null || srcStats.storedCount() <= 0) {
                initialBatchSize = 0;
                remainingToMove = 0;
                return;
            }
            if (initialBatchSize == 0) {
                initialBatchSize = srcStats.storedCount();
            }
            remainingToMove = srcStats.storedCount();

            int moved = dumpDiskToNetwork(level, src, 16);
            if (moved > 0) {
                remainingToMove = Math.max(0, remainingToMove - moved);
                setChanged();
            }
            return;
        }

        if (src.isEmpty() || dst.isEmpty()) {
            initialBatchSize = 0;
            remainingToMove = 0;
            return;
        }

        DiskStats srcStats = src.get(ModDataComponents.DISK_STATS.get());
        DiskStats dstStats = dst.get(ModDataComponents.DISK_STATS.get());

        if (srcStats == null || dstStats == null || srcStats.storedCount() <= 0) {
            initialBatchSize = 0;
            remainingToMove = 0;
            return;
        }

        int dstFree = dstStats.capacity() - dstStats.storedCount();
        int canMoveTotal = Math.min(srcStats.storedCount(), dstFree);

        if (canMoveTotal <= 0) {
            initialBatchSize = 0;
            remainingToMove = 0;
            return;
        }

        if (initialBatchSize == 0) {
            initialBatchSize = canMoveTotal;
        }
        remainingToMove = canMoveTotal;

        int moved = DiskStorageManager.get(level).transferItems(src, dst, 16);
        if (moved > 0) {
            remainingToMove = Math.max(0, canMoveTotal - moved);
            setChanged();
        }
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
        ItemStack remaining = stack;
        for (int s = 0; s < handler.getSlots() && !remaining.isEmpty(); s++) {
            remaining = handler.insertItem(s, remaining, false);
        }
        return remaining;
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
            	private List findConnectedDiskDrives(ServerLevel level) {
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
            	}