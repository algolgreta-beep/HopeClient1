package dev.wtfpolar.menu;

import dev.wtfpolar.mixin.MinecraftClientAccessor;
import dev.wtfpolar.menu.gfx.GhostRenderer;
import dev.wtfpolar.menu.gfx.IconCache;
import dev.wtfpolar.menu.gfx.LogoTexture;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.session.Session;
import net.minecraft.client.util.Window;
import net.minecraft.client.gui.cursor.Cursor;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

public class AppleMenuScreen extends Screen {
   public static boolean disabled;
   static final int TEXT = -14932683;
   static final int TEXT_2 = -7300954;
   static final int ICON = -10985100;
   static final int ACCENT = -14131784;
   static final int ACCENT_TEXT = -13608028;
   static final int RING = -8673556;
   static final int RED = -3120785;
   static final int RED_BG = -664866;
   static final int SURFACE = -251986946;
   static final int WHITE = -1;
   static final int SPOT = -2300166;
   static final int SPOT_PINK = -467744;
   static final int SPOT_BORDER = -4008718;
   static final int EDGE = -419430401;
   static final int EDGE_LINE = -3878940;
   static final int SHADOW = 984596704;
   static final int F_CUBE = 61874;
   static final int F_GLOBE = 62845;
   static final int F_GEAR = 61459;
   static final int F_BACK = 61536;
   static final int F_USER = 61447;
   static final int F_SEARCH = 61442;
   static final int F_DICE = 62755;
   static final int F_PLUS = 43;
   static final int F_TRASH = 62189;
   static final int F_PIN = 61581;
   static final int I_NORTH_EAST = 61921;
   private AppleMenuScreen.Page page;
   private AppleMenuScreen.Page pending;
   private int phase = 2;
   private float phaseT;
   private float time;
   private long lastNanos;
   private float mx = -1000.0F;
   private float my = -1000.0F;
   private float designW = 1920.0F;
   private Cursor cursor = StandardCursors.ARROW;
   private float ghostPage;
   private float melt;
   private final Map<String, AppleMenuScreen.Hover> hovers = new HashMap<>();
   private final List<AppleMenuScreen.Hit> hits = new ArrayList<>();
   private final MenuTextField nickname = new MenuTextField(16, c -> c < 128 && (Character.isLetterOrDigit(c) || c == '_'));
   private final MenuTextField search = new MenuTextField(32, c -> c >= ' ' && c != 127);
   private String status = "";
   private long statusAt;
   private long clearConfirmUntil;
   private float listScroll;
   private float listScrollTarget;
   private final Map<String, float[]> rowAnim = new HashMap<>();
   private boolean changelogOpen;
   private float changelogScroll, changelogScrollTarget, changelogMaxScroll;
   private List<ChangeLine> changelogLines;
   private record ChangeLine(String text, boolean heading) { }
   private int shotIndex;
   private float shotMouseX = 1700.0F;
   private float shotMouseY = 900.0F;
   static boolean darkBackgroundEnabled() {
      return false;
   }

   public AppleMenuScreen() {
      this(AppleMenuScreen.Page.MENU);
   }

   public AppleMenuScreen(AppleMenuScreen.Page start) {
      super(Text.literal("Apple"));
      this.page = start;
      this.ghostPage = start == AppleMenuScreen.Page.ACCOUNTS ? 1.0F : 0.0F;
      this.nickname.focused = start == AppleMenuScreen.Page.ACCOUNTS;
   }

   public static AppleMenuScreen accounts() {
      return new AppleMenuScreen(AppleMenuScreen.Page.ACCOUNTS);
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
   }

