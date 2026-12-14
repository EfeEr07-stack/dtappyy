package net.dtappy;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class DTappyMod implements ClientModInitializer {
    public static KeyBinding RUN;
    public static KeyBinding GUI;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("dtappy", "main"));
        RUN = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.dtappy.run", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, cat));
        GUI = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.dtappy.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (RUN.wasPressed()) DTabRunner.start(mc);
            while (GUI.wasPressed()) mc.setScreen(new DTappyScreen());
            DTabRunner.tick(mc);
        });
    }
}
