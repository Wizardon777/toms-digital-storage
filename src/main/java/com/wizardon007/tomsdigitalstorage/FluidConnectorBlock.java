package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FluidConnectorBlock extends Block implements EntityBlock, IInventoryCable {
    public static final MapCodec<FluidConnectorBlock> CODEC = simpleCodec(FluidConnectorBlock::new);

    public FluidConnectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new FluidConnectorBlockEntity(pos, state);
    }

    @Override
    public boolean canConnectFrom(BlockState state, Direction dir) {
        return true;
    }

    @Override
    public boolean isFunctionalNode() {
        return true;
    }
}
