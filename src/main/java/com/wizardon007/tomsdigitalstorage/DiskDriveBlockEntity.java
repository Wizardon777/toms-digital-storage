package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.PlatformInventoryAccess;
import net.minecraft.core.Direction;
import java.util.Collection;
import java.util.List;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import com.tom.storagemod.util.Priority;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class DiskDriveBlockEntity extends BlockEntity implements MenuProvider, Priority.IPriority, IInventoryConnector {
    private final DiskLedState[] ledStates = new DiskLedState[8];
    private final int[] diskTypes = new int[8];

    public int[] getDiskTypes() {
        return diskTypes;
    }
    private int priorityIndex = 2; // 0=LOWEST, 1=LOW, 2=NORMAL, 3=HIGH, 4=HIGHEST
    private int clientOnline = 1;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) return priorityIndex;
            if (index == 1) return isOnline() ? 1 : 0;
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) priorityIndex = Math.max(0, Math.min(4, value));
            if (index == 1) clientOnline = value;
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    private final ModItemStackHandler diskInventory = new ModItemStackHandler(8) {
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
                if (!stack.isEmpty() && stack.getItem() instanceof FluidStorageDiskItem fluidDisk) {
                    if (!stack.has(ModDataComponents.DISK_UUID.get())) {
                        UUID newId = UUID.randomUUID();
                        stack.set(ModDataComponents.DISK_UUID.get(), newId);
                        stack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(0L, fluidDisk.getCapacityMb()));
                        DiskStorageManager.get(serverLevel).getOrCreateFluidDisk(newId);
                    }
                }
                if (!stack.isEmpty() && stack.getItem() instanceof ChemicalStorageDiskItem chemDisk) {
                    if (!stack.has(ModDataComponents.DISK_UUID.get())) {
                        UUID newId = UUID.randomUUID();
                        stack.set(ModDataComponents.DISK_UUID.get(), newId);
                        stack.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(0L, chemDisk.getCapacityMb()));
                        DiskStorageManager.get(serverLevel).getOrCreateChemicalDisk(newId);
                    }
                }
                refreshLedStates();
                serverLevel.invalidateCapabilities(worldPosition);
            }
        }
    };

    private final CombinedDiskItemHandler combinedHandler = new CombinedDiskItemHandler(this);
    private final ResourceHandler<ItemResource> combinedResourceHandler = new DiskResourceHandler(combinedHandler);
    private final DiskFluidHandler combinedFluidHandler = new DiskFluidHandler(this);

    public ResourceHandler<ItemResource> getCombinedResourceHandler() {
        return combinedResourceHandler;
    }

    public DiskDriveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_DRIVE.get(), pos, state);
        for (int i = 0; i < 8; i++) {
            ledStates[i] = DiskLedState.EMPTY;
        }
    }

    public ModItemStackHandler getDiskInventory() {
        return diskInventory;
    }

    public CombinedDiskItemHandler getCombinedHandler() {
        return combinedHandler;
    }

    public ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> getCombinedFluidHandler() {
        return combinedFluidHandler;
    }

    public ContainerData getContainerData() {
        return data;
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    public boolean isClientOnline() {
        return level != null && !level.isClientSide() ? isOnline() : (clientOnline == 1);
    }

    @Override
    public Priority getPriority() {
        return Priority.VALUES[Math.max(0, Math.min(4, priorityIndex))];
    }

    public void adjustPriority(int delta) {
        this.priorityIndex = Math.max(0, Math.min(4, this.priorityIndex + delta));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private final PlatformInventoryAccess.BlockInventoryAccess cableInventoryAccess =
    	    new PlatformInventoryAccess.BlockInventoryAccess();

    public void refreshCableNetwork(ServerLevel serverLevel) {
        if (!cableInventoryAccess.exists()) {
            cableInventoryAccess.onLoad(serverLevel, worldPosition, Direction.UP, () -> !this.isRemoved());
        }
        InventoryCableNetwork.getNetwork(serverLevel).markNodeInvalid(worldPosition);
    }

    	@Override
    	public void onLoad() {
    	    super.onLoad();
    	    if (level instanceof ServerLevel serverLevel) {
    	        refreshLedStates();
    	        refreshCableNetwork(serverLevel);
    	    }
    	}

    	@Override
    	public void setRemoved() {
    	    super.setRemoved();
    	    cableInventoryAccess.markInvalid();
    	    if (level != null && !level.isClientSide()) {
    	        InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition);
    	    }
    	}

    	@Override
    	public IInventoryAccess getMergedHandler() {
    	    return cableInventoryAccess;
    	}

    	@Override
    	public Collection<IInventoryAccess> getConnectedInventories() {
    	    return List.of(cableInventoryAccess);
    	}

    	@Override
    	public Collection<IInventoryConnector> getConnectedConnectors() {
    	    return List.of();
    	}

    	@Override
    	public boolean hasConnectedInventories() {
    	    return true;
    	}

    public DiskLedState[] getLedStates() {
        return ledStates;
    }

    public void refreshLedStates() {
        if (level == null || level.isClientSide()) return;
        boolean changed = false;
        for (int i = 0; i < 8; i++) {
            var stack = diskInventory.getStackInSlot(i);
            DiskLedState next = DiskLedState.fromStack(stack);
            int nextType = stack.getItem() instanceof ChemicalStorageDiskItem ? 3
                : (stack.getItem() instanceof FluidStorageDiskItem ? 2
                : (stack.getItem() instanceof StorageDiskItem ? 1 : 0));
            if (ledStates[i] != next || diskTypes[i] != nextType) {
                ledStates[i] = next;
                diskTypes[i] = nextType;
                changed = true;
            }
        }
        if (changed) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
        super.saveAdditional(output);
        diskInventory.serialize(output.child("Disks"));
        output.putInt("Priority", priorityIndex);
    }

    @Override
    protected void loadAdditional(@NotNull ValueInput input) {
        super.loadAdditional(input);
        input.child("Disks").ifPresent(diskInventory::deserialize);
        this.priorityIndex = Math.max(0, Math.min(4, input.getIntOr("Priority", 2)));
        for (int i = 0; i < 8; i++) {
            ledStates[i] = DiskLedState.fromStack(diskInventory.getStackInSlot(i));
        }
        for (int i = 0; i < 8; i++) {
            var stack = diskInventory.getStackInSlot(i);
            ledStates[i] = DiskLedState.fromStack(stack);
            diskTypes[i] = stack.getItem() instanceof ChemicalStorageDiskItem ? 3
                : (stack.getItem() instanceof FluidStorageDiskItem ? 2
                : (stack.getItem() instanceof StorageDiskItem ? 1 : 0));
        }
    }

    @Override
    public void handleUpdateTag(@NotNull ValueInput input) {
        super.handleUpdateTag(input);
        int[] ordinals = input.getIntArray("LedStates").orElse(new int[] { 0, 0, 0, 0, 0, 0, 0, 0 });
        for (int i = 0; i < Math.min(8, ordinals.length); i++) {
            int ord = ordinals[i];
            ledStates[i] = (ord >= 0 && ord < DiskLedState.values().length)
                ? DiskLedState.values()[ord]
                : DiskLedState.EMPTY;
        }
        int[] types = input.getIntArray("DiskTypes").orElse(new int[] { 0, 0, 0, 0, 0, 0, 0, 0 });
        for (int i = 0; i < Math.min(8, types.length); i++) {
            diskTypes[i] = types[i];
        }
   }

    @Override
    public void onDataPacket(@NotNull Connection net, @NotNull ValueInput input) {
        handleUpdateTag(input);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("block.tomsdigitalstorage.disk_drive");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
        return new DiskDriveMenu(containerId, playerInventory, this);
    }

    @Override
    public @NotNull net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.@NotNull Provider registries) {
        net.minecraft.nbt.CompoundTag tag = super.getUpdateTag(registries);
        int[] ordinals = new int[8];
        for (int i = 0; i < 8; i++) {
            ordinals[i] = ledStates[i].ordinal();
        }
        tag.putIntArray("LedStates", ordinals);
        tag.putIntArray("DiskTypes", diskTypes);
        return tag;
    }
    
    public int getComparatorSignal() {
        long stored = 0;
        long capacity = 0;
        for (int i = 0; i < 8; i++) {
            ItemStack stack = diskInventory.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() instanceof StorageDiskItem diskItem) {
                DiskStats stats = stack.getOrDefault(
                    ModDataComponents.DISK_STATS.get(),
                    new DiskStats(0, diskItem.getCapacity())
                );
                stored += stats.storedCount();
                capacity += stats.capacity();
            }
        }
        if (capacity == 0 || stored == 0) return 0;
        return 1 + (int) Math.min(14, (stored * 14) / capacity);
    }
}
