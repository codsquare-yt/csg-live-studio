package com.codsquare.csglive;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

public class CsgLiveScreen extends Screen {
   private static final SceneManager.Widget[] WIDGETS = SceneManager.Widget.values();
   private final Screen parent;
   private final List<StudioUi.Btn> btns = new ArrayList<>();
   private EditBox keyBox;
   private EditBox wBox;
   private EditBox hBox;
   private EditBox fpsBox;
   private EditBox kbBox;
   private boolean keyVisible;
   private boolean monitoring;
   private int px, py, pw, ph;
   private int lx, ly, lw, lh;
   private int rx, ry, rw, rh;
   private final int[] cv = new int[4];
   private final int[] rc = new int[4];
   private SceneManager.Widget drag;
   private int dragDx, dragDy;

   public CsgLiveScreen(Screen parent) {
      super(Component.literal("CSG Live Studio"));
      this.parent = parent;
   }

   @Override
   protected void init() {
      if (!this.monitoring) {
         this.monitoring = true;
         AudioCaptureManager.acquire();
      }

      this.btns.clear();
      Minecraft mc = Minecraft.getInstance();
      int w = Math.max(1, this.width);
      int h = Math.max(1, this.height);
      int dockH = 148;
      double aspect = Math.max(0.5, (double) Math.max(1, mc.getWindow().getWidth()) / (double) Math.max(1, mc.getWindow().getHeight()));
      this.ph = Math.max(54, h - 28 - 8 - 10 - dockH);
      this.pw = (int) (this.ph * aspect);
      int maxPw = (int) (w * 0.68);
      if (this.pw > maxPw) {
         this.pw = maxPw;
         this.ph = Math.max(1, (int) (this.pw / aspect));
      }

      this.px = (w - this.pw) / 2;
      this.py = 28;
      int dockY = this.py + this.ph + 6;
      this.lx = 6;
      this.lw = Math.max(60, w / 2 - 9);
      this.ly = dockY;
      this.lh = dockH;
      this.rx = w / 2 + 3;
      this.rw = Math.max(60, w - 6 - this.rx);
      this.ry = dockY;
      this.rh = dockH;

      StreamAndRecordEngine.setCovered(new float[]{
         6.0F / w, 4.0F / h, (w - 6.0F) / w, 24.0F / h,
         (this.px - 3.0F) / w, (this.py - 3.0F) / h, (this.px + this.pw + 3.0F) / w, (this.py + this.ph + 3.0F) / h,
         (float) this.lx / w, (float) this.ly / h, (float) (this.lx + this.lw) / w, (float) (this.ly + this.lh) / h,
         (float) this.rx / w, (float) this.ry / h, (float) (this.rx + this.rw) / w, (float) (this.ry + this.rh) / h
      });

      this.btns.add((new StudioUi.Btn(this.px + this.pw - 82, this.py + 3, 79, 13,
         () -> "Preview: " + (CsgLiveConfig.previewEnabled ? "ON" : "OFF"),
         b -> { CsgLiveConfig.previewEnabled = !CsgLiveConfig.previewEnabled; CsgLiveConfig.save(); }
      )).hot(() -> CsgLiveConfig.previewEnabled));

      SceneManager.Scene[] scenes = SceneManager.Scene.values();
      int sceneBtnW = Math.max(20, (this.lw - 18) / 2);
      for (int i = 0; i < scenes.length; ++i) {
         SceneManager.Scene sc = scenes[i];
         this.btns.add((new StudioUi.Btn(this.lx + 6 + (i % 2) * (sceneBtnW + 6), this.ly + 16 + (i / 2) * 21, sceneBtnW, 17,
            () -> sc.label, b -> SceneManager.setActive(sc)
         )).hot(() -> SceneManager.active() == sc));
      }

      int widBtnW = Math.max(16, (this.lw - 12 - 12) / 5);
      for (int i = 0; i < WIDGETS.length; ++i) {
         SceneManager.Widget wid = WIDGETS[i];
         this.btns.add((new StudioUi.Btn(this.lx + 6 + i * (widBtnW + 3), this.ly + 60, widBtnW, 14,
            () -> wid.shortName,
            b -> {
               SceneManager.Layout lay = SceneManager.active().layout(wid);
               lay.visible = !lay.visible;
               CsgLiveConfig.save();
            }
         )).hot(() -> SceneManager.active().layout(wid).visible));
      }

      this.btns.add(new StudioUi.Btn(this.lx + 6, this.ly + 106, Math.max(20, this.lw - 12 - 54), 16,
         () -> "Mic: " + AudioCaptureManager.selectedMic(), b -> AudioCaptureManager.cycleMic()));
      this.btns.add((new StudioUi.Btn(this.lx + this.lw - 6 - 50, this.ly + 106, 50, 16,
         () -> CsgLiveConfig.micEnabled ? "Mic ON" : "Mic OFF",
         b -> { CsgLiveConfig.micEnabled = !CsgLiveConfig.micEnabled; CsgLiveConfig.save(); }
      )).hot(() -> CsgLiveConfig.micEnabled));

      this.btns.add(new StudioUi.Btn(this.lx + 6, this.ly + 126, Math.max(20, this.lw - 12), 16,
         () -> "Close Studio (Back to Game)",
         b -> this.onClose()
      ));

      this.btns.add(new StudioUi.Btn(this.rx + 6, this.ry + 6, Math.max(20, this.rw - 12), 18,
         () -> "Preset: " + CsgLiveConfig.preset().label,
         b -> { CsgLiveConfig.activePreset = CsgLiveConfig.preset().step(b == 1 ? -1 : 1).name(); CsgLiveConfig.save(); }
      ));

      int numW = Math.max(18, (this.rw - 12 - 9) / 4);
      this.wBox = this.num(this.rx + 6, this.ry + 28, numW, "W", CsgLiveConfig.customWidth, v -> CsgLiveConfig.customWidth = v);
      this.hBox = this.num(this.rx + 6 + numW + 3, this.ry + 28, numW, "H", CsgLiveConfig.customHeight, v -> CsgLiveConfig.customHeight = v);
      this.fpsBox = this.num(this.rx + 6 + 2 * (numW + 3), this.ry + 28, numW, "FPS", CsgLiveConfig.customFps, v -> CsgLiveConfig.customFps = v);
      this.kbBox = this.num(this.rx + 6 + 3 * (numW + 3), this.ry + 28, numW, "kbps", CsgLiveConfig.customBitrateKbps, v -> CsgLiveConfig.customBitrateKbps = v);

      this.keyBox = new EditBox(this.font, this.rx + 6, this.ry + 48, Math.max(24, this.rw - 12 - 46), 16, Component.literal("Stream Key"));
      this.keyBox.setMaxLength(128);
      this.keyBox.setValue(CsgLiveConfig.streamKey != null ? CsgLiveConfig.streamKey : "");
      this.keyBox.setHint(Component.literal("Stream Key"));
      applyKeyMask(this.keyBox);
      this.keyBox.setResponder(txt -> CsgLiveConfig.streamKey = txt.trim());
      this.addWidget(this.keyBox);

      this.btns.add(new StudioUi.Btn(this.rx + this.rw - 6 - 42, this.ry + 48, 42, 16,
         () -> this.keyVisible ? "Hide" : "Show", b -> this.keyVisible = !this.keyVisible));
      this.btns.add((new StudioUi.Btn(this.rx + 6, this.ry + 68, Math.max(20, this.rw - 12), 19,
         () -> !StreamAndRecordEngine.isStreaming() && !StreamAndRecordEngine.wantsStream() ? "START STREAMING" : "STOP STREAMING",
         b -> StreamAndRecordEngine.toggleStream()
      )).hot(() -> !StreamAndRecordEngine.wantsStream()).danger(StreamAndRecordEngine::wantsStream));
      this.btns.add((new StudioUi.Btn(this.rx + 6, this.ry + 90, Math.max(20, this.rw - 12), 19,
         () -> !StreamAndRecordEngine.isRecording() && !StreamAndRecordEngine.wantsRecord() ? "START RECORDING" : "STOP RECORDING",
         b -> StreamAndRecordEngine.toggleRecord()
      )).danger(StreamAndRecordEngine::wantsRecord));
      this.btns.add(new StudioUi.Btn(this.rx + 6, this.ry + 112, Math.max(20, this.rw - 12), 18,
         () -> "MANAGE BROADCAST", b -> Minecraft.getInstance().gui.setScreen(new ManageBroadcastScreen(this))));
   }

