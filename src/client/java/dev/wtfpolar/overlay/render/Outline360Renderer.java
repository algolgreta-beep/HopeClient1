package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.render.Outline360DrawData;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ArcColorSpan;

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

public final class Outline360Renderer implements AutoCloseable {
   private static volatile Outline360Renderer outline360Renderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/outline_360"))
      .withVertexShader(of2("core/outline_360"))
      .withFragmentShader(of2("core/outline_360"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("Outline360ParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("Outline360RangesArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<Outline360DrawData> outline360DrawDatas = new ArrayList<>(64);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   public static void shutdown() {
      Outline360Renderer currentOutline360Renderer = outline360Renderer;
      if (currentOutline360Renderer != null) {
         currentOutline360Renderer.close();
         outline360Renderer = null;
      }
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   private void ensureUploaded() {
      if (this.flag || this.gpuBuffer == null || this.gpuBuffer2 == null) {
         this.upload();
         if (this.flag || this.gpuBuffer == null || this.gpuBuffer2 == null) {
            this.closeBuffers();
            MemoryStack memoryStack = MemoryStack.stackPush();

            try {
               ByteBuffer byteBuffer = memoryStack.calloc(16384);
               ByteBuffer byteBuffer2 = memoryStack.calloc(32768);
               this.writeInstances(byteBuffer, byteBuffer2, this.outline360DrawDatas);
               this.gpuBuffer = RenderSystem.getDevice().createBuffer(() -> "apple_outline_360_params", 128, byteBuffer);
               this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_outline_360_ranges", 128, byteBuffer2);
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
         }
      }
   }

   private boolean buffersReady() {
      boolean closed = this.gpuBuffer != null && !this.gpuBuffer.isClosed() && this.gpuBuffer.size() >= 16384L;
      boolean closed2 = this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 32768L;
      if (closed && closed2) {
         return true;
      }

      this.closeBuffers();

      try {
         this.gpuBuffer = RenderSystem.getDevice().createBuffer(() -> "apple_outline_360_params", 136, 16384L);
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_outline_360_ranges", 136, 32768L);
         return true;
      } catch (RuntimeException exception) {
         this.closeBuffers();
         return false;
      }
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public void clear2() {
      this.outline360DrawDatas.clear();
      this.flag = false;
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.outline360DrawDatas.isEmpty()) {
         this.ensureUploaded();
         if (this.gpuBuffer != null) {
            renderPass.setUniform("Outline360ParamsArray", this.gpuBuffer);
         }

         if (this.gpuBuffer2 != null) {
            renderPass.setUniform("Outline360RangesArray", this.gpuBuffer2);
         }
      }
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   private Outline360DrawData clampData(Outline360DrawData outline360DrawData) {
      float value2 = Math.max(0.0F, Math.min(outline360DrawData.width(), outline360DrawData.height()) * 0.5F);
      float value3 = Math.max(0.0F, Math.min(outline360DrawData.width(), outline360DrawData.height()) * 0.5F);
      return new Outline360DrawData(
         outline360DrawData.x(),
         outline360DrawData.y(),
         outline360DrawData.width(),
         outline360DrawData.height(),
         max2(outline360DrawData.radiusTopLeft(), 0.0F, value2),
         max2(outline360DrawData.radiusTopRight(), 0.0F, value2),
         max2(outline360DrawData.radiusBottomRight(), 0.0F, value2),
         max2(outline360DrawData.radiusBottomLeft(), 0.0F, value2),
         max2(outline360DrawData.thickness(), 0.0F, value3),
         outline360DrawData.defaultColor(),
         Math.max(outline360DrawData.smoothness(), 0.0F),
         Math.max(outline360DrawData.blendDegrees(), 0.0F),
         outline360DrawData.angleOffsetDegrees(),
         outline360DrawData.ranges()
      );
   }

   @Override
   public void close() {
      this.outline360DrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffers();
   }

   private void submitTo(DrawContext drawContext, Outline360DrawData outline360DrawData) {
      if (drawContext != null && outline360DrawData != null && outline360DrawData.visible()) {
         try {
            Outline360DrawData outline360DrawData2 = this.clampData(outline360DrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext).getGuiRenderState().addSimpleElement(new Outline360RenderState(matrix3x2f, outline360DrawData2));
         } catch (RuntimeException exception) {
         }
      }
   }

   public void drawOnce(DrawContext drawContext, Outline360DrawData outline360DrawData) {
      this.setDrawContext2(drawContext);
      this.submit(outline360DrawData);
      this.endContext();
   }

   int enqueue(Outline360DrawData outline360DrawData) {
      int size2 = this.outline360DrawDatas.size();
      if (size2 == 256) {
         return -1;
      }

      this.outline360DrawDatas.add(outline360DrawData);
      this.flag = true;
      return size2;
   }

   public static Outline360Renderer getInstance() {
      Outline360Renderer currentOutline360Renderer = outline360Renderer;
      if (currentOutline360Renderer == null) {
         synchronized (Outline360Renderer.class) {
            currentOutline360Renderer = outline360Renderer;
            if (currentOutline360Renderer == null) {
               currentOutline360Renderer = new Outline360Renderer();
               outline360Renderer = currentOutline360Renderer;
            }
         }
      }

      return currentOutline360Renderer;
   }

   private Outline360Renderer() {
   }

   private void closeBuffers() {
      if (this.gpuBuffer != null) {
         this.gpuBuffer.close();
         this.gpuBuffer = null;
      }

      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   private void writeInstances(ByteBuffer byteBuffer, ByteBuffer byteBuffer2, List<Outline360DrawData> list) {
      int count = 0;

      for (int index = 0; index < list.size(); index++) {
         Outline360DrawData outline360DrawData = list.get(index);
         int count2 = index * 4 * 4 * 4;
         int count3 = Math.min(outline360DrawData.ranges().size(), 1024 - count);
         byteBuffer.putFloat(count2, outline360DrawData.radiusTopLeft());
         byteBuffer.putFloat(count2 + 4, outline360DrawData.radiusTopRight());
         byteBuffer.putFloat(count2 + 8, outline360DrawData.radiusBottomRight());
         byteBuffer.putFloat(count2 + 12, outline360DrawData.radiusBottomLeft());
         byteBuffer.putFloat(count2 + 16, outline360DrawData.width());
         byteBuffer.putFloat(count2 + 20, outline360DrawData.height());
         byteBuffer.putFloat(count2 + 24, outline360DrawData.thickness());
         byteBuffer.putFloat(count2 + 28, outline360DrawData.smoothness());
         putColor(byteBuffer, count2 + 32, outline360DrawData.defaultColor());
         byteBuffer.putFloat(count2 + 48, count);
         byteBuffer.putFloat(count2 + 52, count3);
         byteBuffer.putFloat(count2 + 56, outline360DrawData.blendDegrees());
         byteBuffer.putFloat(count2 + 60, outline360DrawData.angleOffsetDegrees());

         for (int index2 = 0; index2 < count3; index2++) {
            ArcColorSpan arcColorSpan = outline360DrawData.ranges().get(index2);
            int count4 = (count + index2) * 2 * 4 * 4;
            byteBuffer2.putFloat(count4, arcColorSpan.startDegrees());
            byteBuffer2.putFloat(count4 + 4, arcColorSpan.endDegrees());
            byteBuffer2.putFloat(count4 + 8, 0.0F);
            byteBuffer2.putFloat(count4 + 12, 0.0F);
            putColor(byteBuffer2, count4 + 16, arcColorSpan.color());
         }

         count += count3;
      }

      byteBuffer.position(0);
      byteBuffer2.position(0);
   }

   public void submit(Outline360DrawData outline360DrawData) {
      this.submitTo(this.drawContext2, outline360DrawData);
   }

   public void upload() {
      if (!this.outline360DrawDatas.isEmpty() && this.flag) {
         if (this.buffersReady()) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = memoryStack.calloc(16384);
                  ByteBuffer byteBuffer2 = memoryStack.calloc(32768);
                  this.writeInstances(byteBuffer, byteBuffer2, this.outline360DrawDatas);
                  RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.gpuBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
                  RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.gpuBuffer2.slice(0L, byteBuffer2.remaining()), byteBuffer2);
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

   public void endContext() {
      this.drawContext2 = null;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }
}
