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
}
