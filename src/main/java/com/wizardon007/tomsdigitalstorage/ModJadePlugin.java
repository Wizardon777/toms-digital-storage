package com.wizardon007.tomsdigitalstorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public class ModJadePlugin implements IWailaPlugin {
    public static final Identifier WIRELESS_CONNECTOR_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "wireless_connector");
    public static final Identifier DISK_DRIVE_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_drive");
    public static final Identifier DISK_MANAGER_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_manager");
    public static final Identifier STOCK_KEEPER_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "stock_keeper");
    public static final Identifier PROCESSOR_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "processor");
    public static final Identifier ITEM_SIGN_UID =
    	Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "item_sign");
    public static final Identifier PROCESSING_HOPPER_UID = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "processing_hopper");
    public static final Identifier CHUNK_LOADER_UID =
     Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "chunk_loader");
    public static final Identifier FLUID_SIGN_UID = 
    	Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_sign");
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(DiskDriveDataProvider.INSTANCE, DiskDriveBlockEntity.class);
        registration.registerBlockDataProvider(DiskManagerDataProvider.INSTANCE, DiskManagerBlockEntity.class);
        registration.registerBlockDataProvider(StockKeeperDataProvider.INSTANCE, StockKeeperBlockEntity.class);
        registration.registerBlockDataProvider(ProcessorDataProvider.INSTANCE, ProcessorBlockEntity.class);
        registration.registerBlockDataProvider(WirelessConnectorDataProvider.INSTANCE, WirelessConnectorBlockEntity.class);
        registration.registerBlockDataProvider(ChunkLoaderDataProvider.INSTANCE, ChunkLoaderBlockEntity.class);
        registration.registerBlockDataProvider(ProcessingHopperDataProvider.INSTANCE, ProcessingHopperBlockEntity.class);
        registration.registerBlockDataProvider(ItemSignDataProvider.INSTANCE, ItemSignBlockEntity.class);
        registration.registerBlockDataProvider(FluidSignDataProvider.INSTANCE, FluidSignBlockEntity.class);
        if (net.neoforged.fml.ModList.get().isLoaded("replication")) {
            com.wizardon007.tomsdigitalstorage.replication.ReplicationJadeCompat.registerCommon(registration);
        }
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(DiskDriveComponentProvider.INSTANCE, DiskDriveBlock.class);
        registration.registerBlockComponent(DiskManagerComponentProvider.INSTANCE, DiskManagerBlock.class);
        registration.registerBlockComponent(StockKeeperComponentProvider.INSTANCE, StockKeeperBlock.class);
        registration.registerBlockComponent(ProcessorComponentProvider.INSTANCE, ProcessorBlock.class);
        registration.registerBlockComponent(WirelessConnectorComponentProvider.INSTANCE, WirelessConnectorBlock.class);
        registration.registerBlockComponent(ChunkLoaderComponentProvider.INSTANCE, ChunkLoaderBlock.class);
        registration.registerBlockComponent(ProcessingHopperComponentProvider.INSTANCE, ProcessingHopperBlock.class);
        registration.registerBlockComponent(ItemSignComponentProvider.INSTANCE, ItemSignBlock.class);
        registration.registerBlockComponent(FluidSignComponentProvider.INSTANCE, FluidSignBlock.class);
        if (net.neoforged.fml.ModList.get().isLoaded("replication")) {
            com.wizardon007.tomsdigitalstorage.replication.ReplicationJadeCompat.registerClient(registration);
        }
    }

    // --- Server Data Providers ---

    public enum DiskDriveDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof DiskDriveBlockEntity drive) {
                ModItemStackHandler inv = drive.getDiskInventory();
                int diskCount = 0;
                long stored = 0;
                long capacity = 0;
                boolean hasCreative = false;

                for (int i = 0; i < inv.getSlots(); i++) {
                    ItemStack stack = inv.getStackInSlot(i);
                    if (!stack.isEmpty() && stack.getItem() instanceof StorageDiskItem diskItem) {
                        diskCount++;
                        DiskStats stats = stack.getOrDefault(
                            ModDataComponents.DISK_STATS.get(),
                            new DiskStats(0, diskItem.getCapacity())
                        );
                        stored += stats.storedCount();
                        if (stats.capacity() == Integer.MAX_VALUE) {
                            hasCreative = true;
                        } else {
                            capacity += stats.capacity();
                        }
                    }
                }

                data.putInt("DiskCount", diskCount);
                data.putLong("Stored", stored);
                data.putLong("Capacity", capacity);
                data.putBoolean("HasCreative", hasCreative);
                data.putString("Priority", drive.getPriority().name());
            }
        }

        @Override
        public Identifier getUid() {
            return DISK_DRIVE_UID;
        }
    }

    public enum DiskManagerDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof DiskManagerBlockEntity manager) {
                ModItemStackHandler inv = manager.getInventory();
                ItemStack src = inv.getStackInSlot(0);
                ItemStack dst = inv.getStackInSlot(1);

                data.putBoolean("HasSrc", !src.isEmpty());
                data.putBoolean("HasDst", !dst.isEmpty());

                if (!src.isEmpty() && src.getItem() instanceof StorageDiskItem srcItem) {
                    DiskStats stats = src.getOrDefault(
                        ModDataComponents.DISK_STATS.get(),
                        new DiskStats(0, srcItem.getCapacity())
                    );
                    data.putInt("SrcRemaining", stats.storedCount());
                }
            }
        }

        @Override
        public Identifier getUid() {
            return DISK_MANAGER_UID;
        }
    }

    public enum StockKeeperDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof StockKeeperBlockEntity keeper) {
                data.putBoolean("Online", keeper.isOnline());
                int activeSlots = 0;
                int processingSlots = 0;
                int missingSlots = 0;
                for (int i = 0; i < StockKeeperBlockEntity.SLOT_COUNT; i++) {
                    StockKeeperBlockEntity.StockEntry e = keeper.getEntry(i);
                    if (!e.isEmpty() && e.enabled) {
                        activeSlots++;
                        if (e.status == StockKeeperBlockEntity.STATUS_PROCESSING) processingSlots++;
                        else if (e.status == StockKeeperBlockEntity.STATUS_MISSING_ITEMS) missingSlots++;
                    }
                }
                data.putInt("ActiveSlots", activeSlots);
                data.putInt("ProcessingSlots", processingSlots);
                data.putInt("MissingSlots", missingSlots);
            }
        }

        @Override
        public Identifier getUid() {
            return STOCK_KEEPER_UID;
        }
    }

    public enum WirelessConnectorDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof WirelessConnectorBlockEntity wc) {
                data.putBoolean("Linked", wc.isLinked());
                var pos = wc.getTargetPos();
                if (pos != null) {
                    data.putInt("TargetX", pos.getX());
                    data.putInt("TargetY", pos.getY());
                    data.putInt("TargetZ", pos.getZ());
                    data.putBoolean("Linked", wc.isLinked());
                    data.putBoolean("InRange", wc.isInRange());
                    data.putInt("Distance", wc.getDistanceBlocks());
                    data.putInt("MaxRange", wc.getMaxRange());
                }
            }
        }

        @Override
        public Identifier getUid() {
            return WIRELESS_CONNECTOR_UID;
        }
    }

    // --- Client Component Providers ---

    public enum DiskDriveComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("DiskCount")) return;

            int diskCount = data.getInt("DiskCount").orElse(0);
            long stored = data.getLong("Stored").orElse(0L);
            long capacity = data.getLong("Capacity").orElse(0L);
            boolean hasCreative = data.getBoolean("HasCreative").orElse(false);
            String priority = data.getString("Priority").orElse("NORMAL");

            tooltip.add(Component.translatable("tooltip.tomsdigitalstorage.jade.disks", diskCount, 8));

            if (hasCreative) {
                tooltip.add(Component.translatable(
                    "tooltip.tomsdigitalstorage.stored",
                    String.format("%,d", stored),
                    "∞"
                ));
            } else if (capacity > 0) {
                int percent = (int) Math.min(100, (stored * 100) / capacity);
                tooltip.add(Component.translatable(
                    "tooltip.tomsdigitalstorage.jade.stored",
                    String.format("%,d", stored),
                    String.format("%,d", capacity),
                    percent
                ));
            }
            boolean linked = data.getBoolean("Linked").orElse(false);
            boolean inRange = data.getBoolean("InRange").orElse(true);
            int dist = data.getInt("Distance").orElse(-1);
            int maxRange = data.getInt("MaxRange").orElse(0);
            if (linked) {
                int x = data.getInt("TargetX").orElse(0);
                int y = data.getInt("TargetY").orElse(0);
                int z = data.getInt("TargetZ").orElse(0);
                tooltip.add(Component.literal("Linked: " + x + ", " + y + ", " + z));
                if (dist >= 0 && maxRange > 0) {
                    tooltip.add(Component.literal("Range: " + dist + " / " + maxRange + "m"));
                }
                tooltip.add(Component.literal("Status: Online"));
            } else if (!inRange && maxRange > 0) {
                tooltip.add(Component.literal(dist >= 0 ? "Status: Out of Range (" + dist + " / " + maxRange + "m)" : "Status: Wrong Dimension"));
            } else {
                tooltip.add(Component.literal("Status: Unlinked"));
            }

            tooltip.add(Component.literal("Priority: " + formatPriority(priority)));
        }

        private static String formatPriority(String raw) {
            if (raw.isEmpty()) return "Normal";
            return raw.substring(0, 1).toUpperCase() + raw.substring(1).toLowerCase();
        }

        @Override
        public Identifier getUid() {
            return DISK_DRIVE_UID;
        }
    }

    public enum DiskManagerComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            boolean hasSrc = data.getBoolean("HasSrc").orElse(false);
            boolean hasDst = data.getBoolean("HasDst").orElse(false);

            if (!hasSrc && !hasDst) {
                tooltip.add(Component.literal("Idle (No Disks)"));
                return;
            }

            int remaining = data.getInt("SrcRemaining").orElse(0);
            if (hasSrc && hasDst && remaining > 0) {
                tooltip.add(Component.literal("Transferring: " + String.format("%,d", remaining) + " items left"));
            } else if (hasSrc && remaining == 0) {
                tooltip.add(Component.literal("Input Disk Empty"));
            } else {
                tooltip.add(Component.literal("Ready"));
            }
        }

        @Override
        public Identifier getUid() {
            return DISK_MANAGER_UID;
        }
    }

    public enum StockKeeperComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("Online")) return;
            boolean online = data.getBoolean("Online").orElse(false);
            int active = data.getInt("ActiveSlots").orElse(0);
            int proc = data.getInt("ProcessingSlots").orElse(0);
            int missing = data.getInt("MissingSlots").orElse(0);
            tooltip.add(Component.literal(online ? "Status: Online" : "Status: Offline"));
            tooltip.add(Component.literal("Active Rules: " + active + " / 9"));
            if (proc > 0) tooltip.add(Component.literal("Processing: " + proc));
            if (missing > 0) tooltip.add(Component.literal("Missing Items: " + missing));
        }

        @Override
        public Identifier getUid() {
            return STOCK_KEEPER_UID;
        }
    }

    public enum WirelessConnectorComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            boolean linked = data.getBoolean("Linked").orElse(false);
            boolean inRange = data.getBoolean("InRange").orElse(true);
            boolean interdim = data.getBoolean("Interdimensional").orElse(false);
            int dist = data.getInt("Distance").orElse(-1);
            int maxRange = data.getInt("MaxRange").orElse(0);

            if (linked) {
                int x = data.getInt("TargetX").orElse(0);
                int y = data.getInt("TargetY").orElse(0);
                int z = data.getInt("TargetZ").orElse(0);
                tooltip.add(Component.literal("Linked: " + x + ", " + y + ", " + z));
                if (interdim) {
                    tooltip.add(Component.literal("Range: Interdimensional"));
                } else if (dist >= 0 && maxRange > 0) {
                    tooltip.add(Component.literal("Range: " + dist + " / " + maxRange + "m"));
                }
                tooltip.add(Component.literal("Status: Online"));
            } else if (!inRange && maxRange > 0) {
                tooltip.add(Component.literal(dist >= 0 ? "Status: Out of Range (" + dist + " / " + maxRange + "m)" : "Status: Wrong Dimension"));
            } else {
                tooltip.add(Component.literal("Status: Unlinked"));
            }
        }

        @Override
        public Identifier getUid() {
            return WIRELESS_CONNECTOR_UID;
        }
    }

    public enum ItemSignDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ItemSignBlockEntity sign) {
                data.putBoolean("Online", sign.isOnline());
                data.putLong("Stock", sign.getStockCount());
                ItemStack item = sign.getDisplayItem();
                if (!item.isEmpty()) {
                    data.putString("ItemName", item.getHoverName().getString());
                }
            }
        }

        @Override
        public Identifier getUid() {
            return ITEM_SIGN_UID;
        }
    }
    public enum ItemSignComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            boolean online = data.getBoolean("Online").orElse(false);
            long stock = data.getLong("Stock").orElse(0L);
            String itemName = data.getString("ItemName").orElse("");

            if (itemName.isEmpty()) {
                tooltip.add(Component.literal("Item: None (Right-Click with Item)"));
            } else {
                tooltip.add(Component.literal("Item: " + itemName));
                tooltip.add(Component.literal("Stock: " + String.format("%,d", stock)));
            }
            tooltip.add(Component.literal(online ? "Status: Online" : "Status: Offline"));
        }

        @Override
        public Identifier getUid() {
            return ITEM_SIGN_UID;
        }
    }

    public enum FluidSignDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof FluidSignBlockEntity sign) {
                data.putBoolean("Online", sign.isOnline());
                data.putLong("FluidMb", sign.getFluidAmountMb());
                var fluid = sign.getDisplayFluid();
                if (fluid != null && fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                    data.putString("FluidName", fluid.getFluidType().getDescription().getString());
                }
            }
        }

        @Override
        public Identifier getUid() {
            return FLUID_SIGN_UID;
        }
    }

    public enum FluidSignComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            boolean online = data.getBoolean("Online").orElse(false);
            long fluidMb = data.getLong("FluidMb").orElse(0L);
            String fluidName = data.getString("FluidName").orElse("");

            if (fluidName.isEmpty()) {
                tooltip.add(Component.literal("Fluid: None (Right-Click with Bucket)"));
            } else {
                tooltip.add(Component.literal("Fluid: " + fluidName));
                tooltip.add(Component.literal("Stored: " + String.format("%,d", fluidMb) + " mB"));
            }
            tooltip.add(Component.literal(online ? "Status: Online" : "Status: Offline"));
        }

        @Override
        public Identifier getUid() {
            return FLUID_SIGN_UID;
        }
    }

    public enum ProcessorDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ProcessorBlockEntity proc) {
                data.putBoolean("Online", proc.isOnline());
                data.putBoolean("Enabled", proc.isEnabled());
                data.putBoolean("WaitOutput", proc.isWaitForMachineOutput());
                data.putInt("CardCount", proc.getEncodedCards().size());
                data.putInt("OverclockCount", proc.getOverclockCount());
                data.putInt("CraftTicks", proc.getCraftTicks());
                data.putInt("StatusCode", proc.getContainerData().get(5));
                data.putInt("QueuedBatches", proc.getQueuedBatchCount());
                var snaps = proc.getActiveJobSnapshots();
                if (!snaps.isEmpty()) {
                    var first = snaps.get(0);
                    data.putString("JobName", first.output().getHoverName().getString());
                    data.putInt("JobCount", first.output().getCount());
                }
            }
        }

        @Override
        public Identifier getUid() {
            return PROCESSOR_UID;
        }
    }

    public enum ProcessorComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("StatusCode")) return;

            boolean online = data.getBoolean("Online").orElse(false);
            boolean enabled = data.getBoolean("Enabled").orElse(false);
            boolean waitOut = data.getBoolean("WaitOutput").orElse(false);
            int cardCount = data.getInt("CardCount").orElse(0);
            int oc = data.getInt("OverclockCount").orElse(0);
            int craftTicks = data.getInt("CraftTicks").orElse(20);
            int statusCode = data.getInt("StatusCode").orElse(ProcessorBlockEntity.STATUS_IDLE);
            int queued = data.getInt("QueuedBatches").orElse(0);
            String jobName = data.getString("JobName").orElse("");
            int jobCount = data.getInt("JobCount").orElse(1);

            String speedPart = oc > 0 ? " (" + craftTicks + "t, " + oc + "x Overclock)" : " (" + craftTicks + "t)";
            tooltip.add(Component.literal("Cards: " + cardCount + " / 8" + speedPart));

            if (!jobName.isEmpty()) {
                String prefix = jobCount > 1 ? jobCount + "x " : "";
                String queueSuffix = queued > 1 ? " (" + queued + " batches)" : "";
                tooltip.add(Component.literal("Active: " + prefix + jobName + queueSuffix));
            }

            String statusText;
            if (!online || statusCode == ProcessorBlockEntity.STATUS_OFFLINE) {
                statusText = "Offline";
            } else if (!enabled || statusCode == ProcessorBlockEntity.STATUS_PAUSED) {
                statusText = "Paused";
            } else {
                statusText = switch (statusCode) {
                    case ProcessorBlockEntity.STATUS_NO_CARDS -> "No Cards";
                    case ProcessorBlockEntity.STATUS_MISSING_ITEMS -> "Missing Items";
                    case ProcessorBlockEntity.STATUS_NO_MACHINE -> "Waiting for Machine";
                    case ProcessorBlockEntity.STATUS_STORAGE_FULL -> "Storage Full";
                    case ProcessorBlockEntity.STATUS_CRAFTING -> "Processing...";
                    default -> "Ready";
                };
            }
            tooltip.add(Component.literal("Status: " + statusText));
            tooltip.add(Component.literal("Wait Output: " + (waitOut ? "ON" : "OFF")));
        }

        @Override
        public Identifier getUid() {
            return PROCESSOR_UID;
        }
    }

    public enum ChunkLoaderDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ChunkLoaderBlockEntity cl) {
                data.putBoolean("Forcing", cl.isForcingChunk());
                data.putBoolean("Connected", cl.isNetworkConnected());
                data.putBoolean("Beacon", cl.hasBeaconPower());
            }
        }

        @Override
        public Identifier getUid() {
            return CHUNK_LOADER_UID;
        }
    }

    public enum ChunkLoaderComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            boolean forcing = data.getBoolean("Forcing").orElse(false);
            boolean connected = data.getBoolean("Connected").orElse(false);
            boolean beacon = data.getBoolean("Beacon").orElse(false);
            if (forcing) {
                tooltip.add(Component.literal("Status: Online (Loading Chunk)"));
            } else if (!connected) {
                tooltip.add(Component.literal("Status: Offline (Not Connected)"));
            } else if (!beacon) {
                tooltip.add(Component.literal("Status: Offline (Needs Active Beacon)"));
            } else {
                tooltip.add(Component.literal("Status: Offline"));
            }
        }

        @Override
        public Identifier getUid() {
            return CHUNK_LOADER_UID;
        }
    }

    public enum ProcessingHopperDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ProcessingHopperBlockEntity ph) {
                data.putBoolean("Online", ph.isOnline());
                data.putInt("Expected", ph.getTotalExpectedJobItems());
            }
        }

        @Override
        public Identifier getUid() { return PROCESSING_HOPPER_UID; }
    }

    public enum ProcessingHopperComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            boolean online = data.getBoolean("Online").orElse(false);
            int expected = data.getInt("Expected").orElse(0);
            if (!online) {
                tooltip.add(Component.literal("Status: Offline (Not Connected)"));
            } else if (expected > 0) {
                tooltip.add(Component.literal("Status: Active (Expecting " + expected + " job item" + (expected == 1 ? "" : "s") + ")"));
            } else {
                tooltip.add(Component.literal("Status: Idle (No active job outputs)"));
            }
        }

        @Override
        public Identifier getUid() { return PROCESSING_HOPPER_UID; }
    }
}
