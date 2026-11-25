package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record DiskStats(int storedCount, int capacity) {
    public static final Codec<DiskStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.fieldOf("stored").forGetter(DiskStats::storedCount),
        Codec.INT.fieldOf("capacity").forGetter(DiskStats::capacity)
    ).apply(instance, DiskStats::new));

    public static final StreamCodec<ByteBuf, DiskStats> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT, DiskStats::storedCount,
        ByteBufCodecs.INT, DiskStats::capacity,
        DiskStats::new
    );
}
