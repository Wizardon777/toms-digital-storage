package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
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

import java.util.UUID;

public class DiskManagerBlockEntity extends BlockEntity implements MenuProvider {
    private int initialBatchSize = 0;
    private int remainingToMove = 0;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) return initialBatchSize;
            if (index == 1) return remainingToMove;
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) initialBatchSize = value;
            if (index == 1) remainingToMove = value;
        }

        @Override
        public int getCount() {
            return 2;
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
            // Reset progress tracking whenever either disk is swapped or removed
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

    public void serverTick(ServerLevel level) {
        ItemStack src = inventory.getStackInSlot(0);
        ItemStack dst = inventory.getStackInSlot(1);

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

    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
        super.saveAdditional(output);
        inventory.serialize(output.child("Disks"));
    }

    @Override
    protected void loadAdditional(@NotNull ValueInput input) {
        super.loadAdditional(input);
        input.child("Disks").ifPresent(inventory::deserialize);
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
