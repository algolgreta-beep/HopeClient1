package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.MenuGridDrawData;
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

public final class MenuGridRenderer implements AutoCloseable {
   private static volatile MenuGridRenderer menuGridRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/menu_grid"))
      .withVertexShader(of2("core/menu_grid"))
      .withFragmentShader(of2("core/menu_grid"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("MenuGridParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final List<MenuGridDrawData> menuGridDrawDatas = new ArrayList<>(4);
   private final Map<MenuGridRenderer.MenuGridEntry, MenuGridRenderState> menuGridRenderStateByKey = new LinkedHashMap<>(4);
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 2048L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_menu_grid_params", 136, 2048L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   @Override
   public void close() {
      this.menuGridDrawDatas.clear();
      this.menuGridRenderStateByKey.clear();
      this.closeBuffer();
      this.drawContext2 = null;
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
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_menu_grid_params", 128, this.writeUniforms(memoryStack));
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

   public void endContext() {
      this.drawContext2 = null;
      this.menuGridRenderStateByKey.clear();
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.menuGridDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("MenuGridParamsArray", gpuBuffer);
         }
      }
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.menuGridRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   public void submit(MenuGridDrawData menuGridDrawData) {
      if (this.drawContext2 != null && menuGridDrawData != null) {
         try {
            GuiRenderState guiRenderState = ((DrawContextMixin)(Object)this.drawContext2).getGuiRenderState();
            Matrix3x2f matrix3x2f = GuiScale.guiMatrix(this.drawContext2);
            ScreenRect screenRect = ScissorStack.getPeek();
            MenuGridRenderer.MenuGridEntry menuGridEntry = new MenuGridRenderer.MenuGridEntry(
               guiRenderState, ((GuiLayerSerialAccess)guiRenderState).getLayerSerial(), screenRect
            );
            MenuGridRenderState menuGridRenderState = this.menuGridRenderStateByKey.get(menuGridEntry);
            if (menuGridRenderState == null) {
               menuGridRenderState = new MenuGridRenderState(matrix3x2f, screenRect);
               menuGridRenderState.add(menuGridDrawData);
               this.menuGridRenderStateByKey.put(menuGridEntry, menuGridRenderState);
               guiRenderState.addSimpleElement(menuGridRenderState);
            } else {
               menuGridRenderState.add(menuGridDrawData);
            }
         } catch (RuntimeException exception) {
            OverlayCore.logger().warn("[MenuGridRenderer] submit failed", exception);
         }
      }
   }

   public static void shutdown() {
      MenuGridRenderer currentMenuGridRenderer = menuGridRenderer;
      if (currentMenuGridRenderer != null) {
         currentMenuGridRenderer.close();
         menuGridRenderer = null;
      }
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value;
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public void clear2() {
      this.menuGridDrawDatas.clear();
      this.flag = false;
   }

   int enqueue(MenuGridDrawData menuGridDrawData) {
      if (this.menuGridDrawDatas.size() >= 64) {
         return -1;
      }

      this.menuGridDrawDatas.add(menuGridDrawData);
      this.flag = true;
      return this.menuGridDrawDatas.size() - 1;
   }

   private MenuGridRenderer() {
   }

   private ByteBuffer writeUniforms(MemoryStack memoryStack) {
      ByteBuffer byteBuffer = memoryStack.calloc(2048);
      float nanoTime2 = (float)(System.nanoTime() % 1000000000000L) / 1.0E9F;

      for (int index = 0; index < this.menuGridDrawDatas.size(); index++) {
         int count = index * 8 * 4;
         byteBuffer.putFloat(count, this.menuGridDrawDatas.get(index).width());
         byteBuffer.putFloat(count + 4, this.menuGridDrawDatas.get(index).height());
         byteBuffer.putFloat(count + 8, this.menuGridDrawDatas.get(index).cellPx());
         byteBuffer.putFloat(count + 12, this.menuGridDrawDatas.get(index).lineWidthPx());
         byteBuffer.putFloat(count + 16, this.menuGridDrawDatas.get(index).mouseX() - this.menuGridDrawDatas.get(index).x());
         byteBuffer.putFloat(count + 20, this.menuGridDrawDatas.get(index).mouseY() - this.menuGridDrawDatas.get(index).y());
         byteBuffer.putFloat(count + 24, this.menuGridDrawDatas.get(index).influenceRadiusPx());
         byteBuffer.putFloat(count + 28, nanoTime2);
      }

      byteBuffer.position(0);
      return byteBuffer;
   }

   public static MenuGridRenderer getInstance() {
      MenuGridRenderer currentMenuGridRenderer = menuGridRenderer;
      if (currentMenuGridRenderer == null) {
         synchronized (MenuGridRenderer.class) {
            currentMenuGridRenderer = menuGridRenderer;
            if (currentMenuGridRenderer == null) {
               currentMenuGridRenderer = new MenuGridRenderer();
               menuGridRenderer = currentMenuGridRenderer;
            }
         }
      }

      return currentMenuGridRenderer;
   }

   public void upload() {
      if (!this.menuGridDrawDatas.isEmpty() && this.flag) {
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

   private record MenuGridEntry(GuiRenderState state, int layer, ScreenRect scissor) {
   }
}
