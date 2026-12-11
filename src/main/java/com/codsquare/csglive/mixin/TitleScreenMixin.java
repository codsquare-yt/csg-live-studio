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

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
   protected TitleScreenMixin(Component title) {
      super(title);
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void csglive$addStudioButton(CallbackInfo callbackInfo) {
      boolean compact = this.width < 640;
      int buttonWidth = compact ? 86 : 92;
      int buttonX = compact ? 8 : this.width / 2 + 104;
      int buttonY = compact ? 8 : this.height / 4 + 48;
      this.addRenderableWidget(Button.builder(Component.literal("CSG LIVE"),
            button -> Minecraft.getInstance().setScreen(new CsgLiveScreen(this)))
            .bounds(buttonX, buttonY, buttonWidth, 20)
            .build());
   }
}
