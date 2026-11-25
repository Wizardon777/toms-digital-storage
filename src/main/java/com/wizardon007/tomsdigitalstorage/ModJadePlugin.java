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
    public static final Identifier DISK_DRIVE_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_drive");
    public static final Identifier DISK_MANAGER_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_manager");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(DiskDriveDataProvider.INSTANCE, DiskDriveBlockEntity.class);
        registration.registerBlockDataProvider(DiskManagerDataProvider.INSTANCE, DiskManagerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(DiskDriveComponentProvider.INSTANCE, DiskDriveBlock.class);
        registration.registerBlockComponent(DiskManagerComponentProvider.INSTANCE, DiskManagerBlock.class);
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
}
