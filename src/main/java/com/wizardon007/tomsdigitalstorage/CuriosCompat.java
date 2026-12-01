package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

public final class CuriosCompat {
    private CuriosCompat() {}

    public static boolean hasEquippedTerminal(LivingEntity entity) {
        return !getEquippedTerminal(entity).isEmpty();
    }

    public static ItemStack getEquippedTerminal(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
            .map(handler -> {
                for (ICurioStacksHandler stacksHandler : handler.getCurios().values()) {
                    var stacks = stacksHandler.getStacks();
                    for (int i = 0; i < stacks.getSlots(); i++) {
                        ItemStack s = stacks.getStackInSlot(i);
                        if (s.getItem() instanceof PortableTerminalItem) {
                            return s;
                        }
                    }
                }
                return ItemStack.EMPTY;
            })
            .orElse(ItemStack.EMPTY);
    }
    public static void registerCurioItem() {
        top.theillusivec4.curios.api.CuriosApi.registerCurio(
            ModItems.PORTABLE_TERMINAL.get(),
            new top.theillusivec4.curios.api.type.capability.ICurioItem() {}
        );
    }
    public static void registerCurioRenderer() {
        top.theillusivec4.curios.api.client.CuriosRendererRegistry.register(
            ModItems.PORTABLE_TERMINAL.get(),
            PortableBackpackRenderer::new
        );
    }
}
