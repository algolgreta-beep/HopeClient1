package dev.wtfpolar.menu;

import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.ChatOptionsScreen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.screen.option.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OnlineOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.SkinOptionsScreen;
import net.minecraft.client.gui.screen.option.SoundOptionsScreen;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleOptionsScreen extends AppleScreenBase {
   public static boolean vanilla;

   private static final float CARD_H = 96.0F, CARD_GAP = 12.0F;

   private String dragging;
   private long resetArmedUntil;

   private void resetAll() {
      GameOptions o = this.client.options;
      try {
         o.accept(new GameOptions.Visitor() {
            public <T> void accept(String key, SimpleOption<T> option) {
               resetOption(option);
            }

            public int visitInt(String key, int current) {
               return current;
            }

            public boolean visitBoolean(String key, boolean current) {
               return current;
            }

            public String visitString(String key, String current) {
               return current;
            }

            public float visitFloat(String key, float current) {
               return current;
            }

            public <T> T visitObject(String key, T current, java.util.function.Function<String, T> decoder, java.util.function.Function<T, String> encoder) {
               return current;
            }
         });
      } catch (RuntimeException ignored) {
      }
      for (net.minecraft.client.option.KeyBinding k : o.allKeys) k.setBoundKey(k.getDefaultKey());
      net.minecraft.client.option.KeyBinding.updateKeysByCode();
      o.write();
      this.setStatus("Настройки сброшены по умолчанию");
   }

   @SuppressWarnings("unchecked")
   private static <T> void resetOption(SimpleOption<T> option) {
      try {
         option.setValue((T) option.defaultValue);
      } catch (RuntimeException ignored) {
      }
   }

   public AppleOptionsScreen(Screen parent) {
      super("Настройки", parent);
   }

   @Override
   protected void openVanilla() {
      vanilla = true;
      this.client.setScreen(new OptionsScreen(this.parent, this.client.options));
   }

   @Override
   protected String headerTitle() {
      return "Настройки";
   }

   @Override
   protected String headerCount() {
      return "";
   }

   @Override
   protected String headerChip() {
      return this.client.world != null ? "В игре" : "Главное меню";
   }

   @Override
   protected int headerChipDot() {
      return this.client.world != null ? GREEN : ACCENT;
   }

   @Override
   public void close() {
      this.client.options.write();
      this.client.setScreen(this.parent);
   }

   @Override
   protected void goBack() {
      this.close();
   }


   @Override
   protected void renderColumn(float dt) {
      GameOptions o = this.client.options;
      boolean down = GLFW.glfwGetMouseButton(this.client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
      if (!down) this.dragging = null;

      float y = 292.0F;
      this.label("Быстрые настройки", COL_X, y);
      y += 22.0F;

      y = this.intSlider("fov", "Поле зрения", o.getFov(), 30, 110, v -> v == 70 ? "Нормальное" : v == 110 ? "Quake Pro" : String.valueOf(v), y, down, dt);
      y = this.doubleSlider("gamma", "Яркость", o.getGamma(), 0.0, 1.0, v -> v <= 0.0 ? "Мрачная" : v >= 1.0 ? "Ярко" : Math.round(v * 100) + "%", y, down, dt);
      y = this.intSlider("render", "Дальность прорисовки", o.getViewDistance(), 2, 32, v -> v + " чанков", y, down, dt);
      y = this.doubleSlider("sens", "Чувствительность", o.getMouseSensitivity(), 0.0, 1.0, v -> Math.round(v * 200) + "%", y, down, dt);
      y = this.intSlider("fps", "Макс. FPS", o.getMaxFps(), 10, 260, v -> v >= 260 ? "Без ограничений" : String.valueOf(v), y, down, dt);

      boolean armed = System.currentTimeMillis() < this.resetArmedUntil;
      this.button("reset", COL_X, 748.0F, COL_W, F_RECYCLE, armed ? "Точно сбросить? Нажми ещё раз" : "Сбросить всё по умолчанию",
            RED, armed ? RED : TEXT_2, () -> {
               if (System.currentTimeMillis() < this.resetArmedUntil) {
                  this.resetArmedUntil = 0L;
                  this.resetAll();
               } else {
                  this.resetArmedUntil = System.currentTimeMillis() + 3000L;
               }
            }, dt);
      this.button("vanilla", COL_X, 800.0F, COL_W, F_LINK, "Обычные настройки", MUTED, TEXT_2, this::openVanilla, dt);
   }

   private float intSlider(String id, String name, SimpleOption<Integer> opt, int min, int max,
                           java.util.function.IntFunction<String> fmt, float y, boolean down, float dt) {
      int value = opt.getValue();
      float t = (value - min) / (float) (max - min);
      float nt = this.slider(id, name, fmt.apply(value), t, y, down, dt);
      if (nt >= 0.0F) {
         int nv = Math.round(min + nt * (max - min));
         if (nv != value) setSafe(opt, nv);
      }
      return y + 78.0F;
   }

   private float doubleSlider(String id, String name, SimpleOption<Double> opt, double min, double max,
                              java.util.function.DoubleFunction<String> fmt, float y, boolean down, float dt) {
      double value = opt.getValue();
      float t = (float) ((value - min) / (max - min));
      float nt = this.slider(id, name, fmt.apply(value), t, y, down, dt);
      if (nt >= 0.0F) {
         double nv = Math.round((min + nt * (max - min)) * 100.0) / 100.0;
         if (Math.abs(nv - value) > 1.0E-4) setSafe(opt, nv);
      }
      return y + 78.0F;
   }

   private static <T> void setSafe(SimpleOption<T> opt, T v) {
      try {
         opt.setValue(v);
      } catch (RuntimeException ignored) {
      }
   }

   private float slider(String id, String name, String valueText, float t, float y, boolean down, float dt) {
      float x = COL_X, w = COL_W, h = 66.0F;
      t = Math.max(0.0F, Math.min(1.0F, t));
      AppleMenuScreen.Hover hv = this.hover("s_" + id, x, y, w, h, dt);
      MenuGL.rect(x, y, w, h, 14.0F).fill(AppleMenuScreen.withAlpha(-1, 0.7F + 0.3F * hv.p))
            .shadow(AppleMenuScreen.withAlpha(346010324, 0.6F + 0.4F * hv.p), 8.0F, 0.0F, 2.0F, 0.0F).draw();
      TextCache.draw(TextCache.Face.SEMIBOLD, 12.4F, name, x + 16.0F, y + 25.0F, TEXT, TextCache.Align.LEFT);
      TextCache.draw(TextCache.Face.MEDIUM, 11.4F, valueText, x + w - 16.0F, y + 25.0F, ACCENT, TextCache.Align.RIGHT);

      float tx = x + 16.0F, tw = w - 32.0F, ty = y + 44.0F;
      MenuGL.rect(tx, ty - 3.0F, tw, 6.0F, 3.0F).fill(LINE).draw();
      MenuGL.rect(tx, ty - 3.0F, Math.max(6.0F, tw * t), 6.0F, 3.0F).fill(ACCENT).draw();
      float knob = 14.0F + 2.0F * hv.p;
      MenuGL.rect(tx + tw * t - knob / 2.0F, ty - knob / 2.0F, knob, knob, knob / 2.0F).fill(-1)
            .border(ACCENT, 2.0F).shadow(581088470, 6.0F, 0.0F, 2.0F, 0.0F).draw();

      if (down && this.dragging == null && this.inside(x, y, w, h)) this.dragging = id;
      if (id.equals(this.dragging)) {
         return Math.max(0.0F, Math.min(1.0F, (this.mx - tx) / tw));
      }
      return -1.0F;
   }


   private record Card(String title, String sub, int icon, Supplier<Screen> screen) {
   }

   private List<Card> cards() {
      GameOptions o = this.client.options;
      List<Card> list = new java.util.ArrayList<>(List.of(
            new Card("Внешний вид", "Скин и рука", 0xf007, () -> new SkinOptionsScreen(this, o)),
            new Card("Музыка и звуки", "Громкость, устройство", 0xf001, () -> new SoundOptionsScreen(this, o)),
            new Card("Графика", sodiumAvailable() ? "Sodium: качество и чанки" : "Качество, частицы, V-Sync", 0xf108, this::openGraphics),
            new Card("Управление", "Клавиши и мышь", 0xf11c, () -> new ControlsOptionsScreen(this, o)),
            new Card("Язык", currentLanguage(), 0xf0ac, () -> new LanguageOptionsScreen(this, o, this.client.getLanguageManager())),
            new Card("Чат", "Видимость, размер, фильтр", 0xf086, () -> new ChatOptionsScreen(this, o)),
            new Card("Наборы ресурсов", o.resourcePacks.size() + " включено", 0xf07b, () -> new AppleResourcePacksScreen(this)),
            new Card("Спец. возможности", "Субтитры, контраст", 0xf29a, () -> new AccessibilityOptionsScreen(this, o)),
            new Card("Онлайн", "Сервера и приватность", 0xf1eb, () -> new OnlineOptionsScreen(this, o)),
            new Card("Титры и атрибуции", "Авторы игры", 0xf05a, () -> new CreditsAndAttributionScreen(this))));
      return list;
   }

   private static Boolean sodiumPresent;

   private static boolean sodiumAvailable() {
      if (sodiumPresent == null) {
         sodiumPresent = ModClasses.find("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen") != null;
      }
      return sodiumPresent;
   }


   private Screen openGraphics() {
      return new AppleGraphicsScreen(this, this.client);
   }


   private String currentLanguage() {
      try {
         String code = this.client.getLanguageManager().getLanguage();
         return code == null ? "Язык игры" : code.toLowerCase(Locale.ROOT);
      } catch (RuntimeException e) {
         return "Язык игры";
      }
   }

   private Screen packScreen() {
      return new PackScreen(this.client.getResourcePackManager(), this::applyPacks,
            this.client.getResourcePackDir(), Text.translatable("resourcePack.title"));
   }

   private void applyPacks(ResourcePackManager manager) {
      GameOptions o = this.client.options;
      List<String> before = ImmutableList.copyOf(o.resourcePacks);
      o.resourcePacks.clear();
      o.incompatibleResourcePacks.clear();
      for (ResourcePackProfile p : manager.getEnabledProfiles()) {
         if (p.isPinned()) continue;
         o.resourcePacks.add(p.getId());
         if (!p.getCompatibility().isCompatible()) o.incompatibleResourcePacks.add(p.getId());
      }
      o.write();
      if (!before.equals(o.resourcePacks)) this.client.reloadResources();
   }

   @Override
   protected void renderList(float dt) {
      List<Card> cards = this.cards();
      float colW = (LIST_W - CARD_GAP) / 2.0F;
      for (int i = 0; i < cards.size(); i++) {
         Card c = cards.get(i);
         float x = LIST_X + (i % 2) * (colW + CARD_GAP);
         float y = LIST_TOP + 8.0F + (i / 2) * (CARD_H + CARD_GAP);
         AppleMenuScreen.Hover hv = this.hover("c" + i, x, y, colW, CARD_H, dt);
         MenuGL.Shape s = MenuGL.rect(x, y, colW, CARD_H, 16.0F)
               .fill(AppleMenuScreen.withAlpha(-1, 0.72F + 0.28F * hv.p))
               .shadow(AppleMenuScreen.withAlpha(581088470, 0.5F + 0.5F * hv.p), 12.0F, 0.0F, 4.0F, -2.0F);
         float r = hv.radius(x, y, colW, CARD_H);
         if (r > 0.5F) s.spot(hv.cx, hv.cy, r, -2300166);
         s.draw();

         float ix = x + 22.0F, iy = y + CARD_H / 2.0F;
         MenuGL.rect(ix, iy - 24.0F, 48.0F, 48.0F, 14.0F)
               .fill(AppleMenuScreen.blend(-1052689, -2300166, hv.p)).draw();
         TextCache.icon(TextCache.Face.FA, c.icon(), 17.0F, ix + 24.0F, iy, AppleMenuScreen.blend(-10853776, ACCENT, hv.p));

         TextCache.draw(TextCache.Face.SEMIBOLD, 15.0F, c.title(), ix + 66.0F, iy - 2.0F, TEXT, TextCache.Align.LEFT);
         TextCache.draw(TextCache.Face.MEDIUM, 11.4F, this.ellipsize(TextCache.Face.MEDIUM, 11.4F, c.sub(), colW - 140.0F),
               ix + 66.0F, iy + 18.0F, TEXT_2, TextCache.Align.LEFT);
         TextCache.icon(TextCache.Face.FA, 0xf054, 11.0F, x + colW - 26.0F, iy, AppleMenuScreen.withAlpha(MUTED, 0.5F + 0.5F * hv.p));

         Supplier<Screen> target = c.screen();
         this.hit(x, y, colW, CARD_H, () -> this.client.setScreen(target.get()));
      }
   }
}
