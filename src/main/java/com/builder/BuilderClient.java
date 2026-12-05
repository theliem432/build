package com.builder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class BuilderClient implements ClientModInitializer {
    public static final String MOD_ID = "builder";

    public static KeyBinding openGuiKey;
    public static KeyBinding toggleBuildKey;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.builder.open_gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        toggleBuildKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.builder.toggle_build", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                client.setScreen(new BuilderScreen());
            }
            while (toggleBuildKey.wasPressed()) {
                AutoBuilder.toggle(client);
            }
            AhFlow.tick(client);
            OrderFlow.tick(client);
            AutoBuilder.tick(client);
        });
    }
}
