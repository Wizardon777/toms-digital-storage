package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;

public class FluidHopperMenu extends AbstractContainerMenu {
    private final FluidHopperBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private int clientMode = 0;
    private int clientBlacklist = 0;
    private int clientOnline = 1;

    public FluidHopperMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, (FluidHopperBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    public FluidHopperMenu(int containerId, Inventory playerInv, FluidHopperBlockEntity blockEntity) {
        super(ModMenus.FLUID_HOPPER_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());

        // Slots 0..8: 3x3 Ghost Fluid Filter Grid
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                this.addSlot(new Slot(blockEntity.getFilterContainer(), idx, 18 + col * 18, 22 + row * 18) {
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

        // Slot 9: Overclock Upgrade Slot
        this.addSlot(new Slot(blockEntity.getUpgradeContainer(), 0, 148, 58) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof OverclockUpgradeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 4;
            }
        });

        // Player Inventory (Slots 10..36)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 86 + row * 18));
            }
        }

        // Player Hotbar (Slots 37..45)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 144));
        }

        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return blockEntity.isExportMode() ? 1 : 0;
            }

            @Override
            public void set(int value) {
                clientMode = value;
            }
        });

        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return blockEntity.isBlacklistMode() ? 1 : 0;
            }

            @Override
            public void set(int value) {
                clientBlacklist = value;
            }
        });

        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return blockEntity.isOnline() ? 1 : 0;
            }

            @Override
            public void set(int value) {
                clientOnline = value;
            }
        });
    }

    public FluidHopperBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public boolean isExportMode() {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) {
            return blockEntity.isExportMode();
        }
        return clientMode == 1;
    }

    public boolean isBlacklistMode() {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) {
            return blockEntity.isBlacklistMode();
        }
        return clientBlacklist == 1;
    }

    public boolean isOnline() {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) {
            return blockEntity.isOnline();
        }
        return clientOnline == 1;
    }

    public int getActiveFilterCount() {
        int count = 0;
        for (int i = 0; i < 9; i++) {
            if (!getSlot(i).getItem().isEmpty()) count++;
        }
        return count;
    }

    public void setGhostFilter(int slotIndex, ItemStack stack) {
        if (slotIndex < 0 || slotIndex >= 9) return;
        ItemStack normalized = FluidHopperBlockEntity.normalizeFilterStack(stack);
        blockEntity.getFilterContainer().setItem(slotIndex, normalized);
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput containerInput, @NotNull Player player) {
        if (slotId >= 0 && slotId < 9) {
            ItemStack carried = getCarried();
            if (carried.isEmpty()) {
                blockEntity.getFilterContainer().setItem(slotId, ItemStack.EMPTY);
            } else {
                ItemStack normalized = FluidHopperBlockEntity.normalizeFilterStack(carried);
                if (!normalized.isEmpty()) {
                    blockEntity.getFilterContainer().setItem(slotId, normalized);
                }
            }
            return;
        }
        super.clicked(slotId, button, containerInput, player);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == 0) {
            blockEntity.toggleMode();
            return true;
        } else if (id == 1) {
            blockEntity.toggleBlacklistMode();
            return true;
        } else if (id == 2) {
            for (int i = 0; i < 9; i++) {
                blockEntity.getFilterContainer().setItem(i, ItemStack.EMPTY);
            }
            return true;
        }
        return false;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        if (index >= 0 && index < 9) {
            blockEntity.getFilterContainer().setItem(index, ItemStack.EMPTY);
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        if (index == 9) {
            ItemStack copy = stack.copy();
            if (!this.moveItemStackTo(stack, 10, 46, true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, copy);
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            return copy;
        }

        if (stack.getItem() instanceof OverclockUpgradeItem) {
            ItemStack copy = stack.copy();
            if (this.moveItemStackTo(stack, 9, 10, false)) {
                if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
                else slot.setChanged();
                return copy;
            }
        }

        Fluid fluid = FluidHopperBlockEntity.extractFluidFromFilterItem(stack);
        if (fluid != Fluids.EMPTY) {
            for (int i = 0; i < 9; i++) {
                Fluid existing = FluidHopperBlockEntity.extractFluidFromFilterItem(blockEntity.getFilterContainer().getItem(i));
                if (existing != Fluids.EMPTY && existing.isSame(fluid)) {
                    return ItemStack.EMPTY;
                }
            }
            ItemStack normalized = FluidHopperBlockEntity.normalizeFilterStack(stack);
            if (!normalized.isEmpty()) {
                for (int i = 0; i < 9; i++) {
                    if (blockEntity.getFilterContainer().getItem(i).isEmpty()) {
                        blockEntity.getFilterContainer().setItem(i, normalized);
                        break;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(this.access, player, ModBlocks.FLUID_HOPPER.get());
    }
}
