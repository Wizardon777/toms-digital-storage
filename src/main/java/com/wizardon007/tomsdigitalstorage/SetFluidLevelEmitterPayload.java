package com.wizardon007.tomsdigitalstorage;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SetFluidLevelEmitterPayload(BlockPos pos, String fluidId, long thresholdMb) implements CustomPacketPayload {
    public static final Type<SetFluidLevelEmitterPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_fluid_level_emitter"));

    public static final StreamCodec<ByteBuf, SetFluidLevelEmitterPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SetFluidLevelEmitterPayload::pos,
        ByteBufCodecs.STRING_UTF8, SetFluidLevelEmitterPayload::fluidId,
        ByteBufCodecs.VAR_LONG, SetFluidLevelEmitterPayload::thresholdMb,
        SetFluidLevelEmitterPayload::new
    );

    @Override public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handleServer(SetFluidLevelEmitterPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player().level().getBlockEntity(pkt.pos()) instanceof FluidLevelEmitterBlockEntity em
                && ctx.player().distanceToSqr(pkt.pos().getX() + 0.5, pkt.pos().getY() + 0.5, pkt.pos().getZ() + 0.5) <= 64.0) {
                if (!pkt.fluidId().isEmpty()) {
                    Identifier id = Identifier.tryParse(pkt.fluidId());
                    if (id != null && BuiltInRegistries.FLUID.containsKey(id)) {
                        em.setFilterFluid(BuiltInRegistries.FLUID.getValue(id));
                    } else if ("minecraft:empty".equals(pkt.fluidId())) {
                        em.setFilterFluid(Fluids.EMPTY);
                    }
                }
                if (pkt.thresholdMb() >= 0L) {
                    em.setThresholdMb(pkt.thresholdMb());
                }
            }
        });
    }
}
