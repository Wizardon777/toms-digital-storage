package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.AbstractStorageTerminalBlock;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.block.InventoryConnectorBlock;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;

public class AdvancedHopperBlockEntity extends BlockEntity implements MenuProvider {
    private int cooldown = 0;
    private boolean exportMode = false; // false = Import (Inventory -> Network), true = Export (Network -> Inventory)
    private boolean blacklistMode = false; // false = Whitelist, true = Blacklist

    private final SimpleContainer filterContainer = new SimpleContainer(9) {
        @Override
        public void setChanged() {
            super.setChanged();
            AdvancedHopperBlockEntity.this.setChanged();
        }
    };

    private final SimpleContainer upgradeContainer = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof OverclockUpgradeItem;
        }

        @Override
        public int getMaxStackSize() {
            return 4;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AdvancedHopperBlockEntity.this.setChanged();
        }
    };

    public AdvancedHopperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ADVANCED_HOPPER.get(), pos, state);
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    public boolean isExportMode() {
        return exportMode;
    }

    public void toggleMode() {
        this.exportMode = !this.exportMode;
        this.setChanged();
    }

    public boolean isBlacklistMode() {
        return blacklistMode;
    }

    public void toggleBlacklistMode() {
        this.blacklistMode = !this.blacklistMode;
        this.setChanged();
    }

    public SimpleContainer getFilterContainer() {
        return filterContainer;
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }

    public int getOverclockCount() {
        ItemStack stack = upgradeContainer.getItem(0);
        return stack.getItem() instanceof OverclockUpgradeItem ? Math.min(4, stack.getCount()) : 0;
    }

    public int getIntervalTicks() {
        return switch (getOverclockCount()) {
            case 1 -> 8;
            case 2 -> 6;
            case 3 -> 4;
            case 4 -> 2;
            default -> 10;
        };
    }

    public int getItemsPerCycle() {
        return switch (getOverclockCount()) {
            case 1 -> 16;
            case 2 -> 32;
            case 3 -> 64;
            case 4 -> 64;
            default -> 8;
        };
    }

    public int getActiveFilterCount() {
        int count = 0;
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            if (!filterContainer.getItem(i).isEmpty()) count++;
        }
        return count;
    }

    private boolean matchesFilter(ItemStack stack) {
        if (stack.isEmpty()) return false;
        boolean hasAny = false;
        boolean matched = false;
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            ItemStack f = filterContainer.getItem(i);
            if (!f.isEmpty()) {
                hasAny = true;
                if (ItemStack.isSameItem(f, stack)) {
                    matched = true;
                    break;
                }
            }
        }
        if (blacklistMode) {
            return !matched;
        }
        if (!hasAny) {
            return !exportMode;
        }
        return matched;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (++cooldown < getIntervalTicks()) return;
        cooldown = 0;

        if (!isOnline()) return;

        Direction facing = getBlockState().getValue(AdvancedHopperBlock.FACING);
        BlockPos frontPos = worldPosition.relative(facing);
        BlockPos backPos = worldPosition.relative(facing.getOpposite());
        ResourceHandler targetHandler = null;
        if (!isNetworkBlock(serverLevel, frontPos)) {
            targetHandler = serverLevel.getCapability(Capabilities.Item.BLOCK, frontPos, facing.getOpposite());
        }
        if (targetHandler == null && !isNetworkBlock(serverLevel, backPos)) {
            targetHandler = serverLevel.getCapability(Capabilities.Item.BLOCK, backPos, facing);
        }
        if (targetHandler == null) return;

        List<DiskDriveBlockEntity> drives = getConnectedDrives(serverLevel);
        List<IInventoryAccess> connectors = getConnectedConnectors(serverLevel);
        if (drives.isEmpty() && connectors.isEmpty()) return;

        int budget = getItemsPerCycle();

        if (!exportMode) {
            // IMPORT MODE: Target Inventory -> Storage Network
            for (int slot = 0; slot < targetHandler.size() && budget > 0; slot++) {
                Object rawRes = targetHandler.getResource(slot);
                if (!(rawRes instanceof ItemResource res) || res.isEmpty()) continue;
                ItemStack sample = res.toStack(1);
                if (!matchesFilter(sample)) continue;

                long avail = targetHandler.getAmountAsLong(slot);
                int toPull = (int) Math.min(budget, Math.min(avail, sample.getMaxStackSize()));
                if (toPull <= 0) continue;

                try (var tx = Transaction.openRoot()) {
                    int extracted = targetHandler.extract(slot, res, toPull, tx);
                    if (extracted > 0) {
                        ItemStack toStore = res.toStack(extracted);
                        ItemStack leftover = insertIntoNetwork(drives, connectors, toStore, tx);
                        int stored = extracted - leftover.getCount();
                        if (stored == extracted) {
                            tx.commit();
                            budget -= stored;
                        }
                    }
                }
                if (budget > 0 && targetHandler.getAmountAsLong(slot) > 0) {
                    try (var tx = Transaction.openRoot()) {
                        int extracted = targetHandler.extract(slot, res, 1, tx);
                        if (extracted > 0) {
                            ItemStack leftover = insertIntoNetwork(drives, connectors, res.toStack(extracted), tx);
                            if (leftover.isEmpty()) {
                                tx.commit();
                                budget -= extracted;
                            }
                        }
                    }
                }
            }
        } else {
            // EXPORT MODE: Storage Network -> Target Inventory
            if (!blacklistMode && getActiveFilterCount() == 0) return;

            if (!blacklistMode) {
                for (int i = 0; i < filterContainer.getContainerSize() && budget > 0; i++) {
                    ItemStack f = filterContainer.getItem(i);
                    if (f.isEmpty()) continue;
                    int toMove = Math.min(budget, f.getMaxStackSize());
                    int extracted = extractFromNetwork(drives, connectors, f, toMove, false);
                    if (extracted > 0) {
                        ItemStack stack = f.copyWithCount(extracted);
                        int inserted = 0;
                        try (var tx = Transaction.openRoot()) {
                            inserted = targetHandler.insert(ItemResource.of(stack), stack.getCount(), tx);
                            if (inserted > 0) {
                                tx.commit();
                            }
                        }
                        if (inserted < extracted) {
                            insertIntoNetwork(drives, connectors, f.copyWithCount(extracted - inserted));
                        }
                        budget -= inserted;
                    }
                }
            } else {
                List<ItemStack> candidates = collectSampleNetworkItems(drives, connectors);
                for (ItemStack cand : candidates) {
                    if (budget <= 0) break;
                    if (!matchesFilter(cand)) continue;
                    int toMove = Math.min(budget, cand.getMaxStackSize());
                    int extracted = extractFromNetwork(drives, connectors, cand, toMove, false);
                    if (extracted > 0) {
                        int inserted = 0;
                        try (var tx = Transaction.openRoot()) {
                            inserted = targetHandler.insert(ItemResource.of(cand), extracted, tx);
                            if (inserted > 0) {
                                tx.commit();
}
}
if (inserted < extracted) {
insertIntoNetwork(drives, connectors, cand.copyWithCount(extracted - inserted));
}
budget -= inserted;
}
}
}
}
}
    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<ItemStack> collectSampleNetworkItems(List<DiskDriveBlockEntity> drives, List<IInventoryAccess> connectors) {
        List<ItemStack> list = new ArrayList<>();
        var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity drive : drives) {
            var handler = drive.getCombinedResourceHandler();
            if (!seenHandlers.add(handler)) continue;
            for (int i = 0; i < handler.size(); i++) {
                ItemResource res = handler.getResource(i);
                if (!res.isEmpty() && handler.getAmountAsLong(i) > 0) {
                    list.add(res.toStack(1));
                    if (list.size() >= 27) return list;
                }
            }
        }
        for (IInventoryAccess conn : connectors) {
            if (!seenHandlers.add(conn)) continue;
            Object raw = conn.getPlatformHandler();
            if (raw instanceof ResourceHandler rh) {
                if (!seenHandlers.add(rh)) continue;
                for (int i = 0; i < rh.size(); i++) {
                    if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty() && rh.getAmountAsLong(i) > 0) {
                        list.add(res.toStack(1));
                        if (list.size() >= 27) return list;
                    }
                }
            }
        }
        return list;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private int extractFromNetwork(List<DiskDriveBlockEntity> drives, List<IInventoryAccess> connectors, ItemStack target, int amount, boolean matchComponents) {
        int remaining = amount;
        var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity drive : drives) {
            if (remaining <= 0) break;
            CombinedDiskItemHandler combined = drive.getCombinedHandler();
            seenHandlers.add(drive.getCombinedResourceHandler());
            seenHandlers.add(combined);
            for (int i = 0; i < combined.getSlots() && remaining > 0; i++) {
                ItemStack s = combined.getStackInSlot(i);
                if (!s.isEmpty() && (matchComponents ? ItemStack.isSameItemSameComponents(s, target) : ItemStack.isSameItem(s, target))) {
                    long avail = combined.getExactCountInSlot(i);
                    int toTake = (int) Math.min(remaining, avail);
                    if (toTake > 0) {
                        combined.removeExact(s.copyWithCount(toTake));
                        remaining -= toTake;
                    }
                }
            }
        }
        for (IInventoryAccess conn : connectors) {
            if (remaining <= 0) break;
            Object raw = conn.getPlatformHandler();
            if (raw instanceof ResourceHandler rh) {
                if (!seenHandlers.add(rh)) continue;
                for (int i = 0; i < rh.size() && remaining > 0; i++) {
                    if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty()) {
                        ItemStack sample = res.toStack(1);
                        if (matchComponents ? ItemStack.isSameItemSameComponents(sample, target) : ItemStack.isSameItem(sample, target)) {
                            try (var tx = Transaction.openRoot()) {
                                int taken = rh.extract(res, remaining, tx);
                                if (taken > 0) {
                                    tx.commit();
                                    remaining -= taken;
                                }
                            }
                        }
                    }
                }
            }
        }
        return amount - remaining;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ItemStack insertIntoNetwork(List<DiskDriveBlockEntity> drives, List<IInventoryAccess> connectors, ItemStack stack) {
        return insertIntoNetwork(drives, connectors, stack, null);
    }

    private ItemStack insertIntoNetwork(List<DiskDriveBlockEntity> drives, List<IInventoryAccess> connectors, ItemStack stack, net.neoforged.neoforge.transfer.transaction.TransactionContext parentTx) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack remaining = stack.copy();
        var seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity drive : drives) {
            if (remaining.isEmpty()) break;
            CombinedDiskItemHandler combined = drive.getCombinedHandler();
            seenHandlers.add(drive.getCombinedResourceHandler());
            seenHandlers.add(combined);
            remaining = combined.insertItem(0, remaining, false);
        }
        for (IInventoryAccess conn : connectors) {
            if (remaining.isEmpty()) break;
            Object raw = conn.getPlatformHandler();
            if (raw instanceof ResourceHandler rh) {
                if (!seenHandlers.add(rh)) continue;
                try (var tx = Transaction.open(parentTx)) {
                    int inserted = rh.insert(ItemResource.of(remaining), remaining.getCount(), tx);
                    if (inserted > 0) {
                        tx.commit();
                        remaining.shrink(inserted);
                    }
                }
            }
        }
        return remaining;
    }

    private static boolean isNetworkBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof IInventoryCable
            || state.getBlock() instanceof InventoryConnectorBlock
            || state.getBlock() instanceof AbstractStorageTerminalBlock
            || level.getBlockEntity(pos) instanceof IInventoryConnector
            || level.getBlockEntity(pos) instanceof DiskDriveBlockEntity;
    }

    private List<DiskDriveBlockEntity> getConnectedDrives(ServerLevel serverLevel) {
        List<DiskDriveBlockEntity> list = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, worldPosition, (lvl, be) -> {
            if (be instanceof DiskDriveBlockEntity drive && drive.isOnline()) list.add(drive);
        });
        list.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
        return list;
    }

    private List<IInventoryAccess> getConnectedConnectors(ServerLevel serverLevel) {
        List<IInventoryAccess> list = new ArrayList<>();
        var seenAccess = Collections.newSetFromMap(new IdentityHashMap<IInventoryAccess, Boolean>());
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, worldPosition, (lvl, be) -> {
            if (be instanceof IInventoryConnector conn) {
                for (IInventoryAccess access : conn.getConnectedInventories()) {
                    if (seenAccess.add(access)) list.add(access);
                }
            }
        });
        return list;
    }
