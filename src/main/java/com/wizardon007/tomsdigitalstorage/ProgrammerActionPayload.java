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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record ProgrammerActionPayload(
    int action,
    boolean flag,
    int slotIndex,
    int amount,
    List<ItemStack> inputs,
    List<Integer> inputCounts,
    List<ItemStack> outputs,
    List<Integer> outputCounts,
    List<FluidStack> fluidInputs,
    List<FluidStack> fluidOutputs
) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE_MODE = 0;
    public static final int ACTION_ENCODE = 1;
    public static final int ACTION_CLEAR = 2;
    public static final int ACTION_JEI_TRANSFER = 3;
    public static final int ACTION_SET_FLUID_SLOT = 4;
    public static final int ACTION_SET_ITEM_AMOUNT = 5;
    public static final int ACTION_TOGGLE_TAG_SUBST = 6;
    public static final int ACTION_CYCLE_TAG = 7;
    public static final int ACTION_SET_SCROLL = 8;
    public static final int ACTION_SET_GHOST_ITEM = 9;

    public static final Type<ProgrammerActionPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "programmer_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ProgrammerActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ProgrammerActionPayload::action,
        ByteBufCodecs.BOOL, ProgrammerActionPayload::flag,
        ByteBufCodecs.VAR_INT, ProgrammerActionPayload::slotIndex,
        ByteBufCodecs.VAR_INT, ProgrammerActionPayload::amount,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(81)), ProgrammerActionPayload::inputs,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(81)), ProgrammerActionPayload::inputCounts,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(3)), ProgrammerActionPayload::outputs,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(3)), ProgrammerActionPayload::outputCounts,
        FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(81)), ProgrammerActionPayload::fluidInputs,
        FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(3)), ProgrammerActionPayload::fluidOutputs,
        ProgrammerActionPayload::new
    );
    public static void sendSetGhostItem(boolean isOut, int slotIndex, ItemStack stack) { ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_SET_GHOST_ITEM, isOut, slotIndex, 1, List.of(stack), List.of(1), List.of(), List.of(), List.of(), List.of())); }
    public static void sendSetScroll(int row) { ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_SET_SCROLL, false, row, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of())); }
    public static void sendCycleTag(int slotIndex) { ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_CYCLE_TAG, false, slotIndex, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of())); }
    public static void sendToggleTagSubst(boolean allow) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_TOGGLE_TAG_SUBST, allow, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
    }
    public static void sendToggleMode(boolean processing) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_TOGGLE_MODE, processing, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
    }
    public static void sendEncode() {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_ENCODE, false, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
    }
    public static void sendClear() {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_CLEAR, false, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
    }
    public static void sendJeiTransfer(boolean processing, List<ItemStack> inputs, List<Integer> inputCounts, List<ItemStack> outputs, List<Integer> outputCounts, List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_JEI_TRANSFER, processing, 0, 0, inputs, inputCounts, outputs, outputCounts, fluidInputs, fluidOutputs));
    }
    public static void sendSetFluidSlot(boolean isOutput, int slotIndex, FluidStack fluid) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(
            ACTION_SET_FLUID_SLOT, isOutput, slotIndex, fluid.isEmpty() ? 0 : fluid.getAmount(),
            List.of(), List.of(), List.of(), List.of(),
            isOutput ? List.of() : List.of(fluid),
            isOutput ? List.of(fluid) : List.of()
        ));
    }
    public static void sendSetItemAmount(boolean isOutput, int slotIndex, int amount) {
        ClientPacketDistributor.sendToServer(new ProgrammerActionPayload(ACTION_SET_ITEM_AMOUNT, isOutput, slotIndex, amount, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handleServer(ProgrammerActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof ProgrammerMenu menu)) return;
            switch (payload.action()) {
                case ACTION_TOGGLE_MODE -> menu.setProcessingMode(payload.flag());
                case ACTION_ENCODE -> {
                    menu.encodeCard();
                    player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
                }
                case ACTION_CLEAR -> menu.clearPattern();
                case ACTION_JEI_TRANSFER -> menu.setFullPattern(payload.flag(), payload.inputs(), payload.inputCounts(), payload.outputs(), payload.outputCounts(), payload.fluidInputs(), payload.fluidOutputs());
                case ACTION_SET_FLUID_SLOT -> {
                    if (payload.flag()) {
                        FluidStack fs = payload.fluidOutputs().isEmpty() ? FluidStack.EMPTY : payload.fluidOutputs().get(0);
                        menu.setFluidOutput(payload.slotIndex(), fs);
                    } else {
                        FluidStack fs = payload.fluidInputs().isEmpty() ? FluidStack.EMPTY : payload.fluidInputs().get(0);
                        menu.setFluidInput(payload.slotIndex(), fs);
                    }
                }
                case ACTION_SET_ITEM_AMOUNT -> menu.setCustomItemAmount(payload.flag(), payload.slotIndex(), payload.amount());
                case ACTION_TOGGLE_TAG_SUBST -> menu.setAllowTagSubstitution(payload.flag());
                case ACTION_SET_SCROLL -> menu.setScrollRow(payload.slotIndex());
                case ACTION_SET_GHOST_ITEM -> menu.setGhostItemDirect(payload.flag(), payload.slotIndex(), payload.inputs().isEmpty() ? ItemStack.EMPTY : payload.inputs().get(0));
                case ACTION_CYCLE_TAG -> { if (menu.cycleInputTag(payload.slotIndex())) player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 1.4f); }
            }
        });
    }
}
