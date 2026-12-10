package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.CachedTexture;
import dev.wtfpolar.overlay.render.ImageDrawData;
import dev.wtfpolar.overlay.render.TexturedQuadDrawData;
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
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

public final class ImageRenderer implements AutoCloseable {
   private static volatile ImageRenderer imageRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value2 = RenderPipeline.builder()
      .withLocation(of2("pipeline/image"))
      .withVertexShader(of2("core/image"))
      .withFragmentShader(of2("core/image"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("ImageParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline value3 = RenderPipeline.builder()
      .withLocation(of2("pipeline/image_glow"))
      .withVertexShader(of2("core/image"))
      .withFragmentShader(of2("core/image"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.LIGHTNING)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("ImageParamsArray", UniformType.UNIFORM_BUFFER)
      .build();
   private final Map<Identifier, ImageRenderer.ImageEntry> imageEntryByKey = new HashMap<>();
   private int count = 4;
   private final Map<ImageRenderer.ImageEntry2, TexturedQuadRenderState> texturedQuadRenderStateByKey = new LinkedHashMap<>(32);
   private final List<TexturedQuadDrawData> texturedQuadDrawDatas = new ArrayList<>(128);
   private final ByteBuffer byteBuffer2 = ByteBuffer.allocateDirect(49152).order(ByteOrder.nativeOrder());
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   private static int identity(int count2) {
      return count2;
   }

   private Identifier resolveId(String text) {
      if (text != null && !text.isBlank()) {
         String trim2 = text.trim().replace('\\', '/');
         if (trim2.startsWith("/")) {
            trim2 = trim2.substring(1);
         }

         if (trim2.startsWith("assets/")) {
            trim2 = trim2.substring("assets/".length());
            int indexOf2 = trim2.indexOf(47);
            if (indexOf2 >= 0) {
               String substring2 = trim2.substring(0, indexOf2);
               String substring3 = trim2.substring(indexOf2 + 1);
               return Identifier.of(substring2, substring3);
            }
         }

         if (trim2.indexOf(58) >= 0) {
            return Identifier.tryParse(trim2);
         }

         if (!trim2.startsWith("images/")) {
            trim2 = "images/" + trim2;
         }

         if (!trim2.contains(".")) {
            trim2 = trim2 + ".png";
         }

         return Identifier.of("apple", trim2);
      } else {
         return null;
      }
   }

   private int byteSize() {
      return this.texturedQuadDrawDatas.size() * 6 * 4 * 4;
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value2 || renderPipeline == value3;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 49152L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_image_params", 136, 49152L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   private static float max2(float value4, float value5, float value6) {
      return Math.max(value5, Math.min(value6, value4));
   }

   private static float getFinite(float value4) {
      return !Float.isFinite(value4) ? 0.0F : Math.max(0.001F, value4);
   }

   private static void putColor(ByteBuffer byteBuffer, int count2, int count3) {
      byteBuffer.putFloat(count2, (count3 >>> 16 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count2 + 4, (count3 >>> 8 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count2 + 8, (count3 & 0xFF) / 255.0F);
      byteBuffer.putFloat(count2 + 12, (count3 >>> 24 & 0xFF) / 255.0F);
   }

   public static void shutdown() {
      ImageRenderer currentImageRenderer = imageRenderer;
      if (currentImageRenderer != null) {
         currentImageRenderer.close();
         imageRenderer = null;
      }
   }

   public void upload() {
      if (!this.texturedQuadDrawDatas.isEmpty() && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               ByteBuffer byteBuffer = this.writeVertices();
               RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
               this.flag = false;
            } catch (RuntimeException exception) {
               this.flag = true;
            }
         }
      }
   }

   private ImageRenderer() {
   }

   public boolean exists(String text) {
      return this.getTexture2(text) != null;
   }

   @Override
   public void close() {
      this.texturedQuadRenderStateByKey.clear();
      this.texturedQuadDrawDatas.clear();
      this.imageEntryByKey.clear();
      this.drawContext2 = null;
      this.closeBuffer();
   }

   public void clear2() {
      this.count = 4;
      this.texturedQuadDrawDatas.clear();
      this.flag = false;
   }

   private GpuBuffer getUploadedBuffer() {
      if (!this.flag && this.gpuBuffer2 != null) {
         return this.gpuBuffer2;
      }

      this.upload();
      return !this.flag && this.gpuBuffer2 != null ? this.gpuBuffer2 : null;
   }

   private ByteBuffer writeVertices() {
      ByteBuffer byteBuffer = this.byteBuffer2;
      byteBuffer.clear();

      for (int index = 0; index < this.texturedQuadDrawDatas.size(); index++) {
         TexturedQuadDrawData texturedQuadDrawData = this.texturedQuadDrawDatas.get(index);
         int count2 = index * 6 * 4 * 4;
         byteBuffer.putFloat(count2, texturedQuadDrawData.radiusTL());
         byteBuffer.putFloat(count2 + 4, texturedQuadDrawData.radiusTR());
         byteBuffer.putFloat(count2 + 8, texturedQuadDrawData.radiusBR());
         byteBuffer.putFloat(count2 + 12, texturedQuadDrawData.radiusBL());
         byteBuffer.putFloat(count2 + 16, texturedQuadDrawData.width());
         byteBuffer.putFloat(count2 + 20, texturedQuadDrawData.height());
         byteBuffer.putFloat(count2 + 24, texturedQuadDrawData.smoothness());
         byteBuffer.putFloat(count2 + 28, 0.0F);
         putColor(byteBuffer, count2 + 32, texturedQuadDrawData.colorTopLeft());
         putColor(byteBuffer, count2 + 48, texturedQuadDrawData.colorTopRight());
         putColor(byteBuffer, count2 + 64, texturedQuadDrawData.colorBottomRight());
         putColor(byteBuffer, count2 + 80, texturedQuadDrawData.colorBottomLeft());
      }

      byteBuffer.limit(this.byteSize());
      byteBuffer.position(0);
      return byteBuffer;
   }

   public static ImageRenderer getInstance2() {
      ImageRenderer currentImageRenderer = imageRenderer;
      if (currentImageRenderer == null) {
         synchronized (ImageRenderer.class) {
            currentImageRenderer = imageRenderer;
            if (currentImageRenderer == null) {
               currentImageRenderer = new ImageRenderer();
               imageRenderer = currentImageRenderer;
            }
         }
      }

      return currentImageRenderer;
   }

   int enqueue(TexturedQuadDrawData texturedQuadDrawData) {
      int size2 = this.texturedQuadDrawDatas.size();
      if (size2 == 512) {
         return -1;
      }

      this.texturedQuadDrawDatas.add(texturedQuadDrawData);
      this.flag = true;
      return size2;
   }

   private void drawTexturedQuad(DrawContext drawContext, ImageDrawData imageDrawData) {
      if (drawContext != null && imageDrawData != null && imageDrawData.visible()) {
         CachedTexture cachedTexture = this.getTexture2(imageDrawData.texture());
         if (cachedTexture != null) {
            float explicitWidth2 = imageDrawData.explicitWidth() > 0.0F ? imageDrawData.explicitWidth() : cachedTexture.drawWidth(imageDrawData.size());
            float explicitHeight2 = imageDrawData.explicitHeight() > 0.0F ? imageDrawData.explicitHeight() : cachedTexture.drawHeight(imageDrawData.size());
            if (!(explicitWidth2 <= 0.0F) && !(explicitHeight2 <= 0.0F)) {
               float value4 = Math.max(0.0F, Math.min(explicitWidth2, explicitHeight2) * 0.5F);
               TexturedQuadDrawData texturedQuadDrawData = new TexturedQuadDrawData(
                  imageDrawData.x(),
                  imageDrawData.y(),
                  explicitWidth2,
                  explicitHeight2,
                  max2(imageDrawData.radiusTL(), 0.0F, value4),
                  max2(imageDrawData.radiusTR(), 0.0F, value4),
                  max2(imageDrawData.radiusBR(), 0.0F, value4),
                  max2(imageDrawData.radiusBL(), 0.0F, value4),
                  getFinite(imageDrawData.smoothness()),
                  identity(imageDrawData.colorTopLeft()),
                  identity(imageDrawData.colorTopRight()),
                  identity(imageDrawData.colorBottomRight()),
                  identity(imageDrawData.colorBottomLeft()),
                  max2(imageDrawData.u0(), 0.0F, 1.0F),
                  max2(imageDrawData.v0(), 0.0F, 1.0F),
                  max2(imageDrawData.u1(), 0.0F, 1.0F),
                  max2(imageDrawData.v1(), 0.0F, 1.0F),
                  Float.isFinite(imageDrawData.rotationDegrees()) ? imageDrawData.rotationDegrees() : 0.0F,
                  Float.isFinite(imageDrawData.rotationOriginX()) ? imageDrawData.rotationOriginX() : 0.0F,
                  Float.isFinite(imageDrawData.rotationOriginY()) ? imageDrawData.rotationOriginY() : 0.0F
               );

               try {
                  GuiRenderState guiRenderState = ((DrawContextMixin)drawContext).getGuiRenderState();
                  int currentLayerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
                  Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
                  ScreenRect screenRect = ScissorStack.getPeek();
                  ImageRenderer.ImageEntry2 imageEntry2 = new ImageRenderer.ImageEntry2(
                     guiRenderState,
                     currentLayerSerial,
                     cachedTexture.id(),
                     imageDrawData.nearest()
                        && Math.abs(texturedQuadDrawData.u1() - texturedQuadDrawData.u0()) * cachedTexture.width()
                           <= explicitWidth2 * GuiScale.baseScale() * matrix3x2f.m00()
                        && Math.abs(texturedQuadDrawData.v1() - texturedQuadDrawData.v0()) * cachedTexture.height()
                           <= explicitHeight2 * GuiScale.baseScale() * matrix3x2f.m00(),
                     ImageRenderer.ImageEntry3.of(matrix3x2f),
                     screenRect,
                     imageDrawData.glow()
                  );
                  TexturedQuadRenderState texturedQuadRenderState = this.texturedQuadRenderStateByKey.get(imageEntry2);
                  if (texturedQuadRenderState == null) {
                     texturedQuadRenderState = new TexturedQuadRenderState(matrix3x2f, cachedTexture, screenRect, imageEntry2.nearest(), imageDrawData.glow());
                     texturedQuadRenderState.add(texturedQuadDrawData);
                     this.texturedQuadRenderStateByKey.put(imageEntry2, texturedQuadRenderState);
                     guiRenderState.addSimpleElement(texturedQuadRenderState);
                  } else {
                     texturedQuadRenderState.add(texturedQuadDrawData);
                  }
               } catch (RuntimeException exception) {
                  OverlayCore.logger().warn("[ImageRenderer] Failed to submit image: {}", imageDrawData.texture(), exception);
               }
            }
         }
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public void clearCache() {
      this.imageEntryByKey.clear();
   }

   private CachedTexture getTexture2(String text) {
      Identifier identifier = this.resolveId(text);
      if (identifier == null) {
         return null;
      }

      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient == null) {
         return null;
      }

      TextureManager textureManager = minecraftClient.getTextureManager();
      if (textureManager == null) {
         return null;
      }

      if (this.count <= 0 && !this.imageEntryByKey.containsKey(identifier)) {
         return null;
      }

      AbstractTexture currentTexture = textureManager.getTexture(identifier);
      if (currentTexture != null && currentTexture.getGlTextureView() != null && currentTexture.getGlTexture() != null) {
         ImageRenderer.ImageEntry imageEntry = this.imageEntryByKey.get(identifier);
         if (imageEntry != null && imageEntry.texture() == currentTexture) {
            return imageEntry.value();
         }

         this.count--;
         int count2 = Math.max(1, currentTexture.getGlTexture().getWidth(0));
         int count3 = Math.max(1, currentTexture.getGlTexture().getHeight(0));
         TextureSetup textureSetup = TextureSetup.of(currentTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
         TextureSetup textureSetup2 = TextureSetup.of(currentTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
         CachedTexture cachedTexture = new CachedTexture(identifier, textureSetup, textureSetup2, count2, count3);
         this.imageEntryByKey.put(identifier, new ImageRenderer.ImageEntry(currentTexture, cachedTexture));
         return cachedTexture;
      } else {
         return null;
      }
   }

   public void clearStates() {
      this.texturedQuadRenderStateByKey.clear();
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.texturedQuadRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   public void endContext() {
      this.drawContext2 = null;
      this.texturedQuadRenderStateByKey.clear();
   }

   public void submit(ImageDrawData imageDrawData) {
      this.drawTexturedQuad(this.drawContext2, imageDrawData);
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && !this.texturedQuadDrawDatas.isEmpty()) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("ImageParamsArray", gpuBuffer);
         }
      }
   }

   private record ImageEntry(AbstractTexture texture, CachedTexture value) {
   }

   private record ImageEntry2(
      GuiRenderState state, int layerSerial, Identifier texture, boolean nearest, ImageRenderer.ImageEntry3 pose, ScreenRect scissorArea, boolean glow
   ) {
   }

   private record ImageEntry3(float m00, float m01, float m10, float m11, float m20, float m21) {
      static ImageRenderer.ImageEntry3 of(Matrix3x2f matrix3x2f) {
         return new ImageRenderer.ImageEntry3(
            matrix3x2f.m00(), matrix3x2f.m01(), matrix3x2f.m10(), matrix3x2f.m11(), matrix3x2f.m20(), matrix3x2f.m21()
         );
      }
   }
}
