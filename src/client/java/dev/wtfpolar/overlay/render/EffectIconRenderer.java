package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.IconDrawData;
import dev.wtfpolar.overlay.render.TextureReference;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

public final class EffectIconRenderer implements AutoCloseable {
   private static volatile EffectIconRenderer effectIconRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .build();
   public static final RenderPipeline value2 = RenderPipeline.builder()
      .withLocation(of2("pipeline/effect_icon"))
      .withVertexShader(of2("core/effect_icon"))
      .withFragmentShader(of2("core/effect_icon"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .build();
   private final Map<Identifier, EffectIconRenderer.EffectIconEntry> effectIconEntryByKey = new HashMap<>();
   private final Map<EffectIconRenderer.EffectIconEntry3, IconRenderState> iconRenderStateByKey = new LinkedHashMap<>(16);
   private DrawContext drawContext2;

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.iconRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
   }

   public void clearCache() {
      this.effectIconEntryByKey.clear();
   }

   public static EffectIconRenderer getInstance2() {
      EffectIconRenderer currentEffectIconRenderer = effectIconRenderer;
      if (currentEffectIconRenderer == null) {
         synchronized (EffectIconRenderer.class) {
            currentEffectIconRenderer = effectIconRenderer;
            if (currentEffectIconRenderer == null) {
               currentEffectIconRenderer = new EffectIconRenderer();
               effectIconRenderer = currentEffectIconRenderer;
            }
         }
      }

      return currentEffectIconRenderer;
   }

   @Override
   public void close() {
      this.iconRenderStateByKey.clear();
      this.effectIconEntryByKey.clear();
      this.drawContext2 = null;
   }

   public void endContext() {
      this.drawContext2 = null;
      this.iconRenderStateByKey.clear();
   }

   private EffectIconRenderer() {
   }

   public void submit(EffectIconDraw effectIconDraw) {
      this.drawIcon(this.drawContext2, effectIconDraw);
   }

   private TextureReference getTexture2(Identifier identifier) {
      if (identifier == null) {
         return null;
      }

      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient != null && minecraftClient.getTextureManager() != null) {
         AbstractTexture currentTexture = minecraftClient.getTextureManager().getTexture(identifier);
         if (currentTexture != null && currentTexture.getGlTextureView() != null) {
            EffectIconRenderer.EffectIconEntry effectIconEntry = this.effectIconEntryByKey.get(identifier);
            if (effectIconEntry != null && effectIconEntry.texture() == currentTexture) {
               return effectIconEntry.value();
            }

            TextureSetup textureSetup = TextureSetup.of(currentTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            TextureReference textureReference = new TextureReference(identifier, textureSetup);
            this.effectIconEntryByKey.put(identifier, new EffectIconRenderer.EffectIconEntry(currentTexture, textureReference));
            return textureReference;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public void clearStates() {
      this.iconRenderStateByKey.clear();
   }

   private static int identity(int count) {
      return count;
   }

   public static void shutdown() {
      EffectIconRenderer currentEffectIconRenderer = effectIconRenderer;
      if (currentEffectIconRenderer != null) {
         currentEffectIconRenderer.close();
         effectIconRenderer = null;
      }
   }

   private Sprite getSprite2(EffectIconDraw effectIconDraw) {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient != null && effectIconDraw.effect() != null) {
         SpriteAtlasTexture atlasTexture = minecraftClient.getAtlasManager().getAtlasTexture(Atlases.GUI);
         Identifier identifier = InGameHud.getEffectTexture(effectIconDraw.effect());
         return atlasTexture.getSprite(identifier);
      } else {
         return null;
      }
   }

   private void drawIcon(DrawContext drawContext, EffectIconDraw effectIconDraw) {
      if (drawContext != null && effectIconDraw != null && effectIconDraw.visible()) {
         Sprite sprite = this.getSprite2(effectIconDraw);
         if (sprite != null) {
            TextureReference textureReference = this.getTexture2(sprite.getAtlasId());
            if (textureReference != null) {
               IconDrawData iconDrawData = new IconDrawData(
                  effectIconDraw.x(),
                  effectIconDraw.y(),
                  effectIconDraw.size(),
                  sprite.getMinU(),
                  sprite.getMinV(),
                  sprite.getMaxU(),
                  sprite.getMaxV(),
                  identity(effectIconDraw.color())
               );

               try {
                  GuiRenderState guiRenderState = ((DrawContextMixin)drawContext).getGuiRenderState();
                  int currentLayerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
                  Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
                  IconRenderState iconRenderState = new IconRenderState(matrix3x2f, textureReference);
                  iconRenderState.add(iconDrawData);
                  guiRenderState.addSimpleElement(iconRenderState);
               } catch (RuntimeException exception) {
                  OverlayCore.logger().warn("[EffectIconRenderer] Failed to submit effect icon", exception);
               }
            }
         }
      }
   }

   private static Identifier of2(String text) {
      return Identifier.of("apple", text);
   }

   private record EffectIconEntry(AbstractTexture texture, TextureReference value) {
   }

   private record EffectIconEntry2(float m00, float m01, float m10, float m11, float m20, float m21) {
      static EffectIconRenderer.EffectIconEntry2 of(Matrix3x2f matrix3x2f) {
         return new EffectIconRenderer.EffectIconEntry2(
            matrix3x2f.m00(), matrix3x2f.m01(), matrix3x2f.m10(), matrix3x2f.m11(), matrix3x2f.m20(), matrix3x2f.m21()
         );
      }
   }

   private record EffectIconEntry3(GuiRenderState state, int layerSerial, Identifier texture, EffectIconRenderer.EffectIconEntry2 pose) {
   }
}
