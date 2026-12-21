package com.wizardon007.tomsdigitalstorage;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class JeiCompat implements IModPlugin {
    @Override
    public @NotNull Identifier getPluginUid() { return Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "jei_plugin"); }

    @Override
    public void registerRecipeTransferHandlers(@NotNull IRecipeTransferRegistration registration) {
        registration.addUniversalRecipeTransferHandler(new mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler<ProgrammerMenu>() {
            @Override public @NotNull Class<? extends ProgrammerMenu> getContainerClass() { return ProgrammerMenu.class; }
            @Override public @NotNull Optional<MenuType<ProgrammerMenu>> getMenuType() { return Optional.of(ModMenus.PROGRAMMER_MENU.get()); }
            @Override
            public @Nullable IRecipeTransferError transferRecipe(@NotNull ProgrammerMenu c, @NotNull Object recipe, @NotNull IRecipeSlotsView recipeSlots, @NotNull Player p, boolean max, boolean doTransfer) {
                if (!doTransfer) return null;
                boolean isCrafting = (recipe instanceof RecipeHolder<?> h && h.value() instanceof CraftingRecipe) || recipe instanceof CraftingRecipe;
                int maxIn = isCrafting ? 9 : ProgrammerMenu.INPUT_SLOTS;
                List<ItemStack> grid = new ArrayList<>();
                List<Integer> inCounts = new ArrayList<>();
                List<FluidStack> fluidInputs = new ArrayList<>();
                for (IRecipeSlotView slotView : recipeSlots.getSlotViews(RecipeIngredientRole.INPUT)) {
                    Optional<FluidStack> f = slotView.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK);
                    if (f.isPresent() && !f.get().isEmpty()) { fluidInputs.add(f.get().copy()); continue; }
                    if (grid.size() < maxIn) {
                        ItemStack s = slotView.getDisplayedItemStack().orElse(ItemStack.EMPTY);
                        int cnt = s.isEmpty() ? 0 : (isCrafting ? 1 : s.getCount());
                        grid.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(Math.min(64, cnt)));
                        inCounts.add(cnt);
                    }
                }
                List<ItemStack> outs = new ArrayList<>();
                List<Integer> outCounts = new ArrayList<>();
                List<FluidStack> fluidOutputs = new ArrayList<>();
                for (IRecipeSlotView slotView : recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT)) {
                    Optional<FluidStack> f = slotView.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK);
                    if (f.isPresent() && !f.get().isEmpty()) { fluidOutputs.add(f.get().copy()); continue; }
                    if (outs.size() < ProgrammerMenu.OUTPUT_SLOTS) {
                        ItemStack s = slotView.getDisplayedItemStack().orElse(ItemStack.EMPTY);
                        if (!s.isEmpty()) { outs.add(s.copyWithCount(Math.min(64, s.getCount()))); outCounts.add(s.getCount()); }
                    }
                }
                boolean hasTagAlternatives = false;
                for (IRecipeSlotView slotView : recipeSlots.getSlotViews(RecipeIngredientRole.INPUT)) {
                    if (slotView.getItemStacks().limit(2).count() > 1) { hasTagAlternatives = true; break; }
                }
                List<ChemicalAmount> chemInputs = new ArrayList<>();
                List<ChemicalAmount> chemOutputs = new ArrayList<>();
                if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                    com.wizardon007.tomsdigitalstorage.mekanism.MekanismJeiCompat.extractRecipeChemicals(recipeSlots, chemInputs, chemOutputs);
                }
                boolean proc = !isCrafting || !fluidInputs.isEmpty() || !fluidOutputs.isEmpty() || !chemInputs.isEmpty() || !chemOutputs.isEmpty() || grid.size() > 9 || outs.size() > 1;
                ProgrammerActionPayload.sendJeiTransfer(proc, grid, inCounts, outs, outCounts, fluidInputs, fluidOutputs, chemInputs, chemOutputs);
                ProgrammerActionPayload.sendToggleTagSubst(hasTagAlternatives);
                return null;
            }
        });
    }

    @Override
    public void registerRecipeCatalysts(@NotNull mezz.jei.api.registration.IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.PROCESSOR.get().asItem().getDefaultInstance());
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.ADVANCED_PROCESSOR.get().asItem().getDefaultInstance());
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModItems.PROGRAMMER.get().getDefaultInstance());
    }
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerGuiHandlers(@NotNull IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(
            (Class<com.tom.storagemod.screen.AbstractStorageTerminalScreen<?>>) (Class<?>) com.tom.storagemod.screen.AbstractStorageTerminalScreen.class,
            new mezz.jei.api.gui.handlers.IGuiContainerHandler<com.tom.storagemod.screen.AbstractStorageTerminalScreen<?>>() {
                @Override
                public @NotNull List<Rect2i> getGuiExtraAreas(@NotNull com.tom.storagemod.screen.AbstractStorageTerminalScreen<?> gui) {
                    return List.of(
                        TomsTerminalFluidOverlay.getExclusionArea(gui),
                        TomsTerminalCraftingOverlay.getExclusionArea(gui),
                        TomsTerminalProcessorOverlay.getExclusionArea(gui),
                        TomsTerminalNetworkOverlay.getExclusionArea(gui)
                    );
                }
            }
        );
        registration.addGhostIngredientHandler(StockKeeperScreen.class, new IGhostIngredientHandler<StockKeeperScreen>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(@NotNull StockKeeperScreen gui, @NotNull ITypedIngredient<I> ingredient, boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                Optional<FluidStack> optFluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK);
                Optional<ItemStack> optStack = ingredient.getIngredient(VanillaTypes.ITEM_STACK);
                if (optFluid.isEmpty() && optStack.isEmpty()) return targets;
                int left = gui.leftPos, top = gui.topPos;
                for (int i = 0; i < StockKeeperBlockEntity.SLOT_COUNT; i++) {
                    final int slotIdx = i;
                    Rect2i area = new Rect2i(left + StockKeeperScreen.SLOT_X0 + i * 18, top + StockKeeperScreen.SLOT_Y0, 18, 18);
                    targets.add(new Target<>() {
                        @Override public @NotNull Rect2i getArea() { return area; }
                        @Override public void accept(@NotNull I ing) {
                            if (optFluid.isPresent() && !optFluid.get().isEmpty()) {
                                StockKeeperSlotPayload.sendSetFluid(slotIdx, optFluid.get());
                            } else if (optStack.isPresent() && !optStack.get().isEmpty()) {
                                StockKeeperSlotPayload.sendSetItem(slotIdx, optStack.get());
                            }
                        }
                    });
                }
                return targets;
            }
            @Override public void onComplete() {}
        });
        registration.addGhostIngredientHandler(ProgrammerScreen.class, new IGhostIngredientHandler<ProgrammerScreen>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(@NotNull ProgrammerScreen gui, @NotNull ITypedIngredient<I> ingredient, boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                    targets.addAll(com.wizardon007.tomsdigitalstorage.mekanism.MekanismJeiCompat.getProgrammerChemicalTargets(gui, ingredient));
                }
                ProgrammerMenu m = gui.getMenu();
                int left = gui.leftPos, top = gui.topPos;
                Optional<FluidStack> optFluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK);
                Optional<ItemStack> optStack = ingredient.getIngredient(VanillaTypes.ITEM_STACK);
                FluidStack resolvedFluid = FluidStack.EMPTY;
                if (optFluid.isPresent() && !optFluid.get().isEmpty()) {
                    resolvedFluid = optFluid.get().copy();
                    if (resolvedFluid.getAmount() <= 0) resolvedFluid.setAmount(1000);
                }
                if (!resolvedFluid.isEmpty() && m.isProcessingMode()) {
                    final FluidStack fluidToDrop = resolvedFluid.copy();
                    for (int i = 0; i < 9; i++) {
                        final int visIdx = i;
                        Rect2i area = new Rect2i(left + ProgrammerScreen.getUnifiedSlotX(false, i), top + ProgrammerScreen.getUnifiedSlotY(false, i), 18, 18);
                        targets.add(new Target<>() {
                            @Override public @NotNull Rect2i getArea() { return area; }
                            @Override public void accept(@NotNull I ing) { ProgrammerActionPayload.sendSetFluidSlot(false, m.getScrollRow() * 3 + visIdx, fluidToDrop.copy()); }
                        });
                    }
                    for (int i = 0; i < ProgrammerMenu.OUTPUT_SLOTS; i++) {
                        final int idx = i;
                        Rect2i area = new Rect2i(left + ProgrammerScreen.getUnifiedSlotX(true, i), top + ProgrammerScreen.getUnifiedSlotY(true, i), 18, 18);
                        targets.add(new Target<>() {
                            @Override public @NotNull Rect2i getArea() { return area; }
                            @Override public void accept(@NotNull I ing) { ProgrammerActionPayload.sendSetFluidSlot(true, idx, fluidToDrop.copy()); }
                        });
                    }
                }
                if (optStack.isEmpty() || optStack.get().isEmpty()) return targets;
                ItemStack dropped = optStack.get().copyWithCount(1);
                for (int i = 0; i < 9; i++) {
                    final int visIdx = i;
                    int sx = 18 + (i % 3) * 18;
                    int sy = 22 + (i / 3) * 18;
                    Rect2i area = new Rect2i(left + sx - 1, top + sy - 1, 18, 18);
                    targets.add(new Target<>() {
@Override public @NotNull Rect2i getArea() { return area; }
@Override public void accept(@NotNull I ing) {
sendGhostItemDrop(m, m.isProcessingMode() ? (m.getScrollRow() * 3 + visIdx) : visIdx, dropped);
}
});
}
                int outCount = m.isProcessingMode() ? ProgrammerMenu.OUTPUT_SLOTS : 1;
                for (int i = 0; i < outCount; i++) {
                    final int idx = 81 + i;
                    int sx = m.isProcessingMode() ? 110 : 102;
                    int sy = m.isProcessingMode() ? (22 + i * 18) : 40;
                    Rect2i area = new Rect2i(left + sx - 1, top + sy - 1, 18, 18);
                    targets.add(new Target<>() {
                        @Override public @NotNull Rect2i getArea() { return area; }
                        @Override public void accept(@NotNull I ing) {
                            sendGhostItemDrop(m, idx, dropped);
                        }
                    });
                }
                return targets;
            }
            @Override public void onComplete() {}
        });

        registration.addGhostIngredientHandler(AdvancedHopperScreen.class, new IGhostIngredientHandler<AdvancedHopperScreen>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(
                @NotNull AdvancedHopperScreen gui,
                @NotNull ITypedIngredient<I> ingredient,
                boolean doStart
            ) {
                List<Target<I>> targets = new ArrayList<>();
                Optional<ItemStack> optStack = ingredient.getIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK);
                if (optStack.isEmpty() || optStack.get().isEmpty()) {
                    return targets;
                }
                ItemStack dropped = optStack.get().copyWithCount(1);
                int left = gui.leftPos;
                int top = gui.topPos;

                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        final int slotIdx = r * 3 + c;
                        Rect2i area = new Rect2i(left + 18 + c * 18, top + 22 + r * 18, 18, 18);
                        targets.add(new Target<>() {
                            @Override
                            public @NotNull Rect2i getArea() {
                                return area;
                            }

                            @Override
                            public void accept(@NotNull I ing) {
                                SetAdvancedHopperFilterPayload.sendToServer(slotIdx, dropped.copy());
                            }
                        });
                    }
                }
                return targets;
            }

            @Override
            public void onComplete() {}
        });

        registration.addGuiContainerHandler(FluidLevelEmitterScreen.class, new mezz.jei.api.gui.handlers.IGuiContainerHandler<FluidLevelEmitterScreen>() {
            @Override
            public @NotNull List<Rect2i> getGuiExtraAreas(@NotNull FluidLevelEmitterScreen gui) {
                return List.of(new Rect2i(gui.leftPos - 18, gui.topPos + 20, 18, 18));
            }
        });
        registration.addGhostIngredientHandler(FluidLevelEmitterScreen.class, new IGhostIngredientHandler<FluidLevelEmitterScreen>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(@NotNull FluidLevelEmitterScreen gui, @NotNull ITypedIngredient<I> ingredient, boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                Fluid resolved = Fluids.EMPTY;
                Optional<FluidStack> optFluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK);
                if (optFluid.isPresent() && !optFluid.get().isEmpty()) {
                    resolved = optFluid.get().getFluid();
                } else {
                    Optional<ItemStack> optStack = ingredient.getIngredient(VanillaTypes.ITEM_STACK);
                    if (optStack.isPresent() && !optStack.get().isEmpty()) {
                        resolved = FluidHopperBlockEntity.extractFluidFromFilterItem(optStack.get());
                    }
                }
                if (resolved == null || resolved == Fluids.EMPTY) return targets;
                final String fluidId = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(resolved).toString();
                Rect2i area = new Rect2i(gui.leftPos + 42, gui.topPos + 37, 18, 18);
                targets.add(new Target<>() {
                    @Override public @NotNull Rect2i getArea() { return area; }
                    @Override public void accept(@NotNull I ing) {
                        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                            new SetFluidLevelEmitterPayload(gui.getMenu().getBlockEntity().getBlockPos(), fluidId, -1L)
                        );
                    }
                });
                return targets;
            }
            @Override public void onComplete() {}
        });
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            com.wizardon007.tomsdigitalstorage.mekanism.MekanismJeiCompat.registerChemicalHopperGhostHandler(registration);
        }
        registration.addGhostIngredientHandler(FluidHopperScreen.class, new IGhostIngredientHandler<FluidHopperScreen>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(
                @NotNull FluidHopperScreen gui,
                @NotNull ITypedIngredient<I> ingredient,
                boolean doStart
            ) {
                List<Target<I>> targets = new ArrayList<>();
                ItemStack resolved = ItemStack.EMPTY;

                Optional<ItemStack> optStack = ingredient.getIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK);
                if (optStack.isPresent() && !optStack.get().isEmpty()) {
                    resolved = FluidHopperBlockEntity.normalizeFilterStack(optStack.get());
                }
                if (resolved.isEmpty()) {
                    Optional<net.neoforged.neoforge.fluids.FluidStack> optFluid =
                        ingredient.getIngredient(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK);
                    if (optFluid.isPresent() && !optFluid.get().isEmpty()) {
                        net.minecraft.world.level.material.Fluid fluid = optFluid.get().getFluid();
                        if (net.neoforged.neoforge.common.NeoForgeMod.MILK.isBound() && fluid.isSame(net.neoforged.neoforge.common.NeoForgeMod.MILK.get())) {
                            resolved = new ItemStack(net.minecraft.world.item.Items.MILK_BUCKET);
                        } else {
                            resolved = fluid.getBucket().getDefaultInstance();
                        }
                    }
                }
                if (resolved.isEmpty()) {
                    return targets;
                }

                final ItemStack dropped = resolved.copyWithCount(1);
                int left = gui.leftPos;
                int top = gui.topPos;

                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        final int slotIdx = r * 3 + c;
                        Rect2i area = new Rect2i(left + 18 + c * 18, top + 22 + r * 18, 18, 18);
                        targets.add(new Target<>() {
                            @Override
                            public @NotNull Rect2i getArea() {
                                return area;
                            }

                            @Override
                            public void accept(@NotNull I ing) {
                                SetFluidHopperFilterPayload.sendToServer(slotIdx, dropped.copy());
                            }
                        });
                    }
                }
                return targets;
            }

            @Override
            public void onComplete() {}
        });
    }

    private static void sendGhostItemDrop(ProgrammerMenu m, int targetSlot, ItemStack dropped) {
        boolean isOut = targetSlot >= 81;
        int localIdx = isOut ? (targetSlot - 81) : targetSlot;
        ProgrammerActionPayload.sendSetGhostItem(isOut, localIdx, dropped.copyWithCount(1));
    }
}
