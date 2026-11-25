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
}
