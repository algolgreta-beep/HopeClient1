package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.ThemeColors;

import dev.wtfpolar.overlay.render.Render2D;

public enum HudIcons {
   KEYBINDS("z", null),
   POTIONS(null, "hud_potions"),
   COOLDOWNS("ξ", null),
   STAFF("ν", null),
   INVENTORY(null, "hud_inventory"),
   USER("E", null),
   FPS("x", null),
   TIME("B", null),
   PING(null, "hud_ping"),
   COORDS(null, "hud_coords"),
   ENVIRONMENT(null, "hud_environment"),
   ARROW(null, "hud_arrow"),
   COPY(null, "hud_copy"),
   CHECK(null, "hud_check"),
   ARMOR(null, "hud_armor");

   public final String text;
   public final String text2;

   private HudIcons(String text3, String text4) {
      this.text = text3;
      this.text2 = text4 == null ? null : "assets/apple/textures/gui/hud/" + text4 + ".png";
   }

   public void drawIcon(float value, float value2, float value3, int count) {
      String style = dev.wtfpolar.module.impl.display.InterFace.getInstance().hudIconStyle.getValue();
      if ("Новые".equals(style)) {
         Render2D.drawImage8("assets/client/textures/hud_modern/" + name().toLowerCase(java.util.Locale.ROOT) + ".png",
                 value, value2, value3, value3, 0.0F, count);
         return;
      }
      if ("Контурные".equals(style)) {
         Render2D.drawImage8("assets/client/textures/hud_outline/" + name().toLowerCase(java.util.Locale.ROOT) + ".png",
                 value, value2, value3, value3, 0.0F, count);
         return;
      }
      if (this.text != null) {
         ThemeColors.drawIconGlyph(this.text, value + value3 / 2.0F, value2 + value3 / 2.0F, value3, count);
      } else {
         Render2D.drawImage8(this.text2, value, value2, value3, value3, 0.0F, count);
      }
   }
}
