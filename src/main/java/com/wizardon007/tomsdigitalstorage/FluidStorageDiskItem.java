package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.NotNull;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Consumer;

public class FluidStorageDiskItem extends Item {
    private final long capacityMb;

    public FluidStorageDiskItem(Properties properties, long capacityMb) {
        super(properties.stacksTo(1));
        this.capacityMb = capacityMb;
    }

    public long getCapacityMb() {
        return capacityMb;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        FluidDiskStats stats = stack.getOrDefault(
            ModDataComponents.FLUID_DISK_STATS.get(),
            new FluidDiskStats(0L, capacityMb)
        );

        if (capacityMb == Long.MAX_VALUE) {
            tooltip.accept(Component.literal("Stored: Infinite").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            NumberFormat fmt = NumberFormat.getNumberInstance(Locale.US);
            String storedBuckets = fmt.format(stats.storedMb() / 1000L);
            String capBuckets = fmt.format(capacityMb / 1000L);
            tooltip.accept(
                Component.literal("Stored: " + storedBuckets + " / " + capBuckets + " B (" + fmt.format(stats.storedMb()) + " mB)")
                    .withStyle(ChatFormatting.AQUA)
            );
        }

        DiskFilter filter = stack.get(ModDataComponents.DISK_FILTER.get());
        if (filter != null && (!filter.items().isEmpty() || filter.voidOverflow())) {
            String mode = filter.blacklist() ? "Blacklist" : "Whitelist";
            tooltip.accept(Component.literal("Filter: " + mode + " (" + filter.items().size() + " fluids)").withStyle(ChatFormatting.YELLOW));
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
