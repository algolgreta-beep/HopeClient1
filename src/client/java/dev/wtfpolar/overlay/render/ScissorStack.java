package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.util.GuiScale;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.gui.ScreenRect;
import org.joml.Matrix3x2f;

public final class ScissorStack {
   private static final ScreenRect screenRect4 = new ScreenRect(0, 0, 0, 0);
   private static final Deque<ScreenRect> screenRects = new ArrayDeque<>();

   public static void pushTransformed(Matrix3x2f matrix3x2f, float value, float value2, float value3, float value4) {
      if (matrix3x2f == null) {
         push2(value, value2, value3, value4);
      } else {
         ScreenRect screenRect = new ScreenRect(
               Math.round(value), Math.round(value2), Math.max(0, Math.round(value3)), Math.max(0, Math.round(value4))
            )
            .transformEachVertex(matrix3x2f);
         pushField13694(screenRect);
      }
   }

   public static void push2(float value, float value2, float value3, float value4) {
      int count = GuiScale.round2(value);
      int count2 = GuiScale.round2(value2);
      int count3 = GuiScale.round2(value + value3);
      int count4 = GuiScale.round2(value2 + value4);
      pushField13694(new ScreenRect(count, count2, Math.max(0, count3 - count), Math.max(0, count4 - count2)));
   }

   public static ScreenRect getPeek() {
      return screenRects.peek();
   }

   private ScissorStack() {
   }

   private static void pushField13694(ScreenRect screenRect) {
      ScreenRect screenRect2 = screenRects.peek();
      ScreenRect screenRect3 = screenRect2 == null ? screenRect : screenRect2.intersection(screenRect);
      screenRects.push(screenRect3 == null ? screenRect4 : screenRect3);
   }

   public static void clear2() {
      screenRects.clear();
   }

   public static void popField13694() {
      if (!screenRects.isEmpty()) {
         screenRects.pop();
      }
   }
}
