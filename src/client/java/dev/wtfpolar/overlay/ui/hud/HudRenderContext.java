package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.util.GuiScale;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;

public final class HudRenderContext {
   private static boolean flag;
   private static boolean flag2;
   private static float pow2;
   private static float value;
   private static long time;
   private static long currentTimeMillis2 = System.currentTimeMillis();
   private static int count;
   private static DrawContext drawContext2;

   public static void setDrawContext2(DrawContext drawContext) {
      drawContext2 = drawContext;
   }

   static void update(MinecraftClient minecraftClient, float value2) {
      flag = minecraftClient.currentScreen instanceof ChatScreen;
      long currentTimeMillis3 = System.currentTimeMillis();
      if (flag != flag2) {
         value = pow2;
         time = currentTimeMillis3;
         flag2 = flag;
      }

      float value3 = Math.min(1.0F, (float)(currentTimeMillis3 - time) / (flag ? 180.0F : 120.0F));
      pow2 = value + ((flag ? 1.0F : 0.0F) - value) * (1.0F - (float)Math.pow(1.0F - value3, 3.0));
      if (currentTimeMillis3 - currentTimeMillis2 >= 1000L) {
         currentTimeMillis2 = currentTimeMillis3;
         count++;
      }
   }

   public static void pushScale(float value2, float value3, float value4, float value5) {
      if (drawContext2 != null) {
         float value6 = GuiScale.toScaled(value2);
         float value7 = GuiScale.toScaled(value3);
         drawContext2.getMatrices().pushMatrix();
         drawContext2.getMatrices().translate(value6, value7);
         drawContext2.getMatrices().scale(value4, value5);
         drawContext2.getMatrices().translate(-value6, -value7);
      }
   }

   public static void pushUniformScale(float value2, float value3, float value4) {
      pushScale(value2, value3, value4, value4);
   }

   public static void popMatrix2() {
      if (drawContext2 != null) {
         drawContext2.getMatrices().popMatrix();
      }
   }

   public static float getPow2() {
      return pow2;
   }

   public static int getCount() {
      return count;
   }

   public static DrawContext getDrawContext2() {
      return drawContext2;
   }

   public static void pushTranslate(float value2, float value3, float value4) {
      pushUniformScale(value2, value3, 1.0F);
   }

   public static boolean isVisible() {
      return pow2 > 0.01F;
   }

   public static boolean isFlag() {
      return flag;
   }

   private HudRenderContext() {
   }
}
