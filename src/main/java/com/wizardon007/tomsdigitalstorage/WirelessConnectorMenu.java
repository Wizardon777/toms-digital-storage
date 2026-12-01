package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.item.WirelessTerminal;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

public class WirelessConnectorMenu extends AbstractContainerMenu {
    private final WirelessConnectorBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public WirelessConnectorMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv,
            (WirelessConnectorBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()),
            new SimpleContainerData(9));
    }

    public WirelessConnectorMenu(int containerId, Inventory playerInv, WirelessConnectorBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getContainerData());
    }

    private WirelessConnectorMenu(int containerId, Inventory playerInv, WirelessConnectorBlockEntity blockEntity, ContainerData data) {
        super(ModMenus.WIRELESS_CONNECTOR_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());
        this.data = data;

        this.addSlot(new SlotItemHandler(blockEntity.getTerminalSlot(), 0, 62, 35) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof WirelessTerminal;
            }
        });

        this.addSlot(new SlotItemHandler(blockEntity.getTerminalSlot(), 1, 98, 35) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof InterdimensionalUpgradeItem;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public boolean isLinked() { return data.get(0) == 1; }
    public boolean hasBoundTarget() { return data.get(1) == 1; }
    public int getTargetX() { return data.get(2); }
    public int getTargetY() { return data.get(3); }
    public int getTargetZ() { return data.get(4); }
    public boolean isInRange() { return data.get(5) == 1; }
    public int getDistanceBlocks() { return data.get(6); }
    public int getMaxRange() { return data.get(7); }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();
            if (index == 0 || index == 1) {
                if (!this.moveItemStackTo(stackInSlot, 2, 38, true)) return ItemStack.EMPTY;
            } else if (stackInSlot.getItem() instanceof WirelessTerminal) {
                if (!this.moveItemStackTo(stackInSlot, 0, 1, false)) return ItemStack.EMPTY;
            } else if (stackInSlot.getItem() instanceof InterdimensionalUpgradeItem) {
                if (!this.moveItemStackTo(stackInSlot, 1, 2, false)) return ItemStack.EMPTY;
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

    public boolean hasInterdimensionalUpgrade() { return data.get(8) == 1; }
    
    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(this.access, player, ModBlocks.WIRELESS_CONNECTOR.get());
    }
}
