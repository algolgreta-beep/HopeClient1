package dev.wtfpolar.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.LanguageDefinition;
import net.minecraft.client.resource.language.LanguageManager;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleLanguageScreen extends AppleScreenBase {
   private static final float ROW_STEP = 60.0F, ROW_H = 52.0F;

   private final MenuTextField search = this.textField(32, c -> c >= ' ' && c != 127);
   private String selected;
   private float scroll, scrollTarget;

   public AppleLanguageScreen(Screen parent) {
      super("Язык", parent);
   }

   @Override
   protected void init() {
      if (this.selected == null) this.selected = this.client.getLanguageManager().getLanguage();
   }

   @Override
   protected void openVanilla() {
      AppleOptionsScreen.vanilla = true;
      this.client.setScreen(new net.minecraft.client.gui.screen.option.LanguageOptionsScreen(this.parent, this.client.options, this.client.getLanguageManager()));
   }

   @Override
   protected String headerTitle() {
      return "Язык";
   }

   @Override
   protected String headerCount() {
      return String.valueOf(this.client.getLanguageManager().getAllLanguages().size());
   }

   @Override
   protected String headerChip() {
      LanguageDefinition def = this.client.getLanguageManager().getLanguage(this.client.getLanguageManager().getLanguage());
      return def == null ? null : def.getDisplayText().getString();
   }

   @Override
   protected int headerChipDot() {
      return GREEN;
   }

   private List<Map.Entry<String, LanguageDefinition>> filtered() {
      String q = this.search.text.trim().toLowerCase(Locale.ROOT);
      List<Map.Entry<String, LanguageDefinition>> out = new ArrayList<>();
      for (Map.Entry<String, LanguageDefinition> e : this.client.getLanguageManager().getAllLanguages().entrySet()) {
         String text = e.getValue().getDisplayText().getString().toLowerCase(Locale.ROOT);
         if (q.isEmpty() || text.contains(q) || e.getKey().contains(q)) out.add(e);
      }
      return out;
   }

   private void apply() {
      LanguageManager lm = this.client.getLanguageManager();
      if (this.selected != null && !this.selected.equals(lm.getLanguage())) {
         lm.setLanguage(this.selected);
         this.client.options.language = this.selected;
         this.client.options.write();
         this.client.reloadResources();
      }
      this.goBack();
   }

   @Override
   protected void renderColumn(float dt) {
      this.label("Поиск", COL_X, 300.0F);
      this.field(this.search, COL_X, 310.0F, COL_W, F_SEARCH, "Название языка", dt);
      TextCache.draw(TextCache.Face.MEDIUM, 11.0F, "Перевод от сообщества может", COL_X + 2.0F, 390.0F, TEXT_2, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 11.0F, "быть неполным или неточным", COL_X + 2.0F, 408.0F, TEXT_2, TextCache.Align.LEFT);
      boolean changed = this.selected != null && !this.selected.equals(this.client.getLanguageManager().getLanguage());
      this.button("cancel", COL_X, 748.0F, COL_W, F_BACK, "Отмена", MUTED, TEXT_2, this::goBack, dt);
      this.primaryButton("apply", COL_X, 800.0F, COL_W, F_CHECK, changed ? "Применить" : "Готово", this::apply, dt);
   }

   @Override
   protected void renderList(float dt) {
      List<Map.Entry<String, LanguageDefinition>> list = this.filtered();
      if (list.isEmpty()) {
         this.renderEmpty("Ничего не найдено", "Попробуй другое название");
         return;
      }
      float view = LIST_BOTTOM - LIST_TOP;
      float content = list.size() * ROW_STEP + 8.0F;
      float maxScroll = Math.max(0.0F, content - view);
      this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));
      String current = this.client.getLanguageManager().getLanguage();

      MenuGL.setClip(LIST_X - 4.0F, LIST_TOP, LIST_W + 8.0F, view, this.scroll > 1.0F ? 24.0F : 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
      for (int i = 0; i < list.size(); i++) {
         float y = LIST_TOP + 4.0F + i * ROW_STEP - this.scroll;
         if (y + ROW_H < LIST_TOP || y > LIST_BOTTOM) continue;
         String code = list.get(i).getKey();
         LanguageDefinition def = list.get(i).getValue();
         boolean sel = code.equals(this.selected);
         AppleMenuScreen.Hover hv = this.hover("l_" + code, LIST_X, y, LIST_W, ROW_H, dt, this.overList() && this.inside(LIST_X, y, LIST_W, ROW_H));
         this.rowBackground(LIST_X, y, LIST_W, ROW_H, hv, sel);
         TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.4F, def.getDisplayText().getString(), LIST_X + 20.0F, y + ROW_H / 2.0F, TEXT, TextCache.Align.LEFT);
         if (code.equals(current)) {
            this.chip("Сейчас", LIST_X + LIST_W - 86.0F, y + ROW_H / 2.0F, GREEN, 0x2244C27A);
         }
         if (sel) {
            TextCache.icon(TextCache.Face.FA, F_CHECK, 13.0F, LIST_X + LIST_W - 104.0F, y + ROW_H / 2.0F, ACCENT);
         }
         TextCache.drawMiddle(TextCache.Face.MEDIUM, 10.8F, code, LIST_X + LIST_W - 124.0F, y + ROW_H / 2.0F, MUTED, TextCache.Align.RIGHT);
         if (this.overList()) {
            this.hit(LIST_X, y, LIST_W, ROW_H, () -> {
               if (this.doubleClick && code.equals(this.selected)) this.apply();
               else this.selected = code;
            });
         }
      }
      MenuGL.resetClip();
      this.scrollbar(this.scroll, maxScroll, content, this.overList());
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
