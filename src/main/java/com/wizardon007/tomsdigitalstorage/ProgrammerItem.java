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
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class ProgrammerItem extends Item {
    public ProgrammerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public @NotNull InteractionResult use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            int slotIndex = (hand == InteractionHand.MAIN_HAND) ? player.getInventory().getSelectedSlot() : 40;
            serverPlayer.openMenu(
                new SimpleMenuProvider(
                    (id, inv, _) -> new ProgrammerMenu(id, inv, slotIndex),
                    held.getHoverName()
                ),
                buf -> buf.writeInt(slotIndex)
            );
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.accept(Component.literal("Encodes Assembly & Processing Punch Cards").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.literal("Supports JEI recipe transfer & manual setup").withStyle(ChatFormatting.DARK_GRAY));
    }
}
