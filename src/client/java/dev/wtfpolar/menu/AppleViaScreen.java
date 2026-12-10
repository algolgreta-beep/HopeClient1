package dev.wtfpolar.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screen.Screen;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public final class AppleViaScreen extends AppleScreenBase {
   private static final float ROW_STEP = 54.0F, ROW_H = 46.0F, ROWS_TOP = 96.0F;

   private final List<ViaFabricHook.Version> versions = new ArrayList<>();
   private float scroll;
   private float scrollTarget;
   private boolean loaded;

   public AppleViaScreen(Screen parent) {
      super("ViaFabric", parent);
   }

   @Override
   protected void init() {
      if (!this.loaded) {
         this.loaded = true;
         this.versions.clear();
         this.versions.addAll(ViaFabricHook.versions());
      }
   }

   @Override
   protected void openVanilla() {
      Screen nativeScreen = ViaFabricHook.nativeScreen(this);
      this.client.setScreen(nativeScreen != null ? nativeScreen : this.parent);
   }

   @Override
   protected String headerTitle() {
      return "ViaFabric";
   }

   @Override
   protected String headerCount() {
      return String.valueOf(this.versions.size());
   }

   @Override
   protected String headerChip() {
      if (!ViaFabricHook.available()) return "not installed";
      return ViaFabricHook.clientSide() ? "client-side on" : "client-side off";
   }

   @Override
   protected int headerChipDot() {
      return ViaFabricHook.clientSide() ? GREEN : MUTED;
   }

   @Override
   protected void renderColumn(float dt) {
      float x = COL_X;
      float w = COL_W;
      boolean clientSide = ViaFabricHook.clientSide();
      boolean hide = ViaFabricHook.hideButton();
      this.label("Options", x, 300.0F);
      this.button("via-client", x, 312.0F, w, 0xf0c9, "Client-side: " + (clientSide ? "on" : "off"), clientSide ? GREEN : -10985354, TEXT, this::toggleClientSide, dt);
      this.button("via-hide", x, 364.0F, w, 0xf070, "Hide Via button: " + (hide ? "on" : "off"), hide ? ACCENT : -10985354, TEXT, this::toggleHide, dt);
      this.button("via-native", x, 416.0F, w, 0xf08e, "Native ViaFabric screen", -10985354, TEXT, this::openNative, dt);
   }

   @Override
   protected void renderList(float dt) {
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));
      float x = LIST_X;
      float w = LIST_W;
      TextCache.draw(TextCache.Face.SEMIBOLD, 15.0F, "Версия сервера", x, LIST_TOP + 26.0F, TEXT, TextCache.Align.LEFT);
      String live = ViaFabricHook.connection();
      String line = live != null ? "Сейчас в игре: " + live : "Сейчас в игре: не подключён";
      TextCache.draw(TextCache.Face.MEDIUM, 11.8F, line, x + w, LIST_TOP + 52.0F, live != null ? GREEN : MUTED, TextCache.Align.RIGHT);

      float top = LIST_TOP + ROWS_TOP;
      float height = LIST_BOTTOM - top;
      MenuGL.setClip(x, top, w, height, 0.0F, 0.0F);
      float y = top - this.scroll;
      for (ViaFabricHook.Version version : this.versions) {
         if (y + ROW_H >= top && y <= top + height) {
            this.row(version, x, y, w, dt);
         }
         y += ROW_STEP;
      }
      MenuGL.resetClip();

      float content = this.versions.size() * ROW_STEP;
      this.scrollbar(this.scroll, Math.max(0.0F, content - height), content, this.overList());
   }

   private void row(ViaFabricHook.Version version, float x, float y, float w, float dt) {
      boolean over = this.inside(x, y, w, ROW_H);
      AppleMenuScreen.Hover hover = this.hover("via-v" + version.id, x, y, w, ROW_H, dt, over);
      MenuGL.Shape shape = MenuGL.rect(x, y, w, ROW_H, 12.0F).fill(AppleMenuScreen.withAlpha(version.selected ? -1711276033 : -1987475483, over ? 1.0F : 0.92F));
      if (version.selected) shape.border(ACCENT, 1.5F);
      float radius = hover.radius(x, y, w, ROW_H);
      if (radius > 0.5F) shape.spot(hover.cx, hover.cy, radius, -2300166);
      shape.draw();
      int color = version.supported ? (version.selected ? ACCENT : TEXT) : -7170142;
      TextCache.drawMiddle(TextCache.Face.SEMIBOLD, 13.2F, version.name, x + 18.0F, y + ROW_H / 2.0F, color, TextCache.Align.LEFT);
      TextCache.drawMiddle(TextCache.Face.MEDIUM, 11.2F, String.valueOf(version.id), x + w - 18.0F, y + ROW_H / 2.0F, MUTED, TextCache.Align.RIGHT);
      this.hit(x, y, w, ROW_H, () -> this.select(version));
   }

   private void select(ViaFabricHook.Version version) {
      ViaFabricHook.setVersion(version.id);
      ViaFabricHook.setClientSide(true);
      ViaFabricHook.save();
      this.versions.clear();
      this.versions.addAll(ViaFabricHook.versions());
      int now = ViaFabricHook.currentVersion();
      if (now != version.id) {
         this.setStatus("ViaFabric не принял " + version.name + ": нужен ViaVersion новее");
      } else if (!version.supported) {
         this.setStatus("Выбрано " + version.name + ", но пути перевода с 1.21.11 нет");
      } else {
         this.setStatus("Выбрано: " + version.name + " (" + version.id + ")");
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      float height = LIST_BOTTOM - (LIST_TOP + ROWS_TOP);
      float max = Math.max(0.0F, this.versions.size() * ROW_STEP - height);
      this.scrollTarget = Math.max(0.0F, Math.min(max, this.scrollTarget - (float) vertical * ROW_STEP));
      return true;
   }

   private void toggleClientSide() {
      ViaFabricHook.setClientSide(!ViaFabricHook.clientSide());
      ViaFabricHook.save();
      this.setStatus(ViaFabricHook.clientSide() ? "Клиентская сторона включена" : "Клиентская сторона выключена");
   }

   private void toggleHide() {
      ViaFabricHook.setHideButton(!ViaFabricHook.hideButton());
      ViaFabricHook.save();
      this.setStatus(ViaFabricHook.hideButton() ? "Кнопка Via скрыта" : "Кнопка Via показана");
   }

   private void openNative() {
      Screen screen = ViaFabricHook.nativeScreen(this);
      if (screen != null) {
         this.client.setScreen(screen);
      } else {
         this.setStatus("ViaFabric не установлен");
      }
   }

   @Override
   protected void goBack() {
      ViaFabricHook.save();
      super.goBack();
   }

   @Override
   public void close() {
      this.goBack();
   }
}
