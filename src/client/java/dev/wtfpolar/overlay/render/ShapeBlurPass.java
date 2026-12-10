package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.util.BufferAllocator;

final class ShapeBlurPass {
   private static final Map<Float, GpuBuffer> gpuBufferByKey = new HashMap<>();

   static void run(RenderPipeline renderPipeline, Framebuffer framebuffer, GpuTextureView gpuTextureView, GpuSampler gpuSampler, GpuBuffer gpuBuffer) {
      runFull(renderPipeline, framebuffer, gpuTextureView, gpuSampler, 0.0F, gpuBuffer, null);
   }

   private static void runFull(
      RenderPipeline renderPipeline,
      Framebuffer framebuffer,
      GpuTextureView gpuTextureView,
      GpuSampler gpuSampler,
      float value,
      GpuBuffer gpuBuffer,
      int[] intArray
   ) {
      if (renderPipeline != null && framebuffer != null && gpuTextureView != null && gpuSampler != null && framebuffer.getColorAttachmentView() != null) {
         GpuBuffer gpuBuffer2 = getQuadBuffer(value);
         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);

         try (RenderPass renderPass = RenderSystem.getDevice()
               .createCommandEncoder()
               .createRenderPass(
                  () -> "apple_shape_blur_pass", framebuffer.getColorAttachmentView(), intArray == null ? OptionalInt.of(0) : OptionalInt.empty()
               )) {
            renderPass.setPipeline(renderPipeline);
            if (intArray != null) {
               renderPass.enableScissor(intArray[0], intArray[1], intArray[2], intArray[3]);
            }

            renderPass.bindTexture("Sampler0", gpuTextureView, gpuSampler);
            if (gpuBuffer != null) {
               renderPass.setUniform("OverlayBlurRect", gpuBuffer);
            }

            renderPass.setVertexBuffer(0, gpuBuffer2);
            renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
            renderPass.drawIndexed(0, 0, 6, 1);
         }
      }
   }

   static void runWithInts(
      RenderPipeline renderPipeline, Framebuffer framebuffer, GpuTextureView gpuTextureView, GpuSampler gpuSampler, GpuBuffer gpuBuffer, int[] intArray
   ) {
      runFull(renderPipeline, framebuffer, gpuTextureView, gpuSampler, 0.0F, gpuBuffer, intArray);
   }

   static void runWithRadius(RenderPipeline renderPipeline, Framebuffer framebuffer, GpuTextureView gpuTextureView, GpuSampler gpuSampler, float value) {
      runFull(renderPipeline, framebuffer, gpuTextureView, gpuSampler, value, null, null);
   }

   static void runWithRadiusInts(
      RenderPipeline renderPipeline, Framebuffer framebuffer, GpuTextureView gpuTextureView, GpuSampler gpuSampler, float value, int[] intArray
   ) {
      runFull(renderPipeline, framebuffer, gpuTextureView, gpuSampler, value, null, intArray);
   }

   private static GpuBuffer getQuadBuffer(float value) {
      GpuBuffer gpuBuffer = gpuBufferByKey.get(value);
      if (gpuBuffer != null && !gpuBuffer.isClosed()) {
         return gpuBuffer;
      }

      try (BufferAllocator bufferAllocator = new BufferAllocator(4 * OverlayVertexFormats.vertexFormat.getVertexSize())) {
         BufferBuilder bufferBuilder = new BufferBuilder(bufferAllocator, DrawMode.QUADS, OverlayVertexFormats.vertexFormat);
         bufferBuilder.vertex(-1.0F, 1.0F, 0.0F).texture(0.0F, 1.0F).lineWidth(value);
         bufferBuilder.vertex(-1.0F, -1.0F, 0.0F).texture(0.0F, 0.0F).lineWidth(value);
         bufferBuilder.vertex(1.0F, -1.0F, 0.0F).texture(1.0F, 0.0F).lineWidth(value);
         bufferBuilder.vertex(1.0F, 1.0F, 0.0F).texture(1.0F, 1.0F).lineWidth(value);

         try (BuiltBuffer builtBuffer = bufferBuilder.end()) {
            GpuBuffer gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_shape_blur_quad", 32, builtBuffer.getBuffer());
            gpuBufferByKey.put(value, gpuBuffer2);
            return gpuBuffer2;
         }
      }
   }

   private ShapeBlurPass() {
   }

   static ShapeBlurPass.ShapeBlurPassEntry newUniforms() {
      return new ShapeBlurPass.ShapeBlurPassEntry();
   }

   static final class ShapeBlurPassEntry implements AutoCloseable {
      @Override
      public void close() {
         GlStateManager._glBindFramebuffer(36160, 0);
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         if (framebuffer != null) {
            GlStateManager._viewport(0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
         }

         GlStateManager._disableScissorTest();
      }
   }
}
