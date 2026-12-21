package com.wizardon007.tomsdigitalstorage.replication;

import com.buuz135.replication.block.MatterPipeBlock;
import com.wizardon007.tomsdigitalstorage.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

public final class ReplicationCompat {
    public static DeferredBlock<ReplicationBridgeBlock> REPLICATION_BRIDGE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<ReplicationBridgeBlockEntity>> REPLICATION_BRIDGE_BE;
    public static DeferredItem<BlockItem> REPLICATION_BRIDGE_ITEM;

    private ReplicationCompat() {}

    public static void init() {
        REPLICATION_BRIDGE = ModBlocks.BLOCKS.registerBlock(
            "replication_bridge",
            p -> new ReplicationBridgeBlock(p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.0f, 6.0f))
        );
        REPLICATION_BRIDGE_BE = ModBlockEntities.BLOCK_ENTITIES.register(
            "replication_bridge",
            () -> new BlockEntityType<>(ReplicationBridgeBlockEntity::new, REPLICATION_BRIDGE.get())
        );
        REPLICATION_BRIDGE_ITEM = ModItems.ITEMS.registerSimpleBlockItem("replication_bridge", REPLICATION_BRIDGE);
    }

    public static void commonSetup() {
        MatterPipeBlock.ALLOWED_CONNECTION_BLOCKS.add(block -> block instanceof ReplicationBridgeBlock);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
            Capabilities.Item.BLOCK,
            REPLICATION_BRIDGE_BE.get(),
            (bridge, side) -> bridge.getItemCapabilityHandler()
        );
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(REPLICATION_BRIDGE_ITEM.get());
    }

    public static List<ReplicationBridgeBlockEntity> getConnectedBridges(ServerLevel level, BlockPos origin) {
        List<ReplicationBridgeBlockEntity> list = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(level, origin, (lvl, be) -> {
            if (be instanceof ReplicationBridgeBlockEntity bridge && bridge.isMatterConnected()) list.add(bridge);
        });
        return list;
    }

    public static List<NetworkCraftingPayload.CraftablePatternData> collectPatterns(ServerLevel level, BlockPos origin) {
        List<NetworkCraftingPayload.CraftablePatternData> result = new ArrayList<>();
        for (ReplicationBridgeBlockEntity bridge : getConnectedBridges(level, origin)) {
            for (var pat : bridge.collectReplicablePatterns()) {
                boolean exists = result.stream().anyMatch(ex -> !ex.output().isEmpty() && ItemStack.isSameItemSameComponents(ex.output(), pat.output()));
                if (!exists) result.add(pat);
            }
        }
        return result;
    }

    public static List<NetworkCraftingPayload.ActiveJobData> collectActiveJobs(ServerLevel level, BlockPos origin) {
        List<NetworkCraftingPayload.ActiveJobData> jobs = new ArrayList<>();
        for (ReplicationBridgeBlockEntity bridge : getConnectedBridges(level, origin)) {
            jobs.addAll(bridge.getActiveReplicationJobs());
        }
        return jobs;
    }

    public static boolean tryDispatchReplication(ServerLevel level, BlockPos origin, ServerPlayer player, ItemStack target, int amount) {
        if (target.isEmpty() || amount <= 0) return false;
        List<ReplicationBridgeBlockEntity> bridges = getConnectedBridges(level, origin);
        if (bridges.isEmpty()) return false;
        boolean hasPattern = false;
        for (ReplicationBridgeBlockEntity bridge : bridges) {
            for (var pat : bridge.collectReplicablePatterns()) {
                if (ItemStack.isSameItemSameComponents(pat.output(), target)) {
                    hasPattern = true;
                    if (bridge.startReplicationJob(level, target, amount)) {
                        Component msg = Component.literal("[Digital Storage] Replication queued: ")
                            .append(Component.literal(amount + "x ").withStyle(ChatFormatting.AQUA))
                            .append(target.getHoverName());
                        player.sendSystemMessage(msg.copy().withStyle(ChatFormatting.GREEN), true);
                        return true;
                    }
                }
            }
        }
        if (hasPattern) {
            player.sendSystemMessage(
                Component.literal("[Digital Storage] Insufficient Matter in Replication Network for ")
                    .append(Component.literal(amount + "x ").withStyle(ChatFormatting.WHITE))
                    .append(target.getHoverName())
                    .withStyle(ChatFormatting.RED)
            );
            return true;
        }
        return false;
    }

    public static boolean cancelMatchingJob(ServerLevel level, BlockPos origin, ItemStack target) {
        for (ReplicationBridgeBlockEntity bridge : getConnectedBridges(level, origin)) {
            if (bridge.cancelMatchingReplicationJob(level, target)) return true;
        }
        return false;
    }

    public static void cancelAllJobs(ServerLevel level, BlockPos origin) {
        for (ReplicationBridgeBlockEntity bridge : getConnectedBridges(level, origin)) {
            bridge.cancelAllReplicationJobs(level);
        }
    }
}
