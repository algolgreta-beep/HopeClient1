package dev.wtfpolar.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.client.input.MouseInput;
import net.minecraft.text.Text;
import dev.wtfpolar.menu.gfx.LogoTexture;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleGameMenuScreen extends Screen {
   private static final int TEXT = -14932683, TEXT_2 = -7300954, ACCENT = -14131784, RED = -3120785;
   private static AppleGameMenuScreen current;

   private final GameMenuScreen vanilla;
   private final Map<String, AppleMenuScreen.Hover> hovers = new HashMap<>();
   private final List<float[]> hitRects = new ArrayList<>();
   private final List<Runnable> hitActions = new ArrayList<>();
   private float appear;
   private long last;
   private float mx, my;

   public AppleGameMenuScreen(GameMenuScreen vanilla) {
      super(Text.literal("Меню"));
      this.vanilla = vanilla;
   }

   @Override
   protected void init() {
      this.vanilla.init(this.width, this.height);
      current = this;
   }

   @Override
   public void removed() {
      if (current == this) current = null;
   }

   @Override
   public boolean shouldPause() {
      return this.vanilla.shouldPause();
   }

   @Override
   public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float delta) {
   }

   public static void drawPresent() {
      AppleGameMenuScreen s = current;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (s == null || mc.currentScreen != s) return;
      try {
         s.draw(mc);
      } catch (RuntimeException ignored) {
      }
   }

   private record Btn(ClickableWidget w, boolean wide) {
   }

   private List<Btn> buttons() {
      List<ClickableWidget> all = new ArrayList<>();
      collect(this.vanilla, all);
      List<Btn> out = new ArrayList<>();
      for (ClickableWidget w : all) {
         if (!w.visible || w instanceof TextWidget) continue;
         out.add(new Btn(w, w.getWidth() > 150));
      }
      return out;
   }

   private static void collect(ParentElement p, List<ClickableWidget> out) {
      for (Element e : p.children()) {
         if (e instanceof ClickableWidget w) out.add(w);
         else if (e instanceof ParentElement pe) collect(pe, out);
      }
   }

   private void draw(MinecraftClient mc) {
      long now = System.nanoTime();
      float dt = this.last == 0L ? 0.016F : Math.min(0.1F, (now - this.last) / 1.0E9F);
      this.last = now;
      this.appear = Math.min(1.0F, this.appear + dt / 0.22F);
      float e = AppleMenuScreen.ease(this.appear);

      int fbW = mc.getWindow().getFramebufferWidth(), fbH = mc.getWindow().getFramebufferHeight();
      if (fbW <= 0 || fbH <= 0) return;
      MenuGL.scale = Math.min(fbW / 1920.0F, fbH / 1080.0F);
      MenuGL.offsetX = 0.0F;
      MenuGL.offsetY = (fbH - 1080.0F * MenuGL.scale) / 2.0F;
      float designW = fbW / MenuGL.scale;
      double mpx = mc.mouse.getX() * fbW / Math.max(1, mc.getWindow().getWidth());
      double mpy = mc.mouse.getY() * fbH / Math.max(1, mc.getWindow().getHeight());
      this.mx = MenuGL.dx((float) mpx);
      this.my = MenuGL.dy((float) mpy);
      this.hitRects.clear();
      this.hitActions.clear();

      List<Btn> btns = this.buttons();
      List<List<Btn>> rows = new ArrayList<>();
      List<Btn> pending = new ArrayList<>();
      for (Btn b : btns) {
         if (b.wide()) {
            if (!pending.isEmpty()) {
               rows.add(pending);
               pending = new ArrayList<>();
            }
            rows.add(List.of(b));
         } else {
            pending.add(b);
            if (pending.size() == 2) {
               rows.add(pending);
               pending = new ArrayList<>();
            }
         }
      }
      if (!pending.isEmpty()) rows.add(pending);

      float cardW = 560.0F, rowH = 52.0F, gap = 10.0F;
      float cardH = 120.0F + rows.size() * (rowH + gap) + 20.0F;
      float cx = designW / 2.0F;
      float x = cx - cardW / 2.0F;
      float y = 540.0F - cardH / 2.0F + (1.0F - e) * 18.0F;

      MenuGL.toScreen = true;
      if (!MenuGL.begin()) {
         MenuGL.toScreen = false;
         return;
      }
      try {
         MenuGL.rect(-10.0F, -10.0F, designW + 20.0F, 1100.0F, 0.0F).fill(AppleMenuScreen.withAlpha(-16777216, 0.42F * e)).draw();
         MenuGL.setAlpha(e);
         MenuGL.rect(x, y, cardW, cardH, 26.0F).fill(-218432514).border(-419430401, 1.0F)
               .shadow(1387579110, 60.0F, 0.0F, 24.0F, -6.0F).draw();

         MenuGL.textureRotated(LogoTexture.get(), x + 46.0F, y + 52.0F, 40.0F, 0.0F, 1.0F, -6517274);
         TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 22.0F, "Пауза", x + 76.0F, y + 52.0F, TEXT, TextCache.Align.LEFT);
         String where = mc.isInSingleplayer() ? "Одиночная игра"
               : mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "Сервер";
         float ww = TextCache.measure(TextCache.Face.MEDIUM, 11.6F, where) + 32.0F;
         MenuGL.rect(x + cardW - 28.0F - ww, y + 38.0F, ww, 28.0F, 14.0F).fill(-1711276033).draw();
         MenuGL.rect(x + cardW - 28.0F - ww + 12.0F, y + 48.5F, 7.0F, 7.0F, 3.5F).fill(-14370475).draw();
         TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.6F, where, x + cardW - 40.0F, y + 52.0F, TEXT_2, TextCache.Align.RIGHT);

         float by = y + 104.0F;
         int index = 0;
         for (List<Btn> row : rows) {
            float bw = row.size() == 1 ? cardW - 56.0F : (cardW - 56.0F - gap) / 2.0F;
            for (int i = 0; i < row.size(); i++) {
               Btn b = row.get(i);
               float bx = x + 28.0F + i * (bw + gap);
               this.button("b" + index, b.w(), bx, by, bw, rowH, index == 0, dt);
               index++;
            }
            by += rowH + gap;
         }
      } finally {
         MenuGL.setAlpha(1.0F);
         MenuGL.end();
         MenuGL.toScreen = false;
      }
   }

   private void button(String id, ClickableWidget w, float x, float y, float bw, float bh, boolean primary, float dt) {
      boolean exit = isExit(w);
      if (exit) w.active = !dev.wtfpolar.module.impl.player.PvpSafe.isActive();
      boolean active = w.active;
      boolean inside = active && this.mx >= x && this.mx < x + bw && this.my >= y && this.my < y + bh;
      AppleMenuScreen.Hover hv = this.hovers.computeIfAbsent(id, k -> new AppleMenuScreen.Hover());
      hv.update(inside, this.mx, this.my, dt);
      float a = active ? 1.0F : 0.45F;
      int fill = primary ? ACCENT : -1;
      MenuGL.Shape s = MenuGL.rect(x, y, bw, bh, 14.0F).fill(AppleMenuScreen.withAlpha(fill, primary ? a : (0.75F + 0.25F * hv.p) * a))
            .shadow(primary ? 1076387256 : 346010324, 10.0F, 0.0F, 3.0F, -2.0F);
      float r = hv.radius(x, y, bw, bh);
      if (r > 0.5F) s.spot(hv.cx, hv.cy, r, primary ? -12948282 : exit ? -268310 : -2300166);
      s.draw();
      String label = w.getMessage().getString();
      int color = primary ? -1 : exit ? RED : TEXT;
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.6F, label, x + bw / 2.0F, y + bh / 2.0F, AppleMenuScreen.withAlpha(color, a), TextCache.Align.CENTER);
      if (active) {
         this.hitRects.add(new float[]{x, y, bw, bh});
         this.hitActions.add(() -> w.onClick(new Click(w.getX() + 1.0, w.getY() + 1.0, new MouseInput(0, 0)), false));
      }
   }

   private boolean isExit(ClickableWidget w) {
      return w == this.vanilla.exitButton;
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() != 0) return false;
      MinecraftClient mc = MinecraftClient.getInstance();
      int fbW = mc.getWindow().getFramebufferWidth(), fbH = mc.getWindow().getFramebufferHeight();
      float x = MenuGL.dx((float) (click.x() * fbW / Math.max(1, this.width)));
      float y = MenuGL.dy((float) (click.y() * fbH / Math.max(1, this.height)));
      for (int i = this.hitRects.size() - 1; i >= 0; i--) {
         float[] r = this.hitRects.get(i);
         if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) {
            this.hitActions.get(i).run();
            return true;
         }
      }
      return false;
   }
}
