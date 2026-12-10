package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.render.GradientSplitBuffer;
import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.ShapeDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.BlurDrawData;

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

public final class ShapeRenderer implements AutoCloseable {
   static final int count = 16;
   static final int count2 = 64;
   static final int count3 = 73;
   private static volatile ShapeRenderer shapeRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/shape"))
      .withVertexShader(of2("ui/shape/shape"))
      .withFragmentShader(of2("ui/shape/shape"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("ShapeParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("PaletteParams", UniformType.UNIFORM_BUFFER)
      .withUniform("SplitParams", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<ShapeDrawData> shapeDrawDatas = new ArrayList<>(32);
   private final List<BlurDrawBatch> blurDrawBatchs = new ArrayList<>(32);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer4;
   private boolean flag = true;

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer4 != null && !this.gpuBuffer4.isClosed() && this.gpuBuffer4.size() >= 18688L) {
         return this.gpuBuffer4;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_shape_params", 136, 18688L);
         return this.gpuBuffer4;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private static float max2(float value6, float value7, float value8) {
      return Math.max(value7, Math.min(value8, value6));
   }

   public void upload() {
      if (!this.shapeDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.shapeDrawDatas);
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

   public void drawOnce(DrawContext drawContext, ShapeDrawData shapeDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(shapeDrawData);
      this.endContext();
   }

   private void drawBlur(DrawContext drawContext, ShapeDrawData shapeDrawData) {
      if (drawContext != null && shapeDrawData != null && shapeDrawData.visible()) {
         try {
            ShapeDrawData shapeDrawData2 = this.clampData(shapeDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            BlurDrawBatch blurDrawBatch = new BlurDrawBatch();
            BatchedBlurRenderer.getInstance2()
               .submitTo(
                  drawContext,
                  new BlurDrawData(
                     shapeDrawData2.x(),
                     shapeDrawData2.y(),
                     shapeDrawData2.width(),
                     shapeDrawData2.height(),
                     shapeDrawData2.radiusTopLeft(),
                     shapeDrawData2.radiusTopRight(),
                     shapeDrawData2.radiusBottomRight(),
                     shapeDrawData2.radiusBottomLeft(),
                     1.0F,
                     shapeDrawData2.blurRadius(),
                     -1
                  ),
                  blurDrawBatch
               );
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new ShapeRenderState(matrix3x2f, shapeDrawData2, ScissorStack.getPeek(), blurDrawBatch));
         } catch (RuntimeException exception) {
         }
      }
   }

   public static ShapeRenderer getInstance() {
      ShapeRenderer currentShapeRenderer = shapeRenderer;
      if (currentShapeRenderer == null) {
         synchronized (ShapeRenderer.class) {
            currentShapeRenderer = shapeRenderer;
            if (currentShapeRenderer == null) {
               currentShapeRenderer = new ShapeRenderer();
               shapeRenderer = currentShapeRenderer;
            }
         }
      }

      return currentShapeRenderer;
   }

   public void clear2() {
      this.shapeDrawDatas.clear();
      this.blurDrawBatchs.clear();
      this.flag = false;
   }

   public static void shutdown() {
      ShapeRenderer currentShapeRenderer = shapeRenderer;
      if (currentShapeRenderer != null) {
         currentShapeRenderer.close();
         shapeRenderer = null;
      }
   }

   private ShapeRenderer() {
   }

   private static void putColor(ByteBuffer byteBuffer, int count4, int count5) {
      byteBuffer.putFloat(count4, (count5 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 4, (count5 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 8, (count5 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count4 + 12, (count5 >>> 24 & 0xFF) / 255.0F);
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<ShapeDrawData> list) {
      int count4 = Math.max(1, list.size()) * 73 * 4 * 4;
      ByteBuffer byteBuffer = memoryStack.calloc(count4);

      for (int index = 0; index < list.size(); index++) {
         ShapeDrawData shapeDrawData = list.get(index);
         int count5 = index * 73 * 4 * 4;
         byteBuffer.putFloat(count5, shapeDrawData.radiusTopLeft());
         byteBuffer.putFloat(count5 + 4, shapeDrawData.radiusTopRight());
         byteBuffer.putFloat(count5 + 8, shapeDrawData.radiusBottomRight());
         byteBuffer.putFloat(count5 + 12, shapeDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count5 + 16, shapeDrawData.width());
         byteBuffer.putFloat(count5 + 20, shapeDrawData.height());
         byteBuffer.putFloat(count5 + 24, spanCoverage(shapeDrawData));
         byteBuffer.putFloat(count5 + 28, Math.max(shapeDrawData.squirt(), 0.001F));
         byteBuffer.putFloat(count5 + 32, shapeDrawData.globalAlpha());
         byteBuffer.putFloat(count5 + 36, shapeDrawData.fresnelPower());
         byteBuffer.putFloat(count5 + 40, shapeDrawData.baseAlpha());
         byteBuffer.putFloat(count5 + 44, shapeDrawData.fresnelMix());
         putColor(byteBuffer, count5 + 48, shapeDrawData.fresnelColor());
         byteBuffer.putFloat(count5 + 48, shapeDrawData.splitIndex());
         byteBuffer.putFloat(count5 + 64, shapeDrawData.fresnelInvert() ? 1.0F : 0.0F);
         byteBuffer.putFloat(count5 + 68, shapeDrawData.distortStrength());
         byteBuffer.putFloat(count5 + 72, shapeDrawData.z());
         byteBuffer.putFloat(count5 + 76, shapeDrawData.colorOffset());
         putColor(byteBuffer, count5 + 80, shapeDrawData.color());
         putColor(byteBuffer, count5 + 96, shapeDrawData.secondColor());
         BlurDrawBatch blurDrawBatch = index < this.blurDrawBatchs.size() ? this.blurDrawBatchs.get(index) : null;
         if (blurDrawBatch != null) {
            byteBuffer.putFloat(count5 + 112, blurDrawBatch.value2);
            byteBuffer.putFloat(count5 + 116, blurDrawBatch.value3);
            byteBuffer.putFloat(count5 + 120, blurDrawBatch.value4);
            byteBuffer.putFloat(count5 + 124, blurDrawBatch.value5);
         }

         int spanCount2 = shapeDrawData.spanCount();
         byteBuffer.putFloat(count5 + 128, spanCount2);
         byteBuffer.putFloat(count5 + 132, shapeDrawData.innerRadius());
         byteBuffer.putFloat(count5 + 136, shapeDrawData.leftAligned());
         byteBuffer.putFloat(count5 + 140, shapeDrawData.bottomAnchored());
         float[] floatArray = shapeDrawData.spans();
         int count6 = Math.min(spanCount2, 64);

         for (int index2 = 0; index2 < count6; index2++) {
            int count7 = index2 * 4;
            byteBuffer.putFloat(count5 + 144 + index2 * 16, floatArray[count7]);
            byteBuffer.putFloat(count5 + 144 + index2 * 16 + 4, floatArray[count7 + 1]);
            byteBuffer.putFloat(count5 + 144 + index2 * 16 + 8, floatArray[count7 + 2]);
            byteBuffer.putFloat(count5 + 144 + index2 * 16 + 12, floatArray[count7 + 3]);
         }
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   @Override
   public void close() {
      this.shapeDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private void closeBuffer() {
      if (this.gpuBuffer4 != null) {
         this.gpuBuffer4.close();
         this.gpuBuffer4 = null;
      }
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
         ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.shapeDrawDatas);
         this.gpuBuffer4 = RenderSystem.getDevice().createBuffer(() -> "apple_shape_params", 128, byteBuffer);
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

   private static float spanCoverage(ShapeDrawData shapeDrawData) {
      int count4 = Math.min(shapeDrawData.spanCount(), 64);
      float[] floatArray = shapeDrawData.spans();
      if (count4 > 0 && floatArray != null) {
         float value6 = Float.MAX_VALUE;

         for (int index = 0; index < count4; index++) {
            float value7 = floatArray[index * 4 + 2];
            float value8 = floatArray[index * 4 + 3];
            float value9 = value8 - value7;
            if (value9 > 0.001F) {
               value6 = Math.min(value6, value9);
            }
         }

         return value6 == Float.MAX_VALUE ? 0.0F : Math.max(value6 * 0.5F, 1.5F);
      } else {
         return 0.0F;
      }
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.shapeDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("ShapeParamsArray", gpuBuffer);
         }

         GpuBuffer gpuBuffer2 = ThemePaletteBuffer.getBuffer();
         if (gpuBuffer2 != null) {
            renderPass.setUniform("PaletteParams", gpuBuffer2);
         }

         GpuBuffer gpuBuffer3 = GradientSplitBuffer.getBuffer();
         if (gpuBuffer3 != null) {
            renderPass.setUniform("SplitParams", gpuBuffer3);
         }
      }
   }

   int enqueue(ShapeDrawData shapeDrawData, BlurDrawBatch blurDrawBatch) {
      int size2 = this.shapeDrawDatas.size();
      if (size2 == 16) {
         return -1;
      }

      this.shapeDrawDatas.add(shapeDrawData);
      this.blurDrawBatchs.add(blurDrawBatch);
      this.flag = true;
      return size2;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private ShapeDrawData clampData(ShapeDrawData shapeDrawData) {
      float value6 = Math.max(0.0F, Math.min(shapeDrawData.width(), shapeDrawData.height()) * 0.5F);
      float radiusTopLeft2 = max2(shapeDrawData.radiusTopLeft(), 0.0F, value6);
      float radiusTopRight2 = max2(shapeDrawData.radiusTopRight(), 0.0F, value6);
      float radiusBottomRight2 = max2(shapeDrawData.radiusBottomRight(), 0.0F, value6);
      float radiusBottomLeft2 = max2(shapeDrawData.radiusBottomLeft(), 0.0F, value6);
      float globalAlpha2 = max2(shapeDrawData.globalAlpha(), 0.0F, 1.0F);
      float value7 = Math.max(shapeDrawData.fresnelPower(), 0.001F);
      float baseAlpha2 = max2(shapeDrawData.baseAlpha(), 0.0F, 1.0F);
      float fresnelMix2 = max2(shapeDrawData.fresnelMix(), 0.0F, 1.0F);
      float value8 = Math.max(shapeDrawData.squirt(), 0.001F);
      float finite = Float.isFinite(shapeDrawData.blurRadius()) ? max2(shapeDrawData.blurRadius(), 0.1F, 64.0F) : 0.1F;
      float finite2 = Float.isFinite(shapeDrawData.colorOffset()) ? shapeDrawData.colorOffset() : 0.0F;
      finite2 -= (float)Math.floor(finite2);
      return radiusTopLeft2 == shapeDrawData.radiusTopLeft()
            && radiusTopRight2 == shapeDrawData.radiusTopRight()
            && radiusBottomRight2 == shapeDrawData.radiusBottomRight()
            && radiusBottomLeft2 == shapeDrawData.radiusBottomLeft()
            && globalAlpha2 == shapeDrawData.globalAlpha()
            && value7 == shapeDrawData.fresnelPower()
            && baseAlpha2 == shapeDrawData.baseAlpha()
            && fresnelMix2 == shapeDrawData.fresnelMix()
            && value8 == shapeDrawData.squirt()
            && finite == shapeDrawData.blurRadius()
            && finite2 == shapeDrawData.colorOffset()
         ? shapeDrawData
         : new ShapeDrawData(
            shapeDrawData.x(),
            shapeDrawData.y(),
            shapeDrawData.width(),
            shapeDrawData.height(),
            shapeDrawData.spans(),
            shapeDrawData.spanCount(),
            shapeDrawData.innerRadius(),
            radiusTopLeft2,
            radiusTopRight2,
            radiusBottomRight2,
            radiusBottomLeft2,
            shapeDrawData.color(),
            globalAlpha2,
            value7,
            shapeDrawData.fresnelColor(),
            baseAlpha2,
            shapeDrawData.fresnelInvert(),
            fresnelMix2,
            shapeDrawData.distortStrength(),
            value8,
            shapeDrawData.z(),
            finite,
            shapeDrawData.secondColor(),
            finite2,
            shapeDrawData.leftAligned(),
            shapeDrawData.bottomAnchored(),
            shapeDrawData.splitIndex()
         );
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   public void submit(ShapeDrawData shapeDrawData) {
      this.drawBlur(this.drawContext2, shapeDrawData);
   }
}
