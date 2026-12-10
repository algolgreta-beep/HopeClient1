package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.ShimmerDrawData;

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

public final class ArcDividerRenderer implements AutoCloseable {
   private static volatile ArcDividerRenderer arcDividerRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/arc_divider"))
      .withVertexShader(of2("core/arc_divider"))
      .withFragmentShader(of2("core/arc_divider"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("ArcParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<ShimmerDrawData> shimmerDrawDatas = new ArrayList<>(64);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   public static ArcDividerRenderer getInstance() {
      ArcDividerRenderer currentArcDividerRenderer = arcDividerRenderer;
      if (currentArcDividerRenderer == null) {
         synchronized (ArcDividerRenderer.class) {
            currentArcDividerRenderer = arcDividerRenderer;
            if (currentArcDividerRenderer == null) {
               currentArcDividerRenderer = new ArcDividerRenderer();
               arcDividerRenderer = currentArcDividerRenderer;
            }
         }
      }

      return currentArcDividerRenderer;
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<ShimmerDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(8192, list.size() * 2 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         ShimmerDrawData shimmerDrawData = list.get(index);
         int count = index * 2 * 4 * 4;
         byteBuffer.putFloat(count, shimmerDrawData.halfWidth());
         byteBuffer.putFloat(count + 4, Math.max(shimmerDrawData.lift(), 0.0F));
         byteBuffer.putFloat(count + 8, Math.max(shimmerDrawData.thickness(), 0.5F));
         byteBuffer.putFloat(count + 12, Math.max(shimmerDrawData.feather(), 0.5F));
         putColor(byteBuffer, count + 16, shimmerDrawData.color());
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 8192L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_arc_params", 136, 8192L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public void submit(ShimmerDrawData shimmerDrawData) {
      this.submitTo(this.drawContext2, shimmerDrawData);
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.shimmerDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("ArcParamsArray", gpuBuffer);
         }
      }
   }

   int enqueue(ShimmerDrawData shimmerDrawData) {
      int size2 = this.shimmerDrawDatas.size();
      if (size2 == 256) {
         return -1;
      }

      this.shimmerDrawDatas.add(shimmerDrawData);
      this.flag = true;
      return size2;
   }

   private ArcDividerRenderer() {
   }

   @Override
   public void close() {
      this.shimmerDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   public void upload() {
      if (!this.shimmerDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.shimmerDrawDatas);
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

   private void submitTo(DrawContext drawContext, ShimmerDrawData shimmerDrawData) {
      if (drawContext != null && shimmerDrawData != null && shimmerDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new ShimmerRenderState(matrix3x2f, shimmerDrawData, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   public void clear2() {
      this.shimmerDrawDatas.clear();
      this.flag = false;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public void endContext() {
      this.drawContext2 = null;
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

   public static void shutdown() {
      ArcDividerRenderer currentArcDividerRenderer = arcDividerRenderer;
      if (currentArcDividerRenderer != null) {
         currentArcDividerRenderer.close();
         arcDividerRenderer = null;
      }
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }
}
