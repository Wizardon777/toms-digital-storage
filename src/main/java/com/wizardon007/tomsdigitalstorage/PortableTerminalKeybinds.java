package com.wizardon007.tomsdigitalstorage;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID, value = Dist.CLIENT)
public class PortableTerminalKeybinds {
    public static final KeyMapping OPEN_TERMINAL_KEY = new KeyMapping(
        "key.tomsdigitalstorage.open_terminal",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_B,
        KeyMapping.Category.INVENTORY
    );

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (OPEN_TERMINAL_KEY.consumeClick()) {
            ClientPacketDistributor.sendToServer(new OpenPortableTerminalPayload());
        }
    }
}
