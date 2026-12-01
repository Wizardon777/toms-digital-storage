package com.wizardon007.tomsdigitalstorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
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
    public static final Identifier AUTOCRAFTER_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "autocrafter");
    public static final Identifier PROCESSOR_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "processor");
    public static final Identifier ITEM_SIGN_UID =
    	Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "item_sign");
    public static final Identifier FLUID_SIGN_UID = 
    	Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_sign");
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(DiskDriveDataProvider.INSTANCE, DiskDriveBlockEntity.class);
        registration.registerBlockDataProvider(DiskManagerDataProvider.INSTANCE, DiskManagerBlockEntity.class);
        registration.registerBlockDataProvider(AutocrafterDataProvider.INSTANCE, AutocrafterBlockEntity.class);
        registration.registerBlockDataProvider(ProcessorDataProvider.INSTANCE, ProcessorBlockEntity.class);
        registration.registerBlockDataProvider(WirelessConnectorDataProvider.INSTANCE, WirelessConnectorBlockEntity.class);
        registration.registerBlockDataProvider(ItemSignDataProvider.INSTANCE, ItemSignBlockEntity.class);
        registration.registerBlockDataProvider(FluidSignDataProvider.INSTANCE, FluidSignBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(DiskDriveComponentProvider.INSTANCE, DiskDriveBlock.class);
        registration.registerBlockComponent(DiskManagerComponentProvider.INSTANCE, DiskManagerBlock.class);
        registration.registerBlockComponent(AutocrafterComponentProvider.INSTANCE, AutocrafterBlock.class);
        registration.registerBlockComponent(ProcessorComponentProvider.INSTANCE, ProcessorBlock.class);
        registration.registerBlockComponent(WirelessConnectorComponentProvider.INSTANCE, WirelessConnectorBlock.class);
        registration.registerBlockComponent(ItemSignComponentProvider.INSTANCE, ItemSignBlock.class);
        registration.registerBlockComponent(FluidSignComponentProvider.INSTANCE, FluidSignBlock.class);
    }

    // --- Server Data Providers ---

    public enum DiskDriveDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof DiskDriveBlockEntity drive) {
                IItemHandler inv = drive.getDiskInventory();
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
                IItemHandler inv = manager.getInventory();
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

    public enum AutocrafterDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof AutocrafterBlockEntity crafter) {
                data.putBoolean("Online", crafter.isOnline());
                data.putBoolean("Enabled", crafter.isEnabled());
                data.putInt("Mode", crafter.getMode());
                data.putInt("StockTarget", crafter.getStockTarget());
                data.putInt("Progress", crafter.getProgress());
                data.putInt("StatusCode", crafter.getStatusCode());
                ItemStack result = crafter.getCachedResult();
                if (!result.isEmpty()) {
                    data.putString("ResultName", result.getHoverName().getString());
                    data.putInt("ResultCount", result.getCount());
                }
            }
        }

        @Override
        public Identifier getUid() {
            return AUTOCRAFTER_UID;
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

    public enum AutocrafterComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("Mode")) return;

            boolean online = data.getBoolean("Online").orElse(false);
            boolean enabled = data.getBoolean("Enabled").orElse(false);
            int mode = data.getInt("Mode").orElse(0);
            int stockTarget = data.getInt("StockTarget").orElse(64);
            int progress = data.getInt("Progress").orElse(0);
            int statusCode = data.getInt("StatusCode").orElse(AutocrafterBlockEntity.STATUS_IDLE);
            String resultName = data.getString("ResultName").orElse("");
            int resultCount = data.getInt("ResultCount").orElse(1);

            if (resultName.isEmpty()) {
                tooltip.add(Component.literal("Pattern: None"));
            } else {
                String prefix = resultCount > 1 ? resultCount + "x " : "";
                tooltip.add(Component.literal("Crafting: " + prefix + resultName));
            }

            String modeText = switch (mode) {
                case AutocrafterBlockEntity.MODE_CONTINUOUS -> "Mode: Continuous";
                case AutocrafterBlockEntity.MODE_REDSTONE -> "Mode: Redstone";
                default -> "Mode: Keep Stock (" + String.format("%,d", stockTarget) + ")";
            };
            tooltip.add(Component.literal(modeText));

            if (!online || statusCode == AutocrafterBlockEntity.STATUS_OFFLINE) {
                tooltip.add(Component.literal("Status: Offline"));
            } else if (!enabled || statusCode == AutocrafterBlockEntity.STATUS_PAUSED) {
                tooltip.add(Component.literal("Status: Paused"));
            } else if (statusCode == AutocrafterBlockEntity.STATUS_STOCK_FULL) {
                tooltip.add(Component.literal("Status: Stock Full"));
            } else if (statusCode == AutocrafterBlockEntity.STATUS_MISSING_ITEMS) {
                tooltip.add(Component.literal("Status: Missing Items"));
            } else if (statusCode == AutocrafterBlockEntity.STATUS_STORAGE_FULL) {
                tooltip.add(Component.literal("Status: Storage Full"));
            } else if (statusCode == AutocrafterBlockEntity.STATUS_NO_REDSTONE) {
                tooltip.add(Component.literal("Status: No Signal"));
            } else if (progress > 0) {
                int pct = Math.min(100, (progress * 100) / AutocrafterBlockEntity.CRAFT_TICKS);
                tooltip.add(Component.literal("Status: Crafting (" + pct + "%)"));
            } else {
                tooltip.add(Component.literal("Status: Ready"));
            }
        }

        @Override
        public Identifier getUid() {
            return AUTOCRAFTER_UID;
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
}
