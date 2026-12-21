package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.NotNull;

public class DiskManagerMenu extends AbstractContainerMenu {
    private final DiskManagerBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public DiskManagerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv,
            (DiskManagerBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()),
            new SimpleContainerData(5));
    }

    public DiskManagerMenu(int containerId, Inventory playerInv, DiskManagerBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getContainerData());
    }

    private DiskManagerMenu(int containerId, Inventory playerInv, DiskManagerBlockEntity blockEntity, ContainerData data) {
        super(ModMenus.DISK_MANAGER_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());
        this.data = data;

        ModItemStackHandler handler = blockEntity.getInventory();
        // Slot 0: Source Disk (left) | Slot 1: Destination Disk (right)
        this.addSlot(new DiskSlot(handler, 0, 44, 35));
        this.addSlot(new DiskSlot(handler, 1, 116, 35));

        // Slot 2: Overclock Upgrade (up to 4)
        this.addSlot(new ResourceHandlerSlot(blockEntity.getUpgrades(), blockEntity.getUpgrades()::set, 0, 150, 35) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof OverclockUpgradeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 4;
            }
        });

        // Player Inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Player Hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public float getTransferProgress() {
        int total = data.get(0);
        int remaining = data.get(1);
        if (total <= 0) return 0.0f;
        int moved = Math.max(0, total - remaining);
        return Math.min(1.0f, (float) moved / total);
    }

    public boolean isTransferring() {
        return data.get(0) > 0 && data.get(1) > 0;
    }

    public int getTotalBatchItems() {
        return data.get(0);
    }

    public int getRemainingItems() {
        return data.get(1);
    }

    public boolean isOnline() {
        return this.data.get(2) == 1;
    }

    public boolean isDumpToNetwork() { return this.data.get(3) == 1; }
    public boolean isUnableToTransfer() { return this.data.get(4) == 1; }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == 0) {
            blockEntity.toggleDumpToNetwork();
            return true;
        }
        return false;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();

            if (index < 3) {
                if (!this.moveItemStackTo(stackInSlot, 3, 39, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (stackInSlot.getItem() instanceof OverclockUpgradeItem) {
                if (!this.moveItemStackTo(stackInSlot, 2, 3, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stackInSlot.getItem() instanceof StorageDiskItem || stackInSlot.getItem() instanceof FluidStorageDiskItem || stackInSlot.getItem() instanceof ChemicalStorageDiskItem) {
                int maxTargetSlot = isDumpToNetwork() ? 1 : 2;
                if (!this.moveItemStackTo(stackInSlot, 0, maxTargetSlot, false)) {
                    return ItemStack.EMPTY;
                }
            }
            	else {
                return ItemStack.EMPTY;
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(this.access, player, ModBlocks.DISK_MANAGER.get());
    }
}