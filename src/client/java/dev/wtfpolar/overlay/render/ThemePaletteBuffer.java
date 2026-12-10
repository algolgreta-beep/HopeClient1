package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryStack;

public final class ThemePaletteBuffer {
   public static final int count = 6;
   private static final int[] ints = new int[]{8150271, 6069759, 16739229};
   private static GpuBuffer gpuBuffer2;
   private static int[] ints2 = new int[]{16777215};
   private static int count2 = 1;
   private static float value;
   private static long currentTimeMillis2;
   private static float value2;
   private static float value3;
   private static float value4 = -1.0F;
   private static float value5;

   private static int[] resample(int[] intArray, int count3) {
      int[] intArray2 = new int[count3];
      if (intArray.length != 1) {
         for (int index = 0; index < count3; index++) {
            float value6 = count3 <= 1 ? 0.0F : (float)index / (count3 - 1);
            float value7 = value6 * (intArray.length - 1);
            int count5 = (int)value7;
            if (count5 > intArray.length - 2) {
               count5 = intArray.length - 2;
            }

            intArray2[index] = lerpRgb(intArray[count5], intArray[count5 + 1], value7 - count5);
         }

         return intArray2;
      } else {
         int count4 = intArray[0] & 16777215;

         for (int index2 = 0; index2 < count3; index2++) {
            intArray2[index2] = count4;
         }

         return intArray2;
      }
   }

   public static int[] getInts2() {
      return ints2;
   }

   private ThemePaletteBuffer() {
   }

   public static float getValue2() {
      return value2;
   }

