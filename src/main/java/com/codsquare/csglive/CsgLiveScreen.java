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
      int w = this.width;
      int h = this.height;
      double aspect = Math.max(0.5, (double) mc.getWindow().getWidth() / (double) Math.max(1, mc.getWindow().getHeight()));
      this.ph = Math.max(54, Math.min((int) (h * 0.4), h - 28 - 8 - 6 - 150));
      this.pw = (int) (this.ph * aspect);
      int maxPw = (int) (w * 0.62);
      if (this.pw > maxPw) {
         this.pw = maxPw;
         this.ph = (int) (this.pw / aspect);
      }

      this.px = (w - this.pw) / 2;
      this.py = 28;
      int dockY = this.py + this.ph + 8;
      int dockH = h - dockY - 6;
      this.lx = 6;
      this.lw = w / 2 - 9;
      this.ly = dockY;
      this.lh = dockH;
      this.rx = w / 2 + 3;
      this.rw = w - 6 - this.rx;
      this.ry = dockY;
      this.rh = dockH;

      StreamAndRecordEngine.setCovered(new float[]{
         6.0F / w, 4.0F / h, (w - 6.0F) / w, 24.0F / h,
         (this.px - 3.0F) / w, (this.py - 3.0F) / h, (this.px + this.pw + 3.0F) / w, (this.py + this.ph + 3.0F) / h,
         (float) this.lx / w, (float) this.ly / h, (float) (this.lx + this.lw) / w, (float) (this.ly + this.lh) / h,
         (float) this.rx / w, (float) this.ry / h, (float) (this.rx + this.rw) / w, (float) (this.ry + this.rh) / h
      });

      this.btns.add((new StudioUi.Btn(this.px + this.pw - 66, this.py + 2, 64, 12,
         () -> "Preview: " + (CsgLiveConfig.previewEnabled ? "ON" : "OFF"),
         b -> { CsgLiveConfig.previewEnabled = !CsgLiveConfig.previewEnabled; CsgLiveConfig.save(); }
      )).hot(() -> CsgLiveConfig.previewEnabled));

      SceneManager.Scene[] scenes = SceneManager.Scene.values();
      int sceneBtnW = (this.lw - 18) / 2;
      for (int i = 0; i < scenes.length; ++i) {
         SceneManager.Scene sc = scenes[i];
         this.btns.add((new StudioUi.Btn(this.lx + 6 + (i % 2) * (sceneBtnW + 6), this.ly + 16 + (i / 2) * 22, sceneBtnW, 18,
            () -> sc.label, b -> SceneManager.setActive(sc)
         )).hot(() -> SceneManager.active() == sc));
      }

      int widBtnW = (this.lw - 12 - 12) / 5;
      for (int i = 0; i < WIDGETS.length; ++i) {
         SceneManager.Widget wid = WIDGETS[i];
         this.btns.add((new StudioUi.Btn(this.lx + 6 + i * (widBtnW + 3), this.ly + 62, widBtnW, 14,
            () -> wid.shortName,
            b -> {
               SceneManager.Layout lay = SceneManager.active().layout(wid);
               lay.visible = !lay.visible;
               CsgLiveConfig.save();
            }
         )).hot(() -> SceneManager.active().layout(wid).visible));
      }

      this.btns.add(new StudioUi.Btn(this.lx + 6, this.ly + 110, this.lw - 12 - 52, 16,
         () -> "Mic: " + AudioCaptureManager.selectedMic(), b -> AudioCaptureManager.cycleMic()));
      this.btns.add((new StudioUi.Btn(this.lx + this.lw - 6 - 48, this.ly + 110, 48, 16,
         () -> CsgLiveConfig.micEnabled ? "Mic ON" : "Mic OFF",
         b -> { CsgLiveConfig.micEnabled = !CsgLiveConfig.micEnabled; CsgLiveConfig.save(); }
      )).hot(() -> CsgLiveConfig.micEnabled));

      this.btns.add(new StudioUi.Btn(this.rx + 6, this.ry + 6, this.rw - 12, 18,
         () -> "Preset: " + CsgLiveConfig.preset().label,
         b -> { CsgLiveConfig.activePreset = CsgLiveConfig.preset().step(b == 1 ? -1 : 1).name(); CsgLiveConfig.save(); }
      ));

      int numW = (this.rw - 12 - 9) / 4;
      this.wBox = this.num(this.rx + 6, this.ry + 28, numW, "W", CsgLiveConfig.customWidth, v -> CsgLiveConfig.customWidth = v);
      this.hBox = this.num(this.rx + 6 + numW + 3, this.ry + 28, numW, "H", CsgLiveConfig.customHeight, v -> CsgLiveConfig.customHeight = v);
      this.fpsBox = this.num(this.rx + 6 + 2 * (numW + 3), this.ry + 28, numW, "FPS", CsgLiveConfig.customFps, v -> CsgLiveConfig.customFps = v);
      this.kbBox = this.num(this.rx + 6 + 3 * (numW + 3), this.ry + 28, numW, "kbps", CsgLiveConfig.customBitrateKbps, v -> CsgLiveConfig.customBitrateKbps = v);

      this.keyBox = new EditBox(this.font, this.rx + 6, this.ry + 50, this.rw - 12 - 46, 16, Component.literal("Stream Key"));
      this.keyBox.setMaxLength(128);
      this.keyBox.setValue(CsgLiveConfig.streamKey);
      this.keyBox.setHint(Component.literal("Stream Key"));
      applyKeyMask(this.keyBox);
      this.keyBox.setResponder(txt -> CsgLiveConfig.streamKey = txt.trim());
      this.addWidget(this.keyBox);

      this.btns.add(new StudioUi.Btn(this.rx + this.rw - 6 - 42, this.ry + 50, 42, 16,
         () -> this.keyVisible ? "Hide" : "Show", b -> this.keyVisible = !this.keyVisible));
      this.btns.add((new StudioUi.Btn(this.rx + 6, this.ry + 72, this.rw - 12, 20,
         () -> !StreamAndRecordEngine.isStreaming() && !StreamAndRecordEngine.wantsStream() ? "START STREAMING" : "STOP STREAMING",
         b -> StreamAndRecordEngine.toggleStream()
      )).hot(() -> !StreamAndRecordEngine.wantsStream()).danger(StreamAndRecordEngine::wantsStream));
      this.btns.add((new StudioUi.Btn(this.rx + 6, this.ry + 94, this.rw - 12, 20,
         () -> !StreamAndRecordEngine.isRecording() && !StreamAndRecordEngine.wantsRecord() ? "START RECORDING" : "STOP RECORDING",
         b -> StreamAndRecordEngine.toggleRecord()
      )).danger(StreamAndRecordEngine::wantsRecord));
      this.btns.add(new StudioUi.Btn(this.rx + 6, this.ry + 116, this.rw - 12, 20,
         () -> "MANAGE BROADCAST", b -> Minecraft.getInstance().gui.setScreen(new ManageBroadcastScreen(this))));
   }

   private void applyKeyMask(EditBox box) {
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
      Minecraft mc = Minecraft.getInstance();
      if (this.parent != null && mc.level == null) {
         this.parent.extractRenderState(g, -1, -1, delta);
      }

      g.fill(0, 0, this.width, this.height, 1426063360);
      StudioUi.panel(g, 6, 4, this.width - 12, 20);
      g.text(this.font, Component.literal("CSG LIVE STUDIO").withStyle(ChatFormatting.BOLD), 12, 10, -16718337, true);
      String sub = "by Codsquare Gaming • Modrinth Edition";
      StudioUi.text(g, this.font, sub, this.width - 12 - this.font.width(sub), 10, -8746336);
      this.drawPreview(g);
      StudioUi.panel(g, this.lx, this.ly, this.lw, this.lh);
      StudioUi.panel(g, this.rx, this.ry, this.rw, this.rh);

      for (StudioUi.Btn btn : this.btns) {
         btn.draw(g, this.font, mx, my);
      }

      StudioUi.text(g, this.font, "SCENES", this.lx + 6, this.ly + 5, -16718337);
      String enc = StreamAndRecordEngine.encoderBadge();
      StudioUi.pill(g, this.font, enc, this.lx + this.lw - 6 - (this.font.width(enc) + 8), this.ly + 3, -16718337);
      int meterX = this.lx + 6 + this.font.width("GAME AUDIO") + 6;
      int meterW = this.lw - 12 - this.font.width("GAME AUDIO") - 6;
      StudioUi.text(g, this.font, "USB MIC", this.lx + 6, this.ly + 82, -1640449);
      StudioUi.meter(g, meterX, this.ly + 82, meterW, 8, CsgLiveConfig.micEnabled && !SceneManager.isMicMuted() ? AudioCaptureManager.micLevel() : 0.0F);
      StudioUi.text(g, this.font, "GAME AUDIO", this.lx + 6, this.ly + 94, -1640449);
      if (AudioCaptureManager.gameAvailable()) {
         StudioUi.meter(g, meterX, this.ly + 94, meterW, 8, AudioCaptureManager.gameLevel());
      } else {
         StudioUi.text(g, this.font, "n/a (enable Stereo Mix)", meterX, this.ly + 94, -8746336);
      }

      PresetProfile.Resolved res = CsgLiveConfig.preset().resolve();
      boolean isCustom = CsgLiveConfig.preset() == PresetProfile.CUSTOM;
      if (this.wBox != null) this.wBox.visible = isCustom;
      if (this.hBox != null) this.hBox.visible = isCustom;
      if (this.fpsBox != null) this.fpsBox.visible = isCustom;
      if (this.kbBox != null) this.kbBox.visible = isCustom;

      if (!isCustom) {
         StudioUi.text(g, this.font, res.width() + "x" + res.height() + " • " + res.fps() + " fps • " + res.kbps() + " kbps", this.rx + 8, this.ry + 32, -8746336);
      }

      String status = StreamAndRecordEngine.statusLine();
      int statusColor = StreamAndRecordEngine.isLive() ? -13246326 : -8746336;
      StudioUi.text(g, this.font, this.font.plainSubstrByWidth(status, this.rw - 12), this.rx + 6, this.ry + 141, statusColor);

      if (this.keyBox != null) this.keyBox.extractRenderState(g, mx, my, delta);
      if (isCustom && this.wBox != null) {
         this.wBox.extractRenderState(g, mx, my, delta);
         this.hBox.extractRenderState(g, mx, my, delta);
         this.fpsBox.extractRenderState(g, mx, my, delta);
         this.kbBox.extractRenderState(g, mx, my, delta);
      }
   }

   private void drawPreview(GuiGraphicsExtractor g) {
      StudioUi.panel(g, this.px - 3, this.py - 3, this.pw + 6, this.ph + 6);
      g.fill(this.px, this.py, this.px + this.pw, this.py + this.ph, -16447475);
      if (CsgLiveConfig.previewEnabled && StreamAndRecordEngine.thumbReady()) {
         this.drawMosaic(g);
      } else {
         StudioUi.centered(g, this.font, CsgLiveConfig.previewEnabled ? "Waiting for game frame..." : "PREVIEW OFF (RAM saver)", this.px + this.pw / 2, this.py + this.ph / 2 - 4, -8746336);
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
         g.fill(this.px, this.py, this.cv[0], this.py + this.ph, -1728053248);
         g.fill(this.cv[0] + this.cv[2], this.py, this.px + this.pw, this.py + this.ph, -1728053248);
         g.fill(this.cv[0], this.py, this.cv[0] + 1, this.py + this.ph, -16718337);
         g.fill(this.cv[0] + this.cv[2] - 1, this.py, this.cv[0] + this.cv[2], this.py + this.ph, -16718337);
         g.fill(this.cv[0] + this.cv[2] / 2, this.py, this.cv[0] + this.cv[2] / 2 + 1, this.py + this.ph, 1426122239);
         int sx = this.cv[0] + this.cv[2] * 6 / 100;
         int sy = this.py + this.ph * 8 / 100;
         g.outline(sx, sy, this.cv[2] * 80 / 100, this.ph * 70 / 100, -1426075062);
         StudioUi.text(g, this.font, "9:16 SAFE", sx + 2, sy + 2, -11702);
      }

      if (this.drag != null) {
         SceneManager.rect(this.drag, SceneManager.active().layout(this.drag), this.cv[0], this.cv[1], this.cv[2], this.cv[3], this.rc);
         g.outline(this.rc[0] - 1, this.rc[1] - 1, this.rc[2] + 2, this.rc[3] + 2, -11702);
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
