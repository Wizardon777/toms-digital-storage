package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class PortableTerminalItem extends Item {
    public PortableTerminalItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            int slotIndex = (hand == InteractionHand.MAIN_HAND) ? player.getInventory().getSelectedSlot() : 40;
            serverPlayer.openMenu(
                new SimpleMenuProvider(
                    (id, inv, _) -> new PortableTerminalMenu(id, inv, slotIndex),
                    held.getHoverName()
                ),
                buf -> buf.writeInt(slotIndex)
            );
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        ItemContainerContents contents = stack.getOrDefault(ModDataComponents.HELD_DISK.get(), ItemContainerContents.EMPTY);
        ItemStack disk = contents.getSlots() > 0 ? contents.getStackInSlot(0) : ItemStack.EMPTY;

        if (disk.isEmpty()) {
            tooltip.accept(Component.literal("No Disk Inserted").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.accept(Component.literal("Disk: ").withStyle(ChatFormatting.GRAY)
                .append(disk.getHoverName().copy().withStyle(ChatFormatting.AQUA)));
            DiskStats stats = disk.get(ModDataComponents.DISK_STATS.get());
            if (stats != null) {
                String cap = stats.capacity() == Integer.MAX_VALUE ? "∞" : String.format("%,d", stats.capacity());
                tooltip.accept(Component.translatable("tooltip.tomsdigitalstorage.stored",
                    String.format("%,d", stats.storedCount()), cap).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
