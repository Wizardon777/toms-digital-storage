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

public record SetFluidHopperFilterPayload(int slot, ItemStack item) implements CustomPacketPayload {
    public static final Type<SetFluidHopperFilterPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_fluid_hopper_filter"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetFluidHopperFilterPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SetFluidHopperFilterPayload::slot,
        ItemStack.OPTIONAL_STREAM_CODEC, SetFluidHopperFilterPayload::item,
        SetFluidHopperFilterPayload::new
    );

    public static void sendToServer(int slot, ItemStack item) {
        ClientPacketDistributor.sendToServer(new SetFluidHopperFilterPayload(slot, item));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SetFluidHopperFilterPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && player.containerMenu instanceof FluidHopperMenu menu) {
                menu.setGhostFilter(payload.slot(), payload.item());
            }
        });
    }
}
