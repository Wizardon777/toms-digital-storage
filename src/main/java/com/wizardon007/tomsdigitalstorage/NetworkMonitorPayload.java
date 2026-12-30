package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.menu.StorageTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.util.*;

public record NetworkMonitorPayload(
    boolean request,
    long itemUsed, long itemCapacity, int itemDiskCount,
    long fluidUsedMb, long fluidCapacityMb, int fluidDiskCount,
    long chemicalUsedMb, long chemicalCapacityMb, int chemicalDiskCount,
    long energyStored, long energyCapacity, long energyInputPerTick, long energyOutputPerTick, int energizerCount,
    int totalProcessors, int activeProcessors, int queuedBatches,
    int onlineDrives, int onlineStockKeepers, int onlineFluidInterfaces, int onlineChemicalInterfaces,
    int beaconLevel,
    List<String> dimensions,
    List<WirelessLinkEntry> wirelessLinks,
    List<TopItemEntry> topItems,
    List<TopFluidEntry> topFluids,
    List<TopChemicalEntry> topChemicals,
    List<PowerHistoryPoint> powerHistory
) implements CustomPacketPayload {

    public static final Type<NetworkMonitorPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "network_monitor"));

    public record WirelessLinkEntry(String srcDim, BlockPos srcPos, String dstDim, BlockPos dstPos, boolean inRange) {
        public static final StreamCodec<RegistryFriendlyByteBuf, WirelessLinkEntry> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, WirelessLinkEntry::srcDim,
            BlockPos.STREAM_CODEC, WirelessLinkEntry::srcPos,
            ByteBufCodecs.STRING_UTF8, WirelessLinkEntry::dstDim,
            BlockPos.STREAM_CODEC, WirelessLinkEntry::dstPos,
            ByteBufCodecs.BOOL, WirelessLinkEntry::inRange,
            WirelessLinkEntry::new
        );
    }

    public record TopItemEntry(ItemStack stack, long count) {
        public static final StreamCodec<RegistryFriendlyByteBuf, TopItemEntry> CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, TopItemEntry::stack,
            ByteBufCodecs.VAR_LONG, TopItemEntry::count,
            TopItemEntry::new
        );
    }

    public record PowerHistoryPoint(long stored, long capacity, long inPerTick, long outPerTick) {
        public static final StreamCodec<RegistryFriendlyByteBuf, PowerHistoryPoint> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, PowerHistoryPoint::stored,
            ByteBufCodecs.VAR_LONG, PowerHistoryPoint::capacity,
            ByteBufCodecs.VAR_LONG, PowerHistoryPoint::inPerTick,
            ByteBufCodecs.VAR_LONG, PowerHistoryPoint::outPerTick,
            PowerHistoryPoint::new
        );
    }

    public record TopChemicalEntry(String chemicalId, long amountMb) {
        public static final StreamCodec<RegistryFriendlyByteBuf, TopChemicalEntry> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, TopChemicalEntry::chemicalId, ByteBufCodecs.VAR_LONG, TopChemicalEntry::amountMb, TopChemicalEntry::new);
    }
    public record TopFluidEntry(FluidStack fluid, long amountMb) {
        public static final StreamCodec<RegistryFriendlyByteBuf, TopFluidEntry> CODEC = StreamCodec.composite(
            FluidStack.OPTIONAL_STREAM_CODEC, TopFluidEntry::fluid,
            ByteBufCodecs.VAR_LONG, TopFluidEntry::amountMb,
            TopFluidEntry::new
        );
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkMonitorPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public @NotNull NetworkMonitorPayload decode(@NotNull RegistryFriendlyByteBuf buf) {
            boolean req = buf.readBoolean();
            long iUsed = buf.readVarLong(), iCap = buf.readVarLong(); int iDisks = buf.readVarInt();
            long fUsed = buf.readVarLong(), fCap = buf.readVarLong(); int fDisks = buf.readVarInt();
            long cUsed = buf.readVarLong(), cCap = buf.readVarLong(); int cDisks = buf.readVarInt();
            long eStored = buf.readVarLong(), eCap = buf.readVarLong(), eIn = buf.readVarLong(), eOut = buf.readVarLong(); int eCount = buf.readVarInt();
            int totProc = buf.readVarInt(), actProc = buf.readVarInt(), qBatches = buf.readVarInt();
            int drives = buf.readVarInt(), keepers = buf.readVarInt(), fIfaces = buf.readVarInt(), cIfaces = buf.readVarInt();
            int beacon = buf.readVarInt();
            int dimN = buf.readVarInt();
            List<String> dims = new ArrayList<>(dimN);
            for (int i = 0; i < dimN; i++) dims.add(buf.readUtf());
            int linkN = buf.readVarInt();
            List<WirelessLinkEntry> links = new ArrayList<>(linkN);
            for (int i = 0; i < linkN; i++) links.add(WirelessLinkEntry.CODEC.decode(buf));
            int itemN = buf.readVarInt();
            List<TopItemEntry> items = new ArrayList<>(itemN);
            for (int i = 0; i < itemN; i++) items.add(TopItemEntry.CODEC.decode(buf));
            int fluidN = buf.readVarInt();
            List<TopFluidEntry> fluids = new ArrayList<>(fluidN);
            for (int i = 0; i < fluidN; i++) fluids.add(TopFluidEntry.CODEC.decode(buf));
            int chemN = buf.readVarInt(); List<TopChemicalEntry> chems = new ArrayList<>(chemN);
            for (int i = 0; i < chemN; i++) chems.add(TopChemicalEntry.CODEC.decode(buf));
            int histN = buf.readVarInt(); List<PowerHistoryPoint> hist = new ArrayList<>(histN);
            for (int i = 0; i < histN; i++) hist.add(PowerHistoryPoint.CODEC.decode(buf));
            return new NetworkMonitorPayload(req, iUsed, iCap, iDisks, fUsed, fCap, fDisks, cUsed, cCap, cDisks, eStored, eCap, eIn, eOut, eCount, totProc, actProc, qBatches, drives, keepers, fIfaces, cIfaces, beacon, dims, links, items, fluids, chems, hist);
        }

        @Override
        public void encode(@NotNull RegistryFriendlyByteBuf buf, @NotNull NetworkMonitorPayload p) {
            buf.writeBoolean(p.request);
            buf.writeVarLong(p.itemUsed); buf.writeVarLong(p.itemCapacity); buf.writeVarInt(p.itemDiskCount);
            buf.writeVarLong(p.fluidUsedMb); buf.writeVarLong(p.fluidCapacityMb); buf.writeVarInt(p.fluidDiskCount);
            buf.writeVarLong(p.chemicalUsedMb); buf.writeVarLong(p.chemicalCapacityMb); buf.writeVarInt(p.chemicalDiskCount);
            buf.writeVarLong(p.energyStored); buf.writeVarLong(p.energyCapacity); buf.writeVarLong(p.energyInputPerTick); buf.writeVarLong(p.energyOutputPerTick); buf.writeVarInt(p.energizerCount);
            buf.writeVarInt(p.totalProcessors); buf.writeVarInt(p.activeProcessors); buf.writeVarInt(p.queuedBatches);
            buf.writeVarInt(p.onlineDrives); buf.writeVarInt(p.onlineStockKeepers); buf.writeVarInt(p.onlineFluidInterfaces); buf.writeVarInt(p.onlineChemicalInterfaces);
            buf.writeVarInt(p.beaconLevel);
            buf.writeVarInt(p.dimensions.size());
            for (String d : p.dimensions) buf.writeUtf(d);
            buf.writeVarInt(p.wirelessLinks.size());
            for (WirelessLinkEntry l : p.wirelessLinks) WirelessLinkEntry.CODEC.encode(buf, l);
            buf.writeVarInt(p.topItems.size());
            for (TopItemEntry it : p.topItems) TopItemEntry.CODEC.encode(buf, it);
            buf.writeVarInt(p.topFluids.size());
            for (TopFluidEntry fl : p.topFluids) TopFluidEntry.CODEC.encode(buf, fl);
            buf.writeVarInt(p.topChemicals.size());
            for (TopChemicalEntry ch : p.topChemicals) TopChemicalEntry.CODEC.encode(buf, ch);
            buf.writeVarInt(p.powerHistory.size());
            for (PowerHistoryPoint ph : p.powerHistory) PowerHistoryPoint.CODEC.encode(buf, ph);
        }
    };

    public static NetworkMonitorPayload empty() {
        return new NetworkMonitorPayload(false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    public static void requestSync() {
        ClientPacketDistributor.sendToServer(new NetworkMonitorPayload(true, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handleServer(NetworkMonitorPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player) || !(player.containerMenu instanceof StorageTerminalMenu menu)) return;
            StorageTerminalBlockEntity terminal = getTerminal(menu);
            if (terminal == null || !(terminal.getLevel() instanceof ServerLevel termLevel)) return;

            BlockPos origin = terminal.getBlockPos();
            DiskStorageManager mgr = DiskStorageManager.get(termLevel);
            final long[] itemUsed = {0}, itemCap = {0}, fluidUsed = {0}, fluidCap = {0}, chemUsed = {0}, chemCap = {0}, energyStored = {0}, energyCap = {0}, energyIn = {0}, energyOut = {0};
            final int[] itemDisks = {0}, fluidDisks = {0}, chemDisks = {0}, energizers = {0}, totProc = {0}, actProc = {0}, qBatches = {0}, drives = {0}, keepers = {0}, fIfaces = {0}, cIfaces = {0};
            final int[] maxBeacon = {getBeaconLevel(terminal)};
            Set<String> dims = new LinkedHashSet<>();
            dims.add(termLevel.dimension().identifier().getPath());
            List<WirelessLinkEntry> links = new ArrayList<>();
            Set<String> seenLinks = new HashSet<>();

            Map<ItemKey, Long> itemTotals = new LinkedHashMap<>();
            Map<ItemKey, ItemStack> itemTemplates = new LinkedHashMap<>();
            Map<FluidKey, Long> fluidTotals = new LinkedHashMap<>();
            Map<FluidKey, FluidStack> fluidTemplates = new LinkedHashMap<>();
            Map<String, Long> chemTotals = new LinkedHashMap<>();
            List<List<NetworkEnergizerBlockEntity.EnergySample>> energizerHistories = new ArrayList<>();

            StorageNetworkHelper.forEachConnectedBlockEntity(termLevel, origin, (lvl, be) -> {
                dims.add(lvl.dimension().identifier().getPath());
                if (be instanceof StorageTerminalBlockEntity stbe) {
                    maxBeacon[0] = Math.max(maxBeacon[0], getBeaconLevel(stbe));
                } else if (be instanceof WirelessConnectorBlockEntity wc && wc.isLinked()) {
                    Level tLvl = wc.getTargetLevel();
                    BlockPos tPos = wc.getTargetPos();
                    if (tLvl != null && tPos != null) {
                        String sDim = lvl.dimension().identifier().getPath();
                        String dDim = tLvl.dimension().identifier().getPath();
                        String key = sDim + "@" + wc.getBlockPos().asLong() + "->" + dDim + "@" + tPos.asLong();
                        if (seenLinks.add(key)) {
                            links.add(new WirelessLinkEntry(sDim, wc.getBlockPos(), dDim, tPos, wc.isInRange()));
                        }
                    }
                } else if (be instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
                    drives[0]++;
                    ModItemStackHandler inv = drive.getDiskInventory();
                    for (int i = 0; i < inv.getSlots(); i++) {
                        ItemStack s = inv.getStackInSlot(i);
                        if (s.isEmpty()) continue;
                        UUID id = s.get(ModDataComponents.DISK_UUID.get());
                        if (s.getItem() instanceof StorageDiskItem di) {
                            itemDisks[0]++;
                            itemCap[0] += di.getCapacity();
                            if (id != null) {
                                for (StoredEntry se : mgr.getOrCreateDisk(id)) {
                                    if (se.getCount() <= 0 || se.getTemplate().isEmpty()) continue;
                                    itemUsed[0] += se.getCount();
                                    ItemKey k = new ItemKey(se.getTemplate());
                                    itemTotals.merge(k, se.getCount(), Long::sum);
                                    itemTemplates.putIfAbsent(k, se.getTemplate().copyWithCount(1));
                                }
                            }
                        } else if (s.getItem() instanceof ChemicalStorageDiskItem cdi) {
                            chemDisks[0]++;
                            if (cdi.getCapacityMb() < Long.MAX_VALUE / 2) chemCap[0] += cdi.getCapacityMb();
                            if (id != null) for (StoredChemicalEntry ce : mgr.getOrCreateChemicalDisk(id)) {
                                if (ce.getAmount() <= 0L) continue;
                                chemUsed[0] += ce.getAmount();
                                chemTotals.merge(ce.getChemicalId().toString(), ce.getAmount(), Long::sum);
                            }
                        } else if (s.getItem() instanceof FluidStorageDiskItem fdi) {
                            fluidDisks[0]++;
                            fluidCap[0] += fdi.getCapacityMb();
                            if (id != null) {
                                for (StoredFluidEntry fe : mgr.getOrCreateFluidDisk(id)) {
                                    if (fe.getAmount() <= 0 || fe.getTemplate().isEmpty()) continue;
                                    fluidUsed[0] += fe.getAmount();
                                    FluidKey fk = new FluidKey(fe.getTemplate());
                                    fluidTotals.merge(fk, fe.getAmount(), Long::sum);
                                    fluidTemplates.putIfAbsent(fk, fe.getTemplate().copyWithAmount(1000));
                                }
                            }
                        }
                    }
                } else if (be instanceof NetworkEnergizerBlockEntity energizer) {
                    energizers[0]++;
                    energyStored[0] += energizer.getEnergyStored();
                    energyCap[0] += energizer.getMaxEnergyStored();
                    energyIn[0] += energizer.getSmoothedInputPerTick();
                    energyOut[0] += energizer.getSmoothedOutputPerTick();
                    energizer.updateLatestStoredSample(energizer.getEnergyStored());
                    energizerHistories.add(energizer.getHistorySnapshot());
                } else if (be instanceof ProcessorBlockEntity proc && proc.isOnline()) {
                    totProc[0]++;
                    int q = proc.getContainerData().get(3);
                    if (q > 0 || proc.getContainerData().get(0) > 0) actProc[0]++;
                    qBatches[0] += q;
                } else if (be instanceof StockKeeperBlockEntity) {
                    keepers[0]++;
                } else if (be instanceof FluidConnectorBlockEntity || be instanceof FluidCableConnectorBlockEntity) {
                    fIfaces[0]++;
                } else if (be.getClass().getSimpleName().startsWith("ChemicalConnector") || be.getClass().getSimpleName().startsWith("ChemicalCableConnector")) {
                    cIfaces[0]++;
                }
            });

            List<TopItemEntry> topItems = itemTotals.entrySet().stream()
                .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed()).limit(5)
                .map(e -> new TopItemEntry(itemTemplates.get(e.getKey()), e.getValue())).toList();
            List<TopFluidEntry> topFluids = fluidTotals.entrySet().stream()
                .sorted(Map.Entry.<FluidKey, Long>comparingByValue().reversed()).limit(5)
                .map(e -> new TopFluidEntry(fluidTemplates.get(e.getKey()), e.getValue())).toList();

            List<TopChemicalEntry> topChemicals = chemTotals.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(5)
                .map(e -> new TopChemicalEntry(e.getKey(), e.getValue())).toList();
            int maxHistLen = 0;
            for (var h : energizerHistories) maxHistLen = Math.max(maxHistLen, h.size());
            List<PowerHistoryPoint> mergedHistory = new ArrayList<>(maxHistLen + 1);
            for (int idx = 0; idx < maxHistLen; idx++) {
                long sSum = 0L, cSum = 0L, inSum = 0L, outSum = 0L;
                for (var h : energizerHistories) {
                    int offset = maxHistLen - h.size();
                    if (idx >= offset) {
                        var pt = h.get(idx - offset);
                        sSum += pt.stored();
                        cSum += pt.capacity();
                        inSum += pt.inPerTick();
                        outSum += pt.outPerTick();
                    }
                }
                mergedHistory.add(new PowerHistoryPoint(sSum, cSum, inSum, outSum));
            }
            if (energizers[0] > 0) {
                if (mergedHistory.size() >= NetworkEnergizerBlockEntity.HISTORY_LIMIT) mergedHistory.remove(0);
                mergedHistory.add(new PowerHistoryPoint(energyStored[0], energyCap[0], energyIn[0], energyOut[0]));
            }

            player.connection.send(new NetworkMonitorPayload(
                false, itemUsed[0], itemCap[0], itemDisks[0], fluidUsed[0], fluidCap[0], fluidDisks[0], chemUsed[0], chemCap[0], chemDisks[0],
                energyStored[0], energyCap[0], energyIn[0], energyOut[0], energizers[0],
                totProc[0], actProc[0], qBatches[0], drives[0], keepers[0], fIfaces[0], cIfaces[0],
                maxBeacon[0], new ArrayList<>(dims), links, topItems, topFluids, topChemicals, mergedHistory
            ));
        });
    }

    public static void handleClient(NetworkMonitorPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> { if (!payload.request) TomsTerminalNetworkOverlay.updateSnapshot(payload); });
    }

    private static int getBeaconLevel(StorageTerminalBlockEntity stbe) {
        try {
            Field f = StorageTerminalBlockEntity.class.getDeclaredField("beaconLevel");
            f.setAccessible(true);
            return Math.max(0, f.getInt(stbe));
        } catch (Throwable ignored) { return 0; }
    }

    private record ItemKey(ItemStack sample) {
        @Override public boolean equals(Object o) { return o instanceof ItemKey k && ItemStack.isSameItemSameComponents(sample, k.sample); }
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(sample); }
    }
    private record FluidKey(FluidStack sample) {
        @Override public boolean equals(Object o) { return o instanceof FluidKey k && FluidStack.isSameFluidSameComponents(sample, k.sample); }
        @Override public int hashCode() { return FluidStack.hashFluidAndComponents(sample); }
    }
    private static StorageTerminalBlockEntity getTerminal(StorageTerminalMenu menu) {
        try {
            for (Field f : StorageTerminalMenu.class.getDeclaredFields()) {
                if (StorageTerminalBlockEntity.class.isAssignableFrom(f.getType())) { f.setAccessible(true); return (StorageTerminalBlockEntity) f.get(menu); }
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
