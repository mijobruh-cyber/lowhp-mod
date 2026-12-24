package com.example.lowhp;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

public class LowHpClient implements ClientModInitializer {
    // 1 heart = 2 health, so 4 hearts = 8
    private static final float LEAVE_BELOW = 8.0f;

    private KeyMapping toggleKey;
    private boolean autoClick = false;
    private boolean oldPauseOnLostFocus = true;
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

        if (!autoClick) return;

        if (client.screen instanceof PauseScreen) {
            // Click every 4 ticks, the same speed as holding the button
            if (!client.isPaused() && !player.isUsingItem() && player.tickCount % 4 == 0) {
                useOnce(client, player);
            }
        } else if (!client.options.keyUse.isDown()) {
            client.options.keyUse.setDown(true);
        }
    }

    private void useOnce(Minecraft client, LocalPlayer player) {
        HitResult hit = client.hitResult;
        for (InteractionHand hand : InteractionHand.values()) {
            // Armour stands need this kind of click
            if (hit instanceof EntityHitResult entity
                    && client.gameMode.interactAt(player, entity.getEntity(), entity, hand).consumesAction()) {
                player.swing(hand);
                return;
            }
            if (hit instanceof EntityHitResult entity
                    && client.gameMode.interact(player, entity.getEntity(), hand).consumesAction()) {
                player.swing(hand);
                return;
            }
            if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK
                    && client.gameMode.useItemOn(player, hand, block).consumesAction()) {
                player.swing(hand);
                return;
            }
            if (!player.getItemInHand(hand).isEmpty()
                    && client.gameMode.useItem(player, hand).consumesAction()) {
                return;
            }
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
