package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class FluidLevelEmitterBlockEntity extends BlockEntity implements MenuProvider {
    private Fluid filterFluid = Fluids.EMPTY;
    private final SimpleContainer filterSlot = new SimpleContainer(1) {
        @Override public void setChanged() { super.setChanged(); FluidLevelEmitterBlockEntity.this.setChanged(); }
    };
    private long thresholdMb = 1000L;
    private boolean emitLessThan = false;
    private long currentMb = 0L;
    private boolean online = false;
    private int tickCounter = 0;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> (int) (thresholdMb & 0xFFFFL);
                case 1 -> (int) ((thresholdMb >>> 16) & 0xFFFFL);
                case 2 -> (int) ((thresholdMb >>> 32) & 0xFFFFL);
                case 3 -> emitLessThan ? 1 : 0;
                case 4 -> online ? 1 : 0;
                case 5 -> (int) (currentMb & 0xFFFFL);
                case 6 -> (int) ((currentMb >>> 16) & 0xFFFFL);
                case 7 -> (int) ((currentMb >>> 32) & 0xFFFFL);
                default -> 0;
            };
        }
        @Override
        public void set(int i, int value) {
            long v = value & 0xFFFFL;
            switch (i) {
                case 0 -> thresholdMb = (thresholdMb & ~0xFFFFL) | v;
                case 1 -> thresholdMb = (thresholdMb & ~(0xFFFFL << 16)) | (v << 16);
                case 2 -> thresholdMb = (thresholdMb & ~(0xFFFFL << 32)) | (v << 32);
                case 3 -> emitLessThan = (value == 1);
                case 4 -> online = (value == 1);
                case 5 -> currentMb = (currentMb & ~0xFFFFL) | v;
                case 6 -> currentMb = (currentMb & ~(0xFFFFL << 16)) | (v << 16);
                case 7 -> currentMb = (currentMb & ~(0xFFFFL << 32)) | (v << 32);
            }
        }
        @Override public int getCount() { return 8; }
    };

    public FluidLevelEmitterBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.FLUID_LEVEL_EMITTER.get(), pos, state); }
    public ContainerData getContainerData() { return data; }
    public SimpleContainer getFilterSlot() { return filterSlot; }
    public Fluid getFilterFluid() { return filterFluid; }
    public long getThresholdMb() { return thresholdMb; }
    public boolean isEmitLessThan() { return emitLessThan; }
    public long getCurrentMb() { return currentMb; }
    public boolean isOnline() { return online; }

    public void setFilterFluid(Fluid fluid) {
        this.filterFluid = fluid == null ? Fluids.EMPTY : fluid;
        filterSlot.setItem(0, ItemStack.EMPTY);
        setChanged();
        if (level instanceof ServerLevel sl) { refreshState(sl); syncToClient(); }
    }

    public void adjustThreshold(long deltaMb) {
        setThresholdMb(this.thresholdMb + deltaMb);
    }

    public void setThresholdMb(long valueMb) {
        this.thresholdMb = Math.max(0L, Math.min(281_474_976_710_655L, valueMb));
        setChanged();
        if (level instanceof ServerLevel sl) refreshState(sl);
    }

    public void toggleMode() {
        this.emitLessThan = !this.emitLessThan;
        setChanged();
        if (level instanceof ServerLevel sl) refreshState(sl);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition);
    }

    public void serverTick(ServerLevel serverLevel) {
        if (++tickCounter < 10) return;
        tickCounter = 0;
        refreshState(serverLevel);
    }

    public void refreshState(ServerLevel serverLevel) {
        boolean nowOnline = StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition);
        long stored = (nowOnline && filterFluid != Fluids.EMPTY) ? countFluidInNetwork(serverLevel, new FluidStack(filterFluid, 1000)) : 0L;
        this.online = nowOnline;
        this.currentMb = stored;
        boolean shouldPower = nowOnline && filterFluid != Fluids.EMPTY && (emitLessThan ? (stored <= thresholdMb) : (stored >= thresholdMb));

        BlockState state = getBlockState();
        if (state.hasProperty(FluidLevelEmitterBlock.POWERED) && state.getValue(FluidLevelEmitterBlock.POWERED) != shouldPower) {
            serverLevel.setBlock(worldPosition, state.setValue(FluidLevelEmitterBlock.POWERED, shouldPower), 3);
            Direction front = state.getValue(FluidLevelEmitterBlock.FACING);
            serverLevel.updateNeighborsAt(worldPosition, state.getBlock());
            serverLevel.updateNeighborsAt(worldPosition.relative(front), state.getBlock());
        }
    }

    private long countFluidInNetwork(ServerLevel serverLevel, FluidStack target) {
        long totalMb = 0L;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
            BlockEntity be = serverLevel.getBlockEntity(pos);
            if (be instanceof DiskDriveBlockEntity drive) {
                var disks = drive.getDiskInventory();
                for (int i = 0; i < disks.getSlots(); i++) {
                    var diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid == null) continue;
                    for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                        if (entry.matches(target)) totalMb += entry.getAmount();
                    }
                }
            } else if (be instanceof FluidConnectorBlockEntity fc) {
                totalMb += fc.countFluidInAttachedTank(serverLevel, target);
            } else if (be instanceof XpStorageUnitBlockEntity unit && (target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get()))) {
                totalMb += unit.getStoredMb();
            }
        }
        return totalMb;
    }

    private void syncToClient() {
        if (level != null && !level.isClientSide()) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
        super.saveAdditional(output);
        output.putString("FilterFluid", BuiltInRegistries.FLUID.getKey(filterFluid).toString());
        output.putLong("ThresholdMb", thresholdMb);
        output.putBoolean("EmitLessThan", emitLessThan);
    }

    @Override
    protected void loadAdditional(@NotNull ValueInput input) {
        super.loadAdditional(input);
        Identifier id = Identifier.tryParse(input.getStringOr("FilterFluid", "minecraft:empty"));
        filterFluid = (id != null && BuiltInRegistries.FLUID.containsKey(id)) ? BuiltInRegistries.FLUID.getValue(id) : Fluids.EMPTY;
        filterSlot.setItem(0, ItemStack.EMPTY);
        thresholdMb = input.getLongOr("ThresholdMb", 1000L);
        emitLessThan = input.getBooleanOr("EmitLessThan", false);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        return output.buildResult();
    }

    @Nullable @Override
    public Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(@NotNull Connection net, @NotNull ValueInput valueInput) {
        super.onDataPacket(net, valueInput);
        if (level != null && level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override public @NotNull Component getDisplayName() { return Component.translatable("block.tomsdigitalstorage.fluid_level_emitter"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player p) { return new FluidLevelEmitterMenu(id, inv, this); }
}
