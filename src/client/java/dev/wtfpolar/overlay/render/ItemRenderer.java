package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.mixin.overlay.ItemRenderStateMixin;
import dev.wtfpolar.mixin.overlay.ItemRenderState_LayerRenderStateMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.ItemDrawData;
import dev.wtfpolar.overlay.render.CachedItemGeometry;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.ItemGeometryQuad;
import dev.wtfpolar.overlay.util.TextureBinding;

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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.client.render.item.ItemRenderState.Glint;
import net.minecraft.client.render.item.ItemRenderState.LayerRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.component.ComponentMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;

public final class ItemRenderer implements AutoCloseable {
   private static volatile ItemRenderer itemRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value2 = RenderPipeline.builder()
      .withLocation(of2("pipeline/item"))
      .withVertexShader(of2("core/item"))
      .withFragmentShader(of2("core/item"))
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("ItemParamsArray", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .build();
   private final Map<Identifier, ItemRenderer.ItemEntry6> itemEntry6ByKey = new HashMap<>();
   private final Map<ItemRenderer.ItemEntry, CachedItemGeometry> value3 = new LinkedHashMap<ItemRenderer.ItemEntry, CachedItemGeometry>(
      256, 0.75F, true
   ) {
      @Override
      protected boolean removeEldestEntry(Entry<ItemRenderer.ItemEntry, CachedItemGeometry> cachedItemGeometry3) {
         return this.size() > 512;
      }
   };
   private final Map<ItemRenderer.ItemEntry8, CachedItemGeometry> value4 = new LinkedHashMap<ItemRenderer.ItemEntry8, CachedItemGeometry>(
      256, 0.75F, true
   ) {
      @Override
      protected boolean removeEldestEntry(Entry<ItemRenderer.ItemEntry8, CachedItemGeometry> cachedItemGeometry3) {
         return this.size() > 512;
      }
   };
   private ByteBuffer byteBuffer2;
   private final Map<ItemRenderer.ItemEntry2, GuiItemRenderState> guiItemRenderStateByKey = new LinkedHashMap<>(32);
   private final Map<ItemGuiElementRenderState, Integer> integerByKey = new IdentityHashMap<>();
   private Integer integer;
   private final float[] values = new float[4096];
   private int count2;
   private DrawContext drawContext2;
   private GpuBuffer gpuBuffer2;
   private boolean flag;

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private CachedItemGeometry getGeometry(MinecraftClient minecraftClient, ItemDrawData itemDrawData) {
      ItemRenderer.ItemEntry of3 = ItemRenderer.ItemEntry.of(itemDrawData.stack(), itemDrawData.seed());
      CachedItemGeometry cachedItemGeometry = this.value3.get(of3);
      if (cachedItemGeometry != null) {
         return cachedItemGeometry;
      }

      KeyedItemRenderState itemRenderState = new KeyedItemRenderState();
      minecraftClient.getItemModelManager()
         .clearAndUpdate(itemRenderState, itemDrawData.stack(), ItemDisplayContext.GUI, minecraftClient.world, minecraftClient.player, itemDrawData.seed());
      ItemRenderer.ItemEntry8 itemEntry8 = new ItemRenderer.ItemEntry8(itemRenderState.getModelKey(), itemDrawData.seed());
      CachedItemGeometry cachedItemGeometry2 = this.value4.get(itemEntry8);
      if (cachedItemGeometry2 == null) {
         cachedItemGeometry2 = this.bakeGeometry(itemRenderState);
         this.value4.put(itemEntry8, cachedItemGeometry2);
      }

      if (!itemRenderState.isAnimated()) {
         this.value3.put(of3, cachedItemGeometry2);
      }

      return cachedItemGeometry2;
   }

   private boolean hasSpecialRenderer(LayerRenderState layerRenderState) {
      return layerRenderState != null && ((ItemRenderState_LayerRenderStateMixin)layerRenderState).getSpecialRenderer() != null;
   }

   public void submit(ItemDrawData itemDrawData) {
      this.submitTo(this.drawContext2, itemDrawData);
   }

   public void tagState(ItemGuiElementRenderState itemGuiElementRenderState) {
      if (this.integer != null) {
         this.integerByKey.put(itemGuiElementRenderState, this.integer);
      }
   }

   private static int tint2(int count3, float value5) {
      count3 = opaqueIfNoAlpha(count3);
      int count4 = count3 >>> 24 & 0xFF;
      int count5 = max5(Math.round((count3 >>> 16 & 0xFF) * value5), 0, 255);
      int count6 = max5(Math.round((count3 >>> 8 & 0xFF) * value5), 0, 255);
      int count7 = max5(Math.round((count3 & 0xFF) * value5), 0, 255);
      return count4 << 24 | count5 << 16 | count6 << 8 | count7;
   }

   private ByteBuffer scratchBuffer(boolean flag3) {
      if (this.byteBuffer2 == null) {
         this.byteBuffer2 = MemoryUtil.memCalloc(65536);
      }

      ByteBuffer byteBuffer = this.byteBuffer2;
      byteBuffer.clear();
      float nanoTime2 = (float)(System.nanoTime() % 30000000000L) / 1.0E9F;

      for (int index = 0; index < this.count2; index++) {
         int count4 = index * 4 * 4;
         byteBuffer.putFloat(count4, this.values[index]);
         byteBuffer.putFloat(count4 + 4, nanoTime2);
         byteBuffer.putFloat(count4 + 8, 0.0F);
         byteBuffer.putFloat(count4 + 12, 0.0F);
      }

      int count3 = this.count2 * 4 * 4;
      if (flag3) {
         if (count3 < 65536) {
            MemoryUtil.memSet(MemoryUtil.memAddress(byteBuffer) + count3, 0, 65536 - count3);
         }

         byteBuffer.position(0).limit(65536);
      } else {
         byteBuffer.position(0).limit(Math.max(16, count3));
      }

      return byteBuffer;
   }

   private GpuBuffer ensureBuffer() {
      if (this.gpuBuffer2 != null && !this.gpuBuffer2.isClosed() && this.gpuBuffer2.size() >= 65536L) {
         return this.gpuBuffer2;
      }

      this.closeBuffer();

      try {
         this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_item_params", 136, 65536L);
         return this.gpuBuffer2;
      } catch (RuntimeException exception) {
         return null;
      }
   }

   public boolean isPipeline(RenderPipeline renderPipeline) {
      return renderPipeline == value2;
   }

   private void emitQuads(
      GuiRenderState guiRenderState,
      int count3,
      Matrix3x2f matrix3x2f,
      ItemRenderer.ItemEntry3 itemEntry3,
      TextureBinding textureBinding,
      ItemGeometryQuad itemGeometryQuad,
      float value5,
      float value6,
      float value7,
      int count4,
      float value8
   ) {
      ItemRenderer.ItemEntry2 itemEntry2 = new ItemRenderer.ItemEntry2(
         guiRenderState, count3, textureBinding.id(), itemEntry3, ScissorStack.getPeek()
      );
      GuiItemRenderState itemRenderState = this.guiItemRenderStateByKey.get(itemEntry2);
      if (itemRenderState == null) {
         itemRenderState = new GuiItemRenderState(matrix3x2f, textureBinding, ScissorStack.getPeek());
         itemRenderState.add(itemGeometryQuad, value5, value6, value7, count4, value8);
         this.guiItemRenderStateByKey.put(itemEntry2, itemRenderState);
         guiRenderState.addSimpleElement(itemRenderState);
      } else {
         itemRenderState.add(itemGeometryQuad, value5, value6, value7, count4, value8);
      }
   }

   private static int quadColor(BakedQuad bakedQuad, int[] intArray) {
      int count3 = -1;
      if (bakedQuad.hasTint()) {
         int tintIndex2 = bakedQuad.tintIndex();
         if (tintIndex2 >= 0 && tintIndex2 < intArray.length) {
            count3 = opaqueIfNoAlpha(intArray[tintIndex2]);
         }
      }

      return count3;
   }

   private static float quadArea(
      float value5, float value6, float value7, float value8, float value9, float value10, float value11, float value12
   ) {
      return Math.abs(
            cross(value5, value6, value7, value8)
               + cross(value7, value8, value9, value10)
               + cross(value9, value10, value11, value12)
               + cross(value11, value12, value5, value6)
         )
         * 0.5F;
   }

   private void drawFallback(DrawContext drawContext, ItemDrawData itemDrawData) {
      float size2 = itemDrawData.size() / 16.0F;
      if (!(size2 <= 0.0F)) {
         drawContext.getMatrices().pushMatrix();

         try {
            GuiScale.applyNormalize(drawContext.getMatrices());
            drawContext.getMatrices().translate(itemDrawData.x(), itemDrawData.y());
            drawContext.getMatrices().scale(size2);
            this.integer = scaleAlpha(itemDrawData.options().color(), itemDrawData.options().alpha());
            drawContext.drawItem(itemDrawData.stack(), 0, 0, itemDrawData.seed());
         } finally {
            this.integer = null;
            drawContext.getMatrices().popMatrix();
         }
      }
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.guiItemRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   private void collectQuads(List<ItemRenderer.ItemEntry4> nested0399, ItemRenderer.ItemEntry5 itemEntry5, LayerRenderState layerRenderState) {
      if (layerRenderState != null) {
         List<BakedQuad> currentQuads = layerRenderState.getQuads();
         if (!currentQuads.isEmpty()) {
            ItemRenderState_LayerRenderStateMixin itemRenderState_LayerRenderStateMixin = (ItemRenderState_LayerRenderStateMixin)layerRenderState;
            Glint foilType = itemRenderState_LayerRenderStateMixin.getFoilType();
            boolean flag3 = foilType != Glint.NONE;
            int[] tintLayers = itemRenderState_LayerRenderStateMixin.getTintLayers();
            Matrix4f matrix4f = this.layerTransform(itemRenderState_LayerRenderStateMixin);
            boolean usesBlockLight = itemRenderState_LayerRenderStateMixin.getUsesBlockLight();
            if (usesBlockLight) {
               itemEntry5.markDepth();
            }

            for (BakedQuad bakedQuad : currentQuads) {
               ItemRenderer.ItemEntry4 itemEntry4 = this.buildQuad(
                  bakedQuad, matrix4f, quadColor(bakedQuad, tintLayers), flag3, usesBlockLight
               );
               if (!(itemEntry4.area() < 2.0E-6F)) {
                  itemEntry5.include(itemEntry4.x0(), itemEntry4.y0(), itemEntry4.z0());
                  itemEntry5.include(itemEntry4.x1(), itemEntry4.y1(), itemEntry4.z1());
                  itemEntry5.include(itemEntry4.x2(), itemEntry4.y2(), itemEntry4.z2());
                  itemEntry5.include(itemEntry4.x3(), itemEntry4.y3(), itemEntry4.z3());
                  nested0399.add(itemEntry4);
               }
            }
         }
      }
   }

   @Override
   public void close() {
      this.guiItemRenderStateByKey.clear();
      this.integerByKey.clear();
      this.count2 = 0;
      this.value3.clear();
      this.value4.clear();
      this.itemEntry6ByKey.clear();
      this.drawContext2 = null;
      this.closeBuffer();
      if (this.byteBuffer2 != null) {
         MemoryUtil.memFree(this.byteBuffer2);
         this.byteBuffer2 = null;
      }
   }

   private Matrix4f layerTransform(ItemRenderState_LayerRenderStateMixin itemRenderState_LayerRenderStateMixin) {
      net.minecraft.client.util.math.MatrixStack.Entry entry = new net.minecraft.client.util.math.MatrixStack.Entry();
      Transformation itemTransform = itemRenderState_LayerRenderStateMixin.getItemTransform();
      if (itemTransform == null) {
         itemTransform = Transformation.IDENTITY;
      }

      itemTransform.apply(false, entry);
      return new Matrix4f(entry.getPositionMatrix());
   }

   private ItemGeometryQuad getAtlas(ItemRenderer.ItemEntry4 itemEntry4, ItemRenderer.ItemEntry7 itemEntry7) {
      return new ItemGeometryQuad(
         itemEntry4.atlas(),
         itemEntry7.x(itemEntry4.x0()),
         itemEntry7.y(itemEntry4.y0()),
         itemEntry4.u0(),
         itemEntry4.v0(),
         itemEntry7.x(itemEntry4.x1()),
         itemEntry7.y(itemEntry4.y1()),
         itemEntry4.u1(),
         itemEntry4.v1(),
         itemEntry7.x(itemEntry4.x2()),
         itemEntry7.y(itemEntry4.y2()),
         itemEntry4.u2(),
         itemEntry4.v2(),
         itemEntry7.x(itemEntry4.x3()),
         itemEntry7.y(itemEntry4.y3()),
         itemEntry4.u3(),
         itemEntry4.v3(),
         itemEntry4.tint(),
         itemEntry4.foil()
      );
   }

   private ItemRenderer.ItemEntry4 buildQuad(BakedQuad bakedQuad, Matrix4f matrix4f, int count3, boolean flag3, boolean flag4) {
      Vector3fc vector3fc = bakedQuad.position0();
      Vector3fc vector3fc2 = bakedQuad.position1();
      Vector3fc vector3fc3 = bakedQuad.position2();
      Vector3fc vector3fc4 = bakedQuad.position3();
      Vector3f vector3f = getMulPosition(vector3fc, matrix4f);
      Vector3f vector3f2 = getMulPosition(vector3fc2, matrix4f);
      Vector3f vector3f3 = getMulPosition(vector3fc3, matrix4f);
      Vector3f vector3f4 = getMulPosition(vector3fc4, matrix4f);
      long packedUV02 = bakedQuad.packedUV0();
      long packedUV12 = bakedQuad.packedUV1();
      long packedUV22 = bakedQuad.packedUV2();
      long packedUV32 = bakedQuad.packedUV3();
      float value5 = (vector3f.z + vector3f2.z + vector3f3.z + vector3f4.z) * 0.25F;
      int face2 = flag4 ? tint2(count3, faceShade(bakedQuad.face())) : count3;
      return new ItemRenderer.ItemEntry4(
         bakedQuad.sprite().getAtlasId(),
         vector3f.x,
         vector3f.y,
         Vector2f.getX(packedUV02),
         Vector2f.getY(packedUV02),
         vector3f2.x,
         vector3f2.y,
         Vector2f.getX(packedUV12),
         Vector2f.getY(packedUV12),
         vector3f3.x,
         vector3f3.y,
         Vector2f.getX(packedUV22),
         Vector2f.getY(packedUV22),
         vector3f4.x,
         vector3f4.y,
         Vector2f.getX(packedUV32),
         Vector2f.getY(packedUV32),
         face2,
         flag3,
         value5,
         quadArea(vector3f.x, vector3f.y, vector3f2.x, vector3f2.y, vector3f3.x, vector3f3.y, vector3f4.x, vector3f4.y),
         vector3f.z,
         vector3f2.z,
         vector3f3.z,
         vector3f4.z
      );
   }

   public void clearOverrides() {
      this.integerByKey.clear();
   }

   public static ItemRenderer getInstance2() {
      ItemRenderer currentItemRenderer = itemRenderer;
      if (currentItemRenderer == null) {
         synchronized (ItemRenderer.class) {
            currentItemRenderer = itemRenderer;
            if (currentItemRenderer == null) {
               currentItemRenderer = new ItemRenderer();
               itemRenderer = currentItemRenderer;
            }
         }
      }

      return currentItemRenderer;
   }

   private static int max5(int count3, int count4, int count5) {
      return Math.max(count4, Math.min(count5, count3));
   }

   private void closeBuffer() {
      if (this.gpuBuffer2 != null) {
         this.gpuBuffer2.close();
         this.gpuBuffer2 = null;
      }
   }

   public static void shutdown() {
      ItemRenderer currentItemRenderer = itemRenderer;
      if (currentItemRenderer != null) {
         currentItemRenderer.close();
         itemRenderer = null;
      }
   }

   public void resetFrame() {
      this.count2 = 0;
      this.flag = false;
   }

   private static int multiplyColor(int count3, int count4, float value5) {
      count3 = opaqueIfNoAlpha(count3);
      count4 = opaqueIfNoAlpha(count4);
      int count5 = Math.round((count3 >>> 24 & 0xFF) * ((count4 >>> 24 & 0xFF) / 255.0F) * value5);
      int count6 = (count3 >>> 16 & 0xFF) * (count4 >>> 16 & 0xFF) / 255;
      int count7 = (count3 >>> 8 & 0xFF) * (count4 >>> 8 & 0xFF) / 255;
      int count8 = (count3 & 0xFF) * (count4 & 0xFF) / 255;
      return max5(count5, 0, 255) << 24 | count6 << 16 | count7 << 8 | count8;
   }

   public void endContext() {
      this.drawContext2 = null;
      this.guiItemRenderStateByKey.clear();
   }

   private static float faceShade(Direction direction) {
      if (direction == null) {
         return 0.84F;
      }

      return switch (direction) {
         case UP -> 0.98F;
         case DOWN -> 0.72F;
         case NORTH -> 0.9F;
         case SOUTH -> 0.84F;
         case EAST, WEST -> 0.78F;
      };
   }

   private CachedItemGeometry bakeGeometry(ItemRenderState itemRenderState) {
      ItemRenderStateMixin itemRenderStateMixin = (ItemRenderStateMixin)itemRenderState;
      LayerRenderState[] layers = itemRenderStateMixin.getLayers();
      int count3 = Math.min(itemRenderStateMixin.getActiveLayerCount(), layers.length);

      for (int index = 0; index < count3; index++) {
         if (this.hasSpecialRenderer(layers[index])) {
            return new CachedItemGeometry(List.of(), itemRenderState.isAnimated(), true);
         }
      }

      List<ItemRenderer.ItemEntry4> arrayList = new ArrayList<>(Math.max(8, count3 * 8));
      ItemRenderer.ItemEntry5 itemEntry5 = new ItemRenderer.ItemEntry5();

      for (int index2 = 0; index2 < count3; index2++) {
         this.collectQuads(arrayList, itemEntry5, layers[index2]);
      }

      arrayList.sort(Comparator.comparingDouble(ItemRenderer.ItemEntry4::depth));
      ItemRenderer.ItemEntry7 of3 = ItemRenderer.ItemEntry7.of(itemEntry5);
      List<ItemGeometryQuad> arrayList2 = new ArrayList<>(arrayList.size());

      for (ItemRenderer.ItemEntry4 itemEntry4 : arrayList) {
         arrayList2.add(this.getAtlas(itemEntry4, of3));
      }

      return new CachedItemGeometry(List.copyOf(arrayList2), itemRenderState.isAnimated(), false);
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
      ByteBuffer byteBuffer = this.scratchBuffer(true);
      this.gpuBuffer2 = RenderSystem.getDevice().createBuffer(() -> "apple_item_params", 128, byteBuffer);
      this.flag = false;
      return this.gpuBuffer2;
   }

   private static int scaleAlpha(int count3, float value5) {
      count3 = opaqueIfNoAlpha(count3);
      float value6 = (count3 >>> 24 & 0xFF) / 255.0F * value5;
      return Math.round(255.0F * value6) << 24
         | Math.round((count3 >>> 16 & 0xFF) * value6) << 16
         | Math.round((count3 >>> 8 & 0xFF) * value6) << 8
         | Math.round((count3 & 0xFF) * value6);
   }

   private static int opaqueIfNoAlpha(int count3) {
      return (count3 & 0xFF000000) == 0 && (count3 & 16777215) != 0 ? count3 | 0xFF000000 : count3;
   }

   int pushAlpha(float value5) {
      int count22 = this.count2;
      if (count22 == 4096) {
         return -1;
      }

      this.values[count22] = value5;
      this.count2++;
      this.flag = true;
      return count22;
   }

   public void upload() {
      if (this.count2 != 0 && this.flag) {
         GpuBuffer gpuBuffer = this.ensureBuffer();
         if (gpuBuffer != null) {
            try {
               ByteBuffer byteBuffer = this.scratchBuffer(false);
               RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
               this.flag = false;
            } catch (RuntimeException exception) {
               this.flag = true;
            }
         }
      }
   }

   private static float cross(float value5, float value6, float value7, float value8) {
      return value5 * value8 - value7 * value6;
   }

   private void submitTo(DrawContext drawContext, ItemDrawData itemDrawData) {
      if (drawContext != null && itemDrawData != null && itemDrawData.visible()) {
         MinecraftClient minecraftClient = MinecraftClient.getInstance();
         if (minecraftClient != null && minecraftClient.getItemModelManager() != null) {
            try {
               GuiRenderState guiRenderState = ((DrawContextMixin)drawContext).getGuiRenderState();
               int currentLayerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
               Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
               ItemRenderer.ItemEntry3 of3 = ItemRenderer.ItemEntry3.of(matrix3x2f);
               CachedItemGeometry cachedItemGeometry = this.getGeometry(minecraftClient, itemDrawData);
               if (cachedItemGeometry.specialRenderer()) {
                  this.drawFallback(drawContext, itemDrawData);
                  return;
               }

               for (ItemGeometryQuad itemGeometryQuad : cachedItemGeometry.quads()) {
                  TextureBinding textureBinding = this.getTexture2(itemGeometryQuad.atlas());
                  if (textureBinding != null) {
                     float options2 = itemDrawData.options().glintMode().shouldRender(itemDrawData.stack(), itemGeometryQuad.foil())
                        ? itemDrawData.options().glintStrength()
                        : 0.0F;
                     int options3 = multiplyColor(itemDrawData.options().color(), itemGeometryQuad.tint(), itemDrawData.options().alpha());
                     this.emitQuads(
                        guiRenderState,
                        currentLayerSerial,
                        matrix3x2f,
                        of3,
                        textureBinding,
                        itemGeometryQuad,
                        itemDrawData.x(),
                        itemDrawData.y(),
                        itemDrawData.size(),
                        options3,
                        options2
                     );
                  }
               }
            } catch (RuntimeException exception) {
               OverlayCore.logger().warn("[RenderItem] Failed to submit item: {}", itemDrawData.stack().getName().getString(), exception);
            }
         }
      }
   }

   private static Vector3f getMulPosition(Vector3fc vector3fc, Matrix4f matrix4f) {
      return new Vector3f(vector3fc).mulPosition(matrix4f);
   }

   private ItemRenderer() {
   }

   public int getOrDefault2(ItemGuiElementRenderState itemGuiElementRenderState) {
      return this.integerByKey.getOrDefault(itemGuiElementRenderState, -1);
   }

   public void drawBatch(RenderPass renderPass) {
      if (renderPass != null && this.count2 != 0) {
         GpuBuffer gpuBuffer = this.getUploadedBuffer();
         if (gpuBuffer != null) {
            renderPass.setUniform("ItemParamsArray", gpuBuffer);
         }
      }
   }

   private TextureBinding getTexture2(Identifier identifier) {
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

      AbstractTexture currentTexture = textureManager.getTexture(identifier);
      if (currentTexture != null && currentTexture.getGlTextureView() != null) {
         ItemRenderer.ItemEntry6 itemEntry6 = this.itemEntry6ByKey.get(identifier);
         if (itemEntry6 != null && itemEntry6.texture() == currentTexture) {
            return itemEntry6.value();
         }

         TextureSetup textureSetup = TextureSetup.of(currentTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
         TextureBinding textureBinding = new TextureBinding(
            identifier, textureSetup, TextureSetup.of(currentTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
         );
         this.itemEntry6ByKey.put(identifier, new ItemRenderer.ItemEntry6(currentTexture, textureBinding));
         return textureBinding;
      } else {
         return null;
      }
   }

   public void clearCache() {
      this.value3.clear();
      this.value4.clear();
      this.itemEntry6ByKey.clear();
   }

   private record ItemEntry(Item item, ComponentMap components, int count, int seed) {
      static ItemRenderer.ItemEntry of(ItemStack itemStack, int count3) {
         return new ItemRenderer.ItemEntry(itemStack.getItem(), itemStack.getImmutableComponents(), itemStack.getCount(), count3);
      }
   }

   private record ItemEntry2(GuiRenderState state, int layerSerial, Identifier texture, ItemRenderer.ItemEntry3 pose, ScreenRect scissor) {
   }

   private record ItemEntry3(float m00, float m01, float m10, float m11, float m20, float m21) {
      static ItemRenderer.ItemEntry3 of(Matrix3x2f matrix3x2f) {
         return new ItemRenderer.ItemEntry3(
            matrix3x2f.m00(), matrix3x2f.m01(), matrix3x2f.m10(), matrix3x2f.m11(), matrix3x2f.m20(), matrix3x2f.m21()
         );
      }
   }

   private record ItemEntry4(
      Identifier atlas,
      float x0,
      float y0,
      float u0,
      float v0,
      float x1,
      float y1,
      float u1,
      float v1,
      float x2,
      float y2,
      float u2,
      float v2,
      float x3,
      float y3,
      float u3,
      float v3,
      int tint,
      boolean foil,
      float depth,
      float area,
      float z0,
      float z1,
      float z2,
      float z3
   ) {
   }

   private static final class ItemEntry5 {
      private float min2 = Float.MAX_VALUE;
      private float min3 = Float.MAX_VALUE;
      private float min4 = Float.MAX_VALUE;
      private float max2 = -Float.MAX_VALUE;
      private float max3 = -Float.MAX_VALUE;
      private float max4 = -Float.MAX_VALUE;
      private boolean flag2;

      private void markDepth() {
         this.flag2 = true;
      }

      private boolean hasDepth() {
         return this.flag2 || this.max4 - this.min4 > 0.02F;
      }

      private void include(float value5, float value6, float value7) {
         this.min2 = Math.min(this.min2, value5);
         this.min3 = Math.min(this.min3, value6);
         this.min4 = Math.min(this.min4, value7);
         this.max2 = Math.max(this.max2, value5);
         this.max3 = Math.max(this.max3, value6);
         this.max4 = Math.max(this.max4, value7);
      }

      private boolean isValid() {
         return this.min2 <= this.max2 && this.min3 <= this.max3;
      }
   }

   private record ItemEntry6(AbstractTexture texture, TextureBinding value) {
   }

   private record ItemEntry7(float minX, float maxY, float scale, float offsetX, float offsetY) {
      private float x(float value5) {
         return this.offsetX + (value5 - this.minX) * this.scale;
      }

      private float y(float value5) {
         return this.offsetY + (this.maxY - value5) * this.scale;
      }

      private static ItemRenderer.ItemEntry7 of(ItemRenderer.ItemEntry5 itemEntry5) {
         if (!itemEntry5.isValid()) {
            return new ItemRenderer.ItemEntry7(0.0F, 1.0F, 1.0F, 0.0F, 0.0F);
         } else {
            float value5 = Math.max(1.0E-4F, itemEntry5.max2 - itemEntry5.min2);
            float value6 = Math.max(1.0E-4F, itemEntry5.max3 - itemEntry5.min3);
            float value7 = Math.max(value5, value6);
            if (itemEntry5.hasDepth()) {
               float value8 = Math.min(1.0F / value7, 1.08F);
               return new ItemRenderer.ItemEntry7(
                  (itemEntry5.min2 + itemEntry5.max2) * 0.5F, (itemEntry5.min3 + itemEntry5.max3) * 0.5F, value8, 0.5F, 0.5F
               );
            } else {
               float value8 = 1.0F / value7;
               return new ItemRenderer.ItemEntry7(
                  itemEntry5.min2,
                  itemEntry5.max3,
                  value8,
                  (1.0F - value5 * value8) * 0.5F,
                  (1.0F - value6 * value8) * 0.5F
               );
            }
         }
      }
   }

   private record ItemEntry8(Object identity, int seed) {
   }
}
