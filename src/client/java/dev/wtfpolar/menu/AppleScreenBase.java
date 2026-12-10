package dev.wtfpolar.menu;

import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.Cursor;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;
import dev.wtfpolar.menu.gfx.GhostRenderer;
import dev.wtfpolar.menu.gfx.LogoTexture;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

abstract class AppleScreenBase extends Screen {
   static final int TEXT = -14932683;
   static final int TEXT_2 = -7300954;
   static final int ACCENT = -14131784;
   static final int RED = -3120785;
   static final int GREEN = -14370475;
   static final int YELLOW = -1729024;
   static final int ORANGE = -1474794;
   static final int MUTED = -6446417;
   static final int LINE = -2565928;

   static final int F_BACK = 0xf060;
   static final int F_PLAY = 0xf04b;
   static final int F_PLUS = 0x2b;
   static final int F_EDIT = 0xf044;
   static final int F_TRASH = 0xf2ed;
   static final int F_REFRESH = 0xf021;
   static final int F_UP = 0xf077;
   static final int F_DOWN = 0xf078;
   static final int F_LINK = 0xf0c1;
   static final int F_SERVER = 0xf233;
   static final int F_X = 0xf00d;
   static final int F_CHECK = 0xf00c;
   static final int F_TAG = 0xf02b;
   static final int F_SEARCH = 0xf002;
   static final int F_LOCK = 0xf023;
   static final int F_RECYCLE = 0xf1b8;

   static final float PX = 128.0F, PY = 196.0F, PW = 1088.0F, PH = 688.0F;
   static final float COL_X = 152.0F, COL_W = 272.0F;
   static final float LIST_X = 448.0F, LIST_W = 744.0F;
   static final float LIST_TOP = 284.0F, LIST_BOTTOM = 860.0F;

   protected final Screen parent;
   protected float time;
   private long lastNanos;
   private float appear;
   protected float mx = -1000.0F;
   protected float my = -1000.0F;
   protected float designW = 1920.0F;
   private Cursor cursor = StandardCursors.ARROW;
   protected boolean doubleClick;
   private final Map<String, AppleMenuScreen.Hover> hovers = new HashMap<>();
   private final List<Hit> hits = new ArrayList<>();
   private final List<MenuTextField> fields = new ArrayList<>();
   private String status = "";
   private long statusAt;

   AppleScreenBase(String title, Screen parent) {
      super(Text.literal(title));
      this.parent = parent;
   }

   protected abstract void openVanilla();

   protected abstract String headerTitle();

   protected abstract String headerCount();

   protected String headerChip() {
      return null;
   }

   protected int headerChipDot() {
      return MUTED;
   }

   protected abstract void renderColumn(float dt);

   protected abstract void renderList(float dt);

   protected void goBack() {
      this.client.setScreen(this.parent);
   }

   protected boolean onKey(int key, int mods) {
      return false;
   }

   protected void onSubmit(MenuTextField field) {
   }

   protected MenuTextField textField(int maxLength, java.util.function.Predicate<Character> allowed) {
      MenuTextField f = new MenuTextField(maxLength, allowed);
      this.fields.add(f);
      return f;
   }


