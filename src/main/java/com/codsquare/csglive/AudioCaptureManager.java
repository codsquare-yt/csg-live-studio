package com.codsquare.csglive;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

public final class AudioCaptureManager {
   public static final AudioFormat FORMAT = new AudioFormat(44100.0F, 16, 1, true, false);
   private static final DataLine.Info INFO;
   private static final int CHUNK = 1764;
   private static final AtomicInteger USERS;
   private static volatile boolean running;
   private static volatile boolean reopenMic;
   private static volatile float micLevel;
   private static volatile float gameLevel;
   private static volatile boolean gameAvailable;
   private static volatile OutputStream sink;
   private static volatile Wav wav;
   private static volatile List<String> mics;

   private AudioCaptureManager() {
   }

   public static void refreshMics() {
      ArrayList var0 = new ArrayList();

      try {
         for(Mixer.Info var4 : AudioSystem.getMixerInfo()) {
            String var5 = var4.getName();
            if (!var5.startsWith("Port ") && !var0.contains(var5) && AudioSystem.getMixer(var4).isLineSupported(INFO)) {
               var0.add(var5);
            }
         }
      } catch (Throwable var6) {
         CsgLiveClient.LOGGER.warn("Microphone scan failed", var6);
      }

      mics = var0;
   }

   public static String selectedMic() {
      List var0 = mics;
      if (var0.isEmpty()) {
         return "No mic found";
      } else {
         return var0.contains(CsgLiveConfig.micDevice) ? CsgLiveConfig.micDevice : (String)var0.get(0);
      }
   }

   public static void cycleMic() {
      List var0 = mics;
      if (var0.isEmpty()) {
         refreshMics();
      } else {
         int var1 = var0.indexOf(selectedMic());
         CsgLiveConfig.micDevice = (String)var0.get((var1 + 1) % var0.size());
         CsgLiveConfig.save();
         reopenMic = true;
      }
   }

   public static float micLevel() {
      return micLevel;
   }

   public static float gameLevel() {
      return gameLevel;
   }

   public static boolean gameAvailable() {
      return gameAvailable;
   }

   public static void acquire() {
      if (USERS.getAndIncrement() == 0) {
         refreshMics();
         running = true;
         Thread var0 = new Thread(AudioCaptureManager::loop, "csglive-audio");
         var0.setDaemon(true);
         var0.start();
      }

   }

   public static void release() {
      if (USERS.decrementAndGet() <= 0) {
         USERS.set(0);
         running = false;
      }

   }

   public static void attachSink(OutputStream var0) {
      sink = var0;
   }

   public static void detachSink() {
      OutputStream var0 = sink;
      sink = null;
      if (var0 != null) {
         try {
            var0.close();
         } catch (IOException var2) {
         }
      }

   }

   public static void startWav(Path var0) throws IOException {
      wav = new Wav(var0);
   }

   public static void stopWav() {
      Wav var0 = wav;
      wav = null;
      if (var0 != null) {
         var0.close();
      }

   }

   private static TargetDataLine open(String var0) {
      try {
         Mixer.Info[] var1 = AudioSystem.getMixerInfo();
         int var2 = var1.length;
         int var3 = 0;

         while(var3 < var2) {
            Mixer var5;
            label50: {
               Mixer.Info var4 = var1[var3];
               if (var0 == null || var4.getName().equals(var0)) {
                  var5 = AudioSystem.getMixer(var4);
                  if (var5.isLineSupported(INFO)) {
                     if (var0 != null) {
                        break label50;
                     }

                     String var6 = var4.getName().toLowerCase();
                     if (var6.contains("stereo mix") || var6.contains("what u hear") || var6.contains("loopback")) {
                        break label50;
                     }
                  }
               }

               ++var3;
               continue;
            }

            TargetDataLine var8 = (TargetDataLine)var5.getLine(INFO);
            var8.open(FORMAT, 17640);
            var8.start();
            return var8;
         }
      } catch (Throwable var7) {
         CsgLiveClient.LOGGER.warn("Could not open audio line {}", var0, var7);
      }

      return null;
   }

   private static void closeLine(TargetDataLine var0) {
      if (var0 != null) {
         try {
            var0.stop();
            var0.close();
         } catch (Throwable var2) {
         }
      }

   }

