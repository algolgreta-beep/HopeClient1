package dev.wtfpolar.menu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wtfpolar.menu.gfx.MenuGL;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.util.Uuids;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

public final class SkinFaces {
   private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("apple").resolve("skins");
   private static final long MAX_AGE = 86400000L;
   private static final Map<String, SkinFaces.Entry> FACES = new ConcurrentHashMap<>();
   private static final ExecutorService WORKER = Executors.newFixedThreadPool(2, runnable -> {
      Thread thread = new Thread(runnable, "Apple skin fetch");
      thread.setDaemon(true);
      return thread;
   });
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6L)).followRedirects(Redirect.NORMAL).build();

   private SkinFaces() {
   }

   public static int texture(String name) {
      String key = name.toLowerCase(Locale.ROOT);
      SkinFaces.Entry entry = FACES.get(key);
      if (entry == null) {
         entry = new SkinFaces.Entry();
         FACES.put(key, entry);
         submit(entry, name, key);
         return 0;
      } else {
         if (entry.retryAt > 0L && System.currentTimeMillis() > entry.retryAt && !entry.loading) {
            entry.retryAt = 0L;
            submit(entry, name, key);
         }

         if (entry.fresh && entry.pixels != null) {
            entry.fresh = false;
            ByteBuffer buf = MemoryUtil.memAlloc(256);

            for (int v : entry.pixels) {
               buf.put((byte)(v >> 16)).put((byte)(v >> 8)).put((byte)v).put((byte)(v >>> 24));
            }

            buf.flip();
            boolean first = entry.tex == 0;
            if (!first) {
               GL11.glDeleteTextures(entry.tex);
            }

            entry.tex = MenuGL.uploadNearestRGBA(buf, 8, 8);
            MemoryUtil.memFree(buf);
            if (first) {
               entry.readyAt = System.currentTimeMillis();
            }
         }

         return entry.tex;
      }
   }

   private static void submit(SkinFaces.Entry entry, String name, String key) {
      entry.loading = true;
      WORKER.submit(() -> {
         try {
            Object[] result = load(name, key);
            entry.pixels = (int[])result[0];
            entry.retryAt = (Boolean) result[1] ? System.currentTimeMillis() + 20000L : 0L;
            entry.fresh = true;
         } finally {
            entry.loading = false;
         }
      });
   }

   public static float appear(String name) {
      SkinFaces.Entry entry = FACES.get(name.toLowerCase(Locale.ROOT));
      return entry != null && entry.tex != 0 ? Math.min(1.0F, (float)(System.currentTimeMillis() - entry.readyAt) / 220.0F) : 0.0F;
   }

   private static Object[] load(String name, String key) {
      Path cached = DIR.resolve(key + ".png");

      try {
         if (Files.exists(cached) && System.currentTimeMillis() - Files.getLastModifiedTime(cached).toMillis() < 86400000L) {
            BufferedImage img = ImageIO.read(cached.toFile());
            if (img != null && img.getWidth() == 8) {
               int[] face = img.getRGB(0, 0, 8, 8, null, 0, 8);
               if (visible(face)) {
                  return new Object[]{face, false};
               }
            }
         }
      } catch (Exception var7) {
      }

      boolean retry = false;
      int[] face = null;

      try {
         BufferedImage skin = fetchMojang(name);
         if (skin != null) {
            face = face(skin);
            if (visible(face)) {
               save(cached, face);
            } else {
               face = null;
            }
         }
      } catch (Exception var6) {
         retry = true;
      }

      if (face == null) {
         face = defaultFace(name);
      }

      return new Object[]{face, retry};
   }

   private static boolean visible(int[] face) {
      int opaque = 0;

      for (int v : face) {
         if (v >>> 24 > 32) {
            opaque++;
         }
      }

      return opaque >= 16;
   }

   private static BufferedImage fetchMojang(String name) throws Exception {
      HttpResponse<String> profile = HTTP.send(
         HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name)).timeout(Duration.ofSeconds(8L)).GET().build(),
         BodyHandlers.ofString()
      );
      if (profile.statusCode() == 429 || profile.statusCode() >= 500) {
         throw new IOException("Mojang API " + profile.statusCode());
      } else if (profile.statusCode() == 200 && !profile.body().isBlank()) {
         String id = JsonParser.parseString(profile.body()).getAsJsonObject().get("id").getAsString();
         HttpResponse<String> session = HTTP.send(
            HttpRequest.newBuilder(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + id))
               .timeout(Duration.ofSeconds(8L))
               .GET()
               .build(),
            BodyHandlers.ofString()
         );
         if (session.statusCode() != 200) {
            throw new IOException("Session server " + session.statusCode());
         } else {
            JsonObject properties = JsonParser.parseString(session.body()).getAsJsonObject().getAsJsonArray("properties").get(0).getAsJsonObject();
            String decoded = new String(Base64.getDecoder().decode(properties.get("value").getAsString()), StandardCharsets.UTF_8);
            JsonObject textures = JsonParser.parseString(decoded).getAsJsonObject().getAsJsonObject("textures");
            if (textures != null && textures.has("SKIN")) {
               String url = textures.getAsJsonObject("SKIN").get("url").getAsString().replace("http://", "https://");
               HttpResponse<byte[]> png = HTTP.send(
                  HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8L)).GET().build(), BodyHandlers.ofByteArray()
               );
               return png.statusCode() == 200 ? ImageIO.read(new ByteArrayInputStream(png.body())) : null;
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private static int[] defaultFace(String name) {
      try {
         Identifier id = DefaultSkinHelper.getSkinTextures(Uuids.getOfflinePlayerUuid(name)).body().texturePath();

         int[] var3;
         try (InputStream in = ((Resource)MinecraftClient.getInstance().getResourceManager().getResource(id).orElseThrow()).getInputStream()) {
            var3 = face(ImageIO.read(in));
         }

         return var3;
      } catch (Exception var7) {
         int[] grey = new int[64];
         Arrays.fill(grey, -4602925);
         return grey;
      }
   }

   private static int[] face(BufferedImage skin) {
      int[] base = skin.getRGB(8, 8, 8, 8, null, 0, 8);
      int[] hat = skin.getRGB(40, 8, 8, 8, null, 0, 8);
      if (skin.getHeight() == 32) {
         for (int i = 0; i < 64; i++) {
            base[i] |= -16777216;
         }

         boolean anyTransparent = false;

         for (int v : hat) {
            anyTransparent |= v >>> 24 < 128;
         }

         if (!anyTransparent) {
            Arrays.fill(hat, 0);
         }
      }

      int[] out = new int[64];

      for (int i = 0; i < 64; i++) {
         int b = base[i];
         int h = hat[i];
         float ha = (h >>> 24) / 255.0F;
         float ba = (b >>> 24) / 255.0F;
         float oa = ha + ba * (1.0F - ha);
         if (oa <= 0.0F) {
            out[i] = 0;
         } else {
            int r = Math.round(((h >> 16 & 0xFF) * ha + (b >> 16 & 0xFF) * ba * (1.0F - ha)) / oa);
            int g = Math.round(((h >> 8 & 0xFF) * ha + (b >> 8 & 0xFF) * ba * (1.0F - ha)) / oa);
            int bl = Math.round(((h & 0xFF) * ha + (b & 0xFF) * ba * (1.0F - ha)) / oa);
            out[i] = Math.round(oa * 255.0F) << 24 | r << 16 | g << 8 | bl;
         }
      }

      return out;
   }

   private static void save(Path file, int[] face) {
      try {
         Files.createDirectories(file.getParent());
         BufferedImage img = new BufferedImage(8, 8, 2);
         img.setRGB(0, 0, 8, 8, face, 0, 8);
         ImageIO.write(img, "png", file.toFile());
      } catch (Exception var3) {
      }
   }

   private static final class Entry {
      volatile int[] pixels;
      volatile boolean fresh;
      volatile long retryAt;
      volatile boolean loading;
      int tex;
      long readyAt;
   }
}
