package com.wizardon007.tomsdigitalstorage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID)
public class PortableBackpackPickupHandler {

    @SubscribeEvent
    public static void onItemPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (!(player.level() instanceof ServerLevel serverLevel)) return;

        ItemEntity itemEntity = event.getItemEntity();
        if (itemEntity.hasPickUpDelay()) return;

        ItemStack picked = itemEntity.getItem();
        if (picked.isEmpty() || picked.getItem() instanceof StorageDiskItem) return;

        // 1. Find equipped Curio Portable Terminal first, otherwise check player inventory
        ItemStack terminal = ItemStack.EMPTY;
        if (ModList.get().isLoaded("curios")) {
            terminal = CuriosCompat.getEquippedTerminal(player);
        }
        if (terminal.isEmpty()) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack s = player.getInventory().getItem(i);
                if (s.getItem() instanceof PortableTerminalItem) {
                    terminal = s;
                    break;
                }
            }
        }
        if (terminal.isEmpty()) return;

        // 2. Require an AutoPickupUpgradeItem installed in the Portable Terminal's upgrade slot
        ItemContainerContents upgradeContents = terminal.getOrDefault(ModDataComponents.HELD_UPGRADE.get(), ItemContainerContents.EMPTY);
        boolean hasAutoPickup = upgradeContents.getSlots() > 0
            && upgradeContents.getStackInSlot(0).getItem() instanceof AutoPickupUpgradeItem;
        if (!hasAutoPickup) return;

        // 3. Read the disk inside the Portable Terminal
        ItemContainerContents contents = terminal.getOrDefault(ModDataComponents.HELD_DISK.get(), ItemContainerContents.EMPTY);
        if (contents.getSlots() == 0) return;
        ItemStack disk = contents.getStackInSlot(0).copy();
        if (disk.isEmpty() || !(disk.getItem() instanceof StorageDiskItem diskItem)) return;

        UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
        if (uuid == null) return;

        DiskFilter filter = disk.get(ModDataComponents.DISK_FILTER.get());
        if (filter != null && !filter.allows(picked)) return;

        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        List<StoredEntry> entries = manager.getOrCreateDisk(uuid);

        // 4. Only pick up items that are ALREADY stored inside this disk
        StoredEntry matchingEntry = null;
        for (StoredEntry entry : entries) {
            if (entry.matches(picked) && entry.getCount() > 0) {
                matchingEntry = entry;
                break;
            }
        }
        if (matchingEntry == null) return;

        int weight = StoredEntry.getWeightFor(picked);
        long freeUnits = diskItem.getCapacity() - manager.getTotalStored(uuid);
        long maxFit = freeUnits / weight;
        if (maxFit <= 0) return;

        int toInsert = (int) Math.min(picked.getCount(), maxFit);
        matchingEntry.grow(toInsert);

        manager.markUpdated();
        int clamped = (int) Math.min(Integer.MAX_VALUE, manager.getTotalStored(uuid));
        disk.set(ModDataComponents.DISK_STATS.get(), new DiskStats(clamped, diskItem.getCapacity()));
        terminal.set(ModDataComponents.HELD_DISK.get(), ItemContainerContents.fromItems(List.of(disk)));

        int leftover = picked.getCount() - toInsert;
        player.take(itemEntity, toInsert);
        if (leftover <= 0) {
            itemEntity.setItem(ItemStack.EMPTY);
            itemEntity.discard();
            event.setCanPickup(net.minecraft.util.TriState.FALSE);
        } else {
            picked.setCount(leftover);
        }
    }
}
