package com.codsquare.csglive;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.locks.ReentrantLock;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.opengl.GL11;

public final class StreamAndRecordEngine {
   public static final boolean READBACK_BOTTOM_UP = true;
   public static final int TW = 64;
   public static final int TH = 36;
   private static final String RTMP_BASE = "rtmp://a.rtmp.youtube.com/live2/";
   private static final Object CTL = new Object();
   private static volatile boolean wantStream;
   private static volatile boolean wantRecord;
   private static volatile boolean running;
   private static volatile boolean curStream;
   private static volatile boolean curRecord;
   private static volatile boolean detecting;
   private static volatile boolean captureBroken;
   private static volatile Encoder encoder;
   private static volatile String status = "Idle";
   private static volatile String warn;
   private static volatile String notice;
   private static volatile long noticeUntil;
   private static volatile long startedAt;
   private static volatile PresetProfile.Resolved activeRes;
   private static volatile int framesCaptured;
   private static Process proc;
   private static WritableByteChannel pipe;
   private static Thread writer;
   private static volatile boolean writerRun;
   private static ByteBuffer frame;
   private static int frameBytes;
   private static int inW;
   private static int inH;
   private static final ReentrantLock FRAME_LOCK = new ReentrantLock();
   private static ServerSocket audioServer;
   private static boolean audioAcquired;
   private static boolean mergeNeeded;
   private static Path recVideo;
   private static Path recWav;
   private static Path recFinal;
   private static GpuBuffer readBuf;
   private static int readBufBytes;
   private static volatile boolean inFlight;
   private static long nextEncodeAt;
   private static long lastThumbAt;
   private static final int[] THUMB = new int[2304];
   private static volatile boolean thumbReady;
   private static volatile float[] covered;
   private static Method cachedTargetMethod;
   private static boolean targetMethodSearched;

   private StreamAndRecordEngine() {
   }

   private static RenderTarget resolveTarget(Minecraft mc) {
      if (!targetMethodSearched) {
         targetMethodSearched = true;
         try {
            cachedTargetMethod = Minecraft.class.getMethod("mainRenderTarget");
         } catch (Throwable ignored) {
            for (Method m : Minecraft.class.getMethods()) {
               if (m.getParameterCount() == 0 && RenderTarget.class.isAssignableFrom(m.getReturnType())) {
                  cachedTargetMethod = m;
                  break;
               }
            }
         }
      }
      if (cachedTargetMethod != null) {
         try {
            return (RenderTarget) cachedTargetMethod.invoke(mc);
         } catch (Throwable ignored) {}
      }
      return null;
   }

   public static boolean isLive() { return running; }
   public static boolean isStreaming() { return running && curStream; }
   public static boolean isRecording() { return running && curRecord; }
   public static boolean wantsStream() { return wantStream; }
   public static boolean wantsRecord() { return wantRecord; }
   public static PresetProfile.Resolved activeResolved() { return activeRes; }

   public static String encoderBadge() {
      Encoder e = encoder;
      if (e != null) return e.badge;
      return detecting ? "..." : "AUTO";
   }

   public static String notice() {
      return System.currentTimeMillis() < noticeUntil ? notice : null;
   }

   public static void notice(String msg) {
      notice = msg;
      noticeUntil = System.currentTimeMillis() + 3000L;
   }

   public static String statusLine() {
      if (FfmpegManager.busy()) return FfmpegManager.status();
      if (running) {
         long sec = (System.currentTimeMillis() - startedAt) / 1000L;
         String time = String.format("%02d:%02d:%02d", sec / 3600L, sec / 60L % 60L, sec % 60L);
         String base = (curStream ? "LIVE " : "") + (curRecord ? "REC " : "") + time;
         return warn == null ? base : base + " - " + warn;
      }
      return status;
   }

   public static int[] thumb() { return THUMB; }
   public static boolean thumbReady() { return thumbReady; }
   public static void setCovered(float[] c) { covered = c; }

   public static void toggleStream() {
      if (wantStream) {
         wantStream = false;
      } else {
         if (CsgLiveConfig.streamKey.isBlank()) {
            status = "Enter your YouTube stream key first";
            notice("Enter your stream key in CSG Studio first");
            return;
         }
         wantStream = true;
      }
      apply();
   }

   public static void toggleRecord() {
      wantRecord = !wantRecord;
      apply();
   }

