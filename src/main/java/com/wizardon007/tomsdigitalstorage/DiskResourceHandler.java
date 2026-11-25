package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public class DiskResourceHandler implements ResourceHandler<ItemResource> {
    private final CombinedDiskItemHandler delegate;

    public DiskResourceHandler(CombinedDiskItemHandler delegate) {
        this.delegate = delegate;
    }

    @Override
    public int size() {
        return delegate.getSlots();
    }

    @Override
    public ItemResource getResource(int index) {
        ItemStack stack = delegate.getStackInSlot(index);
        return stack.isEmpty() ? ItemResource.EMPTY : ItemResource.of(stack);
    }

    @Override
    public long getAmountAsLong(int index) {
        return delegate.getExactCountInSlot(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return delegate.getSlotLimit(index);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return !resource.isEmpty() && delegate.isItemValid(index, resource.toStack());
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0) return 0;

        // 1. Check capacity via simulation first (does NOT mutate disk state)
        ItemStack remainder = delegate.insertItem(index, resource.toStack(amount), true);
        int accepted = amount - remainder.getCount();
        if (accepted <= 0) return 0;

        // 2. Apply mutation and register an automatic rollback if the transaction aborts
        final ItemStack insertedStack = resource.toStack(accepted);
        delegate.insertItem(index, insertedStack, false);

        new SnapshotJournal<Boolean>() {
            @Override
            protected Boolean createSnapshot() {
                return Boolean.TRUE;
            }

            @Override
            protected void revertToSnapshot(Boolean snapshot) {
                delegate.removeExact(insertedStack);
            }
        }.updateSnapshots(transaction);

        return accepted;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0) return 0;

        ItemStack extracted = delegate.extractItem(index, amount, false);
        if (extracted.isEmpty()) return 0;

        final ItemStack rollbackStack = extracted.copy();
        new SnapshotJournal<Boolean>() {
            @Override
            protected Boolean createSnapshot() {
                return Boolean.TRUE;
            }

            @Override
            protected void revertToSnapshot(Boolean snapshot) {
                delegate.insertItem(0, rollbackStack, false);
            }
        }.updateSnapshots(transaction);

        return extracted.getCount();
    }
}
