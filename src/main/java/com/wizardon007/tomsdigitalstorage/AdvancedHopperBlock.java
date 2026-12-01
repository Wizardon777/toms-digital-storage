package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class AdvancedHopperBlock extends DirectionalBlock implements EntityBlock, IInventoryCable {
    public static final MapCodec<AdvancedHopperBlock> CODEC = simpleCodec(AdvancedHopperBlock::new);

    private static final VoxelShape SHAPE_NORTH = Shapes.or(Block.box(3, 3, 6, 13, 13, 16), Block.box(5, 5, 0, 11, 11, 6));
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(Block.box(3, 3, 0, 13, 13, 10), Block.box(5, 5, 10, 11, 11, 16));
    private static final VoxelShape SHAPE_WEST  = Shapes.or(Block.box(6, 3, 3, 16, 13, 13), Block.box(0, 5, 5, 6, 11, 11));
    private static final VoxelShape SHAPE_EAST  = Shapes.or(Block.box(0, 3, 3, 10, 13, 13), Block.box(10, 5, 5, 16, 11, 11));
    private static final VoxelShape SHAPE_UP    = Shapes.or(Block.box(3, 0, 3, 13, 10, 13), Block.box(5, 10, 5, 11, 16, 11));
    private static final VoxelShape SHAPE_DOWN  = Shapes.or(Block.box(3, 6, 3, 13, 16, 13), Block.box(5, 0, 5, 11, 6, 11));

    public AdvancedHopperBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected @NotNull MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
    }

    @Override
    protected @NotNull VoxelShape getShape(
            @NotNull BlockState state,
            @NotNull BlockGetter level,
            @NotNull BlockPos pos,
            @NotNull CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            case UP -> SHAPE_UP;
            case DOWN -> SHAPE_DOWN;
            default -> SHAPE_NORTH;
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new AdvancedHopperBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.ADVANCED_HOPPER.get()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof AdvancedHopperBlockEntity hopper) {
                hopper.serverTick();
            }
        };
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AdvancedHopperBlockEntity hopper) {
            player.openMenu(hopper, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        if (!movedByPiston && level.getBlockEntity(pos) instanceof AdvancedHopperBlockEntity hopper) {
            ItemStack upgrade = hopper.getUpgradeContainer().getItem(0);
            if (!upgrade.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, upgrade);
            }
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public boolean canConnectFrom(BlockState state, Direction dir) {
        return dir.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public boolean isFunctionalNode() {
        return true;
    }
}
