package dev.wtfpolar.overlay.ui;

import dev.wtfpolar.overlay.render.FontText;

import dev.wtfpolar.overlay.event.EventBus;
import dev.wtfpolar.overlay.event.EventListener;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.event.HudRenderEvent;
import dev.wtfpolar.overlay.module.ModuleCategory;
import dev.wtfpolar.overlay.render.Render2D;

public final class UiWarmup {
   private static final UiWarmup uiWarmup = new UiWarmup();
   private static volatile int volatileint = 5;
   private static volatile boolean volatileboolean;
   private final EventListener<HudRenderEvent> eventListener = hudRenderEvent -> {
      if (volatileint > 0) {
         volatileint--;
         if (!volatileboolean) {
            warmupFonts();
         }

         try {
            this.warmupShapes();
         } catch (Throwable throwable) {
         }

         try {
            this.warmupIcons();
         } catch (Throwable throwable2) {
         }

         if (volatileint <= 0) {
            EventBus.getInstance().unsubscribe(uiWarmup);
         }
      }
   };

   public static void warmupFonts() {
      String text = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789 .,:;!?-_()[]{}<>/\\|@#$%^&*+=\"'`~АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя";

      for (FontFace fontFace : FontFace.values()) {
         try {
            FontText.textWidth(
               fontFace,
               fontFace == FontFace.ICONS ? "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789αβγδεζηθικλμνξ" : text,
               8.0F
            );
         } catch (Throwable throwable) {
         }
      }

      volatileboolean = true;
   }

   private void warmupShapes() {
      Render2D.drawRect2(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 33554431);
      Render2D.drawRectUniform(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 33554431, 33554431, 33554431, 33554431);
      Render2D.drawOutline2(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 0.5F, 33554431);
      Render2D.drawOutline360Spans(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 0.5F, 33554431);
      Render2D.drawCircle3(-4000.0F, 1.0F, 1.0F, 33554431);
      Render2D.drawCircle(-4000.0F, 1.0F, 1.0F, 0.5F, 33554431);
      Render2D.drawCornerBracket(-4000.0F, 0.0F, 2.0F, 1.0F, 0.25F, 2, 33554431);
      Render2D.drawBlob(-4000.0F, 0.0F, 4.0F, 4.0F, 2.0F, 2.0F, 2.0F, 2.0F, 3.0F, 1.0F, 0.0F, 0.0F, 1.0F, 33554431);
      Render2D.drawHuePicker(-4000.0F, 0.0F, 2.0F, 2.0F, 0.003921569F);
      Render2D.drawAlphaPicker(-4000.0F, 0.0F, 2.0F, 2.0F, 33554431, 0.003921569F);
      Render2D.drawBlurDefault(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 8.0F);
      Render2D.drawBlur4(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 8.0F, 1.0F, 33554431);
      Render2D.drawBlur2(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F);
      Render2D.drawGlassRounded(-4000.0F, 0.0F, 2.0F, 2.0F, 0.5F, 0.5F, 1.0F, 33554431);
      Render2D.drawGlassOutlineUniform(-4000.0F, 0.0F, 2.0F, 2.0F, 0.5F, 0.5F, 1.0F, 0.5F, 33554431);
      Render2D.drawSoftGlow2(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 33554431, 0.5F);
      Render2D.drawSoftGlow4(-4000.0F, 1.0F, 33554431, 0.5F, 0.5F);
      Render2D.drawRippleDefault(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 1.0F, 1.0F, 0.5F, 33554431, 33554431);
      Render2D.drawHalfIcon3(-4000.0F, 0.0F, 2.0F, 2.0F, 1.0F, 33554431, 33554431, "icons", "a", 1.0F, 2.0F, 2.0F, 0.0F);
      Render2D.drawMsdfText2(FontFace.SEMI_BOLD.getResourceName(), "Ag", -4000.0F, 0.0F, 6.0F, 0.5F, 0.35F, 0.5F, 0.003921569F);

      for (FontFace fontFace : FontFace.values()) {
         FontText.drawText(fontFace, fontFace == FontFace.ICONS ? "aM" : "Ag", -4000.0F, 0.0F, 6.0F, 33554431);
      }
   }

   private UiWarmup() {
   }

   public static void finish() {
      volatileint = 5;
      volatileboolean = false;
      EventBus.getInstance().unsubscribe(uiWarmup);
      EventBus.getInstance().subscribe(uiWarmup);
   }

   private void warmupIcons() {
      for (ModuleCategory moduleCategory : ModuleCategory.values()) {
         Render2D.drawImage8(ClickGuiStyle.categoryIcon(moduleCategory), -4000.0F, 0.0F, 2.0F, 2.0F, 0.0F, 33554431);
      }

      for (String text : new String[]{
         "assets/apple/textures/gui/clickgui/search.png",
         "assets/apple/textures/gui/clickgui/chev.png",
         "assets/apple/textures/gui/clickgui/chevright.png",
         "assets/apple/textures/gui/clickgui/check.png",
         "assets/apple/textures/gui/clickgui/picker.png",
         "assets/apple/textures/gui/clickgui/bindkey.png"
      }) {
         Render2D.drawImage8(text, -4000.0F, 0.0F, 2.0F, 2.0F, 0.0F, 33554431);
      }
   }

   public static void subscribe2() {
      EventBus.getInstance().subscribe(uiWarmup);
   }
}
