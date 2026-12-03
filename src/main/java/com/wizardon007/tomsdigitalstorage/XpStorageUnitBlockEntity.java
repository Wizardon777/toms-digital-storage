package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class XpStorageUnitBlockEntity extends BlockEntity implements MenuProvider {
    public static final long MAX_XP = 1_000_000L; // 1,000,000 XP = 20,000,000 mB Liquid XP
    public static final int XP_PER_BOTTLE = 11;    // 11 XP (220 mB) per Bottle o' Enchanting

    private long storedXp = 0L;

    private final SimpleContainer bottleSlot = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int index, @NotNull ItemStack stack) {
            return stack.is(ModItems.AUTO_PICKUP_UPGRADE.get());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            XpStorageUnitBlockEntity.this.setChanged();
        }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) (storedXp & 0xFFFFL);
                case 1 -> (int) ((storedXp >>> 16) & 0xFFFFL);
                case 2 -> (int) (MAX_XP & 0xFFFFL);
                case 3 -> (int) ((MAX_XP >>> 16) & 0xFFFFL);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int v = value & 0xFFFF;
            if (index == 0) {
                storedXp = (storedXp & ~0xFFFFL) | v;
            } else if (index == 1) {
                storedXp = (storedXp & 0xFFFFL) | ((long) v << 16);
            }
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            if (index != 0 || storedXp <= 0L) return FluidResource.EMPTY;
            return FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
        }

        @Override
        public long getAmountAsLong(int index) {
            return index == 0 ? storedXp * XpHelper.MB_PER_XP : 0L;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            if (index != 0) return 0L;
            if (!resource.isEmpty() && !isLiquidXp(resource)) return 0L;
            return MAX_XP * XpHelper.MB_PER_XP;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return index == 0 && isLiquidXp(resource);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index != 0 || amount <= 0 || !isLiquidXp(resource)) return 0;
            long spaceXp = MAX_XP - storedXp;
            if (spaceXp <= 0L) return 0;
            long xpToAdd = Math.min(spaceXp, amount / XpHelper.MB_PER_XP);
            if (xpToAdd <= 0L) return 0;

            int acceptedMb = (int) (xpToAdd * XpHelper.MB_PER_XP);
            long prev = storedXp;
            new SnapshotJournal<Long>() {
                @Override
                protected Long createSnapshot() {
                    return prev;
                }

                @Override
                protected void revertToSnapshot(Long snapshot) {
                    storedXp = snapshot;
                    syncToClients();
                }
            }.updateSnapshots(transaction);

            storedXp += xpToAdd;
            syncToClients();
            return acceptedMb;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index != 0 || amount <= 0 || !isLiquidXp(resource) || storedXp <= 0L) return 0;
            long xpToTake = Math.min(storedXp, amount / XpHelper.MB_PER_XP);
            if (xpToTake <= 0L) return 0;

            int extractedMb = (int) (xpToTake * XpHelper.MB_PER_XP);
            long prev = storedXp;
            new SnapshotJournal<Long>() {
                @Override
                protected Long createSnapshot() {
                    return prev;
                }

                @Override
                protected void revertToSnapshot(Long snapshot) {
                    storedXp = snapshot;
                    syncToClients();
                }
            }.updateSnapshots(transaction);

            storedXp -= xpToTake;
            syncToClients();
            return extractedMb;
        }
    };

    public XpStorageUnitBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.XP_STORAGE_UNIT.get(), pos, state);
    }

    private static boolean isLiquidXp(FluidResource resource) {
        if (resource == null || resource.isEmpty()) return false;
        return resource.getFluid() == ModFluids.LIQUID_XP_SOURCE.get()
            || resource.getFluid() == ModFluids.LIQUID_XP_FLOWING.get();
    }

    public ResourceHandler<FluidResource> getFluidHandler() {
        return fluidHandler;
    }

    public SimpleContainer getBottleSlot() {
        return bottleSlot;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public long getStoredXp() {
        return storedXp;
    }

    public long getStoredMb() {
        return storedXp * XpHelper.MB_PER_XP;
    }

    public long insertXp(long amount) {
        if (amount <= 0L) return 0L;
        long added = Math.min(MAX_XP - storedXp, amount);
        if (added > 0L) {
            storedXp += added;
            syncToClients();
        }
        return added;
    }

    public long extractXp(long amount) {
        if (amount <= 0L) return 0L;
        long taken = Math.min(storedXp, amount);
        if (taken > 0L) {
            storedXp -= taken;
            syncToClients();
        }
        return taken;
    }

    public void handlePlayerAction(Player player, int action) {
        if (level == null || level.isClientSide()) return;
        switch (action) {
            case XpStorageActionPayload.DEPOSIT_1_LVL -> depositFromPlayer(player, XpHelper.computeDepositForLevels(player, 1));
            case XpStorageActionPayload.DEPOSIT_10_LVL -> depositFromPlayer(player, XpHelper.computeDepositForLevels(player, 10));
            case XpStorageActionPayload.DEPOSIT_ALL -> depositFromPlayer(player, XpHelper.getPlayerTotalXp(player));
            case XpStorageActionPayload.WITHDRAW_1_LVL -> withdrawToPlayer(player, XpHelper.computeWithdrawForLevels(player, 1));
            case XpStorageActionPayload.WITHDRAW_10_LVL -> withdrawToPlayer(player, XpHelper.computeWithdrawForLevels(player, 10));
            case XpStorageActionPayload.WITHDRAW_ALL -> withdrawToPlayer(player, storedXp);
        }
    }

    private void depositFromPlayer(Player player, long wantedXp) {
        if (wantedXp <= 0L || storedXp >= MAX_XP) return;
        long playerXp = XpHelper.getPlayerTotalXp(player);
        long toTransfer = Math.min(Math.min(wantedXp, playerXp), MAX_XP - storedXp);
        if (toTransfer <= 0L) return;

        XpHelper.setPlayerTotalXp(player, playerXp - toTransfer);
        storedXp += toTransfer;
        syncToClients();
        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.45f, 1.15f);
    }

    private void withdrawToPlayer(Player player, long wantedXp) {
        if (wantedXp <= 0L || storedXp <= 0L) return;
        long toTransfer = Math.min(wantedXp, storedXp);
        if (toTransfer <= 0L) return;

        long playerXp = XpHelper.getPlayerTotalXp(player);
        XpHelper.setPlayerTotalXp(player, playerXp + toTransfer);
        storedXp -= toTransfer;
        syncToClients();
        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.45f, 0.85f);
    }

    public boolean hasAutoPickupUpgrade() {
        return bottleSlot.getItem(0).is(ModItems.AUTO_PICKUP_UPGRADE.get());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, XpStorageUnitBlockEntity be) {
        if (level.isClientSide() || (level.getGameTime() % 10L) != 0L) return;
        if (!be.hasAutoPickupUpgrade() || be.storedXp >= MAX_XP) return;

        AABB box = new AABB(pos).inflate(2.0);
        var orbs = level.getEntitiesOfClass(ExperienceOrb.class, box, orb -> orb.isAlive() && !orb.isRemoved() && orb.getValue() > 0);
        if (orbs.isEmpty()) return;

        long collected = 0L;
        for (ExperienceOrb orb : orbs) {
            long space = MAX_XP - be.storedXp;
            if (space <= 0L) break;
            int val = orb.getValue();
            if (val <= space) {
                be.storedXp += val;
                collected += val;
                orb.discard();
            } else {
                int take = (int) space;
                be.storedXp += take;
                collected += take;
                orb.setValue(val - take);
                break;
            }
        }
        if (collected > 0L) {
            be.syncToClients();
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.25f, 1.25f);
        }
    }

