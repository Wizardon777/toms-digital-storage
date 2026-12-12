package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;

public class FluidLevelEmitterMenu extends AbstractContainerMenu {
    private final FluidLevelEmitterBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public FluidLevelEmitterMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, (FluidLevelEmitterBlockEntity) inv.player.level().getBlockEntity(buf.readBlockPos()), new SimpleContainerData(8));
    }

    public FluidLevelEmitterMenu(int id, Inventory inv, FluidLevelEmitterBlockEntity be) {
        this(id, inv, be, be.getContainerData());
    }

    private FluidLevelEmitterMenu(int id, Inventory inv, FluidLevelEmitterBlockEntity be, ContainerData data) {
        super(ModMenus.FLUID_LEVEL_EMITTER_MENU.get(), id);
        this.blockEntity = be;
        this.access = ContainerLevelAccess.create(be.getLevel(), be.getBlockPos());
        this.data = data;

        // Slot 0: Ghost Fluid Filter Slot
        this.addSlot(new Slot(be.getFilterSlot(), 0, 43, 38) {
            @Override public boolean mayPickup(@NotNull Player p) { return false; }
            @Override public boolean mayPlace(@NotNull ItemStack s) { return false; }
        });

        // Slots 1..27: Player Inventory
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                this.addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        // Slots 28..36: Player Hotbar
        for (int c = 0; c < 9; c++)
            this.addSlot(new Slot(inv, c, 8 + c * 18, 142));

        this.addDataSlots(data);
    }

    public FluidLevelEmitterBlockEntity getBlockEntity() { return blockEntity; }
    public long getThresholdMb() { return (data.get(0) & 0xFFFFL) | ((data.get(1) & 0xFFFFL) << 16) | ((data.get(2) & 0xFFFFL) << 32); }
    public boolean isEmitLessThan() { return data.get(3) == 1; }
    public boolean isOnline() { return data.get(4) == 1; }
    public long getCurrentMb() { return (data.get(5) & 0xFFFFL) | ((data.get(6) & 0xFFFFL) << 16) | ((data.get(7) & 0xFFFFL) << 32); }

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput input, @NotNull Player player) {
        if (slotId == 0) {
            if (!player.level().isClientSide()) {
                ItemStack carried = getCarried();
                if (button == 1 || carried.isEmpty()) {
                    blockEntity.setFilterFluid(Fluids.EMPTY);
                } else {
                    Fluid f = FluidHopperBlockEntity.extractFluidFromFilterItem(carried);
                    if (f != Fluids.EMPTY) blockEntity.setFilterFluid(f);
                }
            }
            return;
        }
        super.clicked(slotId, button, input, player);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        long[] deltas = { 1000L, 10_000L, 100_000L, 1_000_000L, -1000L, -10_000L, -100_000L, -1_000_000L };
        if (id >= 0 && id < deltas.length) { blockEntity.adjustThreshold(deltas[id]); return true; }
        if (id == 8) { blockEntity.toggleMode(); return true; }
        if (id == 9) { blockEntity.setFilterFluid(Fluids.EMPTY); return true; }
        return false;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        if (index >= 1 && index < 37) {
            ItemStack stack = this.slots.get(index).getItem();
            Fluid f = FluidHopperBlockEntity.extractFluidFromFilterItem(stack);
            if (f != Fluids.EMPTY && !player.level().isClientSide()) {
                blockEntity.setFilterFluid(f);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override public boolean stillValid(@NotNull Player player) { return stillValid(this.access, player, ModBlocks.FLUID_LEVEL_EMITTER.get()); }
}
