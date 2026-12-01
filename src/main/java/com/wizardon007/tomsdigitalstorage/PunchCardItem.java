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
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public class PunchCardItem extends Item {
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
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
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

        tooltip.accept(Component.literal("Output: ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal(data.output().getCount() + "x ").withStyle(ChatFormatting.WHITE))
            .append(data.output().getHoverName().copy().withStyle(ChatFormatting.GREEN)));

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (ItemStack in : data.inputs()) {
            if (!in.isEmpty()) {
                counts.merge(in.getHoverName().getString(), in.getCount(), Integer::sum);
            }
        }
        if (!counts.isEmpty()) {
            tooltip.accept(Component.literal("Inputs:").withStyle(ChatFormatting.GRAY));
            for (var entry : counts.entrySet()) {
                tooltip.accept(Component.literal("  " + entry.getValue() + "x " + entry.getKey()).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        tooltip.accept(Component.literal("Shift + Right-Click to clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
