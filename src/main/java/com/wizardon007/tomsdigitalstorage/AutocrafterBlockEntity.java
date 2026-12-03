package com.wizardon007.tomsdigitalstorage;


import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.UUID;

public class AutocrafterBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MODE_KEEP_STOCK = 0;
    public static final int MODE_CONTINUOUS = 1;
    public static final int MODE_REDSTONE = 2;
    public static final int CRAFT_TICKS = 20;
    public static final int STATUS_IDLE = 0;
    public static final int STATUS_OFFLINE = 1;
    public static final int STATUS_STOCK_FULL = 2;
    public static final int STATUS_MISSING_ITEMS = 3;
    public static final int STATUS_NO_REDSTONE = 4;
    public static final int STATUS_STORAGE_FULL = 5;
    public static final int STATUS_CRAFTING = 6;

    private static final int[] STOCK_TARGETS = {1, 8, 16, 64, 256, 1024};

    private int statusCode = STATUS_IDLE;
    private int missingMask = 0;
    private int mode = MODE_KEEP_STOCK;
    private int stockIndex = 3;
    private int progress = 0;
    private ItemStack cachedResult = ItemStack.EMPTY;
    private boolean recipeDirty = true;

    public static final int STATUS_PAUSED = 7;
    private boolean enabled = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void toggleEnabled() {
        this.enabled = !this.enabled;
        if (!this.enabled) {
            this.progress = 0;
        }
        setChanged();
    }

    private final ItemStackHandler pattern = new ItemStackHandler(9) {
        @Override
        protected void onContentsChanged(int slot) {
            recipeDirty = true;
            progress = 0;
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };

    private final ItemStackHandler previewOutput = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> CRAFT_TICKS;
                case 2 -> isOnline() ? 1 : 0;
                case 3 -> mode;
                case 4 -> STOCK_TARGETS[stockIndex];
                case 5 -> statusCode;
                case 6 -> missingMask;
                case 7 -> enabled ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) progress = value;
            if (index == 3) mode = value;
            if (index == 5) statusCode = value;
            if (index == 6) missingMask = value;
            if (index == 7) enabled = (value == 1);
        }

        @Override
        public int getCount() {
            return 8;
        }
    };

    private int computeMissingMask(ServerLevel serverLevel, DiskDriveBlockEntity[] drives, IInventoryAccess[] connectors) {
        int mask = 0;
        var usedItems = new ArrayList<ItemStack>();
        long remainingEmptyBuckets = countInNetwork(drives, connectors, new ItemStack(Items.BUCKET));
        var usedFluids = new ArrayList<FluidStack>();

        for (int slot = 0; slot < 9; slot++) {
            ItemStack p = pattern.getStackInSlot(slot);
            if (p.isEmpty()) continue;

            int alreadyUsed = 0;
            for (ItemStack u : usedItems) {
                if (ItemStack.isSameItemSameComponents(u, p)) {
                    alreadyUsed = u.getCount();
                    break;
                }
            }

            long totalHave = countInNetwork(drives, connectors, p);
            if (totalHave > alreadyUsed) {
                boolean found = false;
                for (ItemStack u : usedItems) {
                    if (ItemStack.isSameItemSameComponents(u, p)) {
                        u.grow(1);
                        found = true;
                        break;
                    }
                }
                if (!found) usedItems.add(p.copyWithCount(1));
                continue;
            }

            FluidStack fluidReq = getBucketFluid(p);
            if (!fluidReq.isEmpty() && remainingEmptyBuckets > 0) {
                int usedMb = 0;
                for (FluidStack uf : usedFluids) {
                    if (FluidStack.isSameFluidSameComponents(uf, fluidReq)) {
                        usedMb = uf.getAmount();
                        break;
                    }
                }
                long haveMb = countFluidInNetwork(serverLevel, drives, fluidReq);
                if (haveMb >= usedMb + 1000L) {
                    remainingEmptyBuckets--;
                    boolean found = false;
                    for (FluidStack uf : usedFluids) {
                        if (FluidStack.isSameFluidSameComponents(uf, fluidReq)) {
                            uf.grow(1000);
                            found = true;
                            break;
                        }
                    }
                    if (!found) usedFluids.add(fluidReq.copyWithAmount(1000));
                    continue;
                }
            }

            mask |= (1 << slot);
        }
        return mask;
    }

    public AutocrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTOCRAFTER.get(), pos, state);
    }

    public ItemStackHandler getPattern() {
        return pattern;
    }

    public ItemStackHandler getPreviewOutput() {
        return previewOutput;
    }

    public ContainerData getContainerData() {
        return data;
    }

    public ItemStack getCachedResult() {
        return cachedResult;
    }

    public int getMode() {
        return mode;
    }

    public int getStockTarget() {
        return STOCK_TARGETS[stockIndex];
    }

    public int getProgress() {
        return progress;
    }
    
    public int getStatusCode() { 
    	return statusCode; 
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    private void setActiveLight(ServerLevel serverLevel, boolean active) {
        BlockState state = getBlockState();
        if (state.hasProperty(AutocrafterBlock.ACTIVE) && state.getValue(AutocrafterBlock.ACTIVE) != active) {
            serverLevel.setBlock(worldPosition, state.setValue(AutocrafterBlock.ACTIVE, active), 3);
        }
    }

    public void cycleMode() {
        this.mode = (this.mode + 1) % 3;
        this.progress = 0;
        setChanged();
    }

    public void cycleStockTarget() {
        this.stockIndex = (this.stockIndex + 1) % STOCK_TARGETS.length;
        setChanged();
    }

    public void clearPattern() {
        for (int i = 0; i < 9; i++) {
            pattern.setStackInSlot(i, ItemStack.EMPTY);
        }
        cachedResult = ItemStack.EMPTY;
        previewOutput.setStackInSlot(0, ItemStack.EMPTY);
        recipeDirty = false;
        progress = 0;
        setChanged();
    }

    public void updateRecipePreview(ServerLevel serverLevel) {
        ItemStack[] grid = new ItemStack[9];
        boolean any = false;
        for (int i = 0; i < 9; i++) {
            ItemStack s = pattern.getStackInSlot(i).copyWithCount(1);
            if (!s.isEmpty()) any = true;
            grid[i] = s;
        }
        if (!any) {
            cachedResult = ItemStack.EMPTY;
            previewOutput.setStackInSlot(0, ItemStack.EMPTY);
            recipeDirty = false;
            return;
        }
        CraftingInput input = CraftingInput.of(3, 3, Arrays.asList(grid));
        var match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
        if (match.isPresent()) {
            cachedResult = match.get().value().assemble(input);
        } else {
            cachedResult = ItemStack.EMPTY;
        }
        previewOutput.setStackInSlot(0, cachedResult.copy());
        recipeDirty = false;
    }

    private FluidStack getBucketFluid(ItemStack stack) {
        if (stack.isEmpty()) return FluidStack.EMPTY;
        if (stack.is(Items.MILK_BUCKET) && NeoForgeMod.MILK.isBound()) {
            return new FluidStack(NeoForgeMod.MILK.get(), 1000);
        }
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            return new FluidStack(bucket.content, 1000);
        }
        return FluidStack.EMPTY;
    }

    public void serverTick(ServerLevel serverLevel) {
        if (recipeDirty) {
            updateRecipePreview(serverLevel);
        }
        if (!isOnline()) {
        	missingMask = 0;
            progress = 0;
            statusCode = STATUS_OFFLINE;
            setActiveLight(serverLevel, false);
            return;
        }
        if (cachedResult.isEmpty()) {
        	missingMask = 0;
            progress = 0;
            statusCode = STATUS_IDLE;
            setActiveLight(serverLevel, false);
            return;
        }
        if (mode == MODE_REDSTONE && !serverLevel.hasNeighborSignal(worldPosition)) {
            progress = 0;
            statusCode = STATUS_NO_REDSTONE;
            setActiveLight(serverLevel, false);
            return;
        }

        DiskDriveBlockEntity[] drives = findConnectedDrives(serverLevel);
        IInventoryAccess[] connectors = findConnectedConnectors(serverLevel);
        this.missingMask = computeMissingMask(serverLevel, drives, connectors);

        if (!enabled) {
            progress = 0;
            statusCode = STATUS_PAUSED;
            setActiveLight(serverLevel, false);
            return;
        }

        if (mode == MODE_KEEP_STOCK) {
            long currentStock = countInNetwork(drives, connectors, cachedResult);
            if (currentStock >= STOCK_TARGETS[stockIndex]) {
                progress = 0;
                statusCode = STATUS_STOCK_FULL;
                setActiveLight(serverLevel, false);
                return;
            }
        }

        var neededList = new ArrayList();
        for (int i = 0; i < 9; i++) {
            ItemStack p = pattern.getStackInSlot(i);
            if (p.isEmpty()) continue;
            boolean merged = false;
            for (Object obj : neededList) {
                ItemStack n = (ItemStack) obj;
                if (ItemStack.isSameItemSameComponents(n, p)) {
                    n.grow(1);
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                neededList.add(p.copyWithCount(1));
            }
        }
        ItemStack[] needed = (ItemStack[]) neededList.toArray(new ItemStack[0]);

        for (ItemStack req : needed) {
            long haveItems = countInNetwork(drives, connectors, req);
            if (haveItems < req.getCount()) {
                FluidStack fluidReq = getBucketFluid(req);
                if (fluidReq.isEmpty()) {
                    progress = 0;
                    statusCode = STATUS_MISSING_ITEMS;
                    setActiveLight(serverLevel, false);
                    return;
                }
                int missingBuckets = (int) (req.getCount() - haveItems);
                long haveMb = countFluidInNetwork(serverLevel, drives, fluidReq);
                long haveEmptyBuckets = countInNetwork(drives, connectors, new ItemStack(Items.BUCKET));
                if (haveMb < missingBuckets * 1000L || haveEmptyBuckets < missingBuckets) {
                    progress = 0;
                    statusCode = STATUS_MISSING_ITEMS;
                    setActiveLight(serverLevel, false);
                    return;
                }
            }
        }

        statusCode = STATUS_CRAFTING;
        progress++;

        progress++;
        setActiveLight(serverLevel, ((progress - 1) / 5) % 2 == 0);
        if (progress < CRAFT_TICKS) {
            return;
        }
        progress = 0;
        setActiveLight(serverLevel, false);

        var extractedList = new ArrayList();
        for (ItemStack req : needed) {
            int got = extractFromNetwork(drives, connectors, req, req.getCount());
            if (got > 0) {
                extractedList.add(req.copyWithCount(got));
            }
            if (got < req.getCount()) {
                int missingBuckets = req.getCount() - got;
                FluidStack fluidReq = getBucketFluid(req);
                if (fluidReq.isEmpty()) {
                for (Object obj : extractedList) {
                insertIntoNetwork(drives, connectors, (ItemStack) obj);
                }
                return;
                }
                int gotBuckets = extractFromNetwork(drives, connectors, new ItemStack(Items.BUCKET), missingBuckets);
                int gotMb = extractFluidFromNetwork(serverLevel, drives, fluidReq, missingBuckets * 1000);
                if (gotBuckets < missingBuckets || gotMb < missingBuckets * 1000) {
                if (gotBuckets > 0) {
                insertIntoNetwork(drives, connectors, new ItemStack(Items.BUCKET, gotBuckets));
                }
                for (Object obj : extractedList) {
                insertIntoNetwork(drives, connectors, (ItemStack) obj);
                }
                return;
                }
                }
                }
                ItemStack[] grid = new ItemStack[9];
                for (int i = 0; i < 9; i++) {
                grid[i] = pattern.getStackInSlot(i).copyWithCount(1);
                }
                CraftingInput input = CraftingInput.of(3, 3, Arrays.asList(grid));
                var match = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
                if (match.isEmpty()) {
                for (Object obj : extractedList) {
                insertIntoNetwork(drives, connectors, (ItemStack) obj);
                }
                return;
                }
                ItemStack crafted = match.get().value().assemble(input);
                ItemStack leftover = insertIntoNetwork(drives, connectors, crafted.copy());
                if (!leftover.isEmpty()) {
                for (Object obj : extractedList) {
                insertIntoNetwork(drives, connectors, (ItemStack) obj);
                }
                return;
                }
                var remainders = match.get().value().getRemainingItems(input);
                for (ItemStack rem : remainders) {
                if (!rem.isEmpty()) {
                insertIntoNetwork(drives, connectors, rem.copy());
                }
                }
                setChanged();
                }
    private BlockPos[] getAllNetworkPositions(ServerLevel serverLevel) {
        var visited = StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition);
        return visited.toArray(new BlockPos[0]);
    }
                private DiskDriveBlockEntity[] findConnectedDrives(ServerLevel serverLevel) {
                var list = new ArrayList();
                for (BlockPos pos : getAllNetworkPositions(serverLevel)) {
                if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
                list.add(drive);
                }
                }
                DiskDriveBlockEntity[] arr = (DiskDriveBlockEntity[]) list.toArray(new DiskDriveBlockEntity[0]);
                Arrays.sort(arr, Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
                return arr;
                }
                private IInventoryAccess[] findConnectedConnectors(ServerLevel serverLevel) {
                    var list = new ArrayList();
                    var seenAccess = Collections.newSetFromMap(new IdentityHashMap());
                    for (BlockPos pos : getAllNetworkPositions(serverLevel)) {
                        if (serverLevel.getBlockEntity(pos) instanceof IInventoryConnector conn) {
                            for (IInventoryAccess access : conn.getConnectedInventories()) {
                                if (seenAccess.add(access)) {
                                    list.add(access);
                                }
                            }
                        }
                    }
                    return (IInventoryAccess[]) list.toArray(new IInventoryAccess[0]);
                }

                private long countInNetwork(DiskDriveBlockEntity[] drives, IInventoryAccess[] connectors, ItemStack target) {
                    long count = 0;
                    var seenHandlers = Collections.newSetFromMap(new IdentityHashMap());

                    for (DiskDriveBlockEntity drive : drives) {
                        var handler = drive.getCombinedResourceHandler();
                        if (!seenHandlers.add(handler)) continue;
                        for (int i = 0; i < handler.size(); i++) {
                            ItemResource res = handler.getResource(i);
                            if (!res.isEmpty() && res.matches(target)) {
                                count += handler.getAmountAsLong(i);
                            }
                        }
                    }
                    for (IInventoryAccess conn : connectors) {
                        if (!seenHandlers.add(conn)) continue;
                        Object raw = conn.getPlatformHandler();
                        if (raw instanceof ResourceHandler rh) {
                            if (!seenHandlers.add(rh)) continue;
                            for (int i = 0; i < rh.size(); i++) {
                                if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty() && res.matches(target)) {
                                    count += rh.getAmountAsLong(i);
                                }
                            }
                        } else if (raw instanceof net.neoforged.neoforge.items.IItemHandler ih) {
                            if (!seenHandlers.add(ih)) continue;
                            for (int i = 0; i < ih.getSlots(); i++) {
                                ItemStack s = ih.getStackInSlot(i);
                                if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) {
                                    count += s.getCount();
                                }
                            }
                        }
                    }
                    return count;
                }
                private int extractFromNetwork(DiskDriveBlockEntity[] drives, IInventoryAccess[] connectors, ItemStack target, int amount) {
                    int remaining = amount;
                    var seenDriveHandlers = Collections.newSetFromMap(new IdentityHashMap());

                    for (DiskDriveBlockEntity drive : drives) {
                        if (remaining <= 0) break;
                        CombinedDiskItemHandler combined = drive.getCombinedHandler();
                        seenDriveHandlers.add(drive.getCombinedResourceHandler());
                        seenDriveHandlers.add(combined);

                        long avail = 0;
                        for (int i = 0; i < combined.getSlots(); i++) {
                            ItemStack s = combined.getStackInSlot(i);
                            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) {
                                avail += combined.getExactCountInSlot(i);
                            }
                        }
                        int toTake = (int) Math.min(remaining, avail);
                        if (toTake > 0) {
                            combined.removeExact(target.copyWithCount(toTake));
                            remaining -= toTake;
                        }
                    }

                    ItemResource res = ItemResource.of(target);
                    for (IInventoryAccess conn : connectors) {
                        if (remaining <= 0) break;
                        Object raw = conn.getPlatformHandler();
                        if (raw instanceof ResourceHandler rh) {
                            if (!seenDriveHandlers.add(rh)) continue;
                            try (var tx = Transaction.openRoot()) {
                                int taken = rh.extract(res, remaining, tx);
                                if (taken > 0) {
                                    tx.commit();
                                    remaining -= taken;
                                }
                            }
                        }
                    }
                    return amount - remaining;
                }

                private ItemStack insertIntoNetwork(DiskDriveBlockEntity[] drives, IInventoryAccess[] connectors, ItemStack stack) {
                    if (stack.isEmpty()) return ItemStack.EMPTY;
                    ItemStack remaining = stack.copy();
                    var seenDriveHandlers = Collections.newSetFromMap(new IdentityHashMap());

                    for (DiskDriveBlockEntity drive : drives) {
                        if (remaining.isEmpty()) break;
                        CombinedDiskItemHandler combined = drive.getCombinedHandler();
                        seenDriveHandlers.add(drive.getCombinedResourceHandler());
                        seenDriveHandlers.add(combined);
                        remaining = combined.insertItem(0, remaining, false);
                    }

                    for (IInventoryAccess conn : connectors) {
                        if (remaining.isEmpty()) break;
                        Object raw = conn.getPlatformHandler();
                        if (raw instanceof ResourceHandler rh) {
                            if (!seenDriveHandlers.add(rh)) continue;
                            try (var tx = Transaction.openRoot()) {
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
                private long countFluidInNetwork(ServerLevel serverLevel, DiskDriveBlockEntity[] drives, FluidStack target) {
                if (target.isEmpty()) return 0;
                long totalMb = 0;
                DiskStorageManager manager = DiskStorageManager.get(serverLevel);
                for (DiskDriveBlockEntity drive : drives) {
                var disks = drive.getDiskInventory();
                for (int i = 0; i < disks.getSlots(); i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                if (entry.matches(target)) {
                totalMb += entry.getAmount();
                }
                }
                }
                }
                for (BlockPos pos : getAllNetworkPositions(serverLevel)) {
                if (serverLevel.getBlockEntity(pos) instanceof FluidConnectorBlockEntity fc) {
                totalMb += fc.countFluidInAttachedTank(serverLevel, target);
                }
                if ((target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get()))
                        && serverLevel.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity unit) {
                    totalMb += unit.getStoredMb();
                }
                }
                return totalMb;
                }
                private int extractFluidFromNetwork(ServerLevel serverLevel, DiskDriveBlockEntity[] drives, FluidStack target, int amountMb) {
                if (target.isEmpty() || amountMb <= 0) return 0;
                int remaining = amountMb;
                DiskStorageManager manager = DiskStorageManager.get(serverLevel);
                for (DiskDriveBlockEntity drive : drives) {
                if (remaining <= 0) break;
                boolean driveChanged = false;
                var disks = drive.getDiskInventory();
                for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                var entries = manager.getOrCreateFluidDisk(uuid);
                for (int j = 0; j < entries.size() && remaining > 0; j++) {
                StoredFluidEntry entry = entries.get(j);
                if (entry.matches(target)) {
                int take = (int) Math.min(remaining, entry.getAmount());
                entry.shrink(take);
                remaining -= take;
                if (entry.getAmount() <= 0) {
                entries.remove(j);
                j--;
                }
                diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                driveChanged = true;
                }
                }
                }
                if (driveChanged) {
                drive.setChanged();
                drive.refreshLedStates();
                }
                }
                if (amountMb - remaining > 0) {
                manager.markUpdated();
                }
                for (BlockPos pos : getAllNetworkPositions(serverLevel)) {
                if (remaining <= 0) break;
                if (serverLevel.getBlockEntity(pos) instanceof FluidConnectorBlockEntity fc) {
                remaining -= fc.extractFluidFromAttachedTank(serverLevel, target, remaining);
                }
                if (remaining > 0 && (target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get()))
                        && serverLevel.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity unit) {
                    var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
                    try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                        int taken = unit.getFluidHandler().extract(0, res, remaining, tx);
                        if (taken > 0) {
                            tx.commit();
                            remaining -= taken;
                        }
                    }
                }
                }
                return amountMb - remaining;
                }
                @Override
                protected void saveAdditional(@NotNull ValueOutput output) {
                super.saveAdditional(output);
                pattern.serialize(output.child("Pattern"));
                output.putBoolean("Enabled", enabled);
                output.putInt("Mode", mode);
                output.putInt("StockIndex", stockIndex);
                }
                @Override
                protected void loadAdditional(@NotNull ValueInput input) {
                super.loadAdditional(input);
                input.child("Pattern").ifPresent(pattern::deserialize);
                enabled = input.getBooleanOr("Enabled", false);
                mode = input.getIntOr("Mode", MODE_KEEP_STOCK);
                stockIndex = Math.max(0, Math.min(STOCK_TARGETS.length - 1, input.getIntOr("StockIndex", 3)));
                recipeDirty = true;
                }
                @Override
                public @NotNull Component getDisplayName() {
                return Component.translatable("block.tomsdigitalstorage.autocrafter");
                }
                @Nullable
                @Override
                public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
                if (level instanceof ServerLevel serverLevel) {
                updateRecipePreview(serverLevel);
                }
                return new AutocrafterMenu(containerId, playerInventory, this);
                }
                }