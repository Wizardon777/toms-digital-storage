package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record FluidDiskStats(long storedMb, long capacityMb) {
    public static final Codec<FluidDiskStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.LONG.fieldOf("stored_mb").forGetter(FluidDiskStats::storedMb),
        Codec.LONG.fieldOf("capacity_mb").forGetter(FluidDiskStats::capacityMb)
    ).apply(instance, FluidDiskStats::new));

    public static final StreamCodec<ByteBuf, FluidDiskStats> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, FluidDiskStats::storedMb,
        ByteBufCodecs.VAR_LONG, FluidDiskStats::capacityMb,
        FluidDiskStats::new
    );
}
