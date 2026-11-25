package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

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
}
