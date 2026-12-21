package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jetbrains.annotations.NotNull;

public class DiskSlot extends ResourceHandlerSlot {
    public DiskSlot(ModItemStackHandler itemHandler, int index, int xPosition, int yPosition) {
        super(itemHandler, itemHandler::set, index, xPosition, yPosition);
    }

    @Override
    public boolean mayPlace(@NotNull ItemStack stack) {
        return stack.getItem() instanceof StorageDiskItem || stack.getItem() instanceof FluidStorageDiskItem || stack.getItem() instanceof ChemicalStorageDiskItem;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
