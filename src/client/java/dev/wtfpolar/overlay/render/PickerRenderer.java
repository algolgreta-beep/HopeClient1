package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.PickerDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;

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

public final class PickerRenderer implements AutoCloseable {
   private static volatile PickerRenderer pickerRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/picker"))
      .withVertexShader(of2("core/picker"))
      .withFragmentShader(of2("core/picker"))
      .withVertexFormat(VertexFormats.POSITION_COLOR_LINE_WIDTH, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("PickerParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<PickerDrawData> pickerDrawDatas = new ArrayList<>(64);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag = true;

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   private static void putColor(ByteBuffer byteBuffer, int count, int count2) {
      byteBuffer.putFloat(count, (count2 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 4, (count2 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 8, (count2 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count + 12, (count2 >>> 24 & 0xFF) / 255.0F);
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.pickerDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("PickerParamsArray", gpuBuffer);
         }
      }
   }

   public void clear2() {
      this.pickerDrawDatas.clear();
      this.flag = false;
   }

   public void submit(PickerDrawData pickerDrawData) {
      this.submitTo(this.drawContext2, pickerDrawData);
   }

   @Override
   public void close() {
      this.pickerDrawDatas.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   private void submitTo(DrawContext drawContext, PickerDrawData pickerDrawData) {
      if (drawContext != null && pickerDrawData != null && pickerDrawData.visible()) {
         try {
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(new PickerRenderState(matrix3x2f, pickerDrawData, ScissorStack.getPeek()));
         } catch (RuntimeException exception) {
         }
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 12288L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_picker_params", 136, 12288L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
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
      this.upload();
      return this.gpuBuffer2;
   }

   public static void shutdown() {
      PickerRenderer currentPickerRenderer = pickerRenderer;
      if (currentPickerRenderer != null) {
         currentPickerRenderer.close();
         pickerRenderer = null;
      }
   }

   private ByteBuffer writeInstances(MemoryStack memoryStack, List<PickerDrawData> list) {
      ByteBuffer byteBuffer = memoryStack.calloc(Math.min(12288, list.size() * 3 * 4 * 4));

      for (int index = 0; index < list.size(); index++) {
         PickerDrawData pickerDrawData = list.get(index);
         int count = index * 3 * 4 * 4;
         byteBuffer.putFloat(count, pickerDrawData.mode());
         byteBuffer.putFloat(count + 4, Math.max(pickerDrawData.radius(), 0.0F));
         byteBuffer.putFloat(count + 8, Math.max(pickerDrawData.smoothness(), 0.5F));
         byteBuffer.putFloat(count + 12, Math.max(0.0F, Math.min(1.0F, pickerDrawData.alpha())));
         byteBuffer.putFloat(count + 16, pickerDrawData.w());
         byteBuffer.putFloat(count + 20, pickerDrawData.h());
         byteBuffer.putFloat(count + 24, Math.max(pickerDrawData.checkerPx(), 1.0F));
         byteBuffer.putFloat(count + 28, 0.0F);
         putColor(byteBuffer, count + 32, pickerDrawData.solidColor());
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public void setDrawContext2(DrawContext drawContext) {
      this.drawContext2 = drawContext;
   }

   private PickerRenderer() {
   }

   public static PickerRenderer getInstance() {
      PickerRenderer currentPickerRenderer = pickerRenderer;
      if (currentPickerRenderer == null) {
         synchronized (PickerRenderer.class) {
            currentPickerRenderer = pickerRenderer;
            if (currentPickerRenderer == null) {
               currentPickerRenderer = new PickerRenderer();
               pickerRenderer = currentPickerRenderer;
            }
         }
      }

      return currentPickerRenderer;
   }

   public void upload() {
      if (!this.pickerDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               MemoryStack memoryStack = MemoryStack.stackPush();

               try {
                  ByteBuffer byteBuffer = this.writeInstances(memoryStack, this.pickerDrawDatas);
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

   public void drawOnce(DrawContext drawContext, PickerDrawData pickerDrawData) {
      this.setDrawContext2(drawContext);
      this.submit(pickerDrawData);
      this.endContext();
   }

   int enqueue(PickerDrawData pickerDrawData) {
      int size2 = this.pickerDrawDatas.size();
      if (size2 == 256) {
         return -1;
      }

      this.pickerDrawDatas.add(pickerDrawData);
      this.flag = true;
      return size2;
   }
}
