package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class NetworkEnergizerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1_000_000;

    public record EnergySample(long stored, long capacity, long inPerTick, long outPerTick) {}
    public static final int HISTORY_LIMIT = 48;
    public static final int SAMPLE_INTERVAL_TICKS = 10;

    private long tickInput = 0L;
    private long tickOutput = 0L;
    private long lastTickInput = 0L;
    private long lastTickOutput = 0L;
    private long windowInputSum = 0L;
    private long windowOutputSum = 0L;
    private int windowTicks = 0;
    private final java.util.ArrayDeque<EnergySample> history = new java.util.ArrayDeque<>(HISTORY_LIMIT);

    private long lastExternalInsertTick = Long.MIN_VALUE;

    private int lastServerTickEnergy = -1;
    private long committedInternalExtract = 0L;

    private final SimpleEnergyHandler energyStorage = new SimpleEnergyHandler(CAPACITY) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    private final EnergyHandler externalEnergyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return energyStorage.getAmountAsLong();
        }

        @Override
        public long getCapacityAsLong() {
            return energyStorage.getCapacityAsLong();
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return energyStorage.insert(amount, transaction);
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return 0;
        }
    };

    public void recordCommittedExtraction(int amount) {
        if (amount > 0) committedInternalExtract += amount;
    }

    public long getLastTickInput() { return lastTickInput; }
    public long getLastTickOutput() { return lastTickOutput; }
    public long getSmoothedInputPerTick() {
        if (!history.isEmpty()) return history.getLast().inPerTick();
        return windowTicks > 0 ? (windowInputSum / windowTicks) : lastTickInput;
    }
    public long getSmoothedOutputPerTick() {
        if (!history.isEmpty()) return history.getLast().outPerTick();
        return windowTicks > 0 ? (windowOutputSum / windowTicks) : lastTickOutput;
    }
    public void updateLatestStoredSample(long observedStored) {
        if (!history.isEmpty()) {
            EnergySample last = history.removeLast();
            history.addLast(new EnergySample(observedStored, last.capacity(), last.inPerTick(), last.outPerTick()));
        }
    }

    public java.util.List<EnergySample> getHistorySnapshot() { return java.util.List.copyOf(history); }

    public NetworkEnergizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NETWORK_ENERGIZER.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler() {
        return externalEnergyHandler;
    }

    public EnergyHandler getInternalEnergyHandler() {
        return energyStorage;
    }

    public long getEnergyStored() {
        return energyStorage.getAmountAsLong();
    }

    public long getMaxEnergyStored() {
        return energyStorage.getCapacityAsLong();
    }

    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
        super.saveAdditional(output);
        energyStorage.serialize(output.child("Energy"));
    }

    @Override
    protected void loadAdditional(@NotNull ValueInput input) {
        super.loadAdditional(input);
        input.child("Energy").ifPresent(energyStorage::deserialize);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(@NotNull HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void serverTick(net.minecraft.server.level.ServerLevel level) {
        int curEnergy = energyStorage.getAmountAsInt();
        if (lastServerTickEnergy < 0) lastServerTickEnergy = curEnergy;
        long netDelta = (long) curEnergy - lastServerTickEnergy;
        lastServerTickEnergy = curEnergy;
        long outThisTick = committedInternalExtract;
        long inThisTick = Math.max(0L, netDelta + outThisTick);
        committedInternalExtract = 0L;

        lastTickInput = inThisTick;
        lastTickOutput = outThisTick;
        windowInputSum += inThisTick;
        windowOutputSum += outThisTick;
        windowTicks++;
        if (windowTicks >= SAMPLE_INTERVAL_TICKS) {
            if (history.size() >= HISTORY_LIMIT) history.removeFirst();
            history.addLast(new EnergySample(
                curEnergy,
                getMaxEnergyStored(),
                windowInputSum / windowTicks,
                windowOutputSum / windowTicks
            ));
            windowInputSum = 0L;
            windowOutputSum = 0L;
            windowTicks = 0;
        }
        boolean connectedOrCharged = getEnergyStored() > 0;
        if (!connectedOrCharged) {
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, worldPosition.relative(dir), dir.getOpposite()) != null) {
                    connectedOrCharged = true;
                    break;
                }
            }
        }
        net.minecraft.world.level.block.state.BlockState state = getBlockState();
        if (state.hasProperty(NetworkEnergizerBlock.POWERED) && state.getValue(NetworkEnergizerBlock.POWERED) != connectedOrCharged) {
            level.setBlock(worldPosition, state.setValue(NetworkEnergizerBlock.POWERED, connectedOrCharged), 3);
        }
    }
}
