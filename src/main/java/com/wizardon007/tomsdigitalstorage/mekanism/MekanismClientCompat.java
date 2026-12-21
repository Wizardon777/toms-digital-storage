package com.wizardon007.tomsdigitalstorage.mekanism;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
public final class MekanismClientCompat {
    private MekanismClientCompat() {}
    public static void registerScreens(RegisterMenuScreensEvent event) { event.register(MekanismCompat.CHEMICAL_HOPPER_MENU.get(), ChemicalHopperScreen::new); }
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(MekanismCompat.CHEMICAL_SIGN_BE.get(), ChemicalSignRenderer::new); }
    public static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {}
}