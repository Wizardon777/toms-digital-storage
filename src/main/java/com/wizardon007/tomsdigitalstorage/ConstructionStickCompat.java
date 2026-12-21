package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.Content;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.components.WorldPos;
import com.tom.storagemod.inventory.StoredItemStack;
import com.tom.storagemod.inventory.TerminalItemStack;
import com.tom.storagemod.item.AdvWirelessTerminalItem;
import mrbysco.constructionstick.ConstructionStick;
import mrbysco.constructionstick.api.IContainerHandler;
import mrbysco.constructionstick.containers.ContainerTrace;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ConstructionStickCompat {
    private ConstructionStickCompat() {}

    public static void init() {
        ConstructionStick.containerManager.register(new PortableDiskContainerHandler());
        ConstructionStick.containerManager.register(new WirelessTerminalContainerHandler());
    }

    private static boolean hasPortableDiskSupply(Player player, ItemStack target) {
        if (!(player instanceof ServerPlayer serverPlayer)) return false;
        if (!(serverPlayer.level() instanceof ServerLevel serverLevel)) return false;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);

        if (ModList.get().isLoaded("curios")) {
            ItemStack curio = CuriosCompat.getEquippedTerminal(player);
            if (diskHasMatchingItem(manager, curio, target)) return true;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (diskHasMatchingItem(manager, s, target)) return true;
        }
        return false;
    }

    private static boolean diskHasMatchingItem(DiskStorageManager manager, ItemStack terminal, ItemStack target) {
        if (terminal.isEmpty() || !(terminal.getItem() instanceof PortableTerminalItem)) return false;
        ItemContainerContents contents = terminal.getOrDefault(ModDataComponents.HELD_DISK.get(), ItemContainerContents.EMPTY);
        if (contents.getSlots() == 0) return false;
        ItemStack disk = contents.getStackInSlot(0);
        if (disk.isEmpty() || !(disk.getItem() instanceof StorageDiskItem)) return false;
        UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
        if (uuid == null) return false;
        for (StoredEntry entry : manager.getOrCreateDisk(uuid)) {
            if (entry.matches(target) && entry.getCount() > 0) return true;
        }
        return false;
    }

    /**
     * Priority 2 (after player inventory): supplies blocks from a Portable Disk Drive
     * in the player's inventory OR equipped in a Curio slot.
     */
    private static final class PortableDiskContainerHandler implements IContainerHandler {
        private static ItemStack resolvePortableTerminal(Player player, ItemStack scannedStack) {
            if (scannedStack.getItem() instanceof PortableTerminalItem) {
                return scannedStack;
            }
            if (ModList.get().isLoaded("curios")) {
                ItemStack curio = CuriosCompat.getEquippedTerminal(player);
                if (!curio.isEmpty()) return curio;
            }
            return ItemStack.EMPTY;
        }

        private static UUID getDiskUuid(ItemStack terminal) {
            if (terminal.isEmpty()) return null;
            ItemContainerContents contents = terminal.getOrDefault(ModDataComponents.HELD_DISK.get(), ItemContainerContents.EMPTY);
            if (contents.getSlots() == 0) return null;
            ItemStack disk = contents.getStackInSlot(0);
            if (disk.isEmpty() || !(disk.getItem() instanceof StorageDiskItem)) return null;
            return disk.get(ModDataComponents.DISK_UUID.get());
        }

        @Override
        public boolean matches(Player player, ItemStack target, ItemStack itemStack) {
            if (!(player instanceof ServerPlayer) || target.isEmpty()) return false;
            ItemStack terminal = resolvePortableTerminal(player, itemStack);
            return getDiskUuid(terminal) != null;
        }

        @Override
        public int getSignature(Player player, ItemStack itemStack) {
            ItemStack terminal = resolvePortableTerminal(player, itemStack);
            UUID uuid = getDiskUuid(terminal);
            return uuid != null ? (0x5044534B ^ uuid.hashCode()) : System.identityHashCode(itemStack);
        }

        @Override
        public int countItems(Player player, ContainerTrace trace, ItemStack target, ItemStack itemStack) {
            if (!(player instanceof ServerPlayer serverPlayer)) return 0;
            if (!(serverPlayer.level() instanceof ServerLevel serverLevel)) return 0;
            ItemStack terminal = resolvePortableTerminal(player, itemStack);
            UUID uuid = getDiskUuid(terminal);
            if (uuid == null) return 0;

            DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            List<StoredEntry> entries = manager.getOrCreateDisk(uuid);
            long total = 0;
            for (StoredEntry entry : entries) {
                if (entry.matches(target) && entry.getCount() > 0) {
                    total += entry.getCount();
                }
            }
            return (int) Math.min(Integer.MAX_VALUE, total);
        }

        @Override
        public int useItems(Player player, ContainerTrace trace, ItemStack target, ItemStack itemStack, int count) {
            if (count <= 0) return 0;
            if (!(player instanceof ServerPlayer serverPlayer)) return count;
            if (!(serverPlayer.level() instanceof ServerLevel serverLevel)) return count;

            ItemStack terminal = resolvePortableTerminal(player, itemStack);
            if (terminal.isEmpty()) return count;
            ItemContainerContents contents = terminal.getOrDefault(ModDataComponents.HELD_DISK.get(), ItemContainerContents.EMPTY);
            if (contents.getSlots() == 0) return count;
            ItemStack disk = contents.getStackInSlot(0).copy();
            if (disk.isEmpty() || !(disk.getItem() instanceof StorageDiskItem diskItem)) return count;
            UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
            if (uuid == null) return count;

            DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            List<StoredEntry> entries = manager.getOrCreateDisk(uuid);
            int remaining = count;
            boolean changed = false;

            for (int i = 0; i < entries.size() && remaining > 0; i++) {
                StoredEntry entry = entries.get(i);
                if (!entry.matches(target) || entry.getCount() == 0) continue;
                long avail = entry.getCount();
                int take = (int) Math.min(remaining, avail);
                entry.shrink(take);
                remaining -= take;
                changed = true;
                if (entry.getCount() == 0) {
                    entries.remove(i);
                    i--;
                }
            }

            if (changed) {
                manager.markUpdated();
                int clamped = (int) Math.min(Integer.MAX_VALUE, manager.getTotalStored(uuid));
                disk.set(ModDataComponents.DISK_STATS.get(), new DiskStats(clamped, diskItem.getCapacity()));
                terminal.set(ModDataComponents.HELD_DISK.get(), ItemContainerContents.fromItems(List.of(disk)));
                serverPlayer.getInventory().setChanged();
            }
            return remaining;
        }
    }

    /**
     * Priority 3 (last): supplies blocks directly from a bound Tom's Storage network
     * via an Advanced Wireless Terminal once player inventory & Portable Disk Drives are checked.
     */
    private static final class WirelessTerminalContainerHandler implements IContainerHandler {
        private static StorageTerminalBlockEntity resolveTerminal(Player player, ItemStack itemStack) {
            if (!(player instanceof ServerPlayer serverPlayer)) return null;
            if (itemStack.isEmpty() || !(itemStack.getItem() instanceof AdvWirelessTerminalItem)) return null;
            WorldPos bound = itemStack.get(Content.boundPosComponent.get());
            if (bound == null) return null;
            MinecraftServer server = serverPlayer.level().getServer();
            if (server == null) return null;
            ServerLevel targetLevel = server.getLevel(bound.dim());
            if (targetLevel == null || !targetLevel.isLoaded(bound.pos())) return null;
            if (!(targetLevel.getBlockEntity(bound.pos()) instanceof StorageTerminalBlockEntity terminal)) return null;
            if (!terminal.canInteractWith(serverPlayer, true)) return null;
            return terminal;
        }

        @Override
        public boolean matches(Player player, ItemStack target, ItemStack itemStack) {
            return !target.isEmpty() && resolveTerminal(player, itemStack) != null;
        }

        @Override
        public int getSignature(Player player, ItemStack itemStack) {
            WorldPos bound = itemStack.get(Content.boundPosComponent.get());
            return bound != null ? (0x4157544D ^ bound.hashCode()) : System.identityHashCode(itemStack);
        }

        @Override
        public int countItems(Player player, ContainerTrace trace, ItemStack target, ItemStack itemStack) {
            StorageTerminalBlockEntity terminal = resolveTerminal(player, itemStack);
            if (terminal == null) return 0;
Map<StoredItemStack, TerminalItemStack> stacks = terminal.getStacks();
if (stacks == null || stacks.isEmpty()) return 0;
long total = 0;
for (TerminalItemStack tis : stacks.values()) {
if (tis != null && ItemStack.isSameItemSameComponents(tis.getStack(), target)) {
total += tis.getQuantity();
}
}
return (int) Math.min(Integer.MAX_VALUE, total);
}
@Override
public int useItems(Player player, ContainerTrace trace, ItemStack target, ItemStack itemStack, int count) {
if (count <= 0) return 0;
// Ensure any Portable Disk Drive (including in a Curio slot) is drained before the network
if (hasPortableDiskSupply(player, target)) {
return count;
}
StorageTerminalBlockEntity terminal = resolveTerminal(player, itemStack);
if (terminal == null) return count;
StoredItemStack query = new StoredItemStack(target.copyWithCount(1));
StoredItemStack pulled = terminal.pullStack(query, count);
if (pulled == null || pulled.getQuantity() == 0) return count;
int taken = (int) Math.min(count, pulled.getQuantity());
return count - taken;
}
}
}
