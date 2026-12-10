package dev.wtfpolar.overlay.ui;

import dev.wtfpolar.overlay.render.ArcColorSpan;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.Outline360DrawData;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public final class UiTheme {
   public static int rgb = new Color(255, 255, 255, 255).getRGB();
   public static int rgb2 = new Color(255, 255, 255, 184).getRGB();
   public static int rgb3 = new Color(255, 255, 255, 122).getRGB();
   public static int rgb4 = new Color(255, 255, 255, 61).getRGB();
   public static int rgb5 = new Color(255, 255, 255, 26).getRGB();
   public static int rgb6 = new Color(255, 255, 255, 10).getRGB();
   public static int rgb7 = new Color(71, 123, 255, 255).getRGB();
   public static int rgb8 = new Color(123, 163, 255, 255).getRGB();
   public static int rgb9 = new Color(97, 142, 255, 255).getRGB();
   public static int rgb10 = new Color(255, 255, 255, 255).getRGB();
   public static int rgb11 = new Color(15, 14, 17, 255).getRGB();
   public static int rgb12 = new Color(255, 255, 255, 255).getRGB();
   public static int rgb13 = new Color(19, 18, 22, 255).getRGB();
   public static int rgb14 = new Color(26, 25, 31, 255).getRGB();
   public static int rgb15 = new Color(21, 20, 23, 255).getRGB();
   public static int rgb16 = new Color(71, 123, 255, 20).getRGB();
   public static int rgb17 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb18 = new Color(255, 255, 255, 20).getRGB();
   public static int rgb19 = new Color(255, 255, 255, 10).getRGB();
   public static int rgb20 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb21 = new Color(255, 255, 255, 20).getRGB();
   public static final int rgb22 = new Color(248, 197, 111, 255).getRGB();
   public static final int rgb23 = new Color(231, 130, 137, 255).getRGB();
   public static int rgb24 = new Color(255, 255, 255, 8).getRGB();
   public static int rgb25 = new Color(255, 255, 255, 20).getRGB();
   public static int rgb26 = new Color(255, 255, 255, 6).getRGB();
   public static int rgb27 = new Color(255, 255, 255, 26).getRGB();
   public static int rgb28 = new Color(255, 255, 255, 178).getRGB();
   public static int rgb29 = new Color(255, 255, 255, 128).getRGB();
   public static int rgb30 = new Color(255, 255, 255, 102).getRGB();
   public static int rgb31 = new Color(255, 255, 255, 38).getRGB();
   public static int rgb32 = new Color(255, 255, 255, 8).getRGB();
   public static int rgb33 = new Color(255, 255, 255, 20).getRGB();
   public static int rgb34 = new Color(102, 144, 255, 255).getRGB();
   public static int rgb35 = new Color(255, 81, 81, 255).getRGB();
   public static final String text = "assets/apple/textures/gui/mainmenu/background/menu.png";
   public static final String text2 = "assets/apple/textures/gui/mainmenu/background/menu_blur.png";
   public static final String text3 = "assets/apple/textures/gui/mainmenu/background/loading.png";
   public static final String text4 = "assets/apple/textures/gui/mainmenu/background/welcome.png";
   public static final String text5 = "assets/apple/textures/gui/mainmenu/icons/logo.png";
   public static final String text6 = "assets/apple/textures/gui/mainmenu/icons/arrow.png";
   public static final String text7 = "assets/apple/textures/gui/mainmenu/icons/person.png";
   public static final String text8 = "assets/apple/textures/gui/mainmenu/icons/telegram.png";
   public static final String text9 = "assets/apple/textures/gui/mainmenu/icons/discord.png";
   public static final String text10 = "assets/apple/textures/gui/mainmenu/icons/chevron.png";
   public static final String text11 = "assets/apple/textures/gui/mainmenu/icons/exit.png";
   public static final String text12 = "assets/apple/textures/gui/mainmenu/icons/settings.png";
   public static final String text13 = "assets/apple/textures/gui/mainmenu/icons/accounts.png";
   public static final String text14 = "assets/apple/textures/gui/mainmenu/icons/singleplayer.png";
   public static final String text15 = "assets/apple/textures/gui/mainmenu/icons/bell.png";
   public static final String text16 = "assets/apple/textures/gui/mainmenu/icons/pattern.png";
   public static final String text17 = "assets/apple/textures/gui/mainmenu/icons/search.png";
   public static final String text18 = "assets/apple/textures/gui/mainmenu/icons/back.png";
   public static final String text19 = "assets/apple/textures/gui/mainmenu/icons/dice.png";
   public static final String text20 = "assets/apple/textures/gui/mainmenu/icons/plus.png";
   public static final String text21 = "assets/apple/textures/gui/mainmenu/icons/user.png";
   public static final String text22 = "assets/apple/textures/gui/mainmenu/icons/delete.png";
   public static final String text23 = "assets/apple/textures/gui/mainmenu/icons/rename.png";
   public static final String text24 = "assets/apple/textures/gui/mainmenu/icons/grass.png";
   public static final String text25 = "assets/apple/textures/gui/mainmenu/icons/apple_serif.png";
   public static final String text26 = "assets/apple/textures/gui/mainmenu/icons/cos_menu.png";
   public static boolean flag;
   public static final String TEXT_ICONS = "icons";
   public static final String text27 = "α";
   public static final String text28 = "β";
   public static final String text29 = "γ";
   public static final String text30 = "δ";
   public static final String text31 = "ε";
   public static final String text32 = "b";
   public static final String text33 = "9";
   public static final String text34 = "B";
   public static final String text35 = "e";
   public static final String text36 = "d";
   public static final String text37 = "ζ";
   public static final String text38 = "E";
   public static final String text39 = "S";
   public static final String text40 = "W";
   public static final String text41 = "λ";
   public static final String text42 = "μ";
   public static final String text43 = "θ";
   public static final String text44 = "η";
   public static final String text45 = "N";
   public static final String text46 = "O";
   public static final String text47 = "P";
   public static final String text48 = "ι";
   public static final String text49 = "R";

   public static void drawBox(
      float value, float value2, float value3, float value4, float value5, int count, int count2
   ) {
      Render2D.drawRect2(value, value2, value3, value4, value5, count);
      Render2D.drawOutline2(value, value2, value3, value4, value5, 0.5F, count2);
   }

   public static void drawOutline360(float value, float value2, float value3, float value4, int count) {
      long currentTimeMillis2 = System.currentTimeMillis();
      float value5 = -((float)(currentTimeMillis2 % 1100L) / 1100.0F * 360.0F);
      float value6 = (float)(currentTimeMillis2 % 1800L) / 1800.0F;
      value6 = value6 < 0.5F ? easeOutQuad(value6 * 2.0F) : 1.0F - easeOutQuad((value6 - 0.5F) * 2.0F);
      float value7 = 55.0F + 230.0F * value6;
      Render2D.drawOutline360Data(
         new Outline360DrawData(
               value - value3,
               value2 - value3,
               value3 * 2.0F,
               value3 * 2.0F,
               value3,
               value4,
               Render2D.applyAlpha(withAlpha(rgb, 0.051F)),
               List.of(ArcColorSpan.of(value5, value5 + value7, Render2D.applyAlpha(count)))
            )
            .withBlendDegrees(Math.min(48.0F, value7 * 0.42F))
      );
   }

   public static List<String> wrapText(FontFace fontFace, String text50, float value, float value2) {
      List<String> arrayList = new ArrayList<>();
      StringBuilder stringBuilder = new StringBuilder();

      for (String text51 : text50.split(" ")) {
         String length2 = stringBuilder.length() == 0 ? text51 : stringBuilder + " " + text51;
         if (stringBuilder.length() != 0 && !(FontText.textWidth(fontFace, length2, value) <= value2)) {
            arrayList.add(stringBuilder.toString());
            stringBuilder = new StringBuilder(text51);
         } else {
            stringBuilder = new StringBuilder(length2);
         }
      }

      if (stringBuilder.length() > 0) {
         arrayList.add(stringBuilder.toString());
      }

      return arrayList;
   }

   public static float easeOutBack(float value) {
      value = Math.max(0.0F, Math.min(1.0F, value));
      return 1.0F + 2.70158F * (value - 1.0F) * (value - 1.0F) * (value - 1.0F) + 1.70158F * (value - 1.0F) * (value - 1.0F);
   }

   public static float easeOutQuad(float value) {
      value = Math.max(0.0F, Math.min(1.0F, value));
      return 1.0F - (1.0F - value) * (1.0F - value);
   }

   public static void drawImageCentered(String text50, float value, float value2, float value3, float value4, int count) {
      Render2D.drawImage8(
         text50, value - value3 / 2.0F, value2 - value4 / 2.0F, value3, value4, 0.0F, count
      );
   }

   public static int withAlpha(int count, float value) {
      return Math.round((count >>> 24 & 0xFF) * Math.max(0.0F, Math.min(1.0F, value))) << 24 | count & 16777215;
   }

   private UiTheme() {
   }

   public static void drawBackground(long time, float value, float value2) {
      float value3 = Math.min(value / 960.0F, value2 / 540.0F);
      float value4 = (value2 - 540.0F * value3) / 2.0F;
      long currentTimeMillis2 = System.currentTimeMillis();
      float value5 = easeOutBack(max2(time, 0L, 520L));
      float value6 = value / 2.0F;
      float value7 = value4 + 229.0F * value3;
      Render2D.pushAlpha(Math.min(1.0F, value5 * 2.0F));
      drawOutline360(value6, value7, 28.5F * value3 * value5, 2.7F * value3 * Math.max(0.001F, value5), rgb7);
      float value8 = 1.0F + 0.045F * (float)Math.sin((float)(currentTimeMillis2 % 1600L) / 1600.0F * Math.PI * 2.0);
      drawImageCentered(
         "assets/apple/textures/gui/mainmenu/icons/logo.png",
         value6,
         value7,
         15.5F * value3 * value5 * value8,
         12.0F * value3 * value5 * value8,
         rgb7
      );
      Render2D.popAlpha();
      float value9 = easeOutQuad(max2(time, 140L, 480L));
      float value10 = FontText.textWidth(FontFace.SEMI, "Запускаем Apple...", 15.0F * value3);
      Render2D.pushAlpha(value9);
      FontText.drawText(
         FontFace.SEMI,
         "Запускаем Apple" + ".".repeat(1 + (int)(currentTimeMillis2 / 450L % 3L)),
         value6 - value10 / 2.0F,
         value4 + 283.0F * value3 + (1.0F - value9) * 10.0F * value3,
         15.0F * value3,
         rgb
      );
      Render2D.popAlpha();
      float value11 = easeOutQuad(max2(time, 240L, 480L));
      Render2D.pushAlpha(value11);
      float value12 = value4 + 313.0F * value3 + (1.0F - value11) * 10.0F * value3;

      for (String text50 : wrapText(
         FontFace.SEMI,
         "Загружаем необходимые компоненты и применяем ваши настройки. Ещё немного - и Apple будет готов к работе.",
         7.5F * value3,
         190.0F * value3
      )) {
         FontText.drawText(
            FontFace.SEMI,
            text50,
            value6 - FontText.textWidth(FontFace.SEMI, text50, 7.5F * value3) / 2.0F,
            value12,
            7.5F * value3,
            rgb29
         );
         value12 += 9.0F * value3;
      }

      Render2D.popAlpha();
   }

   public static boolean isHovered(float value, float value2, float value3, float value4, float value5, float value6) {
      return value >= value3 && value <= value3 + value5 && value2 >= value4 && value2 <= value4 + value6;
   }

   public static void drawGlyphCentered(String text50, String text51, float value, float value2, float value3, int count) {
      float[] floatArray = Render2D.textBounds(text50, text51, value3);
      Render2D.drawMsdfText7(
         text50,
         text51,
         value - (floatArray[0] + floatArray[2]) / 2.0F,
         value2 - (floatArray[1] + floatArray[3]) / 2.0F + 1.0F,
         value3,
         count
      );
   }

   public static int lerpColor(int count, int count2, float value) {
      float value2 = Math.max(0.0F, Math.min(1.0F, value));
      return round2(count >>> 24 & 0xFF, count2 >>> 24 & 0xFF, value2) << 24
         | round2(count >>> 16 & 0xFF, count2 >>> 16 & 0xFF, value2) << 16
         | round2(count >>> 8 & 0xFF, count2 >>> 8 & 0xFF, value2) << 8
         | round2(count & 0xFF, count2 & 0xFF, value2);
   }

   public static void drawImageCover(String text50, float value, float value2, float value3) {
      float value4 = Math.max(value / 960.0F, value2 / 540.0F);
      Render2D.drawImage8(
         text50,
         (value - 960.0F * value4) / 2.0F,
         (value2 - 540.0F * value4) / 2.0F,
         960.0F * value4,
         540.0F * value4,
         0.0F,
         withAlpha(rgb, value3)
      );
   }

   private static int round2(int count, int count2, float value) {
      return Math.round(count + (count2 - count) * value);
   }

   public static void drawIconCentered(String text50, float value, float value2, float value3, int count) {
      drawGlyphCentered("icons", text50, value, value2, value3, count);
   }

   public static float max2(long time, long time2, long time3) {
      return Math.max(0.0F, Math.min(1.0F, (float)(System.currentTimeMillis() - time - time2) / (float)time3));
   }
}
