package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.ArrayList;

public record PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output) {
    public static final PunchCardData EMPTY = new PunchCardData(false, List.of(), ItemStack.EMPTY);

    public static final Codec<PunchCardData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.fieldOf("processing").forGetter(PunchCardData::processing),
        ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(PunchCardData::inputs),
        ItemStack.OPTIONAL_CODEC.fieldOf("output").forGetter(PunchCardData::output)
    ).apply(instance, PunchCardData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PunchCardData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, PunchCardData::processing,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::inputs,
        ItemStack.OPTIONAL_STREAM_CODEC, PunchCardData::output,
        PunchCardData::new
    );

    public boolean isEncoded() {
        return !output.isEmpty();
    }

    public ArrayList<ItemStack> condensedInputs() {
        ArrayList<ItemStack> condensed = new ArrayList<>();
        for (ItemStack in : inputs) {
            if (in.isEmpty()) continue;
            boolean merged = false;
            for (ItemStack existing : condensed) {
                if (ItemStack.isSameItemSameComponents(existing, in)) {
                    existing.grow(in.getCount());
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                condensed.add(in.copy());
            }
        }
        return condensed;
    }
}
