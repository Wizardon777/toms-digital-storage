package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record SetAutocrafterPatternPayload(List<ItemStack> items) implements CustomPacketPayload {
    public static final Type<SetAutocrafterPatternPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_autocrafter_pattern"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetAutocrafterPatternPayload> STREAM_CODEC = StreamCodec.composite(
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(9)), SetAutocrafterPatternPayload::items,
        SetAutocrafterPatternPayload::new
    );

    public static void sendToServer(List<ItemStack> items) {
        ClientPacketDistributor.sendToServer(new SetAutocrafterPatternPayload(items));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SetAutocrafterPatternPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof AutocrafterMenu menu)) return;

            AutocrafterBlockEntity be = menu.getBlockEntity();
            List<ItemStack> incoming = payload.items();
            for (int i = 0; i < 9; i++) {
                ItemStack stack = i < incoming.size() ? incoming.get(i) : ItemStack.EMPTY;
                be.getPattern().setStackInSlot(i, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            }
            if (player.level() instanceof ServerLevel serverLevel) {
                be.updateRecipePreview(serverLevel);
            }
            menu.broadcastChanges();
        });
    }
}