   @Override
   public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.min(0.1F, (float) (now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      this.time += dt;
      this.appear = Math.min(1.0F, this.appear + dt / 0.28F);
      Window window = this.client.getWindow();
      int fbW = window.getFramebufferWidth();
      int fbH = window.getFramebufferHeight();
      MenuGL.scale = Math.min(fbW / 1920.0F, fbH / 1080.0F);
      MenuGL.offsetX = 0.0F;
      MenuGL.offsetY = (fbH - 1080.0F * MenuGL.scale) / 2.0F;
      this.designW = fbW / MenuGL.scale;
      double mpx = this.client.mouse.getX() * fbW / Math.max(1, window.getWidth());
      double mpy = this.client.mouse.getY() * fbH / Math.max(1, window.getHeight());
      this.mx = MenuGL.dx((float) mpx);
      this.my = MenuGL.dy((float) mpy);
      this.hits.clear();
      this.cursor = StandardCursors.ARROW;
      if (!MenuGL.begin()) {
         this.openVanilla();
         return;
      }

      try {
         GhostRenderer.drawBackground(this.time);
         MenuGL.rect(0.0F, 0.0F, this.designW, 1080.0F, 0.0F)
               .fill(0x18EAF7FF).draw();

         this.renderGhost();
         this.renderLogo();
         float e = AppleMenuScreen.ease(this.appear);
         boolean layered = e < 1.0F;
         if (layered) {
            MenuGL.beginLayer();
         }

         this.renderPanel(dt);
         if (layered) {
            MenuGL.endLayer(e, 10.0F * (1.0F - e), 0.988F + 0.012F * e, PX + PW / 2.0F, 540.0F);
         }
      } finally {
         MenuGL.end();
      }

      context.setCursor(this.cursor);
   }

   private void renderGhost() {
      float free = this.designW - (PX + PW);
      if (free < 320.0F) {
         return;
      }
      float size = Math.min(460.0F, free * 0.8F);
      float gx = PX + PW + free / 2.0F;
      float gy = 540.0F + (float) Math.sin(this.time * 0.8F) * 9.0F;
      float angle = (float) (Math.sin(this.time * 0.55F) * 0.035 + Math.sin(this.time * 0.23F) * 0.02);
      MenuGL.textureRotated(LogoTexture.get(), gx, gy, size * (1.0F + (float) Math.sin(this.time * 0.5F) * 0.012F), angle, 1.0F, -1);
   }

   private void renderLogo() {
      boolean dark = AppleMenuScreen.darkBackgroundEnabled();
      MenuGL.textureRotated(LogoTexture.get(), 143.0F, 109.0F, 44.0F, 0.0F, 1.0F, dark ? -1711996 : -6517274);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 19.2F, "Apple", 170.0F, 110.0F, dark ? -1843969 : TEXT, TextCache.Align.LEFT);
   }

