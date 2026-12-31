package com.kingyashi.powerascension;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class PowerAscensionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientConfigurationNetworking.registerGlobalReceiver(Net.Hello.TYPE, (payload, context) -> {});

        KeyMapping.Category category = KeyMapping.Category.register(Net.id("main"));
        int[] codes = { GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_V };
        KeyMapping[] keys = new KeyMapping[3];
        for (int i = 0; i < 3; i++) {
            keys[i] = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.powerascension.skill" + (i + 1), InputConstants.Type.KEYSYM, codes[i], category));
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < 3; i++)
                while (keys[i].consumeClick())
                    if (client.player != null) ClientPlayNetworking.send(new Net.Cast(i));
        });
    }
}
