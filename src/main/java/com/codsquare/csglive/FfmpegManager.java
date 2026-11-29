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
import java.nio.file.Files;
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
      return !WINDOWS || Files.isRegularFile(exe());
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
         CompletableFuture<Boolean> fut = new CompletableFuture<>();
         future = fut;
         busy = true;
         Thread t = new Thread(() -> {
            boolean ok = false;
            try {
               ok = downloadAndExtract();
            } finally {
               busy = false;
               fut.complete(ok);
            }
         }, "csglive-ffmpeg-download");
         t.setDaemon(true);
         t.start();
         return fut;
      }
   }

   private static boolean downloadAndExtract() {
      Path dir = exe().getParent();
      Path zip = dir.resolve("ffmpeg-download.zip");

      try {
         Files.createDirectories(dir);
         status = "Downloading FFmpeg 0%";
         HttpClient client = HttpClient.newBuilder().followRedirects(Redirect.ALWAYS).connectTimeout(Duration.ofSeconds(20L)).build();
         HttpRequest req = HttpRequest.newBuilder(URI.create(URL)).header("User-Agent", "CSGLiveStudio/1.0").timeout(Duration.ofMinutes(20L)).GET().build();
         HttpResponse<InputStream> res = client.send(req, BodyHandlers.ofInputStream());
         if (res.statusCode() != 200) {
            throw new IOException("HTTP " + res.statusCode());
         }

         long total = res.headers().firstValueAsLong("content-length").orElse(-1L);
         try (InputStream in = res.body(); OutputStream out = Files.newOutputStream(zip)) {
            byte[] buf = new byte[65536];
            long readTotal = 0L;
            int n;
            while ((n = in.read(buf)) != -1) {
               out.write(buf, 0, n);
               readTotal += n;
               status = total > 0L ? "Downloading FFmpeg " + (int) (readTotal * 100L / total) + "%" : "Downloading FFmpeg " + (readTotal >> 20) + " MB";
            }
         }

         status = "Extracting ffmpeg.exe...";
         boolean found = false;
         try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
               String name = entry.getName().replace('\\', '/');
               if (!entry.isDirectory() && name.endsWith("/bin/ffmpeg.exe")) {
                  Path part = dir.resolve("ffmpeg.exe.part");
                  Files.copy(zis, part, StandardCopyOption.REPLACE_EXISTING);
                  Files.move(part, exe(), StandardCopyOption.REPLACE_EXISTING);
                  found = true;
                  break;
               }
            }
         }

         Files.deleteIfExists(zip);
         if (!found) {
            throw new IOException("ffmpeg.exe not found inside the archive");
         }
         status = "FFmpeg ready";
         return true;
      } catch (Exception e) {
         status = "FFmpeg download failed: " + e.getMessage();
         CsgLiveClient.LOGGER.warn("FFmpeg download failed", e);
         try {
            Files.deleteIfExists(zip);
         } catch (IOException ignored) {}
         return false;
      }
   }
}
