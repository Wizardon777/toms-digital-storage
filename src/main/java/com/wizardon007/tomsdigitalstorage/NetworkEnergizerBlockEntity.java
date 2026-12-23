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

    private final SimpleEnergyHandler energyStorage = new SimpleEnergyHandler(CAPACITY) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    public NetworkEnergizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NETWORK_ENERGIZER.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler() {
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
