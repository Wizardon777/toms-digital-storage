package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.*;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.*;
import java.util.*;

public class ProcessingHopperBlockEntity extends BlockEntity {
    private int cooldown = 0;

    public ProcessingHopperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PROCESSING_HOPPER.get(), pos, state);
    }

    public boolean isOnline() { return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition); }

    public int getTotalExpectedJobItems() {
        if (!(level instanceof ServerLevel sl) || !isOnline()) return 0;
        int total = 0;
        for (ProcessorBlockEntity proc : getConnectedProcessors(sl)) total += proc.getTotalExpectedItemCount();
        return total;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void serverTick() {
        if (!(level instanceof ServerLevel sl) || ++cooldown < 5) return;
        cooldown = 0;
        if (!isOnline()) return;

        List<ProcessorBlockEntity> processors = getConnectedProcessors(sl);
        if (processors.isEmpty()) return;
        int totalNeeded = 0;
        for (ProcessorBlockEntity p : processors) totalNeeded += p.getTotalExpectedItemCount();
        if (totalNeeded <= 0) return;

        Direction facing = getBlockState().getValue(ProcessingHopperBlock.FACING);
        BlockPos front = worldPosition.relative(facing), back = worldPosition.relative(facing.getOpposite());
        List<DiskDriveBlockEntity> drives = getConnectedDrives(sl);
        List<IInventoryAccess> connectors = getConnectedConnectors(sl);
        DiskStorageManager mgr = DiskStorageManager.get(sl);

        // 1. Items
        ResourceHandler itemTarget = !isNetworkBlock(sl, front) ? sl.getCapability(Capabilities.Item.BLOCK, front, facing.getOpposite()) : null;
        if (itemTarget == null && !isNetworkBlock(sl, back)) itemTarget = sl.getCapability(Capabilities.Item.BLOCK, back, facing);
        if (itemTarget != null && (!drives.isEmpty() || !connectors.isEmpty())) {
            int budget = 64;
            for (int slot = 0; slot < itemTarget.size() && budget > 0; slot++) {
                if (!(itemTarget.getResource(slot) instanceof ItemResource res) || res.isEmpty()) continue;
                ItemStack sample = res.toStack(1);
                int needed = 0;
                for (ProcessorBlockEntity p : processors) needed += p.getExpectedItemNeed(sample);
                if (needed <= 0) continue;
                int toPull = (int) Math.min(budget, Math.min(needed, Math.min(itemTarget.getAmountAsLong(slot), sample.getMaxStackSize())));
                if (toPull <= 0) continue;
                try (var tx = Transaction.openRoot()) {
                    int extracted = itemTarget.extract(slot, res, toPull, tx);
                    if (extracted > 0 && insertItemsIntoNetwork(drives, connectors, res.toStack(extracted), tx).isEmpty()) {
                        tx.commit(); budget -= extracted;
                    }
                }
            }
        }

        // 2. Fluids
        ResourceHandler<FluidResource> fluidTarget = !isNetworkBlock(sl, front) ? sl.getCapability(Capabilities.Fluid.BLOCK, front, facing.getOpposite()) : null;
        if (fluidTarget == null && !isNetworkBlock(sl, back)) fluidTarget = sl.getCapability(Capabilities.Fluid.BLOCK, back, facing);
        if (fluidTarget != null) {
            List<XpStorageUnitBlockEntity> xpUnits = getConnectedXpUnits(sl);
            int budgetMb = 8000;
            for (int slot = 0; slot < fluidTarget.size() && budgetMb > 0; slot++) {
                FluidResource res = fluidTarget.getResource(slot);
                if (res.isEmpty()) continue;
                FluidStack sample = res.toStack(1);
                int neededMb = 0;
                for (ProcessorBlockEntity p : processors) neededMb += p.getExpectedFluidNeed(sample);
                if (neededMb <= 0) continue;
                int toPull = (int) Math.min(budgetMb, Math.min(neededMb, fluidTarget.getAmountAsLong(slot)));
                if (toPull <= 0) continue;
                try (var tx = Transaction.openRoot()) {
                    int extracted = fluidTarget.extract(slot, res, toPull, tx);
                    if (extracted > 0 && insertFluidIntoNetwork(xpUnits, drives, mgr, res.toStack(extracted), extracted, tx) == extracted) {
                        tx.commit(); budgetMb -= extracted;
                    }
                }
            }
        }

        // 3. Mekanism Chemicals
        if (ModList.get().isLoaded("mekanism")) {
            if (!isNetworkBlock(sl, front)) {
                com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.pullExpectedChemicals(sl, worldPosition, front, facing.getOpposite(), processors, drives, mgr, 8000L);
            }
            if (!isNetworkBlock(sl, back)) {
                com.wizardon007.tomsdigitalstorage.mekanism.MekanismChemicalHelper.pullExpectedChemicals(sl, worldPosition, back, facing, processors, drives, mgr, 8000L);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ItemStack insertItemsIntoNetwork(List<DiskDriveBlockEntity> drives, List<IInventoryAccess> conns, ItemStack stack, TransactionContext parentTx) {
        ItemStack rem = stack.copy();
        var seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DiskDriveBlockEntity d : drives) {
            if (rem.isEmpty()) break;
            CombinedDiskItemHandler c = d.getCombinedHandler();
            seen.add(d.getCombinedResourceHandler()); seen.add(c);
            rem = c.insertItem(0, rem, false);
        }
        for (IInventoryAccess conn : conns) {
            if (rem.isEmpty()) break;
            if (conn.getPlatformHandler() instanceof ResourceHandler rh && seen.add(rh)) {
                try (var tx = Transaction.open(parentTx)) {
                    int ins = rh.insert(ItemResource.of(rem), rem.getCount(), tx);
                    if (ins > 0) { tx.commit(); rem.shrink(ins); }
                }
            }
        }
        return rem;
    }

    private int insertFluidIntoNetwork(List<XpStorageUnitBlockEntity> xpUnits, List<DiskDriveBlockEntity> drives, DiskStorageManager mgr, FluidStack resource, int amountMb, TransactionContext tx) {
        int rem = amountMb;
        if (!resource.isEmpty() && (resource.is(ModFluids.LIQUID_XP_SOURCE.get()) || resource.is(ModFluids.LIQUID_XP_FLOWING.get()))) {
            FluidResource xpRes = FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
            for (XpStorageUnitBlockEntity unit : xpUnits) {
                if (rem <= 0) break;
                int acc = unit.getFluidHandler().insert(0, xpRes, rem, tx);
                if (acc > 0) rem -= acc;
            }
        }
        for (DiskDriveBlockEntity drive : drives) {
            if (rem <= 0) break;
            boolean changed = false;
            ModItemStackHandler disks = drive.getDiskInventory();
            for (int i = 0; i < disks.getSlots() && rem > 0; i++) {
                ItemStack ds = disks.getStackInSlot(i);
                if (!(ds.getItem() instanceof FluidStorageDiskItem di)) continue;
                UUID uuid = ds.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                long free = di.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : di.getCapacityMb() - mgr.getTotalStoredMb(uuid);
                if (free <= 0) continue;
                boolean merged = false;
                for (StoredFluidEntry e : mgr.getOrCreateFluidDisk(uuid)) {
                    if (e.matches(resource)) { int step = (int) Math.min(rem, free); e.grow(step); rem -= step; merged = true; break; }
                }
                if (!merged && rem > 0) {
                    int step = (int) Math.min(rem, free);
                    mgr.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource, step));
                    rem -= step;
                }
                ds.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(mgr.getTotalStoredMb(uuid), di.getCapacityMb()));
                changed = true;
            }
            if (changed) { drive.setChanged(); drive.refreshLedStates(); }
        }
        if (amountMb - rem > 0) mgr.markUpdated();
        return amountMb - rem;
    }

    private static boolean isNetworkBlock(ServerLevel lvl, BlockPos pos) {
        BlockState s = lvl.getBlockState(pos);
        return s.getBlock() instanceof IInventoryCable || s.getBlock() instanceof InventoryConnectorBlock
            || s.getBlock() instanceof AbstractStorageTerminalBlock
            || lvl.getBlockEntity(pos) instanceof IInventoryConnector || lvl.getBlockEntity(pos) instanceof DiskDriveBlockEntity
            || lvl.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity;
    }

    private List<ProcessorBlockEntity> getConnectedProcessors(ServerLevel sl) {
        List<ProcessorBlockEntity> list = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(sl, worldPosition, (l, be) -> { if (be instanceof ProcessorBlockEntity p && !p.isRemoved()) list.add(p); });
return list;
}
private List getConnectedDrives(ServerLevel sl) {
List list = new ArrayList<>();
StorageNetworkHelper.forEachConnectedBlockEntity(sl, worldPosition, (l, be) -> { if (be instanceof DiskDriveBlockEntity d && d.isOnline()) list.add(d); });
list.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
return list;
}
private List getConnectedXpUnits(ServerLevel sl) {
List list = new ArrayList<>();
StorageNetworkHelper.forEachConnectedBlockEntity(sl, worldPosition, (l, be) -> { if (be instanceof XpStorageUnitBlockEntity u) list.add(u); });
return list;
}
private List getConnectedConnectors(ServerLevel sl) {
List list = new ArrayList<>();
var seen = Collections.newSetFromMap(new IdentityHashMap<IInventoryAccess, Boolean>());
StorageNetworkHelper.forEachConnectedBlockEntity(sl, worldPosition, (l, be) -> {
if (be instanceof IInventoryConnector conn) for (IInventoryAccess a : conn.getConnectedInventories()) if (seen.add(a)) list.add(a);
});
return list;
}
}
