package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalResource;
import net.minecraft.core.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import java.util.*;

public class ChemicalConnectorBlockEntity extends BlockEntity {
    protected ChemicalConnectorBlockEntity(BlockEntityType<?> t, BlockPos p, BlockState s) { super(t, p, s); }
    public ChemicalConnectorBlockEntity(BlockPos pos, BlockState state) { this(MekanismCompat.CHEMICAL_CONNECTOR_BE.get(), pos, state); }
    public boolean isOnline() { return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition); }

    public List<ResourceHandler<ChemicalResource>> getConnectedTanks(ServerLevel level) {
        List<ResourceHandler<ChemicalResource>> handlers = new ArrayList<>();
        Set<ResourceHandler<ChemicalResource>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(worldPosition);
        for (Direction dir : Direction.values()) {
            BlockPos n = worldPosition.relative(dir);
            if (level.getBlockEntity(n) instanceof DiskDriveBlockEntity || level.getBlockEntity(n) instanceof ChemicalConnectorBlockEntity || level.getBlockEntity(n) instanceof ChemicalHopperBlockEntity) continue;
            var h = MekanismChemicalHelper.getBlockChemicalHandler(level, n, dir.getOpposite());
            if (h != null) { visited.add(n); queue.add(n); if (seen.add(h)) handlers.add(h); }
        }
        while (!queue.isEmpty() && visited.size() < 64) {
            BlockPos cur = queue.removeFirst();
            Block b = level.getBlockState(cur).getBlock();
            for (Direction dir : Direction.values()) {
                BlockPos next = cur.relative(dir);
                if (!visited.add(next) || level.getBlockState(next).getBlock() != b) continue;
                var h = MekanismChemicalHelper.getBlockChemicalHandler(level, next, dir.getOpposite());
                if (h != null) { queue.add(next); if (seen.add(h)) handlers.add(h); }
            }
        }
        return handlers;
    }

    public List<StoredChemicalEntry> getAttachedChemicals(ServerLevel level) {
        List<StoredChemicalEntry> res = new ArrayList<>();
        for (var h : getConnectedTanks(level)) {
            for (int i = 0; i < h.size(); i++) {
                ChemicalResource r = h.getResource(i);
                long amt = h.getAmountAsLong(i);
                if (!r.isEmpty() && amt > 0L) {
                    Identifier id = MekanismAPI.CHEMICAL_REGISTRY.getKey(r.getChemical());
                    if (id != null && !id.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) res.add(new StoredChemicalEntry(id, amt));
                }
            }
        }
        return res;
    }

    public int insertChemicalIntoAttachedTanks(ServerLevel level, ChemicalResource res, int amountMb) {
        int rem = amountMb;
        for (var h : getConnectedTanks(level)) {
            for (int i = 0; i < h.size() && rem > 0; i++) {
                try (Transaction tx = Transaction.openRoot()) { int put = h.insert(i, res, rem, tx); if (put > 0) { tx.commit(); rem -= put; } }
            }
        }
        return amountMb - rem;
    }

    public int extractChemicalFromAttachedTanks(ServerLevel level, ChemicalResource res, int amountMb) {
        int rem = amountMb;
        for (var h : getConnectedTanks(level)) {
            for (int i = 0; i < h.size() && rem > 0; i++) {
                try (Transaction tx = Transaction.openRoot()) { int got = h.extract(i, res, rem, tx); if (got > 0) { tx.commit(); rem -= got; } }
            }
        }
        return amountMb - rem;
    }
}
