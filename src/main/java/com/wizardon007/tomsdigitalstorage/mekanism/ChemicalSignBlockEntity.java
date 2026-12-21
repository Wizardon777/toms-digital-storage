package com.wizardon007.tomsdigitalstorage.mekanism;
import com.tom.storagemod.inventory.InventoryCableNetwork;
import com.wizardon007.tomsdigitalstorage.*;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalResource;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;
public class ChemicalSignBlockEntity extends BlockEntity {
    private @Nullable Identifier displayChemicalId = null;
    private long chemicalAmountMb = 0L;
    private boolean online = false;
    private int tickCounter = 0;
    public ChemicalSignBlockEntity(BlockPos p, BlockState s) { super(MekanismCompat.CHEMICAL_SIGN_BE.get(), p, s); }
    @Override public void onLoad() { super.onLoad(); if (level != null && !level.isClientSide()) InventoryCableNetwork.getNetwork(level).markNodeInvalid(worldPosition); }
    public @Nullable Identifier getDisplayChemicalId() { return displayChemicalId; }
    public long getChemicalAmountMb() { return chemicalAmountMb; }
    public boolean isOnline() { return online; }
    public void serverTick(ServerLevel sl) { if (++tickCounter < 10) return; tickCounter = 0; refreshChemical(sl); }
    public void refreshChemical(ServerLevel sl) {
        boolean nowOnline = StorageNetworkHelper.isConnectedToNetwork(sl, worldPosition);
        long newMb = 0L;
        if (nowOnline && displayChemicalId != null) {
            DiskStorageManager mgr = DiskStorageManager.get(sl);
            for (DiskDriveBlockEntity drive : MekanismChemicalHelper.getConnectedDrives(sl, worldPosition)) {
                var inv = drive.getDiskInventory();
                for (int s = 0; s < inv.getSlots(); s++) {
                    ItemStack d = inv.getStackInSlot(s);
                    if (!(d.getItem() instanceof ChemicalStorageDiskItem)) continue;
                    var uuid = d.get(ModDataComponents.DISK_UUID.get());
                    if (uuid != null) for (StoredChemicalEntry e : mgr.getOrCreateChemicalDisk(uuid)) if (e.matches(displayChemicalId)) {
                        if (e.getAmount() >= 1_000_000_000_000L) { newMb = Long.MAX_VALUE; break; }
                        newMb = (newMb > Long.MAX_VALUE - e.getAmount()) ? Long.MAX_VALUE : newMb + e.getAmount();
                    }
                    if (newMb == Long.MAX_VALUE) break;
                }
                if (newMb == Long.MAX_VALUE) break;
            }
            if (newMb < Long.MAX_VALUE) for (ChemicalConnectorBlockEntity cc : MekanismChemicalHelper.getConnectedConnectors(sl, worldPosition))
                for (StoredChemicalEntry e : cc.getAttachedChemicals(sl)) if (e.matches(displayChemicalId)) newMb += e.getAmount();
        }
        if (nowOnline != this.online || newMb != this.chemicalAmountMb) { this.online = nowOnline; this.chemicalAmountMb = newMb; syncToClient(); }
    }
    public void handleRightClick(Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel sl)) return;
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (displayChemicalId != null) { displayChemicalId = null; chemicalAmountMb = 0L; setChanged(); refreshChemical(sl); syncToClient(); sl.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.8f); player.sendSystemMessage(Component.literal("Chemical Sign cleared")); }
            return;
        }
        Identifier heldChemId = MekanismChemicalHelper.getFirstChemicalIdInItem(held);
        if (displayChemicalId == null) {
            if (heldChemId != null) { displayChemicalId = heldChemId; setChanged(); refreshChemical(sl); syncToClient(); sl.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.2f); var c = MekanismAPI.CHEMICAL_REGISTRY.get(heldChemId).map(h -> h.value()).orElse(null); player.sendSystemMessage(Component.literal("Linked to: " + (c != null ? c.getTextComponent().getString() : heldChemId.toString()))); }
            return;
        }
        if (!StorageNetworkHelper.isConnectedToNetwork(sl, worldPosition)) { player.sendSystemMessage(Component.literal("Chemical Sign is Offline")); return; }
        var itemChem = MekanismChemicalHelper.getItemChemicalHandler(held);
        if (itemChem == null) return;
        DiskStorageManager mgr = DiskStorageManager.get(sl);
        var drives = MekanismChemicalHelper.getConnectedDrives(sl, worldPosition);
        var conns = MekanismChemicalHelper.getConnectedConnectors(sl, worldPosition);
        ChemicalResource targetRes = MekanismChemicalHelper.resolveResource(displayChemicalId);
        if (targetRes.isEmpty()) return;
        if (heldChemId != null && heldChemId.equals(displayChemicalId)) {
            for (int i = 0; i < itemChem.size(); i++) {
                long amt = itemChem.getAmountAsLong(i); if (amt <= 0L) continue;
                int toDrain = (int) Math.min(Integer.MAX_VALUE, amt);
                long moved = MekanismChemicalHelper.insertIntoNetwork(sl, drives, conns, mgr, displayChemicalId, toDrain);
                if (moved > 0L) { try (Transaction tx = Transaction.openRoot()) { itemChem.extract(i, targetRes, (int) moved, tx); tx.commit(); } player.getInventory().setChanged(); refreshChemical(sl); sl.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 1.0f); }
            }
        } else if (heldChemId == null) {
            for (int i = 0; i < itemChem.size(); i++) {
                long cap = itemChem.getCapacityAsLong(i, targetRes) - itemChem.getAmountAsLong(i); if (cap <= 0L) continue;
                int want = (int) Math.min(Integer.MAX_VALUE, cap);
                long pulled = MekanismChemicalHelper.extractFromNetwork(sl, drives, conns, mgr, displayChemicalId, want);
                if (pulled > 0L) { try (Transaction tx = Transaction.openRoot()) { int acc = itemChem.insert(i, targetRes, (int) pulled, tx); tx.commit(); if (acc < pulled) MekanismChemicalHelper.insertIntoNetwork(sl, drives, conns, mgr, displayChemicalId, pulled - acc); } player.getInventory().setChanged(); refreshChemical(sl); sl.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6f, 1.0f); }
            }
        }
    }
    private void syncToClient() { setChanged(); if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    @Override protected void saveAdditional(ValueOutput out) { super.saveAdditional(out); out.putString("DisplayChem", displayChemicalId != null ? displayChemicalId.toString() : ""); out.putLong("ChemAmountMb", chemicalAmountMb); out.putBoolean("Online", online); }
    @Override protected void loadAdditional(ValueInput in) { super.loadAdditional(in); String r = in.getStringOr("DisplayChem", ""); displayChemicalId = r.isEmpty() ? null : Identifier.tryParse(r); chemicalAmountMb = in.getLongOr("ChemAmountMb", 0L); online = in.getBooleanOr("Online", false); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider reg) { TagValueOutput out = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING); saveAdditional(out); return out.buildResult(); }
    @Override public @Nullable Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(Connection net, ValueInput in) { loadAdditional(in); }
}