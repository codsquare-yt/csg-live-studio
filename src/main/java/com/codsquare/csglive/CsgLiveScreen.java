package com.codsquare.csglive;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CsgLiveScreen extends Screen {
   private static final int BACKGROUND = 0xF20A1018;
   private static final int PANEL = 0xFF111C27;
   private static final int ACCENT = 0xFF00D9FF;

   public CsgLiveScreen() {
      super(Component.literal("CSG LIVE"));
   }

   @Override
   protected void init() {
      int buttonWidth = 100;
      addRenderableWidget(Button.builder(Component.literal("Back to game"), button -> onClose())
            .bounds(width - buttonWidth - 16, height - 34, buttonWidth, 20)
            .build());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
      graphics.fill(0, 0, width, height, BACKGROUND);

      int margin = Math.max(16, width / 24);
      int headerHeight = 48;
      graphics.fill(margin, margin, width - margin, margin + headerHeight, PANEL);
      graphics.fill(margin, margin, margin + 3, margin + headerHeight, ACCENT);
      graphics.drawString(font, "CSG LIVE", margin + 16, margin + 9, 0xFFFFFFFF, true);
      graphics.drawString(font, "CREATOR CONTROL ROOM", margin + 17, margin + 27, 0xFF8EA5B7, false);

      int contentTop = margin + headerHeight + 16;
      int contentBottom = height - margin - 48;
      int gap = 12;
      int cardWidth = Math.max(90, (width - margin * 2 - gap * 2) / 3);
      String[] titles = {"LIVE STATUS", "SCENE", "AUDIO"};
      String[] values = {"READY", "GAMEPLAY", "MICROPHONE OFF"};
      int[] valueColors = {0xFF56E39F, 0xFFFFFFFF, 0xFF9AAFC0};

      for (int i = 0; i < titles.length; i++) {
         int left = margin + i * (cardWidth + gap);
         int right = i == titles.length - 1 ? width - margin : left + cardWidth;
         graphics.fill(left, contentTop, right, contentBottom, PANEL);
         graphics.fill(left, contentTop, right, contentTop + 2, i == 0 ? ACCENT : 0xFF263747);
         graphics.drawString(font, titles[i], left + 14, contentTop + 15, 0xFF8EA5B7, false);
         graphics.drawString(font, values[i], left + 14, contentTop + 34, valueColors[i], true);
         graphics.drawString(font, "Configure from your studio", left + 14, contentTop + 58, 0xFF71889B, false);
      }

      graphics.drawString(font, "F8  •  Toggle dashboard", margin, height - margin - 8, 0xFF71889B, false);
      super.render(graphics, mouseX, mouseY, delta);
   }
}
