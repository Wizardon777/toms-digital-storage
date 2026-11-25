package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class DiskDisassemblyRecipe extends CustomRecipe {
    public DiskDisassemblyRecipe() {
        super();
    }

    @Override
    public boolean matches(@NotNull CraftingInput input, @NotNull Level level) {
        ItemStack foundDisk = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;

            if (!(stack.getItem() instanceof StorageDiskItem) || !foundDisk.isEmpty()) {
                return false;
            }
            foundDisk = stack;
        }

        if (foundDisk.isEmpty()) return false;

        DiskStats stats = foundDisk.get(ModDataComponents.DISK_STATS.get());
        return stats == null || stats.storedCount() == 0;
    }

    @Override
    public @NotNull java.util.List<net.minecraft.world.item.crafting.display.RecipeDisplay> display() {
        return java.util.List.of();
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.getItem() instanceof StorageDiskItem diskItem) {
                return new ItemStack(diskItem.getStoragePart());
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull NonNullList<ItemStack> getRemainingItems(@NotNull CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            if (input.getItem(i).getItem() instanceof StorageDiskItem) {
                remaining.set(i, new ItemStack(ModItems.STORAGE_HOUSING.get()));
                break;
            }
        }
        return remaining;
    }

    @Override
    public @NotNull RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.DISK_DISASSEMBLY.get();
    }
}
