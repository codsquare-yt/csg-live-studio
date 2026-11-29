package com.codsquare.csglive;

public enum PresetProfile {
   HORIZONTAL_1080P("Horizontal 1080p", "H 1080p", 1920, 1080, 30, 4500, false, false),
   HORIZONTAL_1080P_POTATO("Horizontal 1080p Potato", "H 1080p Potato", 1920, 1080, 24, 2800, false, true),
   HORIZONTAL_720P("Horizontal 720p", "H 720p", 1280, 720, 30, 3000, false, false),
   HORIZONTAL_720P_POTATO("Horizontal 720p Potato", "H 720p Potato", 1280, 720, 20, 1600, false, true),
   VERTICAL_1080P("Vertical 1080p", "V 1080p", 1080, 1920, 30, 4500, true, false),
   VERTICAL_1080P_POTATO("Vertical 1080p Potato", "V 1080p Potato", 1080, 1920, 24, 2800, true, true),
   VERTICAL_720P("Vertical 720p", "V 720p", 720, 1280, 30, 2500, true, false),
   VERTICAL_720P_POTATO("Vertical 720p Potato", "V 720p Potato", 720, 1280, 20, 1400, true, true),
   CUSTOM("Custom...", "Custom", 1280, 720, 30, 3000, false, false);

   public final String label;
   public final String pill;
   public final int width;
   public final int height;
   public final int fps;
   public final int kbps;
   public final boolean vertical;
   public final boolean potato;

   private PresetProfile(String var3, String var4, int var5, int var6, int var7, int var8, boolean var9, boolean var10) {
      this.label = var3;
      this.pill = var4;
      this.width = var5;
      this.height = var6;
      this.fps = var7;
      this.kbps = var8;
      this.vertical = var9;
      this.potato = var10;
   }

   public Resolved resolve() {
      if (this == CUSTOM) {
         int var1 = clamp(CsgLiveConfig.customWidth, 160, 3840) & -2;
         int var2 = clamp(CsgLiveConfig.customHeight, 160, 2160) & -2;
         return new Resolved(this, var1, var2, clamp(CsgLiveConfig.customFps, 5, 60), clamp(CsgLiveConfig.customBitrateKbps, 300, 20000), false, false);
      } else {
         return new Resolved(this, this.width, this.height, this.fps, this.kbps, this.vertical, this.potato);
      }
   }

   public PresetProfile step(int var1) {
      PresetProfile[] var2 = values();
      return var2[Math.floorMod(this.ordinal() + var1, var2.length)];
   }

   public static PresetProfile byName(String var0) {
      try {
         return valueOf(var0);
      } catch (Exception var2) {
         return HORIZONTAL_720P_POTATO;
      }
   }

   private static int clamp(int var0, int var1, int var2) {
      return Math.max(var1, Math.min(var2, var0));
   }

   // $FF: synthetic method
   private static PresetProfile[] $values() {
      return new PresetProfile[]{HORIZONTAL_1080P, HORIZONTAL_1080P_POTATO, HORIZONTAL_720P, HORIZONTAL_720P_POTATO, VERTICAL_1080P, VERTICAL_1080P_POTATO, VERTICAL_720P, VERTICAL_720P_POTATO, CUSTOM};
   }

   public static record Resolved(PresetProfile preset, int width, int height, int fps, int kbps, boolean vertical, boolean potato) {
      public String pill() {
         return this.preset == PresetProfile.CUSTOM ? "CUSTOM " + this.width + "x" + this.height + "@" + this.fps : this.preset.pill.toUpperCase();
      }

      public int bufKbps() {
         return this.potato ? Math.max(200, this.kbps / 2) : this.kbps;
      }

      public String filterChain(String var1) {
         StringBuilder var2 = new StringBuilder();
         if (this.vertical) {
            var2.append("crop=ih*9/16:ih,");
         }

         var2.append("scale=").append(this.width).append(':').append(this.height).append(":flags=fast_bilinear");
         var2.append(",vflip");
         var2.append(",format=").append(var1);
         return var2.toString();
      }
   }
}
