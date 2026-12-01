package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SetAdvancedHopperFilterPayload(int slot, ItemStack item) implements CustomPacketPayload {
    public static final Type<SetAdvancedHopperFilterPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_advanced_hopper_filter"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetAdvancedHopperFilterPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SetAdvancedHopperFilterPayload::slot,
        ItemStack.OPTIONAL_STREAM_CODEC, SetAdvancedHopperFilterPayload::item,
        SetAdvancedHopperFilterPayload::new
    );

    public static void sendToServer(int slot, ItemStack item) {
        ClientPacketDistributor.sendToServer(new SetAdvancedHopperFilterPayload(slot, item));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SetAdvancedHopperFilterPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && player.containerMenu instanceof AdvancedHopperMenu menu) {
                menu.setGhostFilter(payload.slot(), payload.item());
            }
        });
    }
}
