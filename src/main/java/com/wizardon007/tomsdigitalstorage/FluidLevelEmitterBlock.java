package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FluidLevelEmitterBlock extends DirectionalBlock implements EntityBlock, IInventoryCable {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final MapCodec<FluidLevelEmitterBlock> CODEC = simpleCodec(FluidLevelEmitterBlock::new);

    private static final VoxelShape SHAPE_NORTH = Block.box(3, 3, 2, 13, 13, 16);
    private static final VoxelShape SHAPE_SOUTH = Block.box(3, 3, 0, 13, 13, 14);
    private static final VoxelShape SHAPE_WEST  = Block.box(2, 3, 3, 16, 13, 13);
    private static final VoxelShape SHAPE_EAST  = Block.box(0, 3, 3, 14, 13, 13);
    private static final VoxelShape SHAPE_UP    = Block.box(3, 0, 3, 13, 14, 13);
    private static final VoxelShape SHAPE_DOWN  = Block.box(3, 2, 3, 13, 16, 13);

    public FluidLevelEmitterBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    @Override protected @NotNull MapCodec<? extends DirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, POWERED); }

    @Nullable @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            case UP -> SHAPE_UP;
            case DOWN -> SHAPE_DOWN;
            default -> SHAPE_NORTH;
        };
    }

    @Override public boolean canConnectFrom(BlockState state, Direction dir) { return dir == state.getValue(FACING).getOpposite(); }
    @Override public boolean isFunctionalNode() { return true; }
    @Override protected boolean isSignalSource(@NotNull BlockState state) { return true; }
    @Override protected int getSignal(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull Direction dir) { return state.getValue(POWERED) ? 15 : 0; }
    @Override protected int getDirectSignal(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull Direction dir) { return state.getValue(POWERED) && dir == state.getValue(FACING).getOpposite() ? 15 : 0; }

    @Nullable @Override public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) { return new FluidLevelEmitterBlockEntity(pos, state); }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.FLUID_LEVEL_EMITTER.get()) return null;
        return (lvl, _, _, be) -> { if (lvl instanceof ServerLevel sl && be instanceof FluidLevelEmitterBlockEntity em) em.serverTick(sl); };
    }

    @Override
    public void animateTick(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        if (!state.getValue(POWERED)) return;
        Direction facing = state.getValue(FACING);
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.35 + (random.nextDouble() - 0.5) * 0.25;
        double y = pos.getY() + 0.5 + facing.getStepY() * 0.35 + (random.nextDouble() - 0.5) * 0.25;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.35 + (random.nextDouble() - 0.5) * 0.25;
        level.addParticle(DustParticleOptions.REDSTONE, x, y, z, 0.0, 0.0, 0.0);
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FluidLevelEmitterBlockEntity em) player.openMenu(em, pos);
        return InteractionResult.SUCCESS;
    }
}
