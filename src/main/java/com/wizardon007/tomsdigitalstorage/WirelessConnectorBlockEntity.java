package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.Config;
import com.tom.storagemod.Content;
import com.tom.storagemod.block.AbstractStorageTerminalBlock;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.components.WorldPos;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import com.tom.storagemod.inventory.PlatformInventoryAccess;
import com.tom.storagemod.inventory.PlatformMultiInventoryAccess;
import com.tom.storagemod.item.AdvWirelessTerminalItem;
import com.tom.storagemod.item.WirelessTerminal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WirelessConnectorBlockEntity extends BlockEntity implements MenuProvider, IInventoryConnector {
    public static final java.util.Set<WirelessConnectorBlockEntity> ACTIVE_CONNECTORS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private final PlatformMultiInventoryAccess mergedHandler = new PlatformMultiInventoryAccess();
    private final Map<BlockPos, PlatformInventoryAccess.BlockInventoryAccess> driveAccessCache = new HashMap<>();
    private long lastBuildTick = -1L;
    private final ModItemStackHandler terminalSlot = new ModItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof WirelessTerminal;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            driveAccessCache.clear();
            lastBuildTick = -1L;
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.invalidateCapabilities(worldPosition);
                InventoryCableNetwork.getNetwork(serverLevel).markNodeInvalid(worldPosition);
            }
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            WorldPos wp = getBoundWorldPos();
            return switch (index) {
                case 0 -> isLinked() ? 1 : 0;
                case 1 -> wp != null ? 1 : 0;
                case 2 -> wp != null ? wp.pos().getX() : 0;
                case 3 -> wp != null ? wp.pos().getY() : 0;
                case 4 -> wp != null ? wp.pos().getZ() : 0;
                case 5 -> isInRange() ? 1 : 0;
                case 6 -> getDistanceBlocks();
                case 7 -> getMaxRange();
                case 8 -> hasBeaconUnlimitedRange() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return 9;
        }
    };

    public WirelessConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WIRELESS_CONNECTOR.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            ACTIVE_CONNECTORS.add(this);
            InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        driveAccessCache.clear();
        ACTIVE_CONNECTORS.remove(this);
        if (level != null && !level.isClientSide()) {
            InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition);
        }
        super.setRemoved();
    }

    public ModItemStackHandler getTerminalSlot() {
        return terminalSlot;
    }

    public ContainerData getContainerData() {
        return data;
    }

    public @Nullable WorldPos getBoundWorldPos() {
        ItemStack stack = terminalSlot.getStackInSlot(0);
        if (stack.isEmpty() || !(stack.getItem() instanceof WirelessTerminal)) {
            return null;
        }
        return stack.get(Content.boundPosComponent.get());
    }

    public int getMaxRange() {
        ItemStack stack = terminalSlot.getStackInSlot(0);
        if (stack.isEmpty()) return 0;
        if (stack.getItem() instanceof AdvWirelessTerminalItem) {
            return Config.get().advWirelessRange;
        }
        if (stack.getItem() instanceof WirelessTerminal) {
            return Config.get().wirelessRange;
        }
        return 0;
    }

    public int getDistanceBlocks() {
        WorldPos wp = getBoundWorldPos();
        if (wp == null || level == null || !level.dimension().equals(wp.dim())) {
            return -1;
        }
        return (int) Math.round(Math.sqrt(worldPosition.distSqr(wp.pos())));
    }

    private static final java.lang.reflect.Field TERMINAL_BEACON_LEVEL_FIELD;
    static {
        java.lang.reflect.Field f = null;
        try {
            f = com.tom.storagemod.block.entity.StorageTerminalBlockEntity.class.getDeclaredField("beaconLevel");
            f.setAccessible(true);
        } catch (Throwable ignored) {}
        TERMINAL_BEACON_LEVEL_FIELD = f;
    }

    public boolean hasBeaconUnlimitedRange() {
        ItemStack stack = terminalSlot.getStackInSlot(0);
        if (stack.isEmpty() || !(stack.getItem() instanceof AdvWirelessTerminalItem)) return false;
        WorldPos wp = getBoundWorldPos();
        if (wp == null || level == null || TERMINAL_BEACON_LEVEL_FIELD == null) return false;
        Level targetLevel = getTargetLevel();
        BlockPos targetPos = getTargetPos();
        if (targetLevel == null || targetPos == null || !targetLevel.isLoaded(targetPos)) return false;
        if (!(targetLevel.getBlockEntity(targetPos) instanceof com.tom.storagemod.block.entity.StorageTerminalBlockEntity stbe)) return false;
        int beaconLvl;
        try {
            beaconLvl = TERMINAL_BEACON_LEVEL_FIELD.getInt(stbe);
        } catch (Throwable ignored) {
            return false;
        }
        int reqSameDim = Config.get().wirelessTermBeaconLvl;
        int reqCrossDim = Config.get().wirelessTermBeaconLvlCrossDim;
        if (reqSameDim == -1 || beaconLvl < reqSameDim) return false;
        if (reqCrossDim != -1 && beaconLvl >= reqCrossDim) return true;
        return level.dimension().equals(wp.dim());
    }

    public boolean isInRange() {
        WorldPos wp = getBoundWorldPos();
        if (wp == null || level == null) return false;
        if (hasBeaconUnlimitedRange()) return true;
        int maxRange = getMaxRange();
        if (maxRange < 0) return true;
        if (!level.dimension().equals(wp.dim())) return false;
        return worldPosition.distSqr(wp.pos()) <= (double) maxRange * (double) maxRange;
    }

    public @Nullable Level getTargetLevel() {
        WorldPos wp = getBoundWorldPos();
        if (wp == null || level == null) return null;
        if (level.dimension().equals(wp.dim())) {
            return level;
        }
        if (level instanceof ServerLevel serverLevel && serverLevel.getServer() != null) {
            return serverLevel.getServer().getLevel(wp.dim());
        }
        return null;
    }

    public @Nullable BlockPos getTargetPos() {
        WorldPos wp = getBoundWorldPos();
        return wp != null ? wp.pos() : null;
    }

    public boolean isLinked() {
        if (!isInRange()) return false;
        Level targetLevel = getTargetLevel();
        BlockPos targetPos = getTargetPos();
        if (targetLevel == null || targetPos == null) return false;
        if (!targetLevel.isLoaded(targetPos)) return false;
        return targetLevel.getBlockState(targetPos).getBlock() instanceof AbstractStorageTerminalBlock;
    }

    public void serverTick(ServerLevel serverLevel) {
        boolean active = isLinked();
        BlockState state = getBlockState();
        if (state.hasProperty(WirelessConnectorBlock.ACTIVE) && state.getValue(WirelessConnectorBlock.ACTIVE) != active) {
            serverLevel.setBlock(worldPosition, state.setValue(WirelessConnectorBlock.ACTIVE, active), 3);
            serverLevel.invalidateCapabilities(worldPosition);
            InventoryCableNetwork.getNetwork(serverLevel).markNodeInvalid(worldPosition);
        }
    }

    private Set<BlockPos> getRemoteNetworkNodes() {
        if (!isLinked()) return Set.of();
        Level targetLevel = getTargetLevel();
        BlockPos targetPos = getTargetPos();
        if (!(targetLevel instanceof ServerLevel serverLevel) || targetPos == null) return Set.of();
        return StorageNetworkHelper.getAllConnectedPositions(serverLevel, targetPos);
    }

    private void ensureMergedBuilt() {
        if (level == null) return;
        long now = level.getGameTime();
        if (lastBuildTick != now) {
            lastBuildTick = now;
            mergedHandler.build(this, getConnectedConnectors());
            mergedHandler.refresh();
        }
    }

    @Override
    public IInventoryAccess getMergedHandler() {
        ensureMergedBuilt();
        return mergedHandler;
    }

    @Override
    public Collection<IInventoryAccess> getConnectedInventories() {
        if (!isLinked()) return List.of();
        Level targetLevel = getTargetLevel();
        if (!(targetLevel instanceof ServerLevel serverLevel)) return List.of();
        List<IInventoryAccess> list = new ArrayList<>();
        for (BlockPos pos : getRemoteNetworkNodes()) {
            if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
                BlockPos immutablePos = pos.immutable();
                PlatformInventoryAccess.BlockInventoryAccess access = driveAccessCache.computeIfAbsent(immutablePos, p -> {
                    var bia = new PlatformInventoryAccess.BlockInventoryAccess();
                    bia.onLoad(serverLevel, p, Direction.NORTH, () -> isLinked() && !isRemoved());
                    return bia;
                });
                if (access.exists()) {
                    list.add(access);
                }
            }
        }
        return list;
    }

    @Override
    public Collection<IInventoryConnector> getConnectedConnectors() {
        if (!isLinked()) return List.of();
        Level targetLevel = getTargetLevel();
        if (!(targetLevel instanceof ServerLevel serverLevel)) return List.of();
        List<IInventoryConnector> list = new ArrayList<>();
        Set<IInventoryConnector> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.add(this);
        for (BlockPos pos : getRemoteNetworkNodes()) {
            if (serverLevel.getBlockEntity(pos) instanceof IInventoryConnector conn && seen.add(conn)) {
                list.add(conn);
            }
        }
        return list;
    }

    @Override
    public boolean hasConnectedInventories() {
    	return isLinked();
    	}
    	public @Nullable ResourceHandler getRemoteResourceHandler() {
    	if (!isLinked()) return null;
    	ensureMergedBuilt();
    	return mergedHandler;
    	}
    	public @Nullable ResourceHandler getRemoteFluidHandler() {
    	if (!isLinked()) return null;
    	Level targetLevel = getTargetLevel();
    	BlockPos targetPos = getTargetPos();
    	if (!(targetLevel instanceof ServerLevel serverLevel) || targetPos == null) return null;
    	for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, targetPos)) {
    	if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
    	return drive.getCombinedFluidHandler();
    	}
    	}
    	return null;
    	}
    	@Override
    	protected void saveAdditional(@NotNull ValueOutput output) {
    	super.saveAdditional(output);
    	terminalSlot.serialize(output.child("Terminal"));
    	}
    	@Override
    	protected void loadAdditional(@NotNull ValueInput input) {
    	    super.loadAdditional(input);
    	    input.child("Terminal").ifPresent(terminalSlot::deserialize);
    	    if (terminalSlot.getSlots() < 2) {
    	        ItemStack existing = terminalSlot.getSlots() > 0 ? terminalSlot.getStackInSlot(0).copy() : ItemStack.EMPTY;
    	        terminalSlot.setSize(2);
    	        terminalSlot.setStackInSlot(0, existing);
    	    }
    	}
    	@Override
    	public @NotNull Component getDisplayName() {
    	return Component.translatable("block.tomsdigitalstorage.wireless_connector");
    	}
    	@Nullable
    	@Override
    	public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
    	return new WirelessConnectorMenu(containerId, playerInventory, this);
    	}
    	}