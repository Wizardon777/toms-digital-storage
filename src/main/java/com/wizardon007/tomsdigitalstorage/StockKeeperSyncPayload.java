package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record StockKeeperSyncPayload(
    BlockPos pos,
    boolean online,
    List<SlotSnapshot> slots
) implements CustomPacketPayload {

    public record SlotSnapshot(
        ItemStack item,
        FluidStack fluid,
        long targetAmount,
        int batchSize,
        boolean enabled,
        int status,
        long currentStock,
        String errorDetail
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, SlotSnapshot> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, SlotSnapshot::item,
            FluidStack.OPTIONAL_STREAM_CODEC, SlotSnapshot::fluid,
            ByteBufCodecs.VAR_LONG, SlotSnapshot::targetAmount,
            ByteBufCodecs.VAR_INT, SlotSnapshot::batchSize,
            ByteBufCodecs.BOOL, SlotSnapshot::enabled,
            ByteBufCodecs.VAR_INT, SlotSnapshot::status,
            ByteBufCodecs.VAR_LONG, SlotSnapshot::currentStock,
            ByteBufCodecs.STRING_UTF8, SlotSnapshot::errorDetail,
            SlotSnapshot::new
        );

        public boolean isEmpty() {
            return item.isEmpty() && fluid.isEmpty();
        }

        public boolean isFluid() {
            return item.isEmpty() && !fluid.isEmpty();
        }
    }

    public static final Type<StockKeeperSyncPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "stock_keeper_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StockKeeperSyncPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, StockKeeperSyncPayload::pos,
        ByteBufCodecs.BOOL, StockKeeperSyncPayload::online,
        SlotSnapshot.STREAM_CODEC.apply(ByteBufCodecs.list(16)), StockKeeperSyncPayload::slots,
        StockKeeperSyncPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(StockKeeperSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> StockKeeperScreen.updateClientSnapshot(payload));
    }
}
