package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.SoftGlowDrawData;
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

public final class SoftGlowRenderer implements AutoCloseable {
   private static volatile SoftGlowRenderer softGlowRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/soft_glow"))
      .withVertexShader(of2("core/soft_glow"))
      .withFragmentShader(of2("core/soft_glow"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.LIGHTNING)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("SoftGlowParams", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<SoftGlowDrawData> softGlowDrawDatas = new ArrayList<>(64);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   public static void shutdown() {
      SoftGlowRenderer currentSoftGlowRenderer = softGlowRenderer;
      if (currentSoftGlowRenderer != null) {
         currentSoftGlowRenderer.close();
         softGlowRenderer = null;
      }
   }

   public static SoftGlowRenderer getInstance() {
      SoftGlowRenderer currentSoftGlowRenderer = softGlowRenderer;
      if (currentSoftGlowRenderer == null) {
         synchronized (SoftGlowRenderer.class) {
            currentSoftGlowRenderer = softGlowRenderer;
            if (currentSoftGlowRenderer == null) {
               currentSoftGlowRenderer = new SoftGlowRenderer();
               softGlowRenderer = currentSoftGlowRenderer;
            }
         }
      }

      return currentSoftGlowRenderer;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void clear2() {
      this.softGlowDrawDatas.clear();
      this.flag = false;
   }

   private void submitTo(DrawContext drawContext, SoftGlowDrawData softGlowDrawData) {
      if (drawContext != null && softGlowDrawData != null && softGlowDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new SoftGlowRenderState(matrix3x2f, softGlowDrawData, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<SoftGlowDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(10240, list.size() * 5 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         SoftGlowDrawData softGlowDrawData = list.get(index);
         int count = index * 5 * 4 * 4;
         float value2 = Math.max(softGlowDrawData.width() / 2.0F, 0.0F);
         float value3 = Math.max(softGlowDrawData.height() / 2.0F, 0.0F);
         float value4 = Math.min(value2, value3);
         byteBuffer.putFloat(count, value2);
         byteBuffer.putFloat(count + 4, value3);
         byteBuffer.putFloat(count + 8, softGlowDrawData.pad());
         byteBuffer.putFloat(count + 12, Math.max(softGlowDrawData.softness(), 1.0E-4F));
         byteBuffer.putFloat(count + 16, max2(softGlowDrawData.radiusTopLeft(), 0.0F, value4));
         byteBuffer.putFloat(count + 20, max2(softGlowDrawData.radiusTopRight(), 0.0F, value4));
         byteBuffer.putFloat(count + 24, max2(softGlowDrawData.radiusBottomRight(), 0.0F, value4));
         byteBuffer.putFloat(count + 28, max2(softGlowDrawData.radiusBottomLeft(), 0.0F, value4));
         int color2 = softGlowDrawData.color();
         float value5 = (color2 >>> 24 & 0xFF) / 255.0F * Math.max(softGlowDrawData.intensity(), 0.0F);
         byteBuffer.putFloat(count + 32, (color2 >>> 16 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 36, (color2 >>> 8 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 40, (color2 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count + 44, value5);
         byteBuffer.putFloat(count + 48, softGlowDrawData.dirX());
         byteBuffer.putFloat(count + 52, softGlowDrawData.dirY());
         byteBuffer.putFloat(count + 56, max2(softGlowDrawData.dirStrength(), 0.0F, 1.0F));
         byteBuffer.putFloat(count + 60, softGlowDrawData.mode());
         byteBuffer.putFloat(count + 64, Math.max(softGlowDrawData.falloff(), 0.25F));
         byteBuffer.putFloat(count + 68, 0.0F);
         byteBuffer.putFloat(count + 72, 0.0F);
         byteBuffer.putFloat(count + 76, 0.0F);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private SoftGlowRenderer() {
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.softGlowDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("SoftGlowParams", gpuBuffer);
         }
      }
   }

   public void upload() {
      if (!this.softGlowDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.softGlowDrawDatas);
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

   public void endContext() {
      this.drawContext2 = null;
   }

   @Override
   public void close() {
      this.softGlowDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 10240L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_soft_glow_params", 136, 10240L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public void submit(SoftGlowDrawData softGlowDrawData) {
      this.submitTo(this.drawContext2, softGlowDrawData);
   }

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   int enqueue(SoftGlowDrawData softGlowDrawData) {
      int size2 = this.softGlowDrawDatas.size();
      if (size2 >= 128) {
         return -1;
      }

      this.softGlowDrawDatas.add(softGlowDrawData);
      this.flag = true;
      return size2;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public void drawOnce(DrawContext drawContext, SoftGlowDrawData softGlowDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(softGlowDrawData);
      this.endContext();
   }
}