   private void renderPanel(float dt) {
      MenuGL.rect(PX, PY, PW, PH, 24.0F).fill(-218432514).border(-419430401, 1.0F).shadow(1387579110, 50.0F, 0.0F, 20.0F, -6.0F).draw();

      AppleMenuScreen.Hover back = this.hover("back", 152.0F, 220.0F, 40.0F, 40.0F, dt);
      MenuGL.Shape bs = MenuGL.rect(152.0F, 220.0F, 40.0F, 40.0F, 11.0F).fill(-1).shadow(513782484, 6.0F, 0.0F, 2.0F, 0.0F);
      float br = back.radius(152.0F, 220.0F, 40.0F, 40.0F);
      if (br > 0.5F) {
         bs.spot(back.cx, back.cy, br, -2300166);
      }
      bs.draw();
      TextCache.icon(TextCache.Face.FA, F_BACK, 15.5F, 172.0F, 240.0F, AppleMenuScreen.blend(-11050123, ACCENT, back.p));
      this.hit(152.0F, 220.0F, 40.0F, 40.0F, this::goBack);
      float tw = TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 23.6F, this.headerTitle(), 208.0F, 240.0F, TEXT, TextCache.Align.LEFT);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 23.6F, this.headerCount(), 208.0F + tw + 15.0F, 240.0F, -7170142, TextCache.Align.LEFT);

      String chip = this.headerChip();
      if (chip != null) {
         float sw = TextCache.measure(TextCache.Face.MEDIUM, 11.8F, chip);
         MenuGL.rect(LIST_X + LIST_W - sw - 36.0F, 226.0F, sw + 36.0F, 28.0F, 14.0F).fill(-1711276033).draw();
         MenuGL.rect(LIST_X + LIST_W - sw - 24.0F, 236.5F, 7.0F, 7.0F, 3.5F).fill(this.headerChipDot()).draw();
         TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.8F, chip, LIST_X + LIST_W - 12.0F, 240.0F, TEXT_2, TextCache.Align.RIGHT);
      }

      this.renderColumn(dt);

      float age = (float) (System.currentTimeMillis() - this.statusAt) / 1000.0F;
      if (!this.status.isEmpty() && age < 6.0F) {
         float a = Math.min(1.0F, age / 0.2F) * (age > 5.0F ? 6.0F - age : 1.0F);
         TextCache.draw(TextCache.Face.MEDIUM, 11.2F, this.ellipsize(TextCache.Face.MEDIUM, 11.2F, this.status, COL_W), COL_X + 2.0F, 846.0F, AppleMenuScreen.withAlpha(-7432281, a), TextCache.Align.LEFT);
      }

      this.renderList(dt);
   }

   protected void renderEmpty(String title, String subtitle) {
      float cx = LIST_X + LIST_W / 2.0F;
      MenuGL.textureRotated(LogoTexture.get(), cx, 520.0F, 64.0F, 0.0F, 0.8F, -5003028);
      TextCache.draw(TextCache.Face.SEMIBOLD, 13.8F, title, cx, 572.0F, TEXT, TextCache.Align.CENTER);
      TextCache.draw(TextCache.Face.MEDIUM, 11.4F, subtitle, cx, 600.0F, TEXT_2, TextCache.Align.CENTER);
   }

   protected void scrollbar(float scroll, float maxScroll, float content, boolean overList) {
      if (maxScroll <= 0.0F) {
         return;
      }
      float trackH = LIST_BOTTOM - LIST_TOP - 16.0F;
      float thumbH = Math.max(40.0F, trackH * (LIST_BOTTOM - LIST_TOP) / content);
      float thumbY = LIST_TOP + 8.0F + (trackH - thumbH) * (scroll / maxScroll);
      MenuGL.rect(LIST_X + LIST_W + 6.0F, thumbY, 4.0F, thumbH, 2.0F).fill(overList ? -5131855 : LINE).draw();
   }

   protected void rowBackground(float x, float y, float w, float h, AppleMenuScreen.Hover hv, boolean selected) {
      float bg = selected ? 1.0F : AppleMenuScreen.smooth(hv.p) * 0.75F;
      if (bg > 0.01F) {
         MenuGL.Shape s = MenuGL.rect(x, y, w, h, 14.0F).fill(AppleMenuScreen.withAlpha(-1, bg)).shadow(AppleMenuScreen.withAlpha(581088470, bg), 12.0F, 0.0F, 4.0F, -2.0F);
         if (selected) {
            s.border(-8673556, 1.5F);
         }
         s.draw();
      }
   }

   protected float chip(String text, float x, float centerY, int fg, int bg) {
      float w = TextCache.measure(TextCache.Face.SEMIBOLD, 10.6F, text) + 16.0F;
      MenuGL.rect(x, centerY - 10.0F, w, 20.0F, 10.0F).fill(bg).draw();
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 10.6F, text, x + 8.0F, centerY, fg, TextCache.Align.LEFT);
      return w;
   }


   protected void label(String text, float x, float baseline) {
      TextCache.draw(TextCache.Face.MEDIUM, 10.6F, text, x + 2.0F, baseline, TEXT_2, TextCache.Align.LEFT);
   }

   protected void field(MenuTextField f, float x, float y, float w, int icon, String placeholder, float dt) {
      f.focusAnim += ((f.focused ? 1 : 0) - f.focusAnim) * (1.0F - (float) Math.exp(-dt * 14.0F));
      MenuGL.rect(x, y, w, 44.0F, 10.0F).fill(-1).border(AppleMenuScreen.withAlpha(-7491346, f.focusAnim), 1.5F).shadow(346010324, 4.0F, 0.0F, 1.0F, 0.0F).draw();
      TextCache.icon(TextCache.Face.FA, icon, 13.5F, x + 21.0F, y + 22.0F, -7170142);
      MenuGL.setClip(x + 40.0F, y, w - 52.0F, 44.0F, 0.0F, 0.0F);
      f.render(x + 42.0F, y + 22.0F, w - 56.0F, 13.4F, placeholder, TEXT, -7235933, ACCENT);
      MenuGL.resetClip();
      this.hit(x, y, w, 44.0F, () -> this.focus(f), StandardCursors.IBEAM);
   }

   protected void primaryButton(String id, float x, float y, float w, int icon, String text, Runnable action, float dt) {
      AppleMenuScreen.Hover h = this.hover(id, x, y, w, 44.0F, dt, action != null && this.inside(x, y, w, 44.0F));
      MenuGL.Shape s = MenuGL.rect(x, y, w, 44.0F, 10.0F).fill(ACCENT).shadow(1076387256, 10.0F, 0.0F, 4.0F, -2.0F);
      float r = h.radius(x, y, w, 44.0F);
      if (r > 0.5F) {
         s.spot(h.cx, h.cy, r, -12948282);
      }
      s.draw();
      TextCache.icon(TextCache.Face.FA, icon, 13.0F, x + 21.0F, y + 22.0F, -1);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.4F, this.ellipsize(TextCache.Face.SEMIBOLD, 13.4F, text, w - 56.0F), x + 42.0F, y + 22.0F, -1, TextCache.Align.LEFT);
      if (action != null) {
         this.hit(x, y, w, 44.0F, action);
      }
   }

   protected void button(String id, float x, float y, float w, int icon, String text, int iconColor, int textColor, Runnable action, float dt) {
      AppleMenuScreen.Hover h = this.hover(id, x, y, w, 44.0F, dt, action != null && this.inside(x, y, w, 44.0F));
      MenuGL.Shape s = MenuGL.rect(x, y, w, 44.0F, 10.0F).fill(-1711276033);
      float r = h.radius(x, y, w, 44.0F);
      if (r > 0.5F) {
         s.spot(h.cx, h.cy, r, iconColor == RED ? -268310 : -2300166);
      }
      s.draw();
      TextCache.icon(TextCache.Face.FA, icon, 13.0F, x + 21.0F, y + 22.0F, iconColor);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.4F, this.ellipsize(TextCache.Face.SEMIBOLD, 13.4F, text, w - 56.0F), x + 42.0F, y + 22.0F, textColor, TextCache.Align.LEFT);
      if (action != null) {
         this.hit(x, y, w, 44.0F, action);
      }
   }

   protected void iconButton(String id, float x, float y, int icon, boolean enabled, float alpha, int bgColor, int hotColor, boolean rowInside, Runnable action, float dt) {
      AppleMenuScreen.Hover h = this.hover(id, x, y, 26.0F, 26.0F, dt, rowInside && enabled && this.inside(x, y, 26.0F, 26.0F));
      if (h.p > 0.01F) {
         MenuGL.rect(x, y, 26.0F, 26.0F, 8.0F).fill(AppleMenuScreen.withAlpha(bgColor, h.p * alpha)).draw();
      }
      int color = enabled ? AppleMenuScreen.blend(MUTED, hotColor, h.p) : LINE;
      if (icon == F_CHECK) {
         color = RED;
      }
      TextCache.icon(TextCache.Face.FA, icon, 12.0F, x + 13.0F, y + 13.0F, AppleMenuScreen.withAlpha(color, alpha));
      if (enabled && alpha > 0.3F && rowInside) {
         this.hit(x, y, 26.0F, 26.0F, action);
      }
   }

   protected void focus(MenuTextField f) {
      for (MenuTextField field : this.fields) {
         field.focused = field == f;
      }
   }

   protected void setStatus(String text) {
      this.status = text;
      this.statusAt = System.currentTimeMillis();
   }


   private double toDesignX(double guiX) {
      return MenuGL.dx((float) (guiX * this.client.getWindow().getFramebufferWidth() / this.width));
   }

   private double toDesignY(double guiY) {
      return MenuGL.dy((float) (guiY * this.client.getWindow().getFramebufferHeight() / this.height));
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() != 0) {
         return false;
      }
      double x = this.toDesignX(click.x());
      double y = this.toDesignY(click.y());
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit hit = this.hits.get(i);
         if (x >= hit.x && x < hit.x + hit.w && y >= hit.y && y < hit.y + hit.h) {
            if (hit.cursor != StandardCursors.IBEAM) {
               this.focus(null);
            }
            this.doubleClick = doubled;
            hit.action.run();
            this.doubleClick = false;
            return true;
         }
      }
      this.focus(null);
      return false;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      int mods = input.modifiers();
      if (key == 256) {
         MenuTextField focused = this.focusedField();
         if (focused != null && this.closeFieldOnEsc(focused)) {
            this.focus(null);
         } else {
            this.goBack();
         }
         return true;
      }
      MenuTextField focused = this.focusedField();
      if (focused != null) {
         if (key == 257 || key == 335) {
            this.onSubmit(focused);
            return true;
         }
         if (focused.keyPressed(key, mods)) {
            return true;
         }
      }
      return this.onKey(key, mods);
   }

   protected boolean closeFieldOnEsc(MenuTextField field) {
      return false;
   }

   protected MenuTextField focusedField() {
      for (MenuTextField f : this.fields) {
         if (f.focused) {
            return f;
         }
      }
      return null;
   }

   @Override
   public boolean charTyped(CharInput input) {
      MenuTextField f = this.focusedField();
      return f != null && f.charTyped(input.codepoint());
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return false;
   }

   @Override
   public boolean shouldPause() {
      return false;
   }


   protected boolean inside(float x, float y, float w, float h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   protected boolean overList() {
      return this.mx >= LIST_X && this.mx <= LIST_X + LIST_W && this.my >= LIST_TOP && this.my <= LIST_BOTTOM;
   }

   protected AppleMenuScreen.Hover hover(String id, float x, float y, float w, float h, float dt) {
      return this.hover(id, x, y, w, h, dt, this.inside(x, y, w, h));
   }

   protected AppleMenuScreen.Hover hover(String id, float x, float y, float w, float h, float dt, boolean inside) {
      AppleMenuScreen.Hover hv = this.hovers.computeIfAbsent(id, k -> new AppleMenuScreen.Hover());
      hv.update(inside, this.mx, this.my, dt);
      return hv;
   }

   protected void hit(float x, float y, float w, float h, Runnable action) {
      this.hit(x, y, w, h, action, StandardCursors.POINTING_HAND);
   }

   protected void hit(float x, float y, float w, float h, Runnable action, Cursor cursor) {
      this.hits.add(new Hit(x, y, w, h, action, cursor));
      if (this.inside(x, y, w, h)) {
         this.cursor = cursor;
      }
   }

   private record Hit(float x, float y, float w, float h, Runnable action, Cursor cursor) {
   }


   static int upload(BufferedImage img) {
      int w = img.getWidth();
      int h = img.getHeight();
      int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
      ByteBuffer buf = MemoryUtil.memAlloc(w * h * 4);
      for (int v : argb) {
         buf.put((byte) (v >> 16)).put((byte) (v >> 8)).put((byte) v).put((byte) (v >>> 24));
      }
      buf.flip();
      int tex = MenuGL.uploadNearestRGBA(buf, w, h);
      MemoryUtil.memFree(buf);
      return tex;
   }

   static void deleteTexture(int tex) {
      if (tex != 0) {
         GL11.glDeleteTextures(tex);
      }
   }


   protected String ellipsize(TextCache.Face face, float size, String s, float maxW) {
      if (s == null || s.isEmpty() || TextCache.measure(face, size, s) <= maxW) {
         return s == null ? "" : s;
      }
      int end = s.length();
      while (end > 0 && TextCache.measure(face, size, s.substring(0, end) + "…") > maxW) {
         end--;
      }
      return end <= 0 ? "" : s.substring(0, end).stripTrailing() + "…";
   }

   protected String safe(String s) {
      return s == null ? "" : sanitize(s);
   }

   private static Font probe;
   private static boolean probeLoaded;

   static String sanitize(String s) {
      if (!probeLoaded) {
         probeLoaded = true;
         try (InputStream in = AppleScreenBase.class.getResourceAsStream("/assets/client/fonts/menu/GoogleSans-Medium.ttf")) {
            if (in != null) {
               probe = Font.createFont(Font.TRUETYPE_FONT, in);
            }
         } catch (Exception ignored) {
         }
      }
      StringBuilder sb = new StringBuilder(s.length());
      s.codePoints().forEach(cp -> {
         if (cp >= 32 && (probe == null || probe.canDisplay(cp))) {
            sb.appendCodePoint(cp);
         }
      });
      return sb.toString().replaceAll(" {2,}", " ");
   }

   static int readable(int rgb) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
      if (lum > 0.92F && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 20) {
         return TEXT;
      }
      if (lum > 0.5F) {
         float k = 0.5F / lum;
         r = Math.round(r * k);
         g = Math.round(g * k);
         b = Math.round(b * k);
      }
      return 0xFF000000 | r << 16 | g << 8 | b;
   }
}
