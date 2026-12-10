package dev.wtfpolar.menu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleKeybindsScreen extends AppleScreenBase {
   private static final float ROW_STEP = 56.0F, ROW_H = 48.0F, HEAD_STEP = 44.0F;

   private final MenuTextField search = this.textField(32, c -> c >= ' ' && c != 127);
   private KeyBinding listening;
   private float scroll, scrollTarget;

   public AppleKeybindsScreen(Screen parent) {
      super("Управление", parent);
   }

   @Override
   protected void openVanilla() {
      AppleOptionsScreen.vanilla = true;
      this.client.setScreen(new net.minecraft.client.gui.screen.option.KeybindsScreen(this.parent, this.client.options));
   }

   @Override
   protected String headerTitle() {
      return "Клавиши";
   }

   @Override
   protected String headerCount() {
      return String.valueOf(this.client.options.allKeys.length);
   }

   @Override
   protected String headerChip() {
      int c = this.conflicts();
      return c > 0 ? "Конфликтов: " + c : "Без конфликтов";
   }

   @Override
   protected int headerChipDot() {
      return this.conflicts() > 0 ? RED : GREEN;
   }

   @Override
   protected void goBack() {
      this.client.options.write();
      super.goBack();
   }

   private int conflicts() {
      int n = 0;
      for (KeyBinding k : this.client.options.allKeys) if (this.conflicting(k)) n++;
      return n;
   }

   private boolean conflicting(KeyBinding k) {
      if (k.isUnbound()) return false;
      for (KeyBinding o : this.client.options.allKeys) {
         if (o != k && !o.isUnbound() && sameKey(o, k)) return true;
      }
      return false;
   }

   private static boolean sameKey(KeyBinding a, KeyBinding b) {
      return a.getBoundKeyLocalizedText().getString().equals(b.getBoundKeyLocalizedText().getString());
   }

   private List<Object[]> rows() {
      String q = this.search.text.trim().toLowerCase(Locale.ROOT);
      Map<KeyBinding.Category, List<KeyBinding>> groups = new LinkedHashMap<>();
      KeyBinding[] sorted = this.client.options.allKeys.clone();
      java.util.Arrays.sort(sorted);
      for (KeyBinding k : sorted) {
         String name = Text.translatable(k.getId()).getString();
         if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
         groups.computeIfAbsent(k.getCategory(), c -> new ArrayList<>()).add(k);
      }
      List<Object[]> out = new ArrayList<>();
      for (Map.Entry<KeyBinding.Category, List<KeyBinding>> e : groups.entrySet()) {
         if (e.getValue().isEmpty()) continue;
         out.add(new Object[]{e.getKey().getLabel().getString(), null});
         for (KeyBinding k : e.getValue()) out.add(new Object[]{Text.translatable(k.getId()).getString(), k});
      }
      return out;
   }

   private void bind(InputUtil.Key key) {
      if (this.listening == null) return;
      this.listening.setBoundKey(key);
      KeyBinding.updateKeysByCode();
      this.client.options.write();
      this.listening = null;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (this.listening != null) {
         this.bind(input.key() == 256 ? InputUtil.UNKNOWN_KEY : InputUtil.fromKeyCode(input));
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.listening != null) {
         this.bind(InputUtil.Type.MOUSE.createFromCode(click.button()));
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   protected void renderColumn(float dt) {
      this.label("Поиск", COL_X, 300.0F);
      this.field(this.search, COL_X, 310.0F, COL_W, F_SEARCH, "Название действия", dt);
      TextCache.draw(TextCache.Face.MEDIUM, 11.0F, "Нажми на клавишу справа,", COL_X + 2.0F, 390.0F, TEXT_2, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 11.0F, "затем новую. Esc — убрать.", COL_X + 2.0F, 408.0F, TEXT_2, TextCache.Align.LEFT);
      this.button("reset", COL_X, 748.0F, COL_W, F_REFRESH, "Сбросить все", RED, TEXT_2, () -> {
         for (KeyBinding k : this.client.options.allKeys) k.setBoundKey(k.getDefaultKey());
         KeyBinding.updateKeysByCode();
         this.client.options.write();
      }, dt);
      this.primaryButton("done", COL_X, 800.0F, COL_W, F_CHECK, "Готово", this::goBack, dt);
   }

   @Override
   protected void renderList(float dt) {
      List<Object[]> rows = this.rows();
      if (rows.isEmpty()) {
         this.renderEmpty("Ничего не найдено", "Попробуй другое название");
         return;
      }
      float content = 8.0F;
      for (Object[] r : rows) content += r[1] == null ? HEAD_STEP : ROW_STEP;
      float view = LIST_BOTTOM - LIST_TOP;
      float maxScroll = Math.max(0.0F, content - view);
      this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));

      MenuGL.setClip(LIST_X - 4.0F, LIST_TOP, LIST_W + 8.0F, view, this.scroll > 1.0F ? 24.0F : 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
      float y = LIST_TOP + 4.0F - this.scroll;
      for (Object[] r : rows) {
         KeyBinding k = (KeyBinding) r[1];
         float step = k == null ? HEAD_STEP : ROW_STEP;
         if (y + step >= LIST_TOP && y <= LIST_BOTTOM) {
            if (k == null) {
               TextCache.draw(TextCache.Face.SEMIBOLD, 14.6F, (String) r[0], LIST_X + 4.0F, y + 30.0F, TEXT, TextCache.Align.LEFT);
            } else {
               this.row(k, (String) r[0], y, dt);
            }
         }
         y += step;
      }
      MenuGL.resetClip();
      this.scrollbar(this.scroll, maxScroll, content, this.overList());
   }

   private void row(KeyBinding k, String name, float y, float dt) {
      String id = k.getId();
      AppleMenuScreen.Hover hv = this.hover("k_" + id, LIST_X, y, LIST_W, ROW_H, dt, this.overList() && this.inside(LIST_X, y, LIST_W, ROW_H));
      MenuGL.rect(LIST_X, y, LIST_W, ROW_H, 14.0F).fill(AppleMenuScreen.withAlpha(-1, 0.72F + 0.28F * hv.p))
            .shadow(AppleMenuScreen.withAlpha(346010324, 0.6F + 0.4F * hv.p), 8.0F, 0.0F, 2.0F, 0.0F).draw();
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 12.6F, this.ellipsize(TextCache.Face.SEMIBOLD, 12.6F, name, LIST_W - 330.0F), LIST_X + 18.0F, y + ROW_H / 2.0F, TEXT, TextCache.Align.LEFT);

      boolean listen = k == this.listening;
      boolean conflict = this.conflicting(k);
      String keyText = listen ? "> нажми клавишу <" : k.isUnbound() ? "Не задано" : k.getBoundKeyLocalizedText().getString();
      float kw = 190.0F, kx = LIST_X + LIST_W - 18.0F - kw - (k.isDefault() ? 0.0F : 36.0F);
      float ky = y + ROW_H / 2.0F - 15.0F;
      int bg = listen ? -2300166 : conflict ? 0x22D04545 : -1052689;
      MenuGL.Shape pill = MenuGL.rect(kx, ky, kw, 30.0F, 10.0F).fill(bg);
      if (listen) pill.border(ACCENT, 1.5F);
      pill.draw();
      int fg = listen ? ACCENT : conflict ? RED : k.isUnbound() ? MUTED : TEXT;
      TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.6F, this.ellipsize(TextCache.Face.MEDIUM, 11.6F, keyText, kw - 16.0F), kx + kw / 2.0F, y + ROW_H / 2.0F, fg, TextCache.Align.CENTER);
      if (this.overList()) {
         this.hit(kx, ky, kw, 30.0F, () -> this.listening = k);
      }
      if (!k.isDefault()) {
         this.iconButton("r_" + id, LIST_X + LIST_W - 44.0F, y + ROW_H / 2.0F - 13.0F, F_REFRESH, true, 1.0F, -2300166, ACCENT, this.overList(), () -> {
            k.setBoundKey(k.getDefaultKey());
            KeyBinding.updateKeysByCode();
            this.client.options.write();
         }, dt);
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      this.scrollTarget -= (float) vertical * 64.0F;
      return true;
   }

   @Override
   protected boolean closeFieldOnEsc(MenuTextField field) {
      return true;
   }
}
