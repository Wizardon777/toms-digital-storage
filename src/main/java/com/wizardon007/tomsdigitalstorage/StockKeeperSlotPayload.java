package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record StockKeeperSlotPayload(
    int action,
    int slot,
    ItemStack ghostItem,
    FluidStack ghostFluid,
    long targetAmount,
    int batchSize,
    boolean enabled
) implements CustomPacketPayload {

    public static final int ACTION_SET_ITEM = 0;
    public static final int ACTION_SET_FLUID = 1;
    public static final int ACTION_CLEAR = 2;
    public static final int ACTION_CONFIGURE = 3;

    public static final Type<StockKeeperSlotPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "stock_keeper_slot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StockKeeperSlotPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, StockKeeperSlotPayload::action,
        ByteBufCodecs.VAR_INT, StockKeeperSlotPayload::slot,
        ItemStack.OPTIONAL_STREAM_CODEC, StockKeeperSlotPayload::ghostItem,
        FluidStack.OPTIONAL_STREAM_CODEC, StockKeeperSlotPayload::ghostFluid,
        ByteBufCodecs.VAR_LONG, StockKeeperSlotPayload::targetAmount,
        ByteBufCodecs.VAR_INT, StockKeeperSlotPayload::batchSize,
        ByteBufCodecs.BOOL, StockKeeperSlotPayload::enabled,
        StockKeeperSlotPayload::new
    );

    public static void sendSetItem(int slot, ItemStack stack) {
        ClientPacketDistributor.sendToServer(new StockKeeperSlotPayload(ACTION_SET_ITEM, slot, stack.copyWithCount(1), FluidStack.EMPTY, 64, 1, false));
    }

    public static void sendSetFluid(int slot, FluidStack fluid) {
        ClientPacketDistributor.sendToServer(new StockKeeperSlotPayload(ACTION_SET_FLUID, slot, ItemStack.EMPTY, fluid.copyWithAmount(1000), 16000, 1000, false));
    }

    public static void sendClear(int slot) {
        ClientPacketDistributor.sendToServer(new StockKeeperSlotPayload(ACTION_CLEAR, slot, ItemStack.EMPTY, FluidStack.EMPTY, 0, 1, false));
    }

    public static void sendConfigure(int slot, long targetAmount, int batchSize, boolean enabled) {
        ClientPacketDistributor.sendToServer(new StockKeeperSlotPayload(ACTION_CONFIGURE, slot, ItemStack.EMPTY, FluidStack.EMPTY, targetAmount, batchSize, enabled));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(StockKeeperSlotPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof StockKeeperMenu menu)) return;
            StockKeeperBlockEntity keeper = menu.getBlockEntity();
            switch (payload.action) {
                case ACTION_SET_ITEM -> keeper.setGhostItem(payload.slot, payload.ghostItem);
                case ACTION_SET_FLUID -> keeper.setGhostFluid(payload.slot, payload.ghostFluid);
                case ACTION_CLEAR -> keeper.setGhostItem(payload.slot, ItemStack.EMPTY);
                case ACTION_CONFIGURE -> keeper.configureSlot(payload.slot, payload.targetAmount, payload.batchSize, payload.enabled);
            }
        });
    }
}
