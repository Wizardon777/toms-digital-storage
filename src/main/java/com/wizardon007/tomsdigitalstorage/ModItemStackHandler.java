package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.NotNull;

public class ModItemStackHandler extends ItemStacksResourceHandler {
    private final int minSize;

    public ModItemStackHandler(int size) {
        super(size);
        this.minSize = size;
    }

    @Override
    protected void setStacks(NonNullList<ItemStack> stacks) {
        if (stacks.size() < minSize) {
            NonNullList<ItemStack> padded = NonNullList.withSize(minSize, ItemStack.EMPTY);
            for (int i = 0; i < stacks.size(); i++) padded.set(i, stacks.get(i));
            super.setStacks(padded);
            return;
        }
        super.setStacks(stacks);
    }

    @Override
    public void deserialize(@NotNull net.minecraft.world.level.storage.ValueInput input) {
        super.deserialize(input);
        if (this.stacks.size() < minSize) {
            NonNullList<ItemStack> padded = NonNullList.withSize(minSize, ItemStack.EMPTY);
            for (int i = 0; i < this.stacks.size(); i++) padded.set(i, this.stacks.get(i));
            setStacks(padded);
        }
    }

    public void setSize(int size) {
        setStacks(NonNullList.withSize(size, ItemStack.EMPTY));
    }

    public int getSlots() {
        return size();
    }

    public @NotNull ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= stacks.size()) return ItemStack.EMPTY;
        return stacks.get(slot);
    }

    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        if (slot < 0 || slot >= stacks.size()) return;
        ItemStack prev = stacks.get(slot);
        stacks.set(slot, stack);
        onContentsChanged(slot, prev);
    }

    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return true;
    }

    public int getSlotLimit(int slot) {
        return 64;
    }

    protected void onContentsChanged(int slot) {
    }

    @Override
    public boolean isValid(int index, @NotNull ItemResource resource) {
        return !resource.isEmpty() && isItemValid(index, resource.toStack());
    }

    @Override
    protected int getCapacity(int index, @NotNull ItemResource resource) {
        int limit = getSlotLimit(index);
        if (resource.isEmpty()) return limit;
        return Math.min(limit, resource.getMaxStackSize());
    }

    @Override
    protected void onContentsChanged(int index, @NotNull ItemStack previousContents) {
        super.onContentsChanged(index, previousContents);
        onContentsChanged(index);
    }
}
