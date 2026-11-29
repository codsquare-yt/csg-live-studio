package com.codsquare.csglive.mixin;

import com.codsquare.csglive.CsgLiveClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardHandler.class})
public abstract class KeyboardHandlerMixin {
   @Inject(
      method = {"keyPress"},
      at = {@At("HEAD")}
   )
   private void csglive$hotkeys(long var1, int var3, KeyEvent var4, CallbackInfo var5) {
      if (var3 == 1) {
         CsgLiveClient.onKey(var4);
      }

   }
}
