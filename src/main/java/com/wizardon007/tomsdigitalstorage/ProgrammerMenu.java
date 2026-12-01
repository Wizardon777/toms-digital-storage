package com.wizardon007.tomsdigitalstorage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class ProgrammerMenu extends AbstractContainerMenu {
    private final int handheldSlotIndex;
    private final SimpleContainer ghostContainer = new SimpleContainer(10); // 0..8 inputs, 9 output
    private final SimpleContainer cardContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            loadFromCardIfPresent();
        }
    };
    private boolean processingMode = false;
    private final Player player;

    public ProgrammerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readInt());
    }

    public ProgrammerMenu(int containerId, Inventory playerInv, int handheldSlotIndex) {
        super(ModMenus.PROGRAMMER_MENU.get(), containerId);
        this.player = playerInv.player;
        this.handheldSlotIndex = handheldSlotIndex;

        // 0..8: 3x3 Ghost Input Slots
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int idx = c + r * 3;
                this.addSlot(new GhostSlot(ghostContainer, idx, 26 + c * 18, 20 + r * 18));
            }
        }

        // 9: Ghost Output Slot
        this.addSlot(new GhostSlot(ghostContainer, 9, 116, 38));

        // 10: Real Punch Card Slot
        this.addSlot(new Slot(cardContainer, 0, 148, 38) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof PunchCardItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player Inventory (11..37)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInv, c + r * 9 + 9, 8 + c * 18, 94 + r * 18));
            }
        }

        // Player Hotbar (38..46) - Lock the Programmer item itself
        for (int c = 0; c < 9; c++) {
            final int slotIdx = c;
            this.addSlot(new Slot(playerInv, c, 8 + c * 18, 152) {
                @Override
                public boolean mayPickup(@NotNull Player p) {
                    return slotIdx != handheldSlotIndex;
                }
            });
        }

        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return processingMode ? 1 : 0;
            }

            @Override
            public void set(int value) {
                processingMode = (value == 1);
            }
        });
    }

    public boolean isProcessingMode() {
        return processingMode;
    }

    public void setProcessingMode(boolean processing) {
        this.processingMode = processing;
        if (!processing) {
            recomputeAssemblyOutput();
        }
        broadcastFullState();
    }

    public void setPattern(boolean processing, List<ItemStack> inputs, ItemStack output) {
        this.processingMode = processing;
        for (int i = 0; i < 9; i++) {
            ItemStack in = i < inputs.size() ? inputs.get(i).copy() : ItemStack.EMPTY;
            if (!processing && !in.isEmpty()) {
                in.setCount(1);
            }
            ghostContainer.setItem(i, in);
        }
        if (processing) {
            ghostContainer.setItem(9, output.copy());
        } else {
            recomputeAssemblyOutput();
            if (ghostContainer.getItem(9).isEmpty() && !output.isEmpty()) {
                ghostContainer.setItem(9, output.copy());
            }
        }
        broadcastFullState();
    }

    public void clearPattern() {
        for (int i = 0; i < 10; i++) {
            ghostContainer.setItem(i, ItemStack.EMPTY);
        }
        broadcastFullState();
    }

    public void encodeCard() {
        ItemStack card = cardContainer.getItem(0);
        if (!(card.getItem() instanceof PunchCardItem)) return;

        ItemStack out = ghostContainer.getItem(9).copy();
        if (out.isEmpty()) return;

        List<ItemStack> ins = new ArrayList<>(9);
        boolean hasAnyInput = false;
        for (int i = 0; i < 9; i++) {
            ItemStack s = ghostContainer.getItem(i).copy();
            if (!s.isEmpty()) hasAnyInput = true;
            ins.add(s);
        }
        if (!hasAnyInput) return;

        card.set(ModDataComponents.PUNCH_CARD_DATA.get(), new PunchCardData(processingMode, ins, out));
        cardContainer.setChanged();
        broadcastFullState();
    }

    private void loadFromCardIfPresent() {
        ItemStack card = cardContainer.getItem(0);
        if (card.isEmpty()) return;
        PunchCardData data = card.get(ModDataComponents.PUNCH_CARD_DATA.get());
        if (data != null && data.isEncoded()) {
            setPattern(data.processing(), data.inputs(), data.output());
        }
    }

    private void recomputeAssemblyOutput() {
        if (processingMode) return;
        if (!(player.level() instanceof ServerLevel serverLevel)) return;

        List<ItemStack> grid = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            ItemStack s = ghostContainer.getItem(i);
            grid.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1));
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        var recipeOpt = serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
        if (recipeOpt.isPresent()) {
            ghostContainer.setItem(9, recipeOpt.get().value().assemble(input));
        } else {
            ghostContainer.setItem(9, ItemStack.EMPTY);
        }
    }

    public void toggleProcessingMode() {
        setProcessingMode(!this.processingMode);
    }

    public void applyPattern(List<ItemStack> inputs, ItemStack output) {
        setPattern(this.processingMode, inputs, output);
    }

    public void encodeCard(Player p) {
        encodeCard();
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ContainerInput clickType, @NotNull Player p) {
        if (slotId >= 0 && slotId < 10) {
            // Allow setting ghost slots cleanly; in Processing mode, Right-Click increments count or places 1, Left-Click sets carried stack
            if (slotId == 9 && !processingMode) {
                return; // Output is auto-computed in Assembly mode
            }
            ItemStack carried = getCarried();
            if (carried.isEmpty()) {
                if (button == 1 && processingMode && !ghostContainer.getItem(slotId).isEmpty()) {
                    ItemStack cur = ghostContainer.getItem(slotId);
                    if (cur.getCount() > 1) {
                        cur.shrink(1);
                    } else {
                        ghostContainer.setItem(slotId, ItemStack.EMPTY);
                    }
                } else {
                    ghostContainer.setItem(slotId, ItemStack.EMPTY);
                }
            } else {
                ItemStack copy = carried.copy();
                if (!processingMode) {
                    copy.setCount(1);
                } else if (button == 1) {
                    ItemStack cur = ghostContainer.getItem(slotId);
                    if (ItemStack.isSameItemSameComponents(cur, copy)) {
                        cur.setCount(Math.min(64, cur.getCount() + 1));
                        copy = cur;
                    } else {
                        copy.setCount(1);
                    }
                }
                ghostContainer.setItem(slotId, copy);
            }
            if (!processingMode && slotId < 9) {
                recomputeAssemblyOutput();
            }
            broadcastFullState();
            return;
        }
        super.clicked(slotId, button, clickType, p);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player p, int index) {
        if (index < 10) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == 10) {
            if (!this.moveItemStackTo(stack, 11, 47, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof PunchCardItem) {
            if (!this.moveItemStackTo(stack, 10, 11, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(@NotNull Player p) {
        super.removed(p);
        this.clearContainer(p, cardContainer);
    }

    @Override
    public boolean stillValid(@NotNull Player p) {
        ItemStack held = handheldSlotIndex == 40 ? p.getOffhandItem() : p.getInventory().getItem(handheldSlotIndex);
        return held.getItem() instanceof ProgrammerItem;
    }

    private static class GhostSlot extends Slot {
        public GhostSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(@NotNull Player player) {
            return false;
        }
    }
}
