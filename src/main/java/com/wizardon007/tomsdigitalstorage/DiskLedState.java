package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.item.ItemStack;

public enum DiskLedState {
    EMPTY(0x00000000),
    NORMAL(0xFF43A047),     // Green (< 75%)
    NEAR_FULL(0xFFFB8C00),  // Orange (>= 75%)
    FULL(0xFFE53935);       // Red (100%)

    private final int color;

    DiskLedState(int color) {
        this.color = color;
    }

    public int getColor() {
        return color;
    }

    public static DiskLedState fromStack(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(ModDataComponents.DISK_STATS.get())) {
            return EMPTY;
        }
        DiskStats stats = stack.get(ModDataComponents.DISK_STATS.get());
        if (stats.capacity() <= 0 || stats.storedCount() >= stats.capacity()) {
            return FULL;
        }
        float ratio = (float) stats.storedCount() / stats.capacity();
        if (ratio >= 0.75f) {
            return NEAR_FULL;
        }
        return NORMAL;
    }
}
