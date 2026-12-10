package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.OutlineDrawData;
import dev.wtfpolar.overlay.render.RoundedClipStack;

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
import org.lwjgl.system.MemoryUtil;

public final class OutlineDefaultRenderer implements AutoCloseable {
   private static volatile OutlineDefaultRenderer outlineDefaultRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/outline_default"))
      .withVertexShader(of2("core/outline_default"))
      .withFragmentShader(of2("core/outline_default"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("OutlineParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("OutlineParamsArray2", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<OutlineDrawData> outlineDrawDatas = new ArrayList<>(128);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private ByteBuffer byteBuffer2;
   private boolean flag = true;

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.outlineDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("OutlineParamsArray", gpuBuffer.slice(0L, 65536L));
            renderPass.setUniform("OutlineParamsArray2", gpuBuffer.slice(65536L, 65536L));
         }
      }
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   private void submitTo(DrawContext drawContext, OutlineDrawData outlineDrawData) {
      if (drawContext != null && outlineDrawData != null && outlineDrawData.visible()) {
         try {
            OutlineDrawData outlineDrawData2 = this.clampData(outlineDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new OutlineRenderState(matrix3x2f, outlineDrawData2, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   private OutlineDefaultRenderer() {
   }

   public void submit(OutlineDrawData outlineDrawData) {
      this.submitTo(this.drawContext2, outlineDrawData);
   }

   private OutlineDrawData clampData(OutlineDrawData outlineDrawData) {
      float value2 = Math.max(0.0F, Math.min(outlineDrawData.width(), outlineDrawData.height()) * 0.5F);
      float value3 = Math.max(0.0F, Math.min(outlineDrawData.width(), outlineDrawData.height()) * 0.5F);
      float[] floatArray = null;
      if (RoundedClipStack.isFlag()) {
         floatArray = new float[]{
            RoundedClipStack.getValue(),
            RoundedClipStack.getValue2(),
            RoundedClipStack.getValue3(),
            RoundedClipStack.getValue4(),
            RoundedClipStack.getValue5(),
            RoundedClipStack.getValue6(),
            RoundedClipStack.getValue7(),
            RoundedClipStack.getValue8()
         };
      }

      return new OutlineDrawData(
         outlineDrawData.x(),
         outlineDrawData.y(),
         outlineDrawData.width(),
         outlineDrawData.height(),
         max2(outlineDrawData.radiusTopLeft(), 0.0F, value2),
         max2(outlineDrawData.radiusTopRight(), 0.0F, value2),
         max2(outlineDrawData.radiusBottomRight(), 0.0F, value2),
         max2(outlineDrawData.radiusBottomLeft(), 0.0F, value2),
         max2(outlineDrawData.thickness(), 0.0F, value3),
         outlineDrawData.colorTopLeft(),
         outlineDrawData.colorTopRight(),
         outlineDrawData.colorBottomRight(),
         outlineDrawData.colorBottomLeft(),
         Math.max(outlineDrawData.smoothness(), 0.0F),
         floatArray
      );
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void clear2() {
      this.outlineDrawDatas.clear();
      this.flag = false;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public static void shutdown() {
      OutlineDefaultRenderer currentOutlineDefaultRenderer = outlineDefaultRenderer;
      if (currentOutlineDefaultRenderer != null) {
         currentOutlineDefaultRenderer.close();
         outlineDefaultRenderer = null;
      }
   }

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public void drawOnce(DrawContext drawContext, OutlineDrawData outlineDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(outlineDrawData);
      this.endContext();
   }

   int enqueue(OutlineDrawData outlineDrawData) {
      int size2 = this.outlineDrawDatas.size();
      if (size2 == 1024) {
         return -1;
      }

      this.outlineDrawDatas.add(outlineDrawData);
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

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   @Override
   public void close() {
      this.outlineDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
      if (this.byteBuffer2 != null) {
         MemoryUtil.memFree(this.byteBuffer2);
         this.byteBuffer2 = null;
      }
   }

   public static OutlineDefaultRenderer getInstance() {
      OutlineDefaultRenderer currentOutlineDefaultRenderer = outlineDefaultRenderer;
      if (currentOutlineDefaultRenderer == null) {
         synchronized (OutlineDefaultRenderer.class) {
            currentOutlineDefaultRenderer = outlineDefaultRenderer;
            if (currentOutlineDefaultRenderer == null) {
               currentOutlineDefaultRenderer = new OutlineDefaultRenderer();
               outlineDefaultRenderer = currentOutlineDefaultRenderer;
            }
         }
      }

      return currentOutlineDefaultRenderer;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 131072L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_outline_default_params", 136, 131072L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private ByteBuffer writeInstances(List<OutlineDrawData> list) {
      int count = Math.min(131072, list.size() * 8 * 4 * 4);
      if (count <= 0) {
         return null;
      }

      if (this.byteBuffer2 == null) {
         this.byteBuffer2 = MemoryUtil.memCalloc(131072);
      }

      ByteBuffer byteBuffer = this.byteBuffer2;
      byteBuffer.clear();
      MemoryUtil.memSet(MemoryUtil.memAddress(byteBuffer), 0, count);

      for (int index = 0; index < list.size(); index++) {
         OutlineDrawData outlineDrawData = list.get(index);
         int count2 = index * 8 * 4 * 4;
         byteBuffer.putFloat(count2, outlineDrawData.radiusTopLeft());
         byteBuffer.putFloat(count2 + 4, outlineDrawData.radiusTopRight());
         byteBuffer.putFloat(count2 + 8, outlineDrawData.radiusBottomRight());
         byteBuffer.putFloat(count2 + 12, outlineDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count2 + 16, outlineDrawData.width());
         byteBuffer.putFloat(count2 + 20, outlineDrawData.height());
         byteBuffer.putFloat(count2 + 24, outlineDrawData.thickness());
         byteBuffer.putFloat(count2 + 28, outlineDrawData.smoothness());
         putColor(byteBuffer, count2 + 32, outlineDrawData.colorTopLeft());
         putColor(byteBuffer, count2 + 48, outlineDrawData.colorTopRight());
         putColor(byteBuffer, count2 + 64, outlineDrawData.colorBottomRight());
         putColor(byteBuffer, count2 + 80, outlineDrawData.colorBottomLeft());
         float[] floatArray = outlineDrawData.scissor();
         if (floatArray != null) {
            float value2 = GuiScale.baseScale();
            float value3 = GuiScale.guiScaleFactor();
            byteBuffer.putFloat(count2 + 96, floatArray[0] * value2);
            byteBuffer.putFloat(count2 + 100, value3 - (floatArray[1] + floatArray[3]) * value2);
            byteBuffer.putFloat(count2 + 104, floatArray[2] * value2);
            byteBuffer.putFloat(count2 + 108, floatArray[3] * value2);
            byteBuffer.putFloat(count2 + 112, floatArray[7] * value2);
            byteBuffer.putFloat(count2 + 116, floatArray[6] * value2);
            byteBuffer.putFloat(count2 + 120, floatArray[5] * value2);
            byteBuffer.putFloat(count2 + 124, floatArray[4] * value2);
         }
      }

      byteBuffer.limit(count).position(0);
      return byteBuffer;
   }

   public void upload() {
      if (!this.outlineDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            ByteBuffer byteBuffer = this.writeInstances(this.outlineDrawDatas);
            if (byteBuffer != null && byteBuffer.remaining() > 0) {
               try {
                  RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
                  this.flag = false;
               } catch (RuntimeException exception) {
                  this.flag = true;
               }
            }
         }
      }
   }

   public void endContext() {
      this.drawContext2 = null;
   }
}
