package com.codsquare.csglive;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public final class OverlayRenderer {
   private static final SceneManager.Widget[] WIDGETS = SceneManager.Widget.values();
   private static final int[] R = new int[4];
   private static final int[] CV = new int[4];

   private OverlayRenderer() {
   }

   public static void renderHud(GuiGraphicsExtractor var0, DeltaTracker var1) {
      Minecraft var2 = Minecraft.getInstance();
      if (!isStudio(var2.gui.screen())) {
         draw(var0, var2);
      }
   }

   public static void renderOnScreen(GuiGraphicsExtractor var0, Minecraft var1, Screen var2) {
      if (var1.level == null && !isStudio(var2)) {
         draw(var0, var1);
      }
   }

   private static boolean isStudio(Screen var0) {
      return var0 instanceof CsgLiveScreen || var0 instanceof ManageBroadcastScreen;
   }

   public static void canvas(int var0, int var1, boolean var2, int[] var3) {
      if (!var2) {
         var3[0] = 0;
         var3[1] = 0;
         var3[2] = var0;
         var3[3] = var1;
      } else {
         int var4 = Math.min(var0, var1 * 9 / 16);
         var3[0] = (var0 - var4) / 2;
         var3[1] = 0;
         var3[2] = var4;
         var3[3] = var1;
      }
   }

   private static void draw(GuiGraphicsExtractor var0, Minecraft var1) {
      int var2 = var1.getWindow().getGuiScaledWidth();
      int var3 = var1.getWindow().getGuiScaledHeight();
      Font var4 = var1.font;
      if (StreamAndRecordEngine.isLive()) {
         PresetProfile.Resolved var5 = StreamAndRecordEngine.activeResolved();
         canvas(var2, var3, var5 != null && var5.vertical(), CV);
         drawScene(var0, var4, CV[0], CV[1], CV[2], CV[3], 0, 0, var2, var3);
         drawBadge(var0, var4, CV[0] + 4, 4);
      }

      String var8 = StreamAndRecordEngine.notice();
      if (var8 != null) {
         int var6 = var4.width(var8) + 12;
         int var7 = (var2 - var6) / 2;
         var0.fill(var7, 24, var7 + var6, 38, -435482857);
         var0.outline(var7, 24, var6, 14, -2147424769);
         var0.text(var4, var8, var7 + 6, 28, -1640449, false);
      }

   }

   public static void drawScene(GuiGraphicsExtractor var0, Font var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9) {
      SceneManager.Scene var10 = SceneManager.active();
      if (var10.dimsBackground()) {
         var0.fill(var6, var7, var6 + var8, var7 + var9, -1291120873);
      }

      for(SceneManager.Widget var14 : WIDGETS) {
         SceneManager.Layout var15 = var10.layout(var14);
         if (var15.visible) {
            SceneManager.rect(var14, var15, var2, var3, var4, var5, R);
            drawWidget(var0, var1, var14, R[0], R[1], R[2], R[3]);
         }
      }

   }

   private static void label(GuiGraphicsExtractor var0, Font var1, String var2, int var3, int var4, int var5, int var6, int var7) {
      if (var6 >= 11 && var1.width(var2) <= var5 - 4) {
         var0.text(var1, var2, var3 + (var5 - var1.width(var2)) / 2, var4 + (var6 - 8) / 2, var7, false);
      }

   }

   private static void drawWidget(GuiGraphicsExtractor var0, Font var1, SceneManager.Widget var2, int var3, int var4, int var5, int var6) {
      switch (var2) {
         case LOGO:
            var0.fill(var3, var4, var3 + var5, var4 + var6, -16718337);
            label(var0, var1, var2.label, var3, var4, var5, var6, -16052457);
            break;
         case WEBCAM:
            var0.fill(var3, var4, var3 + var5, var4 + var6, 1712000791);
            var0.outline(var3, var4, var5, var6, -16718337);
            label(var0, var1, var2.label, var3, var4, var5, var6, -16718337);
            break;
         case CHAT:
            var0.fill(var3, var4, var3 + var5, var4 + var6, -1341452521);
            var0.outline(var3, var4, var5, var6, -2147424769);
            label(var0, var1, var2.label, var3, var4 + 2, var5, 11, -16718337);

            for(int var7 = 0; var7 < 3 && 18 + var7 * 8 < var6; ++var7) {
               int var8 = var5 * (70 - var7 * 15) / 100;
               var0.fill(var3 + 4, var4 + 16 + var7 * 8, var3 + 4 + var8, var4 + 19 + var7 * 8, -12957082);
            }
            break;
         case GOAL:
            var0.fill(var3, var4, var3 + var5, var4 + var6, -1442115817);
            var0.fill(var3, var4, var3 + var5 * 35 / 100, var4 + var6, -16718337);
            var0.outline(var3, var4, var5, var6, -2147424769);
            label(var0, var1, var2.label, var3, var4, var5, var6, -1640449);
            break;
         case BRB_BANNER:
            var0.fill(var3, var4, var3 + var5, var4 + var6, -435482857);
            var0.outline(var3, var4, var5, var6, -16718337);
            label(var0, var1, var2.label, var3, var4, var5, var6, -16718337);
      }

   }

   public static void drawBadge(GuiGraphicsExtractor var0, Font var1, int var2, int var3) {
      boolean var4 = StreamAndRecordEngine.isStreaming();
      boolean var5 = StreamAndRecordEngine.isRecording();
      if (var4 || var5) {
         boolean var6 = System.currentTimeMillis() / 600L % 2L == 0L;
         int var7 = var2;
         if (var4) {
            var7 = var2 + dotChip(var0, var1, var2, var3, "LIVE", var6) + 4;
         }

         if (var5) {
            var7 += dotChip(var0, var1, var7, var3, "REC", var6) + 4;
         }

         PresetProfile.Resolved var8 = StreamAndRecordEngine.activeResolved();
         if (var8 != null) {
            StudioUi.pill(var0, var1, var8.pill(), var7, var3, -16718337);
         }

      }
   }

   private static int dotChip(GuiGraphicsExtractor var0, Font var1, int var2, int var3, String var4, boolean var5) {
      int var6 = var1.width(var4) + 20;
      var0.fill(var2, var3, var2 + var6, var3 + 11, -871690473);
      int var7 = var5 ? -50373 : -8773857;
      var0.fill(var2 + 5, var3 + 2, var2 + 9, var3 + 9, var7);
      var0.fill(var2 + 4, var3 + 3, var2 + 10, var3 + 8, var7);
      var0.text(var1, var4, var2 + 13, var3 + 2, -1, false);
      return var6;
   }
}
