package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class FluidSignBlockEntity extends BlockEntity {
    private Fluid displayFluid = Fluids.EMPTY;
    private long fluidAmountMb = 0L;
    private boolean online = false;
    private int tickCounter = 0;

    public FluidSignBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_SIGN.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition);
        }
    }

    public Fluid getDisplayFluid() {
        return displayFluid;
    }

    public long getFluidAmountMb() {
        return fluidAmountMb;
    }

    public boolean isOnline() {
        return online;
    }

    public void serverTick(ServerLevel serverLevel) {
        if (++tickCounter < 10) return;
        tickCounter = 0;
        refreshFluid(serverLevel);
    }

    public void refreshFluid(ServerLevel serverLevel) {
        boolean nowOnline = StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition);
        long newMb = 0L;
        if (nowOnline && displayFluid != Fluids.EMPTY) {
            newMb = countFluidInNetwork(serverLevel, new FluidStack(displayFluid, 1000));
        }
        if (nowOnline != this.online || newMb != this.fluidAmountMb) {
            this.online = nowOnline;
            this.fluidAmountMb = newMb;
            syncToClient();
        }
    }

    private Fluid getHeldBucketFluid(ItemStack stack) {
        if (stack.isEmpty()) return Fluids.EMPTY;
        if (stack.is(Items.MILK_BUCKET) && NeoForgeMod.MILK.isBound()) {
            return NeoForgeMod.MILK.get();
        }
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            return bucket.content;
        }
        return Fluids.EMPTY;
    }

    public void handleRightClick(Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack held = player.getItemInHand(hand);

        // Shift + Right-Click with empty hand -> Clear/reset filter
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (displayFluid != Fluids.EMPTY) {
                displayFluid = Fluids.EMPTY;
                fluidAmountMb = 0L;
                setChanged();
                refreshFluid(serverLevel);
                syncToClient();
                serverLevel.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.8f);
                player.sendSystemMessage(Component.literal("Fluid Sign cleared"));
            }
            return;
        }

        Fluid heldFluid = getHeldBucketFluid(held);

        // If unset -> Bind to held bucket's fluid
        if (displayFluid == Fluids.EMPTY) {
            if (heldFluid != Fluids.EMPTY) {
                displayFluid = heldFluid;
                setChanged();
                refreshFluid(serverLevel);
                syncToClient();
                serverLevel.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.2f);
                player.sendSystemMessage(Component.literal("Linked to: " + heldFluid.getFluidType().getDescription().getString()));
            }
            return;
        }

        if (!StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition)) {
            player.sendSystemMessage(Component.literal("Fluid Sign is Offline"));
            return;
        }

        // Right-Click with matching filled bucket -> Drain 1,000 mB into network & return empty bucket
        if (heldFluid != Fluids.EMPTY && heldFluid.isSame(displayFluid)) {
            int inserted = insertFluidIntoNetwork(serverLevel, new FluidStack(displayFluid, 1000), 1000);
            if (inserted == 1000) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                    ItemStack emptyBucket = new ItemStack(Items.BUCKET);
                    if (held.isEmpty()) {
                        player.setItemInHand(hand, emptyBucket);
                    } else if (!player.getInventory().add(emptyBucket)) {
                        player.drop(emptyBucket, false);
                    }
                }
                player.getInventory().setChanged();
                refreshFluid(serverLevel);
                serverLevel.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 1.0f);
            }
            return;
        }

        // Right-Click with empty bucket -> Fill bucket with 1,000 mB from network
        if (held.is(Items.BUCKET)) {
            fillBucketFromNetwork(serverLevel, player, hand, held);
        }
    }

    public void handleLeftClick(Player player) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (displayFluid == Fluids.EMPTY) return;
        if (!StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition)) {
            player.sendSystemMessage(Component.literal("Fluid Sign is Offline"));
            return;
        }
        ItemStack main = player.getMainHandItem();
        if (main.is(Items.BUCKET)) {
            fillBucketFromNetwork(serverLevel, player, InteractionHand.MAIN_HAND, main);
        }
    }

    private void fillBucketFromNetwork(ServerLevel serverLevel, Player player, InteractionHand hand, ItemStack emptyBucketStack) {
        ItemStack filledBucket = displayFluid.getBucket().getDefaultInstance();
        if (filledBucket.isEmpty()) return;

        long avail = countFluidInNetwork(serverLevel, new FluidStack(displayFluid, 1000));
        if (avail < 1000L) return;

        int extracted = extractFluidFromNetwork(serverLevel, new FluidStack(displayFluid, 1000), 1000);
        if (extracted == 1000) {
            if (!player.getAbilities().instabuild) {
                emptyBucketStack.shrink(1);
                if (emptyBucketStack.isEmpty()) {
                    player.setItemInHand(hand, filledBucket);
                } else if (!player.getInventory().add(filledBucket)) {
                    player.drop(filledBucket, false);
                }
            }
            player.getInventory().setChanged();
            refreshFluid(serverLevel);
            serverLevel.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
    }

    private List<DiskDriveBlockEntity> findConnectedDrives(ServerLevel serverLevel) {
        List<DiskDriveBlockEntity> list = new ArrayList<>();
        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
            if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
                list.add(drive);
            }
        }
        list.sort(Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
        return list;
    }

    private List<FluidConnectorBlockEntity> findConnectedFluidConnectors(ServerLevel serverLevel) {
        List<FluidConnectorBlockEntity> list = new ArrayList<>();
        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
            if (serverLevel.getBlockEntity(pos) instanceof FluidConnectorBlockEntity fc) {
                list.add(fc);
            }
        }
        return list;
    }

    private long countFluidInNetwork(ServerLevel serverLevel, FluidStack target) {
        if (target.isEmpty()) return 0L;
        long totalMb = 0L;
        DiskStorageManager manager = DiskStorageManager.get(serverLevel);
        for (DiskDriveBlockEntity drive : findConnectedDrives(serverLevel)) {
            var disks = drive.getDiskInventory();
            for (int i = 0; i < disks.getSlots(); i++) {
                ItemStack diskStack = disks.getStackInSlot(i);
                if (!(diskStack.getItem() instanceof FluidStorageDiskItem)) continue;
                UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                if (uuid == null) continue;
                for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                    if (entry.matches(target)) {
                    	totalMb += entry.getAmount();
                    }
                    }
                    }
                    }
                    for (FluidConnectorBlockEntity fc : findConnectedFluidConnectors(serverLevel)) {
                    totalMb += fc.countFluidInAttachedTank(serverLevel, target);
                    }
                    if (target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get())) {
                        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
                            if (serverLevel.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity unit) {
                                totalMb += unit.getStoredMb();
                            }
                        }
                    }
                    return totalMb;
                    }
                    private int insertFluidIntoNetwork(ServerLevel serverLevel, FluidStack resource, int amountMb) {
                    int remaining = amountMb;
                    if (resource.is(ModFluids.LIQUID_XP_SOURCE.get()) || resource.is(ModFluids.LIQUID_XP_FLOWING.get())) {
                        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
                        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
                            if (remaining <= 0) break;
                            if (serverLevel.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity unit) {
                                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                                    int accepted = unit.getFluidHandler().insert(0, res, remaining, tx);
                                    if (accepted > 0) {
                                        tx.commit();
                                        remaining -= accepted;
                                    }
                                }
                            }
                        }
                    }
                    DiskStorageManager manager = DiskStorageManager.get(serverLevel);
                    for (DiskDriveBlockEntity drive : findConnectedDrives(serverLevel)) {
                    if (remaining <= 0) break;
                    boolean changed = false;
                    var disks = drive.getDiskInventory();
                    for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid == null) continue;
                    long free = diskItem.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
                    if (free <= 0) continue;
                    for (StoredFluidEntry entry : manager.getOrCreateFluidDisk(uuid)) {
                    if (entry.matches(resource)) {
                    int step = (int) Math.min(remaining, free);
                    entry.grow(step);
                    remaining -= step;
                    diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                    changed = true;
                    break;
                    }
                    }
                    }
                    for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid == null) continue;
                    long free = diskItem.getCapacityMb() == Long.MAX_VALUE ? Long.MAX_VALUE : diskItem.getCapacityMb() - manager.getTotalStoredMb(uuid);
                    if (free <= 0) continue;
                    int step = (int) Math.min(remaining, free);
                    manager.getOrCreateFluidDisk(uuid).add(new StoredFluidEntry(resource, step));
                    remaining -= step;
                    diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                    changed = true;
                    }
                    if (changed) {
                    drive.setChanged();
                    drive.refreshLedStates();
                    }
                    }
                    if (amountMb - remaining > 0) {
                    manager.markUpdated();
                    }
                    for (FluidConnectorBlockEntity fc : findConnectedFluidConnectors(serverLevel)) {
                        if (remaining <= 0) break;
                        remaining -= fc.insertIntoTanks(serverLevel, resource, remaining);
                    }
                    return amountMb - remaining;
                    }
                    private int extractFluidFromNetwork(ServerLevel serverLevel, FluidStack target, int amountMb) {
                    int remaining = amountMb;
                    DiskStorageManager manager = DiskStorageManager.get(serverLevel);
                    for (DiskDriveBlockEntity drive : findConnectedDrives(serverLevel)) {
                    if (remaining <= 0) break;
                    boolean changed = false;
                    var disks = drive.getDiskInventory();
                    for (int i = 0; i < disks.getSlots() && remaining > 0; i++) {
                    ItemStack diskStack = disks.getStackInSlot(i);
                    if (!(diskStack.getItem() instanceof FluidStorageDiskItem diskItem)) continue;
                    UUID uuid = diskStack.get(ModDataComponents.DISK_UUID.get());
                    if (uuid == null) continue;
                    var entries = manager.getOrCreateFluidDisk(uuid);
                    for (int j = 0; j < entries.size() && remaining > 0; j++) {
                    StoredFluidEntry entry = entries.get(j);
                    if (entry.matches(target)) {
                    int take = (int) Math.min(remaining, entry.getAmount());
                    entry.shrink(take);
                    remaining -= take;
                    if (entry.getAmount() <= 0) {
                    entries.remove(j);
                    j--;
                    }
                    diskStack.set(ModDataComponents.FLUID_DISK_STATS.get(), new FluidDiskStats(manager.getTotalStoredMb(uuid), diskItem.getCapacityMb()));
                    changed = true;
                    }
                    }
                    }
                    if (changed) {
                    drive.setChanged();
                    drive.refreshLedStates();
                    }
                    }
                    if (amountMb - remaining > 0) {
                    manager.markUpdated();
                    }
                    for (FluidConnectorBlockEntity fc : findConnectedFluidConnectors(serverLevel)) {
                    if (remaining <= 0) break;
                    remaining -= fc.extractFluidFromAttachedTank(serverLevel, target, remaining);
                    }
                    if (remaining > 0 && (target.is(ModFluids.LIQUID_XP_SOURCE.get()) || target.is(ModFluids.LIQUID_XP_FLOWING.get()))) {
                        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(ModFluids.LIQUID_XP_SOURCE.get());
                        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
                            if (remaining <= 0) break;
                            if (serverLevel.getBlockEntity(pos) instanceof XpStorageUnitBlockEntity unit) {
                                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                                    int taken = unit.getFluidHandler().extract(0, res, remaining, tx);
                                    if (taken > 0) {
                                        tx.commit();
                                        remaining -= taken;
                                    }
                                }
                            }
                        }
                    }
                    return amountMb - remaining;
                    }
                    private void syncToClient() {
                    if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                    }
                    }
                    @Override
                    protected void saveAdditional(@NotNull ValueOutput output) {
                    super.saveAdditional(output);
                    if (displayFluid != Fluids.EMPTY) {
                    output.putString("DisplayFluid", BuiltInRegistries.FLUID.getKey(displayFluid).toString());
                    }
                    output.putLong("FluidAmountMb", fluidAmountMb);
                    output.putBoolean("Online", online);
                    }
                    @Override
                    protected void loadAdditional(@NotNull ValueInput input) {
                    super.loadAdditional(input);
                    String fluidStr = input.getStringOr("DisplayFluid", "");
                    if (!fluidStr.isEmpty()) {
                    Identifier id = Identifier.tryParse(fluidStr);
                    displayFluid = id != null ? BuiltInRegistries.FLUID.getValue(id) : Fluids.EMPTY;
                    } else {
                    displayFluid = Fluids.EMPTY;
                    }
                    fluidAmountMb = input.getLongOr("FluidAmountMb", 0L);
                    online = input.getBooleanOr("Online", false);
                    }
                    @Override
                    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
                    CompoundTag tag = super.getUpdateTag(registries);
                    saveAdditional(TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING));
                    if (displayFluid != Fluids.EMPTY) {
                    tag.putString("DisplayFluid", BuiltInRegistries.FLUID.getKey(displayFluid).toString());
                    }
                    tag.putLong("FluidAmountMb", fluidAmountMb);
                    tag.putBoolean("Online", online);
                    return tag;
                    }
                    @Override
                    public void onDataPacket(@NotNull Connection net, @NotNull ValueInput input) {
                    loadAdditional(input);
                    }
                    @Nullable
                    @Override
                    public Packet getUpdatePacket() {
                    return ClientboundBlockEntityDataPacket.create(this);
                    }
                    }