package com.codsquare.csglive.mixin;

import com.codsquare.csglive.OverlayRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Screen.class})
public abstract class ScreenMixin {
   @Inject(
      method = {"extractRenderState"},
      at = {@At("TAIL")}
   )
   private void csglive$overlays(GuiGraphicsExtractor var1, int var2, int var3, float var4, CallbackInfo var5) {
      OverlayRenderer.renderOnScreen(var1, Minecraft.getInstance(), (Screen) (Object) this);
   }
}
