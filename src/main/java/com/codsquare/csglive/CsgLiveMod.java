package com.codsquare.csglive;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CsgLiveMod implements ClientModInitializer {
   public static final String MOD_ID = "csglive";
   public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
   private static KeyMapping openDashboardKey;

   @Override
   public void onInitializeClient() {
      Category category = Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
      openDashboardKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.csglive.open_dashboard",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            category
      ));

      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         while (openDashboardKey.consumeClick()) {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.setScreen(minecraft.screen instanceof CsgLiveScreen ? null : new CsgLiveScreen());
         }
      });
   }
}
