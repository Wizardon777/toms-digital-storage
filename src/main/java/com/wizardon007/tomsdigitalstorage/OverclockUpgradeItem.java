package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class OverclockUpgradeItem extends Item implements ModTooltipProvider {
    public OverclockUpgradeItem(Properties properties) {
        super(properties.stacksTo(4));
    }

    @Override
    public void addModTooltip(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.accept(Component.literal("Increases Processor crafting speed (up to 4)").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Processor: 20t → 15t → 10t → 5t → 2t").withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.literal("Disk Manager: 1x → 2x → 4x → 8x → 16x speed").withStyle(ChatFormatting.GREEN));
    }
}
