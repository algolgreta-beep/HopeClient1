package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.render.RasterTextDrawData;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.RasterGlyphCache;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.RasterGlyphQuad;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.RasterTextLayout;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

public final class TextAtlasRenderer implements AutoCloseable {
   private static volatile TextAtlasRenderer textAtlasRenderer;
   public static final RenderPipeline value = RenderPipeline.builder()
      .withLocation(of2("pipeline/text_atlas"))
      .withVertexShader(of2("core/text_atlas"))
      .withFragmentShader(of2("core/text_atlas"))
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline value2 = RenderPipeline.builder()
      .withLocation(of2("pipeline/text_atlas_fade"))
      .withVertexShader(of2("core/text_atlas_fade"))
      .withFragmentShader(of2("core/text_atlas_fade"))
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withSampler("Sampler0")
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .build();
   private final RasterFontAtlas rasterFontAtlas = new RasterFontAtlas();
   private final Map<TextAtlasRenderer.TextAtlasEntry5, RasterGlyphRenderState> rasterGlyphRenderStateByKey = new LinkedHashMap<>(64);
   private DrawContext drawContext2;

   private RasterTextDrawData getFontName(RasterTextDrawData rasterTextDrawData) {
      return new RasterTextDrawData(
         rasterTextDrawData.fontName(),
         rasterTextDrawData.text(),
         rasterTextDrawData.x(),
         rasterTextDrawData.y(),
         rasterTextDrawData.size(),
         fixAlpha(rasterTextDrawData.colorTopLeft()),
         fixAlpha(rasterTextDrawData.colorTopRight()),
         fixAlpha(rasterTextDrawData.colorBottomRight()),
         fixAlpha(rasterTextDrawData.colorBottomLeft()),
         rasterTextDrawData.rotationDegrees(),
         rasterTextDrawData.rotationOriginX(),
         rasterTextDrawData.rotationOriginY(),
         rasterTextDrawData.fadeLeft(),
         rasterTextDrawData.fadeRight(),
         rasterTextDrawData.fadeLeftX(),
         rasterTextDrawData.fadeRightX(),
         rasterTextDrawData.fadeWidth(),
         rasterTextDrawData.fadeLeftStrength(),
         rasterTextDrawData.fadeRightStrength(),
         rasterTextDrawData.snapOrigin()
      );
   }

   private static boolean forceOpaque(int count) {
      return false;
   }

   public float measure(String text2, String text3, float value3) {
      return text3 != null && !text3.isEmpty() ? this.rasterFontAtlas.getCache(text2, value3).measureCached(text3) : 0.0F;
   }

   private static int fixAlpha(int count) {
      return forceOpaque(count) ? count | 0xFF000000 : count;
   }

   private boolean isColorTopLeft(RasterTextDrawData rasterTextDrawData) {
      return forceOpaque(rasterTextDrawData.colorTopLeft())
         || forceOpaque(rasterTextDrawData.colorTopRight())
         || forceOpaque(rasterTextDrawData.colorBottomRight())
         || forceOpaque(rasterTextDrawData.colorBottomLeft());
   }

   private static Identifier of2(String text2) {
      return Identifier.of("apple", text2);
   }

   public void drawOnce(DrawContext drawContext, RasterTextDrawData rasterTextDrawData) {
      this.beginContext(drawContext);
      this.submit(rasterTextDrawData);
      this.endContext();
   }

   public void endContext() {
      this.drawContext2 = null;
      this.rasterGlyphRenderStateByKey.clear();
   }

   public void submit(RasterTextDrawData rasterTextDrawData) {
      this.submitTo(this.drawContext2, rasterTextDrawData);
   }

