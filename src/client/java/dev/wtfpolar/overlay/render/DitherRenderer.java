package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.DitherDrawData;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;

public final class DitherRenderer implements AutoCloseable {
   private static volatile DitherRenderer ditherRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/dither"))
      .withVertexShader(of2("core/dither"))
      .withFragmentShader(of2("core/dither"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("DitherParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<DitherDrawData> ditherDrawDatas = new ArrayList<>(16);
   private final Map<DitherRenderer.DitherEntry, DitherRenderState> ditherRenderStateByKey = new LinkedHashMap<>(8);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   public static void shutdown() {
      DitherRenderer currentDitherRenderer = ditherRenderer;
      if (currentDitherRenderer != null) {
         currentDitherRenderer.close();
         ditherRenderer = null;
      }
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.ditherRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   private ByteBuffer writeUniforms(MemoryStack memoryStack) {
      ByteBuffer byteBuffer = memoryStack.calloc(8192);
      float nanoTime2 = (float)(System.nanoTime() % 1000000000000L) / 1.0E9F;

      for (int index = 0; index < this.ditherDrawDatas.size(); index++) {
         DitherDrawData ditherDrawData = this.ditherDrawDatas.get(index);
         int count = index * 8 * 4;
         byteBuffer.putFloat(count, ditherDrawData.cellSize());
         byteBuffer.putFloat(count + 4, ditherDrawData.width());
         byteBuffer.putFloat(count + 8, ditherDrawData.height());
         byteBuffer.putFloat(count + 12, ditherDrawData.radius());
         byteBuffer.putFloat(count + 16, nanoTime2);
         byteBuffer.putFloat(count + 20, 7.31F);
         byteBuffer.putFloat(count + 24, ditherDrawData.spread());
         byteBuffer.putFloat(count + 28, 0.0F);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public void upload() {
      if (!this.ditherDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeUniforms(memoryStack);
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

   int enqueue(DitherDrawData ditherDrawData) {
      int size2 = this.ditherDrawDatas.size();
      if (size2 >= 256) {
         return -1;
      }

      this.ditherDrawDatas.add(ditherDrawData);
      this.flag = true;
      return size2;
   }

   public void submit(DitherDrawData ditherDrawData) {
      if (this.drawContext2 != null && ditherDrawData != null) {
         try {
            GuiRenderState guiRenderState = ((DrawContextMixin)(Object)this.drawContext2).getGuiRenderState();
            int layerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(this.drawContext2);
            ScreenRect screenRect = ScissorStack.getPeek();
            DitherRenderer.DitherEntry ditherEntry = new DitherRenderer.DitherEntry(guiRenderState, layerSerial, screenRect);
            DitherRenderState ditherRenderState = this.ditherRenderStateByKey.get(ditherEntry);
            if (ditherRenderState == null) {
               ditherRenderState = new DitherRenderState(matrix3x2f, screenRect);
               ditherRenderState.add(ditherDrawData);
               this.ditherRenderStateByKey.put(ditherEntry, ditherRenderState);
               guiRenderState.addSimpleElement(ditherRenderState);
            } else {
               ditherRenderState.add(ditherDrawData);
            }
         } catch (RuntimeException exception) {
            OverlayCore.logger().warn("[DitherRenderer] submit failed", exception);
         }
      }
   }

   public void clear2() {
      this.ditherDrawDatas.clear();
      this.flag = false;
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
      MemoryStack memoryStack = MemoryStack.stackPush();

      GpuBuffer gpuBuffer;
      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_dither_params", 128, this.writeUniforms(memoryStack));
         this.flag = false;
         gpuBuffer = this.gpuBuffer2;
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

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private DitherRenderer() {
   }

   @Override
   public void close() {
      this.ditherDrawDatas.clear();
      this.ditherRenderStateByKey.clear();
      this.closeBuffer();
      this.drawContext2 = null;
   }

   public void endContext() {
      this.drawContext2 = null;
      this.ditherRenderStateByKey.clear();
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 8192L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_dither_params", 136, 8192L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.ditherDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("DitherParamsArray", gpuBuffer);
         }
      }
   }

   public static DitherRenderer getInstance() {
      DitherRenderer currentDitherRenderer = ditherRenderer;
      if (currentDitherRenderer == null) {
         synchronized (DitherRenderer.class) {
            currentDitherRenderer = ditherRenderer;
            if (currentDitherRenderer == null) {
               currentDitherRenderer = new DitherRenderer();
               ditherRenderer = currentDitherRenderer;
            }
         }
      }

      return currentDitherRenderer;
   }

   private record DitherEntry(GuiRenderState state, int layer, ScreenRect scissor) {
   }
}
