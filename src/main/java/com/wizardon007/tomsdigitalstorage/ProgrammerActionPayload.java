package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record ProgrammerActionPayload(
    int action,
    boolean processing,
    List<ItemStack> inputs,
    ItemStack output
) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE_MODE = 0;
    public static final int ACTION_ENCODE = 1;
    public static final int ACTION_CLEAR = 2;
    public static final int ACTION_JEI_TRANSFER = 3;

    public static final Type<ProgrammerActionPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "programmer_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ProgrammerActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ProgrammerActionPayload::action,
        ByteBufCodecs.BOOL, ProgrammerActionPayload::processing,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(9)), ProgrammerActionPayload::inputs,
        ItemStack.OPTIONAL_STREAM_CODEC, ProgrammerActionPayload::output,
        ProgrammerActionPayload::new
    );

    public static void sendToggleMode(boolean processing) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_TOGGLE_MODE, processing, List.of(), ItemStack.EMPTY));
    }

    public static void sendEncode() {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_ENCODE, false, List.of(), ItemStack.EMPTY));
    }

    public static void sendClear() {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_CLEAR, false, List.of(), ItemStack.EMPTY));
    }

    public static void sendJeiTransfer(boolean processing, List<ItemStack> inputs, ItemStack output) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_JEI_TRANSFER, processing, inputs, output));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ProgrammerActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof ProgrammerMenu menu)) return;

            switch (payload.action()) {
                case ACTION_TOGGLE_MODE -> menu.setProcessingMode(payload.processing());
                case ACTION_ENCODE -> {
                    menu.encodeCard();
                    player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
                }
                case ACTION_CLEAR -> menu.clearPattern();
                case ACTION_JEI_TRANSFER -> menu.setPattern(payload.processing(), payload.inputs(), payload.output());
            }
        });
    }
}
