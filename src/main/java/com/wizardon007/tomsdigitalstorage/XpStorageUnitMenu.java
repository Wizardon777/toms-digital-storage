package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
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

public class XpStorageUnitMenu extends AbstractContainerMenu {
    private final XpStorageUnitBlockEntity blockEntity;
    private final ContainerData data;

    public XpStorageUnitMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, getBlockEntity(playerInv, extraData.readBlockPos()));
    }

    private static XpStorageUnitBlockEntity getBlockEntity(Inventory inv, BlockPos pos) {
        if (inv.player.level().getBlockEntity(pos) instanceof XpStorageUnitBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("XpStorageUnitBlockEntity missing at " + pos);
    }

    public XpStorageUnitMenu(int containerId, Inventory playerInv, XpStorageUnitBlockEntity be) {
        super(ModMenus.XP_STORAGE_UNIT_MENU.get(), containerId);
        this.blockEntity = be;
        this.data = be != null ? be.getContainerData() : new SimpleContainerData(4);

        // Slot 0: Bottle Converter Slot (Glass Bottle <-> Bottle o' Enchanting)
        this.addSlot(new Slot(be.getBottleSlot(), 0, 148, 22) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.is(ModItems.AUTO_PICKUP_UPGRADE.get());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player Inventory (Slots 1..27)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInv, c + r * 9 + 9, 8 + c * 18, 94 + r * 18));
            }
        }

        // Player Hotbar (Slots 28..36)
        for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(playerInv, c, 8 + c * 18, 152));
        }

        this.addDataSlots(this.data);
    }

    public XpStorageUnitBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public long getStoredXp() {
        long lo = data.get(0) & 0xFFFFL;
        long hi = data.get(1) & 0xFFFFL;
        return lo | (hi << 16);
    }

    public long getMaxXp() {
        long lo = data.get(2) & 0xFFFFL;
        long hi = data.get(3) & 0xFFFFL;
        long val = lo | (hi << 16);
        return val > 0L ? val : XpStorageUnitBlockEntity.MAX_XP;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index == 0) {
                if (!this.moveItemStackTo(stack, 1, 37, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (stack.is(ModItems.AUTO_PICKUP_UPGRADE.get())) {
                    if (!this.moveItemStackTo(stack, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        if (blockEntity == null || blockEntity.getLevel() == null) return false;
        return stillValid(ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos()), player, ModBlocks.XP_STORAGE_UNIT.get());
    }
}
