package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.resources.Identifier;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

public class DiskStorageManager extends SavedData {
    private final Map<UUID, List<StoredEntry>> disks = new HashMap<>();

    public static final Codec<DiskStorageManager> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, StoredEntry.CODEC.listOf())
            .fieldOf("disks")
            .forGetter(m -> m.disks)
    ).apply(instance, DiskStorageManager::new));

    public static final SavedDataType<DiskStorageManager> TYPE = new SavedDataType<DiskStorageManager>(
    	    Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "toms_digital_disks"),
    	    ctx -> new DiskStorageManager(),
    	    ctx -> CODEC,
    	    null
    	);

    public DiskStorageManager() {}

    private DiskStorageManager(Map<UUID, List<StoredEntry>> loadedDisks) {
        loadedDisks.forEach((uuid, entries) -> this.disks.put(uuid, new ArrayList<>(entries)));
    }

    public static DiskStorageManager get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<StoredEntry> getOrCreateDisk(UUID uuid) {
        return disks.computeIfAbsent(uuid, k -> {
            setDirty();
            return new ArrayList<>();
        });
    }

    public long getTotalStored(UUID uuid) {
        List<StoredEntry> entries = disks.get(uuid);
        if (entries == null) return 0L;
        long total = 0L;
        for (StoredEntry entry : entries) {
            total += entry.getCount();
        }
        return total;
    }

    public void markUpdated() {
        this.setDirty();
    }

    public int transferItems(ItemStack sourceDisk, ItemStack destDisk, int maxItemsPerTick) {
        if (!(sourceDisk.getItem() instanceof StorageDiskItem srcItem)
            || !(destDisk.getItem() instanceof StorageDiskItem dstItem)) {
            return 0;
        }

        UUID srcId = sourceDisk.get(ModDataComponents.DISK_UUID.get());
        UUID dstId = destDisk.get(ModDataComponents.DISK_UUID.get());
        if (srcId == null || dstId == null || srcId.equals(dstId)) {
            return 0;
        }

        List<StoredEntry> srcEntries = getOrCreateDisk(srcId);
        if (srcEntries.isEmpty()) return 0;

        long dstFree = dstItem.getCapacity() - getTotalStored(dstId);
        if (dstFree <= 0) return 0;

        int budget = (int) Math.min(maxItemsPerTick, dstFree);
        int movedTotal = 0;
        List<StoredEntry> dstEntries = getOrCreateDisk(dstId);

        for (int i = srcEntries.size() - 1; i >= 0 && budget > 0; i--) {
            StoredEntry srcEntry = srcEntries.get(i);
            int toMove = (int) Math.min(budget, srcEntry.getCount());
            if (toMove <= 0) continue;

            // Merge into existing entry in destination if present
            boolean merged = false;
            for (StoredEntry dstEntry : dstEntries) {
                if (dstEntry.matches(srcEntry.getTemplate())) {
                    dstEntry.grow(toMove);
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                dstEntries.add(new StoredEntry(srcEntry.getTemplate(), toMove));
            }

            srcEntry.shrink(toMove);
            if (srcEntry.getCount() <= 0) {
                srcEntries.remove(i);
            }

            budget -= toMove;
            movedTotal += toMove;
        }

        if (movedTotal > 0) {
            markUpdated();
            sourceDisk.set(ModDataComponents.DISK_STATS.get(),
                new DiskStats((int) Math.min(Integer.MAX_VALUE, getTotalStored(srcId)), srcItem.getCapacity()));
            destDisk.set(ModDataComponents.DISK_STATS.get(),
                new DiskStats((int) Math.min(Integer.MAX_VALUE, getTotalStored(dstId)), dstItem.getCapacity()));
        }

        return movedTotal;
    }
}
