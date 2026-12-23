package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
        DeferredRegister.createBlocks(TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredBlock<DiskDriveBlock> DISK_DRIVE = BLOCKS.registerBlock(
        "disk_drive",
        props -> new DiskDriveBlock(props
            .mapColor(MapColor.METAL)
            .sound(SoundType.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops())
    );

    public static final DeferredBlock<DiskManagerBlock> DISK_MANAGER = BLOCKS.registerBlock(
    	    "disk_manager",
    	    props -> new DiskManagerBlock(props
    	        .mapColor(MapColor.METAL)
    	        .sound(SoundType.METAL)
    	        .strength(3.5f, 6.0f)
    	        .requiresCorrectToolForDrops())
    );

    public static final DeferredBlock<DiskWorkbenchBlock> DISK_WORKBENCH = BLOCKS.registerBlock(
            "disk_workbench",
            props -> new DiskWorkbenchBlock(props
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(3.5f, 6.0f)
                .requiresCorrectToolForDrops())
        );

    public static final DeferredBlock<StockKeeperBlock> STOCK_KEEPER = BLOCKS.registerBlock(
        "stock_keeper",
        props -> new StockKeeperBlock(props
    	        .mapColor(MapColor.METAL)
    	        .sound(SoundType.METAL)
    	        .strength(3.5f, 6.0f)
    	        .requiresCorrectToolForDrops())
    	);

    public static final DeferredBlock<WirelessConnectorBlock> WIRELESS_CONNECTOR = BLOCKS.registerBlock(
            "wireless_connector",
            props -> new WirelessConnectorBlock(props
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(3.5f, 6.0f)
                .requiresCorrectToolForDrops())
        );

    public static final DeferredBlock<ItemSignBlock> ITEM_SIGN = BLOCKS.registerBlock(
    	    "item_sign",
    	    props -> new ItemSignBlock(props
    	        .mapColor(MapColor.METAL)
    	        .sound(SoundType.METAL)
    	        .strength(2.0f, 4.0f)
    	        .noOcclusion())
    	);

    public static final DeferredBlock<FluidLevelEmitterBlock> FLUID_LEVEL_EMITTER = BLOCKS.registerBlock(
        "fluid_level_emitter",
        props -> new FluidLevelEmitterBlock(props.mapColor(MapColor.COLOR_ORANGE).sound(SoundType.METAL).strength(2.0f, 4.0f).noOcclusion())
    );

    public static final DeferredBlock<FluidSignBlock> FLUID_SIGN = BLOCKS.registerBlock(
    	    "fluid_sign",
    	    props -> new FluidSignBlock(props
    	        .mapColor(MapColor.COLOR_ORANGE)
    	        .sound(SoundType.METAL)
    	        .strength(2.0f, 4.0f)
    	        .noOcclusion())
    	);

    
    public static final DeferredBlock<ProcessorBlock> PROCESSOR = BLOCKS.registerBlock(
    	    "processor",
    	    props -> new ProcessorBlock(props
    	        .mapColor(MapColor.METAL)
    	        .sound(SoundType.METAL)
    	        .strength(3.5f, 6.0f)
    	        .requiresCorrectToolForDrops())
    	);

    public static final DeferredBlock<ProcessorBlock> ADVANCED_PROCESSOR = BLOCKS.registerBlock(
            "advanced_processor",
            props -> new ProcessorBlock(props
                .mapColor(MapColor.DIAMOND)
                .sound(SoundType.METAL)
                .strength(4.0f, 8.0f)
                .requiresCorrectToolForDrops(), true)
        );

    public static final DeferredBlock<FluidHopperBlock> FLUID_HOPPER = BLOCKS.registerBlock(
    	    "fluid_inventory_hopper",
    	    FluidHopperBlock::new,
    	    () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD)
    	);

    public static final DeferredBlock<ProcessingHopperBlock> PROCESSING_HOPPER = BLOCKS.registerBlock("processing_hopper", ProcessingHopperBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD));

    public static final DeferredBlock<AdvancedHopperBlock> ADVANCED_HOPPER = BLOCKS.registerBlock("advanced_inventory_hopper", AdvancedHopperBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD));

    public static final DeferredBlock<FluidConnectorBlock> FLUID_CONNECTOR = BLOCKS.registerBlock(
    	    "fluid_inventory_connector",
    	    FluidConnectorBlock::new,
    	    () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD)
    	);

    public static final DeferredBlock<FluidCableConnectorBlock> FLUID_CABLE_CONNECTOR = BLOCKS.registerBlock(
    	    "fluid_inventory_cable_connector",
    	    FluidCableConnectorBlock::new,
    	    () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD)
    	);

    public static final DeferredBlock<ChunkLoaderBlock> CHUNK_LOADER = BLOCKS.registerBlock(
        "chunk_loader",
        props -> new ChunkLoaderBlock(props
            .mapColor(MapColor.METAL)
            .sound(SoundType.METAL)
            .strength(3.0f, 6.0f)
            .noOcclusion()
            .lightLevel(state -> state.getValue(ChunkLoaderBlock.ACTIVE) ? 7 : 0))
    );

    public static final DeferredBlock<NetworkEnergizerBlock> NETWORK_ENERGIZER = BLOCKS.registerBlock(
        "network_energizer",
        props -> new NetworkEnergizerBlock(props.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.5f, 6.0f).requiresCorrectToolForDrops().lightLevel(s -> s.getValue(NetworkEnergizerBlock.POWERED) ? 7 : 0))
    );

    public static final DeferredBlock<XpStorageUnitBlock> XP_STORAGE_UNIT = BLOCKS.registerBlock(
        "xp_storage_unit",
        props -> new XpStorageUnitBlock(props
            .mapColor(MapColor.METAL)
            .sound(SoundType.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops())
    );
}
