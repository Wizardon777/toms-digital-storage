package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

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
}
