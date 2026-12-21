package com.wizardon007.tomsdigitalstorage.mekanism;

import com.tom.storagemod.block.*;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.wizardon007.tomsdigitalstorage.*;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalResource;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.*;
import java.util.*;

public class ChemicalHopperBlockEntity extends BlockEntity implements MenuProvider {
    private int cooldown = 0;
    private boolean exportMode = false;
    private boolean blacklistMode = false;
    private final Identifier[] filterChemicals = new Identifier[9];

    private final SimpleContainer filterContainer = new SimpleContainer(9) {
        @Override public void setChanged() { super.setChanged(); ChemicalHopperBlockEntity.this.setChanged(); }
    };
    private final SimpleContainer upgradeContainer = new SimpleContainer(1) {
        @Override public boolean canPlaceItem(int slot, @NotNull ItemStack stack) { return stack.getItem() instanceof OverclockUpgradeItem; }
        @Override public int getMaxStackSize() { return 4; }
        @Override public void setChanged() { super.setChanged(); ChemicalHopperBlockEntity.this.setChanged(); }
    };

    public ChemicalHopperBlockEntity(BlockPos pos, BlockState state) { super(MekanismCompat.CHEMICAL_HOPPER_BE.get(), pos, state); }
    @Override public void onLoad() { super.onLoad(); if (level != null && !level.isClientSide()) com.tom.storagemod.inventory.InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition); }
    public boolean isOnline() { return StorageNetworkHelper.isConnectedToNetwork(level, worldPosition); }
    public boolean isExportMode() { return exportMode; }
    public void toggleMode() { this.exportMode = !this.exportMode; setChanged(); }
    public boolean isBlacklistMode() { return blacklistMode; }
    public void toggleBlacklistMode() { this.blacklistMode = !this.blacklistMode; setChanged(); }
    public SimpleContainer getFilterContainer() { return filterContainer; }
    public SimpleContainer getUpgradeContainer() { return upgradeContainer; }
    public @Nullable Identifier getFilterChemical(int slot) { return (slot >= 0 && slot < 9) ? filterChemicals[slot] : null; }

    public void setFilterChemical(int slot, @Nullable Identifier chemId, ItemStack displayStack) {
        if (slot < 0 || slot >= 9) return;
        filterChemicals[slot] = chemId;
        filterContainer.setItem(slot, displayStack.isEmpty() ? ItemStack.EMPTY : displayStack.copyWithCount(1));
        setChanged();
    }

    public void clearFilters() {
        Arrays.fill(filterChemicals, null);
        for (int i = 0; i < 9; i++) filterContainer.setItem(i, ItemStack.EMPTY);
        setChanged();
    }

    public int getOverclockCount() {
        ItemStack s = upgradeContainer.getItem(0);
        return s.getItem() instanceof OverclockUpgradeItem ? Math.min(4, s.getCount()) : 0;
    }

    public int getIntervalTicks() { return switch (getOverclockCount()) { case 1 -> 8; case 2 -> 6; case 3 -> 4; case 4 -> 2; default -> 10; }; }
    public int getTransferPerCycleMb() { return switch (getOverclockCount()) { case 1 -> 1000; case 2 -> 2000; case 3 -> 4000; case 4 -> 8000; default -> 500; }; }

    private boolean matchesFilter(Identifier chemId) {
        if (chemId == null || chemId.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) return false;
        boolean hasAny = false, matched = false;
        for (int i = 0; i < 9; i++) {
            Identifier f = filterChemicals[i] != null ? filterChemicals[i] : MekanismChemicalHelper.getFirstChemicalIdInItem(filterContainer.getItem(i));
            if (f != null) { hasAny = true; if (f.equals(chemId)) { matched = true; break; } }
        }
        return blacklistMode ? !matched : (hasAny ? matched : !exportMode);
    }

    private static boolean isNetworkBlock(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return s.getBlock() instanceof IInventoryCable || s.getBlock() instanceof InventoryConnectorBlock || s.getBlock() instanceof AbstractStorageTerminalBlock
            || l.getBlockEntity(p) instanceof IInventoryConnector || l.getBlockEntity(p) instanceof DiskDriveBlockEntity;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel sl) || ++cooldown < getIntervalTicks()) return;
        cooldown = 0;
        if (!isOnline()) return;
        Direction facing = getBlockState().getValue(ChemicalHopperBlock.FACING);
        var drives = MekanismChemicalHelper.getConnectedDrives(sl, worldPosition);
        var connectors = MekanismChemicalHelper.getConnectedConnectors(sl, worldPosition);
        var manager = DiskStorageManager.get(sl);
        int budget = getTransferPerCycleMb();

        for (Direction dir : new Direction[]{facing, facing.getOpposite()}) {
            if (budget <= 0) break;
            BlockPos targetPos = worldPosition.relative(dir);
            if (isNetworkBlock(sl, targetPos)) continue;
            var sided = mekanism.common.capabilities.Capabilities.CHEMICAL.getCapabilityIfLoaded(sl, targetPos, dir.getOpposite());
            var unsided = mekanism.common.capabilities.Capabilities.CHEMICAL.getCapabilityIfLoaded(sl, targetPos, null);
            List<ResourceHandler<ChemicalResource>> handlers = new ArrayList<>(2);
            if (sided != null) handlers.add(sided);
            if (unsided != null && unsided != sided) handlers.add(unsided);
            for (ResourceHandler<ChemicalResource> tank : handlers) {
                if (budget <= 0) break;
                if (!exportMode) {
                    for (int i = 0; i < tank.size() && budget > 0; i++) {
                        ChemicalResource res = tank.getResource(i);
                        long amt = tank.getAmountAsLong(i);
                        if (res.isEmpty() || amt <= 0L) continue;
                        Identifier id = MekanismAPI.CHEMICAL_REGISTRY.getKey(res.getChemical());
                        if (id == null || !matchesFilter(id)) continue;
                        int want = (int) Math.min(budget, amt);
                        int sim;
                        try (Transaction tx = Transaction.openRoot()) { sim = tank.extract(res, want, tx); }
                        if (sim <= 0) { try (Transaction tx = Transaction.openRoot()) { sim = tank.extract(i, res, want, tx); } }
                        if (sim > 0) {
                            long put = MekanismChemicalHelper.insertIntoNetwork(sl, drives, connectors, manager, id, sim);
                            if (put > 0L) {
                                int got = 0;
                                try (Transaction tx = Transaction.openRoot()) { got = tank.extract(res, (int) put, tx); if (got > 0) tx.commit(); }
                                if (got <= 0) { try (Transaction tx = Transaction.openRoot()) { got = tank.extract(i, res, (int) put, tx); if (got > 0) tx.commit(); } }
                                if (got < put) MekanismChemicalHelper.extractFromNetwork(sl, drives, connectors, manager, id, put - got);
                                budget -= got;
                            }
                        }
                    }
                } else {
                    for (StoredChemicalEntry entry : MekanismChemicalHelper.collectAllChemicals(sl, drives, connectors, manager)) {
                        if (budget <= 0) break;
                        if (!matchesFilter(entry.getChemicalId())) continue;
                        ChemicalResource res = MekanismChemicalHelper.resolveResource(entry.getChemicalId());
                        if (res.isEmpty()) continue;
                        int want = (int) Math.min(budget, entry.getAmount());
                        long pulled = MekanismChemicalHelper.extractFromNetwork(sl, drives, connectors, manager, entry.getChemicalId(), want);
                        if (pulled > 0L) {
                            int accepted = 0;
                            try (Transaction tx = Transaction.openRoot()) { int step = tank.insert(res, (int) pulled, tx); if (step > 0) { tx.commit(); accepted += step; } }
                            for (int i = 0; i < tank.size() && accepted < pulled; i++) {
                                try (Transaction tx = Transaction.openRoot()) {
                                    int step = tank.insert(i, res, (int) pulled - accepted, tx);
                                    if (step > 0) { tx.commit(); accepted += step; }
                                }
                            }
                            if (accepted < pulled) MekanismChemicalHelper.insertIntoNetwork(sl, drives, connectors, manager, entry.getChemicalId(), pulled - accepted);
                            budget -= accepted;
                        }
                    }
                }
            }
        }
    }

    @Override protected void saveAdditional(@NotNull ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("ExportMode", exportMode);
        out.putBoolean("BlacklistMode", blacklistMode);
        for (int i = 0; i < 9; i++) {
            if (filterChemicals[i] != null) out.putString("ChemFilter" + i, filterChemicals[i].toString());
            ItemStack s = filterContainer.getItem(i);
            if (!s.isEmpty()) out.store("FilterSlot" + i, ItemStack.CODEC, s);
        }
        ItemStack upg = upgradeContainer.getItem(0);
        if (!upg.isEmpty()) out.store("UpgradeSlot", ItemStack.CODEC, upg);
    }

    @Override protected void loadAdditional(@NotNull ValueInput in) {
        super.loadAdditional(in);
        exportMode = in.getBooleanOr("ExportMode", false);
        blacklistMode = in.getBooleanOr("BlacklistMode", false);
        for (int i = 0; i < 9; i++) {
            final int idx = i;
            filterChemicals[idx] = in.getString("ChemFilter" + idx).map(Identifier::tryParse).orElse(null);
            in.read("FilterSlot" + idx, ItemStack.CODEC).ifPresent(s -> filterContainer.setItem(idx, s));
        }
        in.read("UpgradeSlot", ItemStack.CODEC).ifPresent(s -> upgradeContainer.setItem(0, s));
    }

    @Override public @NotNull Component getDisplayName() { return Component.translatable("block.tomsdigitalstorage.chemical_inventory_hopper"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player p) { return new ChemicalHopperMenu(id, inv, this); }
}
