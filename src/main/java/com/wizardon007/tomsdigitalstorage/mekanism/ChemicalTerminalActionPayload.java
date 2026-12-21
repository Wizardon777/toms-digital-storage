package com.wizardon007.tomsdigitalstorage.mekanism;

import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.menu.StorageTerminalMenu;
import com.wizardon007.tomsdigitalstorage.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import java.util.ArrayList;

public record ChemicalTerminalActionPayload(String clickedChemicalId, int button, boolean requestSyncOnly) implements CustomPacketPayload {
    public static final Type<ChemicalTerminalActionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "chemical_terminal_action"));
    public static final StreamCodec<FriendlyByteBuf, ChemicalTerminalActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, ChemicalTerminalActionPayload::clickedChemicalId,
        ByteBufCodecs.VAR_INT, ChemicalTerminalActionPayload::button,
        ByteBufCodecs.BOOL, ChemicalTerminalActionPayload::requestSyncOnly,
        ChemicalTerminalActionPayload::new
    );

    @Override public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

    private static StorageTerminalBlockEntity getTerminal(StorageTerminalMenu menu) {
        try {
            var f = StorageTerminalMenu.class.getDeclaredField("te");
            f.setAccessible(true);
            if (f.get(menu) instanceof StorageTerminalBlockEntity te) return te;
        } catch (ReflectiveOperationException ignored) {}
        return null;
    }

    public static void handleServer(ChemicalTerminalActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof StorageTerminalMenu menu)) return;
            StorageTerminalBlockEntity te = getTerminal(menu);
            if (te == null || !(te.getLevel() instanceof ServerLevel level)) return;
            BlockPos origin = te.getBlockPos();
            if (!payload.requestSyncOnly()) {
                ItemStack carried = menu.getCarried();
                Identifier clicked = payload.clickedChemicalId().isEmpty() ? null : Identifier.tryParse(payload.clickedChemicalId());
                if (MekanismChemicalHelper.handleChemicalContainerClick(level, origin, carried, clicked, payload.button(), menu::setCarried)) {
                    menu.broadcastChanges();
                }
            }
            var drives = MekanismChemicalHelper.getConnectedDrives(level, origin);
            var connectors = MekanismChemicalHelper.getConnectedConnectors(level, origin);
            var list = new ArrayList<ChemicalNetworkSyncPayload.ChemicalEntryData>();
            for (var e : MekanismChemicalHelper.collectAllChemicals(level, drives, connectors, DiskStorageManager.get(level))) {
                list.add(new ChemicalNetworkSyncPayload.ChemicalEntryData(e.getChemicalId().toString(), e.getAmount()));
            }
            PacketDistributor.sendToPlayer(player, new ChemicalNetworkSyncPayload(list));
        });
    }
}
