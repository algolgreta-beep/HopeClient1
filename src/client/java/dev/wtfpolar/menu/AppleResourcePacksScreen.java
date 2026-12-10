package dev.wtfpolar.menu;

import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.util.Util;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleResourcePacksScreen extends AppleScreenBase {
   private static final float ROW_STEP = 68.0F, ROW_H = 60.0F, HEAD_STEP = 44.0F;

   private final MenuTextField search = this.textField(32, c -> c >= ' ' && c != 127);
   private final List<String> enabled = new ArrayList<>();
   private List<String> initial = List.of();
   private float scroll, scrollTarget;

   public AppleResourcePacksScreen(Screen parent) {
      super("Наборы ресурсов", parent);
   }

   @Override
   protected void init() {
      if (this.initial.isEmpty() && this.enabled.isEmpty()) {
         ResourcePackManager m = this.client.getResourcePackManager();
         m.scanPacks();
         this.enabled.addAll(m.getEnabledIds());
         this.initial = ImmutableList.copyOf(this.enabled);
      }
   }

   @Override
   protected void openVanilla() {
      AppleOptionsScreen.vanilla = true;
      this.client.setScreen(new net.minecraft.client.gui.screen.pack.PackScreen(this.client.getResourcePackManager(),
            m -> this.apply(), this.client.getResourcePackDir(), net.minecraft.text.Text.translatable("resourcePack.title")));
   }

   @Override
   protected String headerTitle() {
      return "Наборы ресурсов";
   }

   @Override
   protected String headerCount() {
      return String.valueOf(this.userEnabled().size());
   }

   @Override
   protected String headerChip() {
      return this.enabled.equals(this.initial) ? null : "Есть изменения";
   }

   @Override
   protected int headerChipDot() {
      return YELLOW;
   }

   private List<String> userEnabled() {
      List<String> out = new ArrayList<>();
      ResourcePackManager m = this.client.getResourcePackManager();
      for (String id : this.enabled) {
         ResourcePackProfile p = m.getProfile(id);
         if (p != null && !p.isPinned() && !p.isRequired()) out.add(id);
      }
      return out;
   }

   private boolean matches(ResourcePackProfile p) {
      String q = this.search.text.trim().toLowerCase(Locale.ROOT);
      return q.isEmpty() || p.getDisplayName().getString().toLowerCase(Locale.ROOT).contains(q);
   }

   private void apply() {
      if (!this.enabled.equals(this.initial)) {
         ResourcePackManager m = this.client.getResourcePackManager();
         m.setEnabledProfiles(this.enabled);
         GameOptions o = this.client.options;
         o.resourcePacks.clear();
         o.incompatibleResourcePacks.clear();
         for (ResourcePackProfile p : m.getEnabledProfiles()) {
            if (p.isPinned()) continue;
            o.resourcePacks.add(p.getId());
            if (!p.getCompatibility().isCompatible()) o.incompatibleResourcePacks.add(p.getId());
         }
         o.write();
         this.initial = ImmutableList.copyOf(this.enabled);
         this.client.reloadResources();
      }
      this.goBack();
   }

   @Override
   protected void renderColumn(float dt) {
      this.label("Поиск", COL_X, 300.0F);
      this.field(this.search, COL_X, 310.0F, COL_W, F_SEARCH, "Название набора", dt);
      TextCache.draw(TextCache.Face.MEDIUM, 11.0F, "Клик — включить / выключить,", COL_X + 2.0F, 390.0F, TEXT_2, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 11.0F, "стрелки — порядок (верхний главнее)", COL_X + 2.0F, 408.0F, TEXT_2, TextCache.Align.LEFT);
      this.button("folder", COL_X, 696.0F, COL_W, F_LINK, "Открыть папку", MUTED, TEXT_2,
            () -> Util.getOperatingSystem().open(this.client.getResourcePackDir()), dt);
      this.button("cancel", COL_X, 748.0F, COL_W, F_BACK, "Отмена", MUTED, TEXT_2, this::goBack, dt);
      boolean changed = !this.enabled.equals(this.initial);
      this.primaryButton("done", COL_X, 800.0F, COL_W, F_CHECK, changed ? "Применить" : "Готово", this::apply, dt);
   }

   @Override
   protected void renderList(float dt) {
      ResourcePackManager m = this.client.getResourcePackManager();
      List<Object> rows = new ArrayList<>();
      rows.add("Включены");
      int enabledCount = 0;
      for (int i = this.enabled.size() - 1; i >= 0; i--) {
         ResourcePackProfile p = m.getProfile(this.enabled.get(i));
         if (p != null && this.matches(p)) {
            rows.add(p);
            enabledCount++;
         }
      }
      if (enabledCount == 0) rows.add("—");
      rows.add("Доступны");
      int available = 0;
      for (ResourcePackProfile p : m.getProfiles()) {
         if (!this.enabled.contains(p.getId()) && this.matches(p)) {
            rows.add(p);
            available++;
         }
      }
      if (available == 0) rows.add("—");

      float content = 8.0F;
      for (Object r : rows) content += r instanceof String ? HEAD_STEP : ROW_STEP;
      float view = LIST_BOTTOM - LIST_TOP;
      float maxScroll = Math.max(0.0F, content - view);
      this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));

      MenuGL.setClip(LIST_X - 4.0F, LIST_TOP, LIST_W + 8.0F, view, this.scroll > 1.0F ? 24.0F : 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
      float y = LIST_TOP + 4.0F - this.scroll;
      for (Object r : rows) {
         float step = r instanceof String ? HEAD_STEP : ROW_STEP;
         if (y + step >= LIST_TOP && y <= LIST_BOTTOM) {
            if (r instanceof String s) {
               boolean empty = s.equals("—");
               TextCache.draw(empty ? TextCache.Face.MEDIUM : TextCache.Face.SEMIBOLD, empty ? 11.4F : 14.6F,
                     empty ? "Пусто" : s, LIST_X + 4.0F, y + 28.0F, empty ? MUTED : TEXT, TextCache.Align.LEFT);
            } else {
               this.row((ResourcePackProfile) r, y, dt);
            }
         }
         y += step;
      }
      MenuGL.resetClip();
      this.scrollbar(this.scroll, maxScroll, content, this.overList());
   }

   private void row(ResourcePackProfile p, float y, float dt) {
      String id = p.getId();
      boolean on = this.enabled.contains(id);
      boolean locked = p.isPinned() || p.isRequired();
      boolean visible = this.overList();
      AppleMenuScreen.Hover hv = this.hover("p_" + id, LIST_X, y, LIST_W, ROW_H, dt, visible && this.inside(LIST_X, y, LIST_W, ROW_H));
      MenuGL.Shape s = MenuGL.rect(LIST_X, y, LIST_W, ROW_H, 14.0F).fill(AppleMenuScreen.withAlpha(-1, 0.72F + 0.28F * hv.p))
            .shadow(AppleMenuScreen.withAlpha(346010324, 0.6F + 0.4F * hv.p), 8.0F, 0.0F, 2.0F, 0.0F);
      if (on) s.border(AppleMenuScreen.withAlpha(-8673556, 0.8F), 1.5F);
      s.draw();

      String name = p.getDisplayName().getString();
      MenuGL.rect(LIST_X + 14.0F, y + 10.0F, 40.0F, 40.0F, 10.0F).fill(on ? -2300166 : -1052689).draw();
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 16.0F, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT),
            LIST_X + 34.0F, y + 30.0F, on ? ACCENT : MUTED, TextCache.Align.CENTER);

      float textW = LIST_W - 260.0F;
      TextCache.draw(TextCache.Face.SEMIBOLD, 13.0F, this.ellipsize(TextCache.Face.SEMIBOLD, 13.0F, name, textW), LIST_X + 68.0F, y + 26.0F, TEXT, TextCache.Align.LEFT);
      String desc = p.getDescription().getString().replace('\n', ' ');
      TextCache.draw(TextCache.Face.MEDIUM, 10.8F, this.ellipsize(TextCache.Face.MEDIUM, 10.8F, desc, textW), LIST_X + 68.0F, y + 45.0F, TEXT_2, TextCache.Align.LEFT);

      float rx = LIST_X + LIST_W - 16.0F;
      if (!p.getCompatibility().isCompatible()) {
         rx -= this.chip("Другая версия", rx - 104.0F, y + ROW_H / 2.0F, ORANGE, 0x22E8A33A) + 8.0F;
         rx = Math.min(rx, LIST_X + LIST_W - 128.0F);
      }
      if (locked) {
         TextCache.icon(TextCache.Face.FA, F_LOCK, 12.0F, rx - 13.0F, y + ROW_H / 2.0F, MUTED);
      } else if (on) {
         int idx = this.enabled.indexOf(id);
         boolean canUp = idx < this.enabled.size() - 1 && !this.isLocked(this.enabled.get(idx + 1));
         boolean canDown = idx > 0 && !this.isLocked(this.enabled.get(idx - 1));
         this.iconButton("u_" + id, rx - 26.0F, y + ROW_H / 2.0F - 13.0F, F_UP, canUp, 1.0F, -2300166, ACCENT, visible, () -> this.swap(idx, idx + 1), dt);
         this.iconButton("d_" + id, rx - 56.0F, y + ROW_H / 2.0F - 13.0F, F_DOWN, canDown, 1.0F, -2300166, ACCENT, visible, () -> this.swap(idx, idx - 1), dt);
      }
      if (!locked && visible) {
         float clickW = on ? LIST_W - 80.0F : LIST_W;
         this.hit(LIST_X, y, clickW, ROW_H, () -> {
            if (this.enabled.contains(id)) this.enabled.remove(id);
            else this.enabled.add(id);
         });
      }
   }

   private boolean isLocked(String id) {
      ResourcePackProfile p = this.client.getResourcePackManager().getProfile(id);
      return p == null || p.isPinned() || p.isRequired();
   }

   private void swap(int a, int b) {
      if (a < 0 || b < 0 || a >= this.enabled.size() || b >= this.enabled.size()) return;
      String t = this.enabled.get(a);
      this.enabled.set(a, this.enabled.get(b));
      this.enabled.set(b, t);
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
