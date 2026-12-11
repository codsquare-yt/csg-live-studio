package com.codsquare.csglive;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class CsgLiveScreen extends Screen {
   private static final int BACKGROUND = 0xFF070C12;
   private static final int PANEL = 0xFF0B111A;
   private static final int PANEL_RAISED = 0xFF101A26;
   private static final int BORDER = 0xFF263746;
   private static final int CYAN = 0xFF00E5FF;
   private static final int MUTED = 0xFF8293A4;
   private static final int WHITE = 0xFFE7F3FA;
   private static final int GREEN = 0xFF37DE91;
   private static final int RED = 0xFFFF5364;
   private static final String[] NAV_ITEMS = {
         "Dashboard", "Scenes", "Sources", "Audio Mixer",
         "Stream", "Recording", "Settings", "About"
   };
   private static final String[] PLATFORMS = {"YouTube", "Kick", "Twitch", "Custom RTMP"};
   private static final String[] FORMATS = {"MP4", "MKV"};
   private static final String[] QUALITIES = {"1080p 60FPS", "1080p 30FPS", "720p 60FPS"};
   private static final String[] SAVE_LOCATIONS = {"/CSG_LIVE/", "/Videos/CSG_LIVE/", "Desktop"};

   private final Screen parent;
   private final List<Hotspot> hotspots = new ArrayList<>();
   private final List<Scene> scenes = new ArrayList<>(List.of(
         new Scene("Gameplay"), new Scene("BRB"), new Scene("Starting Soon"), new Scene("Ending")
   ));
   private final Channel[] channels = {
         new Channel("Minecraft Audio", 100), new Channel("Microphone", 100), new Channel("Discord Audio", 70)
   };

   private Layout layout;
   private int activeTab;
   private int selectedScene;
   private int selectedPlatform;
   private int formatIndex;
   private int qualityIndex;
   private int locationIndex;
   private boolean streaming;
   private boolean recording;
   private boolean lowEndMode = true;
   private boolean streamKeyVisible;
   private boolean streamKeyFocused;
   private boolean sceneSettingsOpen;
   private boolean quickSettingsOpen;
   private boolean moreOptionsOpen;
   private boolean drawingCompactContent;
   private String streamKey = "";
   private int draggingChannel = -1;
   private int scrollOffset;

   public CsgLiveScreen() {
      this(null);
   }

   public CsgLiveScreen(Screen parent) {
      super(Component.literal("CSG LIVE"));
      this.parent = parent;
   }

   public Screen parentScreen() {
      return parent;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
      graphics.fill(0, 0, width, height, BACKGROUND);
      layout = Layout.create(width, height);
      hotspots.clear();
      if (activeTab != 0) scrollOffset = 0;
      scrollOffset = Math.min(scrollOffset, layout.maxScroll);

      drawHeader(graphics, mouseX, mouseY);
      drawNavigation(graphics, mouseX, mouseY);
      if (layout.compact) {
         graphics.enableScissor(layout.contentX, layout.contentTop, layout.contentRight, layout.contentBottom);
         drawingCompactContent = true;
         drawCompactContent(graphics, mouseX, mouseY);
         drawingCompactContent = false;
         graphics.disableScissor();
      } else {
         drawDashboard(graphics, mouseX, mouseY);
      }
      drawFooter(graphics, mouseX, mouseY);
      super.render(graphics, mouseX, mouseY, delta);
   }

   private void drawHeader(GuiGraphics graphics, int mouseX, int mouseY) {
      int x = layout.margin;
      int y = layout.margin;
      panel(graphics, x, y, width - x * 2, layout.headerHeight, true);

      int logoX = x + 12;
      int logoY = y + 12;
      graphics.fill(logoX, logoY + 1, logoX + 3, logoY + 15, CYAN);
      graphics.fill(logoX + 3, logoY + 3, logoX + 6, logoY + 13, CYAN);
      graphics.fill(logoX + 6, logoY + 5, logoX + 9, logoY + 11, CYAN);
      graphics.fill(logoX + 9, logoY + 7, logoX + 12, logoY + 9, CYAN);
      text(graphics, "CSG LIVE", logoX + 19, y + 8, WHITE, true);
      text(graphics, "Stream  •  Record  •  Share", logoX + 19, y + 25, MUTED, false);

      if (layout.showBrandBadge) {
         int badgeW = layout.compact ? 126 : 190;
         int badgeX = width / 2 - badgeW / 2;
         outline(graphics, badgeX, y + 7, badgeW, layout.headerHeight - 14, BORDER, false);
         centeredText(graphics, "Codsquare Gaming", badgeX + badgeW / 2, y + 11, WHITE, true);
         if (!layout.compact) {
            centeredText(graphics, "Dream Big... Stream Bigger!", badgeX + badgeW / 2, y + 25, MUTED, false);
         }
      }

      int closeX = width - x - 27;
      int minX = closeX - 25;
      int badgeW = layout.compact ? 90 : 202;
      int badgeX = minX - badgeW - 7;
      if (badgeX > x + 145) {
         outline(graphics, badgeX, y + 11, badgeW, 22, BORDER, false);
         centeredText(graphics, layout.compact ? "1.21.11 | Fabric" : "Minecraft 1.21.11 | Fabric",
               badgeX + badgeW / 2, y + 18, MUTED, false);
      }
      drawButton(graphics, "minimize", minX, y + 9, 20, 24, "-", false, mouseX, mouseY);
      drawButton(graphics, "close", closeX, y + 9, 20, 24, "X", false, mouseX, mouseY);
   }

   private void drawNavigation(GuiGraphics graphics, int mouseX, int mouseY) {
      if (layout.compact) {
         int tabW = layout.contentWidth / NAV_ITEMS.length;
         for (int i = 0; i < NAV_ITEMS.length; i++) {
            int x = layout.contentX + i * tabW;
            boolean selected = i == activeTab;
            drawButton(graphics, "tab:" + i, x, layout.navY, tabW - 2, layout.navHeight,
                  truncate(NAV_ITEMS[i], tabW - 8), selected, mouseX, mouseY);
         }
         return;
      }

      panel(graphics, layout.navX, layout.contentTop, layout.navWidth, layout.contentBottom - layout.contentTop, false);
      for (int i = 0; i < NAV_ITEMS.length; i++) {
         int y = layout.contentTop + 9 + i * 31;
         boolean selected = i == activeTab;
         if (selected) {
            graphics.fill(layout.navX + 5, y, layout.navX + layout.navWidth - 5, y + 26, 0xFF102633);
            graphics.fill(layout.navX + 5, y + 3, layout.navX + 7, y + 23, CYAN);
         }
         text(graphics, NAV_ITEMS[i], layout.navX + 15, y + 9, selected ? CYAN : MUTED, selected);
         addHotspot("tab:" + i, layout.navX + 5, y, layout.navWidth - 10, 26);
      }
      text(graphics, "CSG LIVE", layout.navX + 11, layout.contentBottom - 39, CYAN, true);
      text(graphics, "Go Live in Minecraft!", layout.navX + 11, layout.contentBottom - 24, MUTED, false);
   }

   private void drawDashboard(GuiGraphics graphics, int mouseX, int mouseY) {
      int mainX = layout.mainX;
      int mainY = layout.contentTop;
      int mainW = layout.mainWidth;
      int mainH = layout.contentBottom - layout.contentTop;
      int gap = 8;
      if (activeTab != 0) {
         panel(graphics, mainX, mainY, mainW, mainH, true);
         text(graphics, NAV_ITEMS[activeTab].toUpperCase(), mainX + 14, mainY + 14, CYAN, true);
         text(graphics, "Studio controls", mainX + 14, mainY + 40, WHITE, true);
         text(graphics, "Adjust your live production setup here.", mainX + 14, mainY + 60, MUTED, false);
         text(graphics, "Your changes stay available while the dashboard is open.", mainX + 14, mainY + 78, MUTED, false);
         drawButton(graphics, "quick-settings", mainX + 14, mainY + 105, 118, 26,
               "Quick Settings", quickSettingsOpen, mouseX, mouseY);
         drawButton(graphics, "more-options", mainX + 140, mainY + 105, 118, 26,
               "More Options", moreOptionsOpen, mouseX, mouseY);
         int streamH = Math.min(Math.max(208, (mainH - gap) * 56 / 100), mainH - gap - 172);
         drawStreamCard(graphics, layout.rightX, mainY, layout.rightWidth, streamH, mouseX, mouseY, false);
         drawRecordingCard(graphics, layout.rightX, mainY + streamH + gap, layout.rightWidth,
               mainH - streamH - gap, mouseX, mouseY, false);
         return;
      }

      int previewH = Math.max(130, (mainH - gap) * 51 / 100);
      int lowerY = mainY + previewH + gap;
      int lowerH = mainH - previewH - gap;
      int scenesW = (mainW - gap) / 2;
      int rightX = layout.rightX;

      drawPreviewCard(graphics, mainX, mainY, mainW, previewH, mouseX, mouseY, false);
      drawScenesCard(graphics, mainX, lowerY, scenesW, lowerH, mouseX, mouseY, false);
      drawMixerCard(graphics, mainX + scenesW + gap, lowerY, mainW - scenesW - gap, lowerH, mouseX, mouseY, false);

      int rightH = mainH;
      int streamH = Math.min(Math.max(208, (rightH - gap) * 56 / 100), rightH - gap - 172);
      drawStreamCard(graphics, rightX, mainY, layout.rightWidth, streamH, mouseX, mouseY, false);
      drawRecordingCard(graphics, rightX, mainY + streamH + gap, layout.rightWidth,
            rightH - streamH - gap, mouseX, mouseY, false);
   }

   private void drawCompactContent(GuiGraphics graphics, int mouseX, int mouseY) {
      int x = layout.contentX;
      int w = layout.contentWidth;
      int y = layout.contentTop - scrollOffset;
      int gap = 8;

      if (activeTab == 0) {
         drawPreviewCard(graphics, x, y, w, 144, mouseX, mouseY, true);
         y += 144 + gap;
         drawScenesCard(graphics, x, y, w, 160, mouseX, mouseY, true);
         y += 160 + gap;
         drawMixerCard(graphics, x, y, w, 152, mouseX, mouseY, true);
         y += 152 + gap;
         drawStreamCard(graphics, x, y, w, 242, mouseX, mouseY, true);
         y += 242 + gap;
         drawRecordingCard(graphics, x, y, w, 220, mouseX, mouseY, true);
      } else {
         panel(graphics, x, y, w, 176, true);
         text(graphics, NAV_ITEMS[activeTab].toUpperCase(), x + 12, y + 12, CYAN, true);
         text(graphics, "Studio controls", x + 12, y + 37, WHITE, true);
         text(graphics, "Adjust your live production setup here.", x + 12, y + 56, MUTED, false);
         text(graphics, "Use Dashboard to access preview, scenes,", x + 12, y + 78, MUTED, false);
         text(graphics, "audio, stream, and recording controls.", x + 12, y + 92, MUTED, false);
         drawButton(graphics, "quick-settings", x + 12, y + 119, Math.max(94, w / 2 - 18), 25,
               "Quick Settings", false, mouseX, mouseY);
         drawButton(graphics, "more-options", x + w / 2 + 3, y + 119, Math.max(94, w / 2 - 18), 25,
               "More Options", false, mouseX, mouseY);
      }
   }

   private void drawPreviewCard(GuiGraphics graphics, int x, int y, int w, int h,
                                int mouseX, int mouseY, boolean compact) {
      panel(graphics, x, y, w, h, false);
      text(graphics, "Live Preview", x + 11, y + 9, WHITE, true);
      text(graphics, "(Optional)", x + 84, y + 9, MUTED, false);
      textRight(graphics, "1280 x 720  |  60 FPS", x + w - 10, y + 10, MUTED);

      int frameY = y + 29;
      int frameH = h - 40;
      int frameX = x + 8;
      int frameW = w - 16;
      drawWorldPreview(graphics, frameX, frameY, frameW, frameH);

      String status = streaming ? "LIVE" : recording ? "REC" : "OFFLINE";
      int badgeColor = streaming ? GREEN : recording ? RED : 0xFFFF5967;
      int badgeW = status.equals("OFFLINE") ? 57 : 38;
      drawPill(graphics, "preview-status", frameX + 7, frameY + 6, badgeW, 16, status, badgeColor, mouseX, mouseY);
      if (!compact && streamKeyFocused) {
         textRight(graphics, "STREAM KEY FOCUSED  •  ESC TO EXIT", frameX + frameW - 8, frameY + frameH - 12, MUTED);
      }
   }

   private void drawWorldPreview(GuiGraphics graphics, int x, int y, int w, int h) {
      graphics.fill(x, y, x + w, y + h, 0xFF111C2B);
      if (w < 20 || h < 20) return;

      int horizon = y + h * 55 / 100;
      graphics.fill(x, y, x + w, horizon, lowEndMode || Minecraft.getInstance().player == null
            ? 0xFF111D30 : 0xFF14283A);
      graphics.fill(x, horizon, x + w, y + h, 0xFF17251F);
      graphics.fill(x, horizon + h / 8, x + w, y + h, 0xFF25331F);

      int sunX = x + w * 78 / 100;
      int sunY = y + h * 22 / 100;
      graphics.fill(sunX - 5, sunY - 5, sunX + 6, sunY + 6, 0xFFB5F8FF);
      graphics.fill(x + w * 12 / 100, horizon - h / 8, x + w * 43 / 100, horizon + h / 8, 0xFF283B36);
      graphics.fill(x + w * 43 / 100, horizon - h / 14, x + w * 72 / 100, horizon + h / 9, 0xFF344A35);
      graphics.fill(x + w * 71 / 100, horizon - h / 10, x + w, horizon + h / 7, 0xFF273D34);

      int treeX = x + w * 23 / 100;
      int treeTop = horizon - h / 3;
      graphics.fill(treeX, treeTop, treeX + 5, horizon + h / 5, 0xFF594834);
      graphics.fill(treeX - 9, treeTop - 8, treeX + 14, treeTop + 8, 0xFF2C7049);
      graphics.fill(treeX - 6, treeTop - 15, treeX + 11, treeTop - 3, 0xFF338354);
      graphics.fill(x + w * 58 / 100, horizon + h / 5, x + w * 84 / 100, horizon + h / 4, 0xFF1E3544);
      graphics.fill(x + w * 61 / 100, horizon + h / 6, x + w * 80 / 100, horizon + h / 5, 0xFF2D5360);

      String hint = Minecraft.getInstance().player == null
            ? "MAIN MENU  •  WORLD PREVIEW"
            : lowEndMode ? "LOW END MODE  •  PREVIEW PAUSED" : "MINECRAFT WORLD  •  PREVIEW";
      int pillW = Math.min(w - 12, font.width(hint) + 14);
      int pillX = x + (w - pillW) / 2;
      int pillY = y + h - 23;
      graphics.fill(pillX, pillY, pillX + pillW, pillY + 17, 0xCC070C12);
      centeredText(graphics, truncate(hint, pillW - 10), x + w / 2, pillY + 5, 0xFFDCEBF4, false);
   }

   private void drawScenesCard(GuiGraphics graphics, int x, int y, int w, int h,
                               int mouseX, int mouseY, boolean compact) {
      panel(graphics, x, y, w, h, false);
      text(graphics, "Scenes", x + 10, y + 9, WHITE, true);
      int controlsX = x + w - 56;
      drawButton(graphics, "scene-add", controlsX, y + 5, 16, 18, "+", false, mouseX, mouseY);
      drawButton(graphics, "scene-remove", controlsX + 19, y + 5, 16, 18, "-", false, mouseX, mouseY);
      drawButton(graphics, "scene-settings", controlsX + 38, y + 5, 16, 18, "", sceneSettingsOpen, mouseX, mouseY);
      int gearX = controlsX + 46;
      int gearY = y + 14;
      graphics.fill(gearX - 1, gearY - 5, gearX + 2, gearY + 6, CYAN);
      graphics.fill(gearX - 5, gearY - 1, gearX + 6, gearY + 2, CYAN);
      graphics.fill(gearX - 3, gearY - 3, gearX + 4, gearY + 4, CYAN);
      graphics.fill(gearX - 1, gearY - 1, gearX + 2, gearY + 2, PANEL);

      int rowH = compact ? 25 : 27;
      int listTop = y + 31;
      int visibleRows = Math.max(1, (h - 39) / rowH);
      int count = Math.min(scenes.size(), visibleRows);
      int start = scenes.size() > count ? Math.max(0, selectedScene - count + 1) : 0;
      for (int i = 0; i < count; i++) {
         int sceneIndex = start + i;
         Scene scene = scenes.get(sceneIndex);
         int rowY = listTop + i * rowH;
         boolean selected = sceneIndex == selectedScene;
         if (selected) {
            graphics.fill(x + 7, rowY, x + w - 7, rowY + rowH - 2, 0xFF102A38);
            graphics.fill(x + 7, rowY + 3, x + 9, rowY + rowH - 5, CYAN);
         }
         text(graphics, truncate(scene.name, w - 68), x + 15, rowY + 7, selected ? WHITE : MUTED, selected);
         addHotspot("scene:" + sceneIndex, x + 7, rowY, w - 39, rowH - 2);
         drawButton(graphics, "eye:" + sceneIndex, x + w - 29, rowY + 2, 19, rowH - 6,
               scene.visible ? "◉" : "○", scene.visible, mouseX, mouseY);
      }
      if (sceneSettingsOpen) {
         text(graphics, "Scene options are ready", x + 10, y + h - 14, CYAN, false);
      }
   }

   private void drawMixerCard(GuiGraphics graphics, int x, int y, int w, int h,
                              int mouseX, int mouseY, boolean compact) {
      panel(graphics, x, y, w, h, false);
      text(graphics, "Audio Mixer", x + 10, y + 9, WHITE, true);
      int rowH = compact ? 35 : 38;
      for (int i = 0; i < channels.length; i++) {
         Channel channel = channels[i];
         int rowY = y + 31 + i * rowH;
         text(graphics, truncate(channel.name, Math.max(66, w - 76)), x + 10, rowY + 1, MUTED, false);
         int barX = x + 10;
         int barY = rowY + 17;
         int barW = Math.max(25, w - 68);
         graphics.fill(barX, barY, barX + barW, barY + 6, 0xFF1B2934);
         int filled = barW * channel.volume / 100;
         int accent = i == 1 ? CYAN : GREEN;
         if (filled > 0) graphics.fill(barX, barY, barX + filled, barY + 6, channel.muted ? BORDER : accent);
         int knobX = barX + Math.max(0, Math.min(barW - 4, filled - 2));
         graphics.fill(knobX, barY - 2, knobX + 4, barY + 8, channel.muted ? MUTED : WHITE);
         addHotspot("slider:" + i, barX, barY - 4, barW, 14);
         drawButton(graphics, "mute:" + i, x + w - 51, rowY + 11, 23, 18, "M", channel.muted, mouseX, mouseY);
         textRight(graphics, channel.volume + "%", x + w - 7, rowY + 2, channel.muted ? MUTED : WHITE);
      }
   }

   private void drawStreamCard(GuiGraphics graphics, int x, int y, int w, int h,
                               int mouseX, int mouseY, boolean compact) {
      panel(graphics, x, y, w, h, false);
      text(graphics, "Stream Status", x + 10, y + 9, WHITE, true);
      int statusColor = GREEN;
      graphics.fill(x + w - 57, y + 12, x + w - 51, y + 18, statusColor);
      textRight(graphics, streaming ? "Live" : "Ready", x + w - 9, y + 10, statusColor);

      int tileGap = 4;
      int tileW = (w - 20 - tileGap * 3) / 4;
      int tileY = y + 33;
      for (int i = 0; i < PLATFORMS.length; i++) {
         int tileX = x + 10 + i * (tileW + tileGap);
         drawButton(graphics, "platform:" + i, tileX, tileY, tileW, 27,
               truncate(PLATFORMS[i], tileW - 6), selectedPlatform == i, mouseX, mouseY);
      }

      int keyY = y + 72;
      text(graphics, "Stream Key", x + 10, keyY, MUTED, false);
      int fieldY = keyY + 15;
      int eyeW = 27;
      int fieldW = w - 20 - eyeW - 5;
      outline(graphics, x + 10, fieldY, fieldW, 24, streamKeyFocused ? CYAN : BORDER, false);
      String shownKey = streamKeyVisible ? streamKey : "*".repeat(Math.min(streamKey.length(), 28));
      if (shownKey.isEmpty()) shownKey = "Enter stream key";
      text(graphics, truncate(shownKey, fieldW - 12), x + 16, fieldY + 8,
            streamKey.isEmpty() ? MUTED : WHITE, false);
      addHotspot("stream-key", x + 10, fieldY, fieldW, 24);
      drawButton(graphics, "key-visibility", x + 15 + fieldW, fieldY, eyeW, 24,
            streamKeyVisible ? "Hide" : "Show", streamKeyVisible, mouseX, mouseY);
      if (streamKeyFocused && h >= 162) {
         text(graphics, "Type key  •  Enter done", x + 10, fieldY + 27, CYAN, false);
      }

      int buttonY = h < 180 ? y + h - 31 : y + h - 39;
      drawButton(graphics, "toggle-stream", x + 10, buttonY, w - 20, 30,
            streaming ? "STOP STREAMING" : "Start Streaming", streaming, mouseX, mouseY,
            streaming ? RED : CYAN);
   }

   private void drawRecordingCard(GuiGraphics graphics, int x, int y, int w, int h,
                                  int mouseX, int mouseY, boolean compact) {
      panel(graphics, x, y, w, h, false);
      text(graphics, "Recording", x + 10, y + 9, WHITE, true);
      textRight(graphics, recording ? "REC" : "LOCAL", x + w - 9, y + 10, recording ? RED : MUTED);
      int rowY = y + 32;
      drawSelector(graphics, "format", x + 10, rowY, w - 20, 26, "Format", FORMATS[formatIndex], mouseX, mouseY);
      drawSelector(graphics, "quality", x + 10, rowY + 34, w - 20, 26, "Quality", QUALITIES[qualityIndex], mouseX, mouseY);
      drawSelector(graphics, "location", x + 10, rowY + 68, w - 20, 26, "Save Location", SAVE_LOCATIONS[locationIndex], mouseX, mouseY);
      drawButton(graphics, "toggle-recording", x + 10, y + h - 39, w - 20, 30,
            recording ? "STOP RECORDING" : "Start Recording", recording, mouseX, mouseY,
            recording ? RED : 0xFFFF4357);
   }

   private void drawSelector(GuiGraphics graphics, String id, int x, int y, int w, int h,
                             String label, String value, int mouseX, int mouseY) {
      outline(graphics, x, y, w, h, BORDER, false);
      text(graphics, label, x + 7, y + 3, MUTED, false);
      textRight(graphics, truncate(value, w - 18), x + w - 7, y + 11, WHITE);
      addHotspot(id, x, y, w, h);
      textRight(graphics, "v", x + w - 8, y + 3, CYAN);
   }

   private void drawFooter(GuiGraphics graphics, int mouseX, int mouseY) {
      int y = height - layout.footerHeight - layout.margin;
      panel(graphics, layout.margin, y, width - layout.margin * 2, layout.footerHeight, false);
      Runtime runtime = Runtime.getRuntime();
      long used = runtime.totalMemory() - runtime.freeMemory();
      long max = runtime.maxMemory();
      String ram = "RAM " + used / 1_048_576 + "/" + max / 1_048_576 + " MB";
      String cpu = "CPU " + cpuPercent() + "%";
      String fps = "FPS " + Minecraft.getInstance().getFps();
      int x = layout.margin + 10;
      text(graphics, fps, x, y + 8, MUTED, false);
      x += font.width(fps) + 13;
      if (x + font.width(cpu) < width - 260) {
         text(graphics, cpu, x, y + 8, MUTED, false);
         x += font.width(cpu) + 13;
      }
      if (x + font.width(ram) < width - 260) {
         text(graphics, ram, x, y + 8, MUTED, false);
      }

      int moreW = layout.compact ? 66 : 86;
      int quickW = layout.compact ? 67 : 91;
      int right = width - layout.margin - 8;
      drawButton(graphics, "more-options", right - moreW, y + 4, moreW, layout.footerHeight - 8,
            layout.compact ? "More" : "More Options", moreOptionsOpen, mouseX, mouseY);
      drawButton(graphics, "quick-settings", right - moreW - quickW - 5, y + 4,
            quickW, layout.footerHeight - 8, layout.compact ? "Quick" : "Quick Settings",
            quickSettingsOpen, mouseX, mouseY);
      int lowW = layout.compact ? 76 : 125;
      int lowX = right - moreW - quickW - lowW - 16;
      drawButton(graphics, "low-end", lowX, y + 4, lowW, layout.footerHeight - 8,
            layout.compact ? (lowEndMode ? "Low: ON" : "Low: OFF")
                  : (lowEndMode ? "Low End: ON" : "Low End: OFF"),
            lowEndMode, mouseX, mouseY,
            lowEndMode ? GREEN : BORDER);

      if (quickSettingsOpen || moreOptionsOpen) {
         int menuW = Math.min(196, width - layout.margin * 2);
         int menuX = width - layout.margin - menuW;
         int menuY = y - 53;
         panel(graphics, menuX, menuY, menuW, 46, true);
         text(graphics, quickSettingsOpen ? "Quick Settings" : "More Options", menuX + 9, menuY + 7, CYAN, true);
         text(graphics, quickSettingsOpen ? "Preview and audio controls" : "Studio preferences", menuX + 9, menuY + 25, MUTED, false);
      }
   }

   private void drawButton(GuiGraphics graphics, String id, int x, int y, int w, int h,
                           String label, boolean selected, int mouseX, int mouseY) {
      drawButton(graphics, id, x, y, w, h, label, selected, mouseX, mouseY, CYAN);
   }

   private void drawButton(GuiGraphics graphics, String id, int x, int y, int w, int h,
                           String label, boolean selected, int mouseX, int mouseY, int accent) {
      if (w <= 0 || h <= 0) return;
      boolean hovered = inside(mouseX, mouseY, x, y, w, h);
      int bg = selected ? 0xFF102A38 : hovered ? PANEL_RAISED : PANEL;
      graphics.fill(x, y, x + w, y + h, bg);
      outline(graphics, x, y, w, h, selected ? accent : hovered ? 0xFF426174 : BORDER, selected);
      if (!label.isEmpty()) {
         centeredText(graphics, truncate(label, w - 8), x + w / 2, y + Math.max(2, (h - 8) / 2),
               selected ? accent : WHITE, selected);
      }
      addHotspot(id, x, y, w, h);
   }

   private void drawPill(GuiGraphics graphics, String id, int x, int y, int w, int h,
                         String label, int color, int mouseX, int mouseY) {
      graphics.fill(x, y, x + w, y + h, 0xD91B161A);
      outline(graphics, x, y, w, h, color, false);
      centeredText(graphics, label, x + w / 2, y + 4, color, true);
      addHotspot(id, x, y, w, h);
   }

   private void panel(GuiGraphics graphics, int x, int y, int w, int h, boolean glow) {
      if (w <= 0 || h <= 0) return;
      graphics.fill(x, y, x + w, y + h, PANEL);
      if (glow) {
         outline(graphics, x, y, w, h, 0x8800E5FF, true);
      } else {
         outline(graphics, x, y, w, h, BORDER, false);
      }
   }

   private void outline(GuiGraphics graphics, int x, int y, int w, int h, int color, boolean glow) {
      if (w < 2 || h < 2) return;
      if (glow) {
         graphics.fill(x, y, x + w, y + 1, 0x3300E5FF);
         graphics.fill(x, y + h - 1, x + w, y + h, 0x3300E5FF);
         graphics.fill(x, y, x + 1, y + h, 0x3300E5FF);
         graphics.fill(x + w - 1, y, x + w, y + h, 0x3300E5FF);
      }
      graphics.fill(x + 2, y, x + w - 2, y + 1, color);
      graphics.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
      graphics.fill(x, y + 2, x + 1, y + h - 2, color);
      graphics.fill(x + w - 1, y + 2, x + w, y + h - 2, color);
   }

   private void addHotspot(String id, int x, int y, int w, int h) {
      boolean clipped = drawingCompactContent;
      if (w > 0 && h > 0 && (!clipped || intersects(x, y, w, h, layout.contentX,
            layout.contentTop, layout.contentRight, layout.contentBottom))) {
         hotspots.add(new Hotspot(id, x, y, w, h, clipped));
      }
   }

   private void handleClick(String id, double mouseX, double mouseY) {
      if (id.startsWith("tab:")) {
         activeTab = parseIndex(id);
         scrollOffset = 0;
         return;
      }
      if (id.startsWith("scene:")) {
         selectedScene = Math.max(0, Math.min(scenes.size() - 1, parseIndex(id)));
         return;
      }
      if (id.startsWith("eye:")) {
         int index = parseIndex(id);
         if (index >= 0 && index < scenes.size()) scenes.get(index).visible = !scenes.get(index).visible;
         return;
      }
      if (id.startsWith("platform:")) {
         selectedPlatform = parseIndex(id);
         return;
      }
      if (id.startsWith("mute:")) {
         int index = parseIndex(id);
         channels[index].muted = !channels[index].muted;
         return;
      }
      if (id.startsWith("slider:")) {
         draggingChannel = parseIndex(id);
         updateVolume(draggingChannel, mouseX);
         return;
      }

      switch (id) {
         case "minimize", "close" -> onClose();
         case "scene-add" -> {
            scenes.add(new Scene("Scene " + (scenes.size() + 1)));
            selectedScene = scenes.size() - 1;
         }
         case "scene-remove" -> {
            if (scenes.size() > 1) {
               scenes.remove(selectedScene);
               selectedScene = Math.min(selectedScene, scenes.size() - 1);
            }
         }
         case "scene-settings" -> sceneSettingsOpen = !sceneSettingsOpen;
         case "stream-key" -> streamKeyFocused = true;
         case "key-visibility" -> streamKeyVisible = !streamKeyVisible;
         case "toggle-stream" -> streaming = !streaming;
         case "toggle-recording" -> recording = !recording;
         case "format" -> formatIndex = (formatIndex + 1) % FORMATS.length;
         case "quality" -> qualityIndex = (qualityIndex + 1) % QUALITIES.length;
         case "location" -> locationIndex = (locationIndex + 1) % SAVE_LOCATIONS.length;
         case "low-end" -> lowEndMode = !lowEndMode;
         case "quick-settings" -> {
            quickSettingsOpen = !quickSettingsOpen;
            moreOptionsOpen = false;
         }
         case "more-options" -> {
            moreOptionsOpen = !moreOptionsOpen;
            quickSettingsOpen = false;
         }
         default -> { }
      }
   }

   private void updateVolume(int channelIndex, double mouseX) {
      if (channelIndex < 0 || channelIndex >= channels.length) return;
      for (Hotspot hotspot : hotspots) {
         if (hotspot.id.equals("slider:" + channelIndex)) {
            channels[channelIndex].volume = Math.max(0,
                  Math.min(100, (int) Math.round((mouseX - hotspot.x) * 100.0 / Math.max(1, hotspot.w))));
            return;
         }
      }
   }

   private int parseIndex(String id) {
      return Integer.parseInt(id.substring(id.indexOf(':') + 1));
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         for (int i = hotspots.size() - 1; i >= 0; i--) {
            Hotspot hotspot = hotspots.get(i);
            if (hotspot.clipped && !inside(mouseX, mouseY, layout.contentX, layout.contentTop,
                  layout.contentRight - layout.contentX, layout.contentBottom - layout.contentTop)) continue;
            if (inside(mouseX, mouseY, hotspot.x, hotspot.y, hotspot.w, hotspot.h)) {
               streamKeyFocused = hotspot.id.equals("stream-key");
               handleClick(hotspot.id, mouseX, mouseY);
               return true;
            }
         }
      }
      streamKeyFocused = false;
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (draggingChannel >= 0) {
         updateVolume(draggingChannel, event.x());
         return true;
      }
      return super.mouseDragged(event, dragX, dragY);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      draggingChannel = -1;
      return super.mouseReleased(event);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (layout != null && layout.compact && inside(mouseX, mouseY, layout.contentX, layout.contentTop,
            layout.contentRight - layout.contentX, layout.contentBottom - layout.contentTop)) {
         if (activeTab == 0) {
            scrollOffset = Math.max(0, Math.min(layout.maxScroll, scrollOffset - (int) Math.signum(scrollY) * 22));
         }
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      int keyCode = event.key();
      if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
         if (streamKeyFocused) {
            streamKeyFocused = false;
            return true;
         }
         onClose();
         return true;
      }
      if (streamKeyFocused) {
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !streamKey.isEmpty()) {
            streamKey = streamKey.substring(0, streamKey.length() - 1);
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            streamKeyFocused = false;
            return true;
         }
      }
      return super.keyPressed(event);
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      int codePoint = event.codepoint();
      if (streamKeyFocused && Character.isValidCodePoint(codePoint)
            && !Character.isISOControl(codePoint) && streamKey.length() < 128) {
         streamKey += new String(Character.toChars(codePoint));
         return true;
      }
      return super.charTyped(event);
   }

   @Override
   public void onClose() {
      streamKeyFocused = false;
      Minecraft.getInstance().setScreen(parent);
   }

   private int cpuPercent() {
      java.lang.management.OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
      if (bean instanceof OperatingSystemMXBean systemBean) {
         double load = systemBean.getCpuLoad();
         return load < 0 ? 0 : (int) Math.round(load * 100);
      }
      return 0;
   }

   private String truncate(String value, int maxWidth) {
      if (maxWidth < 4) return "";
      return font.plainSubstrByWidth(value, maxWidth);
   }

   private void text(GuiGraphics graphics, String value, int x, int y, int color, boolean shadow) {
      graphics.drawString(font, value, x, y, color, shadow);
   }

   private void textRight(GuiGraphics graphics, String value, int right, int y, int color) {
      String clipped = truncate(value, Math.min(150, Math.max(0, right)));
      graphics.drawString(font, clipped, right - font.width(clipped), y, color, false);
   }

   private void centeredText(GuiGraphics graphics, String value, int centerX, int y, int color, boolean shadow) {
      graphics.drawString(font, value, centerX - font.width(value) / 2, y, color, shadow);
   }

   private boolean inside(double px, double py, int x, int y, int w, int h) {
      return px >= x && px < x + w && py >= y && py < y + h;
   }

   private boolean intersects(int x, int y, int w, int h, int left, int top, int right, int bottom) {
      return x < right && x + w > left && y < bottom && y + h > top;
   }

   private static final class Scene {
      private final String name;
      private boolean visible = true;

      private Scene(String name) {
         this.name = name;
      }
   }

   private static final class Channel {
      private final String name;
      private int volume;
      private boolean muted;

      private Channel(String name, int volume) {
         this.name = name;
         this.volume = volume;
      }
   }

   private record Hotspot(String id, int x, int y, int w, int h, boolean clipped) {
   }

   private record Layout(
         int margin,
         int headerHeight,
         int footerHeight,
         boolean compact,
         boolean showBrandBadge,
         int navX,
         int navWidth,
         int navY,
         int navHeight,
         int contentX,
         int contentTop,
         int contentBottom,
         int contentRight,
         int contentWidth,
         int mainX,
         int mainWidth,
         int rightX,
         int rightWidth,
         int maxScroll
   ) {
      private static Layout create(int width, int height) {
         int margin = width < 500 ? 5 : 8;
         int headerHeight = height < 300 ? 38 : 44;
         int footerHeight = height < 300 ? 22 : 28;
         boolean compact = width < 760 || height < 430;
         int contentX = margin;
         int contentRight = width - margin;
         int contentTop = margin + headerHeight + (compact ? 27 : 8);
         int contentBottom = height - margin - footerHeight - 5;
         int contentWidth = Math.max(40, contentRight - contentX);
         int contentHeight = Math.max(40, contentBottom - contentTop);
         int navWidth = compact ? 0 : Math.max(112, Math.min(138, width / 7));
         int rightWidth = compact ? contentWidth : Math.max(196, Math.min(232, width / 4));
         int mainX = compact ? contentX : contentX + navWidth + 8;
         int rightX = compact ? contentRight : contentRight - rightWidth;
         int mainWidth = compact ? contentWidth : Math.max(160, rightX - mainX - 8);
         int totalContent = compact ? 144 + 8 + 160 + 8 + 152 + 8 + 242 + 8 + 220 : contentHeight;
         int maxScroll = compact ? Math.max(0, totalContent - contentHeight) : 0;
         return new Layout(margin, headerHeight, footerHeight, compact, width >= 600,
               contentX, navWidth, margin + headerHeight + 8, compact ? 21 : 0,
               contentX, contentTop, contentBottom, contentRight, contentWidth,
               mainX, mainWidth, rightX, rightWidth, maxScroll);
      }
   }
}
