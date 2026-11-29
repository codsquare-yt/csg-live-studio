package com.codsquare.csglive;

import java.util.EnumMap;
import java.util.Properties;

public final class SceneManager {
   private static Scene active;

   private SceneManager() {
   }

   private static void set(Scene var0, Widget var1, boolean var2, float var3, float var4, float var5) {
      Layout var6 = var0.layout(var1);
      var6.visible = var2;
      var6.x = var3;
      var6.y = var4;
      var6.scale = var5;
   }

   public static Scene active() {
      return active;
   }

   public static void setActive(Scene var0) {
      active = var0;
      CsgLiveConfig.activeScene = var0.name();
      CsgLiveConfig.save();
   }

   public static void cycle() {
      Scene[] var0 = SceneManager.Scene.values();
      setActive(var0[(active.ordinal() + 1) % var0.length]);
   }

   public static boolean isMicMuted() {
      return active.mutesMic();
   }

   public static void rect(Widget var0, Layout var1, int var2, int var3, int var4, int var5, int[] var6) {
      int var7 = Math.max(8, Math.round((float)var4 * var0.baseW * var1.scale));
      int var8 = Math.max(6, Math.round((float)var7 * var0.aspect));
      var6[0] = var2 + Math.round(var1.x * (float)var4);
      var6[1] = var3 + Math.round(var1.y * (float)var5);
      var6[2] = var7;
      var6[3] = var8;
   }

   public static float fracW(Widget var0, Layout var1) {
      return var0.baseW * var1.scale;
   }

   public static float fracH(Widget var0, Layout var1, int var2, int var3) {
      return (float)var2 * var0.baseW * var1.scale * var0.aspect / (float)Math.max(1, var3);
   }

   public static void readFrom(Properties var0) {
      for(Scene var4 : SceneManager.Scene.values()) {
         for(Widget var8 : SceneManager.Widget.values()) {
            String var10000 = var4.name();
            String var9 = "scene." + var10000 + "." + var8.key;
            Layout var10 = var4.layout(var8);
            var10.visible = Boolean.parseBoolean(var0.getProperty(var9 + ".visible", Boolean.toString(var10.visible)));
            var10.x = f(var0, var9 + ".x", var10.x, 0.0F, 1.0F);
            var10.y = f(var0, var9 + ".y", var10.y, 0.0F, 1.0F);
            var10.scale = f(var0, var9 + ".scale", var10.scale, 0.3F, 4.0F);
         }
      }

      try {
         active = SceneManager.Scene.valueOf(CsgLiveConfig.activeScene);
      } catch (Exception var11) {
         active = SceneManager.Scene.GAMEPLAY;
      }

   }

   public static void writeTo(Properties var0) {
      for(Scene var4 : SceneManager.Scene.values()) {
         for(Widget var8 : SceneManager.Widget.values()) {
            String var10000 = var4.name();
            String var9 = "scene." + var10000 + "." + var8.key;
            Layout var10 = var4.layout(var8);
            var0.setProperty(var9 + ".visible", Boolean.toString(var10.visible));
            var0.setProperty(var9 + ".x", Float.toString(var10.x));
            var0.setProperty(var9 + ".y", Float.toString(var10.y));
            var0.setProperty(var9 + ".scale", Float.toString(var10.scale));
         }
      }

   }

   private static float f(Properties var0, String var1, float var2, float var3, float var4) {
      try {
         return Math.max(var3, Math.min(var4, Float.parseFloat(var0.getProperty(var1, Float.toString(var2)).trim())));
      } catch (NumberFormatException var6) {
         return var2;
      }
   }

   static {
      active = SceneManager.Scene.GAMEPLAY;
      set(SceneManager.Scene.INTRO, SceneManager.Widget.LOGO, true, 0.36F, 0.28F, 2.4F);
      set(SceneManager.Scene.GAMEPLAY, SceneManager.Widget.LOGO, true, 0.02F, 0.03F, 0.8F);
      set(SceneManager.Scene.GAMEPLAY, SceneManager.Widget.GOAL, true, 0.3F, 0.93F, 0.9F);
      set(SceneManager.Scene.FACECAM, SceneManager.Widget.LOGO, true, 0.02F, 0.03F, 0.8F);
      set(SceneManager.Scene.FACECAM, SceneManager.Widget.WEBCAM, true, 0.74F, 0.62F, 1.0F);
      set(SceneManager.Scene.FACECAM, SceneManager.Widget.CHAT, true, 0.02F, 0.45F, 1.0F);
      set(SceneManager.Scene.BRB, SceneManager.Widget.LOGO, true, 0.02F, 0.03F, 0.8F);
      set(SceneManager.Scene.BRB, SceneManager.Widget.BRB_BANNER, true, 0.2F, 0.39F, 1.0F);
   }

   public static enum Widget {
      LOGO("logo", "Logo", 0.11F, 0.5F, "CSG LIVE"),
      WEBCAM("webcam", "Cam", 0.22F, 0.5625F, "FACECAM"),
      CHAT("chat", "Chat", 0.24F, 1.1F, "CHAT"),
      GOAL("goal", "Goal", 0.36F, 0.11F, "GOAL"),
      BRB_BANNER("brbBanner", "BRB", 0.6F, 0.22F, "BE RIGHT BACK");

      public final String key;
      public final String shortName;
      public final float baseW;
      public final float aspect;
      public final String label;

      private Widget(String var3, String var4, float var5, float var6, String var7) {
         this.key = var3;
         this.shortName = var4;
         this.baseW = var5;
         this.aspect = var6;
         this.label = var7;
      }

      // $FF: synthetic method
      private static Widget[] $values() {
         return new Widget[]{LOGO, WEBCAM, CHAT, GOAL, BRB_BANNER};
      }
   }

   public static final class Layout {
      public boolean visible;
      public float x;
      public float y;
      public float scale = 1.0F;

      Layout(boolean var1, float var2, float var3, float var4) {
         this.visible = var1;
         this.x = var2;
         this.y = var3;
         this.scale = var4;
      }
   }

   public static enum Scene {
      INTRO("1. Title/Intro"),
      GAMEPLAY("2. Gameplay"),
      FACECAM("3. Facecam+Chat"),
      BRB("4. BRB");

      public final String label;
      private final EnumMap<Widget, Layout> layouts = new EnumMap(Widget.class);

      private Scene(String var3) {
         this.label = var3;

         for(Widget var7 : SceneManager.Widget.values()) {
            this.layouts.put(var7, new Layout(false, 0.05F, 0.05F, 1.0F));
         }

      }

      public Layout layout(Widget var1) {
         return (Layout)this.layouts.get(var1);
      }

      public boolean dimsBackground() {
         return this == BRB;
      }

      public boolean mutesMic() {
         return this == BRB;
      }

      // $FF: synthetic method
      private static Scene[] $values() {
         return new Scene[]{INTRO, GAMEPLAY, FACECAM, BRB};
      }
   }
}
