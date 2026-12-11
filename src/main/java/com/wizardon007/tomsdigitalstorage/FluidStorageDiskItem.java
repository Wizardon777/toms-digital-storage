package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Consumer;

public class FluidStorageDiskItem extends Item implements ModTooltipProvider {
    private final long capacityMb;

    public FluidStorageDiskItem(Properties properties, long capacityMb) {
        super(properties.stacksTo(1));
        this.capacityMb = capacityMb;
    }

    public long getCapacityMb() {
        return capacityMb;
    }

    public static String formatBuckets(long mb) {
        if (mb % 1000L == 0L) {
            return NumberFormat.getNumberInstance(Locale.US).format(mb / 1000L);
        }
        DecimalFormat df = (DecimalFormat) NumberFormat.getNumberInstance(Locale.US);
        df.applyPattern("#,##0.###");
        return df.format(mb / 1000.0);
    }

    @Override
    public void addModTooltip(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        FluidDiskStats stats = stack.getOrDefault(
            ModDataComponents.FLUID_DISK_STATS.get(),
            new FluidDiskStats(0L, capacityMb)
        );

        NumberFormat fmt = NumberFormat.getNumberInstance(Locale.US);
        if (capacityMb == Long.MAX_VALUE) {
            tooltip.accept(
                Component.literal("Stored: " + formatBuckets(stats.storedMb()) + " / ∞ Buckets (" + fmt.format(stats.storedMb()) + " mB)")
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
        } else {
            tooltip.accept(
                Component.literal("Stored: " + formatBuckets(stats.storedMb()) + " / " + formatBuckets(capacityMb) + " Buckets (" + fmt.format(stats.storedMb()) + " mB)")
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        DiskFilter filter = stack.get(ModDataComponents.DISK_FILTER.get());
        if (filter != null && (!filter.items().isEmpty() || filter.voidOverflow())) {
            String mode = filter.blacklist() ? "Blacklist" : "Whitelist";
            tooltip.accept(Component.literal("Filter: " + mode + " (" + filter.items().size() + " fluids)").withStyle(ChatFormatting.YELLOW));
        }

        if (flag.hasShiftDown() && stack.has(ModDataComponents.DISK_UUID.get())) {
            tooltip.accept(Component.literal("ID: " + stack.get(ModDataComponents.DISK_UUID.get()))
                .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public net.minecraft.world.item.@org.jetbrains.annotations.Nullable ItemStackTemplate getCraftingRemainder(@NotNull net.minecraft.world.item.ItemInstance item) {
        if (this.capacityMb == Long.MAX_VALUE) {
            return null;
        }
        return new net.minecraft.world.item.ItemStackTemplate(ModItems.FLUID_STORAGE_HOUSING.get());
    }
}
