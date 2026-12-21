package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.NotNull;

public class DiskWorkbenchMenu extends AbstractContainerMenu {
    private final DiskWorkbenchBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public DiskWorkbenchMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv,
            (DiskWorkbenchBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()),
            new SimpleContainerData(1));
    }

    public DiskWorkbenchMenu(int containerId, Inventory playerInv, DiskWorkbenchBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getContainerData());
    }

    private DiskWorkbenchMenu(int containerId, Inventory playerInv, DiskWorkbenchBlockEntity blockEntity, ContainerData data) {
        super(ModMenus.DISK_WORKBENCH_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());
        this.data = data;

        // Slot 0: Target Storage Disk (top-left)
        this.addSlot(new DiskSlot(blockEntity.getDiskInventory(), 0, 15, 22));

        // Slots 1..18: 2x9 Ghost Filter Grid (x=8..169, y=48..83)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                int idx = row * 9 + col;
                this.addSlot(new ResourceHandlerSlot(blockEntity.getGhostFilters(), blockEntity.getGhostFilters()::set, idx, 8 + col * 18, 48 + row * 18) {
                    @Override
                    public boolean mayPickup(@NotNull Player player) {
                        return false;
                    }

                    @Override
                    public boolean mayPlace(@NotNull ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Player Inventory (Slots 19..45)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 96 + row * 18));
            }
        }

        // Player Hotbar (Slots 46..54)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 154));
        }

        this.addDataSlots(data);
    }

    public boolean isOnline() {
        return this.data.get(0) == 1;
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput clickType, @NotNull Player player) {
        // Handle ghost filter slots (1..18)
        if (slotId >= 1 && slotId <= 18) {
            if (!isOnline()) return;
            if (!blockEntity.getDiskInventory().getStackInSlot(0).isEmpty()) {
                int filterIdx = slotId - 1;
                ItemStack carried = getCarried();
                if (button == 1 || carried.isEmpty()) {
                    blockEntity.getGhostFilters().setStackInSlot(filterIdx, ItemStack.EMPTY);
                } else {
                    blockEntity.getGhostFilters().setStackInSlot(filterIdx, carried.copyWithCount(1));
                }
                blockEntity.saveFilterToDisk();
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (!isOnline()) return false;
        if (id == 0) {
            blockEntity.toggleMode();
            return true;
        } else if (id == 1) {
            blockEntity.partitionFromDiskContents();
            return true;
        } else if (id == 2) {
            blockEntity.clearFilter();
            return true;
        } else if (id == 3) {
            blockEntity.toggleVoidOverflow();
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

            if (index == 0) {
                if (!this.moveItemStackTo(stackInSlot, 19, 55, true)) return ItemStack.EMPTY;
            } else if (index >= 19 && (stackInSlot.getItem() instanceof StorageDiskItem || stackInSlot.getItem() instanceof FluidStorageDiskItem || stackInSlot.getItem() instanceof ChemicalStorageDiskItem)) {
                if (!this.moveItemStackTo(stackInSlot, 0, 1, false)) return ItemStack.EMPTY;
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
        return stillValid(this.access, player, ModBlocks.DISK_WORKBENCH.get());
    }

    public DiskWorkbenchBlockEntity getBlockEntity() {
        return blockEntity;
    }
}
