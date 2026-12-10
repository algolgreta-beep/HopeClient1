package dev.wtfpolar.menu;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import dev.wtfpolar.menu.gfx.GhostRenderer;
import dev.wtfpolar.menu.gfx.LogoTexture;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public final class AppleSplash {
   private static final int ACCENT = -14131784;
   private static final int TEXT = -14932683;
   private static final int TEXT_2 = -7300954;
   private static final int TRACK = -2565928;

   private static final float LOGO = 190.0F;
   private static final float BUILD0 = 0.15F, BUILD1 = 1.9F, FLY = 0.85F;

   private static List<Piece> pieces;
   private static boolean piecesFailed;

   private AppleSplash() {
   }

   private static final class Piece {
      float u0, v0, u1, v1;
      float hx, hy, size;
      float polar, r0, ang, dist, rot, order;
   }

   private static List<Piece> pieces() {
      if (pieces != null || piecesFailed) return pieces;
      try (InputStream in = AppleSplash.class.getResourceAsStream("/assets/client/textures/menu/logo.png")) {
         BufferedImage img = ImageIO.read(in);
         int w = img.getWidth(), h = img.getHeight();
         int grid = 22;
         int cell = Math.max(1, w / grid);
         float unit = LOGO / w;
         Random rnd = new Random(7);
         List<Piece> out = new ArrayList<>();
         for (int ty = 0; ty < h; ty += cell) {
            for (int tx = 0; tx < w; tx += cell) {
               int maxA = 0;
               for (int y = ty; y < Math.min(h, ty + cell); y += 2) {
                  for (int x = tx; x < Math.min(w, tx + cell); x += 2) maxA = Math.max(maxA, img.getRGB(x, y) >>> 24);
               }
               if (maxA < 12) continue;
               Piece p = new Piece();
               p.u0 = tx / (float) w;
               p.v0 = ty / (float) h;
               p.u1 = Math.min(w, tx + cell) / (float) w;
               p.v1 = Math.min(h, ty + cell) / (float) h;
               p.size = cell * unit;
               p.hx = (tx + cell / 2.0F - w / 2.0F) * unit;
               p.hy = (ty + cell / 2.0F - h / 2.0F) * unit;
               p.polar = (float) Math.atan2(p.hy, p.hx);
               p.r0 = (float) Math.hypot(p.hx, p.hy);
               p.ang = p.polar + 1.6F + rnd.nextFloat();
               p.dist = 520.0F + rnd.nextFloat() * 380.0F;
               p.rot = (rnd.nextFloat() - 0.5F) * 7.0F;
               p.order = Math.min(1.0F, p.r0 / (LOGO * 0.62F)) * 0.6F + rnd.nextFloat() * 0.4F;
               out.add(p);
            }
         }
         pieces = out;
      } catch (Exception e) {
         piecesFailed = true;
      }
      return pieces;
   }

   private static float easeOut(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      float u = 1.0F - t;
      return 1.0F - u * u * u * u;
   }

   private static float smooth(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return t * t * (3.0F - 2.0F * t);
   }

   public static boolean drawFull(MinecraftClient client, float elapsed, float progress, long nowMs) {
      int fbW = client.getWindow().getFramebufferWidth();
      int fbH = client.getWindow().getFramebufferHeight();
      if (fbW <= 0 || fbH <= 0) return false;
      MenuGL.scale = Math.min(fbW / 1920.0F, fbH / 1080.0F);
      MenuGL.offsetX = 0.0F;
      MenuGL.offsetY = (fbH - 1080.0F * MenuGL.scale) / 2.0F;
      float designW = fbW / MenuGL.scale;
      float t = nowMs / 1000.0F;

      if (!MenuGL.begin()) return false;
      try {
         GhostRenderer.drawBackground(t);

         float cx = designW / 2.0F;
         float cy = 470.0F;
         int tex = LogoTexture.get();
         List<Piece> list = pieces();

         float built = smooth((elapsed - (BUILD1 - 0.2F)) / 0.45F);
         float after = Math.max(0.0F, elapsed - BUILD1);
         float breathe = 1.0F + 0.012F * (float) Math.sin(after * 2.2F);

         if (list != null && built < 1.0F) {
            float span = BUILD1 - FLY - BUILD0;
            for (Piece p : list) {
               float st = BUILD0 + p.order * span;
               float k = easeOut((elapsed - st) / FLY);
               if (k <= 0.0F) continue;
               float ang = p.ang + (p.polar - p.ang) * k;
               float rad = p.dist + (p.r0 - p.dist) * k;
               float x = cx + (float) Math.cos(ang) * rad;
               float y = cy + (float) Math.sin(ang) * rad;
               if (k >= 0.999F) {
                  x = cx + p.hx;
                  y = cy + p.hy;
               }
               float sc = 0.35F + 0.65F * k;
               float a = Math.min(1.0F, k * 2.2F) * (1.0F - built);
               float rot = p.rot * (1.0F - k) * (1.0F - k);
               float s = p.size * sc + 0.6F;
               MenuGL.textureRegionRotated(tex, x, y, s, s, rot, a, -1, p.u0, p.v0, p.u1, p.v1);
            }
         }

         if (list == null || built > 0.0F) {
            float a = list == null ? smooth(elapsed / 0.5F) : built;
            MenuGL.textureRotated(tex, cx, cy, LOGO * breathe, 0.0F, a, -1);
         }

         float sweep = (after - 0.1F) / 0.8F;
         if (sweep > 0.0F && sweep < 1.0F) {
            float bx = cx - LOGO * 0.7F + sweep * LOGO * 1.4F;
            MenuGL.setClip(cx - LOGO / 2.0F, cy - LOGO / 2.0F, LOGO, LOGO, 0.0F, 0.0F);
            MenuGL.rect(bx - 18.0F, cy - LOGO / 2.0F, 36.0F, LOGO, 18.0F).fill(1308622847).draw();
            MenuGL.resetClip();
         }

         float ta = easeOut((elapsed - BUILD1 - 0.2F) / 0.6F);
         if (list == null) ta = smooth(elapsed / 0.5F);
         if (ta > 0.0F) {
            MenuGL.setAlpha(ta);
            float rise = (1.0F - ta) * 14.0F;
            TextCache.draw(TextCache.Face.SEMIBOLD, 34.0F, "Apple", cx, cy + LOGO / 2.0F + 62.0F + rise, TEXT, TextCache.Align.CENTER);
            int dots = (int) ((nowMs / 420L) % 4L);
            TextCache.draw(TextCache.Face.MEDIUM, 13.0F, "Загрузка ресурсов" + ".".repeat(dots), cx, cy + LOGO / 2.0F + 94.0F + rise,
                  TEXT_2, TextCache.Align.CENTER);
            MenuGL.setAlpha(1.0F);
         }

         float ba = smooth(elapsed / 0.4F);
         MenuGL.setAlpha(ba);
         float bw = 360.0F, bh = 6.0F, bx = cx - bw / 2.0F, by = 790.0F;
         MenuGL.rect(bx, by, bw, bh, 3.0F).fill(TRACK).draw();
         float fill = Math.max(bh, bw * progress);
         MenuGL.rect(bx, by, fill, bh, 3.0F).fill(ACCENT).shadow(1076387256, 10.0F, 0.0F, 2.0F, 0.0F).draw();
         float sw = (t * 0.55F) % 1.0F;
         MenuGL.rect(bx + Math.max(0.0F, fill - 40.0F) * sw, by, Math.min(40.0F, fill), bh, 3.0F).fill(1442840575).draw();
         TextCache.draw(TextCache.Face.SEMIBOLD, 12.0F, (int) (progress * 100.0F) + "%", cx, by + 34.0F,
               TEXT, TextCache.Align.CENTER);
         TextCache.draw(TextCache.Face.MEDIUM, 10.6F, "Apple · 2026", cx, 1040.0F,
               -5131855, TextCache.Align.CENTER);
         MenuGL.setAlpha(1.0F);
      } catch (RuntimeException ex) {
         return false;
      } finally {
         MenuGL.setAlpha(1.0F);
         MenuGL.end();
      }
      return true;
   }

   public static void drawSimple(DrawContext ctx, MinecraftClient client, float alpha, float progress, long nowMs) {
      int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
      if (a <= 3) return;
      int w = ctx.getScaledWindowWidth();
      int h = ctx.getScaledWindowHeight();
      boolean dark = AppleMenuScreen.darkBackgroundEnabled();
      ctx.fill(0, 0, w, h, (a << 24) | (dark ? 0x000000 : 0xF4F8FE));

      int bw = Math.min(w / 3, 180);
      int bx = w / 2 - bw / 2;
      int by = (int) (h * 0.73F);
      ctx.fill(bx, by, bx + bw, by + 3, (a << 24) | (dark ? 0x222222 : 0xD8DCE8));
      int fill = Math.max(3, Math.round(bw * progress));
      ctx.fill(bx, by, bx + fill, by + 3, (a << 24) | (ACCENT & 0xFFFFFF));
   }
}
