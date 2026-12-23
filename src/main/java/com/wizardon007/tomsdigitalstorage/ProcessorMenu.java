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
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.NotNull;

public class ProcessorMenu extends AbstractContainerMenu {
    private final ProcessorBlockEntity blockEntity;
    private final ContainerData data;
    private final boolean advanced;

    public ProcessorMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, getBlockEntity(playerInv, extraData.readBlockPos()));
    }

    private static ProcessorBlockEntity getBlockEntity(Inventory inv, BlockPos pos) {
        if (inv.player.level().getBlockEntity(pos) instanceof ProcessorBlockEntity proc) {
            return proc;
        }
        throw new IllegalStateException("ProcessorBlockEntity missing at " + pos);
    }

    public ProcessorMenu(int containerId, Inventory playerInv, ProcessorBlockEntity be) {
        super(ModMenus.PROCESSOR_MENU.get(), containerId);
        this.blockEntity = be;
        this.advanced = be != null && be.isAdvanced();
        this.data = be != null ? be.getContainerData() : new SimpleContainerData(9);

        int rows = this.advanced ? 4 : 2;
        int invOffsetY = this.advanced ? 36 : 0;

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < 4; c++) {
                int idx = c + r * 4;
                this.addSlot(new ResourceHandlerSlot(be.getCards(), be.getCards()::set, idx, 16 + c * 18, 26 + r * 18) {
                    @Override
                    public boolean mayPlace(@NotNull ItemStack stack) {
                        return stack.getItem() instanceof PunchCardItem;
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
            }
        }

        // Overclock Upgrade Slot
        this.addSlot(new ResourceHandlerSlot(be.getUpgrades(), be.getUpgrades()::set, 0, 148, 26) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof OverclockUpgradeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 4;
            }
        });

        this.addSlot(new ResourceHandlerSlot(be.getUpgrades(), be.getUpgrades()::set, 1, 148, 44) {
            @Override public boolean mayPlace(@NotNull ItemStack s) { return s.getItem() instanceof ParallelUpgradeItem; }
            @Override public int getMaxStackSize() { return 4; }
        });
        this.addSlot(new ResourceHandlerSlot(be.getUpgrades(), be.getUpgrades()::set, 2, 148, 62) {
            @Override public boolean mayPlace(@NotNull ItemStack s) { return s.getItem() instanceof InductionCardItem; }
            @Override public int getMaxStackSize() { return 1; }
        });

        // Player Inventory
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInv, c + r * 9 + 9, 8 + c * 18, 94 + invOffsetY + r * 18));
            }
        }

        // Player Hotbar
        for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(playerInv, c, 8 + c * 18, 152 + invOffsetY));
        }

        this.addDataSlots(this.data);
    }

    public ProcessorBlockEntity getBlockEntity() { return blockEntity; }
    public boolean isAdvanced() { return advanced; }
    public int getCardSlotCount() { return advanced ? 16 : 8; }

    public int getProgress() { return data.get(0); }
    public int getMaxProgress() { return Math.max(1, data.get(1)); }
    public boolean isOnline() { return data.get(2) == 1; }
    public int getQueuedBatches() { return data.get(3); }
    public int getCardCount() { return data.get(4); }
    public int getStatusCode() { return data.get(5); }
    public boolean isEnabled() { return data.get(6) == 1; }
    public int getOverclockCount() { return data.get(7); }
    public boolean isWaitForMachineOutput() { return data.get(8) == 1; }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int cardSlots = getCardSlotCount();
        int upgradeSlot = cardSlots;
        int invStart = cardSlots + 3;
        int invEnd = invStart + 36;

        if (index < invStart) {
            if (!this.moveItemStackTo(stack, invStart, invEnd, true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof PunchCardItem) {
            if (!this.moveItemStackTo(stack, 0, cardSlots, false)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof OverclockUpgradeItem) {
            if (!this.moveItemStackTo(stack, upgradeSlot, upgradeSlot + 1, false)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof ParallelUpgradeItem) {
            if (!this.moveItemStackTo(stack, upgradeSlot + 1, upgradeSlot + 2, false)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof InductionCardItem) {
            if (!this.moveItemStackTo(stack, upgradeSlot + 2, upgradeSlot + 3, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        if (blockEntity == null || blockEntity.getLevel() == null) return false;
        return stillValid(ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos()),
            player, advanced ? ModBlocks.ADVANCED_PROCESSOR.get() : ModBlocks.PROCESSOR.get());
    }
}