   public void render(DrawContext context, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.min(0.1F, (float)(now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      this.time += dt;
      Window window = this.client.getWindow();
      int fbW = window.getFramebufferWidth();
      int fbH = window.getFramebufferHeight();
      MenuGL.scale = Math.min(fbW / 1920.0F, fbH / 1080.0F);
      MenuGL.offsetX = 0.0F;
      MenuGL.offsetY = (fbH - 1080.0F * MenuGL.scale) / 2.0F;
      this.designW = fbW / MenuGL.scale;
      double mpx = this.client.mouse.getX() * fbW / Math.max(1, window.getWidth());
      double mpy = this.client.mouse.getY() * fbH / Math.max(1, window.getHeight());
      this.mx = MenuGL.dx((float)mpx);
      this.my = MenuGL.dy((float)mpy);
      String capture = MenuShot.active() ? this.runShotScript() : null;
      this.updatePhase(dt);
      this.hits.clear();
      this.cursor = StandardCursors.ARROW;
      if (!MenuGL.begin()) {
         disabled = true;
         this.client.setScreen(new TitleScreen());
      } else {
         try {
            GhostRenderer.drawBackground(this.time);
            MenuGL.rect(0.0F, 0.0F, this.designW, 1080.0F, 0.0F)
                  .fill(0x18EAF7FF).draw();
            this.renderGhost(dt);
            this.renderLogo();
            if (this.page == AppleMenuScreen.Page.MENU) dev.wtfpolar.menu.gfx.MenuLiquidGlass.capture();
            float e = ease(this.phaseT);
            float alpha = 1.0F;
            float blur = 0.0F;
            float scale = 1.0F;
            if (this.phase == 1) {
               alpha = 1.0F - e;
               blur = 10.0F * e;
               scale = 1.0F - 0.012F * e;
            } else if (this.phase == 2) {
               alpha = e;
               blur = 10.0F * (1.0F - e);
               scale = 0.988F + 0.012F * e;
            }

            boolean layered = this.phase != 0;
            if (layered) {
               MenuGL.beginLayer();
            }

            if (this.page == AppleMenuScreen.Page.MENU) {
               this.renderMenu(dt);
               this.renderChangelogButton(dt);
               if (this.changelogOpen) this.renderChangelog(dt);
            } else {
               this.renderAccounts(dt);
            }

            if (layered) {
               float pivotX = this.page == AppleMenuScreen.Page.MENU ? 395.0F : 528.0F;
               MenuGL.endLayer(alpha, blur, scale, pivotX, 560.0F);
            }

            if (capture != null) {
               MenuShot.capture(capture);
            }
         } finally {
            MenuGL.end();
         }

         context.setCursor(this.cursor);
      }
   }

   private String runShotScript() {
      String capture = null;

      while (this.shotIndex < MenuShot.SCRIPT.length && this.time >= (Float) MenuShot.SCRIPT[this.shotIndex][0]) {
         Object[] step = MenuShot.SCRIPT[this.shotIndex++];
         this.shotMouseX = (Float)step[1];
         this.shotMouseY = (Float)step[2];
         switch ((Integer) step[3]) {
            case 1:
               capture = (String)step[4];
               break;
            case 2:
               if (AltStore.all().isEmpty()) {
                  long day = 86400000L;
                  long now = System.currentTimeMillis();
                  String[] names = new String[]{"Sk1ttles", "frost_owl92", "d3po", "x1onqq", "del1very"};
                  long[] ages = new long[]{27L, 12L, 5L, 0L, 1L};

                  for (int i = 0; i < names.length; i++) {
                     AltStore.add(names[i]).added = now - ages[i] * day;
                  }

                  AltStore.save();
               }

               this.login("x1onqq");
               this.go(AppleMenuScreen.Page.ACCOUNTS);
            case 3:
            case 4:
            case 6:
            case 7:
            case 8:
            default:
               break;
            case 5:
               this.search.set("zzzz");
               break;
            case 9:
               this.client.scheduleStop();
         }
      }

      this.mx = this.shotMouseX;
      this.my = this.shotMouseY;
      return capture;
   }

   private void updatePhase(float dt) {
      if (this.phase == 1) {
         this.phaseT += dt / 0.17F;
         if (this.phaseT >= 1.0F) {
            this.page = this.pending;
            this.phase = 2;
            this.phaseT = 0.0F;
            this.nickname.focused = this.page == AppleMenuScreen.Page.ACCOUNTS;
            this.search.focused = false;
            this.hovers.clear();
         }
      } else if (this.phase == 2) {
         this.phaseT += dt / 0.28F;
         if (this.phaseT >= 1.0F) {
            this.phase = 0;
            this.phaseT = 1.0F;
         }
      }
   }

   private void go(AppleMenuScreen.Page target) {
      if (this.phase != 1 && target != this.page) {
         this.pending = target;
         this.phase = 1;
         this.phaseT = 0.0F;
      }
   }

   private boolean interactive() {
      return this.phase != 1;
   }

   private void renderGhost(float dt) {
      float target = (this.phase == 1 ? this.pending : this.page) == AppleMenuScreen.Page.ACCOUNTS ? 1.0F : 0.0F;
      this.ghostPage = this.ghostPage + (target - this.ghostPage) * (1.0F - (float)Math.exp(-dt * 3.2F));
      float gp = smooth(this.ghostPage);
      float menuX = (667.0F + this.designW) / 2.0F;
      float accX = (980.0F + this.designW) / 2.0F;
      float gx = lerp(menuX, accX, gp);
      float size = lerp(600.0F, 500.0F, gp);
      float bob = (float)Math.sin(this.time * 0.8F);
      float gy = lerp(530.0F, 550.0F, gp) + bob * 9.0F;
      float dx = this.mx - gx;
      float dy = this.my - gy;
      boolean near = dx * dx + dy * dy < size * 0.4F * (size * 0.4F);
      float mt = near ? 1.0F : 0.0F;
      this.melt = this.melt + (mt - this.melt) * (1.0F - (float)Math.exp(-dt * (mt > this.melt ? 4.0F : 2.2F)));
      float hover = smooth(this.melt);
      float lean = hover * Math.max(-1.0F, Math.min(1.0F, dx / (size * 0.5F))) * 0.06F;
      float angle = (float)(Math.sin(this.time * 0.55F) * 0.035 + Math.sin(this.time * 0.23F) * 0.02) + lean;
      float breathe = 1.0F + (float)Math.sin(this.time * 0.5F) * 0.012F + hover * 0.035F;
      MenuGL.textureRotated(LogoTexture.get(), gx, gy, size * breathe, angle, 1.0F, -1);
   }

   private void renderLogo() {
      MenuGL.textureRotated(LogoTexture.get(), 143.0F, 109.0F, 44.0F, 0.0F, 1.0F, -6517274);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 19.2F, "Apple", 170.0F, 110.0F, -14932683, TextCache.Align.LEFT);
   }

   private void renderMenu(float dt) {
      TextCache.draw(TextCache.Face.SEMIBOLD, 11.5F, "ИГРАТЬ", 130.0F, 413.0F, 0xFF365366, TextCache.Align.LEFT);
      this.card("singleplayer", 128.0F, 432.0F, "Одиночная игра", "Миры и сохранения", true,
         () -> this.client.setScreen(AppleServersScreen.vanilla ? new SelectWorldScreen(this) : new AppleWorldsScreen(this)), dt);
      this.card("multiplayer", 128.0F, 540.0F, "Сетевая игра", "Серверы и друзья", false,
         () -> this.client.setScreen(AppleServersScreen.vanilla ? new MultiplayerScreen(this) : new AppleServersScreen(this)), dt);

      float y = 652.0F;
      AppleMenuScreen.Hover account = this.hover("chip", 128.0F, y, 383.0F, 64.0F, dt);
      this.menuButtonSurface(128.0F, y, 383.0F, 64.0F, account, false);
      String name = this.client.getSession().getUsername();
      this.face(name, 142.0F, y + 12.0F, 40.0F, 10.0F);
      String shown = name;
      while (shown.length() > 1 && TextCache.measure(TextCache.Face.SEMIBOLD, 15.2F, shown) > 265.0F)
         shown = shown.substring(0, shown.length() - 1);
      if (!shown.equals(name)) shown += "…";
      TextCache.draw(TextCache.Face.SEMIBOLD, 15.2F, shown, 197.0F, y + 29.0F, 0xFF1D3546, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 11.5F, "Сменить аккаунт", 197.0F, y + 46.0F, 0xFF6C8190, TextCache.Align.LEFT);
      TextCache.icon(TextCache.Face.FA, 61540, 12.0F, 486.0F, y + 32.0F, 0xFF6C8190);
      this.hit(128.0F, y, 383.0F, 64.0F, () -> this.go(AppleMenuScreen.Page.ACCOUNTS));

      AppleMenuScreen.Hover gear = this.hover("settings", 523.0F, y, 64.0F, 64.0F, dt);
      this.menuButtonSurface(523.0F, y, 64.0F, 64.0F, gear, false);
      TextCache.icon(TextCache.Face.FA, 61459, 20.0F, 555.0F, y + 32.0F, blend(0xFF526C7C, 0xFF23598A, gear.p));
      this.hit(523.0F, y, 64.0F, 64.0F, () -> this.client.setScreen(new OptionsScreen(this, this.client.options)));
      AppleMenuScreen.Hover power = this.hover("power", 599.0F, y, 64.0F, 64.0F, dt);
      this.menuButtonSurface(599.0F, y, 64.0F, 64.0F, power, false);
      IconCache.draw(IconCache.Kind.POWER, 22.0F, 631.0F, y + 32.0F, blend(0xFF526C7C, 0xFFB34854, power.p));
      this.hit(599.0F, y, 64.0F, 64.0F, () -> this.client.scheduleStop());
      if (gear.p > 0.01F) TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.0F, "Настройки", 555.0F, y + 82.0F,
         withAlpha(0xFF294B60, smooth(gear.p)), TextCache.Align.CENTER);
      if (power.p > 0.01F) TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.0F, "Выход", 631.0F, y + 82.0F,
         withAlpha(0xFF8E3445, smooth(power.p)), TextCache.Align.CENTER);
   }

   private void card(String id, float x, float y, String label, String detail, boolean cube, Runnable action, float dt) {
      float w = 535.0F, h = 96.0F;
      AppleMenuScreen.Hover hv = this.hover(id, x, y, w, h, dt);
      boolean primary = !cube;
      this.menuButtonSurface(x, y, w, h, hv, primary);
      float inset = 20.0F;
      MenuGL.rect(x + inset, y + 22.0F, 52.0F, 52.0F, 15.0F)
         .fill(primary ? blend(0x263CE0FF, 0x4046C5EE, smooth(hv.p)) : blend(0xFFE7EFF5, 0xFFDCEAF5, smooth(hv.p))).draw();
      dev.wtfpolar.menu.gfx.PlayerMenuIcons.draw(cube, x + 46.0F, y + 48.0F, cube ? 29.0F : 34.0F,
         primary ? 0xFFBEEAFF : 0xFF356788);
      TextCache.draw(TextCache.Face.SEMIBOLD, 20.0F, label, x + 90.0F, y + 43.0F,
         primary ? 0xFFF6FBFF : 0xFF1D3546, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 12.5F, detail, x + 90.0F, y + 65.0F,
         primary ? 0xFFABCAD9 : 0xFF6C8190, TextCache.Align.LEFT);
      float arrowX = x + w - 37.0F + 3.0F * smooth(hv.p);
      TextCache.icon(TextCache.Face.FA, 61537, 17.0F, arrowX, y + 48.0F,
         primary ? 0xFFC7E6F7 : blend(0xFF8DA6B5, 0xFF356788, smooth(hv.p)));
      this.hit(x, y, w, h, action);
   }

   private void menuButtonSurface(float x, float y, float w, float h, AppleMenuScreen.Hover hv, boolean primary) {
      float p = smooth(hv.p);
      int fill = primary ? blend(0xEE173D55, 0xF0204E69, p) : blend(0xF2F6FAFD, 0xFFF9FCFF, p);
      int edge = primary ? blend(0x906D9FB8, 0xD8A7DAF1, p) : blend(0xE8D7E3EB, 0xFFA3C6DC, p);
      MenuGL.rect(x, y, w, h, 20.0F).shadow(0x30304F63, 24.0F, 0.0F, 7.0F, -3.0F).draw();
      if (!dev.wtfpolar.menu.gfx.MenuLiquidGlass.draw(x, y, w, h, 20.0F, p, this.mx, this.my, primary))
         MenuGL.rect(x, y, w, h, 20.0F).fill(fill).border(edge, 1.0F).draw();
      if (p > 0.001F)
         MenuGL.rect(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, 19.0F)
            .border(withAlpha(primary ? 0xFFB4DCF0 : 0xFFFFFFFF, p * 0.5F), 1.0F).draw();
   }

   private void renderChangelogButton(float dt) {
      float x = this.designW - 470.0F, y = 78.0F;
      Hover hv = this.hover("changelog", x, y, 342.0F, 86.0F, dt);
      MenuGL.rect(x, y, 342.0F, 86.0F, 19.0F)
         .fill(blend(0xDDF5FAFD, 0xF8FFFFFF, smooth(hv.p))).border(0xCCFFFFFF, 1.0F)
         .shadow(0x20304F63, 18.0F, 0.0F, 5.0F, -2.0F).draw();
      MenuGL.rect(x + 17, y + 23, 4, 40, 2).fill(0xFF4B8CAE).draw();
      TextCache.draw(TextCache.Face.SEMIBOLD, 16, "Что нового", x + 34, y + 29, 0xFF1D3546, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 12, MenuChangelog.DATE, x + 312, y + 28, 0xFF6C8190, TextCache.Align.RIGHT);
      TextCache.draw(TextCache.Face.MEDIUM, 12, MenuChangelog.SUMMARY, x + 34, y + 50, 0xFF526E80, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 11, "Все изменения", x + 34, y + 69, 0xFF356788, TextCache.Align.LEFT);
      TextCache.icon(TextCache.Face.FA, 61537, 13, x + 312, y + 65, 0xFF356788);
      this.hit(x, y, 342, 86, () -> { this.changelogOpen = true; this.changelogScroll = this.changelogScrollTarget = 0; });
   }

   private void prepareChangelogLines() {
      if (this.changelogLines != null) return;
      this.changelogLines = new ArrayList<>();
      for (MenuChangelog.Section section : MenuChangelog.SECTIONS) {
         this.changelogLines.add(new ChangeLine(section.title(), true));
         for (String item : section.items()) {
            String line = "• ";
            for (String word : item.split(" ")) {
               String candidate = line + word + " ";
               if (TextCache.measure(TextCache.Face.MEDIUM, 16, candidate) > 553) {
                  this.changelogLines.add(new ChangeLine(line.stripTrailing(), false));
                  line = "   " + word + " ";
               } else line = candidate;
            }
            this.changelogLines.add(new ChangeLine(line.stripTrailing(), false));
            this.changelogLines.add(new ChangeLine("", false));
         }
      }
   }

   private void renderChangelog(float dt) {
      this.prepareChangelogLines();
      this.hits.clear();
      this.cursor = StandardCursors.ARROW;
      float w = 650, h = 720, x = (this.designW - w) / 2, y = 180;
      MenuGL.rect(0, 0, this.designW, 1080, 0).fill(0x66304454).draw();
      this.hit(0, 0, this.designW, 1080, () -> this.changelogOpen = false, StandardCursors.ARROW);
      MenuGL.rect(x, y, w, h, 26).fill(0xFAF3F8FC).border(0xE6FFFFFF, 1)
         .shadow(0x50304A5C, 45, 0, 12, -5).draw();
      this.hit(x, y, w, h, () -> {}, StandardCursors.ARROW);
      TextCache.draw(TextCache.Face.SEMIBOLD, 26, "Что нового в Apple", x + 36, y + 53, 0xFF1D3546, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 14, "Обновление от " + MenuChangelog.DATE, x + 36, y + 80, 0xFF6C8190, TextCache.Align.LEFT);
      Hover close = this.hover("changelog-close", x + w - 72, y + 25, 42, 42, dt);
      MenuGL.rect(x + w - 72, y + 25, 42, 42, 13).fill(blend(0xFFE6EEF4, 0xFFD4E4F0, smooth(close.p))).draw();
      TextCache.drawMiddle(TextCache.Face.MEDIUM, 24, "×", x + w - 51, y + 46, 0xFF426376, TextCache.Align.CENTER);
      this.hit(x + w - 72, y + 25, 42, 42, () -> this.changelogOpen = false);
      TextCache.draw(TextCache.Face.MEDIUM, 14, MenuChangelog.DESCRIPTION.get(0), x + 36, y + 108, 0xFF526E80, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 14, MenuChangelog.DESCRIPTION.get(1), x + 36, y + 128, 0xFF526E80, TextCache.Align.LEFT);
      MenuGL.rect(x + 36, y + 145, w - 72, 1, 0).fill(0xFFD9E5ED).draw();
      float top = y + 166, viewport = 484, total = 0;
      for (ChangeLine line : this.changelogLines) total += line.heading ? 43 : 25;
      this.changelogMaxScroll = Math.max(0, total - viewport);
      this.changelogScrollTarget = Math.max(0, Math.min(this.changelogMaxScroll, this.changelogScrollTarget));
      this.changelogScroll += (this.changelogScrollTarget - this.changelogScroll) * (1 - (float)Math.exp(-dt * 16));
      MenuGL.setClip(x + 32, top, w - 64, viewport, 10, 12);
      float cy = top - this.changelogScroll;
      for (ChangeLine line : this.changelogLines) {
         float row = line.heading ? 43 : 25;
         if (cy + row >= top && cy < top + viewport && !line.text.isEmpty())
            TextCache.draw(line.heading ? TextCache.Face.SEMIBOLD : TextCache.Face.MEDIUM,
               line.heading ? 18 : 16, line.text, x + 38, cy + (line.heading ? 27 : 18),
               line.heading ? 0xFF285675 : 0xFF405B6E, TextCache.Align.LEFT);
         cy += row;
      }
      MenuGL.resetClip();
      if (this.changelogMaxScroll > 0) {
         float thumb = Math.max(45, viewport * viewport / total);
         MenuGL.rect(x + w - 20, top, 3, viewport, 1.5F).fill(0x1A426376).draw();
         MenuGL.rect(x + w - 20, top + (viewport - thumb) * this.changelogScroll / this.changelogMaxScroll,
            3, thumb, 1.5F).fill(0x8864879C).draw();
      }
      TextCache.drawMiddle(TextCache.Face.MEDIUM, 12, "Прокрутка — колесо мыши  ·  Закрыть — Esc", x + w / 2, y + h - 29,
         0xFF6C8190, TextCache.Align.CENTER);
   }

   private void surface(float x, float y, float w, float h, float r, AppleMenuScreen.Hover hv, int spot) {
      int edge = blend(-3878940, spot == -467744 ? -1197631 : -5257490, smooth(hv.p));
      MenuGL.Shape s = MenuGL.rect(x, y, w, h, r).fill(-251986946).border(edge, 1.0F)
            .shadow(984596704, 22.0F, 0.0F, 8.0F, -3.0F);
      float rad = hv.radius(x, y, w, h);
      if (rad > 0.5F) {
         s.spot(hv.cx, hv.cy, rad, spot);
      }

      s.draw();
      MenuGL.rect(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, r - 1.0F).border(withAlpha(-721921, 0.85F * (1.0F - smooth(hv.p))), 1.0F).draw();
   }

   private void renderAccounts(float dt) {
      float px = 128.0F;
      float py = 268.0F;
      float pw = 800.0F;
      float ph = 584.0F;
      MenuGL.rect(px, py, pw, ph, 24.0F).fill(-218432514).border(-419430401, 1.0F).shadow(1387579110, 50.0F, 0.0F, 20.0F, -6.0F).draw();
      AppleMenuScreen.Hover back = this.hover("back", 152.0F, 292.0F, 40.0F, 40.0F, dt);
      MenuGL.Shape bs = MenuGL.rect(152.0F, 292.0F, 40.0F, 40.0F, 11.0F).fill(-1).shadow(513782484, 6.0F, 0.0F, 2.0F, 0.0F);
      float br = back.radius(152.0F, 292.0F, 40.0F, 40.0F);
      if (br > 0.5F) {
         bs.spot(back.cx, back.cy, br, -2300166);
      }

      bs.draw();
      TextCache.icon(TextCache.Face.FA, 61536, 15.5F, 172.0F, 312.0F, blend(-11050123, -14131784, back.p));
      this.hit(152.0F, 292.0F, 40.0F, 40.0F, () -> this.go(AppleMenuScreen.Page.MENU));
      float tw = TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 23.6F, "Accounts", 208.0F, 312.0F, -14932683, TextCache.Align.LEFT);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 23.6F, String.valueOf(AltStore.all().size()), 208.0F + tw + 15.0F, 312.0F, -7170142, TextCache.Align.LEFT);
      this.renderLeftColumn(dt);
      this.renderList(dt);
   }

   private void renderLeftColumn(float dt) {
      float x = 152.0F;
      float w = 248.0F;
      this.nickname.focusAnim = this.nickname.focusAnim + ((this.nickname.focused ? 1 : 0) - this.nickname.focusAnim) * (1.0F - (float)Math.exp(-dt * 14.0F));
      MenuGL.rect(x, 356.0F, w, 44.0F, 10.0F)
         .fill(-1)
         .border(withAlpha(-7491346, this.nickname.focusAnim), 1.5F)
         .shadow(346010324, 4.0F, 0.0F, 1.0F, 0.0F)
         .draw();
      TextCache.icon(TextCache.Face.FA, 61447, 14.5F, 173.0F, 378.0F, -7170142);
      this.nickname.render(194.0F, 378.0F, 170.0F, 13.4F, "Nickname", -14932683, -7235933, -14131784);
      TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.4F, this.nickname.text.length() + "/16", 388.0F, 378.0F, -7366488, TextCache.Align.RIGHT);
      this.hit(x, 356.0F, w, 44.0F, () -> {
         this.nickname.focused = true;
         this.search.focused = false;
      }, StandardCursors.IBEAM);
      AppleMenuScreen.Hover add = this.hover("add", x, 408.0F, w, 44.0F, dt);
      MenuGL.Shape as = MenuGL.rect(x, 408.0F, w, 44.0F, 10.0F).fill(-14131784).shadow(1076387256, 10.0F, 0.0F, 4.0F, -2.0F);
      float ar = add.radius(x, 408.0F, w, 44.0F);
      if (ar > 0.5F) {
         as.spot(add.cx, add.cy, ar, -12948282);
      }

      as.draw();
      TextCache.icon(TextCache.Face.FA, 43, 15.0F, 173.0F, 430.0F, -1);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.4F, "Add account", 194.0F, 430.0F, -1, TextCache.Align.LEFT);
      this.hit(x, 408.0F, w, 44.0F, this::addFromField);
      AppleMenuScreen.Hover rnd = this.hover("random", x, 460.0F, w, 44.0F, dt);
      this.row(x, 460.0F, w, 44.0F, rnd, -2300166);
      TextCache.icon(TextCache.Face.FA, 62755, 13.5F, 173.0F, 482.0F, -10985354);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.4F, "Random nick", 194.0F, 482.0F, -14932683, TextCache.Align.LEFT);
      this.hit(x, 460.0F, w, 44.0F, () -> {
         this.nickname.set(NickGenerator.generate());
         this.nickname.focused = true;
         this.search.focused = false;
      });
      AppleMenuScreen.Hover ms = this.hover("microsoft", x, 512.0F, w, 44.0F, dt);
      this.row(x, 512.0F, w, 44.0F, ms, -2300166);
      IconCache.draw(IconCache.Kind.MICROSOFT, 15.0F, 173.0F, 534.0F, -1);
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.4F, "Microsoft login", 194.0F, 534.0F, -14932683, TextCache.Align.LEFT);
      this.hit(x, 512.0F, w, 44.0F, () -> this.setStatus("Microsoft login is not available in this build"));
      float age = (float)(System.currentTimeMillis() - this.statusAt) / 1000.0F;
      if (!this.status.isEmpty() && age < 6.0F) {
         float a = Math.min(1.0F, age / 0.2F) * (age > 5.0F ? 6.0F - age : 1.0F);
         TextCache.draw(TextCache.Face.MEDIUM, 11.2F, this.status, 154.0F, 574.0F, withAlpha(-7432281, a), TextCache.Align.LEFT);
      }

      boolean confirm = System.currentTimeMillis() < this.clearConfirmUntil;
      AppleMenuScreen.Hover clr = this.hover("clear", x, 784.0F, w, 44.0F, dt);
      MenuGL.Shape cs = MenuGL.rect(x, 784.0F, w, 44.0F, 10.0F).fill(confirm ? -664866 : -1711276033);
      float cr = clr.radius(x, 784.0F, w, 44.0F);
      if (cr > 0.5F && !confirm) {
         cs.spot(clr.cx, clr.cy, cr, -268310);
      }

      cs.draw();
      TextCache.icon(TextCache.Face.FA, 62189, 13.5F, 173.0F, 806.0F, -3120785);
      TextCache.drawMiddle(
         TextCache.Face.SEMIBOLD, 13.4F, confirm ? "Click again to clear" : "Clear all", 194.0F, 806.0F, confirm ? -3118731 : -3120785, TextCache.Align.LEFT
      );
      this.hit(x, 784.0F, w, 44.0F, () -> {
         if (System.currentTimeMillis() < this.clearConfirmUntil) {
            AltStore.clear();
            this.clearConfirmUntil = 0L;
            this.rowAnim.clear();
            this.setStatus("All accounts removed");
         } else {
            this.clearConfirmUntil = System.currentTimeMillis() + 3000L;
         }
      });
   }

   private void row(float x, float y, float w, float h, AppleMenuScreen.Hover hv, int spot) {
      MenuGL.Shape s = MenuGL.rect(x, y, w, h, 10.0F).fill(-1711276033);
      float r = hv.radius(x, y, w, h);
      if (r > 0.5F) {
         s.spot(hv.cx, hv.cy, r, spot);
      }

      s.draw();
   }

   private void renderList(float dt) {
      this.search.focusAnim = this.search.focusAnim + ((this.search.focused ? 1 : 0) - this.search.focusAnim) * (1.0F - (float)Math.exp(-dt * 14.0F));
      MenuGL.rect(416.0F, 356.0F, 488.0F, 44.0F, 10.0F).fill(-637534209).border(withAlpha(-7491346, this.search.focusAnim), 1.5F).draw();
      TextCache.icon(TextCache.Face.FA, 61442, 14.5F, 437.0F, 378.0F, -6643540);
      this.search.render(458.0F, 378.0F, 420.0F, 13.4F, "Search accounts", -14932683, -7366747, -14131784);
      this.hit(416.0F, 356.0F, 488.0F, 44.0F, () -> {
         this.search.focused = true;
         this.nickname.focused = false;
      }, StandardCursors.IBEAM);
      String query = this.search.text.trim();
      List<AltStore.Alt> pinned = AltStore.pinned(query);
      List<AltStore.Alt> rest = AltStore.unpinned(query);
      float top = 404.0F;
      float bottom = 828.0F;
      if (pinned.isEmpty() && rest.isEmpty()) {
         boolean filtered = !query.isEmpty() && !AltStore.all().isEmpty();
         MenuGL.textureRotated(LogoTexture.get(), 660.0F, 582.0F, 64.0F, 0.0F, 0.8F, -5003028);
         TextCache.draw(TextCache.Face.SEMIBOLD, 13.8F, filtered ? "Nothing found" : "No accounts yet", 660.0F, 632.0F, -14932683, TextCache.Align.CENTER);
         if (filtered) {
            TextCache.draw(TextCache.Face.MEDIUM, 11.4F, "No account matches “" + query + "”", 660.0F, 662.0F, -7300954, TextCache.Align.CENTER);
         } else {
            TextCache.draw(TextCache.Face.MEDIUM, 11.4F, "Type a nickname on the left or roll a", 660.0F, 662.0F, -7300954, TextCache.Align.CENTER);
            TextCache.draw(TextCache.Face.MEDIUM, 11.4F, "random one", 660.0F, 682.0F, -7300954, TextCache.Align.CENTER);
         }
      } else {
         List<Object[]> items = new ArrayList<>();
         float y = 412.0F;
         if (!pinned.isEmpty()) {
            items.add(new Object[]{"Pinned", y});
            y += 32.0F;

            for (AltStore.Alt alt : pinned) {
               items.add(new Object[]{alt, y});
               y += 64.0F;
            }

            items.add(new Object[]{"All", y});
            y += 32.0F;
         }

         for (AltStore.Alt alt : rest) {
            items.add(new Object[]{alt, y});
            y += 64.0F;
         }

         float content = y - 412.0F;
         float maxScroll = Math.max(0.0F, content - (bottom - 412.0F) + 8.0F);
         this.listScrollTarget = Math.max(0.0F, Math.min(maxScroll, this.listScrollTarget));
         this.listScroll = this.listScroll + (this.listScrollTarget - this.listScroll) * (1.0F - (float)Math.exp(-dt * 16.0F));
         MenuGL.setClip(416.0F, top, 488.0F, bottom - top, 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
         String active = this.client.getSession().getUsername();
         boolean overList = this.mx >= 416.0F && this.mx <= 904.0F && this.my >= top && this.my <= bottom;
         Set<String> seen = new HashSet<>();

         for (Object[] item : items) {
            float itemY = (Float)item[1] - this.listScroll;
            if (item[0] instanceof String header) {
               TextCache.drawMiddle(TextCache.Face.MEDIUM, 10.6F, header, 436.0F, itemY + 19.0F, -7300954, TextCache.Align.LEFT);
            } else {
               AltStore.Alt alt = (AltStore.Alt)item[0];
               seen.add(alt.name);
               float[] anim = this.rowAnim.computeIfAbsent(alt.name, k -> new float[]{itemY - 10.0F, 0.0F});
               anim[0] += (itemY - anim[0]) * (1.0F - (float)Math.exp(-dt * 14.0F));
               anim[1] += (1.0F - anim[1]) * (1.0F - (float)Math.exp(-dt * 10.0F));
               float ry = anim[0];
               if (!(ry + 64.0F < top) && !(ry > bottom)) {
                  this.renderRow(alt, ry, anim[1], alt.name.equals(active), overList, dt);
               }
            }
         }

         this.rowAnim.keySet().retainAll(seen);
         MenuGL.resetClip();
      }
   }

   private void renderRow(AltStore.Alt alt, float top, float appear, boolean active, boolean overList, float dt) {
      float center = top + 35.0F;
      float bx = 424.0F;
      float bw = 472.0F;
      float by = center - 29.0F;
      float bh = 58.0F;
      boolean inside = overList && this.inside(bx, by, bw, bh);
      AppleMenuScreen.Hover hv = this.hover("row:" + alt.name, bx, by, bw, bh, dt, inside);
      float prev = MenuGL.alpha();
      MenuGL.setAlpha(prev * appear);
      float bg = active ? 1.0F : smooth(hv.p) * 0.75F;
      if (bg > 0.01F) {
         MenuGL.rect(bx, by, bw, bh, 12.0F).fill(withAlpha(-1, bg)).shadow(withAlpha(581088470, bg), 12.0F, 0.0F, 4.0F, -2.0F).draw();
      }

      int tex = SkinFaces.texture(alt.name);
      if (tex == 0) {
         MenuGL.rect(434.0F, center - 20.0F, 40.0F, 40.0F, 6.0F).fill(-1840653).draw();
      } else {
         float fade = SkinFaces.appear(alt.name);
         if (fade < 1.0F) {
            MenuGL.rect(434.0F, center - 20.0F, 40.0F, 40.0F, 6.0F).fill(withAlpha(-1840653, 1.0F - fade)).draw();
         }

         MenuGL.texture(tex, 434.0F, center - 20.0F, 40.0F, 40.0F, withAlpha(-1, fade), 0, 6.0F, false);
      }

      if (active) {
         MenuGL.rect(430.5F, center - 23.5F, 47.0F, 47.0F, 9.0F).border(-8673556, 2.0F).draw();
      }

      TextCache.draw(TextCache.Face.SEMIBOLD, 15.4F, alt.name, 484.0F, center - 3.5F, -15129289, TextCache.Align.LEFT);
      if (active) {
         TextCache.draw(TextCache.Face.MEDIUM, 11.8F, "Active now", 484.0F, center + 15.0F, -13608028, TextCache.Align.LEFT);
      } else {
         TextCache.draw(TextCache.Face.MEDIUM, 11.8F, "Offline · " + AltStore.addedText(alt), 484.0F, center + 15.0F, -7300958, TextCache.Align.LEFT);
      }

      float buttons = Math.max(smooth(hv.p), 0.0F);
      AppleMenuScreen.Hover pin = this.hover(
         "pin:" + alt.name, 817.0F, center - 14.0F, 28.0F, 28.0F, dt, inside && this.inside(817.0F, center - 14.0F, 28.0F, 28.0F)
      );
      AppleMenuScreen.Hover del = this.hover(
         "del:" + alt.name, 857.0F, center - 14.0F, 28.0F, 28.0F, dt, inside && this.inside(857.0F, center - 14.0F, 28.0F, 28.0F)
      );
      float pinAlpha = alt.pinned ? 1.0F : buttons;
      if (pinAlpha > 0.01F) {
         if (pin.p > 0.01F) {
            MenuGL.rect(817.0F, center - 14.0F, 28.0F, 28.0F, 8.0F).fill(withAlpha(-2299910, pin.p)).draw();
         }

         TextCache.icon(TextCache.Face.FA, 61581, 13.5F, 831.0F, center, withAlpha(alt.pinned ? -14131784 : blend(-6446417, -14131784, pin.p), pinAlpha));
      }

      if (buttons > 0.01F) {
         if (del.p > 0.01F) {
            MenuGL.rect(857.0F, center - 14.0F, 28.0F, 28.0F, 8.0F).fill(withAlpha(-401951, del.p)).draw();
         }

         TextCache.icon(TextCache.Face.FA, 62189, 13.0F, 871.0F, center, withAlpha(blend(-6315093, -3120785, del.p), buttons));
      }

      MenuGL.setAlpha(prev);
      if (overList) {
         this.hit(bx, by, bw, bh, () -> this.login(alt.name));
         if (alt.pinned || buttons > 0.3F) {
            this.hit(817.0F, center - 14.0F, 28.0F, 28.0F, () -> AltStore.togglePin(alt));
         }

         if (buttons > 0.3F) {
            this.hit(857.0F, center - 14.0F, 28.0F, 28.0F, () -> {
               AltStore.remove(alt);
               this.setStatus(alt.name + " removed");
            });
         }
      }
   }

   private void addFromField() {
      String name = this.nickname.text.trim();
      if (name.isEmpty()) {
         this.setStatus("Type a nickname first");
      } else if (!AltStore.isValid(name)) {
         this.setStatus("3-16 characters: letters, digits, _");
      } else if (AltStore.find(name) != null) {
         this.setStatus(name + " is already added");
      } else {
         AltStore.add(name);
         this.nickname.set("");
         this.listScrollTarget = 0.0F;
         this.setStatus(name + " added");
      }
   }

   private void login(String name) {
      ((MinecraftClientAccessor)this.client).setSession(createOfflineSession(name));
   }

   private static Session createOfflineSession(String name) {
      return new Session(name, UUID.randomUUID(), "0", Optional.empty(), Optional.empty());
   }

   private void setStatus(String text) {
      this.status = text;
      this.statusAt = System.currentTimeMillis();
   }

   private double toDesignX(double guiX) {
      return MenuGL.dx((float)(guiX * this.client.getWindow().getFramebufferWidth() / this.width));
   }

   private double toDesignY(double guiY) {
      return MenuGL.dy((float)(guiY * this.client.getWindow().getFramebufferHeight() / this.height));
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0 && this.interactive()) {
         double x = this.toDesignX(click.x());
         double y = this.toDesignY(click.y());

         for (int i = this.hits.size() - 1; i >= 0; i--) {
            AppleMenuScreen.Hit hit = this.hits.get(i);
            if (x >= hit.x && x < hit.x + hit.w && y >= hit.y && y < hit.y + hit.h) {
               if (hit.cursor != StandardCursors.IBEAM) {
                  this.nickname.focused = this.page == AppleMenuScreen.Page.ACCOUNTS && this.nickname.focused;
               }

               hit.action.run();
               return true;
            }
         }

         this.search.focused = false;
         return false;
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      if (this.changelogOpen) {
         this.changelogScrollTarget = Math.max(0, Math.min(this.changelogMaxScroll, this.changelogScrollTarget - (float)vertical * 58));
         return true;
      }
      if (this.page == AppleMenuScreen.Page.ACCOUNTS) {
         this.listScrollTarget -= (float)vertical * 56.0F;
         return true;
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (this.changelogOpen) {
         if (key == 256) this.changelogOpen = false;
         if (key == 264 || key == 267) this.changelogScrollTarget = Math.min(this.changelogMaxScroll, this.changelogScrollTarget + (key == 267 ? 350 : 55));
         if (key == 265 || key == 266) this.changelogScrollTarget = Math.max(0, this.changelogScrollTarget - (key == 266 ? 350 : 55));
         return true;
      }
      if (key == 256) {
         if (this.page == AppleMenuScreen.Page.ACCOUNTS) {
            this.go(AppleMenuScreen.Page.MENU);
         }

         return true;
      } else if (this.page != AppleMenuScreen.Page.ACCOUNTS) {
         return false;
      } else if (key == 258) {
         boolean toSearch = this.nickname.focused;
         this.nickname.focused = !toSearch;
         this.search.focused = toSearch;
         return true;
      } else if ((key == 257 || key == 335) && this.nickname.focused) {
         this.addFromField();
         return true;
      } else {
         return this.nickname.keyPressed(key, input.modifiers()) || this.search.keyPressed(key, input.modifiers());
      }
   }

   public boolean charTyped(CharInput input) {
      return this.page != AppleMenuScreen.Page.ACCOUNTS ? false : this.nickname.charTyped(input.codepoint()) || this.search.charTyped(input.codepoint());
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public boolean shouldPause() {
      return false;
   }

   private boolean inside(float x, float y, float w, float h) {
      return this.interactive() && this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   private AppleMenuScreen.Hover hover(String id, float x, float y, float w, float h, float dt) {
      return this.hover(id, x, y, w, h, dt, this.inside(x, y, w, h));
   }

   private AppleMenuScreen.Hover hover(String id, float x, float y, float w, float h, float dt, boolean inside) {
      AppleMenuScreen.Hover hv = this.hovers.computeIfAbsent(id, k -> new AppleMenuScreen.Hover());
      hv.update(inside, this.mx, this.my, dt);
      return hv;
   }

   private void hit(float x, float y, float w, float h, Runnable action) {
      this.hit(x, y, w, h, action, StandardCursors.POINTING_HAND);
   }

   private void hit(float x, float y, float w, float h, Runnable action, Cursor cursor) {
      this.hits.add(new AppleMenuScreen.Hit(x, y, w, h, action, cursor));
      if (this.inside(x, y, w, h)) {
         this.cursor = cursor;
      }
   }

   static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   static float smooth(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return t * t * (3.0F - 2.0F * t);
   }

   static float ease(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return 1.0F - (float)Math.pow(1.0F - t, 3.0);
   }

   static int withAlpha(int argb, float alpha) {
      int a = Math.round((argb >>> 24) * Math.max(0.0F, Math.min(1.0F, alpha)));
      return a << 24 | argb & 16777215;
   }

   static int blend(int from, int to, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int a = Math.round(lerp(from >>> 24, to >>> 24, t));
      int r = Math.round(lerp(from >> 16 & 0xFF, to >> 16 & 0xFF, t));
      int g = Math.round(lerp(from >> 8 & 0xFF, to >> 8 & 0xFF, t));
      int b = Math.round(lerp(from & 0xFF, to & 0xFF, t));
      return a << 24 | r << 16 | g << 8 | b;
   }

   private void face(String name, float x, float y, float size, float radius) {
      int tex = SkinFaces.texture(name);
      if (tex == 0) {
         MenuGL.rect(x, y, size, size, radius).fill(-1840653).draw();
      } else {
         MenuGL.texture(tex, x, y, size, size, withAlpha(-1, SkinFaces.appear(name)), 0, radius, false);
      }
   }

   private record Hit(float x, float y, float w, float h, Runnable action, Cursor cursor) {
   }

   static final class Hover {
      float p;
      float cx = Float.NaN;
      float cy;

      void update(boolean inside, float mouseX, float mouseY, float dt) {
         if (Float.isNaN(this.cx)) {
            this.cx = mouseX;
            this.cy = mouseY;
         }

         float follow = 1.0F - (float)Math.exp(-dt * 18.0F);
         this.cx = this.cx + (mouseX - this.cx) * follow;
         this.cy = this.cy + (mouseY - this.cy) * follow;
         float target = inside ? 1.0F : 0.0F;
         this.p = this.p + (target - this.p) * (1.0F - (float)Math.exp(-dt * (inside ? 4.2F : 3.4F)));
         if (this.p < 0.002F) {
            this.p = 0.0F;
         }
      }

      float radius(float x, float y, float w, float h) {
         if (this.p <= 0.0F) {
            return 0.0F;
         } else {
            float far = 0.0F;
            float[][] corners = new float[][]{{x, y}, {x + w, y}, {x, y + h}, {x + w, y + h}};

            for (float[] c : corners) {
               float dx = c[0] - this.cx;
               float dy = c[1] - this.cy;
               far = Math.max(far, (float)Math.sqrt(dx * dx + dy * dy));
            }

            return far * AppleMenuScreen.smooth(this.p) * 1.02F;
         }
      }
   }

   static enum Page {
      MENU,
      ACCOUNTS;
   }
}
