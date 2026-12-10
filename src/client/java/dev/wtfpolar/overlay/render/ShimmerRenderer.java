package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.ArcDividerDrawData;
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

public final class ShimmerRenderer implements AutoCloseable {
   private static volatile ShimmerRenderer shimmerRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/shimmer"))
      .withVertexShader(of2("core/shimmer"))
      .withFragmentShader(of2("core/shimmer"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("ShimmerParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<ArcDividerDrawData> arcDividerDrawDatas = new ArrayList<>(32);
   private final Map<ShimmerRenderer.ShimmerEntry, ArcDividerRenderState> arcDividerRenderStateByKey = new LinkedHashMap<>(16);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   int enqueue(ArcDividerRenderState arcDividerRenderState) {
      int size2 = this.arcDividerDrawDatas.size();
      if (size2 >= 256) {
         return -1;
      }

      this.arcDividerDrawDatas.add(arcDividerRenderState.shimmer());
      this.flag = true;
      return size2;
   }

   public void upload() {
      if (!this.arcDividerDrawDatas.isEmpty() && this.flag) {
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

   public void submit(ArcDividerDrawData arcDividerDrawData) {
      if (this.drawContext2 != null && arcDividerDrawData != null) {
         try {
            GuiRenderState guiRenderState = ((DrawContextMixin)(Object)this.drawContext2).getGuiRenderState();
            int layerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(this.drawContext2);
            ScreenRect screenRect = ScissorStack.getPeek();
            ShimmerRenderer.ShimmerEntry shimmerEntry = new ShimmerRenderer.ShimmerEntry(guiRenderState, layerSerial, screenRect);
            ArcDividerRenderState arcDividerRenderState = this.arcDividerRenderStateByKey.get(shimmerEntry);
            if (arcDividerRenderState == null) {
               arcDividerRenderState = new ArcDividerRenderState(matrix3x2f, arcDividerDrawData, screenRect);
               this.arcDividerRenderStateByKey.put(shimmerEntry, arcDividerRenderState);
               guiRenderState.addSimpleElement(arcDividerRenderState);
            }
         } catch (RuntimeException exception) {
            OverlayCore.logger().warn("[ShimmerRenderer] submit failed", exception);
         }
      }
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.arcDividerRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public static ShimmerRenderer getInstance() {
      ShimmerRenderer currentShimmerRenderer = shimmerRenderer;
      if (currentShimmerRenderer == null) {
         synchronized (ShimmerRenderer.class) {
            currentShimmerRenderer = shimmerRenderer;
            if (currentShimmerRenderer == null) {
               currentShimmerRenderer = new ShimmerRenderer();
               shimmerRenderer = currentShimmerRenderer;
            }
         }
      }

      return currentShimmerRenderer;
   }

   @Override
   public void close() {
      this.arcDividerDrawDatas.clear();
      this.arcDividerRenderStateByKey.clear();
      this.closeBuffer();
      this.drawContext2 = null;
   }

   public void endContext() {
      this.drawContext2 = null;
      this.arcDividerRenderStateByKey.clear();
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.arcDividerDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("ShimmerParamsArray", gpuBuffer);
         }
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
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
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_shimmer_params", 128, this.writeUniforms(memoryStack));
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

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public static void shutdown() {
      ShimmerRenderer currentShimmerRenderer = shimmerRenderer;
      if (currentShimmerRenderer != null) {
         currentShimmerRenderer.close();
         shimmerRenderer = null;
      }
   }

   private ByteBuffer writeUniforms(MemoryStack memoryStack) {
      ByteBuffer byteBuffer = memoryStack.calloc(4096);

      for (int index = 0; index < this.arcDividerDrawDatas.size(); index++) {
         ArcDividerDrawData arcDividerDrawData = this.arcDividerDrawDatas.get(index);
         int count = index * 4 * 4;
         byteBuffer.putFloat(count, arcDividerDrawData.progress());
         byteBuffer.putFloat(count + 4, arcDividerDrawData.halfWidth());
         byteBuffer.putFloat(count + 8, arcDividerDrawData.intensity());
         byteBuffer.putFloat(count + 12, 0.0F);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 4096L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_shimmer_params", 136, 4096L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private ShimmerRenderer() {
   }

   public void clear2() {
      this.arcDividerDrawDatas.clear();
      this.flag = false;
   }

   private record ShimmerEntry(GuiRenderState state, int layer, ScreenRect scissor) {
   }
}
