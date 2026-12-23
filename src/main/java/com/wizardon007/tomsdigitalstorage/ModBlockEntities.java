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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StockKeeperBlockEntity>> STOCK_KEEPER =
        BLOCK_ENTITIES.register("stock_keeper", () -> new BlockEntityType<>(
            StockKeeperBlockEntity::new,
            Set.of(ModBlocks.STOCK_KEEPER.get())
        ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChunkLoaderBlockEntity>> CHUNK_LOADER =
            BLOCK_ENTITIES.register("chunk_loader", () -> new BlockEntityType<>(
                ChunkLoaderBlockEntity::new,
                Set.of(ModBlocks.CHUNK_LOADER.get())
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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidLevelEmitterBlockEntity>> FLUID_LEVEL_EMITTER =
        BLOCK_ENTITIES.register("fluid_level_emitter", () -> new BlockEntityType<>(
            FluidLevelEmitterBlockEntity::new, Set.of(ModBlocks.FLUID_LEVEL_EMITTER.get())
        ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidSignBlockEntity>> FLUID_SIGN =
    	    BLOCK_ENTITIES.register("fluid_sign", () -> new BlockEntityType<>(
    	        FluidSignBlockEntity::new,
    	        Set.of(ModBlocks.FLUID_SIGN.get())
    	    ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessorBlockEntity>> PROCESSOR =
    	    BLOCK_ENTITIES.register("processor", () -> new BlockEntityType<>(
    	        ProcessorBlockEntity::new,
    	        Set.of(ModBlocks.PROCESSOR.get(), ModBlocks.ADVANCED_PROCESSOR.get())
    	    ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidHopperBlockEntity>> FLUID_HOPPER =
    	    BLOCK_ENTITIES.register("fluid_inventory_hopper",
    	        () -> new BlockEntityType<>(FluidHopperBlockEntity::new, ModBlocks.FLUID_HOPPER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessingHopperBlockEntity>> PROCESSING_HOPPER = BLOCK_ENTITIES.register("processing_hopper", () -> new BlockEntityType<>(ProcessingHopperBlockEntity::new, ModBlocks.PROCESSING_HOPPER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedHopperBlockEntity>> ADVANCED_HOPPER = BLOCK_ENTITIES.register("advanced_inventory_hopper", () -> new BlockEntityType<>(AdvancedHopperBlockEntity::new, ModBlocks.ADVANCED_HOPPER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidConnectorBlockEntity>> FLUID_CONNECTOR =
    	    BLOCK_ENTITIES.register("fluid_inventory_connector",
    	        () -> new BlockEntityType<>(FluidConnectorBlockEntity::new, ModBlocks.FLUID_CONNECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidCableConnectorBlockEntity>> FLUID_CABLE_CONNECTOR =
    	    BLOCK_ENTITIES.register("fluid_inventory_cable_connector",
    	        () -> new BlockEntityType<>(FluidCableConnectorBlockEntity::new, ModBlocks.FLUID_CABLE_CONNECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NetworkEnergizerBlockEntity>> NETWORK_ENERGIZER =
        BLOCK_ENTITIES.register("network_energizer", () -> new BlockEntityType<>(NetworkEnergizerBlockEntity::new, Set.of(ModBlocks.NETWORK_ENERGIZER.get())));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<XpStorageUnitBlockEntity>> XP_STORAGE_UNIT =
        BLOCK_ENTITIES.register("xp_storage_unit", () -> new BlockEntityType<>(
            XpStorageUnitBlockEntity::new,
            Set.of(ModBlocks.XP_STORAGE_UNIT.get())
        ));
}
