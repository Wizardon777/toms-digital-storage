package com.wizardon007.tomsdigitalstorage;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class JeiCompat implements IModPlugin {
    @Override
    public @NotNull Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "jei_plugin");
    }

    @Override
    public void registerRecipeTransferHandlers(@NotNull IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new IRecipeTransferHandler<AutocrafterMenu, RecipeHolder<CraftingRecipe>>() {
            @Override
            public @NotNull Class<? extends AutocrafterMenu> getContainerClass() {
                return AutocrafterMenu.class;
            }

            @Override
            public @NotNull Optional<MenuType<AutocrafterMenu>> getMenuType() {
                return Optional.of(ModMenus.AUTOCRAFTER_MENU.get());
            }

            @Override
            public @NotNull IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
                return RecipeTypes.CRAFTING;
            }

            @Override
            public @Nullable IRecipeTransferError transferRecipe(
                @NotNull AutocrafterMenu container,
                @NotNull RecipeHolder<CraftingRecipe> recipe,
                @NotNull IRecipeSlotsView recipeSlots,
                @NotNull Player player,
                boolean maxTransfer,
                boolean doTransfer
            ) {
                if (!doTransfer) {
                    return null;
                }
                List<IRecipeSlotView> inputSlots = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
                List<ItemStack> grid = new ArrayList<>(9);
                for (int i = 0; i < 9; i++) {
                    ItemStack chosen = ItemStack.EMPTY;
                    if (i < inputSlots.size()) {
                        Optional<ItemStack> displayed = inputSlots.get(i).getDisplayedItemStack();
                        if (displayed.isPresent() && !displayed.get().isEmpty()) {
                            chosen = displayed.get().copyWithCount(1);
                        }
                    }
                    grid.add(chosen);
                }
                SetAutocrafterPatternPayload.sendToServer(grid);
                return null;
            }
        }, RecipeTypes.CRAFTING);

        registration.addUniversalRecipeTransferHandler(new mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler<ProgrammerMenu>() {
            @Override
            public @NotNull Class<? extends ProgrammerMenu> getContainerClass() {
                return ProgrammerMenu.class;
            }

            @Override
            public @NotNull Optional<MenuType<ProgrammerMenu>> getMenuType() {
                return Optional.of(ModMenus.PROGRAMMER_MENU.get());
            }

            @Override
            public @Nullable IRecipeTransferError transferRecipe(
                @NotNull ProgrammerMenu container,
                @NotNull Object recipe,
                @NotNull IRecipeSlotsView recipeSlots,
                @NotNull Player player,
                boolean maxTransfer,
                boolean doTransfer
            ) {
                if (!doTransfer) {
                    return null;
                }
                boolean isCrafting = (recipe instanceof RecipeHolder<?> holder && holder.value() instanceof CraftingRecipe)
                || recipe instanceof CraftingRecipe;

                List<IRecipeSlotView> inputSlots = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
                List<ItemStack> grid = new ArrayList<>(9);
                for (int i = 0; i < 9; i++) {
                    ItemStack chosen = ItemStack.EMPTY;
                    if (i < inputSlots.size()) {
                        Optional<ItemStack> displayed = inputSlots.get(i).getDisplayedItemStack();
                        if (displayed.isPresent() && !displayed.get().isEmpty()) {
                            chosen = isCrafting ? displayed.get().copyWithCount(1) : displayed.get().copy();
                        }
                    }
                    grid.add(chosen);
                }

                ItemStack outStack = ItemStack.EMPTY;
                List<IRecipeSlotView> outputSlots = recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT);
                if (!outputSlots.isEmpty()) {
                    Optional<ItemStack> displayedOut = outputSlots.get(0).getDisplayedItemStack();
                    if (displayedOut.isPresent() && !displayedOut.get().isEmpty()) {
                        outStack = displayedOut.get().copy();
                    }
                }

                ProgrammerActionPayload.sendJeiTransfer(!isCrafting, grid, outStack);
                return null;
            }
        });
    }


    @Override
    public void registerRecipeCatalysts(@NotNull mezz.jei.api.registration.IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.PROCESSOR.get().asItem().getDefaultInstance());
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModItems.PROGRAMMER.get().getDefaultInstance());
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.AUTOCRAFTER.get().asItem().getDefaultInstance());
    }

    @Override
    public void registerGuiHandlers(@NotNull IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(ProgrammerScreen.class, new IGhostIngredientHandler<ProgrammerScreen>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(
                @NotNull ProgrammerScreen gui,
                @NotNull ITypedIngredient<I> ingredient,
                boolean doStart
            ) {
                List<Target<I>> targets = new ArrayList<>();
                Optional<ItemStack> optStack = ingredient.getIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK);
                if (optStack.isEmpty() || optStack.get().isEmpty()) {
                    return targets;
                }
                ItemStack dropped = optStack.get().copyWithCount(1);
                int left = gui.getGuiLeft();
                int top = gui.getGuiTop();

                // 3x3 Ghost Pattern Grid (Slots 0..8)
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        final int slotIdx = r * 3 + c;
                        Rect2i area = new Rect2i(left + 25 + c * 18, top + 19 + r * 18, 18, 18);
                        targets.add(new Target<>() {
                            @Override
                            public @NotNull Rect2i getArea() {
                                return area;
                            }

                            @Override
                            public void accept(@NotNull I ing) {
                                ProgrammerMenu menu = gui.getMenu();
                                List<ItemStack> grid = new ArrayList<>(9);
                                for (int i = 0; i < 9; i++) {
                                    grid.add(i == slotIdx ? dropped.copy() : menu.getSlot(i).getItem().copy());
                                }
                                ItemStack out = menu.getSlot(9).getItem().copy();
                                ProgrammerActionPayload.sendJeiTransfer(menu.isProcessingMode(), grid, out);
                            }
                        });
                    }
                }

                // Output Ghost Slot (Slot 9)
                Rect2i outArea = new Rect2i(left + 115, top + 37, 18, 18);
                targets.add(new Target<>() {
                    @Override
                    public @NotNull Rect2i getArea() {
                        return outArea;
                    }

                    @Override
                    public void accept(@NotNull I ing) {
                        ProgrammerMenu menu = gui.getMenu();
                        List<ItemStack> grid = new ArrayList<>(9);
                        for (int i = 0; i < 9; i++) {
                            grid.add(menu.getSlot(i).getItem().copy());
                        }
                        ProgrammerActionPayload.sendJeiTransfer(menu.isProcessingMode(), grid, dropped.copy());
                    }
                });

                return targets;
            }

            @Override
            public void onComplete() {}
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
                int left = gui.getGuiLeft();
                int top = gui.getGuiTop();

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
                int left = gui.getGuiLeft();
                int top = gui.getGuiTop();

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
}
