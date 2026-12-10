package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.render.RectDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;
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

public final class RectDefaultRenderer implements AutoCloseable {
   private static volatile RectDefaultRenderer rectDefaultRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/rect_default"))
      .withVertexShader(of2("core/rect_default"))
      .withFragmentShader(of2("core/rect_default"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("RectangleParamsArray", UniformType.UNIFORM_BUFFER)
      .withUniform("RectangleParamsArray2", UniformType.UNIFORM_BUFFER)
      .withUniform("PaletteParams", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<RectDrawData> rectDrawDatas = new ArrayList<>(128);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer3;
   private ByteBuffer byteBuffer2;
   private boolean flag = true;

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public void endContext() {
      this.drawContext2 = null;
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   public static RectDefaultRenderer getInstance() {
      RectDefaultRenderer currentRectDefaultRenderer = rectDefaultRenderer;
      if (currentRectDefaultRenderer == null) {
         synchronized (RectDefaultRenderer.class) {
            currentRectDefaultRenderer = rectDefaultRenderer;
            if (currentRectDefaultRenderer == null) {
               currentRectDefaultRenderer = new RectDefaultRenderer();
               rectDefaultRenderer = currentRectDefaultRenderer;
            }
         }
      }

      return currentRectDefaultRenderer;
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   public void drawOnce(DrawContext drawContext, RectDrawData rectDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(rectDrawData);
      this.endContext();
   }

   public static void shutdown() {
      RectDefaultRenderer currentRectDefaultRenderer = rectDefaultRenderer;
      if (currentRectDefaultRenderer != null) {
         currentRectDefaultRenderer.close();
         rectDefaultRenderer = null;
      }
   }

   int enqueue(RectDrawData rectDrawData) {
      int size2 = this.rectDrawDatas.size();
      if (size2 == 1024) {
         return -1;
      }

      this.rectDrawDatas.add(rectDrawData);
      this.flag = true;
      return size2;
   }

   public void upload() {
      if (!this.rectDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            ByteBuffer byteBuffer = this.writeInstances(this.rectDrawDatas);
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

   public void submit(RectDrawData rectDrawData) {
      this.submitTo(this.drawContext2, rectDrawData);
   }

   public void clear2() {
      this.rectDrawDatas.clear();
      this.flag = false;
   }

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   private RectDefaultRenderer() {
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer3 != null && !this.gpuBuffer3.isClosed() && this.gpuBuffer3.size() >= 131072L) {
         return this.gpuBuffer3;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer3 = RenderSystem.getDevice().createBuffer(() -> "apple_rect_default_params", 136, 131072L);
         return this.gpuBuffer3;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private void submitTo(DrawContext drawContext, RectDrawData rectDrawData) {
      if (drawContext != null && rectDrawData != null && rectDrawData.visible()) {
         try {
            RectDrawData rectDrawData2 = this.clampData(rectDrawData);
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new RectRenderState(matrix3x2f, rectDrawData2, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   private void closeBuffer() {
      if (this.gpuBuffer3 != null) {
         this.gpuBuffer3.close();
         this.gpuBuffer3 = null;
      }
   }

   private GpuBuffer getUploadedBuffer() {
      if (!this.flag && this.gpuBuffer3 != null) {
         return this.gpuBuffer3;
      }

      this.upload();
      if (!this.flag && this.gpuBuffer3 != null) {
         return this.gpuBuffer3;
      }

      this.closeBuffer();
      this.upload();
      return this.gpuBuffer3;
   }

   private RectDrawData clampData(RectDrawData rectDrawData) {
      float value2 = Math.max(0.0F, Math.min(rectDrawData.width(), rectDrawData.height()) * 0.5F);
      float value3 = 0.0F;
      float value4 = 0.0F;
      float value5 = 0.0F;
      float value6 = 0.0F;
      float value7 = 0.0F;
      float value8 = 0.0F;
      float value9 = 0.0F;
      float value10 = 0.0F;
      if (RoundedClipStack.isFlag()) {
         value3 = RoundedClipStack.getValue();
         value4 = RoundedClipStack.getValue2();
         value5 = RoundedClipStack.getValue3();
         value6 = RoundedClipStack.getValue4();
         value7 = RoundedClipStack.getValue5();
         value8 = RoundedClipStack.getValue6();
         value9 = RoundedClipStack.getValue7();
         value10 = RoundedClipStack.getValue8();
      } else {
         value3 = rectDrawData.scissorX();
         value4 = rectDrawData.scissorY();
         value5 = rectDrawData.scissorWidth();
         value6 = rectDrawData.scissorHeight();
         value7 = rectDrawData.scissorRadiusTopLeft();
         value8 = rectDrawData.scissorRadiusTopRight();
         value9 = rectDrawData.scissorRadiusBottomRight();
         value10 = rectDrawData.scissorRadiusBottomLeft();
      }

      return new RectDrawData(
         Math.round(rectDrawData.x() * GuiScale.baseScale()) / GuiScale.baseScale(),
         Math.round(rectDrawData.y() * GuiScale.baseScale()) / GuiScale.baseScale(),
         Math.max(
            (
                  Math.round((rectDrawData.x() + rectDrawData.width()) * GuiScale.baseScale())
                     - Math.round(rectDrawData.x() * GuiScale.baseScale())
               )
               / GuiScale.baseScale(),
            1.0F / GuiScale.baseScale()
         ),
         Math.max(
            (
                  Math.round((rectDrawData.y() + rectDrawData.height()) * GuiScale.baseScale())
                     - Math.round(rectDrawData.y() * GuiScale.baseScale())
               )
               / GuiScale.baseScale(),
            1.0F / GuiScale.baseScale()
         ),
         max2(rectDrawData.radiusTopLeft(), 0.0F, value2),
         max2(rectDrawData.radiusTopRight(), 0.0F, value2),
         max2(rectDrawData.radiusBottomRight(), 0.0F, value2),
         max2(rectDrawData.radiusBottomLeft(), 0.0F, value2),
         rectDrawData.colorTopLeft(),
         rectDrawData.colorTopRight(),
         rectDrawData.colorBottomRight(),
         rectDrawData.colorBottomLeft(),
         Math.max(rectDrawData.smoothness(), 0.0F),
         value3,
         value4,
         value5,
         value6,
         value7,
         value8,
         value9,
         value10,
         rectDrawData.paletteMode(),
         rectDrawData.paletteTint(),
         rectDrawData.paletteAlpha()
      );
   }

   private ByteBuffer writeInstances(List<RectDrawData> list) {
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
         RectDrawData rectDrawData = list.get(index);
         int count2 = index * 8 * 4 * 4;
         byteBuffer.putFloat(count2, rectDrawData.radiusTopLeft());
         byteBuffer.putFloat(count2 + 4, rectDrawData.radiusTopRight());
         byteBuffer.putFloat(count2 + 8, rectDrawData.radiusBottomRight());
         byteBuffer.putFloat(count2 + 12, rectDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count2 + 16, rectDrawData.width());
         byteBuffer.putFloat(count2 + 20, rectDrawData.height());
         byteBuffer.putFloat(count2 + 24, rectDrawData.smoothness());
         byteBuffer.putFloat(count2 + 28, rectDrawData.paletteMode());
         if (rectDrawData.paletteMode() != 0) {
            byteBuffer.putFloat(count2 + 32, rectDrawData.paletteTint());
            byteBuffer.putFloat(count2 + 36, rectDrawData.paletteAlpha());
         } else {
            putColor(byteBuffer, count2 + 32, rectDrawData.colorTopLeft());
            putColor(byteBuffer, count2 + 48, rectDrawData.colorTopRight());
            putColor(byteBuffer, count2 + 64, rectDrawData.colorBottomRight());
            putColor(byteBuffer, count2 + 80, rectDrawData.colorBottomLeft());
         }

         float value2 = GuiScale.baseScale();
         float value3 = GuiScale.guiScaleFactor();
         byteBuffer.putFloat(count2 + 96, rectDrawData.scissorX() * value2);
         byteBuffer.putFloat(count2 + 100, value3 - (rectDrawData.scissorY() + rectDrawData.scissorHeight()) * value2);
         byteBuffer.putFloat(count2 + 104, rectDrawData.scissorWidth() * value2);
         byteBuffer.putFloat(count2 + 108, rectDrawData.scissorHeight() * value2);
         byteBuffer.putFloat(count2 + 112, rectDrawData.scissorRadiusBottomLeft() * value2);
         byteBuffer.putFloat(count2 + 116, rectDrawData.scissorRadiusBottomRight() * value2);
         byteBuffer.putFloat(count2 + 120, rectDrawData.scissorRadiusTopRight() * value2);
         byteBuffer.putFloat(count2 + 124, rectDrawData.scissorRadiusTopLeft() * value2);
      }

      byteBuffer.limit(count).position(0);
      return byteBuffer;
   }

   @Override
   public void close() {
      this.rectDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
      if (this.byteBuffer2 != null) {
         MemoryUtil.memFree(this.byteBuffer2);
         this.byteBuffer2 = null;
      }
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.rectDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("RectangleParamsArray", gpuBuffer.slice(0L, 65536L));
            renderPass.setUniform("RectangleParamsArray2", gpuBuffer.slice(65536L, 65536L));
         }

         GpuBuffer gpuBuffer2 = ThemePaletteBuffer.getBuffer();
         if (gpuBuffer2 != null) {
            renderPass.setUniform("PaletteParams", gpuBuffer2);
         }
      }
   }
}
