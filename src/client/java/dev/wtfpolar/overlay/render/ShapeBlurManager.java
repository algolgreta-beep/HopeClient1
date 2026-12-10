package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.Window;
import org.lwjgl.system.MemoryStack;

public enum ShapeBlurManager {
   INSTANCE;

   private static final float[] values = new float[]{1.1F, 1.0F, 1.4F};
   private static final int[] ints = new int[]{2, 3, 4};
   private final SimpleFramebuffer[] simpleFramebuffers = new SimpleFramebuffer[3];
   private final boolean[] booleans = new boolean[3];
   private final boolean[] booleans2 = new boolean[3];
   private SimpleFramebuffer[] simpleFramebuffers2 = new SimpleFramebuffer[0];
   private final List<SimpleFramebuffer> simpleFramebuffers3 = new ArrayList<>();
   private final List<GpuTextureView> gpuTextureViews = new ArrayList<>();
   private final List<Integer> integers = new ArrayList<>();
   private final List<float[]> items = new ArrayList<>();
   private final List<ShapeBlurManager.ShapeBlurEntry> shapeBlurEntrys = new ArrayList<>();
   private final int[] ints2 = new int[4];
   private final float[] values2 = new float[4];
   private int count;
   private int count2;
   private long time;
   private SimpleFramebuffer simpleFramebuffer2;
   private GpuBuffer gpuBuffer;
   private long time2;

   public void tickRebuild() {
      long nanoTime2 = System.nanoTime();
      if (this.count >= this.count2 || nanoTime2 - this.time > 3000000000L) {
         this.count2 = this.count;
         this.time = nanoTime2;
      }

      while (this.simpleFramebuffers3.size() > this.count2) {
         int size2 = this.simpleFramebuffers3.size() - 1;
         this.simpleFramebuffers3.remove(size2).delete();
         this.gpuTextureViews.remove(size2);
         this.integers.remove(size2);
         this.items.remove(size2);
         this.shapeBlurEntrys.remove(size2);
      }

      this.count = 0;
   }

   public void tickFrame() {
      long nanoTime2 = System.nanoTime();
      if (nanoTime2 - this.time2 >= 16666666L) {
         this.time2 = nanoTime2;
         this.refreshAll();
      }
   }

   private void refreshAll() {
      Framebuffer framebuffer = sceneFramebuffer();
      if (framebuffer != null) {
         boolean flag3 = false;

         for (boolean flag4 : this.booleans) {
            flag3 |= flag4;
         }

         if (!flag3) {
            Arrays.fill(this.booleans2, false);
         } else {
            Window window = MinecraftClient.getInstance().getWindow();
            int count3 = Math.max(1, window.getFramebufferWidth() / 2);
            int count4 = Math.max(1, window.getFramebufferHeight() / 2);
            GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();

            try (ShapeBlurPass.ShapeBlurPassEntry shapeBlurPassEntry = ShapeBlurPass.newUniforms()) {
               for (int index = 0; index < 3; index++) {
                  this.booleans2[index] = this.booleans[index];
                  this.booleans[index] = false;
                  if (this.booleans2[index]) {
                     this.simpleFramebuffers[index] = resizeTarget(this.simpleFramebuffers[index], "apple_shape_blur_l" + index, count3, count4);
                     this.blurInto(
                        colorAttachmentView, levelFor(index), values[index], values[index] * 2.0F, this.simpleFramebuffers[index], null, 0.0F
                     );
                  }
               }
            }
         }
      }
   }

   private static int levelFor(int count3) {
      int numberOfLeadingZeros2 = 31 - Integer.numberOfLeadingZeros(Math.max(1, 2));
      return Math.max(1, ints[count3] + 1 - numberOfLeadingZeros2);
   }

