package com.wizardon007.tomsdigitalstorage.mekanism;

import com.wizardon007.tomsdigitalstorage.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.*;

public final class MekanismCompat {
    public static DeferredBlock<ChemicalConnectorBlock> CHEMICAL_CONNECTOR;
    public static DeferredBlock<ChemicalHopperBlock> CHEMICAL_HOPPER;
    public static DeferredBlock<ChemicalCableConnectorBlock> CHEMICAL_CABLE_CONNECTOR;
    public static DeferredBlock<ChemicalSignBlock> CHEMICAL_SIGN;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemicalConnectorBlockEntity>> CHEMICAL_CONNECTOR_BE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemicalHopperBlockEntity>> CHEMICAL_HOPPER_BE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemicalCableConnectorBlockEntity>> CHEMICAL_CABLE_CONNECTOR_BE;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemicalSignBlockEntity>> CHEMICAL_SIGN_BE;
    public static DeferredHolder<MenuType<?>, MenuType<ChemicalHopperMenu>> CHEMICAL_HOPPER_MENU;
    public static DeferredItem<BlockItem> CHEMICAL_CONNECTOR_ITEM;
    public static DeferredItem<BlockItem> CHEMICAL_HOPPER_ITEM;
    public static DeferredItem<BlockItem> CHEMICAL_CABLE_CONNECTOR_ITEM;
    public static DeferredItem<BlockItem> CHEMICAL_SIGN_ITEM;

    private MekanismCompat() {}

    public static void init() {
        CHEMICAL_CONNECTOR = ModBlocks.BLOCKS.registerBlock("chemical_inventory_connector",
            p -> new ChemicalConnectorBlock(p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.0f, 6.0f).noOcclusion()));
        CHEMICAL_HOPPER = ModBlocks.BLOCKS.registerBlock("chemical_inventory_hopper",
            p -> new ChemicalHopperBlock(p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.0f, 6.0f).noOcclusion()));
        CHEMICAL_CONNECTOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("chemical_inventory_connector",
            () -> new BlockEntityType<>(ChemicalConnectorBlockEntity::new, CHEMICAL_CONNECTOR.get()));
        CHEMICAL_HOPPER_BE = ModBlockEntities.BLOCK_ENTITIES.register("chemical_inventory_hopper",
            () -> new BlockEntityType<>(ChemicalHopperBlockEntity::new, CHEMICAL_HOPPER.get()));
        CHEMICAL_HOPPER_MENU = ModMenus.MENUS.register("chemical_hopper_menu",
            () -> IMenuTypeExtension.create(ChemicalHopperMenu::new));
        CHEMICAL_CONNECTOR_ITEM = ModItems.ITEMS.registerSimpleBlockItem("chemical_inventory_connector", CHEMICAL_CONNECTOR);
        CHEMICAL_CABLE_CONNECTOR = ModBlocks.BLOCKS.registerBlock("chemical_inventory_cable_connector", p -> new ChemicalCableConnectorBlock(p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.0f, 6.0f).noOcclusion()));
        CHEMICAL_SIGN = ModBlocks.BLOCKS.registerBlock("chemical_sign", p -> new ChemicalSignBlock(p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(2.0f, 4.0f).noOcclusion()));
        CHEMICAL_CABLE_CONNECTOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("chemical_inventory_cable_connector", () -> new BlockEntityType<>(ChemicalCableConnectorBlockEntity::new, CHEMICAL_CABLE_CONNECTOR.get()));
        CHEMICAL_SIGN_BE = ModBlockEntities.BLOCK_ENTITIES.register("chemical_sign", () -> new BlockEntityType<>(ChemicalSignBlockEntity::new, CHEMICAL_SIGN.get()));
        CHEMICAL_HOPPER_ITEM = ModItems.ITEMS.registerSimpleBlockItem("chemical_inventory_hopper", CHEMICAL_HOPPER);
        CHEMICAL_CABLE_CONNECTOR_ITEM = ModItems.ITEMS.registerSimpleBlockItem("chemical_inventory_cable_connector", CHEMICAL_CABLE_CONNECTOR);
        CHEMICAL_SIGN_ITEM = ModItems.ITEMS.registerSimpleBlockItem("chemical_sign", CHEMICAL_SIGN);
    }

    public static void registerPayloads(PayloadRegistrar registrar) {
        registrar.playToServer(SetChemicalHopperFilterPayload.TYPE, SetChemicalHopperFilterPayload.STREAM_CODEC, SetChemicalHopperFilterPayload::handleServer);
        registrar.playToServer(ChemicalTerminalActionPayload.TYPE, ChemicalTerminalActionPayload.STREAM_CODEC, ChemicalTerminalActionPayload::handleServer);
        registrar.playToClient(ChemicalNetworkSyncPayload.TYPE, ChemicalNetworkSyncPayload.STREAM_CODEC, ChemicalNetworkSyncPayload::handleClient);
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(CHEMICAL_CONNECTOR_ITEM.get());
        output.accept(CHEMICAL_CABLE_CONNECTOR_ITEM.get());
        output.accept(CHEMICAL_HOPPER_ITEM.get());
        output.accept(CHEMICAL_SIGN_ITEM.get());
        output.accept(ModItems.CHEMICAL_STORAGE_HOUSING.get());
        output.accept(ModItems.CHEMICAL_DISK_1K.get());
        output.accept(ModItems.CHEMICAL_DISK_4K.get());
        output.accept(ModItems.CHEMICAL_DISK_16K.get());
        output.accept(ModItems.CHEMICAL_DISK_64K.get());
        output.accept(ModItems.CHEMICAL_DISK_256K.get());
        output.accept(ModItems.CHEMICAL_DISK_1024K.get());
        output.accept(ModItems.CREATIVE_CHEMICAL_DISK.get());
    }
}
