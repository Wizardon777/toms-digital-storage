package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

public enum CraftMode implements StringRepresentable {
    ASSEMBLY("assembly"),
    PROCESSING("processing");

    public static final Codec<CraftMode> CODEC = StringRepresentable.fromEnum(CraftMode::values);
    public static final StreamCodec<ByteBuf, CraftMode> STREAM_CODEC =
            ByteBufCodecs.fromCodec(CODEC);

    private final String id;

    CraftMode(String id) {
        this.id = id;
    }

    public CraftMode toggle() {
        return this == ASSEMBLY ? PROCESSING : ASSEMBLY;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}