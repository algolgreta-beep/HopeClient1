package dev.wtfpolar.overlay.ui;

import dev.wtfpolar.overlay.render.ThemeColors;

import dev.wtfpolar.overlay.module.ModuleCategory;

import java.awt.Color;

public final class ClickGuiStyle {
   public static int rgb2 = new Color(71, 123, 255, 255).getRGB();
   public static int rgb = new Color(9, 16, 32, 194).getRGB();
   public static int rgb3 = new Color(71, 123, 255, 15).getRGB();
   public static int rgb4 = new Color(255, 255, 255, 128).getRGB();
   public static int rgb5 = new Color(71, 123, 255, 13).getRGB();
   public static int rgb6 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb10 = new Color(255, 255, 255, 89).getRGB();
   public static int rgb11 = new Color(255, 255, 255, 26).getRGB();
   public static int rgb12 = new Color(71, 123, 255, 51).getRGB();
   public static int rgb13 = new Color(255, 255, 255, 77).getRGB();
   public static int rgb14 = new Color(71, 123, 255, 128).getRGB();
   public static int rgb15 = new Color(255, 255, 255, 153).getRGB();
   public static int rgb17 = new Color(255, 255, 255, 51).getRGB();
   public static int rgb18 = new Color(71, 123, 255, 51).getRGB();
   public static int rgb19 = new Color(255, 255, 255, 26).getRGB();
   public static int rgb20 = new Color(255, 255, 255, 51).getRGB();
   public static int rgb21 = new Color(71, 123, 255, 26).getRGB();
   public static int rgb22 = new Color(255, 255, 255, 15).getRGB();
   public static int rgb23 = new Color(255, 255, 255, 20).getRGB();
   public static int rgb24 = new Color(71, 123, 255, 26).getRGB();
   public static int rgb25 = new Color(71, 123, 255, 41).getRGB();
   public static int rgb26 = new Color(255, 255, 255, 38).getRGB();
   public static int rgb27 = new Color(255, 255, 255, 38).getRGB();
   public static int rgb28 = new Color(255, 255, 255, 20).getRGB();
   public static int rgb29 = new Color(255, 255, 255, 15).getRGB();
   public static int rgb30 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb31 = new Color(255, 255, 255, 153).getRGB();
   public static int rgb32 = new Color(255, 255, 255, 51).getRGB();
   public static int rgb33 = new Color(255, 255, 255, 26).getRGB();
   public static int rgb35 = new Color(255, 255, 255, 153).getRGB();
   public static int rgb36 = new Color(71, 123, 255, 26).getRGB();
   public static int rgb37 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb38 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb39 = new Color(255, 255, 255, 38).getRGB();
   public static int rgb40 = new Color(255, 255, 255, 20).getRGB();
   public static int rgb41 = new Color(255, 255, 255, 15).getRGB();
   public static int rgb42 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb43 = new Color(0, 0, 0, 33).getRGB();
   public static int rgb44 = new Color(0, 0, 0, 26).getRGB();
   public static int rgb45 = new Color(188, 188, 188, 255).getRGB();
   public static int rgb46 = new Color(15, 14, 17, 96).getRGB();
   public static int rgb47 = new Color(15, 14, 17, 245).getRGB();
   public static int rgb48 = new Color(15, 14, 17, 80).getRGB();
   public static int rgb49 = new Color(255, 255, 255, 3).getRGB();
   public static int rgb50 = new Color(15, 14, 17, 110).getRGB();
   public static int rgb51 = new Color(16, 15, 19, 204).getRGB();
   public static int rgb52 = new Color(255, 255, 255, 3).getRGB();
   public static int rgb53 = new Color(255, 255, 255, 5).getRGB();
   public static int rgb54 = new Color(71, 123, 255, 20).getRGB();
   public static final String text = "assets/apple/textures/gui/clickgui/search.png";
   public static final String text2 = "assets/apple/textures/gui/clickgui/chev.png";
   public static final String text3 = "assets/apple/textures/gui/clickgui/chevright.png";
   public static final String text4 = "assets/apple/textures/gui/clickgui/check.png";
   public static final String text5 = "assets/apple/textures/gui/clickgui/picker.png";
   public static final String text6 = "assets/apple/textures/gui/clickgui/bindkey.png";

   private ClickGuiStyle() {
   }

   public static String categoryIcon(ModuleCategory moduleCategory) {
      return switch (moduleCategory) {
         case COMBAT -> "assets/apple/textures/gui/clickgui/cat_combat.png";
         case MOVEMENT -> "assets/apple/textures/gui/clickgui/cat_movement.png";
         case RENDER -> "assets/apple/textures/gui/clickgui/cat_visuals.png";
         case PLAYER -> "assets/apple/textures/gui/clickgui/cat_player.png";
         case MISC -> "assets/apple/textures/gui/clickgui/cat_misc.png";
      };
   }

   public static void setAccent(int count) {
      int count2 = 0xFF000000 | count & 16777215;
      rgb2 = count2;
      rgb = withAlpha(UiTheme.lerpColor(-16777216, count2, 0.126F), 194);
      rgb3 = withAlpha(count2, 15);
      rgb5 = withAlpha(count2, 13);
      rgb12 = withAlpha(count2, 51);
      rgb14 = withAlpha(count2, 128);
      rgb18 = withAlpha(count2, 51);
      rgb21 = withAlpha(count2, 26);
      rgb24 = withAlpha(count2, 26);
      rgb25 = withAlpha(count2, 41);
      rgb36 = withAlpha(count2, 26);
      rgb54 = withAlpha(count2, 20);
      UiTheme.rgb7 = count2;
      UiTheme.rgb9 = UiTheme.lerpColor(count2, -1, 0.14F);
      UiTheme.rgb8 = UiTheme.lerpColor(count2, -1, 0.28F);
      UiTheme.rgb34 = UiTheme.lerpColor(count2, -1, 0.17F);
      UiTheme.rgb16 = withAlpha(count2, 20);
      ThemeColors.count4 = count2;
   }

   private static int withAlpha(int count, int count2) {
      return count2 << 24 | count & 16777215;
   }
}
