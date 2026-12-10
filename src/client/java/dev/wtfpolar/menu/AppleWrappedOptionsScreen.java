package dev.wtfpolar.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.client.input.MouseInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleWrappedOptionsScreen extends AppleScreenBase {
   private static final float ROW_H = 58.0F, HEAD_H = 46.0F, GAP = 10.0F;

   private final Screen vanilla;
   private final String title;
   private float scroll, scrollTarget;
   private ClickableWidget dragging;
   private float dragT = -1.0F;

   public AppleWrappedOptionsScreen(Screen vanilla) {
      super(vanilla.getTitle().getString(), null);
      this.vanilla = vanilla;
      this.title = vanilla.getTitle().getString();
   }

   @Override
   protected void init() {
      this.vanilla.init(this.width, this.height);
   }

   @Override
   protected void openVanilla() {
      AppleOptionsScreen.vanilla = true;
      this.client.setScreen(this.vanilla);
   }

   @Override
   protected String headerTitle() {
      return this.title;
   }

   @Override
   protected String headerCount() {
      return "";
   }

   @Override
   protected void goBack() {
      this.releaseDrag();
      try {
         this.vanilla.removed();
      } catch (RuntimeException ignored) {
      }
      this.client.options.write();
      try {
         this.vanilla.close();
      } catch (RuntimeException ignored) {
      }
      if (this.client.currentScreen == this) {
         Screen back = this.vanilla instanceof net.minecraft.client.gui.screen.option.GameOptionsScreen g ? g.parent : null;
         this.client.setScreen(back);
      }
   }

   @Override
   public void close() {
      this.goBack();
   }


   protected record Item(ClickableWidget widget, boolean header, boolean full) {
   }

   protected List<Item> items() {
      List<Item> out = new ArrayList<>();
      List<ClickableWidget> loose = new ArrayList<>();
      for (Element e : this.vanilla.children()) {
         if (e instanceof EntryListWidget<?> list) collectList(list, out);
         else if (e instanceof ClickableWidget w) loose.add(w);
      }
      for (ClickableWidget w : loose) {
         if (!w.visible || w.getWidth() <= 0 || w.getHeight() <= 0) continue;
         if (isDoneButton(w)) continue;
         out.add(new Item(w, false, true));
      }
      return out;
   }

   private static boolean isDoneButton(ClickableWidget w) {
      String msg = w.getMessage().getString().trim().toLowerCase(java.util.Locale.ROOT);
      for (String key : new String[]{"gui.done", "gui.cancel", "gui.back"}) {
         if (msg.equals(Text.translatable(key).getString().trim().toLowerCase(java.util.Locale.ROOT))) return true;
      }
      return false;
   }

   private static void collectList(EntryListWidget<?> list, List<Item> out) {
      for (Object entry : list.children()) {
         if (!(entry instanceof ParentElement pe)) continue;
         List<ClickableWidget> row = new ArrayList<>();
         collect(pe, row);
         for (ClickableWidget w : row) {
            if (!w.visible) continue;
            boolean header = w instanceof TextWidget;
            out.add(new Item(w, header, header || row.size() == 1 || w.getWidth() > 200));
         }
      }
   }

   private static void collect(ParentElement parent, List<ClickableWidget> out) {
      for (Element c : parent.children()) {
         if (c instanceof ClickableWidget w) out.add(w);
         else if (c instanceof ParentElement p) collect(p, out);
      }
   }


   private record Placed(Item item, float x, float y, float w, float h) {
   }

   private List<Placed> layout(List<Item> items) {
      List<Placed> out = new ArrayList<>();
      float colW = (LIST_W - GAP) / 2.0F;
      float y = 0.0F;
      int col = 0;
      for (Item it : items) {
         if (it.header() || it.full()) {
            if (col == 1) {
               y += ROW_H + GAP;
               col = 0;
            }
            float h = it.header() ? HEAD_H : ROW_H;
            out.add(new Placed(it, LIST_X, y, LIST_W, h));
            y += h + (it.header() ? 0.0F : GAP);
         } else {
            out.add(new Placed(it, LIST_X + col * (colW + GAP), y, colW, ROW_H));
            if (col == 1) y += ROW_H + GAP;
            col ^= 1;
         }
      }
      return out;
   }

   private static float contentHeight(List<Placed> placed) {
      float h = 0.0F;
      for (Placed p : placed) h = Math.max(h, p.y() + p.h());
      return h;
   }


   @Override
   protected void renderColumn(float dt) {
      List<Placed> placed = this.layout(this.items());
      float y = 292.0F;
      boolean any = false;
      for (Placed p : placed) {
         if (!p.item().header()) continue;
         if (!any) {
            this.label("Разделы", COL_X, y);
            y += 16.0F;
            any = true;
         }
         String name = p.item().widget().getMessage().getString();
         float target = p.y();
         this.button("sec_" + name, COL_X, y, COL_W, 0xf0c9, name, MUTED, TEXT,
               () -> this.scrollTarget = target, dt);
         y += 52.0F;
         if (y > 740.0F) break;
      }
      if (!any) {
         TextCache.draw(TextCache.Face.MEDIUM, 11.4F, "Изменения применяются сразу", COL_X + 2.0F, 304.0F, TEXT_2, TextCache.Align.LEFT);
      }
      this.primaryButton("done", COL_X, 800.0F, COL_W, F_CHECK, "Готово", this::goBack, dt);
   }


   @Override
   protected void renderList(float dt) {
      List<Placed> placed = this.layout(this.items());
      float view = LIST_BOTTOM - LIST_TOP - 8.0F;
      float content = contentHeight(placed);
      float maxScroll = Math.max(0.0F, content - view);
      this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));

      boolean down = GLFW.glfwGetMouseButton(this.client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
      if (!down) this.releaseDrag();

      MenuGL.setClip(LIST_X - 4.0F, LIST_TOP, LIST_W + 8.0F, LIST_BOTTOM - LIST_TOP, this.scroll > 1.0F ? 24.0F : 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
      int i = 0;
      for (Placed p : placed) {
         float y = LIST_TOP + 4.0F + p.y() - this.scroll;
         i++;
         if (y + p.h() < LIST_TOP || y > LIST_BOTTOM) continue;
         if (p.item().header()) {
            TextCache.draw(TextCache.Face.SEMIBOLD, 14.6F, p.item().widget().getMessage().getString(), p.x() + 4.0F, y + 30.0F, TEXT, TextCache.Align.LEFT);
            continue;
         }
         this.cell("w" + i, p.item().widget(), p.x(), y, p.w(), p.h(), down, dt);
      }
      MenuGL.resetClip();
      this.scrollbar(this.scroll, maxScroll, content + 8.0F, this.overList());
   }

   private void cell(String id, ClickableWidget w, float x, float y, float cw, float ch, boolean down, float dt) {
      String msg = w.getMessage().getString();
      int split = msg.lastIndexOf(": ");
      String name = split > 0 ? msg.substring(0, split) : msg;
      String value = split > 0 ? msg.substring(split + 2) : null;
      boolean active = w.active;
      float a = active ? 1.0F : 0.45F;
      boolean visible = this.overList();

      AppleMenuScreen.Hover hv = this.hover(id, x, y, cw, ch, dt, active && visible && this.inside(x, y, cw, ch));
      MenuGL.Shape s = MenuGL.rect(x, y, cw, ch, 14.0F)
            .fill(AppleMenuScreen.withAlpha(-1, (0.72F + 0.28F * hv.p) * a))
            .shadow(AppleMenuScreen.withAlpha(346010324, (0.6F + 0.4F * hv.p) * a), 8.0F, 0.0F, 2.0F, 0.0F);
      float r = hv.radius(x, y, cw, ch);
      if (r > 0.5F && !(w instanceof SliderWidget)) s.spot(hv.cx, hv.cy, r, -2300166);
      s.draw();

      int textColor = AppleMenuScreen.withAlpha(TEXT, a);
      if (w instanceof SliderWidget slider) {
         TextCache.draw(TextCache.Face.SEMIBOLD, 12.2F, this.ellipsize(TextCache.Face.SEMIBOLD, 12.2F, name, cw * 0.55F), x + 16.0F, y + 24.0F, textColor, TextCache.Align.LEFT);
         if (value != null) {
            TextCache.draw(TextCache.Face.MEDIUM, 11.2F, this.ellipsize(TextCache.Face.MEDIUM, 11.2F, value, cw * 0.4F), x + cw - 16.0F, y + 24.0F, AppleMenuScreen.withAlpha(ACCENT, a), TextCache.Align.RIGHT);
         }
         float t = (float) Math.max(0.0, Math.min(1.0, slider.value));
         float tx = x + 16.0F, tw = cw - 32.0F, ty = y + 40.0F;
         MenuGL.rect(tx, ty - 3.0F, tw, 6.0F, 3.0F).fill(AppleMenuScreen.withAlpha(LINE, a)).draw();
         MenuGL.rect(tx, ty - 3.0F, Math.max(6.0F, tw * t), 6.0F, 3.0F).fill(AppleMenuScreen.withAlpha(ACCENT, a)).draw();
         float knob = 14.0F + 2.0F * hv.p;
         MenuGL.rect(tx + tw * t - knob / 2.0F, ty - knob / 2.0F, knob, knob, knob / 2.0F).fill(-1)
               .border(AppleMenuScreen.withAlpha(ACCENT, a), 2.0F).shadow(581088470, 6.0F, 0.0F, 2.0F, 0.0F).draw();

         if (active && visible && down && this.dragging == null && this.inside(x, y, cw, ch)) this.dragging = w;
         if (this.dragging == w) {
            float nt = Math.max(0.0F, Math.min(1.0F, (this.mx - tx) / tw));
            if (Math.abs(nt - this.dragT) > 1.0E-4F || this.dragT < 0.0F) {
               this.dragT = nt;
               w.onClick(sliderClick(w, nt), false);
            }
         }
         return;
      }

      if (value == null) {
         TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 12.8F, this.ellipsize(TextCache.Face.SEMIBOLD, 12.8F, name, cw - 60.0F), x + 16.0F, y + ch / 2.0F, textColor, TextCache.Align.LEFT);
         TextCache.icon(TextCache.Face.FA, 0xf054, 11.0F, x + cw - 22.0F, y + ch / 2.0F, AppleMenuScreen.withAlpha(MUTED, a));
      } else {
         TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 12.2F, this.ellipsize(TextCache.Face.SEMIBOLD, 12.2F, name, cw * 0.55F), x + 16.0F, y + ch / 2.0F, textColor, TextCache.Align.LEFT);
         Boolean on = toggleState(value);
         if (on != null) {
            float sw = 40.0F, sh = 22.0F, sx = x + cw - 16.0F - sw, sy = y + ch / 2.0F - sh / 2.0F;
            MenuGL.rect(sx, sy, sw, sh, sh / 2.0F).fill(AppleMenuScreen.withAlpha(on ? ACCENT : LINE, a)).draw();
            float kx = on ? sx + sw - sh + 3.0F : sx + 3.0F;
            MenuGL.rect(kx, sy + 3.0F, sh - 6.0F, sh - 6.0F, (sh - 6.0F) / 2.0F).fill(-1).shadow(581088470, 4.0F, 0.0F, 1.0F, 0.0F).draw();
         } else {
            String v = this.ellipsize(TextCache.Face.MEDIUM, 11.2F, value, cw * 0.42F);
            float vw = TextCache.measure(TextCache.Face.MEDIUM, 11.2F, v) + 22.0F;
            float px = x + cw - 16.0F - vw;
            MenuGL.rect(px, y + ch / 2.0F - 13.0F, vw, 26.0F, 13.0F).fill(AppleMenuScreen.withAlpha(AppleMenuScreen.blend(-1052689, -2300166, hv.p), a)).draw();
            TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.2F, v, px + vw / 2.0F, y + ch / 2.0F, AppleMenuScreen.withAlpha(ACCENT, a), TextCache.Align.CENTER);
         }
      }
      if (active && visible) {
         this.hit(x, y, cw, ch, () -> w.onClick(new Click(w.getX() + 1.0, w.getY() + 1.0, new MouseInput(0, 0)), false));
      }
   }

   private static Click sliderClick(ClickableWidget w, float t) {
      double x = w.getX() + 4.0 + t * (w.getWidth() - 8.0);
      return new Click(x, w.getY() + 1.0, new MouseInput(0, 0));
   }

   private void releaseDrag() {
      if (this.dragging != null) {
         try {
            this.dragging.onRelease(sliderClick(this.dragging, Math.max(0.0F, this.dragT)));
         } catch (RuntimeException ignored) {
         }
      }
      this.dragging = null;
      this.dragT = -1.0F;
   }

   private static Boolean toggleState(String value) {
      String on = Text.translatable("options.on").getString();
      String off = Text.translatable("options.off").getString();
      if (value.equalsIgnoreCase(on)) return Boolean.TRUE;
      if (value.equalsIgnoreCase(off)) return Boolean.FALSE;
      return null;
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      this.scrollTarget -= (float) vertical * 64.0F;
      return true;
   }
}
