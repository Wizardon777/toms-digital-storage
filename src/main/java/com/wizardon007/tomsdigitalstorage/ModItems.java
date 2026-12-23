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
    public static final DeferredItem<BlockItem> FLUID_HOPPER_ITEM =
    	ITEMS.registerSimpleBlockItem("fluid_inventory_hopper",ModBlocks.FLUID_HOPPER);
    public static final DeferredItem<BlockItem> PROCESSING_HOPPER_ITEM = ITEMS.registerSimpleBlockItem("processing_hopper", ModBlocks.PROCESSING_HOPPER);
    public static final DeferredItem<BlockItem> ADVANCED_HOPPER_ITEM = ITEMS.registerSimpleBlockItem("advanced_inventory_hopper", ModBlocks.ADVANCED_HOPPER);
    public static final DeferredItem<BlockItem> FLUID_CONNECTOR_ITEM = 
    	ITEMS.registerSimpleBlockItem("fluid_inventory_connector",ModBlocks.FLUID_CONNECTOR);
    public static final DeferredItem<BlockItem> FLUID_CABLE_CONNECTOR_ITEM =
    	ITEMS.registerSimpleBlockItem("fluid_inventory_cable_connector",ModBlocks.FLUID_CABLE_CONNECTOR);
    public static final DeferredItem<BlockItem> STOCK_KEEPER_ITEM = ITEMS.registerSimpleBlockItem("stock_keeper", ModBlocks.STOCK_KEEPER);
    public static final DeferredItem<BlockItem> CHUNK_LOADER_ITEM =
        ITEMS.registerSimpleBlockItem("chunk_loader", ModBlocks.CHUNK_LOADER);
    public static final DeferredItem<BlockItem> WIRELESS_CONNECTOR_ITEM =
    	ITEMS.registerSimpleBlockItem("wireless_connector",ModBlocks.WIRELESS_CONNECTOR);
    public static final DeferredItem<BlockItem> ITEM_SIGN_ITEM = 
    	ITEMS.registerSimpleBlockItem("item_sign",ModBlocks.ITEM_SIGN);
    public static final DeferredItem<BlockItem> FLUID_SIGN_ITEM = 
    	ITEMS.registerSimpleBlockItem("fluid_sign",ModBlocks.FLUID_SIGN);
    public static final DeferredItem<Item> STORAGE_HOUSING =
        ITEMS.registerSimpleItem("storage_housing");
    public static final DeferredItem<Item> SILICON =
        ITEMS.registerSimpleItem("silicon");
    public static final DeferredItem<PunchCardItem> PUNCH_CARD =
        ITEMS.registerItem("punch_card", PunchCardItem::new);
    public static final DeferredItem<OverclockUpgradeItem> OVERCLOCK_UPGRADE =
        ITEMS.registerItem("overclock_upgrade", OverclockUpgradeItem::new);

    public static final DeferredItem<InductionCardItem> INDUCTION_CARD = ITEMS.registerItem("induction_card", InductionCardItem::new);
    public static final DeferredItem<BlockItem> NETWORK_ENERGIZER = ITEMS.registerSimpleBlockItem("network_energizer", ModBlocks.NETWORK_ENERGIZER);
    public static final DeferredItem<ParallelUpgradeItem> PARALLEL_UPGRADE =
      ITEMS.registerItem("parallel_upgrade", ParallelUpgradeItem::new);
    public static final DeferredItem<ProgrammerItem> PROGRAMMER =
        ITEMS.registerItem("programmer", ProgrammerItem::new);
    public static final DeferredItem<BlockItem> PROCESSOR =
    	ITEMS.registerSimpleBlockItem("processor", ModBlocks.PROCESSOR);

    public static final DeferredItem<BlockItem> ADVANCED_PROCESSOR =
      ITEMS.registerSimpleBlockItem("advanced_processor", ModBlocks.ADVANCED_PROCESSOR);

    // Storage Parts
    public static final DeferredItem<Item> PART_1K = ITEMS.registerSimpleItem("1k_storage_part");
    public static final DeferredItem<Item> PART_4K = ITEMS.registerSimpleItem("4k_storage_part");
    public static final DeferredItem<Item> PART_16K = ITEMS.registerSimpleItem("16k_storage_part");
    public static final DeferredItem<Item> PART_64K = ITEMS.registerSimpleItem("64k_storage_part");
    public static final DeferredItem<Item> PART_256K = ITEMS.registerSimpleItem("storage_part_256k");
    public static final DeferredItem<Item> PART_1024K = ITEMS.registerSimpleItem("storage_part_1024k");

    // Storage Disks
    public static final DeferredItem<StorageDiskItem> DISK_1K = ITEMS.registerItem("1k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_1K, PART_1K, props));
    public static final DeferredItem<StorageDiskItem> DISK_4K = ITEMS.registerItem("4k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_4K, PART_4K, props));
    public static final DeferredItem<StorageDiskItem> DISK_16K = ITEMS.registerItem("16k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_16K, PART_16K, props));
    public static final DeferredItem<StorageDiskItem> DISK_64K = ITEMS.registerItem("64k_storage_disk",
        props -> new StorageDiskItem(DiskTier.TIER_64K, PART_64K, props));
    public static final DeferredItem<StorageDiskItem> DISK_256K = ITEMS.registerItem("storage_disk_256k",
        props -> new StorageDiskItem(DiskTier.TIER_256K, PART_256K, props.rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<StorageDiskItem> DISK_1024K = ITEMS.registerItem("storage_disk_1024k",
        props -> new StorageDiskItem(DiskTier.TIER_1024K, PART_1024K, props.rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<StorageDiskItem> DISK_CREATIVE = ITEMS.registerItem("creative_storage_disk",
    	props -> new StorageDiskItem(DiskTier.CREATIVE, null, props.rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<PortableTerminalItem> PORTABLE_TERMINAL = ITEMS.registerItem("portable_disk_terminal",
        props -> new PortableTerminalItem(props.stacksTo(1)));
    public static final DeferredItem<AutoPickupUpgradeItem> AUTO_PICKUP_UPGRADE = ITEMS.registerItem("auto_pickup_upgrade",
    	    AutoPickupUpgradeItem::new);
    public static final DeferredItem<Item> FLUID_STORAGE_HOUSING = ITEMS.registerSimpleItem("fluid_storage_housing");

    public static final DeferredItem<FluidStorageDiskItem> FLUID_DISK_1K =
        ITEMS.registerItem("1k_fluid_storage_disk", p -> new FluidStorageDiskItem(p, 64_000L));
    public static final DeferredItem<FluidStorageDiskItem> FLUID_DISK_4K =
        ITEMS.registerItem("4k_fluid_storage_disk", p -> new FluidStorageDiskItem(p, 256_000L));
    public static final DeferredItem<FluidStorageDiskItem> FLUID_DISK_16K =
        ITEMS.registerItem("16k_fluid_storage_disk", p -> new FluidStorageDiskItem(p, 1_024_000L));
    public static final DeferredItem<FluidStorageDiskItem> FLUID_DISK_64K =
        ITEMS.registerItem("64k_fluid_storage_disk", p -> new FluidStorageDiskItem(p, 4_096_000L));
    public static final DeferredItem<FluidStorageDiskItem> FLUID_DISK_256K =
        ITEMS.registerItem("256k_fluid_storage_disk", p -> new FluidStorageDiskItem(p, 16_384_000L));
    public static final DeferredItem<FluidStorageDiskItem> FLUID_DISK_1024K =
        ITEMS.registerItem("1024k_fluid_storage_disk", p -> new FluidStorageDiskItem(p, 65_536_000L));
    public static final DeferredItem<FluidStorageDiskItem> CREATIVE_FLUID_DISK =
        ITEMS.registerItem("creative_fluid_storage_disk", p -> new FluidStorageDiskItem(p, Long.MAX_VALUE));

    public static final DeferredItem<BlockItem> FLUID_LEVEL_EMITTER_ITEM = ITEMS.registerSimpleBlockItem(
        "fluid_level_emitter", ModBlocks.FLUID_LEVEL_EMITTER
    );

    public static final DeferredItem<BlockItem> XP_STORAGE_UNIT_ITEM = ITEMS.registerSimpleBlockItem(
        "xp_storage_unit",
        ModBlocks.XP_STORAGE_UNIT
    );

    public static final DeferredItem<Item> CHEMICAL_STORAGE_HOUSING = ITEMS.registerSimpleItem("chemical_storage_housing");
    public static final DeferredItem<ChemicalStorageDiskItem> CHEMICAL_DISK_1K =
        ITEMS.registerItem("1k_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, 64_000L));
    public static final DeferredItem<ChemicalStorageDiskItem> CHEMICAL_DISK_4K =
        ITEMS.registerItem("4k_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, 256_000L));
    public static final DeferredItem<ChemicalStorageDiskItem> CHEMICAL_DISK_16K =
        ITEMS.registerItem("16k_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, 1_024_000L));
    public static final DeferredItem<ChemicalStorageDiskItem> CHEMICAL_DISK_64K =
        ITEMS.registerItem("64k_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, 4_096_000L));
    public static final DeferredItem<ChemicalStorageDiskItem> CHEMICAL_DISK_256K =
        ITEMS.registerItem("256k_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, 16_384_000L));
    public static final DeferredItem<ChemicalStorageDiskItem> CHEMICAL_DISK_1024K =
        ITEMS.registerItem("1024k_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, 65_536_000L));
    public static final DeferredItem<ChemicalStorageDiskItem> CREATIVE_CHEMICAL_DISK =
        ITEMS.registerItem("creative_chemical_storage_disk", p -> new ChemicalStorageDiskItem(p, Long.MAX_VALUE));
}
