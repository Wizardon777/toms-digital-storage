package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.AbstractStorageTerminalBlock;
import com.tom.storagemod.block.FramedInventoryCableBlock;
import com.tom.storagemod.block.FramedInventoryCableConnectorBlock;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.block.InventoryCableBlock;
import com.tom.storagemod.block.InventoryCableConnectorBlock;
import com.tom.storagemod.block.InventoryConnectorBlock;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class StorageNetworkHelper {
    private StorageNetworkHelper() {}

    public static boolean isConnectedToNetwork(Level level, BlockPos pos) {
        if (level == null) return false;
        for (BlockPos nodePos : getAllConnectedPositions(level, pos)) {
            if (!nodePos.equals(pos) && isTomStorageNetworkBlock(level.getBlockState(nodePos).getBlock())) {
                return true;
            }
        }
        return false;
    }

    public static Set<BlockPos> getAllConnectedPositions(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>(InventoryCableNetwork.getNetwork(level).getNetworkNodes(startPos));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(visited);
        visited.add(startPos);
        queue.add(startPos);

        while (!queue.isEmpty() && visited.size() < 4096) {
            BlockPos current = queue.removeFirst();

            // Jump across any Wireless Connector holding a bound Advanced Wireless Terminal
            if (level.getBlockEntity(current) instanceof WirelessConnectorBlockEntity wc && wc.isLinked()) {
                Level targetLevel = wc.getTargetLevel();
                BlockPos targetPos = wc.getTargetPos();
                if (targetLevel == level && targetPos != null && !visited.contains(targetPos)) {
                    for (BlockPos remoteNode : InventoryCableNetwork.getNetwork(level).getNetworkNodes(targetPos)) {
                        if (visited.add(remoteNode)) {
                            queue.add(remoteNode);
                        }
                    }
                    if (visited.add(targetPos)) {
                        queue.add(targetPos);
                    }
                }
            }

            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (visited.contains(next)) continue;
                Block block = level.getBlockState(next).getBlock();
                if (isTraversableNetworkBlock(block)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return visited;
    }

    public static boolean isTraversableNetworkBlock(Block block) {
        return block instanceof IInventoryCable
            || block instanceof InventoryConnectorBlock
            || block instanceof AbstractStorageTerminalBlock
            || block instanceof DiskDriveBlock
            || block instanceof DiskManagerBlock
            || block instanceof DiskWorkbenchBlock
            || block instanceof AutocrafterBlock
            || block instanceof WirelessConnectorBlock
            || block instanceof ItemSignBlock
            || block instanceof FluidSignBlock
            || block instanceof FluidConnectorBlock
            || block instanceof FluidHopperBlock || block instanceof AdvancedHopperBlock
            || block instanceof FluidTerminalBlock
            || block instanceof XpStorageUnitBlock
            ;
    }

    private static boolean isTomStorageNetworkBlock(Block block) {
        return block instanceof InventoryCableBlock
            || block instanceof FramedInventoryCableBlock
            || block instanceof InventoryConnectorBlock
            || block instanceof InventoryCableConnectorBlock
            || block instanceof FramedInventoryCableConnectorBlock
            || block instanceof AbstractStorageTerminalBlock
            || (block instanceof IInventoryCable
                && !(block instanceof DiskDriveBlock)
                && !(block instanceof DiskManagerBlock)
                && !(block instanceof DiskWorkbenchBlock)
                && !(block instanceof AutocrafterBlock)
                && !(block instanceof WirelessConnectorBlock)
                && !(block instanceof ItemSignBlock))
            	&& !(block instanceof FluidSignBlock)
                && !(block instanceof XpStorageUnitBlock)
            	;
    }
}
