package com.codsquare.csglive;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class ManageBroadcastScreen extends Screen {
   private static final String[] PRIVACY = new String[]{"PUBLIC", "UNLISTED", "PRIVATE"};
   private final Screen parent;
   private final List<StudioUi.Btn> btns = new ArrayList();
   private EditBox titleBox;
   private int x;
   private int y;
   private int w;
   private int h;

   public ManageBroadcastScreen(Screen var1) {
      super(Component.literal("Manage Broadcast"));
      this.parent = var1;
   }

   protected void init() {
      this.btns.clear();
      this.w = Math.min(this.width - 20, 340);
      this.h = 176;
      this.x = (this.width - this.w) / 2;
      this.y = Math.max(30, (this.height - this.h) / 2);
      this.titleBox = new EditBox(this.font, this.x + 8, this.y + 40, this.w - 16, 16, Component.literal("Title"));
      this.titleBox.setMaxLength(100);
      this.titleBox.setValue(CsgLiveConfig.broadcastTitle);
      this.titleBox.setHint(Component.literal("Broadcast title"));
      this.titleBox.setResponder((var0) -> CsgLiveConfig.broadcastTitle = var0);
      this.addWidget(this.titleBox);
      this.btns.add(new StudioUi.Btn(this.x + 8, this.y + 62, this.w - 16, 18, () -> "Privacy: " + CsgLiveConfig.broadcastPrivacy, (var0) -> {
         int var1 = 0;

         for(int var2 = 0; var2 < PRIVACY.length; ++var2) {
            if (PRIVACY[var2].equals(CsgLiveConfig.broadcastPrivacy)) {
               var1 = var2;
            }
         }

         CsgLiveConfig.broadcastPrivacy = PRIVACY[(var1 + 1) % PRIVACY.length];
         CsgLiveConfig.save();
      }));
      int var1 = (this.w - 22) / 2;
      this.btns.add(new StudioUi.Btn(this.x + 8, this.y + 126, var1, 18, () -> "Re-detect encoder", (var0) -> StreamAndRecordEngine.redetectEncoder()));
      this.btns.add((new StudioUi.Btn(this.x + 14 + var1, this.y + 126, var1, 18, () -> FfmpegManager.isReady() ? "FFmpeg: installed" : "Download FFmpeg", (var0) -> FfmpegManager.ensure())).hot(FfmpegManager::isReady));
      this.btns.add((new StudioUi.Btn(this.x + 8, this.y + 148, this.w - 16, 20, () -> "SAVE & BACK", (var1x) -> this.onClose())).hot(() -> true));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      CsgLiveConfig.save();
      Minecraft.getInstance().gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
      var1.fill(0, 0, this.width, this.height, -1442840576);
      StudioUi.panel(var1, this.x, this.y, this.w, this.h);
      var1.text(this.font, Component.literal("MANAGE BROADCAST").withStyle(ChatFormatting.BOLD), this.x + 8, this.y + 8, -16718337, true);
      StudioUi.text(var1, this.font, "CSG Live Studio • Codsquare Gaming", this.x + 8, this.y + 22, -8746336);
      StudioUi.text(var1, this.font, "Title", this.x + 8, this.y + 31, -1640449);

      for(StudioUi.Btn var6 : this.btns) {
         var6.draw(var1, this.font, var2, var3);
      }

      PresetProfile.Resolved var7 = CsgLiveConfig.preset().resolve();
      StudioUi.text(var1, this.font, "Server: rtmp://a.rtmp.youtube.com/live2/", this.x + 8, this.y + 86, -1640449);
      StudioUi.text(var1, this.font, "Key: " + (CsgLiveConfig.streamKey.isEmpty() ? "(not set)" : "set (hidden)"), this.x + 8, this.y + 97, -1640449);
      Font var10001 = this.font;
      String var10002 = var7.pill();
      StudioUi.text(var1, var10001, var10002 + " • " + var7.width() + "x" + var7.height() + " • " + var7.fps() + " fps • " + var7.kbps() + " kbps", this.x + 8, this.y + 108, -8746336);
      StudioUi.text(var1, this.font, "Encoder: " + StreamAndRecordEngine.encoderBadge() + "   " + this.font.plainSubstrByWidth(StreamAndRecordEngine.statusLine(), this.w - 100), this.x + 8, this.y + 116, -13246326);
      this.titleBox.extractRenderState(var1, var2, var3, var4);
   }

   public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
      for(StudioUi.Btn var4 : this.btns) {
         if (var4.hit(var1.x(), var1.y())) {
            this.setFocused((GuiEventListener)null);
            var4.click.accept(var1.button());
            return true;
         }
      }

      return super.mouseClicked(var1, var2);
   }
}
