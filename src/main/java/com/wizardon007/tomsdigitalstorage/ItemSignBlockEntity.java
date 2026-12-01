package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;

public class ItemSignBlockEntity extends BlockEntity {
    private ItemStack displayItem = ItemStack.EMPTY;
    private long stockCount = 0L;
    private boolean online = false;
    private int tickCounter = 0;

    private @Nullable UUID lastClickPlayer;
    private long lastClickTick = -100L;

    public ItemSignBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_SIGN.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition);
        }
    }

    public ItemStack getDisplayItem() {
        return displayItem;
    }

    public long getStockCount() {
        return stockCount;
    }

    public boolean isOnline() {
        return online;
    }

    public void serverTick(ServerLevel serverLevel) {
        if (++tickCounter < 10) return;
        tickCounter = 0;
        refreshStock(serverLevel);
    }

    public void refreshStock(ServerLevel serverLevel) {
        boolean nowOnline = StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition);
        long newCount = 0L;
        if (nowOnline && !displayItem.isEmpty()) {
            newCount = countInNetwork(serverLevel, displayItem);
        }
        if (nowOnline != this.online || newCount != this.stockCount) {
            this.online = nowOnline;
            this.stockCount = newCount;
            syncToClient();
        }
    }

    public void handleRightClick(Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack held = player.getItemInHand(hand);

        // Shift + Right-Click with empty hand -> Clear/reset filter
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (!displayItem.isEmpty()) {
                displayItem = ItemStack.EMPTY;
                stockCount = 0L;
                setChanged();
                refreshStock(serverLevel);
                syncToClient();
                serverLevel.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.8f);
                player.sendSystemMessage(Component.literal("Item Sign cleared"));
            }
            return;
        }

        // If unset -> Bind to held item
        if (displayItem.isEmpty()) {
            if (!held.isEmpty()) {
                displayItem = held.copyWithCount(1);
                setChanged();
                refreshStock(serverLevel);
                syncToClient();
                serverLevel.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.2f);
                player.sendSystemMessage(Component.literal("Linked to: " + displayItem.getHoverName().getString()));
            }
            return;
        }

        // Already bound -> Deposit matching items into network
        if (!StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition)) {
            player.sendSystemMessage(Component.literal("Item Sign is Offline"));
            return;
        }

        long now = serverLevel.getGameTime();
        boolean doubleClick = player.getUUID().equals(lastClickPlayer) && (now - lastClickTick) <= 10L;
        lastClickPlayer = player.getUUID();
        lastClickTick = now;

        int deposited = 0;
        if (doubleClick) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack invStack = player.getInventory().getItem(i);
                if (!invStack.isEmpty() && ItemStack.isSameItemSameComponents(invStack, displayItem)) {
                    ItemStack rem = insertIntoNetwork(serverLevel, invStack.copy());
                    int moved = invStack.getCount() - rem.getCount();
                    if (moved > 0) {
                        invStack.shrink(moved);
                        deposited += moved;
                    }
                }
            }
        } else if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, displayItem)) {
            ItemStack rem = insertIntoNetwork(serverLevel, held.copy());
            int moved = held.getCount() - rem.getCount();
            if (moved > 0) {
                held.shrink(moved);
                deposited += moved;
            }
        }

        if (deposited > 0) {
            player.getInventory().setChanged();
            refreshStock(serverLevel);
            serverLevel.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4f, 1.3f);
        }
    }

    public void handleLeftClick(Player player) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (displayItem.isEmpty()) return;
        if (!StorageNetworkHelper.isConnectedToNetwork(serverLevel, worldPosition)) {
            player.sendSystemMessage(Component.literal("Item Sign is Offline"));
            return;
        }

        int wanted = player.isShiftKeyDown() ? 1 : displayItem.getMaxStackSize();
        int got = extractFromNetwork(serverLevel, displayItem, wanted);
        if (got > 0) {
            ItemStack extracted = displayItem.copyWithCount(got);
            if (!player.getInventory().add(extracted)) {
                player.drop(extracted, false);
            }
            player.getInventory().setChanged();
            refreshStock(serverLevel);
            serverLevel.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4f, 1.0f);
        }
    }

    private DiskDriveBlockEntity[] findConnectedDrives(ServerLevel serverLevel) {
        var list = new ArrayList<DiskDriveBlockEntity>();
        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
            if (serverLevel.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive && drive.isOnline()) {
                list.add(drive);
            }
        }
        DiskDriveBlockEntity[] arr = list.toArray(new DiskDriveBlockEntity[0]);
        Arrays.sort(arr, Comparator.comparingInt((DiskDriveBlockEntity d) -> d.getPriority().getSorting()).reversed());
        return arr;
    }

    private IInventoryAccess[] findConnectedConnectors(ServerLevel serverLevel) {
        var list = new ArrayList<IInventoryAccess>();
        Set<IInventoryAccess> seenAccess = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, worldPosition)) {
            if (serverLevel.getBlockEntity(pos) instanceof IInventoryConnector conn) {
                for (IInventoryAccess access : conn.getConnectedInventories()) {
                    if (seenAccess.add(access)) {
                        list.add(access);
                    }
                }
            }
        }
        return list.toArray(new IInventoryAccess[0]);
    }

    private long countInNetwork(ServerLevel serverLevel, ItemStack target) {
        if (target.isEmpty()) return 0L;
        long count = 0L;
        Set<Object> seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());

        for (DiskDriveBlockEntity drive : findConnectedDrives(serverLevel)) {
            var handler = drive.getCombinedResourceHandler();
            if (!seenHandlers.add(handler)) continue;
            for (int i = 0; i < handler.size(); i++) {
                ItemResource res = handler.getResource(i);
                if (!res.isEmpty() && res.matches(target)) {
                    count += handler.getAmountAsLong(i);
                }
            }
        }
        for (IInventoryAccess conn : findConnectedConnectors(serverLevel)) {
            if (!seenHandlers.add(conn)) continue;
            Object raw = conn.getPlatformHandler();
            if (raw instanceof ResourceHandler<?> rh) {
                if (!seenHandlers.add(rh)) continue;
                for (int i = 0; i < rh.size(); i++) {
                    if (rh.getResource(i) instanceof ItemResource res && !res.isEmpty() && res.matches(target)) {
                        count += rh.getAmountAsLong(i);
                    }
                }
            } else if (raw instanceof IItemHandler ih) {
                if (!seenHandlers.add(ih)) continue;
                for (int i = 0; i < ih.getSlots(); i++) {
                	ItemStack s = ih.getStackInSlot(i);
                	if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) {
                	count += s.getCount();
                	}
                	}
                	}
                	}
                	return count;
                	}
                	@SuppressWarnings("unchecked")
                	private int extractFromNetwork(ServerLevel serverLevel, ItemStack target, int amount) {
                	int remaining = amount;
                	Set seenDriveHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
                	for (DiskDriveBlockEntity drive : findConnectedDrives(serverLevel)) {
                	if (remaining <= 0) break;
                	CombinedDiskItemHandler combined = drive.getCombinedHandler();
                	seenDriveHandlers.add(drive.getCombinedResourceHandler());
                	seenDriveHandlers.add(combined);
                	long avail = 0;
                	for (int i = 0; i < combined.getSlots(); i++) {
                	ItemStack s = combined.getStackInSlot(i);
                	if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) {
                	avail += combined.getExactCountInSlot(i);
                	}
                	}
                	int toTake = (int) Math.min(remaining, avail);
                	if (toTake > 0) {
                	combined.removeExact(target.copyWithCount(toTake));
                	remaining -= toTake;
                	}
                	}
                	ItemResource res = ItemResource.of(target);
                	for (IInventoryAccess conn : findConnectedConnectors(serverLevel)) {
                	if (remaining <= 0) break;
                	Object raw = conn.getPlatformHandler();
                	if (raw instanceof ResourceHandler<?> rawRh) {
                	if (!seenDriveHandlers.add(rawRh)) continue;
                	ResourceHandler rh = (ResourceHandler) rawRh;
                	try (var tx = Transaction.openRoot()) {
                	int taken = rh.extract(res, remaining, tx);
                	if (taken > 0) {
                	tx.commit();
                	remaining -= taken;
                	}
                	}
                	}
                	}
                	return amount - remaining;
                	}
                	@SuppressWarnings("unchecked")
                	private ItemStack insertIntoNetwork(ServerLevel serverLevel, ItemStack stack) {
                	if (stack.isEmpty()) return ItemStack.EMPTY;
                	ItemStack remaining = stack.copy();
                	Set seenDriveHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
                	for (DiskDriveBlockEntity drive : findConnectedDrives(serverLevel)) {
                	if (remaining.isEmpty()) break;
                	CombinedDiskItemHandler combined = drive.getCombinedHandler();
                	seenDriveHandlers.add(drive.getCombinedResourceHandler());
                	seenDriveHandlers.add(combined);
                	remaining = combined.insertItem(0, remaining, false);
                	}
                	for (IInventoryAccess conn : findConnectedConnectors(serverLevel)) {
                	if (remaining.isEmpty()) break;
                	Object raw = conn.getPlatformHandler();
                	if (raw instanceof ResourceHandler<?> rawRh) {
                	if (!seenDriveHandlers.add(rawRh)) continue;
                	ResourceHandler rh = (ResourceHandler) rawRh;
                	try (var tx = Transaction.openRoot()) {
                	int inserted = rh.insert(ItemResource.of(remaining), remaining.getCount(), tx);
                	if (inserted > 0) {
                	tx.commit();
                	remaining.shrink(inserted);
                	}
                	}
                	}
                	}
                	return remaining;
                	}
                	private void syncToClient() {
                	if (level != null && !level.isClientSide()) {
                	level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                	}
                	}
                	@Override
                	protected void saveAdditional(@NotNull ValueOutput output) {
                	super.saveAdditional(output);
                	if (!displayItem.isEmpty()) {
                	output.store("DisplayItem", ItemStack.CODEC, displayItem);
                	}
                	output.putLong("StockCount", stockCount);
                	output.putBoolean("Online", online);
                	}
                	@Override
                	protected void loadAdditional(@NotNull ValueInput input) {
                	super.loadAdditional(input);
                	displayItem = input.read("DisplayItem", ItemStack.CODEC).orElse(ItemStack.EMPTY);
                	stockCount = input.getLongOr("StockCount", 0L);
                	online = input.getBooleanOr("Online", false);
                	}
                	@Override
                	public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
                	CompoundTag tag = super.getUpdateTag(registries);
                	saveAdditional(TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING));
                	if (!displayItem.isEmpty()) {
                	tag.store("DisplayItem", ItemStack.CODEC, displayItem);
                	}
                	tag.putLong("StockCount", stockCount);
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