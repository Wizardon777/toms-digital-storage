package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public class FluidConnectorBlockEntity extends BlockEntity {
    public FluidConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_CONNECTOR.get(), pos, state);
    }

    protected FluidConnectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean isOnline() {
        return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition);
    }

    private static @Nullable ResourceHandler<FluidResource> queryTank(ServerLevel serverLevel, BlockPos pos, Direction side) {
        ResourceHandler<FluidResource> handler = serverLevel.getCapability(Capabilities.Fluid.BLOCK, pos, side);
        if (handler != null) return handler;
        return serverLevel.getCapability(Capabilities.Fluid.BLOCK, pos, null);
    }

    public List<ResourceHandler<FluidResource>> getConnectedTanks(ServerLevel serverLevel) {
        List<ResourceHandler<FluidResource>> handlers = new ArrayList<>();
        Set<ResourceHandler<FluidResource>> seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(worldPosition);

        for (Direction dir : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(dir);
            if (serverLevel.getBlockEntity(neighbor) instanceof DiskDriveBlockEntity
                || serverLevel.getBlockEntity(neighbor) instanceof FluidConnectorBlockEntity
                || serverLevel.getBlockEntity(neighbor) instanceof FluidHopperBlockEntity
                || serverLevel.getBlockEntity(neighbor) instanceof XpStorageUnitBlockEntity) {
                continue;
            }
            ResourceHandler<FluidResource> handler = queryTank(serverLevel, neighbor, dir.getOpposite());
            if (handler != null) {
                visited.add(neighbor);
                queue.add(neighbor);
                if (seenHandlers.add(handler)) {
                    handlers.add(handler);
                }
            }
        }

        while (!queue.isEmpty() && visited.size() < 64) {
            BlockPos current = queue.removeFirst();
            Block currentBlock = serverLevel.getBlockState(current).getBlock();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!visited.add(next)) continue;
                if (serverLevel.getBlockState(next).getBlock() != currentBlock) continue;
                ResourceHandler<FluidResource> handler = queryTank(serverLevel, next, dir.getOpposite());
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

    public List<StoredFluidEntry> collectTankFluids(ServerLevel serverLevel) {
        List<StoredFluidEntry> out = new ArrayList<>();
        for (ResourceHandler<FluidResource> handler : getConnectedTanks(serverLevel)) {
            for (int i = 0; i < handler.size(); i++) {
                FluidResource res = handler.getResource(i);
                long amt = handler.getAmountAsLong(i);
                if (!res.isEmpty() && amt > 0) {
                    out.add(new StoredFluidEntry(res.toStack(1), amt));
                }
            }
        }
        return out;
    }

    public int insertIntoTanks(ServerLevel serverLevel, FluidStack resource, int amountMb) {
        int remaining = amountMb;
        FluidResource res = FluidResource.of(resource);
        for (ResourceHandler<FluidResource> handler : getConnectedTanks(serverLevel)) {
            if (remaining <= 0) break;
            try (var tx = Transaction.openRoot()) {
                int inserted = handler.insert(res, remaining, tx);
                if (inserted > 0) {
                    tx.commit();
                    remaining -= inserted;
                }
            }
        }
        return amountMb - remaining;
    }

    public int extractFromTanks(ServerLevel serverLevel, FluidStack resource, int amountMb) {
        int remaining = amountMb;
        FluidResource res = FluidResource.of(resource);
        for (ResourceHandler<FluidResource> handler : getConnectedTanks(serverLevel)) {
            if (remaining <= 0) break;
            try (var tx = Transaction.openRoot()) {
                int extracted = handler.extract(res, remaining, tx);
                if (extracted > 0) {
                    tx.commit();
                    remaining -= extracted;
                }
            }
        }
        return amountMb - remaining;
    }

    public long countFluidInAttachedTank(ServerLevel serverLevel, FluidStack target) {
        long total = 0;
        for (StoredFluidEntry entry : collectTankFluids(serverLevel)) {
            if (entry.matches(target)) {
                total += entry.getAmount();
            }
        }
        return total;
    }

    public int extractFluidFromAttachedTank(ServerLevel serverLevel, FluidStack target, int amountMb) {
        return extractFromTanks(serverLevel, target, amountMb);
    }
}
