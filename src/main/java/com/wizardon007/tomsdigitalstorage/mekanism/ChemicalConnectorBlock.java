package com.wizardon007.tomsdigitalstorage.mekanism;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.*;

public class ChemicalConnectorBlock extends Block implements EntityBlock, IInventoryCable {
    public static final MapCodec<ChemicalConnectorBlock> CODEC = simpleCodec(ChemicalConnectorBlock::new);
    public ChemicalConnectorBlock(Properties p) { super(p); }
    @Override protected @NotNull MapCodec<? extends Block> codec() { return CODEC; }
    @Nullable @Override public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) { return new ChemicalConnectorBlockEntity(pos, state); }
    @Override public boolean canConnectFrom(BlockState state, Direction dir) { return true; }
    @Override public boolean isFunctionalNode() { return true; }
}
