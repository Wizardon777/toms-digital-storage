package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.TomsDigitalStorageAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SetChemicalHopperFilterPayload(int slot, String chemicalId) implements CustomPacketPayload {
    public static final Type<SetChemicalHopperFilterPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "set_chemical_hopper_filter"));
    public static final StreamCodec<FriendlyByteBuf, SetChemicalHopperFilterPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SetChemicalHopperFilterPayload::slot,
        ByteBufCodecs.STRING_UTF8, SetChemicalHopperFilterPayload::chemicalId,
        SetChemicalHopperFilterPayload::new
    );

    @Override public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handleServer(SetChemicalHopperFilterPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ChemicalHopperMenu menu) {
                Identifier id = payload.chemicalId().isEmpty() ? null : Identifier.tryParse(payload.chemicalId());
                menu.getBlockEntity().setFilterChemical(payload.slot(), id, net.minecraft.world.item.ItemStack.EMPTY);
            }
        });
    }
}
