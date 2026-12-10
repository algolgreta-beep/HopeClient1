package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.render.GradientSplitBuffer;
import dev.wtfpolar.overlay.render.GlowDrawBatch;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.PaletteTransition;
import dev.wtfpolar.overlay.render.GlowCompositeDrawData;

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
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class GlowCompositeRenderer implements AutoCloseable {
   private static volatile GlowCompositeRenderer glowCompositeRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/glow_composite"))
      .withVertexShader(of2("ui/glow/glow_composite"))
      .withFragmentShader(of2("ui/glow/glow_composite"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.LIGHTNING)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("GlowParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline value2 = RenderPipeline.builder()
      .withLocation(of2("pipeline/glow_shape"))
      .withVertexShader(of2("ui/glow/glow_shape"))
      .withFragmentShader(of2("ui/glow/glow_shape"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("GlowParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("SplitParams", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline value3 = RenderPipeline.builder()
      .withLocation(of2("pipeline/glow_source"))
      .withVertexShader(of2("ui/glow/glow_source"))
      .withFragmentShader(of2("ui/glow/glow_shape"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("GlowParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("SplitParams", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline value4 = RenderPipeline.builder()
      .withLocation(of2("pipeline/glow_blur_down"))
      .withVertexShader(of2("ui/glow/glow_blur"))
      .withFragmentShader(of2("ui/glow/glow_blur_down"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline value5 = RenderPipeline.builder()
      .withLocation(of2("pipeline/glow_blur_up"))
      .withVertexShader(of2("ui/glow/glow_blur"))
      .withFragmentShader(of2("ui/glow/glow_blur_up"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline value6 = RenderPipeline.builder()
      .withLocation(of2("pipeline/glow_cutout"))
      .withVertexShader(of2("ui/glow/glow_blur"))
      .withFragmentShader(of2("ui/glow/glow_cutout"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withSampler("Sampler1")
      .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<SimpleFramebuffer[]> items = new ArrayList<>(224);
   private final List<SimpleFramebuffer[]> items2 = new ArrayList<>(224);
   private final List<SimpleFramebuffer> simpleFramebuffers = new ArrayList<>(224);
   private final List<SimpleFramebuffer> simpleFramebuffers2 = new ArrayList<>(224);
   private final List<SimpleFramebuffer> simpleFramebuffers3 = new ArrayList<>(224);
   private int count;
   private long time;
   private final List<GlowCompositeRenderer.GlowCompositeEntry> glowCompositeEntrys = new ArrayList<>(32);
   private final List<GlowCompositeDrawData> glowCompositeDrawDatas = new ArrayList<>(32);
   private final List<GlowDrawBatch> glowDrawBatchs = new ArrayList<>(32);
   private int[] ints = new int[224];
   private int[] ints2 = new int[224];
   private int[] ints3 = new int[224];
   private int[] ints4 = new int[224];
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer4;
   private GpuBuffer gpuBuffer5;
   private GpuBuffer gpuBuffer6;
   private GpuBuffer gpuBuffer7;
   private GpuBuffer gpuBuffer8;
   private ByteBuffer byteBuffer4;
   private ByteBuffer byteBuffer5;
   private boolean flag = true;
   private boolean flag2;
   private final GlowDrawBatch glowDrawBatch = new GlowDrawBatch();

   public void clear2() {
      this.glowCompositeDrawDatas.clear();
      this.glowDrawBatchs.clear();
      this.flag = false;
      this.flag2 = false;
   }

   private ByteBuffer ensureScratch(int count3) {
      if (this.byteBuffer4 == null || this.byteBuffer4.capacity() < count3) {
         if (this.byteBuffer4 != null) {
            MemoryUtil.memFree(this.byteBuffer4);
         }

         this.byteBuffer4 = MemoryUtil.memAlloc(Math.max(count3, 64 * VertexFormats.POSITION.getVertexSize()));
      }

      this.byteBuffer4.clear();
      return this.byteBuffer4;
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   @Override
   public void close() {
      this.glowCompositeDrawDatas.clear();
      this.drawContext2 = null;
      this.count = 0;
      this.closeBuffer();
      this.closeBuffer2();
      if (this.gpuBuffer6 != null) {
         this.gpuBuffer6.close();
         this.gpuBuffer6 = null;
      }

      if (this.gpuBuffer7 != null) {
         this.gpuBuffer7.close();
         this.gpuBuffer7 = null;
      }

      if (this.gpuBuffer8 != null) {
         this.gpuBuffer8.close();
         this.gpuBuffer8 = null;
      }

      if (this.byteBuffer4 != null) {
         MemoryUtil.memFree(this.byteBuffer4);
         this.byteBuffer4 = null;
      }

      if (this.byteBuffer5 != null) {
         MemoryUtil.memFree(this.byteBuffer5);
         this.byteBuffer5 = null;
      }

      for (SimpleFramebuffer simpleFramebuffer : this.simpleFramebuffers) {
         if (simpleFramebuffer != null) {
            simpleFramebuffer.delete();
         }
      }

      for (SimpleFramebuffer simpleFramebuffer2 : this.simpleFramebuffers2) {
         if (simpleFramebuffer2 != null) {
            simpleFramebuffer2.delete();
         }
      }

      for (SimpleFramebuffer simpleFramebuffer3 : this.simpleFramebuffers3) {
         if (simpleFramebuffer3 != null) {
            simpleFramebuffer3.delete();
         }
      }

      this.simpleFramebuffers.clear();
      this.simpleFramebuffers2.clear();
      this.simpleFramebuffers3.clear();
      closeTargets(this.items);
      closeTargets(this.items2);
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer4 != null && !this.gpuBuffer4.isClosed() && this.gpuBuffer4.size() >= 17920L) {
         return this.gpuBuffer4;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_params", 136, 17920L);
         return this.gpuBuffer4;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private static void putVec2(ByteBuffer byteBuffer, int count3, float value11, float value12) {
      byteBuffer.putFloat(count3, value11);
      byteBuffer.putFloat(count3 + 4, value12);
      byteBuffer.putFloat(count3 + 8, 0.0F);
   }

   private SimpleFramebuffer acquireBlurTarget(int count3, int count4, int count5) {
      while (this.simpleFramebuffers2.size() <= count3) {
         this.simpleFramebuffers2.add(null);
      }

      SimpleFramebuffer simpleFramebuffer = this.resizeTarget(this.simpleFramebuffers2.get(count3), "apple_glow_blur_" + count3, count4, count5);
      this.simpleFramebuffers2.set(count3, simpleFramebuffer);
      return simpleFramebuffer;
   }

   public void drawOnce(DrawContext drawContext, GlowCompositeDrawData glowCompositeDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(glowCompositeDrawData);
      this.endContext();
   }

   private SimpleFramebuffer acquireMaskTarget(int count3, int count4, int count5) {
      while (this.simpleFramebuffers.size() <= count3) {
         this.simpleFramebuffers.add(null);
      }

      SimpleFramebuffer simpleFramebuffer = this.resizeTarget(this.simpleFramebuffers.get(count3), "apple_glow_shape_" + count3, count4, count5);
      this.simpleFramebuffers.set(count3, simpleFramebuffer);
      return simpleFramebuffer;
   }

   private void submitTo(DrawContext drawContext, GlowCompositeDrawData glowCompositeDrawData) {
      if (drawContext != null && glowCompositeDrawData != null && glowCompositeDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            GlowDrawBatch currentGlowDrawBatch = new GlowDrawBatch();
            if (this.glowCompositeEntrys.size() < 224) {
               currentGlowDrawBatch.count2 = this.glowCompositeEntrys.size();
               this.glowCompositeEntrys.add(new GlowCompositeRenderer.GlowCompositeEntry(glowCompositeDrawData, currentGlowDrawBatch, matrix3x2f));
            }

            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new GlowCompositeRenderState(matrix3x2f, glowCompositeDrawData, ScissorStack.getPeek(), currentGlowDrawBatch));
         } catch (RuntimeException exception) {
         }
      }
   }

   private int sortByLayer(int count3) {
      int size2 = this.glowCompositeEntrys.size();
      if (this.ints.length < size2) {
         this.ints = new int[size2];
         this.ints2 = new int[size2];
         this.ints3 = new int[size2];
         this.ints4 = new int[size2];
      }

      float value11 = 8.0F;

      for (int index = 0; index < size2; index++) {
         value11 = Math.max(value11, this.glowCompositeEntrys.get(index).glow().effectivePad());
      }

      int count4 = Math.max(8, Math.round(value11 * 1.0F));
      int count5 = count4;
      int count6 = count4;
      int count7 = 0;

      for (int index2 = 0; index2 < size2; index2++) {
         GlowCompositeDrawData glowCompositeDrawData = this.glowCompositeEntrys.get(index2).glow();
         float effectivePad2 = glowCompositeDrawData.effectivePad();
         int count8 = Math.max(Math.round((glowCompositeDrawData.width() + effectivePad2 * 2.0F) * 1.0F), 1);
         int count9 = Math.max(Math.round((glowCompositeDrawData.height() + effectivePad2 * 2.0F) * 1.0F), 1);
         if (count5 + count8 + count4 > count3) {
            count5 = count4;
            count6 += count7 + count4;
            count7 = 0;
         }

         if (count8 + count4 * 2 <= count3 && count6 + count9 + count4 <= 2048) {
            this.ints[index2] = count5;
            this.ints2[index2] = count6;
            this.ints3[index2] = count8;
            this.ints4[index2] = count9;
            count5 += count8 + count4;
            count7 = Math.max(count7, count9);
         } else {
            this.ints3[index2] = 0;
            this.ints4[index2] = 0;
         }
      }

      return count6 + count7 + count4;
   }

   private void renderMasks(SimpleFramebuffer simpleFramebuffer, int count3, int count4) {
      int size2 = this.glowCompositeEntrys.size();
      if (simpleFramebuffer != null && size2 != 0) {
         int count5 = Math.max(1, RenderSystem.getDevice().getUniformOffsetAlignment());
         int count6 = (1248 + count5 - 1) / count5 * count5;
         int vertexSize = 4 * VertexFormats.POSITION.getVertexSize();
         ByteBuffer byteBuffer = this.ensureScratch(size2 * vertexSize);
         ByteBuffer byteBuffer2 = this.ensureSpanScratch(size2 * count6);
         int count7 = 0;

         for (int index = 0; index < size2; index++) {
            GlowCompositeRenderer.GlowCompositeEntry glowCompositeEntry = this.glowCompositeEntrys.get(index);
            GlowDrawBatch currentGlowDrawBatch = glowCompositeEntry.capture();
            if (this.ints3[index] > 0 && this.ints4[index] > 0) {
               GlowCompositeDrawData glowCompositeDrawData = glowCompositeEntry.glow();
               int count9 = this.ints[index];
               int count10 = this.ints2[index];
               float effectivePad2 = glowCompositeDrawData.effectivePad();
               float value11 = Math.min((glowCompositeDrawData.width() + effectivePad2 * 2.0F) * 1.0F, this.ints3[index]);
               float value12 = Math.min((glowCompositeDrawData.height() + effectivePad2 * 2.0F) * 1.0F, this.ints4[index]);
               currentGlowDrawBatch.value7 = (float)count9 / count3;
               currentGlowDrawBatch.value8 = (float)count10 / count4;
               currentGlowDrawBatch.value9 = Math.max(value11 / count3, 1.0E-6F);
               currentGlowDrawBatch.value10 = Math.max(value12 / count4, 1.0E-6F);
               float value13 = (float)count9 / count3 * 2.0F - 1.0F;
               float value14 = (float)count10 / count4 * 2.0F - 1.0F;
               float value15 = (count9 + value11) / count3 * 2.0F - 1.0F;
               float value16 = (count10 + value12) / count4 * 2.0F - 1.0F;
               int count11 = count7 * vertexSize;
               putVec2(byteBuffer, count11, value13, value14);
               putVec2(byteBuffer, count11 + 12, value13, value16);
               putVec2(byteBuffer, count11 + 24, value15, value16);
               putVec2(byteBuffer, count11 + 36, value15, value14);
               ByteBuffer byteBuffer3 = byteBuffer2.slice(count7 * count6, 1248).order(byteBuffer2.order());
               MemoryUtil.memSet(MemoryUtil.memAddress(byteBuffer3), 0, 1248L);
               writeInstance(byteBuffer3, 0, glowCompositeDrawData, 0.0F, 0.0F, 1.0F, 1.0F);
               byteBuffer3.putFloat(48, glowCompositeDrawData.splitIndex());
               writeSpans(byteBuffer3, glowCompositeDrawData);
               writePalette(byteBuffer3);
               count7++;
            } else {
               currentGlowDrawBatch.value7 = 0.0F;
               currentGlowDrawBatch.value8 = 0.0F;
               currentGlowDrawBatch.value9 = 0.0F;
               currentGlowDrawBatch.value10 = 0.0F;
            }
         }

         if (count7 != 0) {
            int count8 = count7 * vertexSize;
            int glowCompositeEntry = count7 * count6;

            try {
               CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
               GpuBuffer gpuBuffer = this.ensureInstanceBuffer(count8);
               GpuBuffer gpuBuffer2 = this.ensureSpanBuffer(glowCompositeEntry);
               byteBuffer.position(0).limit(count8);
               commandEncoder.writeToBuffer(gpuBuffer.slice(0L, count8), byteBuffer);
               byteBuffer2.position(0).limit(glowCompositeEntry);
               commandEncoder.writeToBuffer(gpuBuffer2.slice(0L, glowCompositeEntry), byteBuffer2);
               byteBuffer.clear();
               byteBuffer2.clear();
               ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
               GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6 * count7);

               try (RenderPass renderPass = commandEncoder.createRenderPass(
                     () -> "apple_glow_source", simpleFramebuffer.getColorAttachmentView(), OptionalInt.empty(), null, OptionalDouble.empty()
                  )) {
                  renderPass.setPipeline(value3);
                  GpuBuffer gpuBuffer3 = GradientSplitBuffer.getBuffer();
                  if (gpuBuffer3 != null) {
                     renderPass.setUniform("SplitParams", gpuBuffer3);
                  }

                  renderPass.setVertexBuffer(0, gpuBuffer);
                  renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());

                  for (int index2 = 0; index2 < count7; index2++) {
                     renderPass.setUniform("GlowParamsArray", gpuBuffer2.slice((long)index2 * count6, 1248L));
                     renderPass.drawIndexed(0, index2 * 6, 6, 1);
                  }
               }
            } catch (RuntimeException exception) {
               byteBuffer.clear();
               byteBuffer2.clear();
            }
         }
      }
   }

   private void closeBuffer() {
      if (this.gpuBuffer4 != null) {
         this.gpuBuffer4.close();
         this.gpuBuffer4 = null;
      }
   }

   private BuiltBuffer buildQuad(BufferAllocator bufferAllocator) {
      BufferBuilder bufferBuilder = new BufferBuilder(bufferAllocator, DrawMode.QUADS, VertexFormats.POSITION);
      bufferBuilder.vertex(-1.0F, -1.0F, 0.0F);
      bufferBuilder.vertex(-1.0F, 1.0F, 0.0F);
      bufferBuilder.vertex(1.0F, 1.0F, 0.0F);
      bufferBuilder.vertex(1.0F, -1.0F, 0.0F);
      return bufferBuilder.end();
   }

   private GpuBuffer ensureBuffer2() {
      if (this.gpuBuffer5 != null && !this.gpuBuffer5.isClosed() && this.gpuBuffer5.size() >= 48L) {
         return this.gpuBuffer5;
      }

      this.closeBuffer2();

      try {
         this.gpuBuffer5 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_kawase_params", 136, 48L);
         return this.gpuBuffer5;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private static float max2(float value11, float value12, float value13) {
      return Math.max(value12, Math.min(value13, value11));
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private GlowCompositeRenderer() {
   }

   int enqueue(GlowCompositeDrawData glowCompositeDrawData, GlowDrawBatch newGlowDrawBatch) {
      int size2 = this.glowCompositeDrawDatas.size();
      if (size2 >= 224) {
         return -1;
      }

      this.glowCompositeDrawDatas.add(glowCompositeDrawData);
      this.glowDrawBatchs.add(newGlowDrawBatch);
      this.flag = true;
      return size2;
   }

   private ByteBuffer writeUniforms(MemoryStack memoryStack) {
      int count3 = Math.max(1, this.glowCompositeDrawDatas.size());
      int count4 = count3 * 5 * 4 * 4;
      ByteBuffer byteBuffer = memoryStack.calloc(count4);

      for (int index = 0; index < this.glowCompositeDrawDatas.size(); index++) {
         GlowCompositeDrawData glowCompositeDrawData = this.glowCompositeDrawDatas.get(index);
         GlowDrawBatch currentGlowDrawBatch = index < this.glowDrawBatchs.size() ? this.glowDrawBatchs.get(index) : null;
         float value11 = currentGlowDrawBatch != null ? currentGlowDrawBatch.value7 : 0.0F;
         float value12 = currentGlowDrawBatch != null ? currentGlowDrawBatch.value8 : 0.0F;
         float value13 = currentGlowDrawBatch != null ? currentGlowDrawBatch.value9 : 1.0F;
         float value14 = currentGlowDrawBatch != null ? currentGlowDrawBatch.value10 : 1.0F;
         writeInstance(byteBuffer, index, glowCompositeDrawData, value11, value12, value13, value14);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private void clearTarget(SimpleFramebuffer simpleFramebuffer) {
      if (simpleFramebuffer != null) {
         CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
         RenderPass renderPass = commandEncoder.createRenderPass(
            () -> "apple_glow_clear", simpleFramebuffer.getColorAttachmentView(), OptionalInt.of(0), null, OptionalDouble.empty()
         );
         if (renderPass != null) {
            renderPass.close();
         }
      }
   }

   public void flush() {
      if (!this.glowCompositeEntrys.isEmpty()) {
         MinecraftClient minecraftClient = MinecraftClient.getInstance();
         if (minecraftClient != null && minecraftClient.getWindow() != null) {
            int count3 = this.sortByLayer(2048);
            int count4 = 2048;
            int count5 = Math.max(256, Math.min(2048, (count3 + 256 - 1) / 256 * 256));
            long nanoTime2 = System.nanoTime();
            if (count5 >= this.count) {
               this.count = count5;
               this.time = nanoTime2;
            } else if (nanoTime2 - this.time > 3000000000L) {
               this.count = count5;
               this.time = nanoTime2;
            }

            int count6 = this.count;
            SimpleFramebuffer simpleFramebuffer = this.acquireMaskTarget(0, count4, count6);
            SimpleFramebuffer simpleFramebuffer2 = this.acquireBlurTarget(0, count4, count6);
            SimpleFramebuffer simpleFramebuffer3 = this.acquireTempTarget(0, count4, count6);
            if (simpleFramebuffer != null && simpleFramebuffer2 != null && simpleFramebuffer3 != null) {
               GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               this.clearTarget(simpleFramebuffer);
               float value11 = 0.0F;

               for (int index = 0; index < this.glowCompositeEntrys.size(); index++) {
                  value11 = Math.max(value11, this.glowCompositeEntrys.get(index).glow().blurRadius());
               }

               this.renderMasks(simpleFramebuffer, count4, count6);
               int count7 = 3;
               float value12 = max2(value11 / 20.0F, 0.5F, 4.0F) * 1.0F;
               this.ensurePyramid(0, count4, count6, count7);
               SimpleFramebuffer[] simpleFramebufferArray = this.items.get(0);
               SimpleFramebuffer[] simpleFramebufferArray2 = this.items2.get(0);
               GpuTextureView gpuTextureView = simpleFramebuffer.getColorAttachmentView();
               int count8 = simpleFramebuffer.textureWidth;
               int count9 = simpleFramebuffer.textureHeight;

               for (int index2 = 0; index2 < count7; index2++) {
                  this.runPass(
                     value4, gpuTextureView, count8, count9, simpleFramebufferArray[index2], value12, 0.0F, 0.0F, 1.0F, 1.0F, gpuSampler
                  );
                  gpuTextureView = simpleFramebufferArray[index2].getColorAttachmentView();
                  count8 = simpleFramebufferArray[index2].textureWidth;
                  count9 = simpleFramebufferArray[index2].textureHeight;
               }

               for (int index3 = count7 - 2; index3 >= 0; index3--) {
                  this.runPass(
                     value5, gpuTextureView, count8, count9, simpleFramebufferArray2[index3], value12, 0.0F, 0.0F, 1.0F, 1.0F, gpuSampler
                  );
                  gpuTextureView = simpleFramebufferArray2[index3].getColorAttachmentView();
                  count8 = simpleFramebufferArray2[index3].textureWidth;
                  count9 = simpleFramebufferArray2[index3].textureHeight;
               }

               this.runPass(value5, gpuTextureView, count8, count9, simpleFramebuffer2, value12, 0.0F, 0.0F, 1.0F, 1.0F, gpuSampler);
               this.composite(simpleFramebuffer2, simpleFramebuffer, simpleFramebuffer3, gpuSampler);
               TextureSetup textureSetup = TextureSetup.of(simpleFramebuffer3.getColorAttachmentView(), gpuSampler);

               for (int index4 = 0; index4 < this.glowCompositeEntrys.size(); index4++) {
                  this.glowCompositeEntrys.get(index4).capture().textureSetup2 = textureSetup;
               }

               this.glowCompositeEntrys.clear();
            } else {
               this.glowCompositeEntrys.clear();
            }
         } else {
            this.glowCompositeEntrys.clear();
         }
      }
   }

   private GpuBuffer ensureInstanceBuffer(int count3) {
      if (this.gpuBuffer7 == null || this.gpuBuffer7.isClosed() || this.gpuBuffer7.size() < count3) {
         if (this.gpuBuffer7 != null) {
            this.gpuBuffer7.close();
         }

         int count4 = Math.max(count3, 64 * VertexFormats.POSITION.getVertexSize());
         count4 = Integer.highestOneBit(count4 - 1) << 1;
         this.gpuBuffer7 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_src_quads", 40, count4);
      }

      return this.gpuBuffer7;
   }

   public static void shutdown() {
      GlowCompositeRenderer currentGlowCompositeRenderer = glowCompositeRenderer;
      if (currentGlowCompositeRenderer != null) {
         currentGlowCompositeRenderer.close();
         glowCompositeRenderer = null;
      }
   }

   private void ensurePyramid(int count3, int count4, int count5, int count6) {
      while (this.items.size() <= count3) {
         this.items.add(new SimpleFramebuffer[4]);
         this.items2.add(new SimpleFramebuffer[4]);
      }

      SimpleFramebuffer[] simpleFramebufferArray = this.items.get(count3);
      SimpleFramebuffer[] simpleFramebufferArray2 = this.items2.get(count3);
      int count7 = Math.max(count4, 1);
      int count8 = Math.max(count5, 1);

      for (int index = 0; index < count6; index++) {
         simpleFramebufferArray[index] = this.resizeTarget(simpleFramebufferArray[index], "apple_glow_down_" + count3 + "_" + index, count7, count8);
         if (index < count6 - 1) {
            simpleFramebufferArray2[index] = this.resizeTarget(simpleFramebufferArray2[index], "apple_glow_up_" + count3 + "_" + index, count7, count8);
         }

         count7 = Math.max(count7 / 2, 1);
         count8 = Math.max(count8 / 2, 1);
      }
   }

   private static void closeTargets(List<SimpleFramebuffer[]> list) {
      for (SimpleFramebuffer[] simpleFramebufferArray : list) {
         for (int index = 0; index < simpleFramebufferArray.length; index++) {
            if (simpleFramebufferArray[index] != null) {
               simpleFramebufferArray[index].delete();
               simpleFramebufferArray[index] = null;
            }
         }
      }

      list.clear();
   }

   private static void writePalette(ByteBuffer byteBuffer) {
      int count3 = 1120;
      int count4 = Math.max(1, Math.min(ThemePaletteBuffer.getCount2(), 6));
      int[] intArray = ThemePaletteBuffer.getInts2();
      byteBuffer.putFloat(count3, count4);
      byteBuffer.putFloat(count3 + 4, ThemePaletteBuffer.getValue());
      byteBuffer.putFloat(count3 + 8, ThemePaletteBuffer.getValue2());
      byteBuffer.putFloat(count3 + 12, PaletteTransition.getProgress());
      int count5 = count3 + 112;
      byteBuffer.putFloat(count5, ThemePaletteBuffer.getValue3());
      byteBuffer.putFloat(count5 + 4, ThemePaletteBuffer.getValue5());

      for (int index = 0; index < count4 && index < intArray.length; index++) {
         int count6 = intArray[index] & 16777215;
         int count7 = count3 + (1 + index) * 4 * 4;
         byteBuffer.putFloat(count7, (count6 >>> 16 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count7 + 4, (count6 >>> 8 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count7 + 8, (count6 & 0xFF) / 255.0F);
         byteBuffer.putFloat(count7 + 12, 1.0F);
      }
   }

   private void drawGlow(int count3, GlowCompositeDrawData glowCompositeDrawData, SimpleFramebuffer simpleFramebuffer) {
      GpuBuffer gpuBuffer = this.getQuadBuffer();
      if (gpuBuffer != null && simpleFramebuffer != null) {
         GpuBuffer gpuBuffer2 = null;

         try {
            MemoryStack memoryStack = MemoryStack.stackPush();

            try {
               ByteBuffer byteBuffer = memoryStack.calloc(1248);
               writeInstance(byteBuffer, 0, glowCompositeDrawData, 0.0F, 0.0F, 1.0F, 1.0F);
               byteBuffer.putFloat(48, glowCompositeDrawData.splitIndex());
               writeSpans(byteBuffer, glowCompositeDrawData);
               writePalette(byteBuffer);
               byteBuffer.position(0);
               gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_shape_params_" + count3, 136, byteBuffer);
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
            return;
         }

         try {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);

            try (RenderPass renderPass = commandEncoder.createRenderPass(
                  () -> "apple_glow_shape_" + count3, simpleFramebuffer.getColorAttachmentView(), OptionalInt.of(0), null, OptionalDouble.empty()
               )) {
               renderPass.setPipeline(value2);
               renderPass.setUniform("GlowParamsArray", gpuBuffer2);
               GpuBuffer gpuBuffer3 = GradientSplitBuffer.getBuffer();
               if (gpuBuffer3 != null) {
                  renderPass.setUniform("SplitParams", gpuBuffer3);
               }

               renderPass.setVertexBuffer(0, gpuBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, 6, 1);
            }
         } finally {
            gpuBuffer2.close();
         }
      }
   }

   private void closeBuffer2() {
      if (this.gpuBuffer5 != null) {
         this.gpuBuffer5.close();
         this.gpuBuffer5 = null;
      }
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   private void runPass(
      RenderPipeline renderPipeline,
      GpuTextureView gpuTextureView,
      int count3,
      int count4,
      SimpleFramebuffer simpleFramebuffer,
      float value11,
      float value12,
      float value13,
      float value14,
      float value15,
      GpuSampler gpuSampler
   ) {
      if (gpuTextureView != null && simpleFramebuffer != null) {
         GpuBuffer gpuBuffer = this.getQuadBuffer();
         if (gpuBuffer != null) {
            GpuBuffer gpuBuffer2 = this.ensureBuffer2();
            if (gpuBuffer2 != null) {
               CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
               ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
               GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = memoryStack.calloc(48);
                  byteBuffer.putFloat(0, value12);
                  byteBuffer.putFloat(4, value13);
                  byteBuffer.putFloat(8, value14);
                  byteBuffer.putFloat(12, value15);
                  byteBuffer.putFloat(16, value11 / Math.max(count3, 1));
                  byteBuffer.putFloat(20, value11 / Math.max(count4, 1));
                  byteBuffer.putFloat(32, 0.0F);
                  byteBuffer.putFloat(36, 0.0F);
                  byteBuffer.putFloat(40, 0.0F);
                  byteBuffer.putFloat(44, 0.0F);
                  byteBuffer.position(0);
                  commandEncoder.writeToBuffer(gpuBuffer2.slice(0L, 48L), byteBuffer);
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

               try (RenderPass local2822_17x = commandEncoder.createRenderPass(
                     () -> "apple_glow_kawase", simpleFramebuffer.getColorAttachmentView(), OptionalInt.of(0), null, OptionalDouble.empty()
                  )) {
                  local2822_17x.setPipeline(renderPipeline);
                  local2822_17x.bindTexture("Sampler0", gpuTextureView, gpuSampler);
                  local2822_17x.setUniform("KawaseParams", gpuBuffer2);
                  local2822_17x.setVertexBuffer(0, gpuBuffer);
                  local2822_17x.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                  local2822_17x.drawIndexed(0, 0, 6, 1);
               }
            }
         }
      }
   }

   private static void writeSpans(ByteBuffer byteBuffer, GlowCompositeDrawData glowCompositeDrawData) {
      float[] floatArray = glowCompositeDrawData.spans();
      int spanCount2 = glowCompositeDrawData.spanCount();
      if (floatArray != null && spanCount2 > 0) {
         float effectivePad2 = glowCompositeDrawData.effectivePad();
         float value11 = Math.min(
            Math.min(glowCompositeDrawData.radiusTopLeft(), glowCompositeDrawData.radiusTopRight()), Math.min(glowCompositeDrawData.radiusBottomRight(), glowCompositeDrawData.radiusBottomLeft())
         );
         int count3 = 80;
         byteBuffer.putFloat(count3, Math.min(spanCount2, 64));
         byteBuffer.putFloat(count3 + 4, value11);
         byteBuffer.putFloat(count3 + 8, glowCompositeDrawData.leftAligned());
         byteBuffer.putFloat(count3 + 12, glowCompositeDrawData.bottomAnchored() > 0.5F ? 0.0F : 1.0F);
         int count4 = count3 + 16;
         int count5 = Math.min(spanCount2, 64);
         float height2 = glowCompositeDrawData.height() + effectivePad2 * 2.0F;

         for (int index = 0; index < count5; index++) {
            int count6 = index * 4;
            float value12 = floatArray[count6] + effectivePad2;
            float value13 = floatArray[count6 + 1] + effectivePad2;
            float value14 = floatArray[count6 + 2] + effectivePad2;
            float value15 = floatArray[count6 + 3] + effectivePad2;
            float value16 = height2 - value15;
            float value17 = height2 - value14;
            int count7 = count4 + index * 4 * 4;
            byteBuffer.putFloat(count7, value12);
            byteBuffer.putFloat(count7 + 4, value13);
            byteBuffer.putFloat(count7 + 8, value16);
            byteBuffer.putFloat(count7 + 12, value17);
         }
      }
   }

   public void upload() {
      if (!this.glowCompositeDrawDatas.isEmpty() && this.flag) {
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

   public static GlowCompositeRenderer getInstance2() {
      GlowCompositeRenderer currentGlowCompositeRenderer = glowCompositeRenderer;
      if (currentGlowCompositeRenderer == null) {
         synchronized (GlowCompositeRenderer.class) {
            currentGlowCompositeRenderer = glowCompositeRenderer;
            if (currentGlowCompositeRenderer == null) {
               currentGlowCompositeRenderer = new GlowCompositeRenderer();
               glowCompositeRenderer = currentGlowCompositeRenderer;
            }
         }
      }

      return currentGlowCompositeRenderer;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   private GpuBuffer getUploadedBuffer() {
      if (!this.flag && this.gpuBuffer4 != null) {
         return this.gpuBuffer4;
      }

      this.upload();
      if (!this.flag && this.gpuBuffer4 != null) {
         return this.gpuBuffer4;
      }

      this.closeBuffer();
      MemoryStack memoryStack = MemoryStack.stackPush();

      GpuBuffer gpuBuffer;
      try {
         ByteBuffer byteBuffer = this.writeUniforms(memoryStack);
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_params", 128, byteBuffer);
         this.flag = false;
         gpuBuffer = this.gpuBuffer4;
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

   private static void writeInstance(
      ByteBuffer byteBuffer, int count3, GlowCompositeDrawData glowCompositeDrawData, float value11, float value12, float value13, float value14
   ) {
      int count4 = count3 * 5 * 4 * 4;
      byteBuffer.putFloat(count4, glowCompositeDrawData.radiusTopLeft());
      byteBuffer.putFloat(count4 + 4, glowCompositeDrawData.radiusTopRight());
      byteBuffer.putFloat(count4 + 8, glowCompositeDrawData.radiusBottomRight());
      byteBuffer.putFloat(count4 + 12, glowCompositeDrawData.radiusBottomLeft());
      byteBuffer.putFloat(count4 + 16, glowCompositeDrawData.width());
      byteBuffer.putFloat(count4 + 20, glowCompositeDrawData.height());
      byteBuffer.putFloat(count4 + 24, glowCompositeDrawData.effectivePad());
      byteBuffer.putFloat(count4 + 28, 2.0F);
      int color2 = glowCompositeDrawData.color();
      byteBuffer.putFloat(count4 + 32, (color2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 36, (color2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 40, (color2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 44, glowCompositeDrawData.intensity() * glowCompositeDrawData.alpha());
      byteBuffer.putFloat(count4 + 48, value11);
      byteBuffer.putFloat(count4 + 52, value12);
      byteBuffer.putFloat(count4 + 56, value13);
      byteBuffer.putFloat(count4 + 60, value14);
      int secondColor2 = glowCompositeDrawData.secondColor();
      byteBuffer.putFloat(count4 + 64, (secondColor2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 68, (secondColor2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 72, (secondColor2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 76, glowCompositeDrawData.colorOffset());
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.glowCompositeDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("GlowParamsArray", gpuBuffer);
         }
      }
   }

   private void composite(SimpleFramebuffer simpleFramebuffer, SimpleFramebuffer simpleFramebuffer2, SimpleFramebuffer simpleFramebuffer3, GpuSampler gpuSampler) {
      if (simpleFramebuffer != null && simpleFramebuffer2 != null && simpleFramebuffer3 != null) {
         GpuBuffer gpuBuffer = this.getQuadBuffer();
         GpuBuffer gpuBuffer2 = this.ensureBuffer2();
         if (gpuBuffer != null && gpuBuffer2 != null) {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);
            MemoryStack memoryStack = MemoryStack.stackPush();

            try {
               ByteBuffer byteBuffer = memoryStack.calloc(48);
               byteBuffer.putFloat(0, 0.0F);
               byteBuffer.putFloat(4, 0.0F);
               byteBuffer.putFloat(8, 1.0F);
               byteBuffer.putFloat(12, 1.0F);
               byteBuffer.position(0);
               commandEncoder.writeToBuffer(gpuBuffer2.slice(0L, 48L), byteBuffer);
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

            try (RenderPass local2830_10x = commandEncoder.createRenderPass(
                  () -> "apple_glow_cutout", simpleFramebuffer3.getColorAttachmentView(), OptionalInt.of(0), null, OptionalDouble.empty()
               )) {
               local2830_10x.setPipeline(value6);
               local2830_10x.bindTexture("Sampler0", simpleFramebuffer.getColorAttachmentView(), gpuSampler);
               local2830_10x.bindTexture("Sampler1", simpleFramebuffer2.getColorAttachmentView(), gpuSampler);
               local2830_10x.setUniform("KawaseParams", gpuBuffer2);
               local2830_10x.setVertexBuffer(0, gpuBuffer);
               local2830_10x.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               local2830_10x.drawIndexed(0, 0, 6, 1);
            }
         }
      }
   }

   public void submit(GlowCompositeDrawData glowCompositeDrawData) {
      this.submitTo(this.drawContext2, glowCompositeDrawData);
   }

   private SimpleFramebuffer resizeTarget(SimpleFramebuffer simpleFramebuffer, String text, int count3, int count4) {
      if (simpleFramebuffer == null) {
         return new SimpleFramebuffer(text, count3, count4, false);
      }

      if (simpleFramebuffer.textureWidth != count3 || simpleFramebuffer.textureHeight != count4) {
         simpleFramebuffer.resize(count3, count4);
      }

      return simpleFramebuffer;
   }

   private GpuBuffer ensureSpanBuffer(int count3) {
      if (this.gpuBuffer8 == null || this.gpuBuffer8.isClosed() || this.gpuBuffer8.size() < count3) {
         if (this.gpuBuffer8 != null) {
            this.gpuBuffer8.close();
         }

         int highestOneBit2 = Integer.highestOneBit(Math.max(count3, 2) - 1) << 1;
         this.gpuBuffer8 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_src_params", 136, highestOneBit2);
      }

      return this.gpuBuffer8;
   }

   private ByteBuffer ensureSpanScratch(int count3) {
      if (this.byteBuffer5 == null || this.byteBuffer5.capacity() < count3) {
         if (this.byteBuffer5 != null) {
            MemoryUtil.memFree(this.byteBuffer5);
         }

         this.byteBuffer5 = MemoryUtil.memAlloc(count3);
      }

      this.byteBuffer5.clear();
      return this.byteBuffer5;
   }

   private SimpleFramebuffer acquireTempTarget(int count3, int count4, int count5) {
      while (this.simpleFramebuffers3.size() <= count3) {
         this.simpleFramebuffers3.add(null);
      }

      SimpleFramebuffer simpleFramebuffer = this.resizeTarget(this.simpleFramebuffers3.get(count3), "apple_glow_result_" + count3, count4, count5);
      this.simpleFramebuffers3.set(count3, simpleFramebuffer);
      return simpleFramebuffer;
   }

   private GpuBuffer getQuadBuffer() {
      if (this.gpuBuffer6 != null) {
         return this.gpuBuffer6;
      }

      try (
         BufferAllocator bufferAllocator = new BufferAllocator(4 * VertexFormats.POSITION.getVertexSize());
         BuiltBuffer builtBuffer = this.buildQuad(bufferAllocator);
      ) {
         this.gpuBuffer6 = RenderSystem.getDevice().createBuffer(() -> "apple_glow_fullscreen_quad", 32, builtBuffer.getBuffer());
      }

      return this.gpuBuffer6;
   }

   private record GlowCompositeEntry(GlowCompositeDrawData glow, GlowDrawBatch capture, Matrix3x2f pose) {
   }
}
