package com.wizardon007.tomsdigitalstorage;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@Mod(TomsDigitalStorageAddon.MOD_ID)
public class TomsDigitalStorageAddon {
    public static final String MOD_ID = "tomsdigitalstorage";

    public TomsDigitalStorageAddon(IEventBus modEventBus) {
        // Register all DeferredRegisters
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);

        // Register Block Capabilities & Data Generation
        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(ModDataGen::gatherClientData);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
            Capabilities.Item.BLOCK,
            ModBlockEntities.DISK_DRIVE.get(),
            (blockEntity, side) -> blockEntity.getCombinedResourceHandler()
        );
    }

    // Client-only registrations (GUI Screen & BlockEntityRenderer LEDs)
    @EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT)
    public static class ClientEvents {
        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenus.DISK_DRIVE_MENU.get(), DiskDriveScreen::new);
            event.register(ModMenus.DISK_MANAGER_MENU.get(), DiskManagerScreen::new);
            event.register(ModMenus.DISK_WORKBENCH_MENU.get(), DiskWorkbenchScreen::new);
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.DISK_DRIVE.get(), DiskDriveRenderer::new);
        }
    }
}
