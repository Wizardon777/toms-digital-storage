package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.menu.StorageTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SetProcessorNamePayload(BlockPos pos, String name) implements CustomPacketPayload {
    public static final Type<SetProcessorNamePayload> TYPE = new Type<>(
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_processor_name")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, SetProcessorNamePayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SetProcessorNamePayload::pos,
        ByteBufCodecs.STRING_UTF8, SetProcessorNamePayload::name,
        SetProcessorNamePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(BlockPos pos, String name) {
        ClientPacketDistributor.sendToServer(new SetProcessorNamePayload(pos, name == null ? "" : name));
    }

    public static void handleServer(SetProcessorNamePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!player.level().isLoaded(payload.pos())) return;
            boolean inReach = player.distanceToSqr(payload.pos().getCenter()) <= 256.0;
            boolean inTerminal = player.containerMenu instanceof StorageTerminalMenu;
            if (!inReach && !inTerminal) return;
            if (player.level().getBlockEntity(payload.pos()) instanceof ProcessorBlockEntity proc) {
                proc.setCustomName(payload.name());
            }
        });
    }
}
