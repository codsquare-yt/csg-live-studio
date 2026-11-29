package com.codsquare.csglive.mixin;

import com.codsquare.csglive.CsgLiveScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({TitleScreen.class})
public abstract class TitleScreenMixin extends Screen {
   protected TitleScreenMixin(Component var1) {
      super(var1);
   }

   @Inject(
      method = {"init"},
      at = {@At("TAIL")}
   )
   private void csglive$addStudioButton(CallbackInfo var1) {
      this.addRenderableWidget(Button.builder(Component.literal("CSG Studio"), (var1x) -> Minecraft.getInstance().gui.setScreen(new CsgLiveScreen(this))).bounds(6, 6, 84, 20).build());
   }
}
