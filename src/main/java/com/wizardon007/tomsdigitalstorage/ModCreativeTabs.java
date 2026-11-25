package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DIGITAL_STORAGE_TAB =
        CREATIVE_MODE_TABS.register("digital_storage", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + TomsDigitalStorageAddon.MOD_ID + ".digital_storage"))
            .icon(() -> new ItemStack(ModBlocks.DISK_DRIVE.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModBlocks.DISK_DRIVE.get());
                output.accept(ModBlocks.DISK_MANAGER.get());
                output.accept(ModBlocks.DISK_WORKBENCH.get());
            	output.accept(ModItems.SILICON.get());
            	output.accept(ModItems.STORAGE_HOUSING.get());
                output.accept(ModItems.PART_1K.get());
                output.accept(ModItems.PART_4K.get());
                output.accept(ModItems.PART_16K.get());
                output.accept(ModItems.PART_64K.get());
                output.accept(ModItems.DISK_1K.get());
                output.accept(ModItems.DISK_4K.get());
                output.accept(ModItems.DISK_16K.get());
                output.accept(ModItems.DISK_64K.get());
                output.accept(ModItems.DISK_CREATIVE.get());
                })
            .build()
        );
}
