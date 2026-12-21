package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.Content;
import com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.NotNull;

@JeiPlugin
public class TomsDigitalStorageJeiPlugin implements IModPlugin {
    private static final Identifier UID = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "jei_plugin");

    @Override
    public @NotNull Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerRecipes(@NotNull IRecipeRegistration registration) {
        if (ModList.get().isLoaded("replication") && ReplicationCompat.REPLICATION_BRIDGE_ITEM != null) {
            registration.addIngredientInfo(
                ReplicationCompat.REPLICATION_BRIDGE_ITEM.get(),
                Component.translatable("jei.tomsdigitalstorage.replication_bridge.desc")
            );
        }

        registration.addIngredientInfo(
            ModItems.PORTABLE_TERMINAL.get(),
            Component.translatable("jei.tomsdigitalstorage.portable_terminal.desc")
        );

        registration.addIngredientInfo(
            Content.advWirelessTerminal.get(),
            Component.translatable("jei.tomsdigitalstorage.adv_wireless_terminal.desc")
        );
    }
}
