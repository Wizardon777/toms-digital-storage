package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import java.util.List;

public record ChemicalNetworkSyncPayload(List<ChemicalEntryData> chemicals) implements CustomPacketPayload {
    public record ChemicalEntryData(String chemicalId, long amountMb) {
        public static final StreamCodec<FriendlyByteBuf, ChemicalEntryData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ChemicalEntryData::chemicalId,
            ByteBufCodecs.VAR_LONG, ChemicalEntryData::amountMb,
            ChemicalEntryData::new
        );
    }

    public static final Type<ChemicalNetworkSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "chemical_network_sync"));
    public static final StreamCodec<FriendlyByteBuf, ChemicalNetworkSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ChemicalEntryData.STREAM_CODEC.apply(ByteBufCodecs.list()), ChemicalNetworkSyncPayload::chemicals,
        ChemicalNetworkSyncPayload::new
    );

    @Override public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handleClient(ChemicalNetworkSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> TomsTerminalChemicalOverlay.updateChemicals(payload.chemicals()));
    }
}
