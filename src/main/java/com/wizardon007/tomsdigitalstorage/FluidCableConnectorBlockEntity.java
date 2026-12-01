package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public class FluidCableConnectorBlockEntity extends FluidConnectorBlockEntity {
    public FluidCableConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_CABLE_CONNECTOR.get(), pos, state);
    }

    @Override
    public List<ResourceHandler<FluidResource>> getConnectedTanks(ServerLevel serverLevel) {
        List<ResourceHandler<FluidResource>> handlers = new ArrayList<>();
        Set<ResourceHandler<FluidResource>> seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(worldPosition);

        Direction facing = getBlockState().getValue(FluidCableConnectorBlock.FACING);
        BlockPos frontTank = worldPosition.relative(facing);
        ResourceHandler<FluidResource> initial = serverLevel.getCapability(Capabilities.Fluid.BLOCK, frontTank, facing.getOpposite());
        if (initial == null) {
            initial = serverLevel.getCapability(Capabilities.Fluid.BLOCK, frontTank, null);
        }
        if (initial != null) {
            visited.add(frontTank);
            queue.add(frontTank);
            if (seenHandlers.add(initial)) {
                handlers.add(initial);
            }
        }

        // Follow contiguous multi-block tank columns (up to 64 blocks)
        while (!queue.isEmpty() && visited.size() < 64) {
            BlockPos current = queue.removeFirst();
            Block currentBlock = serverLevel.getBlockState(current).getBlock();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!visited.add(next)) continue;
                if (serverLevel.getBlockState(next).getBlock() != currentBlock) continue;
                ResourceHandler<FluidResource> handler = serverLevel.getCapability(Capabilities.Fluid.BLOCK, next, dir.getOpposite());
                if (handler == null) {
                    handler = serverLevel.getCapability(Capabilities.Fluid.BLOCK, next, null);
                }
                if (handler != null) {
                    queue.add(next);
                    if (seenHandlers.add(handler)) {
                        handlers.add(handler);
                    }
                }
            }
        }
        return handlers;
    }
}
