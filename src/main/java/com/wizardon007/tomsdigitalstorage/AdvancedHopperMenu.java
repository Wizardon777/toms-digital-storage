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
import org.jetbrains.annotations.NotNull;

public class AdvancedHopperMenu extends AbstractContainerMenu {
    private final AdvancedHopperBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private int clientMode = 0;
    private int clientBlacklist = 0;
    private int clientOnline = 1;

    public AdvancedHopperMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, (AdvancedHopperBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    public AdvancedHopperMenu(int containerId, Inventory playerInv, AdvancedHopperBlockEntity blockEntity) {
        super(ModMenus.ADVANCED_HOPPER_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                this.addSlot(new Slot(blockEntity.getFilterContainer(), idx, 18 + col * 18, 22 + row * 18) {
                    @Override public boolean mayPickup(@NotNull Player player) { return false; }
                    @Override public boolean mayPlace(@NotNull ItemStack stack) { return false; }
                });
            }
        }

        // Slot 9: Overclock Upgrade Slot
        this.addSlot(new Slot(blockEntity.getUpgradeContainer(), 0, 130, 58) {
            @Override public boolean mayPlace(@NotNull ItemStack stack) { return stack.getItem() instanceof OverclockUpgradeItem; }
            @Override public int getMaxStackSize() { return 4; }
        });

        // Slot 10: Auto-Pickup Upgrade Slot
        this.addSlot(new Slot(blockEntity.getUpgradeContainer(), 1, 148, 58) {
            @Override public boolean mayPlace(@NotNull ItemStack stack) { return stack.is(ModItems.AUTO_PICKUP_UPGRADE.get()); }
            @Override public int getMaxStackSize() { return 1; }
        });

        // Player Inventory (Slots 11..37)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 86 + row * 18));
            }
        }

        // Player Hotbar (Slots 38..46)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 144));
        }

        this.addDataSlot(new DataSlot() {
            @Override public int get() { return blockEntity.isExportMode() ? 1 : 0; }
            @Override public void set(int value) { clientMode = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return blockEntity.isBlacklistMode() ? 1 : 0; }
            @Override public void set(int value) { clientBlacklist = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return blockEntity.isOnline() ? 1 : 0; }
            @Override public void set(int value) { clientOnline = value; }
        });
    }

    public boolean isExportMode() { return clientMode != 0; }
    public boolean isBlacklistMode() { return clientBlacklist != 0; }
    public boolean isOnline() { return clientOnline != 0; }
    public int getActiveFilterCount() { return blockEntity.getActiveFilterCount(); }

    public void setGhostFilter(int slotIndex, ItemStack stack) {
        if (slotIndex < 0 || slotIndex >= 9) return;
        blockEntity.getFilterContainer().setItem(slotIndex, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput containerInput, @NotNull Player player) {
        if (slotId >= 0 && slotId < 9) {
            ItemStack carried = getCarried();
            if (carried.isEmpty() || button == 1) blockEntity.getFilterContainer().setItem(slotId, ItemStack.EMPTY);
            else blockEntity.getFilterContainer().setItem(slotId, carried.copyWithCount(1));
            broadcastChanges();
            return;
        }
        super.clicked(slotId, button, containerInput, player);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == 0) { blockEntity.toggleMode(); broadcastChanges(); return true; }
        if (id == 1) { blockEntity.toggleBlacklistMode(); broadcastChanges(); return true; }
        if (id == 2) {
            for (int i = 0; i < 9; i++) blockEntity.getFilterContainer().setItem(i, ItemStack.EMPTY);
            broadcastChanges();
            return true;
        }
        return false;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        copy = stack.copy();

        if (index < 11) {
            if (!this.moveItemStackTo(stack, 11, 47, true)) return ItemStack.EMPTY;
            slot.onQuickCraft(stack, copy);
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        } else {
            if (stack.getItem() instanceof OverclockUpgradeItem) {
                if (!this.moveItemStackTo(stack, 9, 10, false)) return ItemStack.EMPTY;
            } else if (stack.is(ModItems.AUTO_PICKUP_UPGRADE.get())) {
                if (!this.moveItemStackTo(stack, 10, 11, false)) return ItemStack.EMPTY;
            } else if (index < 38) {
                if (!this.moveItemStackTo(stack, 38, 47, false)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 11, 38, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(this.access, player, ModBlocks.ADVANCED_HOPPER.get());
    }
}
