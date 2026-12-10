package dev.wtfpolar.overlay.storage;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ConfigStore {
   private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
      Thread thread = new Thread(r, "apple-hud-save");
      thread.setDaemon(true);
      return thread;
   });

   private ConfigStore() {
   }

   public static void writeAsync(Path path, String content) {
      WRITER.execute(() -> {
         try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8);
         } catch (Exception ignored) {
         }
      });
   }
}
