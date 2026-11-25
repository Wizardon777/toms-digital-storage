package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class StorageDiskItem extends Item {
    private final DiskTier tier;
    private final Supplier<Item> storagePart;

    public StorageDiskItem(DiskTier tier, Supplier<Item> storagePart, Properties properties) {
        super(properties.stacksTo(1));
        this.tier = tier;
        this.storagePart = storagePart;
    }

    public int getCapacity() {
        return tier.getCapacity();
    }

    public Item getStoragePart() {
        return storagePart.get();
    }

    @Override
    public ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        DiskStats stats = instance.get(ModDataComponents.DISK_STATS.get());
        if (stats == null || stats.storedCount() == 0) {
            return new ItemStackTemplate(ModItems.STORAGE_HOUSING.get());
        }
        if (storagePart == null) return null;
        return null;
    }    
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        DiskStats stats = stack.getOrDefault(
            ModDataComponents.DISK_STATS.get(),
            new DiskStats(0, tier.getCapacity())
        );

        String capText = stats.capacity() == Integer.MAX_VALUE
            ? "∞"
            : String.format("%,d", stats.capacity());

        tooltip.accept(Component.translatable(
            "tooltip.tomsdigitalstorage.stored",
            String.format("%,d", stats.storedCount()),
            capText
        ).withStyle(ChatFormatting.GRAY));

        DiskFilter filter = stack.get(ModDataComponents.DISK_FILTER.get());
        if (filter != null && !filter.items().isEmpty()) {
            String mode = filter.blacklist() ? "Blacklist" : "Whitelist";
            String voidTag = filter.voidOverflow() ? " [Void]" : "";
            tooltip.accept(Component.literal("Filter: " + mode + " (" + filter.items().size() + ")" + voidTag)
                .withStyle(ChatFormatting.AQUA));
        }

        if (flag.hasShiftDown() && stack.has(ModDataComponents.DISK_UUID.get())) {
            tooltip.accept(Component.literal("ID: " + stack.get(ModDataComponents.DISK_UUID.get()))
                .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public @NotNull InteractionResult use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (storagePart != null && player.isShiftKeyDown()) {
            DiskStats stats = stack.get(ModDataComponents.DISK_STATS.get());
            if (stats == null || stats.storedCount() == 0) {
                if (!level.isClientSide()) {
                    player.setItemInHand(hand, new ItemStack(ModItems.STORAGE_HOUSING.get()));
                    ItemStack partStack = new ItemStack(storagePart.get());
                    if (!player.getInventory().add(partStack)) {
                        player.drop(partStack, false);
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }
}
