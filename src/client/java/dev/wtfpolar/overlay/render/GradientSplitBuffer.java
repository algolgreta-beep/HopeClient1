package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.lwjgl.system.MemoryStack;

public final class GradientSplitBuffer {
   public static final int count = 16;
   private static final float[] values = new float[192];
   private static int count2;
   private static GpuBuffer gpuBuffer2;

   public static void reset() {
      count2 = 0;
      Arrays.fill(values, 0.0F);
   }

   public static GpuBuffer getBuffer() {
      return ensureBuffer();
   }

   public static void upload() {
      GpuBuffer gpuBuffer = ensureBuffer();
      if (gpuBuffer != null) {
         try {
            MemoryStack memoryStack = MemoryStack.stackPush();

            try {
               ByteBuffer byteBuffer = memoryStack.calloc(768);

               for (int index = 0; index < 192; index++) {
                  byteBuffer.putFloat(index * 4, values[index]);
               }

               byteBuffer.position(0);
               RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, 768L), byteBuffer);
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

   private GradientSplitBuffer() {
   }

   public static void closeBuffer() {
      if (gpuBuffer2 != null) {
         gpuBuffer2.close();
         gpuBuffer2 = null;
      }
   }

   private static GpuBuffer ensureBuffer() {
      if (gpuBuffer2 != null && !gpuBuffer2.isClosed() && gpuBuffer2.size() >= 768L) {
         return gpuBuffer2;
      }

      closeBuffer();

      try {
         gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_client_splits", 136, 768L);
         return gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public static int addSplit(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10
   ) {
      if (count2 >= 16) {
         return 0;
      }

      int count3 = count2++;
      int count4 = count3 * 3 * 4;
      values[count4] = value;
      values[count4 + 1] = value2;
      values[count4 + 2] = value3;
      values[count4 + 3] = value4;
      values[count4 + 4] = value5;
      values[count4 + 5] = value6;
      values[count4 + 6] = value7;
      values[count4 + 7] = value8;
      values[count4 + 8] = value9;
      values[count4 + 9] = value10;
      return count3 + 1;
   }
}