   private void submitTo(DrawContext drawContext, RasterTextDrawData rasterTextDrawData) {
      if (drawContext != null && rasterTextDrawData != null) {
         RasterTextDrawData rasterTextDrawData2 = this.isColorTopLeft(rasterTextDrawData) ? this.getFontName(rasterTextDrawData) : rasterTextDrawData;
         if (rasterTextDrawData2.visible()) {
            try {
               RasterGlyphCache rasterGlyphCache = this.rasterFontAtlas.getCache(rasterTextDrawData2.fontName(), rasterTextDrawData2.size());
               Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
               RasterTextLayout rasterTextLayout = rasterGlyphCache.layoutCached(rasterTextDrawData2.text());
               if (rasterTextLayout.isEmpty2()) {
                  return;
               }

               rasterGlyphCache.flushTextures();
               GuiRenderState guiRenderState = ((DrawContextMixin)drawContext).getGuiRenderState();
               int currentLayerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
               TextAtlasRenderer.TextAtlasEntry of3 = TextAtlasRenderer.TextAtlasEntry.of(matrix3x2f);
               ScreenRect screenRect = ScissorStack.getPeek();
               RenderPipeline renderPipeline = rasterTextDrawData2.hasHorizontalFade() ? value2 : value;

               for (RasterTextLayout.RasterTextLayoutEntry rasterTextLayoutEntry : rasterTextLayout.getRasterTextLayoutEntrys()) {
                  if (!rasterTextLayoutEntry.glyphs().isEmpty()) {
                     TextAtlasRenderer.TextAtlasEntry5 textAtlasEntry5 = new TextAtlasRenderer.TextAtlasEntry5(
                        guiRenderState, currentLayerSerial, rasterTextLayoutEntry.page(), of3, screenRect, renderPipeline
                     );
                     RasterGlyphRenderState rasterGlyphRenderState = this.rasterGlyphRenderStateByKey.get(textAtlasEntry5);
                     if (rasterGlyphRenderState == null) {
                        rasterGlyphRenderState = new RasterGlyphRenderState(matrix3x2f, rasterTextLayoutEntry.page(), screenRect, renderPipeline);
                        this.rasterGlyphRenderStateByKey.put(textAtlasEntry5, rasterGlyphRenderState);
                        guiRenderState.addPreparedTextElement(rasterGlyphRenderState);
                     }

                     rasterGlyphRenderState.add(
                        rasterTextLayoutEntry.glyphs(),
                        rasterTextDrawData2.x(),
                        rasterTextDrawData2.y(),
                        rasterTextDrawData2.colorTopLeft(),
                        rasterTextDrawData2.colorTopRight(),
                        rasterTextDrawData2.colorBottomRight(),
                        rasterTextDrawData2.colorBottomLeft(),
                        rasterTextDrawData2.rotationDegrees(),
                        rasterTextDrawData2.rotationOriginX(),
                        rasterTextDrawData2.rotationOriginY(),
                        rasterTextDrawData2.fadeLeft(),
                        rasterTextDrawData2.fadeRight(),
                        rasterTextDrawData2.fadeLeftX(),
                        rasterTextDrawData2.fadeRightX(),
                        rasterTextDrawData2.fadeWidth(),
                        rasterTextDrawData2.fadeLeftStrength(),
                        rasterTextDrawData2.fadeRightStrength(),
                        rasterTextDrawData2.snapOrigin()
                     );
                  }
               }
            } catch (RuntimeException exception) {
               OverlayCore.logger().warn("[FontRenderer] Failed to submit text: {}", rasterTextDrawData2.text(), exception);
            }
         }
      }
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.rasterGlyphRenderStateByKey.clear();
         this.rasterFontAtlas.close2();
      }

