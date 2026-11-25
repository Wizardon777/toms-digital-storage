package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS =
        DeferredRegister.createItems(TomsDigitalStorageAddon.MOD_ID);

    // Block Items
    public static final DeferredItem<BlockItem> DISK_DRIVE_ITEM =
        ITEMS.registerSimpleBlockItem("disk_drive", ModBlocks.DISK_DRIVE);
    public static final DeferredItem<BlockItem> DISK_MANAGER_ITEM =
        ITEMS.registerSimpleBlockItem("disk_manager", ModBlocks.DISK_MANAGER);
    public static final DeferredItem<BlockItem> DISK_WORKBENCH_ITEM =
            ITEMS.registerSimpleBlockItem("disk_workbench", ModBlocks.DISK_WORKBENCH);

    // Housing
    public static final DeferredItem<Item> STORAGE_HOUSING =
        ITEMS.registerSimpleItem("storage_housing");

    // Silicon (smelted from Quartz)
    public static final DeferredItem<Item> SILICON =
        ITEMS.registerSimpleItem("silicon");

    // Storage Parts
    public static final DeferredItem<Item> PART_1K = ITEMS.registerSimpleItem("1k_storage_part");
    public static final DeferredItem<Item> PART_4K = ITEMS.registerSimpleItem("4k_storage_part");
    public static final DeferredItem<Item> PART_16K = ITEMS.registerSimpleItem("16k_storage_part");
    public static final DeferredItem<Item> PART_64K = ITEMS.registerSimpleItem("64k_storage_part");

    // Storage Disks
    public static final DeferredItem<StorageDiskItem> DISK_1K = ITEMS.registerItem("1k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_1K, PART_1K, props));
    public static final DeferredItem<StorageDiskItem> DISK_4K = ITEMS.registerItem("4k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_4K, PART_4K, props));
    public static final DeferredItem<StorageDiskItem> DISK_16K = ITEMS.registerItem("16k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_16K, PART_16K, props));
    public static final DeferredItem<StorageDiskItem> DISK_64K = ITEMS.registerItem("64k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_64K, PART_64K, props));
    public static final DeferredItem<StorageDiskItem> DISK_CREATIVE = ITEMS.registerItem("creative_storage_disk",
    	props -> new StorageDiskItem(DiskTier.CREATIVE, null, props.rarity(net.minecraft.world.item.Rarity.EPIC)));
}