   public static void redetectEncoder() {
      encoder = null;
      Thread t = new Thread(() -> {
         if (FfmpegManager.ensure().join()) detectEncoder();
      }, "csglive-detect");
      t.setDaemon(true);
      t.start();
   }

   public static void shutdown() {
      wantStream = false;
      wantRecord = false;
      synchronized (CTL) {
         if (running) {
            teardown(true);
            mergeAudio();
         }
      }
   }

   private static void apply() {
      Thread t = new Thread(StreamAndRecordEngine::applyBlocking, "csglive-control");
      t.setDaemon(true);
      t.start();
   }

   private static void applyBlocking() {
      synchronized (CTL) {
         boolean s = wantStream;
         boolean r = wantRecord;
         if (!running || s != curStream || r != curRecord) {
            if (running) {
               status = "Updating outputs...";
               teardown(true);
               mergeAudio();
            }
            if (!s && !r) {
               status = "Idle";
            } else {
               status = "Preparing FFmpeg...";
               if (!FfmpegManager.ensure().join()) {
                  wantStream = false;
                  wantRecord = false;
                  status = FfmpegManager.status();
               } else {
                  if (encoder == null) {
                     status = "Detecting encoder...";
                     detectEncoder();
                  }
                  try {
                     startPipeline(s, r);
                  } catch (Throwable ex) {
                     CsgLiveClient.LOGGER.error("Could not start the encoder", ex);
                     teardown(false);
                     wantStream = false;
                     wantRecord = false;
                     status = "Could not start FFmpeg: " + ex.getMessage();
                  }
               }
            }
         }
      }
   }

   private static void detectEncoder() {
      detecting = true;
      try {
         for (Encoder enc : new Encoder[]{Encoder.QSV, Encoder.NVENC, Encoder.AMF}) {
            if (test(enc)) {
               encoder = enc;
               return;
            }
         }
         encoder = Encoder.X264;
      } finally {
         detecting = false;
      }
   }

