package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class FluidTerminalMenu extends AbstractContainerMenu {
    private final FluidTerminalBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final SimpleContainer bucketContainer = new SimpleContainer(1);
    private final int[] fluidIds = new int[15];
    private final int[] fluidAmountsMb = new int[15];
    private int clientOnline = 1;

    public FluidTerminalMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, (FluidTerminalBlockEntity) playerInv.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    public FluidTerminalMenu(int containerId, Inventory playerInv, FluidTerminalBlockEntity blockEntity) {
        super(ModMenus.FLUID_TERMINAL_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());

        // Slot 0: Bucket Interaction Slot (x=134, y=36)
        this.addSlot(new Slot(bucketContainer, 0, 134, 36) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                tryDrainBucketSlot();
            }
        });

        // Slots 1..27: Player Inventory (x=8, y=84)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Slots 28..36: Player Hotbar (x=8, y=142)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }

        // Sync online status + 15 fluid registry IDs & 32-bit mB amounts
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

        for (int i = 0; i < 15; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return fluidIds[idx];
                }

                @Override
                public void set(int value) {
                    fluidIds[idx] = value;
                }
            });
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return fluidAmountsMb[idx] & 0xFFFF;
                }

                @Override
                public void set(int value) {
                    fluidAmountsMb[idx] = (fluidAmountsMb[idx] & 0xFFFF0000) | (value & 0xFFFF);
                }
            });
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return (fluidAmountsMb[idx] >>> 16) & 0xFFFF;
                }

                @Override
                public void set(int value) {
                    fluidAmountsMb[idx] = (fluidAmountsMb[idx] & 0x0000FFFF) | ((value & 0xFFFF) << 16);
                }
            });
        }

        refreshFluids();
    }    public boolean isOnline() {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) {
            return blockEntity.isOnline();
        }
        return clientOnline == 1;
    }

    public Fluid getFluidAt(int gridIndex) {
        if (gridIndex < 0 || gridIndex >= 15 || fluidIds[gridIndex] <= 0) return Fluids.EMPTY;
        return BuiltInRegistries.FLUID.byId(fluidIds[gridIndex]);
    }

    public int getFluidAmountMb(int gridIndex) {
        if (gridIndex < 0 || gridIndex >= 15) return 0;
        return fluidAmountsMb[gridIndex];
    }

    public void refreshFluids() {
        for (int i = 0; i < 15; i++) {
            fluidIds[i] = 0;
            fluidAmountsMb[i] = 0;
        }
        if (!(blockEntity.getLevel() instanceof ServerLevel serverLevel)) return;
        List<StoredFluidEntry> fluids = blockEntity.getAggregatedFluids(serverLevel);
        for (int i = 0; i < Math.min(15, fluids.size()); i++) {
            StoredFluidEntry entry = fluids.get(i);
            fluidIds[i] = BuiltInRegistries.FLUID.getId(entry.getTemplate().getFluid());
            fluidAmountsMb[i] = (int) Math.min(Integer.MAX_VALUE, entry.getAmount());
        }
    }

    private void tryDrainBucketSlot() {
        if (!(blockEntity.getLevel() instanceof ServerLevel serverLevel)) return;
        ItemStack stack = bucketContainer.getItem(0);
        if (stack.isEmpty()) return;

        FluidStack fluidToInsert = getFluidFromBucket(stack);
        if (!fluidToInsert.isEmpty()) {
            int inserted = blockEntity.insertFluid(serverLevel, fluidToInsert, 1000);
            if (inserted == 1000) {
                bucketContainer.setItem(0, new ItemStack(Items.BUCKET));
                refreshFluids();
                sendAllDataToRemote();
            }
        }
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        // id 0..14 = clicked fluid cell in the 3x5 grid
        if (id >= 0 && id < 15 && player.level() instanceof ServerLevel serverLevel) {
            ItemStack carried = getCarried();
            if (carried.isEmpty()) return true;

            // 1. Holding a filled bucket -> drain it into the network
            FluidStack filledFluid = getFluidFromBucket(carried);
            if (!filledFluid.isEmpty()) {
                int inserted = blockEntity.insertFluid(serverLevel, filledFluid, 1000);
                if (inserted == 1000) {
                    if (carried.getCount() == 1) {
                        setCarried(new ItemStack(Items.BUCKET));
                    } else {
                        carried.shrink(1);
                        if (!player.getInventory().add(new ItemStack(Items.BUCKET))) {
                            player.drop(new ItemStack(Items.BUCKET), false);
                        }
                    }
                    refreshFluids();
                    sendAllDataToRemote();
                }
                return true;
            }

            // 2. Holding an empty bucket -> fill it with 1,000 mB of the clicked fluid
            if (carried.is(Items.BUCKET)) {
                Fluid targetFluid = getFluidAt(id);
                if (targetFluid != Fluids.EMPTY && getFluidAmountMb(id) >= 1000) {
                    ItemStack filledBucket = new ItemStack(targetFluid.getBucket());
                    if (!filledBucket.isEmpty()) {
                        int extracted = blockEntity.extractFluid(serverLevel, new FluidStack(targetFluid, 1000), 1000);
                        if (extracted == 1000) {
                            if (carried.getCount() == 1) {
                                setCarried(filledBucket);
                            } else {
                                carried.shrink(1);
                                if (!player.getInventory().add(filledBucket)) {
                                    player.drop(filledBucket, false);
                                }
                            }
                            refreshFluids();
                            sendAllDataToRemote();
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }

    private static FluidStack getFluidFromBucket(ItemStack stack) {
    	if (stack.is(Items.MILK_BUCKET)) {
    	    return new FluidStack(NeoForgeMod.MILK.get(), 1000);
    	}
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            return new FluidStack(bucket.content, 1000);
        }
        return FluidStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
Slot slot = this.slots.get(index);
if (!slot.hasItem()) return ItemStack.EMPTY;
ItemStack stack = slot.getItem();
ItemStack copy = stack.copy();
if (index == 0) {
if (!this.moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY;
} else if (stack.getItem() instanceof BucketItem || stack.is(Items.MILK_BUCKET)) {
if (!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
} else {
return ItemStack.EMPTY;
}
if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
else slot.setChanged();
return copy;
}
@Override
public void removed(@NotNull Player player) {
super.removed(player);
this.clearContainer(player, this.bucketContainer);
}
@Override
public boolean stillValid(@NotNull Player player) {
return stillValid(this.access, player, ModBlocks.FLUID_TERMINAL.get());
}
}