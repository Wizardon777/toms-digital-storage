package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class OverclockUpgradeItem extends Item {
    public OverclockUpgradeItem(Properties properties) {
        super(properties.stacksTo(4));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.accept(Component.literal("Increases Processor crafting speed (up to 4)").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Interval: 20t → 15t → 10t → 5t → 2t").withStyle(ChatFormatting.AQUA));
    }
}
