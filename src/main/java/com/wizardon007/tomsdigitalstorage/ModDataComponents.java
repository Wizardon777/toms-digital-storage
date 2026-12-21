package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;
import net.minecraft.world.item.component.ItemContainerContents;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> DISK_UUID =
        DATA_COMPONENTS.registerComponentType("disk_uuid", builder -> builder
            .persistent(UUIDUtil.CODEC)
            .networkSynchronized(UUIDUtil.STREAM_CODEC)
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DiskStats>> DISK_STATS =
        DATA_COMPONENTS.registerComponentType("disk_stats", builder -> builder
            .persistent(DiskStats.CODEC)
            .networkSynchronized(DiskStats.STREAM_CODEC)
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DiskFilter>> DISK_FILTER =
            DATA_COMPONENTS.registerComponentType("disk_filter", builder -> builder
                .persistent(DiskFilter.CODEC)
                .networkSynchronized(DiskFilter.STREAM_CODEC)
            );
 
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> HELD_DISK =
            DATA_COMPONENTS.registerComponentType("held_disk", builder -> builder
                .persistent(ItemContainerContents.CODEC)
                .networkSynchronized(ItemContainerContents.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> HELD_UPGRADE =
    	    DATA_COMPONENTS.registerComponentType("held_upgrade", builder -> builder
    	        .persistent(ItemContainerContents.CODEC)
    	        .networkSynchronized(ItemContainerContents.STREAM_CODEC)
    	    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ChemicalDiskStats>> CHEMICAL_DISK_STATS =
            DATA_COMPONENTS.registerComponentType("chemical_disk_stats", builder -> builder
                .persistent(ChemicalDiskStats.CODEC)
                .networkSynchronized(ChemicalDiskStats.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FluidDiskStats>> FLUID_DISK_STATS =
    	    DATA_COMPONENTS.registerComponentType("fluid_disk_stats", builder -> builder
    	        .persistent(FluidDiskStats.CODEC)
    	        .networkSynchronized(FluidDiskStats.STREAM_CODEC)
    	    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PunchCardData>> PUNCH_CARD_DATA =
            DATA_COMPONENTS.registerComponentType("punch_card_data", builder -> builder
                .persistent(PunchCardData.CODEC)
                .networkSynchronized(PunchCardData.STREAM_CODEC)
            );


    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> STORED_XP =
        DATA_COMPONENTS.registerComponentType("stored_xp", builder -> builder
            .persistent(com.mojang.serialization.Codec.LONG)
            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
        );
}
