package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.module.Module;
import dev.wtfpolar.overlay.module.ModuleManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class KeybindsHud {
   private static final String[] texts = new String[]{"A", "B", "C", "D", "E"};
   private static final KeybindsHud.KeybindsEntry keybindsEntry = new KeybindsHud.KeybindsEntry(null, "Example Module");
   private static final Map<Module, KeybindsHud.KeybindsEntry> keybindsEntryByKey = new IdentityHashMap<>();
   private static final List<KeybindsHud.KeybindsEntry> keybindsEntrys = new ArrayList<>();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static final Animation animation4 = new Animation();
   private static final Animation animation5 = new Animation();
   private static float floatValue2;
   private static float max2;

   private KeybindsHud() {
   }

   public static float renderList(float value, float value2) {
      collect();
      float value3 = HudStyle.titleWidth("Hotkeys");
      float value4 = 0.0F;
      float value5 = 0.0F;
      float value6 = 13.0F;

      for (KeybindsHud.KeybindsEntry keybindsEntry2 : keybindsEntrys) {
         value4 = Math.max(value4, HudStyle.contentWidth(10.0F, keyWidth(keybindsEntry2)));
         value5 = Math.max(value5, HudStyle.paddedWidth(nameWidth(keybindsEntry2)));
         value6 += 14.0F * keybindsEntry2.visibilityAnimation.floatValue();
      }

      float value7 = value4 + (value4 > 0.0F && value5 > 0.0F ? 2.0F : 0.0F) + value5;
      float keybindsEntry2 = Math.max(value3, Math.max(value7, 1.0F));
      boolean empty = !keybindsEntrys.isEmpty() || HudRenderContext.isVisible();
      animation2.update();
      animation2.animateTo(empty ? 1.0 : 0.0, 0.4, Easings.EASE_OUT_QUART);
      animation3.update();
      if (!keybindsEntrys.isEmpty()) {
         animation3.animateTo(Math.max(keybindsEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation4.update();
      if (!keybindsEntrys.isEmpty()) {
         animation4.animateTo(Math.max(keybindsEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation5.update();
      if (!keybindsEntrys.isEmpty()) {
         animation5.animateTo(Math.max(value4, 0.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      floatValue2 = animation3.floatValue();
      max2 = Math.max(value6, 1.0F);
      float value8 = animation2.floatValue();
      if (value8 <= 0.001F) {
         return 0.0F;
      }

      float[] floatArray = HudManager.getPosition("keybinds", value, value2 - max2);
      float value9 = floatArray[0];
      float value10 = floatArray[1];
      HudManager.register("keybinds", value9, value10, floatValue2, max2);
      HudRenderContext.pushTranslate(value9 + floatValue2 / 2.0F, value10 + max2 / 2.0F, value8);
      HudStyle.drawHeader(value9, value10, Math.max(animation4.floatValue(), 1.0F), value8, HudIcons.KEYBINDS, "Hotkeys");
      float value11 = value10 + 15.0F;

      for (KeybindsHud.KeybindsEntry keybindsEntry3 : keybindsEntrys) {
         renderEntry(value9, value11, value8, keybindsEntry3);
         value11 += 13.0F * keybindsEntry3.visibilityAnimation.floatValue();
      }

      HudRenderContext.popMatrix2();
      return max2 * value8;
   }

   static {
      animation3.resetTo(1.0);
   }

   private static long collectedAt;

   private static void collect() {
      long now = System.nanoTime();
      if (now - collectedAt < 50_000_000L) return;
      collectedAt = now;
      keybindsEntrys.clear();

      for (Module currentModule : ModuleManager.getModules()) {
         if (currentModule.name != null && currentModule.name.replace(" ", "").equalsIgnoreCase("ClickGui")) {
            continue;
         }
         boolean hasKeybind3 = currentModule.hasKeybind() && currentModule.isEnabled();
         KeybindsHud.KeybindsEntry keybindsEntry3 = keybindsEntryByKey.get(currentModule);
         if (keybindsEntry3 == null) {
            if (!hasKeybind3) {
               continue;
            }

            keybindsEntry3 = new KeybindsHud.KeybindsEntry(currentModule, currentModule.name);
            keybindsEntryByKey.put(currentModule, keybindsEntry3);
         }

         keybindsEntry3.hasKeybind2 = currentModule.hasKeybind() ? currentModule.getKeyName() : keybindsEntry3.hasKeybind2;
         keybindsEntry3.visible = hasKeybind3;
         if (hasKeybind3 || keybindsEntry3.visibilityAnimation.floatValue() > 0.001) {
            keybindsEntrys.add(keybindsEntry3);
         }
      }

      keybindsEntryByKey.entrySet()
         .removeIf(
            it -> !it.getValue().visible
               && it.getValue().visibilityAnimation.floatValue() <= 0.001
               && it.getValue().visibilityAnimation.isFinished()
         );
      keybindsEntry.visible = keybindsEntrys.isEmpty() && HudRenderContext.isVisible();
      if (keybindsEntry.visible) {
         keybindsEntry.hasKeybind2 = texts[HudRenderContext.getCount() % texts.length];
      }

      if (keybindsEntry.visible || keybindsEntry.visibilityAnimation.floatValue() > 0.001) {
         keybindsEntrys.add(keybindsEntry);
      }

      keybindsEntrys.sort(Comparator.<KeybindsHud.KeybindsEntry>comparingDouble(it -> nameWidth(it)).reversed());

      for (KeybindsHud.KeybindsEntry keybindsEntry2 : keybindsEntrys) {
         keybindsEntry2.visibilityAnimation.update();
         keybindsEntry2.visibilityAnimation.animateTo(keybindsEntry2.visible ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
         boolean hasKeybind3 = keybindsEntry2.module == null || keybindsEntry2.module.isEnabled();
         keybindsEntry2.animation.update();
         if (keybindsEntry2.flag) {
            keybindsEntry2.animation.animateTo(hasKeybind3 ? 1.0 : 0.0, 0.4, Easings.EASE_OUT_QUART);
         } else {
            keybindsEntry2.flag = true;
            keybindsEntry2.animation.resetTo(hasKeybind3 ? 1.0 : 0.0);
         }
      }
   }

   private static float keyWidth(KeybindsHud.KeybindsEntry keybindsEntry2) {
      return FontText.textWidth(FontFace.SEMI_BOLD, keybindsEntry2.hasKeybind2, 6.0F);
   }

   private static void renderEntry(float value, float value2, float value3, KeybindsHud.KeybindsEntry keybindsEntry2) {
      float alpha = keybindsEntry2.visibilityAnimation.floatValue() * value3;
      if (alpha <= 0.001F) {
         return;
      }
      float x = value - HudStyle.slideOffset(alpha);
      float w = Math.max(animation4.floatValue(), 1.0F);
      HudStyle.drawRow(x, value2, w, alpha, keybindsEntry2.animation.floatValue());
      FontText.drawText(FontFace.SEMI_BOLD, keybindsEntry2.text, x + 6.0F, HudStyle.rowHeight(value2), 6.0F,
              UiTheme.withAlpha(HudStyle.textColor(1.0F), alpha));
      HudStyle.drawBadge(x + w - 2.0F, value2, keybindsEntry2.hasKeybind2, alpha);
   }

   private static float nameWidth(KeybindsHud.KeybindsEntry keybindsEntry2) {
      return FontText.textWidth(FontFace.SEMI_BOLD, keybindsEntry2.text, 6.0F);
   }

   private static final class KeybindsEntry extends DraggableHudElement {
      final Module module;
      final String text;
      String hasKeybind2 = "";
      final Animation animation = new Animation();
      boolean flag;

      KeybindsEntry(Module initialModule, String text2) {
         this.module = initialModule;
         this.text = text2;
      }
   }
}