@Override
protected void saveAdditional(@NotNull ValueOutput output) {
super.saveAdditional(output);
output.putBoolean("ExportMode", exportMode);
output.putBoolean("BlacklistMode", blacklistMode);
for (int i = 0; i < filterContainer.getContainerSize(); i++) {
ItemStack s = filterContainer.getItem(i);
if (!s.isEmpty()) {
output.store("Filter_" + i, ItemStack.CODEC, s);
}
}
ItemStack upg = upgradeContainer.getItem(0);
if (!upg.isEmpty()) {
output.store("Upgrade", ItemStack.CODEC, upg);
}
}
@Override
protected void loadAdditional(@NotNull ValueInput input) {
super.loadAdditional(input);
this.exportMode = input.getBooleanOr("ExportMode", false);
this.blacklistMode = input.getBooleanOr("BlacklistMode", false);
for (int i = 0; i < filterContainer.getContainerSize(); i++) {
final int idx = i;
filterContainer.setItem(idx, input.read("Filter_" + idx, ItemStack.CODEC).orElse(ItemStack.EMPTY));
}
upgradeContainer.setItem(0, input.read("Upgrade", ItemStack.CODEC).orElse(ItemStack.EMPTY));
}
@Override
public @NotNull Component getDisplayName() {
return Component.translatable("block.tomsdigitalstorage.advanced_inventory_hopper");
}
@Nullable
@Override
public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
return new AdvancedHopperMenu(containerId, playerInventory, this);
}
}
