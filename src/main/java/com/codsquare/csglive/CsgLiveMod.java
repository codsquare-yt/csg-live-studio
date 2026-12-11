package com.codsquare.csglive;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CsgLiveMod implements ClientModInitializer {
   public static final String MOD_ID = "csglive";
   public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

   private static final Set<Screen> REGISTERED_SCREENS =
         Collections.newSetFromMap(new WeakHashMap<>());
   private static boolean f8Down;
   private static KeyMapping openDashboardKey;

   @Override
   public void onInitializeClient() {
      KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main"));
      openDashboardKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.csglive.open_dashboard",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            category
      ));

      ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
         if (REGISTERED_SCREENS.add(screen)) {
            ScreenKeyboardEvents.beforeKeyPress(screen).register((currentScreen, keyEvent) -> {
               if (keyEvent.key() == GLFW.GLFW_KEY_F8 && !f8Down) {
                  f8Down = true;
                  toggleDashboard(client, currentScreen);
               }
            });
         }
      });

      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (!openDashboardKey.isDown()) {
            f8Down = false;
         }
         while (openDashboardKey.consumeClick()) {
            if (client.player != null && client.screen == null) {
               toggleDashboard(client, null);
            }
         }
      });
   }

   private static void toggleDashboard(Minecraft client, Screen currentScreen) {
      if (currentScreen instanceof CsgLiveScreen dashboard) {
         client.setScreen(dashboard.parentScreen());
      } else {
         client.setScreen(new CsgLiveScreen(currentScreen));
      }
   }
}
