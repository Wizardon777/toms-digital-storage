package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record ProcessorActionPayload(int action) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE_ENABLED = 0;
    public static final int ACTION_TOGGLE_WAIT_OUTPUT = 1;

    public static final Type<ProcessorActionPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "processor_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ProcessorActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ProcessorActionPayload::action,
        ProcessorActionPayload::new
    );

    public static void send(int action) {
        ClientPacketDistributor.sendToServer(new ProcessorActionPayload(action));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ProcessorActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof ProcessorMenu menu)) return;
            ProcessorBlockEntity be = menu.getBlockEntity();
            if (be == null) return;

            switch (payload.action()) {
                case ACTION_TOGGLE_ENABLED -> be.toggleEnabled();
                case ACTION_TOGGLE_WAIT_OUTPUT -> be.toggleWaitForMachineOutput();
            }
            menu.broadcastChanges();
        });
    }
}
