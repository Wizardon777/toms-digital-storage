package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

public class StoredEntry {
    private final ItemStack template;
    private long count;

    public static final Codec<StoredEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        ItemStack.CODEC.fieldOf("item").forGetter(StoredEntry::getTemplate),
        Codec.LONG.fieldOf("count").forGetter(StoredEntry::getCount)
    ).apply(instance, StoredEntry::new));

    public StoredEntry(ItemStack stack, long count) {
        this.template = stack.copyWithCount(1);
        this.count = count;
    }

    public static int getWeightFor(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int max = Math.max(1, Math.min(64, stack.getMaxStackSize()));
        return Math.max(1, 64 / max);
    }

    public int getWeightPerItem() {
        return getWeightFor(this.template);
    }

    public long getWeightedSpace() {
        return this.count * getWeightPerItem();
    }

    public ItemStack getTemplate() {
        return template;
    }

    public long getCount() {
        return count;
    }

    public void grow(long amount) {
        this.count += amount;
    }

    public void shrink(long amount) {
        this.count = Math.max(0L, this.count - amount);
    }

    public boolean matches(ItemStack other) {
        return !other.isEmpty() && ItemStack.isSameItemSameComponents(this.template, other);
    }

    public ItemStack toStack(int amount) {
        int clamped = (int) Math.min(amount, Math.min(this.count, this.template.getMaxStackSize()));
        return clamped <= 0 ? ItemStack.EMPTY : this.template.copyWithCount(clamped);
    }
}
