package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.NotNull;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DiskStorageManager extends SavedData {
    private static final Codec<DiskStorageManager> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, StoredEntry.CODEC.listOf())
            .optionalFieldOf("disks", Map.of())
            .forGetter(m -> m.disks),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, StoredFluidEntry.CODEC.listOf())
            .optionalFieldOf("fluid_disks", Map.of())
            .forGetter(m -> m.fluidDisks),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, StoredChemicalEntry.CODEC.listOf())
            .optionalFieldOf("chemical_disks", Map.of())
            .forGetter(m -> m.chemicalDisks)
    ).apply(instance, DiskStorageManager::new));

    public static final SavedDataType<DiskStorageManager> TYPE = new SavedDataType<DiskStorageManager>(
            Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "toms_digital_disks"),
            _ -> new DiskStorageManager(),
            _ -> CODEC,
            null
        );

    private final Map<UUID, List<StoredEntry>> disks = new HashMap<>();
    private final Map<UUID, List<StoredFluidEntry>> fluidDisks = new HashMap<>();
    private final Map<UUID, List<StoredChemicalEntry>> chemicalDisks = new HashMap<>();

    public DiskStorageManager() {}

    private DiskStorageManager(Map<UUID, List<StoredEntry>> loadedItems, Map<UUID, List<StoredFluidEntry>> loadedFluids, Map<UUID, List<StoredChemicalEntry>> loadedChemicals) {
        loadedItems.forEach((uuid, list) -> this.disks.put(uuid, new ArrayList<>(list)));
        loadedFluids.forEach((uuid, list) -> this.fluidDisks.put(uuid, new ArrayList<>(list)));
        loadedChemicals.forEach((uuid, list) -> this.chemicalDisks.put(uuid, new ArrayList<>(list)));
    }

    public static DiskStorageManager get(@NotNull ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    // --- Item Disks ---

    public List<StoredEntry> getOrCreateDisk(UUID uuid) {
        return disks.computeIfAbsent(uuid, _ -> new ArrayList<>());
    }

    public long getTotalStored(UUID uuid) {
        long total = 0L;
        for (StoredEntry entry : getOrCreateDisk(uuid)) {
            total += entry.getCount() * StoredEntry.getWeightFor(entry.getTemplate());
        }
        return total;
    }

    public int transferItems(ItemStack srcDisk, ItemStack dstDisk, int maxItems) {
        if (!(srcDisk.getItem() instanceof StorageDiskItem srcItem) || !(dstDisk.getItem() instanceof StorageDiskItem dstItem)) {
            return 0;
        }
        UUID srcUuid = srcDisk.get(ModDataComponents.DISK_UUID.get());
        UUID dstUuid = dstDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcUuid == null || dstUuid == null || srcUuid.equals(dstUuid)) return 0;

        List<StoredEntry> srcEntries = getOrCreateDisk(srcUuid);
        List<StoredEntry> dstEntries = getOrCreateDisk(dstUuid);
        if (srcEntries.isEmpty()) return 0;

        int moved = 0;
        for (int i = 0; i < srcEntries.size() && moved < maxItems; i++) {
            StoredEntry srcEntry = srcEntries.get(i);
            if (srcEntry.getCount() <= 0) continue;

            int weight = StoredEntry.getWeightFor(srcEntry.getTemplate());
            long dstFree = dstItem.getCapacity() - getTotalStored(dstUuid);
            long canFit = dstFree / weight;
            if (canFit <= 0) continue;

            int step = (int) Math.min(maxItems - moved, Math.min(srcEntry.getCount(), canFit));
            if (step <= 0) continue;

            boolean merged = false;
            for (StoredEntry dstEntry : dstEntries) {
                if (dstEntry.matches(srcEntry.getTemplate())) {
                    dstEntry.grow(step);
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                dstEntries.add(new StoredEntry(srcEntry.getTemplate(), step));
            }

            srcEntry.shrink(step);
            if (srcEntry.getCount() <= 0) {
                srcEntries.remove(i);
                i--;
            }
            moved += step;
        }

        if (moved > 0) {
            markUpdated();
            srcDisk.set(ModDataComponents.DISK_STATS.get(), new DiskStats((int) Math.min(Integer.MAX_VALUE, getTotalStored(srcUuid)), srcItem.getCapacity()));
            dstDisk.set(ModDataComponents.DISK_STATS.get(), new DiskStats((int) Math.min(Integer.MAX_VALUE, getTotalStored(dstUuid)), dstItem.getCapacity()));
        }
        return moved;
    }

    // --- Fluid Disks ---

    public List<StoredFluidEntry> getOrCreateFluidDisk(UUID uuid) {
        return fluidDisks.computeIfAbsent(uuid, _ -> new ArrayList<>());
    }

    public long getTotalStoredMb(UUID uuid) {
        long total = 0L;
        for (StoredFluidEntry entry : getOrCreateFluidDisk(uuid)) {
            total += entry.getAmount();
        }
        return total;
    }

    public int transferFluids(ItemStack srcDisk, ItemStack dstDisk, int maxMb) {
        if (!(srcDisk.getItem() instanceof FluidStorageDiskItem srcItem) || !(dstDisk.getItem() instanceof FluidStorageDiskItem dstItem)) {
            return 0;
        }
        UUID srcUuid = srcDisk.get(ModDataComponents.DISK_UUID.get());
        UUID dstUuid = dstDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcUuid == null || dstUuid == null || srcUuid.equals(dstUuid)) return 0;

        List<StoredFluidEntry> srcEntries = getOrCreateFluidDisk(srcUuid);
        List<StoredFluidEntry> dstEntries = getOrCreateFluidDisk(dstUuid);
        if (srcEntries.isEmpty()) return 0;

        int moved = 0;
        for (int i = 0; i < srcEntries.size() && moved < maxMb; i++) {
            StoredFluidEntry srcEntry = srcEntries.get(i);
            if (srcEntry.getAmount() <= 0) continue;

            long dstFree = dstItem.getCapacityMb() - getTotalStoredMb(dstUuid);
            if (dstFree <= 0) continue;

            int step = (int) Math.min(maxMb - moved, Math.min(srcEntry.getAmount(), dstFree));
            if (step <= 0) continue;

            boolean merged = false;
            for (StoredFluidEntry dstEntry : dstEntries) {
                if (dstEntry.matches(srcEntry.getTemplate())) {
                    dstEntry.grow(step);
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                dstEntries.add(new StoredFluidEntry(srcEntry.getTemplate(), step));
            }

            srcEntry.shrink(step);
            if (srcEntry.getAmount() <= 0) {
                srcEntries.remove(i);
                i--;
            }
            moved += step;
        }

        if (moved > 0) {
            markUpdated();
            srcDisk.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(getTotalStoredMb(srcUuid), srcItem.getCapacityMb()));
            dstDisk.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(getTotalStoredMb(dstUuid), dstItem.getCapacityMb()));
        }
        return moved;
    }

    public void markUpdated() {
        setDirty();
    }

    // --- Chemical Disks ---

    public List<StoredChemicalEntry> getOrCreateChemicalDisk(UUID uuid) {
        return chemicalDisks.computeIfAbsent(uuid, _ -> new ArrayList<>());
    }

    public long getTotalStoredChemicalMb(UUID uuid) {
        long total = 0L;
        for (StoredChemicalEntry entry : getOrCreateChemicalDisk(uuid)) {
            total += entry.getAmount();
        }
        return total;
    }

    public int transferChemicals(ItemStack srcDisk, ItemStack dstDisk, int maxMb) {
        if (!(srcDisk.getItem() instanceof ChemicalStorageDiskItem srcItem) || !(dstDisk.getItem() instanceof ChemicalStorageDiskItem dstItem)) {
            return 0;
        }
        UUID srcUuid = srcDisk.get(ModDataComponents.DISK_UUID.get());
        UUID dstUuid = dstDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcUuid == null || dstUuid == null || srcUuid.equals(dstUuid)) return 0;

        List<StoredChemicalEntry> srcEntries = getOrCreateChemicalDisk(srcUuid);
        List<StoredChemicalEntry> dstEntries = getOrCreateChemicalDisk(dstUuid);
        if (srcEntries.isEmpty()) return 0;

        int moved = 0;
        for (int i = 0; i < srcEntries.size() && moved < maxMb; i++) {
            StoredChemicalEntry srcEntry = srcEntries.get(i);
            if (srcEntry.getAmount() <= 0) continue;

            long dstFree = dstItem.getCapacityMb() - getTotalStoredChemicalMb(dstUuid);
            if (dstFree <= 0) continue;

            int step = (int) Math.min(maxMb - moved, Math.min(srcEntry.getAmount(), dstFree));
            if (step <= 0) continue;

            boolean merged = false;
            for (StoredChemicalEntry dstEntry : dstEntries) {
                if (dstEntry.matches(srcEntry.getChemicalId())) {
                    dstEntry.grow(step);
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                dstEntries.add(new StoredChemicalEntry(srcEntry.getChemicalId(), step));
            }

            srcEntry.shrink(step);
            if (srcEntry.getAmount() <= 0) {
                srcEntries.remove(i);
                i--;
            }
            moved += step;
        }

        if (moved > 0) {
            markUpdated();
            srcDisk.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(getTotalStoredChemicalMb(srcUuid), srcItem.getCapacityMb()));
            dstDisk.set(ModDataComponents.CHEMICAL_DISK_STATS.get(), new ChemicalDiskStats(getTotalStoredChemicalMb(dstUuid), dstItem.getCapacityMb()));
        }
        return moved;
    }
}
