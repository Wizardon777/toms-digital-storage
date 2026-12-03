package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class XpStorageUnitBlock extends HorizontalDirectionalBlock implements EntityBlock, IInventoryCable {
    public static final MapCodec<XpStorageUnitBlock> CODEC = simpleCodec(XpStorageUnitBlock::new);
    private static final long XP_PER_BUCKET = 1000L / XpHelper.MB_PER_XP; // 1000 mB = 50 XP

    public XpStorageUnitBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected @NotNull MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
    protected void onPlace(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this)) {
            InventoryCableNetwork.getNetwork(level).markNodeInvalid(pos);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new XpStorageUnitBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.XP_STORAGE_UNIT.get()) return null;
        return (lvl, pos, st, be) -> { if (be instanceof XpStorageUnitBlockEntity xpBe) XpStorageUnitBlockEntity.serverTick(lvl, pos, st, xpBe); };
    }

    @Override
    protected @NotNull InteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity xpBe)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        // Fill/drain Liquid XP Buckets directly on right-click
        if (stack.is(ModFluids.LIQUID_XP_BUCKET.get())) {
            if (!level.isClientSide()) {
                if (xpBe.getStoredXp() + XP_PER_BUCKET <= XpStorageUnitBlockEntity.MAX_XP) {
                    xpBe.insertXp(XP_PER_BUCKET);
                    if (!player.getAbilities().instabuild) {
                        player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                    }
                    level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (stack.is(Items.BUCKET) && xpBe.getStoredXp() >= XP_PER_BUCKET) {
            if (!level.isClientSide()) {
                xpBe.extractXp(XP_PER_BUCKET);
                ItemStack filledBucket = new ItemStack(ModFluids.LIQUID_XP_BUCKET.get());
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filledBucket));
                level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            return InteractionResult.SUCCESS;
        }

        // Fill Glass Bottles into Bottles o' Enchanting directly
        if (stack.is(Items.GLASS_BOTTLE) && xpBe.getStoredXp() >= XpStorageUnitBlockEntity.XP_PER_BOTTLE) {
            if (!level.isClientSide()) {
                xpBe.extractXp(XpStorageUnitBlockEntity.XP_PER_BOTTLE);
                ItemStack xpBottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, xpBottle));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0f, 1.1f);
            }
            return InteractionResult.SUCCESS;
        }

        // Drain Bottles o' Enchanting directly into unit
        if (stack.is(Items.EXPERIENCE_BOTTLE) && xpBe.getStoredXp() + XpStorageUnitBlockEntity.XP_PER_BOTTLE <= XpStorageUnitBlockEntity.MAX_XP) {
            if (!level.isClientSide()) {
                xpBe.insertXp(XpStorageUnitBlockEntity.XP_PER_BOTTLE);
                ItemStack glassBottle = new ItemStack(Items.GLASS_BOTTLE);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        player.setItemInHand(hand, glassBottle);
                    } else if (!player.getInventory().add(glassBottle)) {
                        player.drop(glassBottle, false);
                    }
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0f, 1.1f);
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity xpBe) {
            player.openMenu(xpBe, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity xpBe) {
            ItemStack bottle = xpBe.getBottleSlot().getItem(0);
            if (!bottle.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), bottle);
            }
        }
        InventoryCableNetwork.getNetwork(level).markNodeInvalid(pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

}
