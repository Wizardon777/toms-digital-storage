package com.wizardon007.tomsdigitalstorage.replication;

import com.hrznstudio.titanium.block_network.INetworkDirectionalConnection;
import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class ReplicationBridgeBlock extends BaseEntityBlock implements IInventoryCable, INetworkDirectionalConnection {
    public static final MapCodec<ReplicationBridgeBlock> CODEC = simpleCodec(ReplicationBridgeBlock::new);

    public ReplicationBridgeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canConnectFrom(BlockState state, Direction dir) {
        return true;
    }

    @Override
    public boolean isFunctionalNode() {
        return true;
    }

    @Override
    public boolean canConnect(Level level, BlockPos pos, BlockState state, Direction direction) {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !state.is(oldState.getBlock())) {
            level.updateNeighborsAt(pos, this);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        level.updateNeighborsAt(pos, this);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ReplicationBridgeBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == ReplicationCompat.REPLICATION_BRIDGE_BE.get()
            ? (lvl, pos, st, be) -> {
                if (be instanceof ReplicationBridgeBlockEntity bridge) bridge.serverTick();
            }
            : null;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof ReplicationBridgeBlockEntity bridge) {
            for (int i = 0; i < bridge.getBuffer().getSlots(); i++) {
                ItemStack s = bridge.getBuffer().getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
            }
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
    }
}
