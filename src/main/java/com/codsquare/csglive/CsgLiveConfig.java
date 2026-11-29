package com.codsquare.csglive;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class CsgLiveConfig {
   public static String streamKey = "";
   public static String broadcastTitle = "CSG Live Stream";
   public static String broadcastPrivacy = "PUBLIC";
   public static String activePreset;
   public static int customWidth;
   public static int customHeight;
   public static int customFps;
   public static int customBitrateKbps;
   public static boolean micEnabled;
   public static boolean previewEnabled;
   public static String activeScene;
   public static String micDevice;

   private CsgLiveConfig() {
   }

   public static PresetProfile preset() {
      return PresetProfile.byName(activePreset);
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("csglive.properties");
   }

   public static synchronized void load() {
      Properties var0 = new Properties();
      Path var1 = file();
      if (Files.isRegularFile(var1, new LinkOption[0])) {
         try {
            InputStream var2 = Files.newInputStream(var1);

            try {
               var0.load(var2);
            } catch (Throwable var6) {
               if (var2 != null) {
                  try {
                     var2.close();
                  } catch (Throwable var5) {
                     var6.addSuppressed(var5);
                  }
               }

               throw var6;
            }

            if (var2 != null) {
               var2.close();
            }
         } catch (IOException var7) {
            CsgLiveClient.LOGGER.warn("Could not read {}", var1, var7);
         }
      }

      streamKey = var0.getProperty("streamKey", streamKey).trim();
      broadcastTitle = var0.getProperty("broadcastTitle", broadcastTitle);
      broadcastPrivacy = var0.getProperty("broadcastPrivacy", broadcastPrivacy);
      activePreset = var0.getProperty("activePreset", activePreset);
      customWidth = num(var0, "customWidth", customWidth, 160, 3840);
      customHeight = num(var0, "customHeight", customHeight, 160, 2160);
      customFps = num(var0, "customFps", customFps, 5, 60);
      customBitrateKbps = num(var0, "customBitrateKbps", customBitrateKbps, 300, 20000);
      micEnabled = Boolean.parseBoolean(var0.getProperty("micEnabled", Boolean.toString(micEnabled)));
      previewEnabled = Boolean.parseBoolean(var0.getProperty("previewEnabled", Boolean.toString(previewEnabled)));
      activeScene = var0.getProperty("activeScene", activeScene);
      micDevice = var0.getProperty("micDevice", micDevice);
      SceneManager.readFrom(var0);
   }

   public static synchronized void save() {
      Properties var0 = new Properties();
      var0.setProperty("streamKey", streamKey);
      var0.setProperty("broadcastTitle", broadcastTitle);
      var0.setProperty("broadcastPrivacy", broadcastPrivacy);
      var0.setProperty("activePreset", activePreset);
      var0.setProperty("customWidth", Integer.toString(customWidth));
      var0.setProperty("customHeight", Integer.toString(customHeight));
      var0.setProperty("customFps", Integer.toString(customFps));
      var0.setProperty("customBitrateKbps", Integer.toString(customBitrateKbps));
      var0.setProperty("micEnabled", Boolean.toString(micEnabled));
      var0.setProperty("previewEnabled", Boolean.toString(previewEnabled));
      var0.setProperty("activeScene", activeScene);
      var0.setProperty("micDevice", micDevice);
      SceneManager.writeTo(var0);
      Path var1 = file();

      try {
         Files.createDirectories(var1.getParent());
         OutputStream var2 = Files.newOutputStream(var1);

         try {
            var0.store(var2, "CSG Live Studio by Codsquare Gaming");
         } catch (Throwable var6) {
            if (var2 != null) {
               try {
                  var2.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }
            }

            throw var6;
         }

         if (var2 != null) {
            var2.close();
         }
      } catch (IOException var7) {
         CsgLiveClient.LOGGER.warn("Could not write {}", var1, var7);
      }

   }

   private static int num(Properties var0, String var1, int var2, int var3, int var4) {
      try {
         return Math.max(var3, Math.min(var4, Integer.parseInt(var0.getProperty(var1, Integer.toString(var2)).trim())));
      } catch (NumberFormatException var6) {
         return var2;
      }
   }

   static {
      activePreset = PresetProfile.HORIZONTAL_720P_POTATO.name();
      customWidth = 1280;
      customHeight = 720;
      customFps = 30;
      customBitrateKbps = 3000;
      micEnabled = true;
      previewEnabled = true;
      activeScene = "GAMEPLAY";
      micDevice = "";
   }
}
