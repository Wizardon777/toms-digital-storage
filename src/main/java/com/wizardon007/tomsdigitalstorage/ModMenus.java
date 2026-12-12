package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<DiskDriveMenu>> DISK_DRIVE_MENU =
        MENUS.register("disk_drive", () -> IMenuTypeExtension.create(DiskDriveMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<DiskManagerMenu>> DISK_MANAGER_MENU =
    	    MENUS.register("disk_manager", () -> IMenuTypeExtension.create(DiskManagerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<DiskWorkbenchMenu>> DISK_WORKBENCH_MENU =
            MENUS.register("disk_workbench", () -> IMenuTypeExtension.create(DiskWorkbenchMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PortableTerminalMenu>> PORTABLE_TERMINAL =
            MENUS.register("portable_disk_terminal", () -> IMenuTypeExtension.create(PortableTerminalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<StockKeeperMenu>> STOCK_KEEPER_MENU =
    	    MENUS.register("stock_keeper_menu", () -> IMenuTypeExtension.create(StockKeeperMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<FluidHopperMenu>> FLUID_HOPPER_MENU =
    	    MENUS.register("fluid_hopper_menu", () -> IMenuTypeExtension.create(FluidHopperMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<AdvancedHopperMenu>> ADVANCED_HOPPER_MENU = MENUS.register("advanced_hopper_menu", () -> IMenuTypeExtension.create(AdvancedHopperMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<WirelessConnectorMenu>> WIRELESS_CONNECTOR_MENU =
            MENUS.register("wireless_connector", () -> IMenuTypeExtension.create(WirelessConnectorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ProgrammerMenu>> PROGRAMMER_MENU =
    	    MENUS.register("programmer", () -> IMenuTypeExtension.create(ProgrammerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ProcessorMenu>> PROCESSOR_MENU =
    	    MENUS.register("processor", () -> IMenuTypeExtension.create(ProcessorMenu::new));


    public static final DeferredHolder<MenuType<?>, MenuType<FluidLevelEmitterMenu>> FLUID_LEVEL_EMITTER_MENU =
        MENUS.register("fluid_level_emitter", () -> IMenuTypeExtension.create(FluidLevelEmitterMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<XpStorageUnitMenu>> XP_STORAGE_UNIT_MENU =
        MENUS.register("xp_storage_unit", () -> IMenuTypeExtension.create(XpStorageUnitMenu::new));
}
