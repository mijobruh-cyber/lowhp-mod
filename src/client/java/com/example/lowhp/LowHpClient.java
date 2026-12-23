package com.example.lowhp;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class LowHpClient implements ClientModInitializer {
    // 1 heart = 2 health, so 4 hearts = 8
    private static final float LEAVE_BELOW = 8.0f;

    private KeyMapping toggleKey;
    private boolean autoClick = false;
    private boolean oldPauseOnLostFocus = true;
    // Stops you being kicked again and again after rejoining on low health
    private boolean alreadyLeft = false;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Auto right click (hold Left Shift)",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_N,
                KeyMapping.Category.MISC));

        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            if (InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)) {
                setAutoClick(client, !autoClick);
            }
        }

        LocalPlayer player = client.player;
        if (player == null) {
            if (autoClick) setAutoClick(client, false);
            return;
        }

        float health = player.getHealth();

        // Re-arm only once you've healed, and not in the first 5 seconds after joining
        if (health >= LEAVE_BELOW && player.tickCount > 100) {
            alreadyLeft = false;
        }

        if (health > 0 && health < LEAVE_BELOW && !alreadyLeft) {
            alreadyLeft = true;
            setAutoClick(client, false);
            player.connection.getConnection().disconnect(
                    Component.literal("Left the game: health below 4 hearts"));
            return;
        }

        // Only press if not already down, so it also works with "Use: Toggle"
        if (autoClick && !client.options.keyUse.isDown()) {
            client.options.keyUse.setDown(true);
        }
    }

    private void setAutoClick(Minecraft client, boolean on) {
        if (on == autoClick) return;
        autoClick = on;

        if (on) {
            oldPauseOnLostFocus = client.options.pauseOnLostFocus;
            client.options.pauseOnLostFocus = false;
        } else {
            client.options.pauseOnLostFocus = oldPauseOnLostFocus;
            KeyMapping use = client.options.keyUse;
            if (client.options.toggleUse().get()) {
                if (use.isDown()) use.setDown(true); // flips it back off
            } else {
                use.setDown(false);
            }
        }

        if (client.player != null) {
            client.player.displayClientMessage(
                    Component.literal("Auto right click: " + (on ? "ON" : "OFF")), true);
        }
    }
}
