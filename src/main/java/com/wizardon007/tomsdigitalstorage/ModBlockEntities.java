package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiskDriveBlockEntity>> DISK_DRIVE =
        BLOCK_ENTITIES.register("disk_drive", () -> new BlockEntityType<>(
            DiskDriveBlockEntity::new,
            Set.of(ModBlocks.DISK_DRIVE.get())
        ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiskManagerBlockEntity>> DISK_MANAGER =
    	    BLOCK_ENTITIES.register("disk_manager", () -> new BlockEntityType<>(
    	        DiskManagerBlockEntity::new,
    	        Set.of(ModBlocks.DISK_MANAGER.get())
   	    ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiskWorkbenchBlockEntity>> DISK_WORKBENCH =
            BLOCK_ENTITIES.register("disk_workbench", () -> new BlockEntityType<>(
                DiskWorkbenchBlockEntity::new,
                Set.of(ModBlocks.DISK_WORKBENCH.get())
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutocrafterBlockEntity>> AUTOCRAFTER =
    	    BLOCK_ENTITIES.register("autocrafter", () -> new BlockEntityType<>(
    	        AutocrafterBlockEntity::new,
    	        Set.of(ModBlocks.AUTOCRAFTER.get())
    	    ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WirelessConnectorBlockEntity>> WIRELESS_CONNECTOR =
            BLOCK_ENTITIES.register("wireless_connector", () -> new BlockEntityType<>(
                WirelessConnectorBlockEntity::new,
                Set.of(ModBlocks.WIRELESS_CONNECTOR.get())
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemSignBlockEntity>> ITEM_SIGN =
    	    BLOCK_ENTITIES.register("item_sign", () -> new BlockEntityType<>(
    	        ItemSignBlockEntity::new,
    	        Set.of(ModBlocks.ITEM_SIGN.get())
    	    ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidSignBlockEntity>> FLUID_SIGN =
    	    BLOCK_ENTITIES.register("fluid_sign", () -> new BlockEntityType<>(
    	        FluidSignBlockEntity::new,
    	        Set.of(ModBlocks.FLUID_SIGN.get())
    	    ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessorBlockEntity>> PROCESSOR =
    	    BLOCK_ENTITIES.register("processor", () -> new BlockEntityType<>(
    	        ProcessorBlockEntity::new,
    	        Set.of(ModBlocks.PROCESSOR.get())
    	    ));

    
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidTerminalBlockEntity>> FLUID_TERMINAL =
    	    BLOCK_ENTITIES.register("fluid_storage_terminal",
    	        () -> new BlockEntityType<>(FluidTerminalBlockEntity::new, ModBlocks.FLUID_TERMINAL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidHopperBlockEntity>> FLUID_HOPPER =
    	    BLOCK_ENTITIES.register("fluid_inventory_hopper",
    	        () -> new BlockEntityType<>(FluidHopperBlockEntity::new, ModBlocks.FLUID_HOPPER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedHopperBlockEntity>> ADVANCED_HOPPER = BLOCK_ENTITIES.register("advanced_inventory_hopper", () -> new BlockEntityType<>(AdvancedHopperBlockEntity::new, ModBlocks.ADVANCED_HOPPER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidConnectorBlockEntity>> FLUID_CONNECTOR =
    	    BLOCK_ENTITIES.register("fluid_inventory_connector",
    	        () -> new BlockEntityType<>(FluidConnectorBlockEntity::new, ModBlocks.FLUID_CONNECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidCableConnectorBlockEntity>> FLUID_CABLE_CONNECTOR =
    	    BLOCK_ENTITIES.register("fluid_inventory_cable_connector",
    	        () -> new BlockEntityType<>(FluidCableConnectorBlockEntity::new, ModBlocks.FLUID_CABLE_CONNECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<XpStorageUnitBlockEntity>> XP_STORAGE_UNIT =
        BLOCK_ENTITIES.register("xp_storage_unit", () -> new BlockEntityType<>(
            XpStorageUnitBlockEntity::new,
            Set.of(ModBlocks.XP_STORAGE_UNIT.get())
        ));
}
