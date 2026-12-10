package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.Render2D;

public enum KeybindAnimationSprite {
   MAIN("main", 62, 8, 8, 30.0F),
   TOGGLE("toggle", 22, 5, 5, 25.0F);

   public final String text;
   public final int count;
   public final int count2;
   public final int count3;
   public final float value;

   private KeybindAnimationSprite(String text2, int count4, int count5, int count6, float value2) {
      this.text = "assets/apple/textures/gui/hud/" + text2 + ".png";
      this.count = count4;
      this.count2 = count5;
      this.count3 = count6;
      this.value = value2;
   }

   public int frameFor(float value2) {
      int count4 = this.count - 1;
      int count5 = Math.round(value2 * count4);
      return Math.max(0, Math.min(count4, count5));
   }

   public void drawFrame(float value2, float value3, float value4, float value5, int count4, float value6) {
      int count5 = this.frameFor(value6);
      int count6 = count5 % this.count2;
      int count7 = count5 / this.count2;
      float value7 = 1.0F / this.count2;
      float value8 = 1.0F / this.count3;
      Render2D.drawImage5(
         this.text,
         value2,
         value3,
         value4,
         value5,
         0.0F,
         count6 * value7,
         count7 * value8,
         count6 * value7 + value7,
         count7 * value8 + value8,
         count4
      );
   }
}
