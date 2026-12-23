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
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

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
        ModFluids.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUIDS.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.init();
        }
        if (net.neoforged.fml.ModList.get().isLoaded("replication")) {
            com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.init();
        }
        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient() && net.neoforged.fml.ModList.get().isLoaded("replication")) {
            modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) ->
                event.register(java.util.List.of(net.minecraft.client.color.block.BlockTintSources.constant(0xFF28F050)),
                    com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.REPLICATION_BRIDGE.get())
            );
        }

        // Register Block Capabilities & Data Generation
        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(ChunkLoaderBlockEntity::onRegisterTicketControllers);
        modEventBus.addListener(ModDataGen::gatherClientData);
        modEventBus.addListener((net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) -> {
            var registrar = event.registrar("1");
            registrar.playToServer(
                OpenPortableTerminalPayload.TYPE,
                OpenPortableTerminalPayload.STREAM_CODEC,
                OpenPortableTerminalPayload::handle
            );
            registrar.playToServer(
                    SetFluidHopperFilterPayload.TYPE,
                    SetFluidHopperFilterPayload.STREAM_CODEC,
                    SetFluidHopperFilterPayload::handleServer);
            registrar.playToServer(SetFluidLevelEmitterPayload.TYPE, SetFluidLevelEmitterPayload.STREAM_CODEC, SetFluidLevelEmitterPayload::handleServer);
            registrar.playToServer(SetAdvancedHopperFilterPayload.TYPE, SetAdvancedHopperFilterPayload.STREAM_CODEC, SetAdvancedHopperFilterPayload::handleServer);
            registrar.playBidirectional(
            	    FluidNetworkSyncPayload.TYPE,
            	    FluidNetworkSyncPayload.STREAM_CODEC,
            	    FluidNetworkSyncPayload::handleServer
            	);
            registrar.playToServer(
                StockKeeperSlotPayload.TYPE,
                StockKeeperSlotPayload.STREAM_CODEC,
                StockKeeperSlotPayload::handleServer
            );
            registrar.playToClient(
                StockKeeperSyncPayload.TYPE,
                StockKeeperSyncPayload.STREAM_CODEC,
                StockKeeperSyncPayload::handleClient
            );
            registrar.playBidirectional(
                    ProgrammerActionPayload.TYPE,
                    ProgrammerActionPayload.STREAM_CODEC,
                    ProgrammerActionPayload::handleServer
                );
            registrar.playToServer(
                    ProcessorActionPayload.TYPE,
            	    ProcessorActionPayload.STREAM_CODEC,
            	    ProcessorActionPayload::handleServer
            	);
            registrar.playToServer(
                    XpStorageActionPayload.TYPE,
                    XpStorageActionPayload.STREAM_CODEC,
                    XpStorageActionPayload::handleServer
                );
            registrar.playBidirectional(
                    NetworkCraftingPayload.TYPE,
                    NetworkCraftingPayload.STREAM_CODEC,
                    NetworkCraftingPayload::handleServer
                );
            registrar.playBidirectional(
                    ProcessorTerminalPayload.TYPE,
                    ProcessorTerminalPayload.STREAM_CODEC,
                    ProcessorTerminalPayload::handleServer
                );
            registrar.playBidirectional(
                    NetworkMonitorPayload.TYPE,
                    NetworkMonitorPayload.STREAM_CODEC,
                    NetworkMonitorPayload::handleServer
                );
            registrar.playToServer(
                    SetProcessorNamePayload.TYPE,
                    SetProcessorNamePayload.STREAM_CODEC,
                    SetProcessorNamePayload::handleServer
                );
            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.registerPayloads(registrar);
            }

        });

        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent setupEvent) -> {
            if (net.neoforged.fml.ModList.get().isLoaded("constructionstick")) {
                setupEvent.enqueueWork(ConstructionStickCompat::init);
            }
            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                setupEvent.enqueueWork(() -> CuriosCompat.registerCurioItem());
            }
            if (net.neoforged.fml.ModList.get().isLoaded("replication")) {
                setupEvent.enqueueWork(() -> com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.commonSetup());
            }
        });
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
            Capabilities.Item.BLOCK,
            ModBlockEntities.DISK_DRIVE.get(),
            (blockEntity, _) -> blockEntity.getCombinedResourceHandler()
        );
        event.registerBlockEntity(
        	Capabilities.Fluid.BLOCK,
        	ModBlockEntities.DISK_DRIVE.get(),
        	(drive, _) -> drive.getCombinedFluidHandler()
        );
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.NETWORK_ENERGIZER.get(), (energizer, _) -> energizer.getEnergyHandler());
        event.registerBlockEntity(
                Capabilities.Fluid.BLOCK,
                ModBlockEntities.XP_STORAGE_UNIT.get(),
                (unit, _) -> unit.getFluidHandler()
        );
        event.registerBlockEntity(
        	Capabilities.Item.BLOCK,
        	ModBlockEntities.WIRELESS_CONNECTOR.get(),
        	(be, _) -> be.getRemoteResourceHandler()
        );
        event.registerBlockEntity(
        	    Capabilities.Fluid.BLOCK,
        	    ModBlockEntities.WIRELESS_CONNECTOR.get(),
        	    (be, _) -> be.getRemoteFluidHandler()
        	);
    }

    // Client-only registrations (GUI Screen, BlockEntityRenderer LEDs & Keybinds)
    @EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT)
    public static class ClientEvents {
        @SubscribeEvent
        public static void onItemTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
            ModTooltips.appendTooltip(event.getItemStack(), event.getContext(), event.getToolTip()::add, event.getFlags());
        }

        @SubscribeEvent
        public static void registerItemModels(net.neoforged.neoforge.client.event.RegisterItemModelsEvent event) {
            event.register(PunchCardItemModel.ID, PunchCardItemModel.Unbaked.MAP_CODEC);
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenus.DISK_DRIVE_MENU.get(), DiskDriveScreen::new);
            event.register(ModMenus.DISK_MANAGER_MENU.get(), DiskManagerScreen::new);
            event.register(ModMenus.STOCK_KEEPER_MENU.get(), StockKeeperScreen::new);
            event.register(ModMenus.DISK_WORKBENCH_MENU.get(), DiskWorkbenchScreen::new);
            event.register(ModMenus.PORTABLE_TERMINAL.get(), PortableTerminalScreen::new);
            event.register(ModMenus.FLUID_HOPPER_MENU.get(), FluidHopperScreen::new);
            event.register(ModMenus.FLUID_LEVEL_EMITTER_MENU.get(), FluidLevelEmitterScreen::new);
            event.register(ModMenus.ADVANCED_HOPPER_MENU.get(), AdvancedHopperScreen::new);
            event.register(ModMenus.WIRELESS_CONNECTOR_MENU.get(), WirelessConnectorScreen::new);
            event.register(ModMenus.PROGRAMMER_MENU.get(), ProgrammerScreen::new);
            event.register(ModMenus.PROCESSOR_MENU.get(), ProcessorScreen::new);
            event.register(ModMenus.XP_STORAGE_UNIT_MENU.get(), XpStorageUnitScreen::new);
            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientCompat.registerScreens(event);
            }
       }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.DISK_DRIVE.get(), DiskDriveRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.ITEM_SIGN.get(), ItemSignRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.FLUID_SIGN.get(), FluidSignRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.XP_STORAGE_UNIT.get(), XpStorageUnitRenderer::new);
            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientCompat.registerRenderers(event);
        }

        @SubscribeEvent
        public static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
            ModFluids.registerClientExtensions(event);
        }

        @SubscribeEvent
        public static void registerFluidModels(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
            ModFluids.registerFluidModels(event);
        }

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(PortableTerminalKeybinds.OPEN_TERMINAL_KEY);
        }
        @SubscribeEvent
        public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(PortableBackpackModel.LAYER_LOCATION, PortableBackpackModel::createBodyLayer);
        }
        @SubscribeEvent
        public static void onClientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                event.enqueueWork(CuriosCompat::registerCurioRenderer);
            }
        }
        @SubscribeEvent
        public static void registerClientPayloads(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event) {
            event.register(
                FluidNetworkSyncPayload.TYPE,
                FluidNetworkSyncPayload::handleClient
            );
            event.register(
                NetworkCraftingPayload.TYPE,
                NetworkCraftingPayload::handleClient
            );
            event.register(
                ProgrammerActionPayload.TYPE,
                ProgrammerActionPayload::handleClient
            );
            event.register(
                ProcessorTerminalPayload.TYPE,
                ProcessorTerminalPayload::handleClient
            );
            event.register(
                NetworkMonitorPayload.TYPE,
                NetworkMonitorPayload::handleClient
            );
            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientCompat.registerClientPayloads(event);
            }
        }
    }
}
