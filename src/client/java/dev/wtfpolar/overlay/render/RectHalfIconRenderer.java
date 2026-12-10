package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.HalfIconDrawData;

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
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;

public final class RectHalfIconRenderer implements AutoCloseable {
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   private static volatile RectHalfIconRenderer rectHalfIconRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/rect_half_icon"))
      .withVertexShader(of2("core/rect_half_icon"))
      .withFragmentShader(of2("core/rect_half_icon"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("RectHalfIconParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<HalfIconDrawData> halfIconDrawDatas = new ArrayList<>(32);
   private final Map<RectHalfIconRenderer.RectHalfIconEntry, HalfIconRenderState> halfIconRenderStateByKey = new LinkedHashMap<>(32);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   private static int multiplyAlpha(int count, float value2) {
      int count2 = Math.round((count >>> 24 & 0xFF) * max2(value2, 0.0F, 1.0F));
      return count2 << 24 | count & 16777215;
   }

   private static float hashNoise(long time, int count, int count2, int count3) {
      long time2 = time ^ count * -7046029254386353131L ^ count2 * -4658895280553007687L ^ count3 * -7723592293110705685L;
      time2 ^= time2 >>> 30;
      time2 *= -4658895280553007687L;
      time2 ^= time2 >>> 27;
      time2 *= -7723592293110705685L;
      time2 ^= time2 >>> 31;
      return (float)(time2 & 16777215L) / 1.6777215E7F * 2.0F - 1.0F;
   }

   public void upload() {
      if (!this.halfIconDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.halfIconDrawDatas);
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

   private static float max2(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   private void submitTo(DrawContext drawContext, HalfIconDrawData halfIconDrawData) {
      if (drawContext != null && halfIconDrawData != null && halfIconDrawData.iconsVisible()) {
         try {
            HalfIconDrawData halfIconDrawData2 = this.clampData(halfIconDrawData);
            TextAtlasRenderer.TextAtlasEntry2 textAtlasEntry2 = TextAtlasRenderer.getInstance()
               .layout(halfIconDrawData2.fontName(), halfIconDrawData2.icon(), halfIconDrawData2.iconSize());
            if (textAtlasEntry2.empty()) {
               return;
            }

            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            GuiRenderState guiRenderState = ((DrawContextMixin)drawContext).getGuiRenderState();
            int currentLayerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
            RectHalfIconRenderer.RectHalfIconEntry3 of3 = RectHalfIconRenderer.RectHalfIconEntry3.of(matrix3x2f);

            for (TextAtlasRenderer.TextAtlasEntry4 textAtlasEntry4 : textAtlasEntry2.pages()) {
               if (!textAtlasEntry4.glyphs().isEmpty()) {
                  List<HalfIconRenderState.HalfIconRenderEntry> nested0453 = this.buildEntries(halfIconDrawData2, textAtlasEntry2, textAtlasEntry4);
                  if (!nested0453.isEmpty()) {
                     RectHalfIconRenderer.RectHalfIconEntry rectHalfIconEntry = new RectHalfIconRenderer.RectHalfIconEntry(
                        guiRenderState, currentLayerSerial, textAtlasEntry4.textureSetup(), of3
                     );
                     HalfIconRenderState halfIconRenderState = this.halfIconRenderStateByKey.get(rectHalfIconEntry);
                     if (halfIconRenderState == null) {
                        halfIconRenderState = new HalfIconRenderState(matrix3x2f, textAtlasEntry4.textureSetup());
                        halfIconRenderState.add(halfIconDrawData2, nested0453);
                        this.halfIconRenderStateByKey.put(rectHalfIconEntry, halfIconRenderState);
                        guiRenderState.addSimpleElement(halfIconRenderState);
                     } else {
                        halfIconRenderState.add(halfIconDrawData2, nested0453);
                     }
                  }
               }
            }
         } catch (RuntimeException exception) {
            OverlayCore.logger().warn("[HalfIconRectangle] Failed to submit icon rectangle", exception);
         }
      }
   }

   private List<HalfIconRenderState.HalfIconRenderEntry> buildEntries(
      HalfIconDrawData halfIconDrawData, TextAtlasRenderer.TextAtlasEntry2 textAtlasEntry2, TextAtlasRenderer.TextAtlasEntry4 textAtlasEntry4
   ) {
      List<HalfIconRenderState.HalfIconRenderEntry> arrayList = new ArrayList<>(64);
      float value2 = Math.max(halfIconDrawData.spacingX(), Math.max(textAtlasEntry2.width(), 1.0F));
      float value3 = Math.max(halfIconDrawData.spacingY(), Math.max(textAtlasEntry2.height(), 1.0F));
      float x2 = halfIconDrawData.x() + halfIconDrawData.paddingX() + textAtlasEntry2.width() * 0.5F;
      float y2 = halfIconDrawData.y() + halfIconDrawData.paddingY() + textAtlasEntry2.height() * 0.5F;
      float x3 = halfIconDrawData.x() + halfIconDrawData.width() - halfIconDrawData.paddingX() - textAtlasEntry2.width() * 0.5F;
      float y3 = halfIconDrawData.y() + halfIconDrawData.height() - halfIconDrawData.paddingY() - textAtlasEntry2.height() * 0.5F;
      if (!(x3 < x2) && !(y3 < y2)) {
         int count = Math.min(96, Math.max(1, (int)Math.floor((y3 - y2) / value3) + 1));
         int count2 = Math.min(96, Math.max(1, (int)Math.floor((x3 - x2) / value2) + 1));

         for (int index = 0; index < count; index++) {
            for (int index2 = 0; index2 < count2; index2++) {
               float seed2 = x2
                  + index2 * value2
                  + hashNoise(halfIconDrawData.seed(), index2, index, 1) * halfIconDrawData.jitterX();
               float seed3 = y2
                  + index * value3
                  + hashNoise(halfIconDrawData.seed(), index2, index, 2) * halfIconDrawData.jitterY();
               float toRadians2 = (float)Math.toRadians(hashNoise(halfIconDrawData.seed(), index2, index, 3) * halfIconDrawData.rotationMaxDegrees());
               float value4 = (float)Math.sin(toRadians2);
               float value5 = (float)Math.cos(toRadians2);
               float width2 = seed2 - textAtlasEntry2.width() * 0.5F;
               float height2 = seed3 - textAtlasEntry2.height() * 0.5F;
               int iconColor2 = multiplyAlpha(
                  halfIconDrawData.iconColor(), 1.0F - max2((seed3 - halfIconDrawData.y()) / Math.max(halfIconDrawData.height(), 1.0F), 0.0F, 1.0F) * 0.92F
               );

               for (TextAtlasRenderer.TextAtlasEntry3 textAtlasEntry3 : textAtlasEntry4.glyphs()) {
                  float x02 = width2 + textAtlasEntry3.x0();
                  float y02 = height2 + textAtlasEntry3.y0();
                  float x12 = width2 + textAtlasEntry3.x1();
                  float y12 = height2 + textAtlasEntry3.y1();
                  RectHalfIconRenderer.RectHalfIconEntry2 rectHalfIconEntry2 = buildQuad(x02, y02, seed2, seed3, value4, value5);
                  RectHalfIconRenderer.RectHalfIconEntry2 rectHalfIconEntry22 = buildQuad(x02, y12, seed2, seed3, value4, value5);
                  RectHalfIconRenderer.RectHalfIconEntry2 rectHalfIconEntry23 = buildQuad(x12, y12, seed2, seed3, value4, value5);
                  RectHalfIconRenderer.RectHalfIconEntry2 rectHalfIconEntry24 = buildQuad(x12, y02, seed2, seed3, value4, value5);
                  arrayList.add(
                     new HalfIconRenderState.HalfIconRenderEntry(
                        rectHalfIconEntry2.x(),
                        rectHalfIconEntry2.y(),
                        textAtlasEntry3.u0(),
                        textAtlasEntry3.v0(),
                        rectHalfIconEntry22.x(),
                        rectHalfIconEntry22.y(),
                        textAtlasEntry3.u0(),
                        textAtlasEntry3.v1(),
                        rectHalfIconEntry23.x(),
                        rectHalfIconEntry23.y(),
                        textAtlasEntry3.u1(),
                        textAtlasEntry3.v1(),
                        rectHalfIconEntry24.x(),
                        rectHalfIconEntry24.y(),
                        textAtlasEntry3.u1(),
                        textAtlasEntry3.v0(),
                        iconColor2
                     )
                  );
               }
            }
         }

         return arrayList;
      } else {
         return List.of();
      }
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<HalfIconDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(12288, list.size() * 3 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         HalfIconDrawData halfIconDrawData = list.get(index);
         int count = index * 3 * 4 * 4;
         byteBuffer.putFloat(count, halfIconDrawData.x());
         byteBuffer.putFloat(count + 4, halfIconDrawData.y());
         byteBuffer.putFloat(count + 8, halfIconDrawData.width());
         byteBuffer.putFloat(count + 12, halfIconDrawData.height());
         byteBuffer.putFloat(count + 16, halfIconDrawData.radiusTopLeft());
         byteBuffer.putFloat(count + 20, halfIconDrawData.radiusTopRight());
         byteBuffer.putFloat(count + 24, halfIconDrawData.radiusBottomRight());
         byteBuffer.putFloat(count + 28, halfIconDrawData.radiusBottomLeft());
         byteBuffer.putFloat(count + 32, halfIconDrawData.smoothness());
         byteBuffer.putFloat(count + 36, 0.0F);
         byteBuffer.putFloat(count + 40, 0.0F);
         byteBuffer.putFloat(count + 44, 0.0F);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   private static RectHalfIconRenderer.RectHalfIconEntry2 buildQuad(
      float value2, float value3, float value4, float value5, float value6, float value7
   ) {
      float value8 = value2 - value4;
      float value9 = value3 - value5;
      return new RectHalfIconRenderer.RectHalfIconEntry2(
         value4 + value8 * value7 - value9 * value6, value5 + value8 * value6 + value9 * value7
      );
   }

   private HalfIconDrawData clampData(HalfIconDrawData halfIconDrawData) {
      float value2 = Math.max(0.0F, Math.min(halfIconDrawData.width(), halfIconDrawData.height()) * 0.5F);
      float value3 = Math.max(halfIconDrawData.iconSize(), 1.0F);
      return new HalfIconDrawData(
         halfIconDrawData.x(),
         halfIconDrawData.y(),
         halfIconDrawData.width(),
         halfIconDrawData.height(),
         max2(halfIconDrawData.radiusTopLeft(), 0.0F, value2),
         max2(halfIconDrawData.radiusTopRight(), 0.0F, value2),
         max2(halfIconDrawData.radiusBottomRight(), 0.0F, value2),
         max2(halfIconDrawData.radiusBottomLeft(), 0.0F, value2),
         halfIconDrawData.colorTopLeft(),
         halfIconDrawData.colorTopRight(),
         halfIconDrawData.colorBottomRight(),
         halfIconDrawData.colorBottomLeft(),
         Math.max(halfIconDrawData.smoothness(), 0.0F),
         halfIconDrawData.fontName(),
         halfIconDrawData.icon(),
         value3,
         halfIconDrawData.iconColor(),
         Math.max(halfIconDrawData.spacingX(), value3),
         Math.max(halfIconDrawData.spacingY(), value3),
         Math.max(halfIconDrawData.paddingX(), 0.0F),
         Math.max(halfIconDrawData.paddingY(), 0.0F),
         Math.max(halfIconDrawData.jitterX(), 0.0F),
         Math.max(halfIconDrawData.jitterY(), 0.0F),
         max2(halfIconDrawData.rotationMaxDegrees(), 0.0F, 90.0F),
         halfIconDrawData.seed()
      );
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public static RectHalfIconRenderer getInstance() {
      RectHalfIconRenderer currentRectHalfIconRenderer = rectHalfIconRenderer;
      if (currentRectHalfIconRenderer == null) {
         synchronized (RectHalfIconRenderer.class) {
            currentRectHalfIconRenderer = rectHalfIconRenderer;
            if (currentRectHalfIconRenderer == null) {
               currentRectHalfIconRenderer = new RectHalfIconRenderer();
               rectHalfIconRenderer = currentRectHalfIconRenderer;
            }
         }
      }

      return currentRectHalfIconRenderer;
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

   int enqueue(HalfIconDrawData halfIconDrawData) {
      int size2 = this.halfIconDrawDatas.size();
      if (size2 == 256) {
         return -1;
      }

      this.halfIconDrawDatas.add(halfIconDrawData);
      this.flag = true;
      return size2;
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.halfIconDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("RectHalfIconParamsArray", gpuBuffer);
         }
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   public void submit(HalfIconDrawData halfIconDrawData) {
      this.submitTo(this.drawContext2, halfIconDrawData);
   }

   public static void shutdown() {
      RectHalfIconRenderer currentRectHalfIconRenderer = rectHalfIconRenderer;
      if (currentRectHalfIconRenderer != null) {
         currentRectHalfIconRenderer.close();
         rectHalfIconRenderer = null;
      }
   }

   @Override
   public void close() {
      this.halfIconDrawDatas.clear();
      this.halfIconRenderStateByKey.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 12288L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_rect_half_icon_params", 136, 12288L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private RectHalfIconRenderer() {
   }

   public void drawOnce(DrawContext drawContext, HalfIconDrawData halfIconDrawData) {
      this.beginContext(drawContext);
      this.submit(halfIconDrawData);
      this.endContext();
   }

   public void clear2() {
      this.halfIconDrawDatas.clear();
      this.flag = false;
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.halfIconRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   public void endContext() {
      this.drawContext2 = null;
      this.halfIconRenderStateByKey.clear();
   }

   private record RectHalfIconEntry(GuiRenderState state, int layerSerial, TextureSetup textureSetup, RectHalfIconRenderer.RectHalfIconEntry3 pose) {
   }

   private record RectHalfIconEntry2(float x, float y) {
   }

   private record RectHalfIconEntry3(float m00, float m01, float m10, float m11, float m20, float m21) {
      static RectHalfIconRenderer.RectHalfIconEntry3 of(Matrix3x2f matrix3x2f) {
         return new RectHalfIconRenderer.RectHalfIconEntry3(
            matrix3x2f.m00(), matrix3x2f.m01(), matrix3x2f.m10(), matrix3x2f.m11(), matrix3x2f.m20(), matrix3x2f.m21()
         );
      }
   }
}
