package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.CircleDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;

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

public final class CircleRenderer implements AutoCloseable {
   private static volatile CircleRenderer circleRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/circle"))
      .withVertexShader(of2("core/circle"))
      .withFragmentShader(of2("core/circle"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("CircleParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<CircleDrawData> circleDrawDatas = new ArrayList<>(128);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   private CircleDrawData getMax(CircleDrawData circleDrawData) {
      return new CircleDrawData(
         circleDrawData.x(),
         circleDrawData.y(),
         Math.max(circleDrawData.radius(), 0.0F),
         max2(circleDrawData.thickness(), 0.0F, circleDrawData.radius()),
         Math.max(circleDrawData.smoothness(), 0.5F),
         circleDrawData.color()
      );
   }

   int enqueue(CircleDrawData circleDrawData) {
      int size2 = this.circleDrawDatas.size();
      if (size2 == 512) {
         return -1;
      }

      this.circleDrawDatas.add(circleDrawData);
      this.flag = true;
      return size2;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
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

   public void drawOnce(DrawContext drawContext, CircleDrawData circleDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(circleDrawData);
      this.endContext();
   }

   @Override
   public void close() {
      this.circleDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   public static CircleRenderer getInstance() {
      CircleRenderer currentCircleRenderer = circleRenderer;
      if (currentCircleRenderer == null) {
         synchronized (CircleRenderer.class) {
            currentCircleRenderer = circleRenderer;
            if (currentCircleRenderer == null) {
               currentCircleRenderer = new CircleRenderer();
               circleRenderer = currentCircleRenderer;
            }
         }
      }

      return currentCircleRenderer;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 16384L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_circle_params", 136, 16384L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private CircleRenderer() {
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.circleDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("CircleParamsArray", gpuBuffer);
         }
      }
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   private void submitTo(DrawContext drawContext, CircleDrawData circleDrawData) {
      if (drawContext != null && circleDrawData != null && circleDrawData.visible()) {
         try {
            CircleDrawData circleDrawData2 = this.getMax(circleDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new CircleRenderState(matrix3x2f, circleDrawData2, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   public static void shutdown() {
      CircleRenderer currentCircleRenderer = circleRenderer;
      if (currentCircleRenderer != null) {
         currentCircleRenderer.close();
         circleRenderer = null;
      }
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<CircleDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(16384, list.size() * 2 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         CircleDrawData circleDrawData = list.get(index);
         int count = index * 2 * 4 * 4;
         byteBuffer.putFloat(count, circleDrawData.radius());
         byteBuffer.putFloat(count + 4, Math.max(circleDrawData.smoothness(), 0.0F));
         byteBuffer.putFloat(count + 8, circleDrawData.thickness());
         byteBuffer.putFloat(count + 12, 0.0F);
         putColor(byteBuffer, count + 16, circleDrawData.color());
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public void upload() {
      if (!this.circleDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.circleDrawDatas);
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

   public void submit(CircleDrawData circleDrawData) {
      this.submitTo(this.drawContext2, circleDrawData);
   }

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   public void clear2() {
      this.circleDrawDatas.clear();
      this.flag = false;
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }
}
