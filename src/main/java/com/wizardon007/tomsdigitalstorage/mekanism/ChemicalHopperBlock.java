package com.wizardon007.tomsdigitalstorage.mekanism;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import com.wizardon007.tomsdigitalstorage.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.jetbrains.annotations.*;

public class ChemicalHopperBlock extends DirectionalBlock implements EntityBlock, IInventoryCable {
    public static final MapCodec<ChemicalHopperBlock> CODEC = simpleCodec(ChemicalHopperBlock::new);
    private static final VoxelShape SHAPE_NORTH = Shapes.or(Block.box(3, 3, 6, 13, 13, 16), Block.box(5, 5, 0, 11, 11, 6));
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(Block.box(3, 3, 0, 13, 13, 10), Block.box(5, 5, 10, 11, 11, 16));
    private static final VoxelShape SHAPE_WEST  = Shapes.or(Block.box(6, 3, 3, 16, 13, 13), Block.box(0, 5, 5, 6, 11, 11));
    private static final VoxelShape SHAPE_EAST  = Shapes.or(Block.box(0, 3, 3, 10, 13, 13), Block.box(10, 5, 5, 16, 11, 11));
    private static final VoxelShape SHAPE_UP    = Shapes.or(Block.box(3, 0, 3, 13, 10, 13), Block.box(5, 10, 5, 11, 16, 11));
    private static final VoxelShape SHAPE_DOWN  = Shapes.or(Block.box(3, 6, 3, 13, 16, 13), Block.box(5, 0, 5, 11, 6, 11));

    public ChemicalHopperBlock(Properties p) { super(p); this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH)); }
    @Override protected @NotNull MapCodec<? extends DirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return this.defaultBlockState().setValue(FACING, c.getClickedFace().getOpposite()); }

    @Override protected @NotNull VoxelShape getShape(@NotNull BlockState s, @NotNull BlockGetter l, @NotNull BlockPos p, @NotNull CollisionContext c) {
        return switch (s.getValue(FACING)) { case SOUTH -> SHAPE_SOUTH; case WEST -> SHAPE_WEST; case EAST -> SHAPE_EAST; case UP -> SHAPE_UP; case DOWN -> SHAPE_DOWN; default -> SHAPE_NORTH; };
    }

    @Nullable @Override public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) { return new ChemicalHopperBlockEntity(pos, state); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level l, @NotNull BlockState s, @NotNull BlockEntityType<T> t) {
        return (l.isClientSide() || t != MekanismCompat.CHEMICAL_HOPPER_BE.get()) ? null : (_, _, _, be) -> { if (be instanceof ChemicalHopperBlockEntity h) h.serverTick(); };
    }

    @Override protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState s, @NotNull Level l, @NotNull BlockPos p, @NotNull Player pl, @NotNull BlockHitResult h) {
        if (!l.isClientSide() && l.getBlockEntity(p) instanceof ChemicalHopperBlockEntity hopper) pl.openMenu(hopper, p);
        return InteractionResult.SUCCESS;
    }

    @Override protected void affectNeighborsAfterRemoval(@NotNull BlockState s, @NotNull ServerLevel l, @NotNull BlockPos p, boolean m) {
        if (!m && l.getBlockEntity(p) instanceof ChemicalHopperBlockEntity h) {
            ItemStack u = h.getUpgradeContainer().getItem(0);
            if (!u.isEmpty()) Containers.dropItemStack(l, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, u);
        }
        InventoryCableNetwork.getNetwork(l).markNodeInvalid(p);
        super.affectNeighborsAfterRemoval(s, l, p, m);
    }

    @Override public boolean canConnectFrom(BlockState state, Direction dir) { return true; }
    @Override public boolean isFunctionalNode() { return true; }
}
