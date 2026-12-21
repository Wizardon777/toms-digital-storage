package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.menu.StorageTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record FluidNetworkSyncPayload(int action, int fluidId, int button, List<FluidEntryData> fluids) implements CustomPacketPayload {
    public record FluidEntryData(int fluidId, long amountMb) {
        public static final StreamCodec<RegistryFriendlyByteBuf, FluidEntryData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FluidEntryData::fluidId,
            ByteBufCodecs.VAR_LONG, FluidEntryData::amountMb,
            FluidEntryData::new
        );
    }

    public static final Type<FluidNetworkSyncPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_network_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidNetworkSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, FluidNetworkSyncPayload::action,
        ByteBufCodecs.VAR_INT, FluidNetworkSyncPayload::fluidId,
        ByteBufCodecs.VAR_INT, FluidNetworkSyncPayload::button,
        FluidEntryData.STREAM_CODEC.apply(ByteBufCodecs.list()), FluidNetworkSyncPayload::fluids,
        FluidNetworkSyncPayload::new
    );

    public static void requestSync() {
        ClientPacketDistributor.sendToServer(new FluidNetworkSyncPayload(0, 0, 0, List.of()));
    }

    public static void clickFluid(int fluidId, int button) {
        ClientPacketDistributor.sendToServer(new FluidNetworkSyncPayload(1, fluidId, button, List.of()));
    }

    public static void drainInventorySlot(int slotIndex) {
        ClientPacketDistributor.sendToServer(new FluidNetworkSyncPayload(3, slotIndex, 1, List.of()));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(FluidNetworkSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof StorageTerminalMenu menu)) return;
            if (!(player.level() instanceof ServerLevel serverLevel)) return;

            StorageTerminalBlockEntity terminal = getTerminal(menu);
            if (terminal == null || !(terminal.getLevel() instanceof ServerLevel terminalLevel)) return;
            BlockPos terminalPos = terminal.getBlockPos();

            List<DiskDriveBlockEntity> drives = getConnectedDrives(terminalLevel, terminalPos);
            List<FluidConnectorBlockEntity> connectors = getConnectedFluidConnectors(terminalLevel, terminalPos);
            List<XpStorageUnitBlockEntity> xpUnits = getConnectedXpUnits(terminalLevel, terminalPos);
            DiskStorageManager manager = DiskStorageManager.get(terminalLevel);

            if (payload.action == 1) {
                handleBucketInteraction(player, menu, terminalLevel, terminalPos, drives, connectors, xpUnits, manager, payload.fluidId, payload.button);
            } else if (payload.action == 3) {
                handleDrainInventorySlot(player, menu, terminalLevel, drives, connectors, xpUnits, manager, payload.fluidId);
            }

            List<FluidEntryData> snapshot = collectFluids(terminalLevel, drives, connectors, xpUnits, manager);
            player.connection.send(new FluidNetworkSyncPayload(2, 0, 0, snapshot));
        });
    }

    public static void handleClient(FluidNetworkSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (payload.action == 2) {
                TomsTerminalFluidOverlay.updateClientFluids(payload.fluids);
            }
        });
    }

    private static StorageTerminalBlockEntity getTerminal(StorageTerminalMenu menu) {
        try {
            var field = StorageTerminalMenu.class.getDeclaredField("te");
            field.setAccessible(true);
            if (field.get(menu) instanceof StorageTerminalBlockEntity te) return te;
        } catch (ReflectiveOperationException ignored) {}
        return null;
    }

    private static List<DiskDriveBlockEntity> getConnectedDrives(ServerLevel serverLevel, BlockPos origin) {
        List<DiskDriveBlockEntity> drives = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, origin, (lvl, be) -> {
            if (be instanceof DiskDriveBlockEntity drive && drive.isOnline()) drives.add(drive);
        });
        drives.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
        return drives;
    }

    private static List<FluidConnectorBlockEntity> getConnectedFluidConnectors(ServerLevel serverLevel, BlockPos origin) {
        List<FluidConnectorBlockEntity> connectors = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, origin, (lvl, be) -> {
            if (be instanceof FluidConnectorBlockEntity connector && connector.isOnline()) connectors.add(connector);
        });
        return connectors;
    }

    private static List<XpStorageUnitBlockEntity> getConnectedXpUnits(ServerLevel serverLevel, BlockPos origin) {
        List<XpStorageUnitBlockEntity> units = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, origin, (lvl, be) -> {
            if (be instanceof XpStorageUnitBlockEntity unit) units.add(unit);
        });
        return units;
    }

    private static boolean isLiquidXpFluid(FluidStack resource) {
        return !resource.isEmpty()
            && (resource.is(ModFluids.LIQUID_XP_SOURCE.get()) || resource.is(ModFluids.LIQUID_XP_FLOWING.get()));
    }

    private static int insertIntoXpUnits(List<XpStorageUnitBlockEntity> xpUnits, FluidStack resource, int amountMb) {
        if (!isLiquidXpFluid(resource) || amountMb <= 0) return 0;
        int remaining = amountMb;
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
        for (XpStorageUnitBlockEntity unit : xpUnits) {
            if (remaining <= 0) break;
            try (var tx = Transaction.openRoot()) {
                int accepted = unit.getFluidHandler().insert(0, res, remaining, tx);
                if (accepted > 0) {
                    tx.commit();
                    remaining -= accepted;
                }
            }
        }
        return amountMb - remaining;
    }

    private static int extractFromXpUnits(List<XpStorageUnitBlockEntity> xpUnits, FluidStack resource, int amountMb) {
        if (!isLiquidXpFluid(resource) || amountMb <= 0) return 0;
        int remaining = amountMb;
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
        for (XpStorageUnitBlockEntity unit : xpUnits) {
            if (remaining <= 0) break;
            try (var tx = Transaction.openRoot()) {
                int taken = unit.getFluidHandler().extract(0, res, remaining, tx);
                if (taken > 0) {
                    tx.commit();
                    remaining -= taken;
                }
            }
        }
        return amountMb - remaining;
    }

    private static void mergeFluidEntry(List<StoredFluidEntry> merged, StoredFluidEntry entry) {
        if (entry.getAmount() <= 0) return;
        for (StoredFluidEntry ex : merged) {
            if (ex.matches(entry.getTemplate())) {
                ex.grow(entry.getAmount());
                return;
            }
        }
        merged.add(new StoredFluidEntry(entry.getTemplate(), entry.getAmount()));
    }

    private static List<FluidEntryData> collectFluids(ServerLevel serverLevel, List<DiskDriveBlockEntity> drives,
                                                      List<FluidConnectorBlockEntity> connectors, List<XpStorageUnitBlockEntity> xpUnits, DiskStorageManager manager) {
        List<StoredFluidEntry> merged = new ArrayList<>();

        // 1. Collect from Fluid Storage Disks
        for (DiskDriveBlockEntity drive : drives) {
            ModItemStackHandler disks = drive.getDiskInventory();
            for (int i = 0; i < disks.getSlots(); i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                    mergeFluidEntry(merged, entry);
                }
            }
        }

        // 2. Collect from external tanks attached to Fluid Inventory Connectors
        for (FluidConnectorBlockEntity connector : connectors) {
            for (StoredFluidEntry entry : connector.collectTankFluids(serverLevel)) {
                mergeFluidEntry(merged, entry);
            }
        }

        // 3. Collect Liquid XP from XP Storage Units
        for (XpStorageUnitBlockEntity unit : xpUnits) {
            long mb = unit.getStoredMb();
            if (mb > 0L) {
                mergeFluidEntry(merged, new StoredFluidEntry(new FluidStack(ModFluids.LIQUID_XP_SOURCE.get(), 1), mb));
            }
        }

        List<FluidEntryData> out = new ArrayList<>(merged.size());
        for (StoredFluidEntry e : merged) {
            out.add(new FluidEntryData(BuiltInRegistries.FLUID.getId(e.getTemplate().getFluid()), e.getAmount()));
        }
        return out;
    }

    private static int insertIntoNetwork(ServerLevel serverLevel, List<DiskDriveBlockEntity> drives,
                List<FluidConnectorBlockEntity> connectors, List<XpStorageUnitBlockEntity> xpUnits, DiskStorageManager manager,
                FluidStack resource, int amountMb) {
        int remaining = amountMb;
        remaining -= insertIntoXpUnits(xpUnits, resource, remaining);
        if (remaining > 0) {
            remaining -= insertIntoDrives(drives, manager, resource, remaining);
        }
        if (remaining > 0) {
            for (FluidConnectorBlockEntity connector : connectors) {
                if (remaining <= 0) break;
                remaining -= connector.insertIntoTanks(serverLevel, resource, remaining);
            }
        }
        return amountMb - remaining;
    }

    private static int extractFromNetwork(ServerLevel serverLevel, List<DiskDriveBlockEntity> drives,
                List<FluidConnectorBlockEntity> connectors, List<XpStorageUnitBlockEntity> xpUnits, DiskStorageManager manager,
                FluidStack resource, int amountMb) {
        int remaining = amountMb;
        remaining -= extractFromXpUnits(xpUnits, resource, remaining);
        if (remaining > 0) {
            remaining -= extractFromDrives(drives, manager, resource, remaining);
        }
        if (remaining > 0) {
            for (FluidConnectorBlockEntity connector : connectors) {
                if (remaining <= 0) break;
                remaining -= connector.extractFromTanks(serverLevel, resource, remaining);
            }
        }
        return amountMb - remaining;
    }

    private static FluidStack getBucketFluid(ItemStack stack) {
    		if (stack.is(Items.MILK_BUCKET) && NeoForgeMod.MILK.isBound()) {
    		return new FluidStack(NeoForgeMod.MILK.get(), 1000);
    		}
    		if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
    		return new FluidStack(bucket.content, 1000);
    		}
    		return FluidStack.EMPTY;
    		}
    		private static void handleDrainInventorySlot(ServerPlayer player, StorageTerminalMenu menu, ServerLevel serverLevel,
    		List<DiskDriveBlockEntity> drives, List<FluidConnectorBlockEntity> connectors,
    		List<XpStorageUnitBlockEntity> xpUnits, DiskStorageManager manager, int slotIndex) {
    		if (slotIndex < 0 || slotIndex >= menu.slots.size()) return;
    		var slot = menu.slots.get(slotIndex);
    		ItemStack stack = slot.getItem();
    		if (stack.isEmpty()) return;
    		FluidStack toInsert = getBucketFluid(stack);
    		if (toInsert.isEmpty()) {
    if (!(stack.getItem() instanceof BucketItem)) {
        var invAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forHandlerIndex(
            net.neoforged.neoforge.transfer.item.VanillaContainerWrapper.of(slot.container), slot.getContainerSlot());
        var fh = invAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
        if (fh != null) {
            boolean changed = false;
            for (int i = 0; i < fh.size(); i++) {
                var res = fh.getResource(i);
                long amt = fh.getAmountAsLong(i);
                if (res.isEmpty() || amt <= 0L) continue;
                int want = (int) Math.min(Integer.MAX_VALUE, amt);
                int sim;
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) { sim = fh.extract(i, res, want, tx); }
                if (sim > 0) {
                    int put = insertIntoNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(res.getFluid(), sim), sim);
                    if (put > 0) {
                        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                            int got = fh.extract(i, res, put, tx);
                            if (got > 0) { tx.commit(); changed = true; }
                            if (got < put) extractFromNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(res.getFluid(), put - got), put - got);
                        }
                    }
                }
            }
            if (changed) { slot.setChanged(); menu.broadcastChanges(); }
        }
    }
    return;
}
    		int inserted = insertIntoNetwork(serverLevel, drives, connectors, xpUnits, manager, toInsert, 1000);
    		if (inserted == 1000) {
    		if (stack.getCount() == 1) {
    		slot.set(new ItemStack(Items.BUCKET));
    		} else {
    		stack.shrink(1);
    		if (!player.getInventory().add(new ItemStack(Items.BUCKET))) {
    		player.drop(new ItemStack(Items.BUCKET), false);
    		}
    		}
    		slot.setChanged();
    		menu.broadcastChanges();
    		}
    		}
    		private static void handleBucketInteraction(ServerPlayer player, StorageTerminalMenu menu, ServerLevel serverLevel,
    		BlockPos terminalPos, List<DiskDriveBlockEntity> drives,
    		List<FluidConnectorBlockEntity> connectors,
    		List<XpStorageUnitBlockEntity> xpUnits, DiskStorageManager manager, int clickedFluidId, int button) {
    		ItemStack carried = menu.getCarried();
    		// 1. Holding a filled bucket -> drain 1000 mB into disks or connected tanks
    		FluidStack toInsert = getBucketFluid(carried);
    		if (!toInsert.isEmpty()) {
    		int inserted = insertIntoNetwork(serverLevel, drives, connectors, xpUnits, manager, toInsert, 1000);
    		if (inserted == 1000) {
    		if (carried.getCount() == 1) {
    		menu.setCarried(new ItemStack(Items.BUCKET));
    		} else {
    		carried.shrink(1);
    		if (!player.getInventory().add(new ItemStack(Items.BUCKET))) {
    		player.drop(new ItemStack(Items.BUCKET), false);
    		}
    		}
    		menu.broadcastChanges();
    		}
    		return;
    		}
    		// 1b. Holding a Mekanism Fluid Tank or other NeoForge fluid container item
if (!carried.isEmpty() && !(carried.getItem() instanceof BucketItem) && !carried.is(Items.MILK_BUCKET)) {
    var carriedAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(carried);
    var fh = carriedAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
    if (fh != null) {
        boolean didFill = false;
        if (button == 1 && clickedFluidId > 0) {
            Fluid target = BuiltInRegistries.FLUID.byId(clickedFluidId);
            if (target != Fluids.EMPTY) {
                boolean canAccept = false;
                for (int i = 0; i < fh.size(); i++) {
                    var r = fh.getResource(i);
                    if (r.isEmpty() || r.getFluid().isSame(target)) { canAccept = true; break; }
                }
                if (canAccept) {
                    int pulled = extractFromNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(target, 1000), 1000);
                    if (pulled > 0) {
                        int accepted = 0;
                        var fRes = net.neoforged.neoforge.transfer.fluid.FluidResource.of(target);
                        for (int i = 0; i < fh.size() && accepted < pulled; i++) {
                            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                                int step = fh.insert(i, fRes, pulled - accepted, tx);
                                if (step > 0) { tx.commit(); accepted += step; }
                            }
                        }
                        if (accepted < pulled) insertIntoNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(target, pulled - accepted), pulled - accepted);
                        if (accepted > 0) { menu.setCarried(carried); menu.broadcastChanges(); didFill = true; }
                    }
                }
            }
        }
        if (!didFill) {
            boolean changed = false;
            int maxDrain = button == 1 ? 1000 : Integer.MAX_VALUE;
            for (int i = 0; i < fh.size() && maxDrain > 0; i++) {
                var r = fh.getResource(i);
                long amt = fh.getAmountAsLong(i);
                if (r.isEmpty() || amt <= 0L) continue;
                int want = (int) Math.min(maxDrain, amt);
                int sim;
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) { sim = fh.extract(i, r, want, tx); }
                if (sim > 0) {
                    int put = insertIntoNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(r.getFluid(), sim), sim);
                    if (put > 0) {
                        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                            int got = fh.extract(i, r, put, tx);
                            if (got > 0) { tx.commit(); changed = true; maxDrain -= got; }
                            if (got < put) extractFromNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(r.getFluid(), put - got), put - got);
                        }
                    }
                }
            }
            if (changed) { menu.setCarried(carried); menu.broadcastChanges(); }
        }
        return;
    }
}
// 2. Holding an empty bucket
    		if (carried.is(Items.BUCKET)) {
    		if (clickedFluidId > 0) {
    		Fluid target = BuiltInRegistries.FLUID.byId(clickedFluidId);
    		if (target != Fluids.EMPTY) {
    		ItemStack filledBucket = new ItemStack(target.getBucket());
    		if (!filledBucket.isEmpty()) {
    		int extracted = extractFromNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(target, 1000), 1000);
    		if (extracted == 1000) {
    		if (carried.getCount() == 1) {
    		menu.setCarried(filledBucket);
    		} else {
    		carried.shrink(1);
    		if (!player.getInventory().add(filledBucket)) {
    		player.drop(filledBucket, false);
    		}
    		}
    		menu.broadcastChanges();
    		}
    		}
    		}
    		} else if (button == 0) {
    		if (insertEmptyBucketIntoNetwork(serverLevel, terminalPos, drives)) {
    		carried.shrink(1);
    		if (carried.isEmpty()) {
    		menu.setCarried(ItemStack.EMPTY);
    		}
    		menu.broadcastChanges();
    		}
    		}
    		return;
    		}
    		// 3. Right-clicking a fluid with an EMPTY hand -> pull 1 empty Bucket & fill from disks or tanks
    		if (carried.isEmpty() && button == 1 && clickedFluidId > 0) {
    		Fluid target = BuiltInRegistries.FLUID.byId(clickedFluidId);
    		if (target != Fluids.EMPTY) {
    		ItemStack filledBucket = new ItemStack(target.getBucket());
    		if (!filledBucket.isEmpty() && extractEmptyBucketFromNetwork(serverLevel, terminalPos, drives)) {
    		int extracted = extractFromNetwork(serverLevel, drives, connectors, xpUnits, manager, new FluidStack(target, 1000), 1000);
    		if (extracted == 1000) {
    		menu.setCarried(filledBucket);
    		menu.broadcastChanges();
    		} else {
    		if (!player.getInventory().add(new ItemStack(Items.BUCKET))) {
    		player.drop(new ItemStack(Items.BUCKET), false);
    		}
    		}
    		}
    		}
    		}
    		}
    		private static boolean extractEmptyBucketFromNetwork(ServerLevel serverLevel, BlockPos terminalPos, List<DiskDriveBlockEntity> drives) {
    		for (DiskDriveBlockEntity drive : drives) {
    		var handler = drive.getCombinedResourceHandler();
    		try (var tx = Transaction.openRoot()) {
    		int pulled = handler.extract(ItemResource.of(Items.BUCKET), 1, tx);
    		if (pulled == 1) {
    		tx.commit();
    		return true;
    		}
    		}
    		}
    		boolean[] pulledBucket = {false};
                StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, terminalPos, (lvl, be) -> {
                    if (!pulledBucket[0] && be instanceof IInventoryConnector connector) {
                        var handler = connector.getMergedHandler();
                        if (handler != null && !handler.pullMatchingStack(new ItemStack(Items.BUCKET), 1L).isEmpty()) pulledBucket[0] = true;
                    }
                });
                if (pulledBucket[0]) return true;
    		return false;
    		}
    		private static boolean insertEmptyBucketIntoNetwork(ServerLevel serverLevel, BlockPos terminalPos, List<DiskDriveBlockEntity> drives) {
    		for (DiskDriveBlockEntity drive : drives) {
    		var handler = drive.getCombinedResourceHandler();
    		try (var tx = Transaction.openRoot()) {
    		int inserted = handler.insert(ItemResource.of(Items.BUCKET), 1, tx);
    		if (inserted == 1) {
    		tx.commit();
    		return true;
    		}
    		}
    		}
    		boolean[] pushedBucket = {false};
                StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, terminalPos, (lvl, be) -> {
                    if (!pushedBucket[0] && be instanceof IInventoryConnector connector) {
                        var handler = connector.getMergedHandler();
                        if (handler != null && handler.pushStack(new ItemStack(Items.BUCKET)).isEmpty()) pushedBucket[0] = true;
                    }
                });
                if (pushedBucket[0]) return true;
    		return false;
    		}
    		private static int insertIntoDrives(List<DiskDriveBlockEntity> drives, DiskStorageManager manager, FluidStack resource, int amountMb) {
    		int remaining = amountMb;
    		for (DiskDriveBlockEntity drive : drives) {
    		if (remaining <= 0) break;
    		boolean changed = false;
    		ModItemStackHandler disks = drive.getDiskInventory();
    		for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
    		ItemStack diskStack = disks.getStackInSlot(i);
    		if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
    		UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
    		if (uuid == null) continue;
    		long free = diskItem.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
    		if (free <= 0) continue;
    		for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
    		if (entry.matches(resource)) {
    		int step = (int) Math.min(remaining, free);
    		entry.grow(step);
    		remaining -= step;
    		diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
    		changed = true;
    		break;
    		}
    		}
    		}
    		for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
    		ItemStack diskStack = disks.getStackInSlot(i);
    		if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
    		UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
    		if (uuid == null) continue;
    		long free = diskItem.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
    		if (free <= 0) continue;
    		int step = (int) Math.min(remaining, free);
    		manager.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource, step));
    		remaining -= step;
    		diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
    		changed = true;
    		}
    		if (changed) {
    		drive.setChanged();
    		drive.refreshLedStates();
    		}
    		}
    		int inserted = amountMb - remaining;
    		if (inserted > 0) manager.markUpdated();
    		return inserted;
    		}
    		private static int extractFromDrives(List<DiskDriveBlockEntity> drives, DiskStorageManager manager, FluidStack resource, int amountMb) {
    		int remaining = amountMb;
    		for (DiskDriveBlockEntity drive : drives) {
    		if (remaining <= 0) break;
    		boolean changed = false;
    		ModItemStackHandler disks = drive.getDiskInventory();
    		for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
    		ItemStack diskStack = disks.getStackInSlot(i);
    		if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
    		UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
    		if (uuid == null) continue;
    		List<StoredFluidEntry> entries = manager.getOrCreateFluidDisk(uuid);
    		for (int j = 0; j < entries.size() && remaining > 0; j++) {
    		StoredFluidEntry entry = entries.get(j);
    		if (entry.matches(resource)) {
    		int take = (int) Math.min(remaining, entry.getAmount());
    		entry.shrink(take);
    		remaining -= take;
    		if (entry.getAmount() <= 0) {
    		entries.remove(j);
    		j--;
    		}
    		diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
    		changed = true;
    		}
    		}
    		}
    		if (changed) {
    		drive.setChanged();
    		drive.refreshLedStates();
    		}
    		}
    		int extracted = amountMb - remaining;
    		if (extracted > 0) manager.markUpdated();
    		return extracted;
    		}
    		}