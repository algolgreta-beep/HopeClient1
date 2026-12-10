package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.WarpTextDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;

public final class WarpTextRenderer implements AutoCloseable {
   private static volatile WarpTextRenderer warpTextRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/warp_text"))
      .withVertexShader(of2("core/warp_text"))
      .withFragmentShader(of2("core/warp_text"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("WarpTextParams", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .build();
   private final List<WarpTextDrawData> warpTextDrawDatas = new ArrayList<>(2);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.warpTextDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("WarpTextParams", gpuBuffer);
         }
      }
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   private WarpTextRenderer() {
   }

   public void clear2() {
      this.warpTextDrawDatas.clear();
      this.flag = false;
   }

   @Override
   public void close() {
      this.warpTextDrawDatas.clear();
      this.closeBuffer();
      this.drawContext2 = null;
   }

   public void submit(WarpTextDrawData warpTextDrawData) {
      if (this.drawContext2 != null && warpTextDrawData != null && warpTextDrawData.glyphQuads().length != 0) {
         try {
            TextureSetup textureSetup = this.getTextureSetup(warpTextDrawData.atlasTexture());
            if (textureSetup == null) {
               return;
            }

            GuiRenderState guiRenderState = ((DrawContextMixin)(Object)this.drawContext2).getGuiRenderState();
            guiRenderState.addSimpleElement(
               new WarpTextRenderState(GuiScale.guiMatrix(this.drawContext2), textureSetup, ScissorStack.getPeek(), warpTextDrawData)
            );
         } catch (RuntimeException exception) {
            OverlayCore.logger().warn("[WarpTextRenderer] submit failed", exception);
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
      MemoryStack memoryStack = MemoryStack.stackPush();

      GpuBuffer gpuBuffer;
      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_warp_text_params", 128, this.writeUniforms(memoryStack));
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

   public static void shutdown() {
      WarpTextRenderer currentWarpTextRenderer = warpTextRenderer;
      if (currentWarpTextRenderer != null) {
         currentWarpTextRenderer.close();
         warpTextRenderer = null;
      }
   }

   private ByteBuffer writeUniforms(MemoryStack memoryStack) {
      ByteBuffer byteBuffer = memoryStack.calloc(4096);
      float nanoTime2 = (float)(System.nanoTime() % 1000000000000L) / 1.0E9F;

      for (int index = 0; index < this.warpTextDrawDatas.size(); index++) {
         int count = index * 64 * 4 * 4;
         int count2 = Math.min(30, this.warpTextDrawDatas.get(index).glyphQuads().length / 8);
         byteBuffer.putFloat(count, count2);
         byteBuffer.putFloat(count + 4, this.warpTextDrawDatas.get(index).pxRange());
         byteBuffer.putFloat(count + 8, this.warpTextDrawDatas.get(index).influenceRadiusPx());
         byteBuffer.putFloat(count + 12, this.warpTextDrawDatas.get(index).cellPx());
         byteBuffer.putFloat(count + 16, this.warpTextDrawDatas.get(index).mouseLocalX());
         byteBuffer.putFloat(count + 20, this.warpTextDrawDatas.get(index).mouseLocalY());
         byteBuffer.putFloat(count + 24, this.warpTextDrawDatas.get(index).width());
         byteBuffer.putFloat(count + 28, this.warpTextDrawDatas.get(index).height());
         byteBuffer.putFloat(count + 32, nanoTime2);

         for (int index2 = 0; index2 < count2; index2++) {
            int count3 = count + (3 + index2 * 2) * 4 * 4;

            for (int index3 = 0; index3 < 8; index3++) {
               byteBuffer.putFloat(count3 + index3 * 4, this.warpTextDrawDatas.get(index).glyphQuads()[index2 * 8 + index3]);
            }
         }
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   int enqueue(WarpTextDrawData warpTextDrawData) {
      if (this.warpTextDrawDatas.size() >= 4) {
         return -1;
      }

      this.warpTextDrawDatas.add(warpTextDrawData);
      this.flag = true;
      return this.warpTextDrawDatas.size() - 1;
   }

   public static WarpTextRenderer getInstance2() {
      WarpTextRenderer currentWarpTextRenderer = warpTextRenderer;
      if (currentWarpTextRenderer == null) {
         synchronized (WarpTextRenderer.class) {
            currentWarpTextRenderer = warpTextRenderer;
            if (currentWarpTextRenderer == null) {
               currentWarpTextRenderer = new WarpTextRenderer();
               warpTextRenderer = currentWarpTextRenderer;
            }
         }
      }

      return currentWarpTextRenderer;
   }

   public void upload() {
      if (!this.warpTextDrawDatas.isEmpty() && this.flag) {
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

   public void endContext() {
      this.drawContext2 = null;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 4096L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_warp_text_params", 136, 4096L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private TextureSetup getTextureSetup(Identifier identifier) {
      if (MinecraftClient.getInstance() != null && MinecraftClient.getInstance().getTextureManager() != null) {
         AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(identifier);
         return texture != null && texture.getGlTextureView() != null
            ? TextureSetup.of(texture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
            : null;
      } else {
         return null;
      }
   }
}