   private static void loop() {
      byte[] var0 = new byte[1764];
      byte[] var1 = new byte[1764];
      TargetDataLine var2 = null;
      TargetDataLine var3 = open((String)null);
      gameAvailable = var3 != null;

      try {
         while(running) {
            boolean var4 = CsgLiveConfig.micEnabled;
            if (reopenMic || !var4 && var2 != null) {
               closeLine(var2);
               var2 = null;
               reopenMic = false;
            }

            if (var4 && var2 == null) {
               String var5 = selectedMic();
               var2 = mics.isEmpty() ? null : open(var5);
               if (var2 == null) {
                  sleep(250L);
               }
            }

            boolean var19 = SceneManager.isMicMuted() || !var4;
            if (var2 != null) {
               int var6;
               int var7;
               for(var6 = 0; var6 < 1764 && running; var6 += var7) {
                  var7 = var2.read(var0, var6, 1764 - var6);
                  if (var7 <= 0) {
                     break;
                  }
               }

               if (var6 < 1764) {
                  Arrays.fill(var0, var6, 1764, (byte)0);
               }
            } else {
               Arrays.fill(var0, (byte)0);
               sleep(20L);
            }

            if (var19) {
               Arrays.fill(var0, (byte)0);
            }

            float var20 = rms(var0);
            micLevel = Math.max(Math.min(1.0F, var20 * 3.0F), micLevel * 0.85F);
            if (var3 != null) {
               int var21;
               for(var21 = var3.available(); var21 > 5292; var21 -= 1764) {
                  var3.read(var1, 0, 1764);
               }

               if (var21 >= 1764) {
                  var3.read(var1, 0, 1764);
               } else {
                  Arrays.fill(var1, (byte)0);
               }

               gameLevel = Math.max(Math.min(1.0F, rms(var1) * 3.0F), gameLevel * 0.85F);

               for(int var8 = 0; var8 < 1764; var8 += 2) {
                  int var9 = (short)(var0[var8] & 255 | var0[var8 + 1] << 8) + (short)(var1[var8] & 255 | var1[var8 + 1] << 8);
                  var9 = Math.max(-32768, Math.min(32767, var9));
                  var0[var8] = (byte)var9;
                  var0[var8 + 1] = (byte)(var9 >> 8);
               }
            }

            OutputStream var22 = sink;
            if (var22 != null) {
               try {
                  var22.write(var0, 0, 1764);
               } catch (IOException var16) {
                  sink = null;
               }
            }

            Wav var23 = wav;
            if (var23 != null) {
               try {
                  var23.write(var0, 1764);
               } catch (IOException var15) {
               }
            }
         }
      } catch (Throwable var17) {
         CsgLiveClient.LOGGER.warn("Audio capture stopped", var17);
      } finally {
         closeLine(var2);
         closeLine(var3);
         micLevel = 0.0F;
         gameLevel = 0.0F;
         gameAvailable = false;
      }

   }

   private static void sleep(long var0) {
      try {
         Thread.sleep(var0);
      } catch (InterruptedException var3) {
      }

   }

   private static float rms(byte[] var0) {
      double var1 = (double)0.0F;

      for(int var3 = 0; var3 < 1764; var3 += 2) {
         short var4 = (short)(var0[var3] & 255 | var0[var3 + 1] << 8);
         var1 += (double)var4 * (double)var4;
      }

      return (float)(Math.sqrt(var1 / (double)882.0F) / (double)32768.0F);
   }

   static {
      INFO = new DataLine.Info(TargetDataLine.class, FORMAT);
      USERS = new AtomicInteger();
      mics = List.of();
   }

   private static final class Wav {
      private final RandomAccessFile f;
      private long bytes;

      Wav(Path var1) throws IOException {
         this.f = new RandomAccessFile(var1.toFile(), "rw");
         this.f.setLength(0L);
         this.f.write(new byte[44]);
      }

      synchronized void write(byte[] var1, int var2) throws IOException {
         this.f.write(var1, 0, var2);
         this.bytes += (long)var2;
      }

      synchronized void close() {
         try {
            ByteBuffer var1 = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
            var1.put("RIFF".getBytes()).putInt((int)(36L + this.bytes)).put("WAVE".getBytes());
            var1.put("fmt ".getBytes()).putInt(16).putShort((short)1).putShort((short)1);
            var1.putInt(44100).putInt(88200).putShort((short)2).putShort((short)16);
            var1.put("data".getBytes()).putInt((int)this.bytes);
            this.f.seek(0L);
            this.f.write(var1.array());
            this.f.close();
         } catch (IOException var2) {
         }

      }
   }
}
