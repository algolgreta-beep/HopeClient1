package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.GlassOutlineDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.BlurDrawData;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;

public final class OutlineGlassRenderer implements AutoCloseable {
   private static volatile OutlineGlassRenderer outlineGlassRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/outline_glass"))
      .withVertexShader(of2("core/outline_glass"))
      .withFragmentShader(of2("core/outline_glass"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("GlassOutlineParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<GlassOutlineDrawData> glassOutlineDrawDatas = new ArrayList<>(128);
   private final List<BlurDrawBatch> blurDrawBatchs = new ArrayList<>(128);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.glassOutlineDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("GlassOutlineParamsArray", gpuBuffer);
         }
      }
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   private GpuBuffer getUploadedBuffer() {
      if (!this.flag && this.gpuBuffer2 != null) {
         return this.gpuBuffer2;
      }

      this.upload();
      if (!this.flag && this.gpuBuffer2 != null) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();
      this.upload();
      return this.gpuBuffer2;
   }

   @Override
   public void close() {
      this.glassOutlineDrawDatas.clear();
      this.blurDrawBatchs.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private static float max2(float value6, float value7, float value8) {
      return Math.max(value7, Math.min(value8, value6));
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   public void upload() {
      if (!this.glassOutlineDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.glassOutlineDrawDatas);
                  RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
                  this.flag = false;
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
               this.flag = true;
            }
         }
      }
   }

   private void drawBlur(DrawContext drawContext, GlassOutlineDrawData glassOutlineDrawData) {
      if (drawContext != null && glassOutlineDrawData != null && glassOutlineDrawData.visible()) {
         try {
            GlassOutlineDrawData glassOutlineDrawData2 = this.clampData(glassOutlineDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            BlurDrawBatch blurDrawBatch = new BlurDrawBatch();
            BatchedBlurRenderer.getInstance2()
               .submitTo(
                  drawContext,
                  new BlurDrawData(
                     glassOutlineDrawData2.x(),
                     glassOutlineDrawData2.y(),
                     glassOutlineDrawData2.width(),
                     glassOutlineDrawData2.height(),
                     glassOutlineDrawData2.radiusTopLeft(),
                     glassOutlineDrawData2.radiusTopRight(),
                     glassOutlineDrawData2.radiusBottomRight(),
                     glassOutlineDrawData2.radiusBottomLeft(),
                     1.0F,
                     30.0F,
                     -1
                  ),
                  blurDrawBatch
               );
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new GlassOutlineRenderState(matrix3x2f, glassOutlineDrawData2, ScissorStack.getPeek(), blurDrawBatch));
         } catch (RuntimeException exception) {
         }
      }
   }

   private OutlineGlassRenderer() {
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 49056L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_outline_glass_params", 136, 49056L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   int enqueue(GlassOutlineDrawData glassOutlineDrawData, BlurDrawBatch blurDrawBatch) {
      int size2 = this.glassOutlineDrawDatas.size();
      if (size2 == 438) {
         return -1;
      }

      this.glassOutlineDrawDatas.add(glassOutlineDrawData);
      this.blurDrawBatchs.add(blurDrawBatch);
      this.flag = true;
      return size2;
   }

