package com.codsquare.csglive;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;

public final class FfmpegManager {
   public static final String URL = "https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip";
   private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
   private static volatile String status = "";
   private static volatile boolean busy;
   private static CompletableFuture<Boolean> future;

   private FfmpegManager() {
   }

   public static Path exe() {
      return !WINDOWS ? Path.of("ffmpeg") : FabricLoader.getInstance().getGameDir().resolve("csglive").resolve("bin").resolve("ffmpeg.exe");
   }

   public static boolean isReady() {
      return !WINDOWS || Files.isRegularFile(exe(), new LinkOption[0]);
   }

   public static boolean busy() {
      return busy;
   }

   public static String status() {
      return status;
   }

   public static synchronized CompletableFuture<Boolean> ensure() {
      if (isReady()) {
         return CompletableFuture.completedFuture(true);
      } else if (future != null && !future.isDone()) {
         return future;
      } else {
         CompletableFuture var0 = new CompletableFuture();
         future = var0;
         busy = true;
         Thread var1 = new Thread(() -> {
            boolean var1 = false;

            try {
               var1 = downloadAndExtract();
            } finally {
               busy = false;
               var0.complete(var1);
            }

         }, "csglive-ffmpeg-download");
         var1.setDaemon(true);
         var1.start();
         return var0;
      }
   }

   private static boolean downloadAndExtract() {
      Path var0 = exe().getParent();
      Path var1 = var0.resolve("ffmpeg-download.zip");

      try {
         Files.createDirectories(var0);
         status = "Downloading FFmpeg 0%";
         HttpClient var2 = HttpClient.newBuilder().followRedirects(Redirect.ALWAYS).connectTimeout(Duration.ofSeconds(20L)).build();
         HttpRequest var3 = HttpRequest.newBuilder(URI.create("https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip")).header("User-Agent", "CSGLiveStudio/1.0").timeout(Duration.ofMinutes(20L)).GET().build();
         HttpResponse var4 = var2.send(var3, BodyHandlers.ofInputStream());
         if (var4.statusCode() != 200) {
            throw new IOException("HTTP " + var4.statusCode());
         } else {
            long var5 = var4.headers().firstValueAsLong("content-length").orElse(-1L);
            InputStream var7 = (InputStream)var4.body();

            try {
               OutputStream var8 = Files.newOutputStream(var1);

               try {
                  byte[] var9 = new byte[65536];

                  int var12;
                  for(long var10 = 0L; (var12 = var7.read(var9)) != -1; status = var5 > 0L ? "Downloading FFmpeg " + (int)(var10 * 100L / var5) + "%" : "Downloading FFmpeg " + (var10 >> 20) + " MB") {
                     var8.write(var9, 0, var12);
                     var10 += (long)var12;
                  }
               } catch (Throwable var18) {
                  if (var8 != null) {
                     try {
                        var8.close();
                     } catch (Throwable var16) {
                        var18.addSuppressed(var16);
                     }
                  }

                  throw var18;
               }

               if (var8 != null) {
                  var8.close();
               }
            } catch (Throwable var19) {
               if (var7 != null) {
                  try {
                     var7.close();
                  } catch (Throwable var15) {
                     var19.addSuppressed(var15);
                  }
               }

               throw var19;
            }

            if (var7 != null) {
               var7.close();
            }

            status = "Extracting ffmpeg.exe...";
            boolean var21 = false;
            ZipInputStream var22 = new ZipInputStream(Files.newInputStream(var1));

            ZipEntry var23;
            try {
               while((var23 = var22.getNextEntry()) != null) {
                  String var24 = var23.getName().replace('\\', '/');
                  if (!var23.isDirectory() && var24.endsWith("/bin/ffmpeg.exe")) {
                     Path var11 = var0.resolve("ffmpeg.exe.part");
                     Files.copy(var22, var11, new CopyOption[]{StandardCopyOption.REPLACE_EXISTING});
                     Files.move(var11, exe(), StandardCopyOption.REPLACE_EXISTING);
                     var21 = true;
                     break;
                  }
               }
            } catch (Throwable var17) {
               try {
                  var22.close();
               } catch (Throwable var14) {
                  var17.addSuppressed(var14);
               }

               throw var17;
            }

            var22.close();
            Files.deleteIfExists(var1);
            if (!var21) {
               throw new IOException("ffmpeg.exe not found inside the archive");
            } else {
               status = "FFmpeg ready";
               return true;
            }
         }
      } catch (Exception var20) {
         status = "FFmpeg download failed: " + var20.getMessage();
         CsgLiveClient.LOGGER.warn("FFmpeg download failed", var20);

         try {
            Files.deleteIfExists(var1);
         } catch (IOException var13) {
         }

         return false;
      }
   }
}