   private static boolean test(Encoder enc) {
      try {
         Process p = new ProcessBuilder(
            FfmpegManager.exe().toString(), "-hide_banner", "-loglevel", "error",
            "-f", "lavfi", "-i", "color=c=black:s=256x144:r=10", "-frames:v", "5",
            "-pix_fmt", enc == Encoder.QSV ? "nv12" : "yuv420p", "-c:v", enc.codec, "-f", "null", "-"
         ).redirectErrorStream(true).redirectOutput(Redirect.DISCARD).start();
         if (!p.waitFor(10L, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            return false;
         }
         return p.exitValue() == 0;
      } catch (Exception e) {
         return false;
      }
   }

   private static List<String> buildCommand(PresetProfile.Resolved res, Encoder enc, boolean stream, boolean record, int audioPort) {
      List<String> cmd = new ArrayList<>();
      cmd.add(FfmpegManager.exe().toString());
      cmd.addAll(List.of("-y", "-hide_banner", "-loglevel", "warning"));
      cmd.addAll(List.of("-f", "rawvideo", "-pixel_format", "rgba", "-video_size", inW + "x" + inH, "-framerate", String.valueOf(res.fps()), "-use_wallclock_as_timestamps", "1", "-thread_queue_size", "16", "-i", "pipe:0"));
      if (stream) {
         cmd.addAll(List.of("-f", "s16le", "-ar", "44100", "-ac", "1", "-use_wallclock_as_timestamps", "1", "-thread_queue_size", "512", "-i", "tcp://127.0.0.1:" + audioPort));
      }
      cmd.addAll(List.of("-map", "0:v:0"));
      if (stream) cmd.addAll(List.of("-map", "1:a:0"));
      cmd.addAll(List.of("-vf", res.filterChain(enc == Encoder.QSV ? "nv12" : "yuv420p"), "-fps_mode", "cfr", "-r", String.valueOf(res.fps())));
      switch (enc) {
         case QSV -> cmd.addAll(List.of("-c:v", "h264_qsv", "-preset", "veryfast"));
         case NVENC -> cmd.addAll(List.of("-c:v", "h264_nvenc", "-preset", "p1", "-tune", "ll", "-rc", "cbr"));
         case AMF -> cmd.addAll(List.of("-c:v", "h264_amf", "-usage", "lowlatency", "-quality", "speed", "-rc", "cbr"));
         default -> {
            cmd.addAll(List.of("-c:v", "libx264", "-preset", "ultrafast", "-tune", "zerolatency"));
            if (res.potato()) cmd.addAll(List.of("-threads", "2"));
         }
      }
      String bitrate = res.kbps() + "k";
      cmd.addAll(List.of("-b:v", bitrate, "-maxrate", bitrate, "-bufsize", res.bufKbps() + "k", "-g", String.valueOf(res.fps() * 2), "-bf", "0"));
      if (stream) cmd.addAll(List.of("-c:a", "aac", "-b:a", "128k", "-ar", "44100", "-ac", "2"));
      String url = RTMP_BASE + CsgLiveConfig.streamKey;
      if (stream && record) {
         cmd.addAll(List.of("-flags", "+global_header", "-f", "tee", "[f=flv:onfail=ignore]" + url + "|[f=mp4:movflags=+faststart]" + recVideo.toString().replace('\\', '/')));
      } else if (stream) {
         cmd.addAll(List.of("-f", "flv", "-flvflags", "no_duration_filesize", url));
      } else {
         cmd.addAll(List.of("-movflags", "+faststart", recVideo.toString()));
      }
      return cmd;
   }

   private static void startPipeline(boolean stream, boolean record) throws Exception {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget rt = resolveTarget(mc);
      inW = rt != null ? rt.width : Math.max(2, mc.getWindow().getWidth());
      inH = rt != null ? rt.height : Math.max(2, mc.getWindow().getHeight());

      PresetProfile.Resolved res = CsgLiveConfig.preset().resolve();
      Path gameDir = FabricLoader.getInstance().getGameDir();
      String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
      mergeNeeded = record && !stream;
      recFinal = null;
      recVideo = null;
      recWav = null;
      if (record) {
         Path recDir = gameDir.resolve("csg_recordings");
         Files.createDirectories(recDir);
         recFinal = recDir.resolve("CSG_" + stamp + ".mp4");
         recVideo = mergeNeeded ? recDir.resolve("CSG_" + stamp + ".video.mp4") : recFinal;
         recWav = mergeNeeded ? recDir.resolve("CSG_" + stamp + ".wav") : null;
      }

      Path workDir = gameDir.resolve("csglive");
      Files.createDirectories(workDir);
      frameBytes = inW * inH * 4;
      if (frame == null || frame.capacity() < frameBytes) {
         frame = ByteBuffer.allocateDirect(frameBytes);
      }
      for (int i = 0; i + 4 <= frameBytes; i += 4) frame.putInt(i, 0);

      AudioCaptureManager.acquire();
      audioAcquired = true;
      int audioPort = 0;
      if (stream) {
         audioServer = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
         audioPort = audioServer.getLocalPort();
         ServerSocket srv = audioServer;
         Thread link = new Thread(() -> {
            try {
               srv.setSoTimeout(45000);
               Socket sock = srv.accept();
               sock.setTcpNoDelay(true);
               AudioCaptureManager.attachSink(sock.getOutputStream());
            } catch (Exception e) {
               CsgLiveClient.LOGGER.warn("Audio link to ffmpeg was not established", e);
            } finally {
               try { srv.close(); } catch (IOException ignored) {}
            }
         }, "csglive-audio-link");
         link.setDaemon(true);
         link.start();
      }
      if (recWav != null) AudioCaptureManager.startWav(recWav);

      List<String> cmd = buildCommand(res, encoder, stream, record, audioPort);
      CsgLiveClient.LOGGER.info("Starting ffmpeg: {}", String.join(" ", cmd).replace(CsgLiveConfig.streamKey, "****"));
      ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(Redirect.to(workDir.resolve("ffmpeg.log").toFile()));
      Process p = pb.start();
      proc = p;
      pipe = Channels.newChannel(p.getOutputStream());
      activeRes = res;
      framesCaptured = 0;
      warn = null;
      startedAt = System.currentTimeMillis();
      nextEncodeAt = 0L;
      curStream = stream;
      curRecord = record;
      running = true;
      status = "Running";
      writerRun = true;
      int fps = res.fps();
      writer = new Thread(() -> writerLoop(fps), "csglive-writer");
      writer.setDaemon(true);
      writer.start();
      p.onExit().thenAccept(exited -> {
         if (proc == exited && writerRun) {
            Thread crash = new Thread(() -> handleCrash(exited), "csglive-crash");
            crash.setDaemon(true);
            crash.start();
         }
      });
   }

   private static void writerLoop(int fps) {
      long interval = 1000000000L / fps;
      long start = System.nanoTime();
      long next = start;
      boolean warned = false;

      while (writerRun) {
         FRAME_LOCK.lock();
         try {
            frame.limit(frameBytes).position(0);
            while (frame.hasRemaining()) pipe.write(frame);
         } catch (IOException e) {
            break;
         } finally {
            FRAME_LOCK.unlock();
         }

         if (!warned && framesCaptured == 0 && System.nanoTime() - start > 4000000000L) {
            warned = true;
            warn = captureBroken ? "frame capture failed (see latest.log)" : "no frames captured yet";
         }

         next += interval;
         long wait = next - System.nanoTime();
         if (wait > 0L) LockSupport.parkNanos(wait);
         else if (wait < -interval * 4L) next = System.nanoTime();
      }
   }

   private static void handleCrash(Process p) {
      synchronized (CTL) {
         if (proc == p && running) {
            int code = -1;
            try { code = p.exitValue(); } catch (IllegalThreadStateException ignored) {}
            teardown(false);
            mergeAudio();
            wantStream = false;
            wantRecord = false;
            status = "FFmpeg stopped (code " + code + "). See .minecraft/csglive/ffmpeg.log";
            notice("FFmpeg stopped - check csglive/ffmpeg.log");
         }
      }
   }

   private static void teardown(boolean graceful) {
      writerRun = false;
      Thread w = writer;
      if (w != null) {
         try { w.join(2000L); } catch (InterruptedException ignored) {}
      }
      try { if (pipe != null) pipe.close(); } catch (IOException ignored) {}
      Process p = proc;
      if (p != null) {
         try {
            if (!p.waitFor(graceful ? 15L : 2L, TimeUnit.SECONDS)) p.destroyForcibly();
         } catch (InterruptedException e) {
            p.destroyForcibly();
         }
      }
      AudioCaptureManager.detachSink();
      AudioCaptureManager.stopWav();
      try { if (audioServer != null) audioServer.close(); } catch (IOException ignored) {}
      audioServer = null;
      if (audioAcquired) {
         AudioCaptureManager.release();
         audioAcquired = false;
      }
      running = false;
      curStream = false;
      curRecord = false;
      proc = null;
      pipe = null;
      writer = null;
      activeRes = null;
   }

   private static void mergeAudio() {
      if (mergeNeeded && recVideo != null && recFinal != null) {
         mergeNeeded = false;
         try {
            if (recWav != null && Files.size(recWav) > 44L && Files.isRegularFile(recVideo)) {
               status = "Merging audio into MP4...";
               Process p = new ProcessBuilder(
                  FfmpegManager.exe().toString(), "-y", "-hide_banner", "-loglevel", "error",
                  "-i", recVideo.toString(), "-i", recWav.toString(), "-c:v", "copy", "-c:a", "aac", "-b:a", "160k", "-shortest", recFinal.toString()
               ).redirectErrorStream(true).redirectOutput(Redirect.DISCARD).start();
               if (p.waitFor(180L, TimeUnit.SECONDS) && p.exitValue() == 0 && Files.isRegularFile(recFinal)) {
                  Files.deleteIfExists(recVideo);
                  Files.deleteIfExists(recWav);
                  status = "Saved " + recFinal.getFileName();
                  return;
               }
               p.destroyForcibly();
            }
            if (Files.isRegularFile(recVideo)) {
               Files.move(recVideo, recFinal, StandardCopyOption.REPLACE_EXISTING);
               status = "Saved " + recFinal.getFileName() + " (no audio)";
            }
         } catch (Exception e) {
            CsgLiveClient.LOGGER.warn("Audio merge failed", e);
            status = "Recording kept in csg_recordings (merge failed)";
         }
      }
   }

   private static boolean studioOpen(Minecraft mc) {
      Screen s = mc.gui.screen();
      return s instanceof CsgLiveScreen || s instanceof ManageBroadcastScreen;
   }

   public static void onFrameEnd(Minecraft mc) {
      if (captureBroken || inFlight) return;
      try {
         RenderTarget rt = resolveTarget(mc);
         int w = rt != null ? rt.width : mc.getWindow().getWidth();
         int h = rt != null ? rt.height : mc.getWindow().getHeight();
         if (w <= 0 || h <= 0) return;

         long now = System.nanoTime();
         boolean isStudio = studioOpen(mc);
         boolean needEncode = running && !isStudio && now >= nextEncodeAt && w == inW && h == inH;
         if (running && !isStudio && (w != inW || h != inH)) {
            warn = "window was resized - restore the original size";
         }

         long thumbDelay = isStudio ? 160000000L : 1000000000L;
         boolean needThumb = CsgLiveConfig.previewEnabled && now - lastThumbAt >= thumbDelay;
         if (!needEncode && !needThumb) return;

         if (needEncode) {
            PresetProfile.Resolved res = activeRes;
            nextEncodeAt = now + (res == null ? 33000000L : 900000000L / res.fps());
         }
         if (needThumb) lastThumbAt = now;

         int bytes = w * h * 4;
         if (rt != null && rt.getColorTexture() != null) {
            if (readBuf == null || readBufBytes != bytes) {
               if (readBuf != null) readBuf.close();
               readBuf = RenderSystem.getDevice().createBuffer(() -> "csglive readback", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, bytes);
               readBufBytes = bytes;
            }
            CommandEncoder ce = RenderSystem.getDevice().createCommandEncoder();
            inFlight = true;
            ce.copyTextureToBuffer(rt.getColorTexture(), readBuf, 0, () -> {
               try (GpuBuffer.MappedView view = ce.mapBuffer(readBuf, true, false)) {
                  ByteBuffer data = view.data();
                  if (needEncode && frame != null && FRAME_LOCK.tryLock()) {
                     try {
                        frame.put(0, data, 0, Math.min(Math.min(bytes, frameBytes), data.capacity()));
                        ++framesCaptured;
                     } finally {
                        FRAME_LOCK.unlock();
                     }
                  }
                  if (needThumb) sampleThumb(data, w, h);
               } catch (Throwable t) {
                  fail(t);
               } finally {
                  inFlight = false;
               }
            }, 0);
         } else {
            // OpenGL 3.3 direct backbuffer fallback for Minecraft 26.3
            if (frame == null || frame.capacity() < bytes) {
               frame = ByteBuffer.allocateDirect(bytes);
            }
            if (FRAME_LOCK.tryLock()) {
               try {
                  frame.position(0).limit(bytes);
                  GL11.glReadBuffer(GL11.GL_BACK);
                  GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, frame);
                  if (needEncode) ++framesCaptured;
                  if (needThumb) sampleThumb(frame, w, h);
               } finally {
                  FRAME_LOCK.unlock();
               }
            }
         }
      } catch (Throwable t) {
         inFlight = false;
         fail(t);
      }
   }

