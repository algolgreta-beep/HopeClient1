package dev.wtfpolar.overlay.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import org.joml.Matrix3x2f;

public final class GuiScale {
   private static final Matrix3x2f matrix3x2f2 = new Matrix3x2f();

   private static boolean renderingHud;

   public static void setRenderingHud(boolean value) {
      renderingHud = value;
   }

   public static float hudBaseScale() {
      return 2.0F * dev.wtfpolar.gui.InterfaceScale.hud() / 100.0F;
   }

   public static float baseScale() {
      return renderingHud ? hudBaseScale() : 2.0F;
   }

   public static Matrix3x2f guiMatrix(DrawContext drawContext) {
      Matrix3x2f matrix3x2f = matrix3x2f2.set(drawContext.getMatrices());
      applyNormalize(matrix3x2f);
      return matrix3x2f;
   }

   public static float guiScaleFactor() {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient == null) {
         return 0.0F;
      }

      Window window = minecraftClient.getWindow();
      return window == null ? 0.0F : window.getFramebufferHeight();
   }

   public static int windowScale() {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient == null) {
         return 1;
      }

      Window window = minecraftClient.getWindow();
      return window == null ? 1 : Math.max(1, window.getScaleFactor());
   }

   public static int round2(float value) {
      return Math.round(toScaled(value));
   }

   private GuiScale() {
   }

   public static float normalizeScale() {
      return baseScale() / windowScale();
   }

   public static float toScaled(float value) {
      return value * normalizeScale();
   }

   public static void applyNormalize(Matrix3x2f matrix3x2f) {
      float value = normalizeScale();
      if (value != 1.0F) {
         matrix3x2f.scale(value);
      }
   }
}
