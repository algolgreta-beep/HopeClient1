package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.MsdfTextDrawData;
import dev.wtfpolar.overlay.render.MsdfGlyph;
import dev.wtfpolar.overlay.render.RoundedClipStack;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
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

public final class MsdfTextRenderer implements AutoCloseable {
   private static volatile MsdfTextRenderer msdfTextRenderer;
   private static final VertexFormat vertexFormat = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   private static final VertexFormat vertexFormat2 = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("Color", VertexFormatElement.COLOR)
      .add("LineWidth", VertexFormatElement.LINE_WIDTH)
      .build();
   public static final RenderPipeline value2 = RenderPipeline.builder()
      .withLocation(of2("pipeline/msdf_text"))
      .withVertexShader(of2("core/msdf_text"))
      .withFragmentShader(of2("core/msdf_text"))
      .withVertexFormat(vertexFormat, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .build();
   public static final RenderPipeline value3 = RenderPipeline.builder()
      .withLocation(of2("pipeline/msdf_shimmer"))
      .withVertexShader(of2("core/msdf_shimmer"))
      .withFragmentShader(of2("core/msdf_shimmer"))
      .withVertexFormat(vertexFormat2, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .build();
   private final Map<MsdfTextRenderer.MsdfTextEntry3, MsdfTextRenderState> msdfTextRenderStateByKey = new LinkedHashMap<>(32);
   private final Map<MsdfTextRenderer.MsdfTextEntry4, RasterTextRenderState> rasterTextRenderStateByKey = new LinkedHashMap<>(32);
   private final Map<Identifier, MsdfTextRenderer.MsdfTextEntry5> msdfTextEntry5ByKey = new HashMap<>();
   private final SmallTextAtlasBaker smallTextAtlasBaker = new SmallTextAtlasBaker();
   private DrawContext drawContext2;
   private boolean flag;
   private int count;

   public float measure(String text2, String text3, float value) {
      FontAtlas fontAtlas = FontRegistry.getAtlas(text2);
      return fontAtlas == null ? 0.0F : fontAtlas.measure(text3, value);
   }

   public void endFrame() {
      this.smallTextAtlasBaker.flush();
      this.drawContext2 = null;
      this.msdfTextRenderStateByKey.clear();
      this.rasterTextRenderStateByKey.clear();
   }

   public boolean warmupNext() {
      String[] stringArray = FontRegistry.getWarmupNames();
      if (this.count >= stringArray.length) {
         return false;
      }

      FontAtlas fontAtlas = FontRegistry.getAtlas(stringArray[this.count++]);
      if (fontAtlas != null) {
         this.smallTextAtlasBaker.isReady(fontAtlas);
      }

      return true;
   }

   public static void shutdown() {
      MsdfTextRenderer currentMsdfTextRenderer = msdfTextRenderer;
      if (currentMsdfTextRenderer != null) {
         currentMsdfTextRenderer.close();
         msdfTextRenderer = null;
      }
   }

   public void flushBaker() {
      this.smallTextAtlasBaker.resetBudget();
   }

   private static int round2(float value) {
      return Math.round(max2(value) * 255.0F);
   }

   private int applyFade(int count2, float value, MsdfTextDrawData msdfTextDrawData) {
      if (!msdfTextDrawData.hasHorizontalFade()) {
         return count2;
      }

      float value4 = 1.0F;
      if (msdfTextDrawData.fadeLeftStrength() > 0.001F) {
         float fadeLeftX2 = smoothstep(max2((value - msdfTextDrawData.fadeLeftX()) / msdfTextDrawData.fadeWidth()));
         value4 = Math.min(value4, 1.0F - msdfTextDrawData.fadeLeftStrength() * (1.0F - fadeLeftX2));
      }

      if (msdfTextDrawData.fadeRightStrength() > 0.001F) {
         float fadeLeftX2 = smoothstep(max2((msdfTextDrawData.fadeRightX() - value) / msdfTextDrawData.fadeWidth()));
         value4 = Math.min(value4, 1.0F - msdfTextDrawData.fadeRightStrength() * (1.0F - fadeLeftX2));
      }

      int fadeLeftX2 = count2 >>> 24 & 0xFF;
      return Math.round(fadeLeftX2 * value4) << 24 | count2 & 16777215;
   }

   public void submit(MsdfTextDrawData msdfTextDrawData) {
      this.submitTo(this.drawContext2, msdfTextDrawData, false, 0.0F, 0.0F, 0.0F, 0.0F);
   }

   private static int multiplyAlpha(int count2, float value) {
      if (value >= 0.999F) {
         return count2;
      }

      if (value <= 0.001F) {
         return count2 & 16777215;
      }

      int count3 = Math.round((count2 >>> 24 & 0xFF) * value);
      return count3 << 24 | count2 & 16777215;
   }

   public float[] bounds(String text2, String text3, float value) {
      FontAtlas fontAtlas = FontRegistry.getAtlas(text2);
      return fontAtlas == null ? new float[]{0.0F, 0.0F} : fontAtlas.glyphBounds(text3, value);
   }

   private boolean tryRaster(
      GuiRenderState guiRenderState,
      int count2,
      Matrix3x2f matrix3x2f,
      ScreenRect screenRect,
      FontAtlas fontAtlas,
      MsdfTextDrawData msdfTextDrawData
   ) {
      float size2 = msdfTextDrawData.size();
      float value = SmallTextAtlasBaker.max7(size2);
      float value4 = GuiScale.baseScale();
      int count3 = GuiScale.windowScale();
      float m202 = matrix3x2f.m20() * count3;
      float m212 = matrix3x2f.m21() * count3;
      float x2 = msdfTextDrawData.x();
      float value5 = x2;
      int count4 = -1;
      String text2 = msdfTextDrawData.text();
      int count5 = 0;

      while (count5 < text2.length()) {
         int codePointAt2 = text2.codePointAt(count5);
         count5 += Character.charCount(codePointAt2);
         if (codePointAt2 != 10) {
            boolean flag2 = !fontAtlas.isContainsKey(codePointAt2) && SmallTextAtlasBaker.isWhitespace2(codePointAt2);
            MsdfGlyph msdfGlyph = fontAtlas.getGlyph(codePointAt2);
            if (count4 != -1) {
               value5 += fontAtlas.kerning(count4, codePointAt2) * size2;
            }

            if (msdfGlyph.drawable() || flag2) {
               float value7 = value5 * value4 + m202;
               int count6 = Math.round((value7 - (int)Math.floor(value7)) * 4.0F);
               if (count6 == 4) {
                  count6 = 0;
               }

               if (flag2
                  ? !this.smallTextAtlasBaker.isBaked(codePointAt2, value, count6)
                  : !this.smallTextAtlasBaker.tryBake(fontAtlas, codePointAt2, msdfGlyph, value, count6)) {
                  return false;
               }
            }

            value5 += (flag2 ? SmallTextAtlasBaker.getComputeIfAbsent(codePointAt2) : msdfGlyph.advance()) * size2;
            count4 = codePointAt2;
         } else {
            value5 = x2;
            count4 = -1;
         }
      }

      float local3671_17x = msdfTextDrawData.y() + fontAtlas.lineHeight(size2);
      float codePointAt2 = fontAtlas.ascent(size2);
      MsdfTextRenderer.MsdfTextEntry flag2 = MsdfTextRenderer.MsdfTextEntry.of(matrix3x2f);
      float value6 = x2;
      float value7 = Math.round(local3671_17x * value4 + m212);
      int count6 = 0;
      int count7 = -1;
      String text3 = msdfTextDrawData.text();
      int count8 = 0;

      while (count8 < text3.length()) {
         int codePointAt3 = text3.codePointAt(count8);
         count8 += Character.charCount(codePointAt3);
         if (codePointAt3 == 10) {
            value6 = x2;
            value7 = Math.round((local3671_17x + ++count6 * codePointAt2) * value4 + m212);
            count7 = -1;
         } else {
            boolean flag3 = !fontAtlas.isContainsKey(codePointAt3) && SmallTextAtlasBaker.isWhitespace2(codePointAt3);
            MsdfGlyph msdfGlyph2 = fontAtlas.getGlyph(codePointAt3);
            if (count7 != -1) {
               value6 += fontAtlas.kerning(count7, codePointAt3) * size2;
            }

            if (msdfGlyph2.drawable() || flag3) {
               float value8 = value6 * value4 + m202;
               int count9 = (int)Math.floor(value8);
               int count10 = Math.round((value8 - count9) * 4.0F);
               if (count10 == 4) {
                  count10 = 0;
                  count9++;
               }

               SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 smallTextAtlasBakerEntry2 = flag3
                  ? this.smallTextAtlasBaker.lookup(codePointAt3, value, count10)
                  : this.smallTextAtlasBaker.getOrBake(fontAtlas, codePointAt3, msdfGlyph2, value, count10);
               if (smallTextAtlasBakerEntry2.drawable()) {
                  float value9 = count9;
                  float offsetX2 = (value9 + smallTextAtlasBakerEntry2.offsetX() - m202) / value4;
                  float offsetY2 = (value7 - smallTextAtlasBakerEntry2.offsetY() - m212) / value4;
                  float width2 = offsetX2 + smallTextAtlasBakerEntry2.width() / value4;
                  float height2 = offsetY2 + smallTextAtlasBakerEntry2.height() / value4;
                  MsdfTextRenderer.MsdfTextEntry4 msdfTextEntry4 = new MsdfTextRenderer.MsdfTextEntry4(
                     guiRenderState, count2, smallTextAtlasBakerEntry2.page(), flag2, screenRect
                  );
                  RasterTextRenderState rasterTextRenderState = this.rasterTextRenderStateByKey.get(msdfTextEntry4);
                  if (rasterTextRenderState == null) {
                     rasterTextRenderState = new RasterTextRenderState(matrix3x2f, smallTextAtlasBakerEntry2.page().getTextureSetup(), screenRect);
                     this.rasterTextRenderStateByKey.put(msdfTextEntry4, rasterTextRenderState);
                     guiRenderState.addPreparedTextElement(rasterTextRenderState);
                  }

                  RasterTextRenderState rasterTextRenderState2 = rasterTextRenderState;
                  clipAndEmit(
                     offsetX2,
                     offsetY2,
                     width2,
                     height2,
                     smallTextAtlasBakerEntry2.u0(),
                     smallTextAtlasBakerEntry2.v0(),
                     smallTextAtlasBakerEntry2.u1(),
                     smallTextAtlasBakerEntry2.v1(),
                     (value10, value11, value12, value13, value14, value15, value16, value17, value18, value19) -> {
                        int count11 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorTopLeft(), value10, msdfTextDrawData), value18);
                        int count12 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorTopRight(), value12, msdfTextDrawData), value18);
                        int count13 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorBottomRight(), value12, msdfTextDrawData), value19);
                        int count14 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorBottomLeft(), value10, msdfTextDrawData), value19);
                        if ((count11 | count12 | count13 | count14) >>> 24 != 0) {
                           rasterTextRenderState2.add(
                              value10,
                              value11,
                              value12,
                              value13,
                              value14,
                              value15,
                              value16,
                              value17,
                              count11,
                              count12,
                              count13,
                              count14
                           );
                        }
                     }
                  );
               }
            }

            value6 += (flag3 ? SmallTextAtlasBaker.getComputeIfAbsent(codePointAt3) : msdfGlyph2.advance()) * size2;
            count7 = codePointAt3;
         }
      }

      return true;
   }

   private TextureSetup getTextureSetup(Identifier identifier) {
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
         MsdfTextRenderer.MsdfTextEntry5 msdfTextEntry5 = this.msdfTextEntry5ByKey.get(identifier);
         if (msdfTextEntry5 != null && msdfTextEntry5.texture() == currentTexture) {
            return msdfTextEntry5.setup();
         }

         TextureSetup textureSetup = TextureSetup.of(currentTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
         this.msdfTextEntry5ByKey.put(identifier, new MsdfTextRenderer.MsdfTextEntry5(currentTexture, textureSetup));
         return textureSetup;
      } else {
         return null;
      }
   }

   private static int packKey(float value, float value4, float value5, float value6) {
      int count2 = round2(value6);
      int count3 = round2((value + 0.5F) / 2.0F);
      int count4 = round2(value4);
      int count5 = round2(value5);
      return count2 << 24 | count3 << 16 | count4 << 8 | count5;
   }

   private void emitGlyphs(
      MsdfTextRenderState msdfTextRenderState,
      GuiRenderState guiRenderState,
      int count2,
      Matrix3x2f matrix3x2f,
      ScreenRect screenRect,
      FontAtlas fontAtlas,
      MsdfTextDrawData msdfTextDrawData,
      boolean flag2,
      int count3
   ) {
      float size2 = msdfTextDrawData.size();
      float x2 = msdfTextDrawData.x();
      float y2 = msdfTextDrawData.y() + fontAtlas.lineHeight(size2);
      float value = fontAtlas.ascent(size2);
      float[] floatArray = this.measureLines(fontAtlas, msdfTextDrawData.text(), size2);
      float value4 = x2;
      float value5 = y2;
      int count4 = 0;
      int count5 = -1;
      String text2 = msdfTextDrawData.text();
      int count6 = 0;

      while (count6 < text2.length()) {
         int codePointAt2 = text2.codePointAt(count6);
         count6 += Character.charCount(codePointAt2);
         if (codePointAt2 == 10) {
            value4 = x2;
            value5 += value;
            count4++;
            count5 = -1;
         } else {
            MsdfGlyph msdfGlyph = fontAtlas.getGlyph(codePointAt2);
            if (count5 != -1) {
               value4 += fontAtlas.kerning(count5, codePointAt2) * size2;
            }

            if (!fontAtlas.isContainsKey(codePointAt2) && SmallTextAtlasBaker.isWhitespace2(codePointAt2)) {
               if (!this.flag && !flag2 && Math.abs(msdfTextDrawData.rotationDegrees()) < 0.001F) {
                  SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 smallTextAtlasBakerEntry2 = this.smallTextAtlasBaker.lookup(codePointAt2, SmallTextAtlasBaker.max7(size2), 0);
                  if (smallTextAtlasBakerEntry2.drawable()) {
                     float offsetX2 = value4 + smallTextAtlasBakerEntry2.offsetX() / GuiScale.baseScale();
                     float offsetY2 = value5 - smallTextAtlasBakerEntry2.offsetY() / GuiScale.baseScale();
                     MsdfTextRenderer.MsdfTextEntry4 msdfTextEntry4 = new MsdfTextRenderer.MsdfTextEntry4(
                        guiRenderState, count2, smallTextAtlasBakerEntry2.page(), MsdfTextRenderer.MsdfTextEntry.of(matrix3x2f), screenRect
                     );
                     RasterTextRenderState rasterTextRenderState = this.rasterTextRenderStateByKey.get(msdfTextEntry4);
                     if (rasterTextRenderState == null) {
                        rasterTextRenderState = new RasterTextRenderState(matrix3x2f, smallTextAtlasBakerEntry2.page().getTextureSetup(), screenRect);
                        this.rasterTextRenderStateByKey.put(msdfTextEntry4, rasterTextRenderState);
                        guiRenderState.addPreparedTextElement(rasterTextRenderState);
                     }

                     RasterTextRenderState rasterTextRenderState2 = rasterTextRenderState;
                     clipAndEmit(
                        offsetX2,
                        offsetY2,
                        offsetX2 + smallTextAtlasBakerEntry2.width() / GuiScale.baseScale(),
                        offsetY2 + smallTextAtlasBakerEntry2.height() / GuiScale.baseScale(),
                        smallTextAtlasBakerEntry2.u0(),
                        smallTextAtlasBakerEntry2.v0(),
                        smallTextAtlasBakerEntry2.u1(),
                        smallTextAtlasBakerEntry2.v1(),
                        (value11, value12, value13, value14, value15, value16, value17, value18, value19, value20) -> {
                           int count9 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorTopLeft(), value11, msdfTextDrawData), value19);
                           int count10 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorTopRight(), value13, msdfTextDrawData), value19);
                           int count11 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorBottomRight(), value13, msdfTextDrawData), value20);
                           int count12 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorBottomLeft(), value11, msdfTextDrawData), value20);
                           if ((count9 | count10 | count11 | count12) >>> 24 != 0) {
                              rasterTextRenderState2.add(
                                 value11,
                                 value12,
                                 value13,
                                 value14,
                                 value15,
                                 value16,
                                 value17,
                                 value18,
                                 count9,
                                 count10,
                                 count11,
                                 count12
                              );
                           }
                        }
                     );
                  }
               }

               value4 += SmallTextAtlasBaker.getComputeIfAbsent(codePointAt2) * size2;
               count5 = codePointAt2;
            } else {
               if (msdfGlyph.drawable()) {
                  float smallTextAtlasBakerEntry2 = value4 + msdfGlyph.planeLeft() * size2;
                  float offsetX2 = value4 + msdfGlyph.planeRight() * size2;
                  float offsetY2 = value5 - msdfGlyph.planeTop() * size2;
                  float msdfTextEntry4 = value5 - msdfGlyph.planeBottom() * size2;
                  float value6 = count4 < floatArray.length ? floatArray[count4] : 1.0F;
                  float value7 = flag2 ? max2((smallTextAtlasBakerEntry2 - x2) / value6) : 0.0F;
                  float value8 = flag2 ? max2((offsetX2 - x2) / value6) : 0.0F;
                  if (flag2) {
                     int colorTopLeft2 = msdfTextDrawData.colorTopLeft();
                     value7 = packColor(value7, colorTopLeft2);
                     value8 = packColor(value8, colorTopLeft2);
                  }

                  boolean colorTopLeft2 = Math.abs(msdfTextDrawData.rotationDegrees()) >= 0.001F;
                  if (!flag2 && !colorTopLeft2) {
                     MsdfTextRenderState msdfTextRenderState2 = msdfTextRenderState;
                     float value9 = value7;
                     float value10 = value8;
                     clipAndEmit(
                        smallTextAtlasBakerEntry2,
                        offsetY2,
                        offsetX2,
                        msdfTextEntry4,
                        msdfGlyph.u0(),
                        msdfGlyph.v0(),
                        msdfGlyph.u1(),
                        msdfGlyph.v1(),
                        (value11, value12, value13, value14, value15, value16, value17, value18, value19, value20) -> {
                           int count9 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorTopLeft(), value11, msdfTextDrawData), value19);
                           int count10 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorTopRight(), value13, msdfTextDrawData), value19);
                           int count11 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorBottomRight(), value13, msdfTextDrawData), value20);
                           int count12 = multiplyAlpha(this.applyFade(msdfTextDrawData.colorBottomLeft(), value11, msdfTextDrawData), value20);
                           if ((count9 | count10 | count11 | count12) >>> 24 != 0) {
                              msdfTextRenderState2.addGlyph(
                                 value11,
                                 value12,
                                 value13,
                                 value14,
                                 value15,
                                 value16,
                                 value17,
                                 value18,
                                 count9,
                                 count10,
                                 count11,
                                 count12,
                                 value9,
                                 value10,
                                 0.0F,
                                 0.0F,
                                 0.0F
                              );
                           }
                        }
                     );
                  } else {
                     int count7 = flag2
                        ? count3
                        : RoundedClipStack.applyClip(this.applyFade(msdfTextDrawData.colorTopLeft(), smallTextAtlasBakerEntry2, msdfTextDrawData), smallTextAtlasBakerEntry2, offsetY2);
                     int value9 = flag2
                        ? count3
                        : RoundedClipStack.applyClip(this.applyFade(msdfTextDrawData.colorTopRight(), offsetX2, msdfTextDrawData), offsetX2, offsetY2);
                     int value10 = flag2
                        ? count3
                        : RoundedClipStack.applyClip(this.applyFade(msdfTextDrawData.colorBottomRight(), offsetX2, msdfTextDrawData), offsetX2, msdfTextEntry4);
                     int count8 = flag2
                        ? count3
                        : RoundedClipStack.applyClip(this.applyFade(msdfTextDrawData.colorBottomLeft(), smallTextAtlasBakerEntry2, msdfTextDrawData), smallTextAtlasBakerEntry2, msdfTextEntry4);
                     if (flag2 || (count7 | value9 | value10 | count8) >>> 24 != 0) {
                        msdfTextRenderState.addGlyph(
                           smallTextAtlasBakerEntry2,
                           offsetY2,
                           offsetX2,
                           msdfTextEntry4,
                           msdfGlyph.u0(),
                           msdfGlyph.v0(),
                           msdfGlyph.u1(),
                           msdfGlyph.v1(),
                           count7,
                           value9,
                           value10,
                           count8,
                           value7,
                           value8,
                           msdfTextDrawData.rotationDegrees(),
                           msdfTextDrawData.rotationOriginX(),
                           msdfTextDrawData.rotationOriginY()
                        );
                     }
                  }
               }

               value4 += msdfGlyph.advance() * size2;
               count5 = codePointAt2;
            }
         }
      }
   }

   private static float packColor(float value, int count2) {
      int count3 = Math.round(max2(value) * 63.0F);
      int count4 = Math.round((count2 >>> 16 & 0xFF) / 255.0F * 63.0F);
      int count5 = Math.round((count2 >>> 8 & 0xFF) / 255.0F * 63.0F);
      int count6 = Math.round((count2 & 0xFF) / 255.0F * 63.0F);
      return count3 + count6 * 64 + count5 * 4096 + count4 * 262144;
   }

   @Override
   public void close() {
      this.reset();
   }

   private static float max2(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   public static void shutdown2() {
      MsdfTextRenderer currentMsdfTextRenderer = msdfTextRenderer;
      if (currentMsdfTextRenderer != null) {
         currentMsdfTextRenderer.reset();
      } else {
         FontRegistry.clearCache();
      }
   }

   private static void clipAndEmit(
      float value,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      MsdfTextRenderer.MsdfTextEntry2 msdfTextEntry2
   ) {
      if (!RoundedClipStack.isFlag()) {
         msdfTextEntry2.emit(value, value4, value5, value6, value7, value8, value9, value10, 1.0F, 1.0F);
      } else {
         float value11 = RoundedClipStack.getValue();
         float value12 = RoundedClipStack.getValue2();
         float value13 = value11 + RoundedClipStack.getValue3();
         float value14 = value12 + RoundedClipStack.getValue4();
         if (!(value >= value13)
            && !(value5 <= value11)
            && !(value4 >= value14)
            && !(value6 <= value12)
            && !(value5 <= value)
            && !(value6 <= value4)) {
            float value15 = value5 - value;
            float value16 = value6 - value4;
            float value17 = Math.max(value, value11);
            float value18 = Math.min(value5, value13);
            float value19 = Math.max(value4, value12);
            float value20 = Math.min(value6, value14);
            float value21 = value7 + (value9 - value7) * (value17 - value) / value15;
            float value22 = value7 + (value9 - value7) * (value18 - value) / value15;
            float value23 = value12 + 1.0F;
            float value24 = value14 - 1.0F;
            float[] floatArray = new float[]{
               value19,
               Math.min(Math.max(value23, value19), value20),
               Math.min(Math.max(value24, value19), value20),
               value20
            };
            Arrays.sort(floatArray);

            for (int index = 0; index < 3; index++) {
               float value25 = floatArray[index];
               float value26 = floatArray[index + 1];
               if (!(value26 - value25 < 1.0E-4F)) {
                  float value27 = value8 + (value10 - value8) * (value25 - value4) / value16;
                  float value28 = value8 + (value10 - value8) * (value26 - value4) / value16;
                  msdfTextEntry2.emit(
                     value17,
                     value25,
                     value18,
                     value26,
                     value21,
                     value27,
                     value22,
                     value28,
                     edgeFade(value25, value12, value14),
                     edgeFade(value26, value12, value14)
                  );
               }
            }
         }
      }
   }

   private static float edgeFade(float value, float value4, float value5) {
      float value6 = Math.min((value - value4) / 1.0F, (value5 - value) / 1.0F);
      return Math.max(0.0F, Math.min(1.0F, value6));
   }

   private void reset() {
      this.count = 0;
      this.drawContext2 = null;
      this.msdfTextRenderStateByKey.clear();
      this.rasterTextRenderStateByKey.clear();
      this.msdfTextEntry5ByKey.clear();
      this.smallTextAtlasBaker.reset();
      FontRegistry.clearCache();
   }

   private float[] measureLines(FontAtlas fontAtlas, String text2, float value) {
      int count2 = 1;

      for (int index = 0; index < text2.length(); index++) {
         if (text2.charAt(index) == '\n') {
            count2++;
         }
      }

      float[] floatArray = new float[count2];
      int count3 = 0;
      int count4 = -1;
      int count5 = 0;

      while (count5 < text2.length()) {
         int codePointAt2 = text2.codePointAt(count5);
         count5 += Character.charCount(codePointAt2);
         if (codePointAt2 == 10) {
            floatArray[count3] = Math.max(floatArray[count3], 1.0F);
            count3++;
            count4 = -1;
         } else {
            MsdfGlyph msdfGlyph = fontAtlas.getGlyph(codePointAt2);
            if (count4 != -1) {
               floatArray[count3] += fontAtlas.kerning(count4, codePointAt2) * value;
            }

            floatArray[count3] += (
                  !fontAtlas.isContainsKey(codePointAt2) && SmallTextAtlasBaker.isWhitespace2(codePointAt2)
                     ? SmallTextAtlasBaker.getComputeIfAbsent(codePointAt2)
                     : msdfGlyph.advance()
               )
               * value;
            count4 = codePointAt2;
         }
      }

      for (int local3684_8x = 0; local3684_8x < floatArray.length; local3684_8x++) {
         floatArray[local3684_8x] = Math.max(floatArray[local3684_8x], 1.0F);
      }

      return floatArray;
   }

   private static Identifier of2(String text2) {
      return Identifier.of("apple", text2);
   }

   public void submitClipped(MsdfTextDrawData msdfTextDrawData, float value, float value4, float value5, float value6) {
      this.submitTo(this.drawContext2, msdfTextDrawData, true, value, value4, value5, value6);
   }

   private MsdfTextRenderer() {
   }

   public void setFlag(boolean flag2) {
      this.flag = flag2;
   }

   public void beginContext(DrawContext drawContext) {
      if (this.drawContext2 != drawContext) {
         this.msdfTextRenderStateByKey.clear();
         this.rasterTextRenderStateByKey.clear();
      }

      this.drawContext2 = drawContext;
      this.smallTextAtlasBaker.flushIfDirty();
   }

   public void clearCache2() {
      this.msdfTextEntry5ByKey.clear();
   }

   public boolean canDisplay(String text2, int count2) {
      FontAtlas fontAtlas = FontRegistry.getAtlas(text2);
      return fontAtlas != null && fontAtlas.isContainsKey(count2);
   }

   public static MsdfTextRenderer getInstance2() {
      MsdfTextRenderer currentMsdfTextRenderer = msdfTextRenderer;
      if (currentMsdfTextRenderer == null) {
         synchronized (MsdfTextRenderer.class) {
            currentMsdfTextRenderer = msdfTextRenderer;
            if (currentMsdfTextRenderer == null) {
               currentMsdfTextRenderer = new MsdfTextRenderer();
               msdfTextRenderer = currentMsdfTextRenderer;
            }
         }
      }

      return currentMsdfTextRenderer;
   }

   private void submitTo(
      DrawContext drawContext, MsdfTextDrawData msdfTextDrawData, boolean flag2, float value, float value4, float value5, float value6
   ) {
      if (drawContext != null && msdfTextDrawData != null && msdfTextDrawData.visible()) {
         FontAtlas fontAtlas = FontRegistry.getAtlas(msdfTextDrawData.fontName());
         if (fontAtlas != null) {
            try {
               Matrix3x2f matrix3x2f = GuiScale.guiMatrix(drawContext);
               GuiRenderState guiRenderState = ((DrawContextMixin)drawContext).getGuiRenderState();
               int currentLayerSerial = ((GuiLayerSerialAccess)guiRenderState).getLayerSerial();
               ScreenRect screenRect = ScissorStack.getPeek();
               boolean flag3 = !flag2 && Math.abs(msdfTextDrawData.rotationDegrees()) < 0.001F && msdfTextDrawData.size() <= 20.0F;
               if (flag3
                  && !this.flag
                  && SmallTextAtlasBaker.isPixelAligned(matrix3x2f)
                  && this.smallTextAtlasBaker.isReady(fontAtlas)
                  && this.tryRaster(guiRenderState, currentLayerSerial, matrix3x2f, screenRect, fontAtlas, msdfTextDrawData)) {
                  return;
               }

               TextureSetup textureSetup = this.getTextureSetup(fontAtlas.getIdentifier2());
               if (textureSetup == null) {
                  return;
               }

               int count2 = flag2 ? packKey(value, value4, value5, value6) : 0;
               MsdfTextRenderer.MsdfTextEntry3 msdfTextEntry3 = new MsdfTextRenderer.MsdfTextEntry3(
                  guiRenderState, currentLayerSerial, fontAtlas.getIdentifier2(), MsdfTextRenderer.MsdfTextEntry.of(matrix3x2f), screenRect, flag2, count2
               );
               MsdfTextRenderState msdfTextRenderState = this.msdfTextRenderStateByKey.get(msdfTextEntry3);
               if (msdfTextRenderState == null) {
                  msdfTextRenderState = new MsdfTextRenderState(matrix3x2f, textureSetup, screenRect, flag2, fontAtlas.getValue());
                  this.msdfTextRenderStateByKey.put(msdfTextEntry3, msdfTextRenderState);
                  guiRenderState.addPreparedTextElement(msdfTextRenderState);
               }

               this.emitGlyphs(msdfTextRenderState, guiRenderState, currentLayerSerial, matrix3x2f, screenRect, fontAtlas, msdfTextDrawData, flag2, count2);
            } catch (RuntimeException exception) {
               OverlayCore.logger().warn("[MSDF] Failed to submit text: {}", msdfTextDrawData.text(), exception);
            }
         }
      }
   }

   private static float smoothstep(float value) {
      return value * value * (3.0F - 2.0F * value);
   }

   private record MsdfTextEntry(float m00, float m01, float m10, float m11, float m20, float m21) {
      static MsdfTextRenderer.MsdfTextEntry of(Matrix3x2f matrix3x2f) {
         return new MsdfTextRenderer.MsdfTextEntry(
            matrix3x2f.m00(), matrix3x2f.m01(), matrix3x2f.m10(), matrix3x2f.m11(), matrix3x2f.m20(), matrix3x2f.m21()
         );
      }
   }

   private interface MsdfTextEntry2 {
      void emit(float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10);
   }

   private record MsdfTextEntry3(
      GuiRenderState state, int layerSerial, Identifier atlas, MsdfTextRenderer.MsdfTextEntry pose, ScreenRect scissorArea, boolean shimmer, int shimmerParams
   ) {
   }

   private record MsdfTextEntry4(
      GuiRenderState state, int layerSerial, SmallTextAtlasBaker.SmallTextAtlasBakerEntry page, MsdfTextRenderer.MsdfTextEntry pose, ScreenRect scissorArea
   ) {
   }

   private record MsdfTextEntry5(AbstractTexture texture, TextureSetup setup) {
   }
}
