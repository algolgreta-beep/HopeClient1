package dev.wtfpolar.overlay.ui.hud;

import dev.redstones.mediaplayerinfo.IMediaSession;
import dev.redstones.mediaplayerinfo.MediaInfo;
import dev.redstones.mediaplayerinfo.MediaPlayerInfo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.utils.render.MediaTextureUtil;

import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MusicHud {
   private static final float W = 124.0F;
   private static final float H = 42.0F;
   private static final float PAD = 5.0F;
   private static final float COVER = 32.0F;
   private static final float ICON = 7.0F;

   private static final Animation animation = new Animation();
   private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
      Thread thread = new Thread(r, "apple-music-hud");
      thread.setDaemon(true);
      return thread;
   });

   private static volatile IMediaSession session;
   private static volatile String title = "";
   private static volatile String artist = "";
   private static volatile long position;
   private static volatile long duration = 1;
   private static volatile boolean playing;
   private static volatile long lastSeen;
   private static long lastPoll;
   private static float progress;

   private static float prevX, playX, nextX, btnY;
   private static boolean drawn;

   private MusicHud() {
   }

   private static void poll() {
      long now = System.currentTimeMillis();
      if (now - lastPoll < 250L) {
         return;
      }
      lastPoll = now;
      EXECUTOR.execute(() -> {
         try {
            IMediaSession current = MediaPlayerInfo.Instance.getMediaSessions().stream()
               .max(Comparator.comparingInt(s -> s.getMedia().getPlaying() ? 1 : 0))
               .orElse(null);
            session = current;
            if (current == null) {
               return;
            }
            MediaInfo info = current.getMedia();
            if (info.getTitle().isEmpty() && info.getArtist().isEmpty()) {
               return;
            }
            boolean changed = !info.getTitle().equals(title);
            title = info.getTitle();
            artist = info.getArtist();
            duration = Math.max(1, info.getDuration());
            position = Math.max(0, Math.min(info.getPosition(), duration));
            playing = info.getPlaying();
            lastSeen = System.currentTimeMillis();
            if (changed || !MediaTextureUtil.hasArtwork()) {
               MediaTextureUtil.updateArtwork(info.getArtworkPng());
            }
         } catch (Throwable ignored) {
         }
      });
   }

   public static void render(MinecraftClient mc, float defaultX, float defaultY) {
      poll();
      boolean preview = HudRenderContext.isVisible();
      boolean hasMedia = System.currentTimeMillis() - lastSeen < 2000L;
      animation.update();
      animation.animateTo(hasMedia || preview ? 1.0 : 0.0, 0.4, Easings.EASE_OUT_QUART);
      float alpha = animation.floatValue();
      drawn = alpha > 0.001F;
      if (!drawn) {
         return;
      }

      float[] pos = HudManager.getPosition("music", defaultX, defaultY);
      float x = pos[0];
      float y = pos[1];
      HudManager.register("music", x, y, W, H);
      HudRenderContext.pushTranslate(x + W / 2.0F, y + H / 2.0F, alpha);

      HudStyle.drawPanelBlur(x, y, W, H, alpha, 7.0F, ShapeDrawing.ShapeDrawingEntry.LOW);

      String shownTitle = hasMedia ? title : "Нет трека";
      String shownArtist = hasMedia ? artist : "—";

      float coverX = x + PAD;
      float coverY = y + PAD;
      Render2D.drawRect2(coverX - 1.25F, coverY - 1.25F, COVER + 2.5F, COVER + 2.5F, 5.0F, HudStyle.accentColor(alpha * 0.4F));
      DrawContext context = HudRenderContext.getDrawContext2();
      if (hasMedia && MediaTextureUtil.hasArtwork() && context != null) {
         Render2D.bumpLayer(context);
         context.createNewRootLayer();
         float k = GuiScale.normalizeScale();
         int size = Math.max(1, Math.round(COVER * k));
         context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            MediaTextureUtil.ARTWORK_ID,
            Math.round(coverX * k),
            Math.round(coverY * k),
            0.0F,
            0.0F,
            size,
            size,
            size,
            size,
            UiTheme.withAlpha(-1, alpha)
         );
      } else {
         Render2D.drawRect2(coverX, coverY, COVER, COVER, 4.0F, UiTheme.withAlpha(0x40000000, alpha));
         Render2D.drawImage8("assets/client/textures/applehud/music.png", coverX + 9.0F, coverY + 9.0F, 14.0F, 14.0F, 0.0F, HudStyle.accentColor(alpha));
      }

      float tx = coverX + COVER + 5.0F;
      float tw = x + W - PAD - tx;
      FontText.drawText(FontFace.SEMI_BOLD, fit(FontFace.SEMI_BOLD, shownTitle, 6.5F, tw), tx, y + 6.0F, 6.5F, HudStyle.textColor(alpha));
      FontText.drawText(FontFace.SEMI, fit(FontFace.SEMI, shownArtist, 5.5F, tw), tx, y + 14.0F, 5.5F, UiTheme.withAlpha(0x99FFFFFF, alpha));

      btnY = y + 22.5F;
      prevX = tx;
      playX = tx + ICON + 4.0F;
      nextX = playX + ICON + 4.0F;
      int iconColor = HudStyle.textColor(alpha);
      float pillH = ICON + 4.0F;
      Render2D.drawRect2(prevX - 3.0F, btnY - 2.0F, nextX + ICON - prevX + 6.0F, pillH, pillH / 2.0F, HudStyle.accentColor(alpha * 0.2F));
      Render2D.drawImage8("assets/client/textures/applehud/prev.png", prevX, btnY, ICON, ICON, 0.0F, UiTheme.withAlpha(iconColor, 0.7F));
      Render2D.drawImage8(
         playing && hasMedia ? "assets/client/textures/applehud/pause.png" : "assets/client/textures/applehud/play.png",
         playX, btnY, ICON, ICON, 0.0F, iconColor
      );
      Render2D.drawImage8("assets/client/textures/applehud/next.png", nextX, btnY, ICON, ICON, 0.0F, UiTheme.withAlpha(iconColor, 0.7F));

      String time = hasMedia ? format(position) + " / " + format(duration) : "0:00 / 0:00";
      float timeW = FontText.textWidth(FontFace.SEMI, time, 5.0F);
      FontText.drawText(FontFace.SEMI, time, x + W - PAD - timeW, btnY + 1.0F, 5.0F, UiTheme.withAlpha(0x80FFFFFF, alpha));

      float barY = y + H - PAD - 2.0F;
      float target = hasMedia ? tw * (position / (float) duration) : tw * 0.35F;
      progress += (Math.max(0.0F, Math.min(tw, target)) - progress) * 0.18F;
      Render2D.drawRect2(tx, barY, tw, 2.5F, 1.25F, UiTheme.withAlpha(0x26FFFFFF, alpha));
      if (progress > 0.5F) {
         Render2D.drawRect2(tx, barY, progress, 2.5F, 1.25F, HudStyle.accentColor(alpha));
         Render2D.drawRect2(tx + progress - 2.0F, barY - 0.75F, 4.0F, 4.0F, 2.0F, UiTheme.withAlpha(-1, alpha));
      }

      HudRenderContext.popMatrix2();
   }

   public static boolean click(double mouseX, double mouseY, int button) {
      if (!drawn || button != 0) {
         return false;
      }
      IMediaSession active = session;
      if (active == null) {
         return false;
      }
      float[] m = HudManager.toHudCoords(mouseX, mouseY);
      if (inside(m, prevX)) {
         EXECUTOR.execute(active::previous);
         return true;
      }
      if (inside(m, playX)) {
         EXECUTOR.execute(active::playPause);
         return true;
      }
      if (inside(m, nextX)) {
         EXECUTOR.execute(active::next);
         return true;
      }
      return false;
   }

   private static boolean inside(float[] m, float bx) {
      return m[0] >= bx - 1.5F && m[0] <= bx + ICON + 1.5F && m[1] >= btnY - 1.5F && m[1] <= btnY + ICON + 1.5F;
   }

   private static String fit(FontFace face, String text, float size, float maxW) {
      if (text == null) {
         return "";
      }
      if (FontText.textWidth(face, text, size) <= maxW) {
         return text;
      }
      String dots = "...";
      int end = text.length();
      while (end > 0 && FontText.textWidth(face, text.substring(0, end) + dots, size) > maxW) {
         end--;
      }
      return text.substring(0, end) + dots;
   }

   private static String format(long seconds) {
      return seconds / 60 + ":" + String.format("%02d", seconds % 60);
   }
}