      this.drawContext2 = drawContext;
   }

   private TextAtlasRenderer() {
   }

   public TextAtlasRenderer.TextAtlasEntry2 layout(String text2, String text3, float value3) {
      if (text3 != null && !text3.isEmpty() && !(value3 <= 0.0F)) {
         try {
            RasterGlyphCache rasterGlyphCache = this.rasterFontAtlas.getCache(text2, value3);
            RasterTextLayout rasterTextLayout = rasterGlyphCache.layoutCached(text3);
            if (rasterTextLayout.isEmpty2()) {
               return TextAtlasRenderer.TextAtlasEntry2.EMPTY;
            }

            rasterGlyphCache.flushTextures();
            List<TextAtlasRenderer.TextAtlasEntry4> arrayList = new ArrayList<>(rasterTextLayout.getRasterTextLayoutEntrys().size());

            for (RasterTextLayout.RasterTextLayoutEntry rasterTextLayoutEntry : rasterTextLayout.getRasterTextLayoutEntrys()) {
               List<TextAtlasRenderer.TextAtlasEntry3> arrayList2 = new ArrayList<>(rasterTextLayoutEntry.glyphs().size());

               for (RasterGlyphQuad rasterGlyphQuad : rasterTextLayoutEntry.glyphs()) {
                  arrayList2.add(
                     new TextAtlasRenderer.TextAtlasEntry3(
                        rasterGlyphQuad.x0(),
                        rasterGlyphQuad.y0(),
                        rasterGlyphQuad.x1(),
                        rasterGlyphQuad.y1(),
                        rasterGlyphQuad.u0(),
                        rasterGlyphQuad.v0(),
                        rasterGlyphQuad.u1(),
                        rasterGlyphQuad.v1()
                     )
                  );
               }

               arrayList.add(new TextAtlasRenderer.TextAtlasEntry4(rasterTextLayoutEntry.page().getTextureSetup(), arrayList2));
            }

            return new TextAtlasRenderer.TextAtlasEntry2(arrayList, rasterTextLayout.getValue(), rasterTextLayout.getValue2());
         } catch (RuntimeException exception) {
            OverlayCore.logger().warn("[FontRenderer] Failed to layout glyph pattern: {}", text3, exception);
            return TextAtlasRenderer.TextAtlasEntry2.EMPTY;
         }
      } else {
         return TextAtlasRenderer.TextAtlasEntry2.EMPTY;
      }
   }

   public static TextAtlasRenderer getInstance() {
      TextAtlasRenderer currentTextAtlasRenderer = textAtlasRenderer;
      if (currentTextAtlasRenderer == null) {
         synchronized (TextAtlasRenderer.class) {
            currentTextAtlasRenderer = textAtlasRenderer;
            if (currentTextAtlasRenderer == null) {
               currentTextAtlasRenderer = new TextAtlasRenderer();
               textAtlasRenderer = currentTextAtlasRenderer;
            }
         }
      }

      return currentTextAtlasRenderer;
   }

   public static void shutdown() {
      TextAtlasRenderer currentTextAtlasRenderer = textAtlasRenderer;
      if (currentTextAtlasRenderer != null) {
         currentTextAtlasRenderer.close();
         textAtlasRenderer = null;
      }
   }

   @Override
   public void close() {
      this.drawContext2 = null;
      this.rasterGlyphRenderStateByKey.clear();
      this.rasterFontAtlas.close();
   }

   private record TextAtlasEntry(float m00, float m01, float m10, float m11, float m20, float m21) {
      static TextAtlasRenderer.TextAtlasEntry of(Matrix3x2f matrix3x2f) {
         return new TextAtlasRenderer.TextAtlasEntry(
            matrix3x2f.m00(), matrix3x2f.m01(), matrix3x2f.m10(), matrix3x2f.m11(), matrix3x2f.m20(), matrix3x2f.m21()
         );
      }
   }

   public record TextAtlasEntry2(List<TextAtlasRenderer.TextAtlasEntry4> pages, float width, float height) {
      public static final TextAtlasRenderer.TextAtlasEntry2 EMPTY = new TextAtlasRenderer.TextAtlasEntry2(List.of(), 0.0F, 0.0F);

      public boolean empty() {
         return this.pages.isEmpty();
      }

      public TextAtlasEntry2 {
         pages = List.copyOf(pages);
      }
   }

   public record TextAtlasEntry3(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
   }

   public record TextAtlasEntry4(TextureSetup textureSetup, List<TextAtlasRenderer.TextAtlasEntry3> glyphs) {
      public TextAtlasEntry4 {
         glyphs = List.copyOf(glyphs);
      }
   }

   private record TextAtlasEntry5(
      GuiRenderState state, int layerSerial, FontTexture page, TextAtlasRenderer.TextAtlasEntry pose, ScreenRect scissorArea, RenderPipeline pipeline
   ) {
   }
}
