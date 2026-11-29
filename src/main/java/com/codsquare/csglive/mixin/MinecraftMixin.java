package com.codsquare.csglive.mixin;

import com.codsquare.csglive.StreamAndRecordEngine;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Minecraft.class})
public abstract class MinecraftMixin {
   @Inject(
      method = {"runTick"},
      at = {@At("TAIL")}
   )
   private void csglive$afterFrame(boolean var1, CallbackInfo var2) {
      StreamAndRecordEngine.onFrameEnd((Minecraft) (Object) this);
   }
}