   private void applyKeyMask(EditBox box) {
      if (box == null) return;
      BiFunction<String, Integer, FormattedCharSequence> fn = (txt, pos) ->
         FormattedCharSequence.forward(this.keyVisible ? txt : "*".repeat(txt.length()), Style.EMPTY);
      try {
         for (Method m : EditBox.class.getMethods()) {
            if ((m.getName().equals("addFormatter") || m.getName().equals("setFormatter")) && m.getParameterCount() == 1) {
               m.invoke(box, fn);
               return;
            }
         }
      } catch (Throwable ignored) {}
   }

   private EditBox num(int x, int y, int w, String label, int val, IntConsumer setter) {
      EditBox box = new EditBox(this.font, x, y, w, 16, Component.literal(label));
      box.setMaxLength(5);
      box.setValue(Integer.toString(val));
      box.setHint(Component.literal(label));
      box.setResponder(txt -> {
         String digits = txt.replaceAll("[^0-9]", "");
         if (!digits.equals(txt)) {
            box.setValue(digits);
            return;
         }
         if (!digits.isEmpty()) {
            try {
               setter.accept(Integer.parseInt(digits));
            } catch (NumberFormatException ignored) {}
         }
      });
      this.addWidget(box);
      return box;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void onClose() {
      CsgLiveConfig.save();
      Minecraft.getInstance().gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      StreamAndRecordEngine.setCovered(null);
      if (this.monitoring) {
         this.monitoring = false;
         AudioCaptureManager.release();
      }
      CsgLiveConfig.save();
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
      if (this.wBox == null || this.hBox == null || this.fpsBox == null || this.kbBox == null) {
         this.init();
      }

      g.fill(0, 0, this.width, this.height, 0xEC060D14);
      StudioUi.panel(g, 6, 4, this.width - 12, 20);
      g.text(this.font, Component.literal("CSG LIVE STUDIO").withStyle(ChatFormatting.BOLD), 12, 10, 0xFF00E5FF, true);
      String sub = "by Codsquare Gaming • Modrinth Edition";
      StudioUi.text(g, this.font, sub, this.width - 12 - this.font.width(sub), 10, 0xFF88A4B8);

      this.drawPreview(g);
      StudioUi.panel(g, this.lx, this.ly, this.lw, this.lh);
      StudioUi.panel(g, this.rx, this.ry, this.rw, this.rh);

      for (StudioUi.Btn btn : this.btns) {
         btn.draw(g, this.font, mx, my);
      }

      StudioUi.text(g, this.font, "SCENES", this.lx + 6, this.ly + 5, 0xFF00E5FF);
      String enc = StreamAndRecordEngine.encoderBadge();
      StudioUi.pill(g, this.font, enc, this.lx + this.lw - 6 - (this.font.width(enc) + 8), this.ly + 3, 0xFF00E5FF);

      int meterX = this.lx + 6 + this.font.width("GAME AUDIO") + 6;
      int meterW = Math.max(10, this.lw - 12 - this.font.width("GAME AUDIO") - 6);
      StudioUi.text(g, this.font, "USB MIC", this.lx + 6, this.ly + 79, 0xFFE6F4FF);
      StudioUi.meter(g, meterX, this.ly + 79, meterW, 8, CsgLiveConfig.micEnabled && !SceneManager.isMicMuted() ? AudioCaptureManager.micLevel() : 0.0F);
      StudioUi.text(g, this.font, "GAME AUDIO", this.lx + 6, this.ly + 91, 0xFFE6F4FF);
      if (AudioCaptureManager.gameAvailable()) {
         StudioUi.meter(g, meterX, this.ly + 91, meterW, 8, AudioCaptureManager.gameLevel());
      } else {
         StudioUi.text(g, this.font, "n/a (enable Stereo Mix)", meterX, this.ly + 91, 0xFF88A4B8);
      }

      PresetProfile.Resolved res = CsgLiveConfig.preset().resolve();
      boolean isCustom = CsgLiveConfig.preset() == PresetProfile.CUSTOM;
      if (this.wBox != null) this.wBox.visible = isCustom;
      if (this.hBox != null) this.hBox.visible = isCustom;
      if (this.fpsBox != null) this.fpsBox.visible = isCustom;
      if (this.kbBox != null) this.kbBox.visible = isCustom;

      if (!isCustom) {
         StudioUi.text(g, this.font, res.width() + "x" + res.height() + " • " + res.fps() + " fps • " + res.kbps() + " kbps", this.rx + 8, this.ry + 31, 0xFF9BB4C8);
      }

      String status = StreamAndRecordEngine.statusLine();
      int statusColor = StreamAndRecordEngine.isLive() ? 0xFF36E28A : 0xFF9BB4C8;
      StudioUi.text(g, this.font, this.font.plainSubstrByWidth(status, Math.max(10, this.rw - 12)), this.rx + 6, this.ry + 134, statusColor);

      if (this.keyBox != null) this.keyBox.extractRenderState(g, mx, my, delta);
      if (isCustom && this.wBox != null && this.hBox != null && this.fpsBox != null && this.kbBox != null) {
         this.wBox.extractRenderState(g, mx, my, delta);
         this.hBox.extractRenderState(g, mx, my, delta);
         this.fpsBox.extractRenderState(g, mx, my, delta);
         this.kbBox.extractRenderState(g, mx, my, delta);
      }
   }

   private void drawPreview(GuiGraphicsExtractor g) {
      StudioUi.panel(g, this.px - 3, this.py - 3, this.pw + 6, this.ph + 6);
      g.fill(this.px, this.py, this.px + this.pw, this.py + this.ph, 0xFF050A10);
      if (CsgLiveConfig.previewEnabled && StreamAndRecordEngine.thumbReady()) {
         this.drawMosaic(g);
      }

      PresetProfile.Resolved res = CsgLiveConfig.preset().resolve();
      if (res.vertical()) {
         this.cv[2] = Math.min(this.pw, (int) ((float) this.ph * 9.0F / 16.0F));
         this.cv[0] = this.px + (this.pw - this.cv[2]) / 2;
      } else {
         this.cv[0] = this.px;
         this.cv[2] = this.pw;
      }
      this.cv[1] = this.py;
      this.cv[3] = this.ph;
      OverlayRenderer.drawScene(g, this.font, this.cv[0], this.cv[1], this.cv[2], this.cv[3], this.px, this.py, this.pw, this.ph);

      if (res.vertical()) {
         g.fill(this.px, this.py, this.cv[0], this.py + this.ph, 0xB8000000);
         g.fill(this.cv[0] + this.cv[2], this.py, this.px + this.pw, this.py + this.ph, 0xB8000000);
         g.fill(this.cv[0], this.py, this.cv[0] + 1, this.py + this.ph, 0xFF00E5FF);
         g.fill(this.cv[0] + this.cv[2] - 1, this.py, this.cv[0] + this.cv[2], this.py + this.ph, 0xFF00E5FF);
         g.fill(this.cv[0] + this.cv[2] / 2, this.py, this.cv[0] + this.cv[2] / 2 + 1, this.py + this.ph, 0x5500E5FF);
         int sx = this.cv[0] + this.cv[2] * 6 / 100;
         int sy = this.py + this.ph * 8 / 100;
         g.outline(sx, sy, this.cv[2] * 80 / 100, this.ph * 70 / 100, 0xAAFFD24A);
         StudioUi.text(g, this.font, "9:16 SAFE", sx + 2, sy + 2, 0xFFFFD24A);
      }

      if (!CsgLiveConfig.previewEnabled || !StreamAndRecordEngine.thumbReady()) {
         StudioUi.centered(g, this.font, CsgLiveConfig.previewEnabled ? "Waiting for game frame..." : "PREVIEW OFF (RAM saver)", this.px + this.pw / 2, this.py + this.ph / 2 - 4, 0xFFB8D0E0);
      }

      if (this.drag != null) {
         SceneManager.rect(this.drag, SceneManager.active().layout(this.drag), this.cv[0], this.cv[1], this.cv[2], this.cv[3], this.rc);
         g.outline(this.rc[0] - 1, this.rc[1] - 1, this.rc[2] + 2, this.rc[3] + 2, 0xFFFFD24A);
      }
   }

   private void drawMosaic(GuiGraphicsExtractor g) {
      int[] thumb = StreamAndRecordEngine.thumb();
      for (int y = 0; y < 36; ++y) {
         int y0 = this.py + y * this.ph / 36;
         int y1 = this.py + (y + 1) * this.ph / 36;
         int nextX;
         for (int x = 0; x < 64; x = nextX) {
            int col = thumb[y * 64 + x];
            for (nextX = x + 1; nextX < 64 && thumb[y * 64 + nextX] == col; ++nextX) {}
            g.fill(this.px + x * this.pw / 64, y0, this.px + nextX * this.pw / 64, y1, col);
         }
      }
   }

   private boolean inPreview(double x, double y) {
      return x >= this.px && x < this.px + this.pw && y >= this.py && y < this.py + this.ph;
   }

   private SceneManager.Widget widgetAt(double x, double y) {
      SceneManager.Scene sc = SceneManager.active();
      for (int i = WIDGETS.length - 1; i >= 0; --i) {
         SceneManager.Layout lay = sc.layout(WIDGETS[i]);
         if (lay.visible) {
            SceneManager.rect(WIDGETS[i], lay, this.cv[0], this.cv[1], this.cv[2], this.cv[3], this.rc);
            if (x >= this.rc[0] && x < this.rc[0] + this.rc[2] && y >= this.rc[1] && y < this.rc[1] + this.rc[3]) {
               this.dragDx = (int) x - this.rc[0];
               this.dragDy = (int) y - this.rc[1];
               return WIDGETS[i];
            }
         }
      }
      return null;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
      double x = e.x();
      double y = e.y();
      int btn = e.button();
      for (StudioUi.Btn b : this.btns) {
         if (b.hit(x, y)) {
            this.setFocused((GuiEventListener) null);
            b.click.accept(btn);
            return true;
         }
      }
      if (btn == 0 && this.inPreview(x, y)) {
         SceneManager.Widget w = this.widgetAt(x, y);
         if (w != null) {
            this.drag = w;
            return true;
         }
      }
      return super.mouseClicked(e, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.drag != null) {
         SceneManager.Layout lay = SceneManager.active().layout(this.drag);
         float fw = SceneManager.fracW(this.drag, lay);
         float fh = SceneManager.fracH(this.drag, lay, this.cv[2], this.cv[3]);
         lay.x = Math.max(0.0F, Math.min(Math.max(0.0F, 1.0F - fw), (float) ((e.x() - this.dragDx - this.cv[0]) / Math.max(1, this.cv[2]))));
         lay.y = Math.max(0.0F, Math.min(Math.max(0.0F, 1.0F - fh), (float) ((e.y() - this.dragDy - this.cv[1]) / Math.max(1, this.cv[3]))));
         return true;
      }
      return super.mouseDragged(e, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.drag != null) {
         this.drag = null;
         CsgLiveConfig.save();
         return true;
      }
      return super.mouseReleased(e);
   }

   @Override
   public boolean mouseScrolled(double x, double y, double sx, double sy) {
      if (this.inPreview(x, y)) {
         SceneManager.Widget w = this.widgetAt(x, y);
         if (w != null) {
            SceneManager.Layout lay = SceneManager.active().layout(w);
            lay.scale = Math.max(0.3F, Math.min(4.0F, lay.scale + (float) Math.signum(sy) * 0.1F));
            CsgLiveConfig.save();
            return true;
         }
      }
      return super.mouseScrolled(x, y, sx, sy);
   }
}
