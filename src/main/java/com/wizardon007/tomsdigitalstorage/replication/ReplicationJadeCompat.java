package com.wizardon007.tomsdigitalstorage.replication;

import com.wizardon007.tomsdigitalstorage.TomsDigitalStorageAddon;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

public final class ReplicationJadeCompat {
    public static final Identifier REPLICATION_BRIDGE_UID =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "replication_bridge");

    private ReplicationJadeCompat() {}

    public static void registerCommon(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(BridgeDataProvider.INSTANCE, ReplicationBridgeBlockEntity.class);
    }

    public static void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(BridgeComponentProvider.INSTANCE, ReplicationBridgeBlock.class);
    }

    public enum BridgeDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;
        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ReplicationBridgeBlockEntity bridge) {
                data.putBoolean("StorageOnline", bridge.isStorageConnected());
                data.putBoolean("MatterOnline", bridge.isMatterConnected());
                data.putInt("PatternCount", bridge.collectReplicablePatterns().size());
                data.putInt("ActiveJobs", bridge.getActiveReplicationJobs().size());
            }
        }
        @Override public Identifier getUid() { return REPLICATION_BRIDGE_UID; }
    }

    public enum BridgeComponentProvider implements IBlockComponentProvider {
        INSTANCE;
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("MatterOnline")) return;
            boolean storage = data.getBoolean("StorageOnline").orElse(false);
            boolean matter = data.getBoolean("MatterOnline").orElse(false);
            int patterns = data.getInt("PatternCount").orElse(0);
            int jobs = data.getInt("ActiveJobs").orElse(0);
            tooltip.add(Component.literal("Storage Network: " + (storage ? "Connected" : "Offline")));
            tooltip.add(Component.literal("Matter Network: " + (matter ? "Connected" : "Offline")));
            if (matter) {
                tooltip.add(Component.literal("Replicable Patterns: " + patterns));
                if (jobs > 0) tooltip.add(Component.literal("Active Replications: " + jobs));
            }
        }
        @Override public Identifier getUid() { return REPLICATION_BRIDGE_UID; }
    }
}
