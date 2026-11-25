package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public record DiskFilter(boolean blacklist, boolean voidOverflow, List<ItemStack> items) {
    public static final DiskFilter EMPTY = new DiskFilter(false, false, List.of());

    public DiskFilter(boolean blacklist, List<ItemStack> items) {
        this(blacklist, false, items);
    }

    public static final Codec<DiskFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.fieldOf("blacklist").forGetter(DiskFilter::blacklist),
        Codec.BOOL.optionalFieldOf("void_overflow", false).forGetter(DiskFilter::voidOverflow),
        ItemStack.CODEC.listOf().fieldOf("items").forGetter(DiskFilter::items)
    ).apply(instance, DiskFilter::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DiskFilter> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, DiskFilter::blacklist,
        ByteBufCodecs.BOOL, DiskFilter::voidOverflow,
        ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), DiskFilter::items,
        DiskFilter::new
    );

    public boolean allows(ItemStack candidate) {
        if (items.isEmpty()) return true;
        boolean matched = false;
        for (ItemStack filterItem : items) {
            if (!filterItem.isEmpty() && ItemStack.isSameItemSameComponents(filterItem, candidate)) {
                matched = true;
                break;
            }
        }
        return blacklist ? !matched : matched;
    }

    public boolean shouldVoidOverflow(ItemStack candidate) {
        // Safety guard: only void excess when a non-empty filter allows this item!
        return voidOverflow && !items.isEmpty() && allows(candidate);
    }
}
