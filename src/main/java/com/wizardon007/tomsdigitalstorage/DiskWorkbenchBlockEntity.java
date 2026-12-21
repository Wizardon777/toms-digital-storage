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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class DiskWorkbenchBlockEntity extends BlockEntity implements MenuProvider {
    private boolean blacklist = false;
    private boolean voidOverflow = false;
    private final ModItemStackHandler ghostFilters = new ModItemStackHandler(18);

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    private final net.minecraft.world.inventory.ContainerData data = new net.minecraft.world.inventory.ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? (isOnline() ? 1 : 0) : 0;
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return 1;
        }
    };

    public net.minecraft.world.inventory.ContainerData getContainerData() {
        return data;
    }

    private final ModItemStackHandler diskInventory = new ModItemStackHandler(1) {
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
            loadFilterFromDisk();
        }
    };

    public DiskWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_WORKBENCH.get(), pos, state);
    }

    public ModItemStackHandler getDiskInventory() {
        return diskInventory;
    }

    public ModItemStackHandler getGhostFilters() {
        return ghostFilters;
    }

    public boolean isBlacklist() {
        return blacklist;
    }

    public boolean isVoidOverflow() {
        return voidOverflow;
    }

    public void loadFilterFromDisk() {
        for (int i = 0; i < 18; i++) {
            ghostFilters.setStackInSlot(i, ItemStack.EMPTY);
        }
        ItemStack disk = diskInventory.getStackInSlot(0);
        if (disk.isEmpty()) {
            blacklist = false;
            voidOverflow = false;
            return;
        }
        DiskFilter filter = disk.getOrDefault(ModDataComponents.DISK_FILTER.get(), DiskFilter.EMPTY);
        blacklist = filter.blacklist();
        voidOverflow = filter.voidOverflow();
        List<ItemStack> items = filter.items();
        for (int i = 0; i < Math.min(18, items.size()); i++) {
            ghostFilters.setStackInSlot(i, items.get(i).copyWithCount(1));
        }
    }

    public void saveFilterToDisk() {
        ItemStack disk = diskInventory.getStackInSlot(0);
        if (disk.isEmpty()) return;

        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 18; i++) {
            ItemStack s = ghostFilters.getStackInSlot(i);
            if (!s.isEmpty()) {
                items.add(s.copyWithCount(1));
            }
        }
        if (items.isEmpty() && !blacklist && !voidOverflow) {
            disk.remove(ModDataComponents.DISK_FILTER.get());
        } else {
            disk.set(ModDataComponents.DISK_FILTER.get(), new DiskFilter(blacklist, voidOverflow, items));
        }
        setChanged();
    }

    public void toggleMode() {
    	if (!isOnline()) return;
        if (diskInventory.getStackInSlot(0).isEmpty()) return;
        blacklist = !blacklist;
        saveFilterToDisk();
    }

    public void toggleVoidOverflow() {
    	if (!isOnline()) return;
        if (diskInventory.getStackInSlot(0).isEmpty()) return;
        voidOverflow = !voidOverflow;
        saveFilterToDisk();
    }

    public void clearFilter() {
    	if (!isOnline()) return;
        for (int i = 0; i < 18; i++) {
            ghostFilters.setStackInSlot(i, ItemStack.EMPTY);
        }
        blacklist = false;
        voidOverflow = false;
        saveFilterToDisk();
    }

    public void partitionFromDiskContents() {
    	if (!isOnline()) return;
        ItemStack disk = diskInventory.getStackInSlot(0);
        if (disk.isEmpty() || !(level instanceof ServerLevel serverLevel)) return;

        UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
        if (uuid == null) return;

        List<StoredEntry> stored = DiskStorageManager.get(serverLevel).getOrCreateDisk(uuid);
        for (int i = 0; i < 18; i++) {
            if (i < stored.size()) {
                ghostFilters.setStackInSlot(i, stored.get(i).getTemplate().copyWithCount(1));
            } else {
                ghostFilters.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        blacklist = false;
        if (!isOnline()) return;
        saveFilterToDisk();
    }

    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
        super.saveAdditional(output);
        diskInventory.serialize(output.child("Disk"));
    }

    @Override
    protected void loadAdditional(@NotNull ValueInput input) {
        super.loadAdditional(input);
        input.child("Disk").ifPresent(diskInventory::deserialize);
        loadFilterFromDisk();
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("block.tomsdigitalstorage.disk_workbench");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
        return new DiskWorkbenchMenu(containerId, playerInventory, this);
    }
}
