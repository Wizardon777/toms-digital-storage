package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public class PunchCardItem extends Item implements ModTooltipProvider {
    public PunchCardItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        PunchCardData data = stack.get(ModDataComponents.PUNCH_CARD_DATA.get());
        return data != null && data.isEncoded();
    }

    @Override
    public @NotNull InteractionResult use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        PunchCardData data = held.get(ModDataComponents.PUNCH_CARD_DATA.get());
        if (player.isShiftKeyDown() && data != null && data.isEncoded()) {
            if (!level.isClientSide()) {
                held.remove(ModDataComponents.PUNCH_CARD_DATA.get());
                level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 0.9f);
                player.sendSystemMessage(Component.literal("Punch Card cleared"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void addModTooltip(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        PunchCardData data = stack.get(ModDataComponents.PUNCH_CARD_DATA.get());
        if (data == null || !data.isEncoded()) {
            tooltip.accept(Component.literal("Blank Punch Card").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.accept(Component.literal("Encode in a Handheld Programmer").withStyle(ChatFormatting.GRAY));
            return;
        }

        tooltip.accept(Component.literal("Mode: ").withStyle(ChatFormatting.GRAY)
            .append(data.processing()
                ? Component.literal("Processing").withStyle(ChatFormatting.GOLD)
                : Component.literal("Assembly").withStyle(ChatFormatting.AQUA)));
        if (data.allowTagSubstitution()) {
            tooltip.accept(Component.literal("Tag Substitution: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("Enabled (#)").withStyle(ChatFormatting.GREEN)));
        }

        for (ItemStack out : data.condensedOutputs()) {
            tooltip.accept(Component.literal("Output: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(out.getCount() + "x ").withStyle(ChatFormatting.WHITE))
                .append(out.getHoverName().copy().withStyle(ChatFormatting.GREEN)));
        }
        for (FluidStack fOut : data.condensedFluidOutputs()) {
            tooltip.accept(Component.literal("Fluid Out: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(fOut.getAmount() + " mB ").withStyle(ChatFormatting.WHITE))
                .append(fOut.getHoverName().copy().withStyle(ChatFormatting.AQUA)));
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < data.inputs().size(); i++) {
            ItemStack in = data.inputs().get(i);
            if (in.isEmpty()) continue;
            int amt = data.getInputCount(i);
            String tag = data.getInputTag(i);
            String label = !tag.isEmpty() ? ("#" + tag) : in.getHoverName().getString();
            counts.merge(label, amt, Integer::sum);
        }
        for (ChemicalAmount cOut : data.condensedChemicalOutputs()) {
            tooltip.accept(Component.literal("Chem Out: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(cOut.amount() + " mB ").withStyle(ChatFormatting.WHITE))
                .append(cOut.getDisplayName().copy().withStyle(ChatFormatting.LIGHT_PURPLE)));
        }
        var fluidIns = data.condensedFluidInputs();
        var chemIns = data.condensedChemicalInputs();
        if (!counts.isEmpty() || !fluidIns.isEmpty() || !chemIns.isEmpty()) {
            tooltip.accept(Component.literal("Inputs:").withStyle(ChatFormatting.GRAY));
            for (var entry : counts.entrySet()) {
                tooltip.accept(Component.literal("  " + entry.getValue() + "x " + entry.getKey()).withStyle(ChatFormatting.DARK_AQUA));
            }
            for (FluidStack fIn : fluidIns) {
                tooltip.accept(Component.literal("  " + fIn.getAmount() + " mB " + fIn.getHoverName().getString()).withStyle(ChatFormatting.BLUE));
            }
            for (ChemicalAmount cIn : chemIns) {
                tooltip.accept(Component.literal("  " + cIn.amount() + " mB " + cIn.getDisplayName().getString()).withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
        tooltip.accept(Component.literal("Shift + Right-Click to clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