private void syncToClients() {
setChanged();
if (level instanceof ServerLevel serverLevel) {
serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
}
}
@Override
protected void applyImplicitComponents(@NotNull DataComponentGetter components) {
super.applyImplicitComponents(components);
Long saved = components.get(ModDataComponents.STORED_XP.get());
if (saved != null) {
this.storedXp = Math.max(0L, Math.min(MAX_XP, saved));
}
}
@Override
protected void collectImplicitComponents(DataComponentMap.@NotNull Builder components) {
super.collectImplicitComponents(components);
if (storedXp > 0L) {
components.set(ModDataComponents.STORED_XP.get(), storedXp);
}
}
@Override
protected void saveAdditional(@NotNull ValueOutput output) {
super.saveAdditional(output);
output.putLong("StoredXp", storedXp);
ItemStack bottle = bottleSlot.getItem(0);
if (!bottle.isEmpty()) {
output.store("BottleItem", ItemStack.CODEC, bottle);
}
}
@Override
protected void loadAdditional(@NotNull ValueInput input) {
super.loadAdditional(input);
storedXp = Math.max(0L, Math.min(MAX_XP, input.getLongOr("StoredXp", 0L)));
bottleSlot.setItem(0, input.read("BottleItem", ItemStack.CODEC).orElse(ItemStack.EMPTY));
}
@Override
public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
CompoundTag tag = new CompoundTag();
tag.putLong("StoredXp", storedXp);
return tag;
}
@Override
public void handleUpdateTag(@NotNull ValueInput input) {
storedXp = Math.max(0L, Math.min(MAX_XP, input.getLongOr("StoredXp", 0L)));
}
@Nullable
@Override
public Packet getUpdatePacket() {
return ClientboundBlockEntityDataPacket.create(this);
}
@Override
public @NotNull Component getDisplayName() {
return Component.translatable("block.tomsdigitalstorage.xp_storage_unit");
}
@Nullable
@Override
public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
return new XpStorageUnitMenu(containerId, playerInventory, this);
}
}
