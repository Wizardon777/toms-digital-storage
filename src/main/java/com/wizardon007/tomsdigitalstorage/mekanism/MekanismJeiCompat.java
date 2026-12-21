package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class MekanismJeiCompat {
    private MekanismJeiCompat() {}

    public static @Nullable ChemicalAmount extractChemical(Object rawIngredient) {
        if (rawIngredient instanceof ChemicalStack chemStack && !chemStack.isEmpty()) {
            Identifier key = MekanismAPI.CHEMICAL_REGISTRY.getKey(chemStack.getChemical());
            if (key != null && !key.equals(MekanismAPI.EMPTY_CHEMICAL_KEY.identifier())) {
                return new ChemicalAmount(key.toString(), Math.max(1L, chemStack.amount()));
            }
        }
        return null;
    }

    public static void extractRecipeChemicals(IRecipeSlotsView recipeSlots, List<ChemicalAmount> chemInputs, List<ChemicalAmount> chemOutputs) {
        for (IRecipeSlotView slotView : recipeSlots.getSlotViews(RecipeIngredientRole.INPUT)) {
            slotView.getDisplayedIngredient().ifPresent(typed -> {
                ChemicalAmount ca = extractChemical(typed.getIngredient());
                if (ca != null && !ca.isEmpty()) chemInputs.add(ca);
            });
        }
        for (IRecipeSlotView slotView : recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT)) {
            slotView.getDisplayedIngredient().ifPresent(typed -> {
                ChemicalAmount ca = extractChemical(typed.getIngredient());
                if (ca != null && !ca.isEmpty()) chemOutputs.add(ca);
            });
        }
    }

    public static <I> List<IGhostIngredientHandler.Target<I>> getProgrammerChemicalTargets(ProgrammerScreen gui, ITypedIngredient<I> ingredient) {
        List<IGhostIngredientHandler.Target<I>> targets = new ArrayList<>();
        ChemicalAmount ca = extractChemical(ingredient.getIngredient());
        if (ca == null || ca.isEmpty()) return targets;
        final ChemicalAmount dropped = new ChemicalAmount(ca.chemicalId(), ca.amount() > 0 ? ca.amount() : 1000L);
        ProgrammerMenu m = gui.getMenu();
        int left = gui.leftPos, top = gui.topPos;
        for (int i = 0; i < 9; i++) {
            final int visIdx = i;
            Rect2i area = new Rect2i(left + ProgrammerScreen.getUnifiedSlotX(false, i), top + ProgrammerScreen.getUnifiedSlotY(false, i), 18, 18);
            targets.add(new IGhostIngredientHandler.Target<>() {
                @Override public @NotNull Rect2i getArea() { return area; }
                @Override public void accept(@NotNull I ing) {
                    ProgrammerActionPayload.sendSetChemicalSlot(false, m.getScrollRow() * 3 + visIdx, dropped.copy());
                }
            });
        }
        for (int i = 0; i < ProgrammerMenu.OUTPUT_SLOTS; i++) {
            final int idx = i;
            Rect2i area = new Rect2i(left + ProgrammerScreen.getUnifiedSlotX(true, i), top + ProgrammerScreen.getUnifiedSlotY(true, i), 18, 18);
            targets.add(new IGhostIngredientHandler.Target<>() {
                @Override public @NotNull Rect2i getArea() { return area; }
                @Override public void accept(@NotNull I ing) {
                    ProgrammerActionPayload.sendSetChemicalSlot(true, idx, dropped.copy());
                }
            });
        }
        return targets;
    }

    public static void registerChemicalHopperGhostHandler(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(ChemicalHopperScreen.class, new IGhostIngredientHandler<>() {
            @Override
            public <I> @NotNull List<Target<I>> getTargetsTyped(@NotNull ChemicalHopperScreen gui, @NotNull ITypedIngredient<I> ingredient, boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                Identifier resolved = null;
                ChemicalAmount ca = extractChemical(ingredient.getIngredient());
                if (ca != null && ca.getIdentifier() != null) {
                    resolved = ca.getIdentifier();
                }
                if (resolved == null) {
                    Optional<ItemStack> optStack = ingredient.getIngredient(VanillaTypes.ITEM_STACK);
                    if (optStack.isPresent() && !optStack.get().isEmpty()) {
                        resolved = MekanismChemicalHelper.getFirstChemicalIdInItem(optStack.get());
                    }
                }
                if (resolved == null) return targets;
                final String chemIdStr = resolved.toString();
                int left = gui.leftPos, top = gui.topPos;
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        final int slotIdx = r * 3 + c;
                        Rect2i area = new Rect2i(left + 17 + c * 18, top + 21 + r * 18, 18, 18);
                        targets.add(new Target<>() {
                            @Override public @NotNull Rect2i getArea() { return area; }
                            @Override public void accept(@NotNull I ing) {
                                ClientPacketDistributor.sendToServer(new SetChemicalHopperFilterPayload(slotIdx, chemIdStr));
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
