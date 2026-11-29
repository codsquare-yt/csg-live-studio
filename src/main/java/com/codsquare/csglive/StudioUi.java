package com.codsquare.csglive;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class StudioUi {
   public static final int CYAN = -16718337;
   public static final int GLASS = -435482857;
   public static final int EDGE = -2147424769;
   public static final int TEXT = -1640449;
   public static final int DIM = -8746336;
   public static final int RED = -50373;
   public static final int GREEN = -13246326;
   public static final int YELLOW = -11702;
   public static final int INK = -16052457;

   private StudioUi() {
   }

   public static void panel(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4) {
      var0.fill(var1, var2, var1 + var3, var2 + var4, -435482857);
      var0.fill(var1, var2, var1 + var3, var2 + 1, -16718337);
      var0.outline(var1, var2, var3, var4, -2147424769);
   }

   public static void text(GuiGraphicsExtractor var0, Font var1, String var2, int var3, int var4, int var5) {
      var0.text(var1, var2, var3, var4, var5, false);
   }

   public static void centered(GuiGraphicsExtractor var0, Font var1, String var2, int var3, int var4, int var5) {
      var0.text(var1, var2, var3 - var1.width(var2) / 2, var4, var5, false);
   }

   public static void meter(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, float var5) {
      byte var6 = 16;
      int var7 = Math.max(2, (var3 - (var6 - 1)) / var6);
      int var8 = Math.round(Math.max(0.0F, Math.min(1.0F, var5)) * (float)var6);

      for(int var9 = 0; var9 < var6; ++var9) {
         int var10 = var1 + var9 * (var7 + 1);
         int var11 = var9 < var8 ? ((double)var9 >= (double)var6 * 0.8 ? -50373 : ((double)var9 >= (double)var6 * 0.6 ? -11702 : -13246326)) : -14932683;
         var0.fill(var10, var2, var10 + var7, var2 + var4, var11);
      }

   }

   public static int pill(GuiGraphicsExtractor var0, Font var1, String var2, int var3, int var4, int var5) {
      int var6 = var1.width(var2) + 8;
      var0.fill(var3, var4, var3 + var6, var4 + 11, -871097559);
      var0.outline(var3, var4, var6, 11, var5);
      var0.text(var1, var2, var3 + 4, var4 + 2, var5, false);
      return var6;
   }

   public static final class Btn {
      public final int x;
      public final int y;
      public final int w;
      public final int h;
      public final Supplier<String> label;
      public final IntConsumer click;
      public boolean enabled = true;
      private BooleanSupplier hot = () -> false;
      private BooleanSupplier danger = () -> false;

      public Btn(int var1, int var2, int var3, int var4, Supplier<String> var5, IntConsumer var6) {
         this.x = var1;
         this.y = var2;
         this.w = var3;
         this.h = var4;
         this.label = var5;
         this.click = var6;
      }

      public Btn hot(BooleanSupplier var1) {
         this.hot = var1;
         return this;
      }

      public Btn danger(BooleanSupplier var1) {
         this.danger = var1;
         return this;
      }

      public boolean hit(double var1, double var3) {
         return this.enabled && var1 >= (double)this.x && var1 < (double)(this.x + this.w) && var3 >= (double)this.y && var3 < (double)(this.y + this.h);
      }

      public void draw(GuiGraphicsExtractor var1, Font var2, int var3, int var4) {
         boolean var5 = this.hit((double)var3, (double)var4);
         int var6;
         int var7;
         int var8;
         if (this.danger.getAsBoolean()) {
            var6 = var5 ? -38294 : -50373;
            var7 = -1;
            var8 = -20304;
         } else if (this.hot.getAsBoolean()) {
            var6 = var5 ? -11669505 : -16718337;
            var7 = -16052457;
            var8 = -4983297;
         } else {
            var6 = var5 ? -14536630 : -15327440;
            var7 = this.enabled ? -1640449 : -8746336;
            var8 = -14009513;
         }

         var1.fill(this.x, this.y, this.x + this.w, this.y + this.h, var6);
         var1.outline(this.x, this.y, this.w, this.h, var8);
         String var9 = var2.plainSubstrByWidth((String)this.label.get(), this.w - 4);
         var1.text(var2, var9, this.x + (this.w - var2.width(var9)) / 2, this.y + (this.h - 8) / 2, var7, false);
      }
   }
}
