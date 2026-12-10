package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.LineDrawData;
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

public final class LineRenderer implements AutoCloseable {
   private static volatile LineRenderer lineRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/line"))
      .withVertexShader(of2("core/line"))
      .withFragmentShader(of2("core/line"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("LineParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<LineDrawData> lineDrawDatas = new ArrayList<>(128);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   @Override
   public void close() {
      this.lineDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.lineDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("LineParamsArray", gpuBuffer);
         }
      }
   }

   public void clear2() {
      this.lineDrawDatas.clear();
      this.flag = false;
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   private LineRenderer() {
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   int enqueue(LineDrawData lineDrawData) {
      int size2 = this.lineDrawDatas.size();
      if (size2 == 2048) {
         return -1;
      }

      this.lineDrawDatas.add(lineDrawData);
      this.flag = true;
      return size2;
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public void submit(LineDrawData lineDrawData) {
      this.submitTo(this.drawContext2, lineDrawData);
   }

   private void submitTo(DrawContext drawContext, LineDrawData lineDrawData) {
      if (drawContext != null && lineDrawData != null && lineDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new LineRenderState(matrix3x2f, lineDrawData, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 65536L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_line_params", 136, 65536L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public static void shutdown() {
      LineRenderer currentLineRenderer = lineRenderer;
      if (currentLineRenderer != null) {
         currentLineRenderer.close();
         lineRenderer = null;
      }
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<LineDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(65536, list.size() * 2 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         LineDrawData lineDrawData = list.get(index);
         int color2 = lineDrawData.color();
         int count = index * 2 * 4 * 4;
         byteBuffer.putFloat(count, (color2 >>> 16 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 4, (color2 >>> 8 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 8, (color2 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 12, (color2 >>> 24 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 16, lineDrawData.length());
         byteBuffer.putFloat(count + 20, lineDrawData.thickness());
         byteBuffer.putFloat(count + 24, lineDrawData.fadeStart());
         byteBuffer.putFloat(count + 28, lineDrawData.fadeEnd());
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public static LineRenderer getInstance() {
      LineRenderer currentLineRenderer = lineRenderer;
      if (currentLineRenderer == null) {
         synchronized (LineRenderer.class) {
            currentLineRenderer = lineRenderer;
            if (currentLineRenderer == null) {
               currentLineRenderer = new LineRenderer();
               lineRenderer = currentLineRenderer;
            }
         }
      }

      return currentLineRenderer;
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

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void upload() {
      if (!this.lineDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.lineDrawDatas);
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
}
