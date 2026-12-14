package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ProcessorBlock extends DirectionalBlock implements EntityBlock, IInventoryCable {
    public static final MapCodec<ProcessorBlock> CODEC = simpleCodec(p -> new ProcessorBlock(p, false));
    private final boolean advanced;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public ProcessorBlock(Properties properties) { this(properties, false); }

    public ProcessorBlock(Properties properties, boolean advanced) {
        super(properties);
        this.advanced = advanced;
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(ACTIVE, false));
    }

    @Override
    protected @NotNull MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
            .setValue(FACING, context.getNearestLookingDirection().getOpposite())
            .setValue(ACTIVE, false);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new ProcessorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.PROCESSOR.get()) return null;
        return (lvl, _, _, be) -> {
            if (lvl instanceof ServerLevel serverLevel && be instanceof ProcessorBlockEntity proc) {
                proc.serverTick(serverLevel);
            }
        };
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                Direction next = state.getValue(FACING).getClockWise(Direction.Axis.Y);
                if (hit.getDirection().getAxis().isHorizontal()) {
                    next = state.getValue(FACING) == hit.getDirection().getOpposite()
                        ? Direction.UP
                        : (state.getValue(FACING) == Direction.UP ? Direction.DOWN : hit.getDirection().getOpposite());
                } else {
                    next = hit.getDirection().getOpposite();
                }
                level.setBlock(pos, state.setValue(FACING, next), 3);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ProcessorBlockEntity proc) {
            player.openMenu(proc, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof ProcessorBlockEntity proc) {
            for (int i = 0; i < proc.getCards().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), proc.getCards().getStackInSlot(i));
            }
            for (int i = 0; i < proc.getUpgrades().getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), proc.getUpgrades().getStackInSlot(i));
            }
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public boolean canConnectFrom(BlockState state, Direction dir) {
        return true;
    }

    public boolean isAdvanced() { return advanced; }

    @Override
    public boolean isFunctionalNode() {
        return true;
    }
}
