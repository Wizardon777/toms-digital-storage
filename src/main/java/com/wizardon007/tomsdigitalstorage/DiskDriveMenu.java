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
import org.jetbrains.annotations.NotNull;

public class DiskDriveMenu extends AbstractContainerMenu {
    private final DiskDriveBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public DiskDriveMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv,
            (DiskDriveBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()),
            new SimpleContainerData(2));
    }

    public DiskDriveMenu(int containerId, Inventory playerInv, DiskDriveBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getContainerData());
    }

    public boolean isOnline() {
        return this.data.get(1) == 1;
    }

    private DiskDriveMenu(int containerId, Inventory playerInv, DiskDriveBlockEntity blockEntity, ContainerData data) {
        super(ModMenus.DISK_DRIVE_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());
        this.data = data;

        ModItemStackHandler diskHandler = blockEntity.getDiskInventory();
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 2; col++) {
                int index = row * 2 + col;
                this.addSlot(new DiskSlot(diskHandler, index, 80 + col * 18, 18 + row * 18));
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 106 + row * 18));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 164));
        }

        this.addDataSlots(data);
    }

    public int getPriority() {
        return data.get(0);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == 0) {
            blockEntity.adjustPriority(-1);
            return true;
        }
        if (id == 1) {
            blockEntity.adjustPriority(1);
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

            if (index < 8) {
                if (!this.moveItemStackTo(stackInSlot, 8, 44, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (stackInSlot.getItem() instanceof StorageDiskItem || stackInSlot.getItem() instanceof FluidStorageDiskItem || stackInSlot.getItem() instanceof ChemicalStorageDiskItem) {
                if (!this.moveItemStackTo(stackInSlot, 0, 8, false)) {
                return ItemStack.EMPTY;
            }
            } else {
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
        return stillValid(this.access, player, ModBlocks.DISK_DRIVE.get());
    }

    public DiskDriveBlockEntity getBlockEntity() {
        return this.blockEntity;
    }
}
