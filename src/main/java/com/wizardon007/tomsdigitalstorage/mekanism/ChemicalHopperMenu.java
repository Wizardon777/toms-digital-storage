package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.*;

public class ChemicalHopperMenu extends AbstractContainerMenu {
    private final ChemicalHopperBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private int clientMode = 0, clientBlacklist = 0, clientOnline = 1;

    public ChemicalHopperMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, (ChemicalHopperBlockEntity) inv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public ChemicalHopperMenu(int id, Inventory inv, ChemicalHopperBlockEntity be) {
        super(MekanismCompat.CHEMICAL_HOPPER_MENU.get(), id);
        this.blockEntity = be;
        this.access = ContainerLevelAccess.create(be.getLevel(), be.getBlockPos());

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                this.addSlot(new Slot(be.getFilterContainer(), r * 3 + c, 18 + c * 18, 22 + r * 18) {
                    @Override public boolean mayPickup(@NotNull Player p) { return false; }
                    @Override public boolean mayPlace(@NotNull ItemStack s) { return false; }
                });
            }
        }
        this.addSlot(new Slot(be.getUpgradeContainer(), 0, 148, 58) {
            @Override public boolean mayPlace(@NotNull ItemStack s) { return s.getItem() instanceof OverclockUpgradeItem; }
            @Override public int getMaxStackSize() { return 4; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) this.addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 86 + r * 18));
        for (int c = 0; c < 9; c++) this.addSlot(new Slot(inv, c, 8 + c * 18, 144));

        addDataSlot(new DataSlot() { @Override public int get() { return be.isExportMode() ? 1 : 0; } @Override public void set(int v) { clientMode = v; } });
        addDataSlot(new DataSlot() { @Override public int get() { return be.isBlacklistMode() ? 1 : 0; } @Override public void set(int v) { clientBlacklist = v; } });
        addDataSlot(new DataSlot() { @Override public int get() { return be.isOnline() ? 1 : 0; } @Override public void set(int v) { clientOnline = v; } });
    }

    public ChemicalHopperBlockEntity getBlockEntity() { return blockEntity; }
    public boolean isExportMode() { return (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) ? blockEntity.isExportMode() : clientMode == 1; }
    public boolean isBlacklistMode() { return (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) ? blockEntity.isBlacklistMode() : clientBlacklist == 1; }
    public boolean isOnline() { return (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) ? blockEntity.isOnline() : clientOnline == 1; }

    public void setGhostFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= 9) return;
        Identifier id = MekanismChemicalHelper.getFirstChemicalIdInItem(stack);
        blockEntity.setFilterChemical(slot, id, id != null ? stack : ItemStack.EMPTY);
    }

    @Override public void clicked(int slotId, int button, @NotNull ContainerInput input, @NotNull Player player) {
        if (slotId >= 0 && slotId < 9) {
            ItemStack carried = getCarried();
            if (carried.isEmpty() || button == 1) blockEntity.setFilterChemical(slotId, null, ItemStack.EMPTY);
            else setGhostFilter(slotId, carried);
            return;
        }
        super.clicked(slotId, button, input, player);
    }

    @Override public boolean clickMenuButton(@NotNull Player p, int id) {
        if (id == 0) { blockEntity.toggleMode(); return true; }
        if (id == 1) { blockEntity.toggleBlacklistMode(); return true; }
        if (id == 2) { blockEntity.clearFilters(); return true; }
        return false;
    }

    @Override public @NotNull ItemStack quickMoveStack(@NotNull Player p, int idx) {
        Slot slot = this.slots.get(idx);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        if (idx == 9) {
            if (!moveItemStackTo(stack, 10, 46, true)) return ItemStack.EMPTY;
        } else if (idx >= 10 && stack.getItem() instanceof OverclockUpgradeItem) {
            if (!moveItemStackTo(stack, 9, 10, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override public boolean stillValid(@NotNull Player p) { return stillValid(access, p, MekanismCompat.CHEMICAL_HOPPER.get()); }
}
