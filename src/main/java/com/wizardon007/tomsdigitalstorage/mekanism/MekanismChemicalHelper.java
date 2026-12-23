package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.*;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;
import java.util.*;
import java.util.function.Consumer;

public final class MekanismChemicalHelper {
    private MekanismChemicalHelper() {}

    public static @Nullable ResourceHandler<ChemicalResource> getBlockChemicalHandler(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        var h = Capabilities.CHEMICAL.getCapabilityIfLoaded(level, pos, side);
        return h != null ? h : Capabilities.CHEMICAL.getCapabilityIfLoaded(level, pos, null);
    }

    public static @Nullable ResourceHandler<ChemicalResource> getItemChemicalHandler(ItemStack stack) {
        return stack.isEmpty() ? null : Capabilities.CHEMICAL.getCapability(ItemAccess.forStack(stack));
    }

    public static @Nullable Identifier getFirstChemicalIdInItem(ItemStack stack) {
        var h = getItemChemicalHandler(stack);
        if (h == null) return null;
        for (int i = 0; i < h.size(); i++) {
            ChemicalResource res = h.getResource(i);
            if (!res.isEmpty() && h.getAmountAsLong(i) > 0L) {
                Identifier key = MekanismAPI.CHEMICAL_REGISTRY.getKey(res.getChemical());
                if (key != null && !key.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) return key;
            }
        }
        return null;
    }

    public static ChemicalResource resolveResource(@Nullable Identifier id) {
        if (id == null || id.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) return ChemicalResource.EMPTY;
        Chemical c = MekanismAPI.CHEMICAL_REGISTRY.get(id).map(Holder::value).orElse(null);
        return c == null ? ChemicalResource.EMPTY : ChemicalResource.of(c);
    }

    public static List<DiskDriveBlockEntity> getConnectedDrives(ServerLevel level, BlockPos origin) {
        List<DiskDriveBlockEntity> drives = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(level, origin, (_, be) -> {
            if (be instanceof DiskDriveBlockEntity d) drives.add(d);
        });
        drives.sort(Comparator.comparing(DiskDriveBlockEntity::getPriority).reversed());
        return drives;
    }

    public static List<ChemicalConnectorBlockEntity> getConnectedConnectors(ServerLevel level, BlockPos origin) {
        List<ChemicalConnectorBlockEntity> list = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(level, origin, (_, be) -> {
            if (be instanceof ChemicalConnectorBlockEntity cc) list.add(cc);
        });
        return list;
    }

    public static boolean matchesFilter(@Nullable DiskFilter filter, Identifier chemId) {
        return filter == null || filter.items().isEmpty() || (filter.blacklist() != filter.items().contains(chemId.toString()));
    }

    public static long pullExpectedChemicals(ServerLevel level, BlockPos origin, BlockPos targetPos, Direction side, List<ProcessorBlockEntity> processors, List<DiskDriveBlockEntity> drives, DiskStorageManager manager, long budgetMb) {
        var handler = getBlockChemicalHandler(level, targetPos, side);
        if (handler == null) return 0L;
        List<ChemicalConnectorBlockEntity> connectors = getConnectedConnectors(level, origin);
        long pulledTotal = 0L;
        for (int slot = 0; slot < handler.size() && budgetMb > 0L; slot++) {
            ChemicalResource res = handler.getResource(slot);
            if (res.isEmpty()) continue;
            Identifier chemId = MekanismAPI.CHEMICAL_REGISTRY.getKey(res.getChemical());
            if (chemId == null || chemId.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) continue;
            long needed = 0L;
            for (ProcessorBlockEntity proc : processors) needed += proc.getExpectedChemicalNeed(chemId);
            if (needed <= 0L) continue;
            long avail = handler.getAmountAsLong(slot);
            int toPull = (int) Math.min(Integer.MAX_VALUE, Math.min(budgetMb, Math.min(needed, avail)));
            if (toPull <= 0) continue;
            try (var tx = Transaction.openRoot()) {
                int extracted = handler.extract(slot, res, toPull, tx);
                if (extracted > 0) {
                    long stored = insertIntoNetwork(level, drives, connectors, manager, chemId, extracted);
                    if (stored == extracted) {
                        tx.commit();
                        budgetMb -= extracted;
                        pulledTotal += extracted;
                    }
                }
            }
        }
        return pulledTotal;
    }

