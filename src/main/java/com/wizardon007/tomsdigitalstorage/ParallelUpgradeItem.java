package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class ParallelUpgradeItem extends Item implements ModTooltipProvider {
    public ParallelUpgradeItem(Properties properties) {
        super(properties.stacksTo(4));
    }

    @Override
    public void addModTooltip(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.accept(Component.literal("Processes multiple batches per craft cycle (up to 4)").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Parallelism: 1x -> 2x -> 3x -> 4x -> 5x batches").withStyle(ChatFormatting.AQUA));
    }
}
