package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.render.GradientSplitBuffer;
import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.GlassDrawData;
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

public final class GlassRenderer implements AutoCloseable {
   private static volatile GlassRenderer glassRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/glass"))
      .withVertexShader(of2("ui/glass/glass"))
      .withFragmentShader(of2("ui/glass/glass"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("GlassParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("PaletteParams", UniformType.UNIFORM_BUFFER)
      .withUniform("SplitParams", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<GlassDrawData> glassDrawDatas = new ArrayList<>(64);
   private final List<BlurDrawBatch> blurDrawBatchs = new ArrayList<>(64);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer4;
   private boolean flag = true;

   private GpuBuffer getUploadedBuffer() {
      if (!this.flag && this.gpuBuffer4 != null) {
         return this.gpuBuffer4;
      }

      this.upload();
      if (!this.flag && this.gpuBuffer4 != null) {
         return this.gpuBuffer4;
      }

      this.closeBuffer();
      MemoryStack memoryStack = MemoryStack.stackPush();

      GpuBuffer gpuBuffer;
      try {
         ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.glassDrawDatas);
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_glass_params", 128, byteBuffer);
         this.flag = false;
         gpuBuffer = this.gpuBuffer4;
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

      return gpuBuffer;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer4 != null && !this.gpuBuffer4.isClosed() && this.gpuBuffer4.size() >= 57344L) {
         return this.gpuBuffer4;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_glass_params", 136, 57344L);
         return this.gpuBuffer4;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   int enqueue(GlassDrawData glassDrawData, BlurDrawBatch blurDrawBatch) {
      int size2 = this.glassDrawDatas.size();
      if (size2 == 448) {
         return -1;
      }

      this.glassDrawDatas.add(glassDrawData);
      this.blurDrawBatchs.add(blurDrawBatch);
      this.flag = true;
      return size2;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   @Override
   public void close() {
      this.glassDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<GlassDrawData> list) {
      int count = Math.max(1, list.size()) * 8 * 4 * 4;
      ByteBuffer byteBuffer = memoryStack.calloc(count);

      for (int index = 0; index < list.size(); index++) {
         GlassDrawData glassDrawData = list.get(index);
         int count2 = index * 8 * 4 * 4;
         byteBuffer.putFloat(count2, glassDrawData.radiusTopLeft());
         byteBuffer.putFloat(count2 + 4, glassDrawData.radiusTopRight());
         byteBuffer.putFloat(count2 + 8, glassDrawData.radiusBottomRight());
         byteBuffer.putFloat(count2 + 12, glassDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count2 + 16, glassDrawData.width());
         byteBuffer.putFloat(count2 + 20, glassDrawData.height());
         byteBuffer.putFloat(count2 + 24, glassDrawData.splitIndex());
         byteBuffer.putFloat(count2 + 28, Math.max(glassDrawData.squirt(), 0.001F));
         byteBuffer.putFloat(count2 + 32, glassDrawData.globalAlpha());
         byteBuffer.putFloat(count2 + 36, glassDrawData.fresnelPower());
         byteBuffer.putFloat(count2 + 40, glassDrawData.baseAlpha());
         byteBuffer.putFloat(count2 + 44, glassDrawData.fresnelMix());
         putColor(byteBuffer, count2 + 48, glassDrawData.fresnelColor());
         byteBuffer.putFloat(count2 + 64, glassDrawData.fresnelInvert() ? 1.0F : 0.0F);
         byteBuffer.putFloat(count2 + 68, glassDrawData.distortStrength());
         byteBuffer.putFloat(count2 + 72, glassDrawData.z());
         byteBuffer.putFloat(count2 + 76, glassDrawData.colorOffset());
         putColor(byteBuffer, count2 + 80, glassDrawData.color());
         putColor(byteBuffer, count2 + 96, glassDrawData.secondColor());
         BlurDrawBatch blurDrawBatch = index < this.blurDrawBatchs.size() ? this.blurDrawBatchs.get(index) : null;
         if (blurDrawBatch != null) {
            byteBuffer.putFloat(count2 + 112, blurDrawBatch.value2);
            byteBuffer.putFloat(count2 + 116, blurDrawBatch.value3);
            byteBuffer.putFloat(count2 + 120, blurDrawBatch.value4);
            byteBuffer.putFloat(count2 + 124, blurDrawBatch.value5);
         }
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.glassDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("GlassParamsArray", gpuBuffer);
         }

         GpuBuffer gpuBuffer2 = ThemePaletteBuffer.getBuffer();
         if (gpuBuffer2 != null) {
            renderPass.setUniform("PaletteParams", gpuBuffer2);
         }

         GpuBuffer gpuBuffer3 = GradientSplitBuffer.getBuffer();
         if (gpuBuffer3 != null) {
            renderPass.setUniform("SplitParams", gpuBuffer3);
         }
      }
   }

   private void closeBuffer() {
      if (this.gpuBuffer4 != null) {
         this.gpuBuffer4.close();
         this.gpuBuffer4 = null;
      }
   }

   public void clear2() {
      this.glassDrawDatas.clear();
      this.blurDrawBatchs.clear();
      this.flag = false;
   }

   public static GlassRenderer getInstance() {
      GlassRenderer currentGlassRenderer = glassRenderer;
      if (currentGlassRenderer == null) {
         synchronized (GlassRenderer.class) {
            currentGlassRenderer = glassRenderer;
            if (currentGlassRenderer == null) {
               currentGlassRenderer = new GlassRenderer();
               glassRenderer = currentGlassRenderer;
            }
         }
      }

      return currentGlassRenderer;
   }

   public void submit(GlassDrawData glassDrawData) {
      this.drawBlur(this.drawContext2, glassDrawData);
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   private static float max2(float value6, float value7, float value8) {
      return Math.max(value7, Math.min(value8, value6));
   }

   public void upload() {
      if (!this.glassDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.glassDrawDatas);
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

   public void drawOnce(DrawContext drawContext, GlassDrawData glassDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(glassDrawData);
      this.endContext();
   }

   private GlassDrawData clampData(GlassDrawData glassDrawData) {
      float value6 = Math.max(0.0F, Math.min(glassDrawData.width(), glassDrawData.height()) * 0.5F);
      float radiusTopLeft2 = max2(glassDrawData.radiusTopLeft(), 0.0F, value6);
      float radiusTopRight2 = max2(glassDrawData.radiusTopRight(), 0.0F, value6);
      float radiusBottomRight2 = max2(glassDrawData.radiusBottomRight(), 0.0F, value6);
      float radiusBottomLeft2 = max2(glassDrawData.radiusBottomLeft(), 0.0F, value6);
      float globalAlpha2 = max2(glassDrawData.globalAlpha(), 0.0F, 1.0F);
      float value7 = Math.max(glassDrawData.fresnelPower(), 0.001F);
      float baseAlpha2 = max2(glassDrawData.baseAlpha(), 0.0F, 1.0F);
      float fresnelMix2 = max2(glassDrawData.fresnelMix(), 0.0F, 1.0F);
      float value8 = Math.max(glassDrawData.squirt(), 0.001F);
      float finite = Float.isFinite(glassDrawData.blurRadius()) ? max2(glassDrawData.blurRadius(), 0.1F, 64.0F) : 0.1F;
      float finite2 = Float.isFinite(glassDrawData.colorOffset()) ? glassDrawData.colorOffset() : 0.0F;
      finite2 -= (float)Math.floor(finite2);
      return radiusTopLeft2 == glassDrawData.radiusTopLeft()
            && radiusTopRight2 == glassDrawData.radiusTopRight()
            && radiusBottomRight2 == glassDrawData.radiusBottomRight()
            && radiusBottomLeft2 == glassDrawData.radiusBottomLeft()
            && globalAlpha2 == glassDrawData.globalAlpha()
            && value7 == glassDrawData.fresnelPower()
            && baseAlpha2 == glassDrawData.baseAlpha()
            && fresnelMix2 == glassDrawData.fresnelMix()
            && value8 == glassDrawData.squirt()
            && finite == glassDrawData.blurRadius()
            && finite2 == glassDrawData.colorOffset()
         ? glassDrawData
         : new GlassDrawData(
               glassDrawData.x(),
               glassDrawData.y(),
               glassDrawData.width(),
               glassDrawData.height(),
               radiusTopLeft2,
               radiusTopRight2,
               radiusBottomRight2,
               radiusBottomLeft2,
               glassDrawData.color(),
               globalAlpha2,
               value7,
               glassDrawData.fresnelColor(),
               baseAlpha2,
               glassDrawData.fresnelInvert(),
               fresnelMix2,
               glassDrawData.distortStrength(),
               value8,
               glassDrawData.z(),
               finite,
               glassDrawData.secondColor(),
               finite2
            )
            .withSplitIndex(glassDrawData.splitIndex());
   }

   public static void shutdown() {
      GlassRenderer currentGlassRenderer = glassRenderer;
      if (currentGlassRenderer != null) {
         currentGlassRenderer.close();
         glassRenderer = null;
      }
   }

   private GlassRenderer() {
   }

   private void drawBlur(DrawContext drawContext, GlassDrawData glassDrawData) {
      if (drawContext != null && glassDrawData != null && glassDrawData.visible()) {
         try {
            GlassDrawData glassDrawData2 = this.clampData(glassDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            BlurDrawBatch blurDrawBatch = new BlurDrawBatch();
            BatchedBlurRenderer.getInstance2()
               .submitTo(
                  drawContext,
                  new BlurDrawData(
                     glassDrawData2.x(),
                     glassDrawData2.y(),
                     glassDrawData2.width(),
                     glassDrawData2.height(),
                     glassDrawData2.radiusTopLeft(),
                     glassDrawData2.radiusTopRight(),
                     glassDrawData2.radiusBottomRight(),
                     glassDrawData2.radiusBottomLeft(),
                     1.0F,
                     glassDrawData2.blurRadius(),
                     -1
                  ),
                  blurDrawBatch
               );
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new GlassRenderState(matrix3x2f, glassDrawData2, ScissorStack.getPeek(), blurDrawBatch));
         } catch (RuntimeException exception) {
         }
      }
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void endContext() {
      this.drawContext2 = null;
   }
}
