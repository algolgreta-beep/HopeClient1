package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.CornerBracketDrawData;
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

public final class CornerBracketRenderer implements AutoCloseable {
   private static volatile CornerBracketRenderer cornerBracketRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/corner_bracket"))
      .withVertexShader(of2("core/corner_bracket"))
      .withFragmentShader(of2("core/corner_bracket"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("BracketParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<CornerBracketDrawData> cornerBracketDrawDatas = new ArrayList<>(32);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public static void shutdown() {
      CornerBracketRenderer currentCornerBracketRenderer = cornerBracketRenderer;
      if (currentCornerBracketRenderer != null) {
         currentCornerBracketRenderer.close();
         cornerBracketRenderer = null;
      }
   }

   public void submit(CornerBracketDrawData cornerBracketDrawData) {
      this.submitTo(this.drawContext2, cornerBracketDrawData);
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   private CornerBracketDrawData clampData(CornerBracketDrawData cornerBracketDrawData) {
      float value2 = Math.max(cornerBracketDrawData.size(), 0.0F);
      float radius2 = max2(cornerBracketDrawData.radius(), 0.0F, value2);
      float stroke2 = max2(cornerBracketDrawData.stroke(), 0.0F, radius2 * 2.0F);
      return new CornerBracketDrawData(
         cornerBracketDrawData.x(),
         cornerBracketDrawData.y(),
         value2,
         radius2,
         stroke2,
         Math.max(cornerBracketDrawData.smoothness(), 0.05F),
         cornerBracketDrawData.quadrant() & 3,
         cornerBracketDrawData.color()
      );
   }

   @Override
   public void close() {
      this.cornerBracketDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   public void clear2() {
      this.cornerBracketDrawDatas.clear();
      this.flag = false;
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.cornerBracketDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("BracketParamsArray", gpuBuffer);
         }
      }
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 8192L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_bracket_params", 136, 8192L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private CornerBracketRenderer() {
   }

   public void drawOnce(DrawContext drawContext, CornerBracketDrawData cornerBracketDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(cornerBracketDrawData);
      this.endContext();
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<CornerBracketDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(8192, list.size() * 2 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         CornerBracketDrawData cornerBracketDrawData = list.get(index);
         int count = index * 2 * 4 * 4;
         byteBuffer.putFloat(count, cornerBracketDrawData.size());
         byteBuffer.putFloat(count + 4, cornerBracketDrawData.radius());
         byteBuffer.putFloat(count + 8, cornerBracketDrawData.stroke());
         byteBuffer.putFloat(count + 12, Math.max(cornerBracketDrawData.smoothness(), 0.05F));
         putColor(byteBuffer, count + 16, cornerBracketDrawData.color());
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public void upload() {
      if (!this.cornerBracketDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.cornerBracketDrawDatas);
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

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public static CornerBracketRenderer getInstance() {
      CornerBracketRenderer currentCornerBracketRenderer = cornerBracketRenderer;
      if (currentCornerBracketRenderer == null) {
         synchronized (CornerBracketRenderer.class) {
            currentCornerBracketRenderer = cornerBracketRenderer;
            if (currentCornerBracketRenderer == null) {
               currentCornerBracketRenderer = new CornerBracketRenderer();
               cornerBracketRenderer = currentCornerBracketRenderer;
            }
         }
      }

      return currentCornerBracketRenderer;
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

   int enqueue(CornerBracketDrawData cornerBracketDrawData) {
      int size2 = this.cornerBracketDrawDatas.size();
      if (size2 == 256) {
         return -1;
      }

      this.cornerBracketDrawDatas.add(cornerBracketDrawData);
      this.flag = true;
      return size2;
   }

   private void submitTo(DrawContext drawContext, CornerBracketDrawData cornerBracketDrawData) {
      if (drawContext != null && cornerBracketDrawData != null) {
         try {
            CornerBracketDrawData cornerBracketDrawData2 = this.clampData(cornerBracketDrawData);
            if (!cornerBracketDrawData2.visible()) {
               return;
            }

            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new CornerBracketRenderState(matrix3x2f, cornerBracketDrawData2, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }
}
