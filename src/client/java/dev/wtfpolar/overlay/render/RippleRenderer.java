package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.RippleDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;

public final class RippleRenderer implements AutoCloseable {
   private static volatile RippleRenderer rippleRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/ripple"))
      .withVertexShader(of2("core/ripple"))
      .withFragmentShader(of2("core/ripple"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("RippleParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<RippleDrawData> rippleDrawDatas = new ArrayList<>(128);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<RippleDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(40960, list.size() * 5 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         RippleDrawData rippleDrawData = list.get(index);
         int count = index * 5 * 4 * 4;
         byteBuffer.putFloat(count, rippleDrawData.radiusTopLeft());
         byteBuffer.putFloat(count + 4, rippleDrawData.radiusTopRight());
         byteBuffer.putFloat(count + 8, rippleDrawData.radiusBottomRight());
         byteBuffer.putFloat(count + 12, rippleDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count + 16, rippleDrawData.width());
         byteBuffer.putFloat(count + 20, rippleDrawData.height());
         byteBuffer.putFloat(count + 24, rippleDrawData.smoothness());
         byteBuffer.putFloat(count + 28, rippleDrawData.isTextured() ? 1.0F : 0.0F);
         byteBuffer.putFloat(count + 32, rippleDrawData.centerX());
         byteBuffer.putFloat(count + 36, rippleDrawData.centerY());
         byteBuffer.putFloat(count + 40, rippleDrawData.rippleRadius());
         byteBuffer.putFloat(count + 44, rippleDrawData.rippleSmoothness());
         putColor(byteBuffer, count + 48, rippleDrawData.sourceColor());
         putColor(byteBuffer, count + 64, rippleDrawData.targetColor());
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

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   private void submitTo(DrawContext drawContext, RippleDrawData rippleDrawData) {
      if (drawContext != null && rippleDrawData != null && rippleDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new RippleRenderState(matrix3x2f, rippleDrawData, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 40960L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_ripple_params", 136, 40960L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public void upload() {
      if (!this.rippleDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.rippleDrawDatas);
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

   @Override
   public void close() {
      this.rippleDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   public void submit(RippleDrawData rippleDrawData) {
      this.submitTo(this.drawContext2, rippleDrawData);
   }

   public void clear2() {
      this.rippleDrawDatas.clear();
      this.flag = false;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public static void shutdown() {
      RippleRenderer currentRippleRenderer = rippleRenderer;
      if (currentRippleRenderer != null) {
         currentRippleRenderer.close();
         rippleRenderer = null;
      }
   }

   private RippleRenderer() {
   }

   public static RippleRenderer getInstance() {
      RippleRenderer currentRippleRenderer = rippleRenderer;
      if (currentRippleRenderer == null) {
         synchronized (RippleRenderer.class) {
            currentRippleRenderer = rippleRenderer;
            if (currentRippleRenderer == null) {
               currentRippleRenderer = new RippleRenderer();
               rippleRenderer = currentRippleRenderer;
            }
         }
      }

      return currentRippleRenderer;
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

   int enqueue(RippleDrawData rippleDrawData) {
      int size2 = this.rippleDrawDatas.size();
      if (size2 == 512) {
         return -1;
      }

      this.rippleDrawDatas.add(rippleDrawData);
      this.flag = true;
      return size2;
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.rippleDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("RippleParamsArray", gpuBuffer);
         }
      }
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public void endContext() {
      this.drawContext2 = null;
   }
}
