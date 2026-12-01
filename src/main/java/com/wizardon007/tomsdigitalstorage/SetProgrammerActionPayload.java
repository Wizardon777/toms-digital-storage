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

import java.util.List;

public record SetProgrammerActionPayload(int action, List<ItemStack> inputs, ItemStack output) implements CustomPacketPayload {
    public static final int ACTION_SET_PATTERN = 0;
    public static final int ACTION_TOGGLE_MODE = 1;
    public static final int ACTION_ENCODE = 2;
    public static final int ACTION_CLEAR = 3;

    public static final Type<SetProgrammerActionPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_programmer_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetProgrammerActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SetProgrammerActionPayload::action,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), SetProgrammerActionPayload::inputs,
        ItemStack.OPTIONAL_STREAM_CODEC, SetProgrammerActionPayload::output,
        SetProgrammerActionPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void sendPattern(List<ItemStack> inputs, ItemStack output) {
        ClientPacketDistributor.sendToServer(new SetProgrammerActionPayload(ACTION_SET_PATTERN, inputs, output));
    }

    public static void sendAction(int action) {
        ClientPacketDistributor.sendToServer(new SetProgrammerActionPayload(action, List.of(), ItemStack.EMPTY));
    }

    public static void handleServer(SetProgrammerActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof ProgrammerMenu menu) {
                switch (payload.action()) {
                    case ACTION_SET_PATTERN -> menu.applyPattern(payload.inputs(), payload.output());
                    case ACTION_TOGGLE_MODE -> menu.toggleProcessingMode();
                    case ACTION_ENCODE -> menu.encodeCard(player);
                    case ACTION_CLEAR -> menu.clearPattern();
                }
            }
        });
    }
}
