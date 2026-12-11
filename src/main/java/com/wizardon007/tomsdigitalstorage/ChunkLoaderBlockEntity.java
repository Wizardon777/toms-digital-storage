package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

public class ChunkLoaderBlockEntity extends BlockEntity {
    public static final TicketController TICKET_CONTROLLER = new TicketController(
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "chunk_loader"),
        (level, ticketHelper) -> ticketHelper.getBlockTickets().forEach((pos, chunks) -> {
            if (!(level.getBlockEntity(pos) instanceof ChunkLoaderBlockEntity)) {
                ticketHelper.removeAllTickets(pos);
            }
        })
    );

    private static final Field TERMINAL_BEACON_LEVEL_FIELD;
    static {
        Field f = null;
        try {
            f = StorageTerminalBlockEntity.class.getDeclaredField("beaconLevel");
            f.setAccessible(true);
        } catch (Throwable ignored) {}
        TERMINAL_BEACON_LEVEL_FIELD = f;
    }

    private boolean forcingChunk = false;
    private boolean networkConnected = false;
    private boolean hasBeacon = false;
    private int tickCounter = 0;

    public ChunkLoaderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHUNK_LOADER.get(), pos, state);
    }

    public static void onRegisterTicketControllers(RegisterTicketControllersEvent event) {
        event.register(TICKET_CONTROLLER);
    }

    public boolean isForcingChunk() {
        return forcingChunk;
    }

    public boolean isNetworkConnected() {
        return networkConnected;
    }

    public boolean hasBeaconPower() {
        return hasBeacon;
    }

    public static void releaseChunkTicket(ServerLevel level, BlockPos pos) {
        int cx = SectionPos.blockToSectionCoord(pos.getX());
        int cz = SectionPos.blockToSectionCoord(pos.getZ());
        TICKET_CONTROLLER.forceChunk(level, pos, cx, cz, false, true);
    }

    public void serverTick(ServerLevel serverLevel) {
        if ((tickCounter++ % 20) != 0) return;

        Set<BlockPos> nodes = StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition);
        boolean connected = StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition);
        boolean beaconPowered = connected && checkNetworkHasBeacon(serverLevel, nodes);
        boolean shouldForce = connected && beaconPowered;

        this.networkConnected = connected;
        this.hasBeacon = beaconPowered;

        if (shouldForce != forcingChunk) {
            int cx = SectionPos.blockToSectionCoord(worldPosition.getX());
            int cz = SectionPos.blockToSectionCoord(worldPosition.getZ());
            TICKET_CONTROLLER.forceChunk(serverLevel, worldPosition, cx, cz, shouldForce, true);
            forcingChunk = shouldForce;
        }

        BlockState state = getBlockState();
        if (state.hasProperty(ChunkLoaderBlock.ACTIVE) && state.getValue(ChunkLoaderBlock.ACTIVE) != shouldForce) {
            serverLevel.setBlock(worldPosition, state.setValue(ChunkLoaderBlock.ACTIVE, shouldForce), 3);
        }
    }

    private static boolean checkNetworkHasBeacon(ServerLevel level, Set<BlockPos> nodes) {
        Set<BlockPos> checked = new HashSet<>();
        for (BlockPos node : nodes) {
            if (!level.isLoaded(node)) continue;
            BlockEntity be = level.getBlockEntity(node);
            if (be instanceof BeaconBlockEntity beacon && !beacon.getBeamSections().isEmpty()) {
                return true;
            }
            if (be instanceof StorageTerminalBlockEntity stbe && TERMINAL_BEACON_LEVEL_FIELD != null) {
                try {
                    if (TERMINAL_BEACON_LEVEL_FIELD.getInt(stbe) > 0) return true;
                } catch (Throwable ignored) {}
            }
            for (Direction dir : Direction.values()) {
                BlockPos adj = node.relative(dir);
                if (!checked.add(adj) || !level.isLoaded(adj)) continue;
                if (level.getBlockEntity(adj) instanceof BeaconBlockEntity adjBeacon && !adjBeacon.getBeamSections().isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel && forcingChunk) {
            releaseChunkTicket(serverLevel, worldPosition);
            forcingChunk = false;
        }
        super.setRemoved();
    }
}
