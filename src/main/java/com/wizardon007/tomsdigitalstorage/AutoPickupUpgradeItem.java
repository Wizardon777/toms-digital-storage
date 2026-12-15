package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class AutoPickupUpgradeItem extends Item implements ModTooltipProvider {
    public AutoPickupUpgradeItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void addModTooltip(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.accept(Component.literal("Install in Portable Storage Disk Terminal").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Auto-collects picked-up items already stored on the disk").withStyle(ChatFormatting.DARK_AQUA));
        tooltip.accept(Component.literal("Install in XP Storage Unit").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Collects XP orbs in a 5x5x5 area").withStyle(ChatFormatting.DARK_AQUA));
        tooltip.accept(Component.literal("Install in Advanced Inventory Hopper").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Collects dropped items in a 5x5x5 area").withStyle(ChatFormatting.DARK_AQUA));
    }
}