   private void blurInto(
      GpuTextureView gpuTextureView, int count3, float value, float value2, SimpleFramebuffer simpleFramebuffer, float[] floatArray, float value3
   ) {
      this.ensureTargets(count3, simpleFramebuffer.textureWidth, simpleFramebuffer.textureHeight);
      GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      GpuTextureView gpuTextureView2 = gpuTextureView;
      float value4 = value + 1.0F;
      float value5 = value * 0.5F + 1.0F;

      for (int index = 0; index < count3; index++) {
         int[] intArray = null;
         if (floatArray != null) {
            float value6 = kernelRadius(value3, value4, count3 - 1);

            for (int index2 = count3 - 1; index2 > index; index2--) {
               value6 += value5 * (1 << index2);
            }

            intArray = this.computeRegion(this.simpleFramebuffers2[index], simpleFramebuffer, floatArray, value6);
         }

         ShapeBlurPass.runWithRadiusInts(
            ShapePipelines.BLUR_DOWN, this.simpleFramebuffers2[index], gpuTextureView2, gpuSampler, index == 0 ? value2 : value, intArray
         );
         gpuTextureView2 = this.simpleFramebuffers2[index].getColorAttachmentView();
      }

      for (int index3 = count3 - 2; index3 >= 0; index3--) {
         int[] intArray2 = floatArray == null
            ? null
            : this.computeRegion(this.simpleFramebuffers2[index3], simpleFramebuffer, floatArray, kernelRadius(value3, value4, index3));
         ShapeBlurPass.runWithRadiusInts(
            ShapePipelines.BLUR_UP,
            this.simpleFramebuffers2[index3],
            this.simpleFramebuffers2[index3 + 1].getColorAttachmentView(),
            gpuSampler,
            value,
            intArray2
         );
      }

      int[] intArray3 = floatArray == null ? null : this.computeRegion(simpleFramebuffer, simpleFramebuffer, floatArray, value3);
      ShapeBlurPass.runWithRadiusInts(
         ShapePipelines.BLUR_UP, simpleFramebuffer, this.simpleFramebuffers2[0].getColorAttachmentView(), gpuSampler, value, intArray3
      );
   }

   private static float kernelRadius(float value, float value2, int count3) {
      return value + value2 * ((1 << count3 + 2) - 2);
   }

   private static float radiusToLevel(float value, int count3, float value2, float value3) {
      float value4 = kernelRadius(value, value2 + 1.0F, count3 - 1);

      for (int index = count3 - 1; index > 0; index--) {
         value4 += (value2 * 0.5F + 1.0F) * (1 << index);
      }

      return value4 + value3 * 0.5F + 1.0F;
   }

   private int[] computeRegion(Framebuffer framebuffer, SimpleFramebuffer simpleFramebuffer, float[] floatArray, float value) {
      int count3 = Math.max(1, framebuffer.textureWidth);
      int count4 = Math.max(1, framebuffer.textureHeight);
      float value2 = value / Math.max(1, simpleFramebuffer.textureWidth);
      float value3 = value / Math.max(1, simpleFramebuffer.textureHeight);
      int count5 = Math.max(0, (int)Math.floor((floatArray[0] - value2) * count3) - 1);
      int count6 = Math.max(0, (int)Math.floor((floatArray[1] - value3) * count4) - 1);
      int count7 = Math.min(count3, (int)Math.ceil((floatArray[2] + value2) * count3) + 1);
      int count8 = Math.min(count4, (int)Math.ceil((floatArray[3] + value3) * count4) + 1);
      int[] intArray = this.ints2;
      intArray[0] = Math.min(count5, count3 - 1);
      intArray[1] = Math.min(count6, count4 - 1);
      intArray[2] = Math.max(1, count7 - intArray[0]);
      intArray[3] = Math.max(1, count8 - intArray[1]);
      return intArray;
   }

   private void ensureTargets(int count3, int count4, int count5) {
      if (this.simpleFramebuffers2.length < count3) {
         this.simpleFramebuffers2 = Arrays.copyOf(this.simpleFramebuffers2, count3);
      }

      for (int index = 0; index < count3; index++) {
         this.simpleFramebuffers2[index] = resizeTarget(
            this.simpleFramebuffers2[index],
            "apple_shape_blur_mip" + index,
            Math.max(1, count4 >> index + 1),
            Math.max(1, count5 >> index + 1)
         );
      }
   }

   public int requestBlur(int count3, float value, float value2, float value3, float value4, float value5) {
      Window window = MinecraftClient.getInstance().getWindow();
      int count4 = Math.max(1, window.getFramebufferWidth() / 2);
      int count5 = Math.max(1, window.getFramebufferHeight() / 2);
      int count6 = this.count++;

      while (this.simpleFramebuffers3.size() <= count6) {
         this.simpleFramebuffers3.add(new SimpleFramebuffer("apple_shape_blur_2d_res_" + this.simpleFramebuffers3.size(), count4, count5, false));
         this.gpuTextureViews.add(null);
         this.integers.add(0);
         this.items.add(new float[5]);
         this.shapeBlurEntrys.add(new ShapeBlurManager.ShapeBlurEntry());
      }

      SimpleFramebuffer simpleFramebuffer = this.simpleFramebuffers3.get(count6);
      if (simpleFramebuffer.textureWidth != count4 || simpleFramebuffer.textureHeight != count5) {
         simpleFramebuffer.resize(count4, count5);
         this.shapeBlurEntrys.get(count6).flag = false;
      }

      this.gpuTextureViews.set(count6, simpleFramebuffer.getColorAttachmentView());
      this.integers.set(count6, getMin(count3));
      float[] floatArray = this.items.get(count6);
      floatArray[0] = value;
      floatArray[1] = value2;
      floatArray[2] = value3;
      floatArray[3] = value4;
      floatArray[4] = value5;
      return count6;
   }

