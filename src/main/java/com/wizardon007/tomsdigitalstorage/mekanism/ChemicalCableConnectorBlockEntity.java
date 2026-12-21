package com.wizardon007.tomsdigitalstorage.mekanism;
import mekanism.api.chemical.ChemicalResource;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import java.util.*;
public class ChemicalCableConnectorBlockEntity extends ChemicalConnectorBlockEntity {
    public ChemicalCableConnectorBlockEntity(BlockPos p, BlockState s) { super(MekanismCompat.CHEMICAL_CABLE_CONNECTOR_BE.get(), p, s); }
    @Override public List<ResourceHandler<ChemicalResource>> getConnectedTanks(ServerLevel level) {
        List<ResourceHandler<ChemicalResource>> handlers = new ArrayList<>();
        Set<ResourceHandler<ChemicalResource>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> visited = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>();
        visited.add(worldPosition); Direction f = getBlockState().getValue(ChemicalCableConnectorBlock.FACING);
        BlockPos front = worldPosition.relative(f);
        var init = MekanismChemicalHelper.getBlockChemicalHandler(level, front, f.getOpposite());
        if (init != null) { visited.add(front); q.add(front); if (seen.add(init)) handlers.add(init); }
        while (!q.isEmpty() && visited.size() < 64) {
            BlockPos cur = q.removeFirst(); Block b = level.getBlockState(cur).getBlock();
            for (Direction dir : Direction.values()) {
                BlockPos nx = cur.relative(dir);
                if (!visited.add(nx) || level.getBlockState(nx).getBlock() != b) continue;
                var h = MekanismChemicalHelper.getBlockChemicalHandler(level, nx, dir.getOpposite());
                if (h != null) { q.add(nx); if (seen.add(h)) handlers.add(h); }
            }
        }
        return handlers;
    }
}