   private static void fail(Throwable t) {
      captureBroken = true;
      warn = "frame capture failed (see latest.log)";
      status = "Frame capture API error: " + t;
      CsgLiveClient.LOGGER.error("CSG Live Studio frame capture failed - disabled for this session", t);
   }

   private static void sampleThumb(ByteBuffer buf, int w, int h) {
      float[] cov = covered;
      for (int y = 0; y < 36; ++y) {
         int sy = Math.min(h - 1, (y * h + h / 2) / 36);
         int fy = h - 1 - sy;
         float ny = (y + 0.5F) / 36.0F;
         for (int x = 0; x < 64; ++x) {
            float nx = (x + 0.5F) / 64.0F;
            if (cov == null || !isCovered(cov, nx, ny)) {
               int sx = Math.min(w - 1, (x * w + w / 2) / 64);
               int idx = (fy * w + sx) * 4;
               int r = buf.get(idx) & 240;
               int g = buf.get(idx + 1) & 240;
               int b = buf.get(idx + 2) & 240;
               THUMB[y * 64 + x] = -16777216 | (r << 16) | (g << 8) | b;
            }
         }
      }
      thumbReady = true;
   }

   private static boolean isCovered(float[] cov, float x, float y) {
      for (int i = 0; i + 3 < cov.length; i += 4) {
         if (x >= cov[i] && x <= cov[i + 2] && y >= cov[i + 1] && y <= cov[i + 3]) return true;
      }
      return false;
   }

   public enum Encoder {
      QSV("h264_qsv", "QSV"),
      NVENC("h264_nvenc", "NVENC"),
      AMF("h264_amf", "AMF"),
      X264("libx264", "x264");

      public final String codec;
      public final String badge;

      Encoder(String codec, String badge) {
         this.codec = codec;
         this.badge = badge;
      }
   }
}