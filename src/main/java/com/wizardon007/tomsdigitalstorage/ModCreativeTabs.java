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
            .displayItems((_, output) -> {
                output.accept(ModBlocks.DISK_DRIVE.get());
                output.accept(ModBlocks.DISK_MANAGER.get());
                output.accept(ModBlocks.DISK_WORKBENCH.get());
                output.accept(ModItems.STOCK_KEEPER_ITEM.get());
                output.accept(ModItems.WIRELESS_CONNECTOR_ITEM.get());
                output.accept(ModItems.CHUNK_LOADER_ITEM.get());
                output.accept(ModItems.FLUID_CONNECTOR_ITEM.get());
                output.accept(ModBlocks.PROCESSOR.get());
                output.accept(ModBlocks.ADVANCED_PROCESSOR.get());
                output.accept(ModItems.XP_STORAGE_UNIT_ITEM.get());
                output.accept(ModFluids.LIQUID_XP_BUCKET.get());
                output.accept(ModItems.FLUID_HOPPER_ITEM.get()); output.accept(ModItems.ADVANCED_HOPPER_ITEM.get()); output.accept(ModItems.PROCESSING_HOPPER_ITEM.get());
                output.accept(ModItems.FLUID_CABLE_CONNECTOR_ITEM.get());
                output.accept(ModItems.ITEM_SIGN_ITEM.get());
                output.accept(ModItems.FLUID_SIGN_ITEM.get());
                output.accept(ModItems.FLUID_LEVEL_EMITTER_ITEM.get());
            	output.accept(ModItems.SILICON.get());
                output.accept(ModItems.PART_1K.get());
                output.accept(ModItems.PART_4K.get());
                output.accept(ModItems.PART_16K.get());
                output.accept(ModItems.PART_64K.get());
                output.accept(ModItems.PART_256K.get());
                output.accept(ModItems.PART_1024K.get());
            	output.accept(ModItems.STORAGE_HOUSING.get());
            	output.accept(ModItems.DISK_1K.get());
                output.accept(ModItems.DISK_4K.get());
                output.accept(ModItems.DISK_16K.get());
                output.accept(ModItems.DISK_64K.get());
                output.accept(ModItems.DISK_256K.get());
                output.accept(ModItems.DISK_1024K.get());
                output.accept(ModItems.DISK_CREATIVE.get());
                output.accept(ModItems.FLUID_STORAGE_HOUSING.get());
                output.accept(ModItems.FLUID_DISK_1K.get());
                output.accept(ModItems.FLUID_DISK_4K.get());
                output.accept(ModItems.FLUID_DISK_16K.get());
                output.accept(ModItems.FLUID_DISK_64K.get());
                output.accept(ModItems.FLUID_DISK_256K.get());
                output.accept(ModItems.FLUID_DISK_1024K.get());
                output.accept(ModItems.CREATIVE_FLUID_DISK.get());
                if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                    com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.addCreativeItems(output);
                }
                if (net.neoforged.fml.ModList.get().isLoaded("replication")) {
                    com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.addCreativeItems(output);
                }
                output.accept(ModItems.PORTABLE_TERMINAL.get());
                output.accept(ModItems.PROGRAMMER.get());
                output.accept(ModItems.PUNCH_CARD.get());
                output.accept(ModItems.AUTO_PICKUP_UPGRADE.get());
                output.accept(ModItems.OVERCLOCK_UPGRADE.get());
                output.accept(ModItems.PARALLEL_UPGRADE.get());
                output.accept(ModItems.INDUCTION_CARD.get());
                output.accept(ModItems.NETWORK_ENERGIZER.get());
                
               })
            .build()
        );
}