   public static void rebuild() {
      int[] intArray = resample(ints, 6);
      ints2 = intArray;
      count2 = 6;
      value5 = 0.0F;
      currentTimeMillis2 = System.currentTimeMillis();
      value2 = 1.0F;
      if (value4 >= 0.0F && value2 != value4) {
         value3 = value4;
         PaletteTransition.start();
      }

      value4 = value2;
      GpuBuffer gpuBuffer = ensureBuffer();
      if (gpuBuffer != null) {
         try {
            MemoryStack memoryStack = MemoryStack.stackPush();

            try {
               ByteBuffer byteBuffer = memoryStack.calloc(128);
               byteBuffer.putFloat(0, count2);
               byteBuffer.putFloat(4, value);
               byteBuffer.putFloat(8, value2);
               byteBuffer.putFloat(12, PaletteTransition.getProgress());
               byteBuffer.putFloat(112, value3);
               byteBuffer.putFloat(116, value5);

               for (int index = 0; index < count2; index++) {
                  int count3 = intArray[index] & 16777215;
                  int count4 = (1 + index) * 4 * 4;
                  byteBuffer.putFloat(count4, (count3 >>> 16 & 0xFF) / 255.0F);
                  byteBuffer.putFloat(count4 + 4, (count3 >>> 8 & 0xFF) / 255.0F);
                  byteBuffer.putFloat(count4 + 8, (count3 & 0xFF) / 255.0F);
                  byteBuffer.putFloat(count4 + 12, 1.0F);
               }

               byteBuffer.position(0);
               RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, 128L), byteBuffer);
            } catch (Throwable throwable) {
               if (memoryStack != null) {
                  try {
                     memoryStack.close();
                  } catch (Throwable throwable2) {
                     throwable.addSuppressed(throwable2);
                  }
               }

               throw throwable;
            }

            if (memoryStack != null) {
               memoryStack.close();
            }
         } catch (RuntimeException exception) {
         }
      }
   }

   public static boolean isAnimated() {
      return false;
   }

   private static float channel(int[] intArray, int count3, int count4) {
      int count5 = intArray[Math.max(0, Math.min(intArray.length - 1, count3))];
      return (count5 >> 16 - count4 * 8 & 0xFF) / 255.0F;
   }

   public static float getValue3() {
      return value3;
   }

   public static int getCount2() {
      return count2;
   }

   public static float getValue() {
      return value;
   }

   private static GpuBuffer ensureBuffer() {
      if (gpuBuffer2 != null && !gpuBuffer2.isClosed() && gpuBuffer2.size() >= 128L) {
         return gpuBuffer2;
      }

      closeBuffer();

      try {
         gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_client_palette", 136, 128L);
         return gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private static int lerpRgb(int count3, int count4, float value6) {
      float value7 = value6 < 0.0F ? 0.0F : Math.min(value6, 1.0F);
      int count5 = count3 >> 16 & 0xFF;
      int count6 = count3 >> 8 & 0xFF;
      int count7 = count3 & 0xFF;
      int count8 = count4 >> 16 & 0xFF;
      int count9 = count4 >> 8 & 0xFF;
      int count10 = count4 & 0xFF;
      int count11 = Math.round(count5 + (count8 - count5) * value7);
      int count12 = Math.round(count6 + (count9 - count6) * value7);
      int count13 = Math.round(count7 + (count10 - count7) * value7);
      return count11 << 16 | count12 << 8 | count13;
   }

   public static float getValue5() {
      return value5;
   }

   public static GpuBuffer getBuffer() {
      return ensureBuffer();
   }

   public static void closeBuffer() {
      if (gpuBuffer2 != null) {
         gpuBuffer2.close();
         gpuBuffer2 = null;
      }
   }

   private static float[] sampleRgb(float value6) {
      int[] intArray = ints2;
      int count22 = count2;
      if (count22 <= 1) {
         return new float[]{channel(intArray, 0, 0), channel(intArray, 0, 1), channel(intArray, 0, 2)};
      }

      float value7 = Math.max(0.0F, Math.min(1.0F, value6));
      float value8 = value7 * (count22 - 1);
      int count3 = Math.max(0, Math.min(count22 - 1, (int)Math.floor(value8)));
      int count4 = Math.min(count3 + 1, count22 - 1);
      float value9 = Math.max(0.0F, Math.min(1.0F, value8 - count3));
      value9 = value9 * value9 * (3.0F - 2.0F * value9);
      float[] floatArray = new float[3];

      for (int index = 0; index < 3; index++) {
         float value10 = channel(intArray, count3, index);
         float value11 = channel(intArray, count4, index);
         floatArray[index] = value10 + (value11 - value10) * value9;
      }

      return floatArray;
   }

   public static int sample(float value6) {
      int[] intArray = ints2;
      int count22 = count2;
      if (intArray == null || intArray.length == 0) {
         return 16777215;
      }

      if (count22 <= 1) {
         return intArray[0] & 16777215;
      }

      float value7 = value6 - (float)Math.floor(value6);
      float value8 = value7 * count22;
      int count3 = Math.max(0, Math.min(count22 - 1, (int)Math.floor(value8)));
      float value9 = Math.max(0.0F, Math.min(1.0F, value8 - count3));
      int count4 = count3 - 1;
      if (count4 < 0) {
         count4 += count22;
      }

      int count5 = count3 + 1;
      if (count5 >= count22) {
         count5 -= count22;
      }

      int count6 = count3 + 2;
      if (count6 >= count22) {
         count6 -= count22;
      }

      float value10 = value9 * value9;
      float value11 = value10 * value9;
      float value12 = 0.5F - 0.5F * (float)Math.cos((float) (Math.PI * 2) * value7);
      float[] floatArray = sampleRgb(value12);
      float value13 = Math.max(0.0F, Math.min(1.0F, value5));
      int count7 = 0;

      for (int index = 0; index < 3; index++) {
         float value14 = channel(intArray, count4, index);
         float value15 = channel(intArray, count3, index);
         float value16 = channel(intArray, count5, index);
         float value17 = channel(intArray, count6, index);
         float value18 = 0.5F
            * (
               2.0F * value15
                  + (-value14 + value16) * value9
                  + (2.0F * value14 - 5.0F * value15 + 4.0F * value16 - value17) * value10
                  + (-value14 + 3.0F * value15 - 3.0F * value16 + value17) * value11
            );
         float value19 = floatArray[index] + (value18 - floatArray[index]) * value13;
         int count8 = Math.round(Math.max(0.0F, Math.min(1.0F, value19)) * 255.0F);
         count7 |= count8 << 16 - index * 8;
      }

      return count7;
   }
}