   public void clear2() {
      this.glassOutlineDrawDatas.clear();
      this.blurDrawBatchs.clear();
      this.flag = false;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public void submit(GlassOutlineDrawData glassOutlineDrawData) {
      this.drawBlur(this.drawContext2, glassOutlineDrawData);
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<GlassOutlineDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(49056, list.size() * 7 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         GlassOutlineDrawData glassOutlineDrawData = list.get(index);
         int count = index * 7 * 4 * 4;
         byteBuffer.putFloat(count, glassOutlineDrawData.radiusTopLeft());
         byteBuffer.putFloat(count + 4, glassOutlineDrawData.radiusTopRight());
         byteBuffer.putFloat(count + 8, glassOutlineDrawData.radiusBottomRight());
         byteBuffer.putFloat(count + 12, glassOutlineDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count + 16, glassOutlineDrawData.width());
         byteBuffer.putFloat(count + 20, glassOutlineDrawData.height());
         byteBuffer.putFloat(count + 24, glassOutlineDrawData.thickness());
         byteBuffer.putFloat(count + 28, glassOutlineDrawData.smoothness());
         byteBuffer.putFloat(count + 32, glassOutlineDrawData.globalAlpha());
         byteBuffer.putFloat(count + 36, glassOutlineDrawData.fresnelPower());
         byteBuffer.putFloat(count + 40, glassOutlineDrawData.baseAlpha());
         byteBuffer.putFloat(count + 44, glassOutlineDrawData.fresnelMix());
         putColor(byteBuffer, count + 48, glassOutlineDrawData.fresnelColor());
         byteBuffer.putFloat(count + 64, glassOutlineDrawData.fresnelInvert() ? 1.0F : 0.0F);
         byteBuffer.putFloat(count + 68, glassOutlineDrawData.distortStrength());
         byteBuffer.putFloat(count + 72, glassOutlineDrawData.z());
         byteBuffer.putFloat(count + 76, Math.max(glassOutlineDrawData.squirt(), 0.001F));
         putColor(byteBuffer, count + 80, glassOutlineDrawData.color());
         BlurDrawBatch blurDrawBatch = index < this.blurDrawBatchs.size() ? this.blurDrawBatchs.get(index) : null;
         if (blurDrawBatch != null) {
            byteBuffer.putFloat(count + 96, blurDrawBatch.value2);
            byteBuffer.putFloat(count + 100, blurDrawBatch.value3);
            byteBuffer.putFloat(count + 104, blurDrawBatch.value4);
            byteBuffer.putFloat(count + 108, blurDrawBatch.value5);
         }
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void drawOnce(DrawContext drawContext, GlassOutlineDrawData glassOutlineDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(glassOutlineDrawData);
      this.endContext();
   }

   public static OutlineGlassRenderer getInstance() {
      OutlineGlassRenderer currentOutlineGlassRenderer = outlineGlassRenderer;
      if (currentOutlineGlassRenderer == null) {
         synchronized (OutlineGlassRenderer.class) {
            currentOutlineGlassRenderer = outlineGlassRenderer;
            if (currentOutlineGlassRenderer == null) {
               currentOutlineGlassRenderer = new OutlineGlassRenderer();
               outlineGlassRenderer = currentOutlineGlassRenderer;
            }
         }
      }

      return currentOutlineGlassRenderer;
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public static void shutdown() {
      OutlineGlassRenderer currentOutlineGlassRenderer = outlineGlassRenderer;
      if (currentOutlineGlassRenderer != null) {
         currentOutlineGlassRenderer.close();
         outlineGlassRenderer = null;
      }
   }

   private GlassOutlineDrawData clampData(GlassOutlineDrawData glassOutlineDrawData) {
      float value6 = Math.max(0.0F, Math.min(glassOutlineDrawData.width(), glassOutlineDrawData.height()) * 0.5F);
      float value7 = Math.max(0.0F, Math.min(glassOutlineDrawData.width(), glassOutlineDrawData.height()) * 0.5F);
      return new GlassOutlineDrawData(
         glassOutlineDrawData.x(),
         glassOutlineDrawData.y(),
         glassOutlineDrawData.width(),
         glassOutlineDrawData.height(),
         max2(glassOutlineDrawData.radiusTopLeft(), 0.0F, value6),
         max2(glassOutlineDrawData.radiusTopRight(), 0.0F, value6),
         max2(glassOutlineDrawData.radiusBottomRight(), 0.0F, value6),
         max2(glassOutlineDrawData.radiusBottomLeft(), 0.0F, value6),
         max2(glassOutlineDrawData.thickness(), 0.0F, value7),
         glassOutlineDrawData.color(),
         max2(glassOutlineDrawData.globalAlpha(), 0.0F, 1.0F),
         Math.max(glassOutlineDrawData.fresnelPower(), 0.001F),
         glassOutlineDrawData.fresnelColor(),
         max2(glassOutlineDrawData.baseAlpha(), 0.0F, 1.0F),
         glassOutlineDrawData.fresnelInvert(),
         max2(glassOutlineDrawData.fresnelMix(), 0.0F, 1.0F),
         glassOutlineDrawData.distortStrength(),
         Math.max(glassOutlineDrawData.squirt(), 0.001F),
         Math.max(glassOutlineDrawData.smoothness(), 0.0F),
         glassOutlineDrawData.z()
      );
   }
}
