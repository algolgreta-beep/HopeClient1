package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.GuiEffectsState;
import dev.wtfpolar.overlay.render.BlurDrawData;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.Window;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;

public final class BatchedBlurRenderer implements AutoCloseable {
   private static volatile BatchedBlurRenderer batchedBlurRenderer;
   private static float value = 0.55F;
   private static float value6 = 0.65F;
   private static float value7 = 0.78F;
   private static float max2;
   public static final RenderPipeline value8 = RenderPipeline.builder()
      .withLocation(of2("pipeline/batched_blur"))
      .withVertexShader(of2("ui/batched_blur/batched_blur"))
      .withFragmentShader(of2("ui/batched_blur/batched_blur"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("BlurParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline value9 = RenderPipeline.builder()
      .withLocation(of2("pipeline/kawase_down"))
      .withVertexShader(of2("ui/kawase/down"))
      .withFragmentShader(of2("ui/kawase/down"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline value10 = RenderPipeline.builder()
      .withLocation(of2("pipeline/kawase_up"))
      .withVertexShader(of2("ui/kawase/down"))
      .withFragmentShader(of2("ui/kawase/up"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline value11 = RenderPipeline.builder()
      .withLocation(of2("pipeline/gaussian_blur"))
      .withVertexShader(of2("ui/kawase/down"))
      .withFragmentShader(of2("ui/kawase/gaussian"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<BatchedBlurRenderer.BatchedBlurEntry3> batchedBlurEntry3s = new ArrayList<>(32);
   private final List<BatchedBlurRenderer.BatchedBlurEntry> batchedBlurEntrys = new ArrayList<>(32);
   private DrawContext drawContext2;
   private final BatchedBlurRenderer.BatchedBlurEntry2 batchedBlurEntry2 = new BatchedBlurRenderer.BatchedBlurEntry2("apple_blur_result");
   private final BatchedBlurRenderer.BatchedBlurEntry2 batchedBlurEntry22 = new BatchedBlurRenderer.BatchedBlurEntry2("apple_blur_scratch");
   private final SimpleFramebuffer[] simpleFramebuffers = new SimpleFramebuffer[4];
   private final SimpleFramebuffer[] simpleFramebuffers2 = new SimpleFramebuffer[4];
   private SimpleFramebuffer simpleFramebuffer6;
   private long time;
   private long time2;
   private boolean flag;
   private boolean flag2;
   private boolean flag3 = true;
   private long time3;
   private long time4;
   private long nanoTime2;
   private long time5;
   private SimpleFramebuffer simpleFramebuffer7;
   private boolean flag4;
   private float value12;
   private SimpleFramebuffer simpleFramebuffer8;
   private boolean flag5;
   private float value13;
   private int max3;
   private SimpleFramebuffer simpleFramebuffer9;
   private SimpleFramebuffer simpleFramebuffer10;
   private SimpleFramebuffer simpleFramebuffer11;
   private GpuBuffer gpuBuffer3;
   private GpuBuffer gpuBuffer4;
   private GpuBuffer gpuBuffer5;
   private boolean flag6;
   private boolean flag7;
   private boolean flag8;
   private boolean flag9 = true;
   private int count;

   private void submitBlur(DrawContext drawContext, BlurDrawData newBlurDrawData) {
      if (newBlurDrawData != null && newBlurDrawData.visible()) {
         if (drawContext != null) {
            try {
               BlurDrawData currentBlurDrawData = this.clampRadii(newBlurDrawData);
               Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
               ScreenRect screenRect = ScissorStack.getPeek();
               BlurDrawBatch currentBlurDrawBatch = new BlurDrawBatch();
               this.batchedBlurEntry3s.add(new BatchedBlurRenderer.BatchedBlurEntry3(currentBlurDrawData, matrix3x2f, screenRect, currentBlurDrawBatch, false));
               ((DrawContextMixin)drawContext).getGuiRenderState().addSimpleElement(new BlurRenderState(matrix3x2f, currentBlurDrawData, screenRect, currentBlurDrawBatch));
            } catch (RuntimeException exception) {
            }
         }
      }
   }

   public void submitBlurBatch(BlurDrawData newBlurDrawData) {
      DrawContext drawContext = this.drawContext2;
      if (newBlurDrawData != null && newBlurDrawData.visible() && drawContext != null) {
         try {
            BlurDrawData currentBlurDrawData = this.clampRadii(newBlurDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ScreenRect screenRect = ScissorStack.getPeek();
            BlurDrawBatch currentBlurDrawBatch = new BlurDrawBatch();
            this.batchedBlurEntry3s.add(new BatchedBlurRenderer.BatchedBlurEntry3(currentBlurDrawData, matrix3x2f, screenRect, currentBlurDrawBatch, false, true));
            ((DrawContextMixin)drawContext).getGuiRenderState().addSimpleElement(new BlurRenderState(matrix3x2f, currentBlurDrawData, screenRect, currentBlurDrawBatch));
         } catch (RuntimeException exception) {
         }
      }
   }

   private static int max4(int count4, int count5, int count6) {
      return Math.max(count5, Math.min(count6, count4));
   }

   private void closeBuffer() {
      if (this.gpuBuffer4 != null) {
         this.gpuBuffer4.close();
         this.gpuBuffer4 = null;
      }
   }

   private static int alignUp(int count4, int count5) {
      return -Math.floorDiv(-count4, count5) * count5;
   }

   private void runDownsample(
      int count4, Framebuffer framebuffer, SimpleFramebuffer simpleFramebuffer, BatchedBlurRenderer.BatchedBlurEntry5 batchedBlurEntry52, float value14
   ) {
      if (simpleFramebuffer != null && batchedBlurEntry52 != null) {
         int count5 = this.count > 0 ? this.count : this.passCount(value14);
         this.flag8 = count4 == 65 || count4 == 66;
         this.renderBlur(simpleFramebuffer.textureWidth, simpleFramebuffer.textureHeight, count5);
         SimpleFramebuffer[] simpleFramebufferArray = this.simpleFramebuffers;
         SimpleFramebuffer[] simpleFramebufferArray2 = this.simpleFramebuffers2;
         float value15 = 1.0F;
         GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         GpuTextureView gpuTextureView = framebuffer.getColorAttachmentView();
         int count6 = framebuffer.textureWidth;
         int count7 = framebuffer.textureHeight;
         float x2 = (float)batchedBlurEntry52.x() / Math.max(framebuffer.textureWidth, 1);
         float y2 = (float)batchedBlurEntry52.y() / Math.max(framebuffer.textureHeight, 1);
         float width2 = (float)batchedBlurEntry52.width() / Math.max(framebuffer.textureWidth, 1);
         float height2 = (float)batchedBlurEntry52.height() / Math.max(framebuffer.textureHeight, 1);

         for (int index = 0; index < count5; index++) {
            SimpleFramebuffer simpleFramebuffer2 = simpleFramebufferArray[index];
            this.blitPass(
               value9,
               gpuTextureView,
               count6,
               count7,
               simpleFramebuffer2,
               value15,
               x2,
               y2,
               width2,
               height2,
               gpuSampler
            );
            gpuTextureView = simpleFramebuffer2.getColorAttachmentView();
            count6 = simpleFramebuffer2.textureWidth;
            count7 = simpleFramebuffer2.textureHeight;
            x2 = 0.0F;
            y2 = 0.0F;
            width2 = 1.0F;
            height2 = 1.0F;
         }

         SimpleFramebuffer simpleFramebuffer3 = simpleFramebufferArray[count5 - 1];
         SimpleFramebuffer simpleFramebuffer4 = this.simpleFramebuffer6;
         if (simpleFramebuffer3 != null && simpleFramebuffer4 != null && simpleFramebuffer4.getColorAttachmentView() != null) {
            float value16 = value14 * 0.5F * (Math.max(framebuffer.textureHeight, 1) / 1080.0F);
            float value17 = value16 * ((float)simpleFramebuffer3.textureHeight / Math.max(batchedBlurEntry52.height(), 1));
            value17 = max5(value17, 0.6F, 12.0F);
            int count8 = Math.min(31, Math.max(2, (int)Math.ceil(value17 * 3.0F)));
            boolean flag12 = count4 == 66;
            this.blurPass(
               simpleFramebuffer3.getColorAttachmentView(),
               simpleFramebuffer4.getColorAttachmentView(),
               1.0F / Math.max(simpleFramebuffer3.textureWidth, 1),
               0.0F,
               value17,
               count8,
               1.0F,
               1.0F,
               0.0F,
               gpuSampler
            );
            this.blurPass(
               simpleFramebuffer4.getColorAttachmentView(),
               simpleFramebuffer3.getColorAttachmentView(),
               0.0F,
               1.0F / Math.max(simpleFramebuffer3.textureHeight, 1),
               value17,
               count8,
               flag12 ? 1.25F : 1.0F,
               flag12 ? 1.0F : 1.0F,
               flag12 ? 0.78F : 0.0F,
               gpuSampler
            );
            gpuTextureView = simpleFramebuffer3.getColorAttachmentView();
            count6 = simpleFramebuffer3.textureWidth;
            count7 = simpleFramebuffer3.textureHeight;
         }

         for (int index2 = count5 - 2; index2 >= 0; index2--) {
            SimpleFramebuffer simpleFramebuffer5 = simpleFramebufferArray2[index2];
            this.blitPass(value10, gpuTextureView, count6, count7, simpleFramebuffer5, value15, 0.0F, 0.0F, 1.0F, 1.0F, gpuSampler);
            gpuTextureView = simpleFramebuffer5.getColorAttachmentView();
            count6 = simpleFramebuffer5.textureWidth;
            count7 = simpleFramebuffer5.textureHeight;
         }

         this.blitPass(value10, gpuTextureView, count6, count7, simpleFramebuffer, value15, 0.0F, 0.0F, 1.0F, 1.0F, gpuSampler);
      }
   }

   private SimpleFramebuffer ensureQuarterTarget(int count4, int count5) {
      int count6 = Math.max(Math.round(count4 * 0.25F), 1);
      int count7 = Math.max(Math.round(count5 * 0.25F), 1);
      this.simpleFramebuffer10 = this.resizeTarget(this.simpleFramebuffer10, "apple_blur_stratum_heavy", count6, count7);
      return this.simpleFramebuffer10;
   }

   public void flushPending() {
      if (!this.batchedBlurEntry3s.isEmpty()) {
         MinecraftClient minecraftClient = MinecraftClient.getInstance();
         Framebuffer framebuffer = minecraftClient == null ? null : minecraftClient.getFramebuffer();
         if (framebuffer != null && framebuffer.getColorAttachment() != null) {
            this.count = this.passCount(0.0F);
            long nanoTime3 = System.nanoTime();
            long time8 = ++this.time;
            GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            this.flag4 = false;
            this.flag5 = false;
            float value14 = -1.0F;
            float value15 = -1.0F;

            for (BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry3 : this.batchedBlurEntry3s) {
               if (batchedBlurEntry3.isFlag10()) {
                  if (batchedBlurEntry3.getCount3() == 0) {
                     value14 = Math.max(value14, batchedBlurEntry3.getBlurDrawData().blurRadius());
                  } else {
                     value15 = Math.max(value15, batchedBlurEntry3.getBlurDrawData().blurRadius());
                  }
               }
            }

            if (value14 >= 0.0F) {
               float value16 = this.downscaleFor(value14, framebuffer.textureWidth, framebuffer.textureHeight);
               int batchedBlurEntry3 = Math.max(Math.round(framebuffer.textureWidth * value16), 1);
               int batchedBlurEntry32 = Math.max(Math.round(framebuffer.textureHeight * value16), 1);
               this.simpleFramebuffer7 = this.resizeTarget(this.simpleFramebuffer7, "apple_blur_global", batchedBlurEntry3, batchedBlurEntry32);
               this.time3 = nanoTime3;
               if (this.simpleFramebuffer7 != null && this.simpleFramebuffer7.getColorAttachmentView() != null) {
                  this.flag4 = true;
                  this.value12 = value14;
                  TextureSetup textureSetup = TextureSetup.of(this.simpleFramebuffer7.getColorAttachmentView(), gpuSampler);

                  for (BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry34 : this.batchedBlurEntry3s) {
                     if (batchedBlurEntry34.isFlag10() && batchedBlurEntry34.getCount3() == 0) {
                        BlurDrawBatch currentBlurDrawBatch = batchedBlurEntry34.getBlurDrawBatch();
                        currentBlurDrawBatch.value2 = 0.0F;
                        currentBlurDrawBatch.value3 = 0.0F;
                        currentBlurDrawBatch.value4 = framebuffer.textureWidth;
                        currentBlurDrawBatch.value5 = framebuffer.textureHeight;
                        currentBlurDrawBatch.textureSetup4 = textureSetup;
                     }
                  }

                  this.flag6 = true;
               }
            }

            if (value15 >= 0.0F) {
               float value16 = this.downscaleFor(value15, framebuffer.textureWidth, framebuffer.textureHeight);
               int batchedBlurEntry3 = Math.max(Math.round(framebuffer.textureWidth * value16), 1);
               int batchedBlurEntry32 = Math.max(Math.round(framebuffer.textureHeight * value16), 1);
               this.simpleFramebuffer8 = this.resizeTarget(this.simpleFramebuffer8, "apple_blur_global2", batchedBlurEntry3, batchedBlurEntry32);
               this.time4 = nanoTime3;
               if (this.simpleFramebuffer8 != null && this.simpleFramebuffer8.getColorAttachmentView() != null) {
                  this.flag5 = true;
                  this.value13 = value15;
                  TextureSetup textureSetup2 = TextureSetup.of(this.simpleFramebuffer8.getColorAttachmentView(), gpuSampler);

                  for (BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry34 : this.batchedBlurEntry3s) {
                     if (batchedBlurEntry34.isFlag10() && batchedBlurEntry34.getCount3() == 1) {
                        BlurDrawBatch currentBlurDrawBatch2 = batchedBlurEntry34.getBlurDrawBatch();
                        currentBlurDrawBatch2.value2 = 0.0F;
                        currentBlurDrawBatch2.value3 = 0.0F;
                        currentBlurDrawBatch2.value4 = framebuffer.textureWidth;
                        currentBlurDrawBatch2.value5 = framebuffer.textureHeight;
                        currentBlurDrawBatch2.textureSetup4 = textureSetup2;
                     }
                  }

                  this.flag6 = true;
               }
            }

            boolean value16 = false;

            for (BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry32 : this.batchedBlurEntry3s) {
               if (batchedBlurEntry32.isFlag11()) {
                  value16 = true;
                  break;
               }
            }

            if (value16) {
               SimpleFramebuffer simpleFramebuffer = this.ensureQuarterTarget(framebuffer.textureWidth, framebuffer.textureHeight);
               this.time5 = nanoTime3;
               if (simpleFramebuffer != null && simpleFramebuffer.getColorAttachmentView() != null) {
                  this.flag7 = true;
                  TextureSetup textureSetup3 = TextureSetup.of(simpleFramebuffer.getColorAttachmentView(), gpuSampler);

                  for (BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry33 : this.batchedBlurEntry3s) {
                     if (batchedBlurEntry33.isFlag11()) {
                        BlurDrawBatch currentBlurDrawBatch3 = batchedBlurEntry33.getBlurDrawBatch();
                        currentBlurDrawBatch3.value2 = 0.0F;
                        currentBlurDrawBatch3.value3 = 0.0F;
                        currentBlurDrawBatch3.value4 = framebuffer.textureWidth;
                        currentBlurDrawBatch3.value5 = framebuffer.textureHeight;
                        currentBlurDrawBatch3.textureSetup4 = textureSetup3;
                     }
                  }

                  this.flag6 = true;
               }
            }

            for (int index = 0; index < this.batchedBlurEntry3s.size() && index < 64; index++) {
               BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry32 = this.batchedBlurEntry3s.get(index);
               if (!batchedBlurEntry32.isFlag10() && !batchedBlurEntry32.isFlag11()) {
                  BlurDrawBatch currentBlurDrawBatch4 = batchedBlurEntry32.getBlurDrawBatch();
                  BatchedBlurRenderer.BatchedBlurEntry5 batchedBlurEntry33 = this.buildPlan(batchedBlurEntry32, minecraftClient, framebuffer);
                  if (batchedBlurEntry33 != null) {
                     float batchedBlurEntry34 = this.downscaleFor(batchedBlurEntry32.getBlurDrawData().blurRadius(), batchedBlurEntry33.width(), batchedBlurEntry33.height());
                     int count4 = Math.max(Math.round(batchedBlurEntry33.width() * batchedBlurEntry34), 1);
                     int count5 = Math.max(Math.round(batchedBlurEntry33.height() * batchedBlurEntry34), 1);
                     SimpleFramebuffer simpleFramebuffer2 = this.batchedBlurEntry2.acquireTarget(count4, count5, time8, nanoTime3);
                     if (simpleFramebuffer2 != null && simpleFramebuffer2.getColorAttachmentView() != null) {
                        batchedBlurEntry32.setSimpleFramebuffer12(simpleFramebuffer2);
                        batchedBlurEntry32.setBatchedBlurEntry5(batchedBlurEntry33);
                        currentBlurDrawBatch4.value2 = batchedBlurEntry33.x();
                        currentBlurDrawBatch4.value3 = batchedBlurEntry33.y();
                        currentBlurDrawBatch4.value4 = batchedBlurEntry33.width();
                        currentBlurDrawBatch4.value5 = batchedBlurEntry33.height();
                        currentBlurDrawBatch4.textureSetup4 = TextureSetup.of(simpleFramebuffer2.getColorAttachmentView(), gpuSampler);
                        this.flag6 = true;
                     }
                  }
               }
            }
         } else {
            this.batchedBlurEntry3s.clear();
         }
      }
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer4 != null && !this.gpuBuffer4.isClosed() && this.gpuBuffer4.size() >= 24576L) {
         return this.gpuBuffer4;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_blur_params", 136, 24576L);
         return this.gpuBuffer4;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private void blitPass(
      RenderPipeline renderPipeline,
      GpuTextureView gpuTextureView,
      int count4,
      int count5,
      SimpleFramebuffer simpleFramebuffer,
      float value14,
      float value15,
      float value16,
      float value17,
      float value18,
      GpuSampler gpuSampler
   ) {
      if (simpleFramebuffer != null) {
         this.runPass(
            renderPipeline,
            gpuTextureView,
            count4,
            count5,
            simpleFramebuffer.getColorAttachmentView(),
            value14,
            value15,
            value16,
            value17,
            value18,
            gpuSampler,
            true,
            1.0F
         );
      }
   }

   private BlurDrawData clampRadii(BlurDrawData newBlurDrawData) {
      float value14 = Math.max(0.0F, Math.min(newBlurDrawData.width(), newBlurDrawData.height()) * 0.5F);
      float radiusTopLeft2 = max5(newBlurDrawData.radiusTopLeft(), 0.0F, value14);
      float radiusTopRight2 = max5(newBlurDrawData.radiusTopRight(), 0.0F, value14);
      float radiusBottomRight2 = max5(newBlurDrawData.radiusBottomRight(), 0.0F, value14);
      float radiusBottomLeft2 = max5(newBlurDrawData.radiusBottomLeft(), 0.0F, value14);
      float value15 = Math.max(0.0F, newBlurDrawData.smoothness());
      float value16 = Math.max(0.0F, newBlurDrawData.blurRadius());
      return radiusTopLeft2 == newBlurDrawData.radiusTopLeft()
            && radiusTopRight2 == newBlurDrawData.radiusTopRight()
            && radiusBottomRight2 == newBlurDrawData.radiusBottomRight()
            && radiusBottomLeft2 == newBlurDrawData.radiusBottomLeft()
            && value15 == newBlurDrawData.smoothness()
            && value16 == newBlurDrawData.blurRadius()
         ? newBlurDrawData
         : new BlurDrawData(
            newBlurDrawData.x(),
            newBlurDrawData.y(),
            newBlurDrawData.width(),
            newBlurDrawData.height(),
            radiusTopLeft2,
            radiusTopRight2,
            radiusBottomRight2,
            radiusBottomLeft2,
            value15,
            value16,
            newBlurDrawData.colorTopLeft(),
            newBlurDrawData.colorTopRight(),
            newBlurDrawData.colorBottomRight(),
            newBlurDrawData.colorBottomLeft()
         );
   }

   public void captureScene() {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      Framebuffer framebuffer = minecraftClient == null ? null : minecraftClient.getFramebuffer();
      if (framebuffer != null
         && framebuffer.getColorAttachmentView() != null
         && this.flag7
         && this.simpleFramebuffer10 != null
         && this.simpleFramebuffer10.getColorAttachmentView() != null) {
         if (this.flag3) {
            this.flag3 = false;
            this.runDownsample(
               66, framebuffer, this.simpleFramebuffer10, new BatchedBlurRenderer.BatchedBlurEntry5(0, 0, framebuffer.textureWidth, framebuffer.textureHeight), 72.0F
            );
         }
      }
   }

   public void invalidateCache() {
      this.updateCacheState(Integer.MAX_VALUE, 0);
   }

   public void upload() {
      if (!this.batchedBlurEntrys.isEmpty() && this.flag9) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.batchedBlurEntrys);
                  RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
                  this.flag9 = false;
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
               this.flag9 = true;
            }
         }
      }
   }

   public void drawOnce(DrawContext drawContext, BlurDrawData newBlurDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(newBlurDrawData);
      this.endContext();
   }

   private static float max5(float value14, float value15, float value16) {
      return Math.max(value15, Math.min(value16, value14));
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   private BatchedBlurRenderer.BatchedBlurEntry5 buildPlan(BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry3, MinecraftClient minecraftClient, Framebuffer framebuffer) {
      Window window = minecraftClient.getWindow();
      int count4 = Math.max(window.getScaledWidth(), 1);
      int count5 = Math.max(window.getScaledHeight(), 1);
      float value14 = (float)framebuffer.textureWidth / count4;
      float value15 = (float)framebuffer.textureHeight / count5;
      BlurDrawData currentBlurDrawData = batchedBlurEntry3.getBlurDrawData();
      float value16 = GuiScale.toScaled(Math.max(16.0F, currentBlurDrawData.blurRadius() * 2.0F));
      ScreenRect screenRect = new ScreenRect(
            Math.round(currentBlurDrawData.x()), Math.round(currentBlurDrawData.y()), Math.round(currentBlurDrawData.width()), Math.round(currentBlurDrawData.height())
         )
         .transformEachVertex(batchedBlurEntry3.getMatrix3x2f2());
      if (batchedBlurEntry3.getScreenRect2() != null) {
         screenRect = batchedBlurEntry3.getScreenRect2().intersection(screenRect);
         if (screenRect == null) {
            return null;
         }
      }

      float left = max5(screenRect.getLeft() - value16, 0.0F, count4);
      float top = max5(screenRect.getTop() - value16, 0.0F, count5);
      float right = max5(screenRect.getRight() + value16, left + 1.0F, count4);
      float bottom = max5(screenRect.getBottom() + value16, top + 1.0F, count5);
      int count6 = 64;
      int count7 = max4(alignDown((int)Math.floor(left * value14), count6), 0, framebuffer.textureWidth - 1);
      int count8 = max4(alignUp((int)Math.ceil(right * value14), count6), count7 + 1, framebuffer.textureWidth);
      int count9 = max4(alignDown((int)Math.floor((count5 - bottom) * value15), count6), 0, framebuffer.textureHeight - 1);
      int count10 = max4(
         alignUp((int)Math.ceil((count5 - top) * value15), count6), count9 + 1, framebuffer.textureHeight
      );
      int count11 = Math.max(count8 - count7, 1);
      int count12 = Math.max(count10 - count9, 1);
      return new BatchedBlurRenderer.BatchedBlurEntry5(count7, count9, count11, count12);
   }

   private void renderBlur(int count4, int count5, int count6) {
      long time8 = ++this.time2;
      long nanoTime3 = System.nanoTime();
      int count7 = Math.max(count4, 1);
      int count8 = Math.max(count5, 1);
      int count9 = count7;
      int count10 = count8;
      Arrays.fill(this.simpleFramebuffers, null);
      Arrays.fill(this.simpleFramebuffers2, null);

      for (int index = 0; index < count6; index++) {
         this.simpleFramebuffers[index] = this.batchedBlurEntry22.acquireTarget(count7, count8, time8, nanoTime3);
         if (index < count6 - 1) {
            this.simpleFramebuffers2[index] = this.batchedBlurEntry22.acquireTarget(count7, count8, time8, nanoTime3);
         }

         count9 = count7;
         count10 = count8;
         count7 = Math.max(count7 / 2, 1);
         count8 = Math.max(count8 / 2, 1);
      }

      this.simpleFramebuffer6 = this.batchedBlurEntry22.acquireTarget(count9, count10, time8, nanoTime3);
   }

   public void resetFrame() {
      this.batchedBlurEntrys.clear();
      this.flag = false;
      this.flag2 = false;
      this.flag3 = true;
      this.evictPools(System.nanoTime());
      this.flag6 = false;
      this.flag7 = false;
      this.flag5 = false;
      this.max3 = 0;
      this.flag9 = false;
      this.count = 0;
   }

   private GpuBuffer ensureUniformBuffer() {
      if (this.gpuBuffer5 == null || this.gpuBuffer5.isClosed() || this.gpuBuffer5.size() < 64L) {
         this.closeBuffer2();
         this.gpuBuffer5 = RenderSystem.getDevice().createBuffer(() -> "apple_kawase_params", 136, 64L);
      }

      return this.gpuBuffer5;
   }

   @Override
   public void close() {
      this.batchedBlurEntry3s.clear();
      this.batchedBlurEntrys.clear();
      this.drawContext2 = null;
      this.flag6 = false;
      this.closeBuffer();
      this.closeBuffer2();
      this.batchedBlurEntry2.closeAll();
      this.batchedBlurEntry22.closeAll();
      Arrays.fill(this.simpleFramebuffers, null);
      Arrays.fill(this.simpleFramebuffers2, null);
      this.simpleFramebuffer6 = null;
      if (this.simpleFramebuffer7 != null) {
         this.simpleFramebuffer7.delete();
         this.simpleFramebuffer7 = null;
      }

      if (this.simpleFramebuffer8 != null) {
         this.simpleFramebuffer8.delete();
         this.simpleFramebuffer8 = null;
      }

      if (this.simpleFramebuffer9 != null) {
         this.simpleFramebuffer9.delete();
         this.simpleFramebuffer9 = null;
      }

      if (this.simpleFramebuffer10 != null) {
         this.simpleFramebuffer10.delete();
         this.simpleFramebuffer10 = null;
      }

      if (this.simpleFramebuffer11 != null) {
         this.simpleFramebuffer11.delete();
         this.simpleFramebuffer11 = null;
      }

      this.flag4 = false;
      if (this.gpuBuffer3 != null) {
         this.gpuBuffer3.close();
         this.gpuBuffer3 = null;
      }
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.batchedBlurEntrys.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("BlurParamsArray", gpuBuffer);
         }
      }
   }

   private GpuBuffer getQuadBuffer() {
      if (this.gpuBuffer3 != null) {
         return this.gpuBuffer3;
      }

      try (
         BufferAllocator bufferAllocator = new BufferAllocator(4 * VertexFormats.POSITION.getVertexSize());
         BuiltBuffer builtBuffer = this.buildQuad(bufferAllocator);
      ) {
         this.gpuBuffer3 = RenderSystem.getDevice().createBuffer(() -> "apple_blur_fullscreen_quad", 32, builtBuffer.getBuffer());
         return this.gpuBuffer3;
      }
   }

   private void closeBuffer2() {
      if (this.gpuBuffer5 != null) {
         this.gpuBuffer5.close();
         this.gpuBuffer5 = null;
      }
   }

   public static void setIntensity(float value14) {
      max2 = Math.max(0.0F, Math.min(1.0F, value14));
   }

   private void runPass(
      RenderPipeline renderPipeline,
      GpuTextureView gpuTextureView,
      int count4,
      int count5,
      GpuTextureView gpuTextureView2,
      float value14,
      float value15,
      float value16,
      float value17,
      float value18,
      GpuSampler gpuSampler,
      boolean flag12,
      float value19
   ) {
      if (gpuTextureView != null && gpuTextureView2 != null) {
         GpuBuffer gpuBuffer = this.getQuadBuffer();
         if (gpuBuffer != null) {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);
            MemoryStack memoryStack = MemoryStack.stackPush();

            label91: {
               try {
                  ByteBuffer byteBuffer = memoryStack.calloc(64);
                  byteBuffer.putFloat(0, value15);
                  byteBuffer.putFloat(4, value16);
                  byteBuffer.putFloat(8, value17);
                  byteBuffer.putFloat(12, value18);
                  byteBuffer.putFloat(16, value14 / Math.max(count4, 1));
                  byteBuffer.putFloat(20, value14 / Math.max(count5, 1));
                  float value20 = max2 * 0.97F;
                  byteBuffer.putFloat(32, this.flag8 ? value20 : value);
                  byteBuffer.putFloat(36, this.flag8 ? value20 : value6);
                  byteBuffer.putFloat(40, this.flag8 ? value20 : value7);
                  byteBuffer.putFloat(44, value19);
                  byteBuffer.position(0);
                  GpuBuffer gpuBuffer2 = this.ensureUniformBuffer();
                  if (gpuBuffer2 == null) {
                     break label91;
                  }

                  commandEncoder.writeToBuffer(gpuBuffer2.slice(0L, 64L), byteBuffer);

                  try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "apple_kawase_blur", gpuTextureView2, flag12 ? OptionalInt.of(0) : OptionalInt.empty(), null, OptionalDouble.empty()
                     )) {
                     renderPass.setPipeline(renderPipeline);
                     renderPass.bindTexture("Sampler0", gpuTextureView, gpuSampler);
                     renderPass.setUniform("KawaseParams", gpuBuffer2);
                     renderPass.setVertexBuffer(0, gpuBuffer);
                     renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                     renderPass.drawIndexed(0, 0, 6, 1);
                  }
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

               return;
            }

            if (memoryStack != null) {
               memoryStack.close();
            }
         }
      }
   }

   public void updateCacheState(int count4, int count5) {
      boolean flag12 = count5 > count4 && (GuiEffectsState.isFlag() || GuiEffectsState.isFlag2());
      this.flag3 = !flag12 || this.flag2;
      if (!this.flag6) {
         this.batchedBlurEntry3s.clear();
      } else {
         MinecraftClient minecraftClient = MinecraftClient.getInstance();
         Framebuffer framebuffer = minecraftClient == null ? null : minecraftClient.getFramebuffer();
         if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
            if (this.flag4 && this.simpleFramebuffer7 != null) {
               this.runDownsample(
                  64,
                  framebuffer,
                  this.simpleFramebuffer7,
                  new BatchedBlurRenderer.BatchedBlurEntry5(0, 0, framebuffer.textureWidth, framebuffer.textureHeight),
                  this.value12
               );
            }

            if (this.flag7 && (this.flag || !flag12) && this.simpleFramebuffer10 != null && this.simpleFramebuffer10.getColorAttachmentView() != null) {
               this.runDownsample(
                  66, framebuffer, this.simpleFramebuffer10, new BatchedBlurRenderer.BatchedBlurEntry5(0, 0, framebuffer.textureWidth, framebuffer.textureHeight), 72.0F
               );
            }

            for (int index = 0; index < this.batchedBlurEntry3s.size() && index < 64; index++) {
               BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry3 = this.batchedBlurEntry3s.get(index);
               if (!batchedBlurEntry3.isFlag10() && !batchedBlurEntry3.isFlag11()) {
                  BatchedBlurRenderer.BatchedBlurEntry5 batchedBlurEntry52 = batchedBlurEntry3.getBatchedBlurEntry5();
                  SimpleFramebuffer simpleFramebuffer = batchedBlurEntry3.getSimpleFramebuffer12();
                  if (batchedBlurEntry52 != null && simpleFramebuffer != null) {
                     this.runDownsample(index, framebuffer, simpleFramebuffer, batchedBlurEntry52, batchedBlurEntry3.getBlurDrawData().blurRadius());
                  }
               }
            }

            this.batchedBlurEntry3s.clear();
         } else {
            this.batchedBlurEntry3s.clear();
         }
      }
   }

   public static BatchedBlurRenderer getInstance2() {
      BatchedBlurRenderer currentBatchedBlurRenderer = batchedBlurRenderer;
      if (currentBatchedBlurRenderer == null) {
         synchronized (BatchedBlurRenderer.class) {
            currentBatchedBlurRenderer = batchedBlurRenderer;
            if (currentBatchedBlurRenderer == null) {
               currentBatchedBlurRenderer = new BatchedBlurRenderer();
               batchedBlurRenderer = currentBatchedBlurRenderer;
            }
         }
      }

      return currentBatchedBlurRenderer;
   }

   public static void setTint(float value14, float value15, float value16) {
      if (Float.isFinite(value14) && Float.isFinite(value15) && Float.isFinite(value16)) {
         value = max5(value14, 0.0F, 1.0F);
         value6 = max5(value15, 0.0F, 1.0F);
         value7 = max5(value16, 0.0F, 1.0F);
      }
   }

   private BatchedBlurRenderer() {
   }

   public void submitBlurDirect(BlurDrawData newBlurDrawData) {
      DrawContext drawContext = this.drawContext2;
      if (newBlurDrawData != null && newBlurDrawData.visible() && drawContext != null) {
         try {
            BlurDrawData currentBlurDrawData = this.clampRadii(newBlurDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ScreenRect screenRect = ScissorStack.getPeek();
            BlurDrawBatch currentBlurDrawBatch = new BlurDrawBatch();
            BatchedBlurRenderer.BatchedBlurEntry3 batchedBlurEntry3 = new BatchedBlurRenderer.BatchedBlurEntry3(currentBlurDrawData, matrix3x2f, screenRect, currentBlurDrawBatch, true);
            batchedBlurEntry3.setCount3(this.max3);
            this.batchedBlurEntry3s.add(batchedBlurEntry3);
            ((DrawContextMixin)drawContext).getGuiRenderState().addSimpleElement(new BlurRenderState(matrix3x2f, currentBlurDrawData, screenRect, currentBlurDrawBatch));
         } catch (RuntimeException exception) {
         }
      }
   }

   int enqueue(BlurDrawData newBlurDrawData, BlurDrawBatch newBlurDrawBatch) {
      int size2 = this.batchedBlurEntrys.size();
      if (size2 == 512) {
         return -1;
      }

      this.batchedBlurEntrys.add(new BatchedBlurRenderer.BatchedBlurEntry(newBlurDrawData, newBlurDrawBatch));
      this.flag9 = true;
      return size2;
   }

   public static void setQuality(int count4) {
      getInstance2().max3 = Math.max(0, Math.min(1, count4));
   }

   private float downscaleFor(float value14, int count4, int count5) {
      return value14 >= 40.0F ? 0.25F : 0.5F;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value8;
   }

   private static int alignDown(int count4, int count5) {
      return Math.floorDiv(count4, count5) * count5;
   }

   private static Identifier of2(String text2) {
      return Identifier.of("apple", text2);
   }

   private BuiltBuffer buildQuad(BufferAllocator bufferAllocator) {
      BufferBuilder bufferBuilder = new BufferBuilder(bufferAllocator, DrawMode.QUADS, VertexFormats.POSITION);
      bufferBuilder.vertex(-1.0F, -1.0F, 0.0F);
      bufferBuilder.vertex(-1.0F, 1.0F, 0.0F);
      bufferBuilder.vertex(1.0F, 1.0F, 0.0F);
      bufferBuilder.vertex(1.0F, -1.0F, 0.0F);
      return bufferBuilder.end();
   }

   public void compositeOnto(RenderPipeline renderPipeline, TextureSetup textureSetup, int count4, int count5) {
      if (this.flag7 && renderPipeline == value8 && textureSetup != null && this.simpleFramebuffer10 != null) {
         GpuTextureView colorAttachmentView = this.simpleFramebuffer10.getColorAttachmentView();
         if (colorAttachmentView != null && textureSetup.texure0() == colorAttachmentView) {
            if (count4 < count5) {
               this.flag = true;
            } else {
               this.flag2 = true;
            }
         }
      }
   }

   private SimpleFramebuffer resizeTarget(SimpleFramebuffer simpleFramebuffer, String text2, int count4, int count5) {
      if (simpleFramebuffer == null) {
         return new SimpleFramebuffer(text2, count4, count5, false);
      }

      if (simpleFramebuffer.textureWidth != count4 || simpleFramebuffer.textureHeight != count5) {
         simpleFramebuffer.resize(count4, count5);
      }

      return simpleFramebuffer;
   }

   private int passCount(float value14) {
      return 2;
   }

   private void evictPools(long time8) {
      this.batchedBlurEntry2.evictOlderThan(time8, 5000000000L);
      this.batchedBlurEntry22.evictOlderThan(time8, 5000000000L);
      if (this.simpleFramebuffer7 != null && time8 - this.time3 > 5000000000L) {
         this.simpleFramebuffer7.delete();
         this.simpleFramebuffer7 = null;
      }

      if (this.simpleFramebuffer8 != null && time8 - this.time4 > 5000000000L) {
         this.simpleFramebuffer8.delete();
         this.simpleFramebuffer8 = null;
      }

      if (this.simpleFramebuffer9 != null && time8 - this.nanoTime2 > 5000000000L) {
         this.simpleFramebuffer9.delete();
         this.simpleFramebuffer9 = null;
      }

      if (this.simpleFramebuffer10 != null && time8 - this.time5 > 5000000000L) {
         this.simpleFramebuffer10.delete();
         this.simpleFramebuffer10 = null;
      }
   }

   private GpuBuffer getUploadedBuffer() {
      if (this.flag9) {
         this.upload();
      }

      if (!this.flag9 && this.gpuBuffer4 != null) {
         return this.gpuBuffer4;
      }

      if (this.flag9) {
         this.closeBuffer();
         MemoryStack memoryStack = MemoryStack.stackPush();

         try {
            ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.batchedBlurEntrys);
            this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_blur_params", 136, byteBuffer);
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

         this.flag9 = false;
         return this.gpuBuffer4;
      } else {
         if (this.gpuBuffer4 == null || this.gpuBuffer4.isClosed() || this.gpuBuffer4.size() < 24576L) {
            this.closeBuffer();
            this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_blur_params", 136, 24576L);
         }

         return this.gpuBuffer4;
      }
   }

   public static void shutdown() {
      BatchedBlurRenderer currentBatchedBlurRenderer = batchedBlurRenderer;
      if (currentBatchedBlurRenderer != null) {
         currentBatchedBlurRenderer.close();
         batchedBlurRenderer = null;
      }
   }

   public void blitCached() {
      if (this.flag5 && this.simpleFramebuffer8 != null && this.simpleFramebuffer8.getColorAttachmentView() != null) {
         MinecraftClient minecraftClient = MinecraftClient.getInstance();
         Framebuffer framebuffer = minecraftClient == null ? null : minecraftClient.getFramebuffer();
         if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
            this.runDownsample(
               67, framebuffer, this.simpleFramebuffer8, new BatchedBlurRenderer.BatchedBlurEntry5(0, 0, framebuffer.textureWidth, framebuffer.textureHeight), this.value13
            );
            this.flag5 = false;
         }
      }
   }

   public void submitTo(DrawContext drawContext, BlurDrawData newBlurDrawData, BlurDrawBatch newBlurDrawBatch) {
      if (drawContext != null && newBlurDrawData != null && newBlurDrawBatch != null && newBlurDrawData.visible()) {
         try {
            BlurDrawData currentBlurDrawData = this.clampRadii(newBlurDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            this.batchedBlurEntry3s.add(new BatchedBlurRenderer.BatchedBlurEntry3(currentBlurDrawData, matrix3x2f, ScissorStack.getPeek(), newBlurDrawBatch, true));
         } catch (RuntimeException exception) {
         }
      }
   }

   public void submit(BlurDrawData newBlurDrawData) {
      this.submitBlur(this.drawContext2, newBlurDrawData);
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<BatchedBlurRenderer.BatchedBlurEntry> nested0526) {
      int count4 = Math.max(1, nested0526.size()) * 3 * 4 * 4;
      ByteBuffer byteBuffer = memoryStack.calloc(count4);

      for (int index = 0; index < nested0526.size(); index++) {
         BatchedBlurRenderer.BatchedBlurEntry batchedBlurEntry = nested0526.get(index);
         BlurDrawData currentBlurDrawData = batchedBlurEntry.blur();
         BlurDrawBatch currentBlurDrawBatch = batchedBlurEntry.capture();
         int count5 = index * 3 * 4 * 4;
         byteBuffer.putFloat(count5, currentBlurDrawData.radiusTopLeft());
         byteBuffer.putFloat(count5 + 4, currentBlurDrawData.radiusTopRight());
         byteBuffer.putFloat(count5 + 8, currentBlurDrawData.radiusBottomRight());
         byteBuffer.putFloat(count5 + 12, currentBlurDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count5 + 16, currentBlurDrawData.width());
         byteBuffer.putFloat(count5 + 20, currentBlurDrawData.height());
         byteBuffer.putFloat(count5 + 24, currentBlurDrawData.smoothness());
         byteBuffer.putFloat(count5 + 28, currentBlurDrawData.blurRadius());
         byteBuffer.putFloat(count5 + 32, currentBlurDrawBatch.value2);
         byteBuffer.putFloat(count5 + 36, currentBlurDrawBatch.value3);
         byteBuffer.putFloat(count5 + 40, currentBlurDrawBatch.value4);
         byteBuffer.putFloat(count5 + 44, currentBlurDrawBatch.value5);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private void blurPass(
      GpuTextureView gpuTextureView,
      GpuTextureView gpuTextureView2,
      float value14,
      float value15,
      float value16,
      int count4,
      float value17,
      float value18,
      float value19,
      GpuSampler gpuSampler
   ) {
      if (gpuTextureView != null && gpuTextureView2 != null) {
         GpuBuffer gpuBuffer = this.getQuadBuffer();
         if (gpuBuffer != null) {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);
            MemoryStack memoryStack = MemoryStack.stackPush();

            label86: {
               try {
                  ByteBuffer byteBuffer = memoryStack.calloc(64);
                  byteBuffer.putFloat(0, 0.0F);
                  byteBuffer.putFloat(4, 0.0F);
                  byteBuffer.putFloat(8, 1.0F);
                  byteBuffer.putFloat(12, 1.0F);
                  byteBuffer.putFloat(16, value14);
                  byteBuffer.putFloat(20, value15);
                  byteBuffer.putFloat(24, value16);
                  byteBuffer.putFloat(28, count4);
                  float value20 = max2 * 0.97F;
                  byteBuffer.putFloat(32, this.flag8 ? value20 : value);
                  byteBuffer.putFloat(36, this.flag8 ? value20 : value6);
                  byteBuffer.putFloat(40, this.flag8 ? value20 : value7);
                  byteBuffer.putFloat(44, 1.0F);
                  byteBuffer.putFloat(48, value17);
                  byteBuffer.putFloat(52, value18);
                  byteBuffer.putFloat(56, value19);
                  byteBuffer.putFloat(60, max2);
                  byteBuffer.position(0);
                  GpuBuffer gpuBuffer2 = this.ensureUniformBuffer();
                  if (gpuBuffer2 == null) {
                     break label86;
                  }

                  commandEncoder.writeToBuffer(gpuBuffer2.slice(0L, 64L), byteBuffer);

                  try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "apple_gaussian_blur", gpuTextureView2, OptionalInt.of(0), null, OptionalDouble.empty()
                     )) {
                     renderPass.setPipeline(value11);
                     renderPass.bindTexture("Sampler0", gpuTextureView, gpuSampler);
                     renderPass.setUniform("KawaseParams", gpuBuffer2);
                     renderPass.setVertexBuffer(0, gpuBuffer);
                     renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                     renderPass.drawIndexed(0, 0, 6, 1);
                  }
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

               return;
            }

            if (memoryStack != null) {
               memoryStack.close();
            }
         }
      }
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   public void captureRegion(float value14, float value15) {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      Framebuffer framebuffer = minecraftClient == null ? null : minecraftClient.getFramebuffer();
      if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
         float value16 = max5(value15, 0.0F, 1.0F);
         if (value16 > 0.004F) {
            float value17 = this.downscaleFor(value14, framebuffer.textureWidth, framebuffer.textureHeight);
            int count4 = Math.max(Math.round(framebuffer.textureWidth * value17), 1);
            int count5 = Math.max(Math.round(framebuffer.textureHeight * value17), 1);
            this.simpleFramebuffer9 = this.resizeTarget(this.simpleFramebuffer9, "apple_blur_stratum", count4, count5);
            this.nanoTime2 = System.nanoTime();
            if (this.simpleFramebuffer9 != null && this.simpleFramebuffer9.getColorAttachmentView() != null) {
               this.runDownsample(
                  65, framebuffer, this.simpleFramebuffer9, new BatchedBlurRenderer.BatchedBlurEntry5(0, 0, framebuffer.textureWidth, framebuffer.textureHeight), value14
               );
               GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               float value18 = 5.0F * value16 * value16;
               float value19 = value18 / Math.max(framebuffer.textureWidth, 1);
               float value20 = value18 / Math.max(framebuffer.textureHeight, 1);
               this.runPass(
                  value10,
                  this.simpleFramebuffer9.getColorAttachmentView(),
                  this.simpleFramebuffer9.textureWidth,
                  this.simpleFramebuffer9.textureHeight,
                  framebuffer.getColorAttachmentView(),
                  1.0F,
                  value19,
                  value20,
                  1.0F - 2.0F * value19,
                  1.0F - 2.0F * value20,
                  gpuSampler,
                  false,
                  value16
               );
            }
         }
      }
   }

   private record BatchedBlurEntry(BlurDrawData blur, BlurDrawBatch capture) {
   }

   private static final class BatchedBlurEntry2 {
      private final String text;
      private final List<BatchedBlurRenderer.BatchedBlurEntry4> batchedBlurEntry4s = new ArrayList<>();
      private int count2;

      private void evictOlderThan(long time8, long time9) {
         for (int index = this.batchedBlurEntry4s.size() - 1; index >= 0; index--) {
            BatchedBlurRenderer.BatchedBlurEntry4 batchedBlurEntry4 = this.batchedBlurEntry4s.get(index);
            if (time8 - batchedBlurEntry4.time7 > time9) {
               batchedBlurEntry4.simpleFramebuffer13.delete();
               this.batchedBlurEntry4s.remove(index);
            }
         }
      }

      private void closeAll() {
         for (BatchedBlurRenderer.BatchedBlurEntry4 batchedBlurEntry4 : this.batchedBlurEntry4s) {
            batchedBlurEntry4.simpleFramebuffer13.delete();
         }

         this.batchedBlurEntry4s.clear();
      }

      private BatchedBlurEntry2(String text2) {
         this.text = text2;
      }

      private SimpleFramebuffer acquireTarget(int count4, int count5, long time8, long time9) {
         if (count4 > 0 && count5 > 0) {
            for (int index = 0; index < this.batchedBlurEntry4s.size(); index++) {
               BatchedBlurRenderer.BatchedBlurEntry4 batchedBlurEntry4 = this.batchedBlurEntry4s.get(index);
               if (batchedBlurEntry4.time6 != time8
                  && batchedBlurEntry4.simpleFramebuffer13.textureWidth == count4
                  && batchedBlurEntry4.simpleFramebuffer13.textureHeight == count5) {
                  batchedBlurEntry4.time6 = time8;
                  batchedBlurEntry4.time7 = time9;
                  return batchedBlurEntry4.simpleFramebuffer13;
               }
            }

            SimpleFramebuffer simpleFramebuffer = new SimpleFramebuffer(this.text + "_" + this.count2++, count4, count5, false);
            this.batchedBlurEntry4s.add(new BatchedBlurRenderer.BatchedBlurEntry4(simpleFramebuffer, time8, time9));
            return simpleFramebuffer;
         } else {
            return null;
         }
      }
   }

   private static final class BatchedBlurEntry3 {
      private final BlurDrawData blurDrawData;
      private final Matrix3x2f matrix3x2f2;
      private final ScreenRect screenRect2;
      private final BlurDrawBatch blurDrawBatch;
      private final boolean flag10;
      private final boolean flag11;
      private BatchedBlurRenderer.BatchedBlurEntry5 batchedBlurEntry5;
      private SimpleFramebuffer simpleFramebuffer12;
      private int count3;

      SimpleFramebuffer getSimpleFramebuffer12() {
         return this.simpleFramebuffer12;
      }

      BlurDrawData getBlurDrawData() {
         return this.blurDrawData;
      }

      void setSimpleFramebuffer12(SimpleFramebuffer simpleFramebuffer) {
         this.simpleFramebuffer12 = simpleFramebuffer;
      }

      BlurDrawBatch getBlurDrawBatch() {
         return this.blurDrawBatch;
      }

      ScreenRect getScreenRect2() {
         return this.screenRect2;
      }

      BatchedBlurRenderer.BatchedBlurEntry5 getBatchedBlurEntry5() {
         return this.batchedBlurEntry5;
      }

      void setBatchedBlurEntry5(BatchedBlurRenderer.BatchedBlurEntry5 batchedBlurEntry52) {
         this.batchedBlurEntry5 = batchedBlurEntry52;
      }

      int getCount3() {
         return this.count3;
      }

      Matrix3x2f getMatrix3x2f2() {
         return this.matrix3x2f2;
      }

      void setCount3(int count4) {
         this.count3 = count4;
      }

      private BatchedBlurEntry3(BlurDrawData initialBlurDrawData, Matrix3x2f matrix3x2f, ScreenRect screenRect, BlurDrawBatch initialBlurDrawBatch, boolean flag12) {
         this(initialBlurDrawData, matrix3x2f, screenRect, initialBlurDrawBatch, flag12, false);
      }

      boolean isFlag10() {
         return this.flag10;
      }

      boolean isFlag11() {
         return this.flag11;
      }

      private BatchedBlurEntry3(
         BlurDrawData initialBlurDrawData,
         Matrix3x2f matrix3x2f,
         ScreenRect screenRect,
         BlurDrawBatch initialBlurDrawBatch,
         boolean flag12,
         boolean flag13
      ) {
         this.blurDrawData = initialBlurDrawData;
         this.matrix3x2f2 = matrix3x2f;
         this.screenRect2 = screenRect;
         this.blurDrawBatch = initialBlurDrawBatch;
         this.flag10 = flag12;
         this.flag11 = flag13;
      }
   }

   private static final class BatchedBlurEntry4 {
      private final SimpleFramebuffer simpleFramebuffer13;
      private long time6;
      private long time7;

      private BatchedBlurEntry4(SimpleFramebuffer simpleFramebuffer, long time8, long time9) {
         this.simpleFramebuffer13 = simpleFramebuffer;
         this.time6 = time8;
         this.time7 = time9;
      }
   }

   private record BatchedBlurEntry5(int x, int y, int width, int height) {
   }
}
