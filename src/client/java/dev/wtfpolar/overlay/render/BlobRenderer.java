package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.BlobDrawData;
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

public final class BlobRenderer implements AutoCloseable {
   private static volatile BlobRenderer blobRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/blob"))
      .withVertexShader(of2("core/blob"))
      .withFragmentShader(of2("core/blob"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("BlobParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<BlobDrawData> blobDrawDatas = new ArrayList<>(16);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   public void upload() {
      if (!this.blobDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.blobDrawDatas);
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

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public void clear2() {
      this.blobDrawDatas.clear();
      this.flag = false;
   }

   public void submit(BlobDrawData blobDrawData) {
      this.submitTo(this.drawContext2, blobDrawData);
   }

   private BlobRenderer() {
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   int enqueue(BlobDrawData blobDrawData) {
      int size2 = this.blobDrawDatas.size();
      if (size2 == 128) {
         return -1;
      }

      this.blobDrawDatas.add(blobDrawData);
      this.flag = true;
      return size2;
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

   public static void shutdown() {
      BlobRenderer currentBlobRenderer = blobRenderer;
      if (currentBlobRenderer != null) {
         currentBlobRenderer.close();
         blobRenderer = null;
      }
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.blobDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("BlobParamsArray", gpuBuffer);
         }
      }
   }

   @Override
   public void close() {
      this.blobDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 8192L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_blob_params", 136, 8192L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<BlobDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(8192, list.size() * 4 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         BlobDrawData blobDrawData = list.get(index);
         int count = index * 4 * 4 * 4;
         byteBuffer.putFloat(count, blobDrawData.w());
         byteBuffer.putFloat(count + 4, blobDrawData.h());
         byteBuffer.putFloat(count + 8, blobDrawData.centerX());
         byteBuffer.putFloat(count + 12, blobDrawData.centerY());
         byteBuffer.putFloat(count + 16, blobDrawData.radiusX());
         byteBuffer.putFloat(count + 20, blobDrawData.radiusY());
         byteBuffer.putFloat(count + 24, blobDrawData.falloff());
         byteBuffer.putFloat(count + 28, Math.max(blobDrawData.feather(), 0.001F));
         byteBuffer.putFloat(count + 32, blobDrawData.clipTL());
         byteBuffer.putFloat(count + 36, blobDrawData.clipTR());
         byteBuffer.putFloat(count + 40, blobDrawData.clipBR());
         byteBuffer.putFloat(count + 44, blobDrawData.clipBL());
         putColor(byteBuffer, count + 48, blobDrawData.color());
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private void submitTo(DrawContext drawContext, BlobDrawData blobDrawData) {
      if (drawContext != null && blobDrawData != null && blobDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new BlobRenderState(matrix3x2f, blobDrawData, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   public static BlobRenderer getInstance() {
      BlobRenderer currentBlobRenderer = blobRenderer;
      if (currentBlobRenderer == null) {
         synchronized (BlobRenderer.class) {
            currentBlobRenderer = blobRenderer;
            if (currentBlobRenderer == null) {
               currentBlobRenderer = new BlobRenderer();
               blobRenderer = currentBlobRenderer;
            }
         }
      }

      return currentBlobRenderer;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }
}
