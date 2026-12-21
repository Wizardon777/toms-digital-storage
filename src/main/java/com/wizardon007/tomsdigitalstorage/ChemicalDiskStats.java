package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record ChemicalDiskStats(long storedMb, long capacityMb) {
    public static final Codec<ChemicalDiskStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.LONG.fieldOf("stored_mb").forGetter(ChemicalDiskStats::storedMb),
        Codec.LONG.fieldOf("capacity_mb").forGetter(ChemicalDiskStats::capacityMb)
    ).apply(instance, ChemicalDiskStats::new));

    public static final StreamCodec<FriendlyByteBuf, ChemicalDiskStats> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, ChemicalDiskStats::storedMb,
        ByteBufCodecs.VAR_LONG, ChemicalDiskStats::capacityMb,
        ChemicalDiskStats::new
    );
}
