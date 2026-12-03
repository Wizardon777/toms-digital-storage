package com.wizardon007.tomsdigitalstorage;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record XpStorageActionPayload(int action) implements CustomPacketPayload {
    public static final int DEPOSIT_1_LVL = 0;
    public static final int DEPOSIT_10_LVL = 1;
    public static final int DEPOSIT_ALL = 2;
    public static final int WITHDRAW_1_LVL = 3;
    public static final int WITHDRAW_10_LVL = 4;
    public static final int WITHDRAW_ALL = 5;

    public static final Type<XpStorageActionPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "xp_storage_action"));

    public static final StreamCodec<ByteBuf, XpStorageActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, XpStorageActionPayload::action,
        XpStorageActionPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(int action) {
        ClientPacketDistributor.sendToServer(new XpStorageActionPayload(action));
    }

    public static void handleServer(XpStorageActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof XpStorageUnitMenu menu
                && menu.getBlockEntity() != null) {
                menu.getBlockEntity().handlePlayerAction(player, payload.action());
            }
        });
    }
}