   private TextureSetup textureFor(int count3) {
      if (count3 >= 0 && count3 < this.gpuTextureViews.size()) {
         GpuTextureView gpuTextureView = this.gpuTextureViews.get(count3);
         return gpuTextureView != null && !gpuTextureView.isClosed() ? TextureSetup.of(gpuTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)) : null;
      } else {
         return null;
      }
   }

   public int indexOf(GpuTextureView gpuTextureView) {
      if (gpuTextureView == null) {
         return -1;
      }

      for (int index = 0; index < this.gpuTextureViews.size(); index++) {
         if (this.gpuTextureViews.get(index) == gpuTextureView) {
            return index;
         }
      }

      return -1;
   }

   public boolean isSize(int count3) {
      return count3 >= 0 && count3 < this.simpleFramebuffers3.size() && this.isStale(count3, System.nanoTime());
   }

   private boolean isStale(int count3, long time4) {
      ShapeBlurManager.ShapeBlurEntry shapeBlurEntry = this.shapeBlurEntrys.get(count3);
      if (!shapeBlurEntry.flag) {
         return true;
      } else {
         float[] floatArray = this.items.get(count3);
         if (shapeBlurEntry.get2 == this.integers.get(count3) && !regionsEqual(shapeBlurEntry.values3, floatArray)) {
            boolean equals2 = !Arrays.equals(shapeBlurEntry.values3, floatArray);
            return equals2 && !shapeBlurEntry.needsUpdate(floatArray, this.simpleFramebuffers3.get(count3))
               ? true
               : time4 - shapeBlurEntry.time3 >= (equals2 ? 6944444L : 16666666L);
         } else {
            return true;
         }
      }
   }

   private static boolean regionsEqual(float[] floatArray, float[] floatArray2) {
      if (floatArray != null && floatArray2 != null) {
         float value = Math.max(0.0F, Math.min(floatArray[2], floatArray2[2]) - Math.max(floatArray[0], floatArray2[0]));
         float value2 = Math.max(0.0F, Math.min(floatArray[3], floatArray2[3]) - Math.max(floatArray[1], floatArray2[1]));
         float value3 = value * value2;
         float value4 = Math.max(0.0F, floatArray[2] - floatArray[0]) * Math.max(0.0F, floatArray[3] - floatArray[1]);
         float value5 = Math.max(0.0F, floatArray2[2] - floatArray2[0]) * Math.max(0.0F, floatArray2[3] - floatArray2[1]);
         float value6 = value4 + value5 - value3;
         return value6 > 1.0E-9F && value3 / value6 < 0.75F;
      } else {
         return floatArray != floatArray2;
      }
   }

   public void blitFromScene(int count3, Framebuffer framebuffer) {
      if (count3 >= 0
         && count3 < this.simpleFramebuffers3.size()
         && framebuffer != null
         && framebuffer.getColorAttachmentView() != null
         && !framebuffer.getColorAttachmentView().isClosed()) {
         SimpleFramebuffer simpleFramebuffer = this.simpleFramebuffers3.get(count3);
         long nanoTime2 = System.nanoTime();
         if (this.isStale(count3, nanoTime2)) {
            float[] floatArray = this.items.get(count3);
            int count4 = this.integers.get(count3);
            boolean flag3 = this.renderRegion(framebuffer, simpleFramebuffer, floatArray, count4);
            ShapeBlurManager.ShapeBlurEntry shapeBlurEntry = this.shapeBlurEntrys.get(count3);
            shapeBlurEntry.flag = true;
            shapeBlurEntry.time3 = nanoTime2;
            shapeBlurEntry.get2 = count4;
            System.arraycopy(floatArray, 0, shapeBlurEntry.values3, 0, 5);
            shapeBlurEntry.flag2 = flag3;
         }
      }
   }

   private boolean renderRegion(Framebuffer framebuffer, SimpleFramebuffer simpleFramebuffer, float[] floatArray, int count3) {
      GpuTextureView gpuTextureView = framebuffer.getColorAttachmentView();
      float value = values[count3] * 2.0F;
      boolean flag3 = false;

      try (ShapeBlurPass.ShapeBlurPassEntry shapeBlurPassEntry = ShapeBlurPass.newUniforms()) {
         float[] floatArray2 = null;
         float value2 = 9.0F;
         if (floatArray != null && floatArray[2] > floatArray[0] && floatArray[3] > floatArray[1]) {
            value = values[count3];
            floatArray2 = this.values2;
            System.arraycopy(floatArray, 0, floatArray2, 0, 4);
            flag3 = true;
            this.simpleFramebuffer2 = resizeTarget(this.simpleFramebuffer2, "apple_shape_blur_clamp", simpleFramebuffer.textureWidth, simpleFramebuffer.textureHeight);
            int[] intArray = this.computeRegion(
               this.simpleFramebuffer2, simpleFramebuffer, floatArray2, radiusToLevel(value2, levelFor(count3), values[count3], value)
            );
            ShapeBlurPass.runWithInts(
               ShapePipelines.CLAMP_COPY,
               this.simpleFramebuffer2,
               gpuTextureView,
               RenderSystem.getSamplerCache().get(FilterMode.LINEAR),
               this.ensureUniforms(floatArray),
               intArray
            );
            gpuTextureView = this.simpleFramebuffer2.getColorAttachmentView();
         }

         this.blurInto(gpuTextureView, levelFor(count3), values[count3], value, simpleFramebuffer, floatArray2, value2);
      }

      return flag3;
   }

   private GpuBuffer ensureUniforms(float[] floatArray) {
      if (this.gpuBuffer == null || this.gpuBuffer.isClosed()) {
         this.gpuBuffer = RenderSystem.getDevice().createBuffer(() -> "apple_shape_blur_rect", 136, 32L);
      }

      MemoryStack memoryStack = MemoryStack.stackPush();

      try {
         ByteBuffer byteBuffer = memoryStack.calloc(32);
         byteBuffer.putFloat(0, floatArray[0]);
         byteBuffer.putFloat(4, floatArray[1]);
         byteBuffer.putFloat(8, floatArray[2]);
         byteBuffer.putFloat(12, floatArray[3]);
         byteBuffer.putFloat(16, floatArray[4]);
         byteBuffer.position(0);
         RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.gpuBuffer.slice(0L, 32L), byteBuffer);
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

      return this.gpuBuffer;
   }

   public TextureSetup getBlurTexture(
      int count3, boolean flag3, float value, float value2, float value3, float value4, float value5
   ) {
      int count4 = getMin(count3);
      if (flag3) {
         int count5 = this.requestBlur(count4, value, value2, value3, value4, value5);
         TextureSetup textureSetup = this.textureFor(count5);
         if (textureSetup != null) {
            return textureSetup;
         }
      }

      this.booleans[count4] = true;
      if (!this.booleans2[count4]) {
         return null;
      }

      SimpleFramebuffer simpleFramebuffer = this.simpleFramebuffers[count4];
      return simpleFramebuffer != null && simpleFramebuffer.getColorAttachmentView() != null && !simpleFramebuffer.getColorAttachmentView().isClosed()
         ? TextureSetup.of(simpleFramebuffer.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
         : null;
   }

   private static int getMin(int count3) {
      return count3 < 0 ? 0 : Math.min(count3, 2);
   }

   private static Framebuffer sceneFramebuffer() {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient == null) {
         return null;
      } else {
         Framebuffer framebuffer = minecraftClient.getFramebuffer();
         if (framebuffer != null && framebuffer.getColorAttachment() != null && framebuffer.getColorAttachment().getFormat() == TextureFormat.RGBA8) {
            return framebuffer.getColorAttachmentView() != null && !framebuffer.getColorAttachmentView().isClosed() ? framebuffer : null;
         } else {
            return null;
         }
      }
   }

   private static SimpleFramebuffer resizeTarget(SimpleFramebuffer simpleFramebuffer, String text, int count3, int count4) {
      if (simpleFramebuffer == null) {
         return new SimpleFramebuffer(text, count3, count4, false);
      }

      if (simpleFramebuffer.textureWidth != count3 || simpleFramebuffer.textureHeight != count4) {
         simpleFramebuffer.resize(count3, count4);
      }

      return simpleFramebuffer;
   }

   private static final class ShapeBlurEntry {
      private boolean flag;
      private boolean flag2;
      private long time3;
      private int get2;
      private final float[] values3 = new float[5];

      private boolean needsUpdate(float[] floatArray, SimpleFramebuffer simpleFramebuffer) {
         if (!this.flag2) {
            return true;
         }

         float value = 6.0F / Math.max(1, simpleFramebuffer.textureWidth);
         float value2 = 6.0F / Math.max(1, simpleFramebuffer.textureHeight);
         return floatArray[0] >= this.values3[0] - value
            && floatArray[1] >= this.values3[1] - value2
            && floatArray[2] <= this.values3[2] + value
            && floatArray[3] <= this.values3[3] + value2;
      }
   }
}
