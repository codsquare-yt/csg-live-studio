package com.codsquare.csglive;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CsgLiveClient implements ClientModInitializer {
   public static final String MOD_ID = "csglive";
   public static final Logger LOGGER = LoggerFactory.getLogger("CSG Live Studio");
   private static KeyMapping studioKey;
   private static KeyMapping recordKey;
   private static KeyMapping sceneKey;
   private static long lastFireMs;
   private static int lastFireId = -1;
   private static boolean errorLogged;

   @Override
   public void onInitializeClient() {
      step("config", CsgLiveConfig::load);
      step("key bindings", CsgLiveClient::registerKeys);
      step("tick hotkeys", () -> ClientTickEvents.END_CLIENT_TICK.register(CsgLiveClient::tick));
      step("screen hotkeys", () -> ScreenEvents.AFTER_INIT.register((ScreenEvents.AfterInit) (client, screen, w, h) -> {
         try {
            ScreenKeyboardEvents.beforeKeyPress(screen).register((ScreenKeyboardEvents.BeforeKeyPress) (scr, keyEvent) -> onKey(keyEvent));
         } catch (Throwable t) {
            logOnce(t);
         }
      }));
      step("overlay HUD", CsgLiveClient::registerHud);
      step("shutdown hook", () -> ClientLifecycleEvents.CLIENT_STOPPING.register((ClientLifecycleEvents.ClientStopping) client -> StreamAndRecordEngine.shutdown()));
      LOGGER.info("CSG Live Studio by Codsquare Gaming loaded (F8 Studio, F9 Quick Record, F10 Cycle Scene)");
   }

   private static void step(String name, Step action) {
      try {
         action.run();
      } catch (Throwable t) {
         LOGGER.error("CSG Live Studio: '{}' could not be set up", name, t);
      }
   }

   private static void logOnce(Throwable t) {
      if (!errorLogged) {
         errorLogged = true;
         LOGGER.error("CSG Live Studio hotkey/overlay error (further errors hidden)", t);
      }
   }

   private static void registerKeys() {
      KeyMapping.Category cat = Category.register(Identifier.fromNamespaceAndPath("csglive", "main"));
      InputConstants.Type keyType = InputConstants.Type.values()[0];
      studioKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.csglive.studio", keyType, InputConstants.KEY_F8, cat));
      recordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.csglive.record", keyType, InputConstants.KEY_F9, cat));
      sceneKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.csglive.scene", keyType, InputConstants.KEY_F10, cat));
   }

   private static void registerHud() throws Exception {
      Class<?> hudElementClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement");
      Class<?> registryClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry");
      Class<?> vanillaClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements");
      Object chatAnchor = vanillaClass.getField("CHAT").get(null);
      InvocationHandler handler = (proxy, method, args) -> {
         if (method.getDeclaringClass() == Object.class) {
            return switch (method.getName()) {
               case "hashCode" -> System.identityHashCode(proxy);
               case "equals" -> proxy == args[0];
               default -> "CsgLiveHud";
            };
         } else if (method.isDefault()) {
            return InvocationHandler.invokeDefault(proxy, method, args);
         } else {
            if (args != null && args.length == 2 && args[0] instanceof GuiGraphicsExtractor gfx && args[1] instanceof DeltaTracker dt) {
               try {
                  OverlayRenderer.renderHud(gfx, dt);
               } catch (Throwable t) {
                  logOnce(t);
               }
            }
            return null;
         }
      };
      Object hudProxy = Proxy.newProxyInstance(hudElementClass.getClassLoader(), new Class[]{hudElementClass}, handler);
      Identifier id = Identifier.fromNamespaceAndPath("csglive", "overlay");

      for (Method m : registryClass.getMethods()) {
         if (m.getName().equals("attachElementBefore") && m.getParameterCount() == 3) {
            m.invoke(null, chatAnchor, id, hudProxy);
            return;
         }
      }
      throw new NoSuchMethodException("HudElementRegistry.attachElementBefore");
   }

   private static void tick(Minecraft mc) {
      try {
         while (studioKey != null && studioKey.consumeClick()) fire(0);
         while (recordKey != null && recordKey.consumeClick()) fire(1);
         while (sceneKey != null && sceneKey.consumeClick()) fire(2);
      } catch (Throwable t) {
         logOnce(t);
      }
   }

   public static void onKey(KeyEvent event) {
      try {
         if (studioKey != null && recordKey != null && sceneKey != null) {
            if (studioKey.matches(event)) fire(0);
            else if (recordKey.matches(event)) fire(1);
            else if (sceneKey.matches(event)) fire(2);
         } else {
            int key = event.key();
            if (key == InputConstants.KEY_F8) fire(0);
            else if (key == InputConstants.KEY_F9) fire(1);
            else if (key == InputConstants.KEY_F10) fire(2);
         }
      } catch (Throwable t) {
         logOnce(t);
      }
   }

   private static void fire(int id) {
      long now = System.currentTimeMillis();
      if (id == lastFireId && now - lastFireMs < 250L) return;
      lastFireId = id;
      lastFireMs = now;
      Minecraft mc = Minecraft.getInstance();
      switch (id) {
         case 0 -> {
            Screen cur = mc.gui.screen();
            if (cur instanceof CsgLiveScreen s) s.onClose();
            else if (cur instanceof ManageBroadcastScreen m) m.onClose();
            else mc.gui.setScreen(new CsgLiveScreen(cur));
         }
         case 1 -> StreamAndRecordEngine.toggleRecord();
         default -> {
            SceneManager.cycle();
            StreamAndRecordEngine.notice("Scene: " + SceneManager.active().label);
         }
      }
   }

   private interface Step {
      void run() throws Exception;
   }
}