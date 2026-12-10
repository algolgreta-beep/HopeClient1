package dev.wtfpolar.overlay.render;

import java.util.ArrayDeque;

public final class RoundedClipStack {
   private static float value;
   private static float value2;
   private static float value3;
   private static float value4;
   private static float value5;
   private static float value6;
   private static float value7;
   private static float value8;
   private static boolean flag;
   private static final ArrayDeque<float[]> items = new ArrayDeque<>();

   public static float getValue6() {
      return value6;
   }

   public static float getValue4() {
      return value4;
   }

   public static float getValue5() {
      return value5;
   }

   public static float getValue2() {
      return value2;
   }

   public static void clear2() {
      items.clear();
      flag = false;
   }

   public static float getValue7() {
      return value7;
   }

   public static float getValue3() {
      return value3;
   }

   public static float getValue8() {
      return value8;
   }

   public static float coverage(float value9, float value10) {
      if (!flag) {
         return 1.0F;
      }

      float value11 = value + value3 * 0.5F;
      float value12 = value2 + value4 * 0.5F;
      boolean flag2 = value9 < value11;
      boolean flag3 = value10 < value12;
      float value13 = flag3 ? (flag2 ? value5 : value6) : (flag2 ? value8 : value7);
      float value14 = Math.abs(value9 - value11) - (value3 * 0.5F - value13);
      float value15 = Math.abs(value10 - value12) - (value4 * 0.5F - value13);
      float value16 = Math.max(value14, 0.0F);
      float value17 = Math.max(value15, 0.0F);
      float value18 = Math.min(Math.max(value14, value15), 0.0F)
         + (float)Math.sqrt(value16 * value16 + value17 * value17)
         - value13;
      return Math.max(0.0F, Math.min(1.0F, -value18));
   }

   private RoundedClipStack() {
   }

   public static float getValue() {
      return value;
   }

   public static int applyClip(int count, float value9, float value10) {
      float value11 = coverage(value9, value10);
      if (value11 >= 0.999F) {
         return count;
      }

      if (value11 <= 0.001F) {
         return count & 16777215;
      }

      int count2 = Math.round((count >>> 24 & 0xFF) * value11);
      return count2 << 24 | count & 16777215;
   }

   public static void push2(
      float value9, float value10, float value11, float value12, float value13, float value14, float value15, float value16
   ) {
      if (flag) {
         items.push(new float[]{value, value2, value3, value4, value5, value6, value7, value8});
      }

      value = value9;
      value2 = value10;
      value3 = value11;
      value4 = value12;
      value5 = value13;
      value6 = value14;
      value7 = value15;
      value8 = value16;
      flag = true;
   }

   public static boolean isFlag() {
      return flag;
   }

   public static void pop() {
      float[] floatArray = items.poll();
      if (floatArray != null) {
         value = floatArray[0];
         value2 = floatArray[1];
         value3 = floatArray[2];
         value4 = floatArray[3];
         value5 = floatArray[4];
         value6 = floatArray[5];
         value7 = floatArray[6];
         value8 = floatArray[7];
      } else {
         flag = false;
      }
   }
}