    public static long insertIntoDrives(List<DiskDriveBlockEntity> drives, DiskStorageManager manager, Identifier chemId, long amountMb) {
        if (amountMb <= 0L || chemId == null || chemId.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) return 0L;
        long remaining = amountMb;
        boolean changed = false;
        for (DiskDriveBlockEntity drive : drives) {
            var inv = drive.getDiskInventory();
            for (int slot = 0; slot < inv.getSlots() && remaining > 0L; slot++) {
                ItemStack disk = inv.getStackInSlot(slot);
                if (!(disk.getItem() instanceof ChemicalStorageDiskItem chemDisk)) continue;
                DiskFilter filter = disk.get(ModDataComponents.DISK_FILTER.get());
                if (!matchesFilter(filter, chemId)) continue;
                UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) { uuid = UUID.randomUUID(); disk.set(ModDataComponents.DISK_UUID.get(), uuid); }
                long cap = chemDisk.getCapacityMb();
                long free = (cap == Long.MAX_VALUE) ? remaining : Math.max(0L, cap - manager.getTotalStoredChemicalMb(uuid));
                if (free > 0L) {
                    long step = Math.min(remaining, free);
                    List<StoredChemicalEntry> entries = manager.getOrCreateChemicalDisk(uuid);
                    StoredChemicalEntry match = entries.stream().filter(e -> e.matches(chemId)).findFirst().orElse(null);
                    if (match != null) match.grow(step); else entries.add(new StoredChemicalEntry(chemId, step));
                    remaining -= step; changed = true;
                    disk.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(manager.getTotalStoredChemicalMb(uuid), cap));
                    drive.refreshLedStates();
                } else if (filter != null && filter.voidOverflow()) {
                    remaining = 0L;
                }
            }
        }
        if (changed) manager.markUpdated();
        return amountMb - remaining;
    }

    public static long insertIntoNetwork(ServerLevel level, List<DiskDriveBlockEntity> drives, List<ChemicalConnectorBlockEntity> connectors, DiskStorageManager manager, Identifier chemId, long amountMb) {
        long remaining = amountMb - insertIntoDrives(drives, manager, chemId, amountMb);
        if (remaining > 0L) {
            ChemicalResource res = resolveResource(chemId);
            if (!res.isEmpty()) {
                for (ChemicalConnectorBlockEntity cc : connectors) {
                    if (remaining <= 0L) break;
                    remaining -= cc.insertChemicalIntoAttachedTanks(level, res, (int) Math.min(Integer.MAX_VALUE, remaining));
                }
            }
        }
        return amountMb - remaining;
    }

    public static long extractFromNetwork(ServerLevel level, List<DiskDriveBlockEntity> drives, List<ChemicalConnectorBlockEntity> connectors, DiskStorageManager manager, Identifier chemId, long amountMb) {
        if (amountMb <= 0L || chemId == null) return 0L;
        long remaining = amountMb;
        boolean changed = false;
        for (DiskDriveBlockEntity drive : drives) {
            var inv = drive.getDiskInventory();
            for (int slot = 0; slot < inv.getSlots() && remaining > 0L; slot++) {
                ItemStack disk = inv.getStackInSlot(slot);
                if (!(disk.getItem() instanceof ChemicalStorageDiskItem chemDisk)) continue;
                UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                List<StoredChemicalEntry> entries = manager.getOrCreateChemicalDisk(uuid);
                for (int i = 0; i < entries.size() && remaining > 0L; i++) {
                    StoredChemicalEntry entry = entries.get(i);
                    if (!entry.matches(chemId) || entry.getAmount() <= 0L) continue;
                    long step = Math.min(remaining, entry.getAmount());
                    entry.shrink(step);
                    if (entry.getAmount() <= 0L) entries.remove(i--);
                    remaining -= step; changed = true;
                }
                if (changed) {
                    disk.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(manager.getTotalStoredChemicalMb(uuid), chemDisk.getCapacityMb()));
                    drive.refreshLedStates();
                }
            }
        }
        if (changed) manager.markUpdated();
        if (remaining > 0L) {
            ChemicalResource res = resolveResource(chemId);
            if (!res.isEmpty()) {
                for (ChemicalConnectorBlockEntity cc : connectors) {
                    if (remaining <= 0L) break;
                    remaining -= cc.extractChemicalFromAttachedTanks(level, res, (int) Math.min(Integer.MAX_VALUE, remaining));
                }
            }
        }
        return amountMb - remaining;
    }

    public static List<StoredChemicalEntry> collectAllChemicals(ServerLevel level, List<DiskDriveBlockEntity> drives, List<ChemicalConnectorBlockEntity> connectors, DiskStorageManager manager) {
        Map<Identifier, Long> totals = new LinkedHashMap<>();
        for (DiskDriveBlockEntity drive : drives) {
            var inv = drive.getDiskInventory();
            for (int slot = 0; slot < inv.getSlots(); slot++) {
                ItemStack disk = inv.getStackInSlot(slot);
                if (!(disk.getItem() instanceof ChemicalStorageDiskItem)) continue;
                UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
                if (uuid != null) for (StoredChemicalEntry e : manager.getOrCreateChemicalDisk(uuid)) if (e.getAmount() > 0L) totals.merge(e.getChemicalId(), e.getAmount(), Long::sum);
            }
        }
        for (ChemicalConnectorBlockEntity cc : connectors) {
            for (StoredChemicalEntry e : cc.getAttachedChemicals(level)) if (e.getAmount() > 0L) totals.merge(e.getChemicalId(), e.getAmount(), Long::sum);
        }
        List<StoredChemicalEntry> out = new ArrayList<>();
        totals.forEach((id, amt) -> out.add(new StoredChemicalEntry(id, amt)));
        return out;
    }

    public static boolean handleChemicalContainerClick(ServerLevel level, BlockPos origin, ItemStack carried, @Nullable Identifier clickedChemId, int button, Consumer<ItemStack> setCarried) {
        ResourceHandler<ChemicalResource> itemHandler = getItemChemicalHandler(carried);
        if (itemHandler == null) return false;
        var drives = getConnectedDrives(level, origin);
        var connectors = getConnectedConnectors(level, origin);
        var manager = DiskStorageManager.get(level);
        Identifier heldChem = getFirstChemicalIdInItem(carried);
        if (heldChem != null && (button == 1 || clickedChemId == null || clickedChemId.equals(heldChem))) {
            ChemicalResource res = resolveResource(heldChem);
            if (!res.isEmpty()) {
                int maxDrain = (button == 1) ? 1000 : 16000;
                int simExtract;
                try (Transaction tx = Transaction.openRoot()) { simExtract = itemHandler.extract(0, res, maxDrain, tx); }
                if (simExtract > 0) {
                    long inserted = insertIntoNetwork(level, drives, connectors, manager, heldChem, simExtract);
                    if (inserted > 0L) {
                        try (Transaction tx = Transaction.openRoot()) { itemHandler.extract(0, res, (int) inserted, tx); tx.commit(); }
                        setCarried.accept(carried);
                        return true;
                    }
                }
            }
        }
        if (clickedChemId != null) {
            ChemicalResource res = resolveResource(clickedChemId);
            if (!res.isEmpty()) {
                int want = (button == 1) ? 1000 : 16000;
                long pulled = extractFromNetwork(level, drives, connectors, manager, clickedChemId, want);
                if (pulled > 0L) {
                    int accepted = 0;
                    try (Transaction tx = Transaction.openRoot()) { accepted = itemHandler.insert(0, res, (int) pulled, tx); if (accepted > 0) tx.commit(); }
                    if (accepted < pulled) insertIntoNetwork(level, drives, connectors, manager, clickedChemId, pulled - accepted);
                    if (accepted > 0) { setCarried.accept(carried); return true; }
                }
            }
        }
        return false;
    }

    public static long countChemicalInNetwork(ServerLevel level, BlockPos origin, @Nullable Identifier chemId) {
        if (chemId == null) return 0L;
        var drives = getConnectedDrives(level, origin);
        var connectors = getConnectedConnectors(level, origin);
        var mgr = DiskStorageManager.get(level);
        long total = 0L;
        for (StoredChemicalEntry e : collectAllChemicals(level, drives, connectors, mgr)) {
            if (e.matches(chemId)) total += e.getAmount();
        }
        return total;
    }

    public static long consumeChemicalInNetwork(ServerLevel level, BlockPos origin, @Nullable Identifier chemId, long amountMb) {
        if (chemId == null || amountMb <= 0L) return 0L;
        return extractFromNetwork(level, getConnectedDrives(level, origin), getConnectedConnectors(level, origin), DiskStorageManager.get(level), chemId, amountMb);
    }

    public static boolean canInsertAllChemicalsIntoMachine(ServerLevel level, BlockPos processorPos, List<Direction> dirs, List<ChemicalAmount> chems) {
        if (chems.isEmpty()) return true;
        for (Direction dir : dirs) {
            var rh = getBlockChemicalHandler(level, processorPos.relative(dir), dir.getOpposite());
            if (rh != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    boolean allFit = true;
                    for (ChemicalAmount ca : chems) {
                        ChemicalResource res = resolveResource(ca.getIdentifier());
                        int amt = (int) Math.min(Integer.MAX_VALUE, ca.amount());
                        if (res.isEmpty() || rh.insert(res, amt, tx) < amt) { allFit = false; break; }
                    }
                    if (allFit) return true;
                }
            }
        }
        return false;
    }

    public static void insertChemicalIntoAdjacentMachine(ServerLevel level, BlockPos processorPos, List<Direction> dirs, ChemicalAmount ca) {
        ChemicalResource res = resolveResource(ca.getIdentifier());
        if (res.isEmpty()) return;
        long rem = ca.amount();
        for (Direction dir : dirs) {
            if (rem <= 0L) return;
            var rh = getBlockChemicalHandler(level, processorPos.relative(dir), dir.getOpposite());
            if (rh != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    int ins = rh.insert(res, (int) Math.min(Integer.MAX_VALUE, rem), tx);
                    if (ins > 0) { tx.commit(); rem -= ins; }
                }
            }
        }
    }

    public static long pullChemicalFromAdjacentMachine(ServerLevel level, BlockPos processorPos, List<Direction> dirs, @Nullable Identifier chemId, long maxMb) {
        ChemicalResource res = resolveResource(chemId);
        if (res.isEmpty() || maxMb <= 0L) return 0L;
        long pulled = 0L;
        var drives = getConnectedDrives(level, processorPos);
        var connectors = getConnectedConnectors(level, processorPos);
        var mgr = DiskStorageManager.get(level);
        for (Direction dir : dirs) {
            if (pulled >= maxMb) break;
            var rh = getBlockChemicalHandler(level, processorPos.relative(dir), dir.getOpposite());
            if (rh != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    int ext = rh.extract(res, (int) Math.min(Integer.MAX_VALUE, maxMb - pulled), tx);
                    if (ext > 0) {
                        long stored = insertIntoNetwork(level, drives, connectors, mgr, chemId, ext);
                        if (stored > 0L) {
                            try (Transaction tx2 = Transaction.openRoot()) {
                                int actual = rh.extract(res, (int) stored, tx2);
                                if (actual > 0) { tx2.commit(); pulled += actual; }
                            }
                        }
                    }
                }
            }
        }
        return pulled;
    }
}
