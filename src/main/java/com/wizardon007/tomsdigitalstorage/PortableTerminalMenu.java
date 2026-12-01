package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public class PortableTerminalMenu extends AbstractContainerMenu {
    private final Player player;
    private final int terminalSlotIndex;
    private final SimpleContainer diskContainer = new SimpleContainer(1);
    private final SimpleContainer upgradeContainer = new SimpleContainer(1);
    private final SimpleContainer gridContainer = new SimpleContainer(45);
    private final int[] slotCounts = new int[45];

    private int scrollRow = 0;

    public PortableTerminalMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readInt());
    }

    public PortableTerminalMenu(int containerId, Inventory playerInv, int terminalSlotIndex) {
        super(ModMenus.PORTABLE_TERMINAL.get(), containerId);
        this.player = playerInv.player;
        this.terminalSlotIndex = terminalSlotIndex;

        ItemStack terminal = getTerminalStack();
        ItemContainerContents contents = terminal.getOrDefault(ModDataComponents.HELD_DISK.get(), ItemContainerContents.EMPTY);
        ItemStack initialDisk = contents.getSlots() > 0 ? contents.getStackInSlot(0).copy() : ItemStack.EMPTY;
        this.diskContainer.setItem(0, initialDisk);

        ItemContainerContents upgradeContents = terminal.getOrDefault(ModDataComponents.HELD_UPGRADE.get(), ItemContainerContents.EMPTY);
        ItemStack initialUpgrade = upgradeContents.getSlots() > 0 ? upgradeContents.getStackInSlot(0).copy() : ItemStack.EMPTY;
        this.upgradeContainer.setItem(0, initialUpgrade);

        // Slot 0: Disk Slot on the left panel (x=8, y=18)
        this.addSlot(new Slot(diskContainer, 0, 8, 18) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof StorageDiskItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                onDiskChanged();
            }
        });

        // Slot 1: Auto-Pickup Upgrade Slot on the left panel (x=8, y=40)
        this.addSlot(new Slot(upgradeContainer, 0, 8, 40) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof AutoPickupUpgradeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                onUpgradeChanged();
            }
        });

        // Slots 2..46: 5x9 Virtual Storage Grid (x=30..191, y=18..107)
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 9; col++) {
                int gridIdx = row * 9 + col;
                this.addSlot(new Slot(gridContainer, gridIdx, 30 + col * 18, 18 + row * 18) {
                    @Override
                    public boolean mayPlace(@NotNull ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(@NotNull Player p) {
                        return false;
                    }
                });
            }
        }

        // Slots 47..82: Player Inventory & Hotbar (x=30, y=122 & y=180)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int invIdx = col + row * 9 + 9;
                this.addSlot(new LockedTerminalSlot(playerInv, invIdx, 30 + col * 18, 122 + row * 18, terminalSlotIndex));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new LockedTerminalSlot(playerInv, col, 30 + col * 18, 180, terminalSlotIndex));
        }

        // Sync full 32-bit item counts (low 16 bits + high 16 bits) for all 45 grid slots
        for (int i = 0; i < 45; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return slotCounts[idx] & 0xFFFF;
                }

                @Override
                public void set(int value) {
                    slotCounts[idx] = (slotCounts[idx] & 0xFFFF0000) | (value & 0xFFFF);
                }
            });
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return (slotCounts[idx] >>> 16) & 0xFFFF;
                }

                @Override
                public void set(int value) {
                    slotCounts[idx] = (slotCounts[idx] & 0x0000FFFF) | ((value & 0xFFFF) << 16);
                }
            });
        }

        refreshGrid();
    }

    public int getSlotCount(int gridIndex) {
        if (gridIndex < 0 || gridIndex >= 45) return 0;
        return slotCounts[gridIndex];
    }

    private ItemStack getTerminalStack() {
        if (terminalSlotIndex == -1 && ModList.get().isLoaded("curios")) {
            return CuriosCompat.getEquippedTerminal(player);
        }
        if (terminalSlotIndex == 40) return player.getOffhandItem();
        if (terminalSlotIndex < 0 || terminalSlotIndex >= player.getInventory().getContainerSize()) return ItemStack.EMPTY;
        return player.getInventory().getItem(terminalSlotIndex);
    }

    private void onDiskChanged() {
        ItemStack disk = diskContainer.getItem(0);
        if (!disk.isEmpty() && disk.getItem() instanceof StorageDiskItem diskItem && player.level() instanceof ServerLevel serverLevel) {
            if (!disk.has(ModDataComponents.DISK_UUID.get())) {
                UUID newId = UUID.randomUUID();
                disk.set(ModDataComponents.DISK_UUID.get(), newId);
                disk.set(ModDataComponents.DISK_STATS.get(), new DiskStats(0, diskItem.getCapacity()));
                DiskStorageManager.get(serverLevel).getOrCreateDisk(newId);
            }
        }
        ItemStack terminal = getTerminalStack();
        if (terminal.getItem() instanceof PortableTerminalItem) {
            if (disk.isEmpty()) {
                terminal.remove(ModDataComponents.HELD_DISK.get());
            } else {
                terminal.set(ModDataComponents.HELD_DISK.get(), ItemContainerContents.fromItems(List.of(disk.copy())));
            }
        }
        refreshGrid();
        if (!player.level().isClientSide()) {
            sendAllDataToRemote();
        }
    }

    private void onUpgradeChanged() {
        ItemStack upgrade = upgradeContainer.getItem(0);
        ItemStack terminal = getTerminalStack();
        if (terminal.getItem() instanceof PortableTerminalItem) {
            if (upgrade.isEmpty()) {
                terminal.remove(ModDataComponents.HELD_UPGRADE.get());
            } else {
                terminal.set(ModDataComponents.HELD_UPGRADE.get(), ItemContainerContents.fromItems(List.of(upgrade.copy())));
            }
        }
        if (!player.level().isClientSide()) {
            sendAllDataToRemote();
        }
    }

    public void adjustScroll(int delta) {
        if (!(player.level() instanceof ServerLevel serverLevel)) return;
        ItemStack disk = diskContainer.getItem(0);
        UUID uuid = disk.isEmpty() ? null : disk.get(ModDataComponents.DISK_UUID.get());
        int totalEntries = uuid == null ? 0 : DiskStorageManager.get(serverLevel).getOrCreateDisk(uuid).size();
        int maxRows = Math.max(0, (int) Math.ceil(totalEntries / 9.0) - 5);
        this.scrollRow = Math.max(0, Math.min(maxRows, this.scrollRow + delta));
        refreshGrid();
        sendAllDataToRemote();
    }

    public void refreshGrid() {
        for (int i = 0; i < 45; i++) {
            gridContainer.setItem(i, ItemStack.EMPTY);
            slotCounts[i] = 0;
        }

        if (!(player.level() instanceof ServerLevel serverLevel)) return;
        ItemStack disk = diskContainer.getItem(0);
        if (disk.isEmpty()) return;

        UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
        if (uuid == null) return;

        List<StoredEntry> entries = DiskStorageManager.get(serverLevel).getOrCreateDisk(uuid);
        int maxScroll = Math.max(0, (int) Math.ceil(entries.size() / 9.0) - 5);
        if (scrollRow > maxScroll) scrollRow = maxScroll;

        int startIdx = scrollRow * 9;
        for (int i = 0; i < 45; i++) {
            int realIndex = startIdx + i;
            if (realIndex < entries.size()) {
                StoredEntry entry = entries.get(realIndex);
                gridContainer.setItem(i, entry.getTemplate().copyWithCount(1));
                slotCounts[i] = (int) Math.min(Integer.MAX_VALUE, entry.getCount());
            }
        }
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput input, @NotNull Player p) {
        // Slots 2..46 are the 45 virtual storage grid slots
        if (slotId >= 2 && slotId <= 46) {
            if (!(p.level() instanceof ServerLevel serverLevel)) return;
            ItemStack disk = diskContainer.getItem(0);
            if (disk.isEmpty() || !(disk.getItem() instanceof StorageDiskItem diskItem)) return;

            UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
            if (uuid == null) return;
            ItemStack carried = getCarried();
            if (!carried.isEmpty()) {
            int leftover = insertIntoDisk(serverLevel, disk, diskItem, uuid, carried);
            setCarried(leftover <= 0 ? ItemStack.EMPTY : carried.copyWithCount(leftover));
            onDiskChanged();
            return;
            }
            DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            List<StoredEntry> entries = manager.getOrCreateDisk(uuid);
            int realIndex = scrollRow * 9 + (slotId - 2);
            if (realIndex < 0 || realIndex >= entries.size()) return;
            StoredEntry entry = entries.get(realIndex);
            int maxStack = entry.getTemplate().getMaxStackSize();
            int want = (button == 1) ? Math.max(1, (int) Math.min(maxStack, entry.getCount()) / 2) : maxStack;
            int take = (int) Math.min(want, entry.getCount());
            if (take <= 0) return;
            ItemStack extracted = entry.getTemplate().copyWithCount(take);
            entry.shrink(take);
            if (entry.getCount() <= 0) {
            entries.remove(realIndex);
            }
            syncDisk(manager, disk, diskItem, uuid);
            if (input == ContainerInput.QUICK_MOVE) {
            if (!p.getInventory().add(extracted)) {
            p.drop(extracted, false);
            }
            } else {
            setCarried(extracted);
            }
            onDiskChanged();
            return;
            }
            super.clicked(slotId, button, input, p);
            if (!p.level().isClientSide()) {
            sendAllDataToRemote();
            }
            }
            @Override
            public @NotNull ItemStack quickMoveStack(@NotNull Player p, int index) {
            // Slot 0: Disk Slot -> Player Inventory (47..83)
            if (index == 0) {
            Slot diskSlot = this.slots.get(0);
            ItemStack stack = diskSlot.getItem();
            if (stack.isEmpty()) return ItemStack.EMPTY;
            ItemStack copy = stack.copy();
            if (!this.moveItemStackTo(stack, 47, 83, true)) return ItemStack.EMPTY;
            diskSlot.setChanged();
            return copy;
            }
            // Slot 1: Upgrade Slot -> Player Inventory (47..83)
            if (index == 1) {
            Slot upgradeSlot = this.slots.get(1);
            ItemStack stack = upgradeSlot.getItem();
            if (stack.isEmpty()) return ItemStack.EMPTY;
            ItemStack copy = stack.copy();
            if (!this.moveItemStackTo(stack, 47, 83, true)) return ItemStack.EMPTY;
            upgradeSlot.setChanged();
            return copy;
            }
            // Slots 47..82: Player Inventory / Hotbar
            if (index >= 47 && index < 83) {
            Slot playerSlot = this.slots.get(index);
            ItemStack stack = playerSlot.getItem();
            if (stack.isEmpty()) return ItemStack.EMPTY;
            // Shift-click a Storage Disk into Slot 0
            if (diskContainer.getItem(0).isEmpty() && stack.getItem() instanceof StorageDiskItem) {
            ItemStack copy = stack.copy();
            if (!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            return copy;
            }
            // Shift-click an Auto-Pickup Upgrade into Slot 1
            if (upgradeContainer.getItem(0).isEmpty() && stack.getItem() instanceof AutoPickupUpgradeItem) {
            ItemStack copy = stack.copy();
            if (!this.moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
            return copy;
            }
            // Otherwise insert regular items into the equipped disk
            if (p.level() instanceof ServerLevel serverLevel) {
            ItemStack disk = diskContainer.getItem(0);
            if (!disk.isEmpty() && disk.getItem() instanceof StorageDiskItem diskItem) {
            UUID uuid = disk.get(ModDataComponents.DISK_UUID.get());
            if (uuid != null) {
            int leftover = insertIntoDisk(serverLevel, disk, diskItem, uuid, stack);
            if (leftover < stack.getCount()) {
            playerSlot.set(leftover <= 0 ? ItemStack.EMPTY : stack.copyWithCount(leftover));
            onDiskChanged();
            }
            }
            }
            }
            }
            return ItemStack.EMPTY;
            }
            private int insertIntoDisk(ServerLevel serverLevel, ItemStack disk, StorageDiskItem diskItem, UUID uuid, ItemStack stack) {
            if (stack.getItem() instanceof StorageDiskItem || stack.getItem() instanceof AutoPickupUpgradeItem) {
            return stack.getCount();
            }
            DiskFilter filter = disk.get(ModDataComponents.DISK_FILTER.get());
            if (filter != null && !filter.allows(stack)) return stack.getCount();
            DiskStorageManager manager = DiskStorageManager.get(serverLevel);
            int weight = StoredEntry.getWeightFor(stack);
            long freeUnits = diskItem.getCapacity() - manager.getTotalStored(uuid);
            long maxFit = freeUnits / weight;
            if (maxFit <= 0) {
            if (filter != null && filter.shouldVoidOverflow(stack)) return 0;
            return stack.getCount();
            }
            int toInsert = (int) Math.min(stack.getCount(), maxFit);
            List<StoredEntry> entries = manager.getOrCreateDisk(uuid);
            boolean merged = false;
            for (StoredEntry entry : entries) {
            if (entry.matches(stack)) {
            entry.grow(toInsert);
            merged = true;
            break;
            }
            }
            if (!merged) {
            entries.add(new StoredEntry(stack, toInsert));
            }
            syncDisk(manager, disk, diskItem, uuid);
            int leftover = stack.getCount() - toInsert;
            if (leftover > 0 && filter != null && filter.shouldVoidOverflow(stack)) {
            return 0;
            }
            return leftover;
            }
            private void syncDisk(DiskStorageManager manager, ItemStack disk, StorageDiskItem diskItem, UUID uuid) {
            manager.markUpdated();
            int clamped = (int) Math.min(Integer.MAX_VALUE, manager.getTotalStored(uuid));
            disk.set(ModDataComponents.DISK_STATS.get(), new DiskStats(clamped, diskItem.getCapacity()));
            }
            @Override
            public boolean clickMenuButton(@NotNull Player p, int id) {
            if (id == 0) { adjustScroll(-1); return true; }
            if (id == 1) { adjustScroll(1); return true; }
            return false;
            }
            @Override
            public boolean stillValid(@NotNull Player p) {
            if (p.level().isClientSide()) return true;
            return getTerminalStack().getItem() instanceof PortableTerminalItem;
            }
            private static class LockedTerminalSlot extends Slot {
            private final boolean locked;
            public LockedTerminalSlot(Container container, int slot, int x, int y, int lockedIndex) {
            super(container, slot, x, y);
            this.locked = (slot == lockedIndex);
            }
            @Override
            public boolean mayPickup(@NotNull Player p) {
            return !locked;
            }
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
            return !locked;
            }
            }
            }