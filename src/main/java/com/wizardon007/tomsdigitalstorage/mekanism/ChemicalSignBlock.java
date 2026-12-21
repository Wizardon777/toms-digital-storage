package com.wizardon007.tomsdigitalstorage.mekanism;
import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.inventory.InventoryCableNetwork;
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
public class ChemicalSignBlock extends HorizontalDirectionalBlock implements EntityBlock, IInventoryCable {
    public static final MapCodec<ChemicalSignBlock> CODEC = simpleCodec(ChemicalSignBlock::new);
    private static final VoxelShape SHAPE_NORTH = Block.box(0, 0, 14, 16, 16, 16);
    private static final VoxelShape SHAPE_SOUTH = Block.box(0, 0, 0, 16, 16, 2);
    private static final VoxelShape SHAPE_WEST  = Block.box(14, 0, 0, 16, 16, 16);
    private static final VoxelShape SHAPE_EAST  = Block.box(0, 0, 0, 2, 16, 16);
    public ChemicalSignBlock(Properties p) { super(p); this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return this.defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) { case SOUTH -> SHAPE_SOUTH; case WEST -> SHAPE_WEST; case EAST -> SHAPE_EAST; default -> SHAPE_NORTH; };
    }
    @Override public boolean canConnectFrom(BlockState s, Direction d) { return true; }
    @Override public boolean isFunctionalNode() { return true; }
    @Override protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel l, BlockPos p, boolean m) { InventoryCableNetwork.getNetwork(l).markNodeInvalid(p); super.affectNeighborsAfterRemoval(s, l, p, m); }
    @Override protected InteractionResult useItemOn(ItemStack st, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) { if (!l.isClientSide() && l.getBlockEntity(p) instanceof ChemicalSignBlockEntity sign) sign.handleRightClick(pl, h); return InteractionResult.SUCCESS; }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) { if (!l.isClientSide() && l.getBlockEntity(p) instanceof ChemicalSignBlockEntity sign) sign.handleRightClick(pl, InteractionHand.MAIN_HAND); return InteractionResult.SUCCESS; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new ChemicalSignBlockEntity(p, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return l.isClientSide() ? null : (lvl, pos, st, be) -> { if (be instanceof ChemicalSignBlockEntity sign && lvl instanceof ServerLevel sl) sign.serverTick(sl); }; }
}