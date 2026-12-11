package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.*;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;
import java.util.function.BiConsumer;

public final class StorageNetworkHelper {
    private StorageNetworkHelper() {}

    public static boolean isConnectedToNetwork(Level level, BlockPos pos) {
        if (level == null) return false;
        for (BlockPos nodePos : getAllConnectedPositions(level, pos)) {
            if (!nodePos.equals(pos) && isTomStorageNetworkBlock(level.getBlockState(nodePos).getBlock())) return true;
        }
        return false;
    }

    public static Set<BlockPos> getAllConnectedPositions(Level level, BlockPos startPos) {
        Set<BlockPos> local = new HashSet<>();
        for (GlobalPos gp : getAllConnectedGlobalPositions(level, startPos)) {
            if (gp.dimension().equals(level.dimension())) local.add(gp.pos());
        }
        return local;
    }

    public static Set<GlobalPos> getAllConnectedGlobalPositions(Level level, BlockPos startPos) {
        Set<GlobalPos> visited = new HashSet<>();
        ArrayDeque<GlobalPos> queue = new ArrayDeque<>();
        if (level == null || startPos == null) return visited;
        enqueueCluster(level, startPos, visited, queue);
        while (!queue.isEmpty() && visited.size() < 4096) {
            GlobalPos cur = queue.removeFirst();
            Level curLevel = resolveLevel(level, cur.dimension());
            if (curLevel == null || !curLevel.isLoaded(cur.pos())) continue;
            if (curLevel.getBlockEntity(cur.pos()) instanceof WirelessConnectorBlockEntity wc && wc.isLinked()) {
                Level targetLevel = wc.getTargetLevel();
                BlockPos targetPos = wc.getTargetPos();
                if (targetLevel != null && targetPos != null) enqueueCluster(targetLevel, targetPos, visited, queue);
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = cur.pos().relative(dir);
                GlobalPos nextGp = GlobalPos.of(curLevel.dimension(), next);
                if (visited.contains(nextGp) || !curLevel.isLoaded(next)) continue;
                if (isTraversableNetworkBlock(curLevel.getBlockState(next).getBlock())) {
                    visited.add(nextGp);
                    queue.add(nextGp);
                }
            }
        }
        return visited;
    }

    public static void forEachConnectedBlockEntity(Level level, BlockPos startPos, BiConsumer<Level, BlockEntity> consumer) {
        for (GlobalPos gp : getAllConnectedGlobalPositions(level, startPos)) {
            Level targetLevel = resolveLevel(level, gp.dimension());
            if (targetLevel != null && targetLevel.isLoaded(gp.pos())) {
                BlockEntity be = targetLevel.getBlockEntity(gp.pos());
                if (be != null) consumer.accept(targetLevel, be);
            }
        }
    }

    private static void enqueueCluster(Level lvl, BlockPos origin, Set<GlobalPos> visited, ArrayDeque<GlobalPos> queue) {
        if (!lvl.isLoaded(origin)) return;
        for (BlockPos node : InventoryCableNetwork.getNetwork(lvl).getNetworkNodes(origin)) {
            GlobalPos gp = GlobalPos.of(lvl.dimension(), node);
            if (visited.add(gp)) queue.add(gp);
        }
        GlobalPos originGp = GlobalPos.of(lvl.dimension(), origin);
        if (visited.add(originGp)) queue.add(originGp);
    }

    private static Level resolveLevel(Level anchor, ResourceKey<Level> dim) {
        if (anchor.dimension().equals(dim)) return anchor;
        return (anchor instanceof ServerLevel sl && sl.getServer() != null) ? sl.getServer().getLevel(dim) : null;
    }

    public static boolean isTraversableNetworkBlock(Block block) {
        return block instanceof IInventoryCable || block instanceof InventoryConnectorBlock || block instanceof AbstractStorageTerminalBlock
            || block instanceof DiskDriveBlock || block instanceof DiskManagerBlock || block instanceof DiskWorkbenchBlock
            || block instanceof StockKeeperBlock || block instanceof WirelessConnectorBlock || block instanceof ChunkLoaderBlock
            || block instanceof ItemSignBlock || block instanceof FluidSignBlock || block instanceof FluidConnectorBlock
            || block instanceof FluidHopperBlock || block instanceof AdvancedHopperBlock;
    }

    private static boolean isTomStorageNetworkBlock(Block block) {
        return block instanceof InventoryCableBlock || block instanceof FramedInventoryCableBlock || block instanceof InventoryConnectorBlock
            || block instanceof InventoryCableConnectorBlock || block instanceof FramedInventoryCableConnectorBlock
            || block instanceof AbstractStorageTerminalBlock
            || (block instanceof IInventoryCable && !(block instanceof DiskDriveBlock) && !(block instanceof DiskManagerBlock)
                && !(block instanceof DiskWorkbenchBlock) && !(block instanceof StockKeeperBlock)
                && !(block instanceof WirelessConnectorBlock) && !(block instanceof ChunkLoaderBlock)
                && !(block instanceof ItemSignBlock) && !(block instanceof FluidSignBlock));
    }
}
