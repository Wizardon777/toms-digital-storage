package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

public class AutocrafterMenu extends AbstractContainerMenu {
    private final AutocrafterBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public AutocrafterMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv,
            (AutocrafterBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()),
            new SimpleContainerData(8));
    }

    public int getStatusCode() {
        return data.get(5);
    }

    public AutocrafterMenu(int containerId, Inventory playerInv, AutocrafterBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getContainerData());
    }

    public boolean isSlotMissing(int slot) {
        return (data.get(6) & (1 << slot)) != 0;
    }

    public boolean isEnabled() {
        return data.get(7) == 1;
    }

    private AutocrafterMenu(int containerId, Inventory playerInv, AutocrafterBlockEntity blockEntity, ContainerData data) {
        super(ModMenus.AUTOCRAFTER_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());
        this.data = data;

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                this.addSlot(new SlotItemHandler(blockEntity.getPattern(), c + r * 3, 30 + c * 18, 17 + r * 18) {
                    @Override
                    public boolean mayPickup(@NotNull Player playerIn) {
                        return false;
                    }

                    @Override
                    public boolean mayPlace(@NotNull ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        this.addSlot(new SlotItemHandler(blockEntity.getPreviewOutput(), 0, 124, 35) {
            @Override
            public boolean mayPickup(@NotNull Player playerIn) {
                return false;
            }

            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return false;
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

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput clickType, @NotNull Player player) {
        if (slotId >= 0 && slotId < 9) {
            if (!player.level().isClientSide()) {
                ItemStack carried = getCarried();
                if (button == 1 || carried.isEmpty()) {
                    blockEntity.getPattern().setStackInSlot(slotId, ItemStack.EMPTY);
                } else {
                    blockEntity.getPattern().setStackInSlot(slotId, carried.copyWithCount(1));
                }
                if (player.level() instanceof ServerLevel serverLevel) {
                    blockEntity.updateRecipePreview(serverLevel);
                }
                broadcastChanges();
            }
            return;
        }
        if (slotId == 9) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == 0) {
            blockEntity.cycleMode();
            return true;
        }
        if (id == 1) {
            blockEntity.cycleStockTarget();
            return true;
        }
        if (id == 2) {
            blockEntity.clearPattern();
            broadcastChanges();
            return true;
        }
        if (id == 3) {
            blockEntity.toggleEnabled();
            broadcastChanges();
            return true;
        }
        return false;
    }

    public float getCraftProgress() {
        int max = data.get(1);
        if (max <= 0) return 0.0f;
        return Math.min(1.0f, (float) data.get(0) / max);
    }

    public boolean isOnline() {
        return data.get(2) == 1;
    }

    public int getMode() {
        return data.get(3);
    }

    public int getStockTarget() {
        return data.get(4);
    }

    public AutocrafterBlockEntity getBlockEntity() {
        return this.blockEntity;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(this.access, player, ModBlocks.AUTOCRAFTER.get());
    }
}
