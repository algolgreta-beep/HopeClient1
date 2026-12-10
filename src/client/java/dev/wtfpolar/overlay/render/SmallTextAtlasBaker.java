package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.MsdfGlyph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.resource.Resource;
import org.joml.Matrix3x2f;

final class SmallTextAtlasBaker implements AutoCloseable {
   static final float value = 20.0F;
   static final int count = 4;
   private static final SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 smallTextAtlasBakerEntry2 = new SmallTextAtlasBaker.SmallTextAtlasBakerEntry2(null, 0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0, 0);
   private static final FontRenderContext fontRenderContext = new FontRenderContext(
      new AffineTransform(), RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_OFF
   );
   private static final Font font3 = new Font("SansSerif", 0, 32);
   private static final ExecutorService executorService = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "apple-msdf-face-loader");
      thread.setDaemon(true);
      return thread;
   });
   private static final Map<Integer, Float> floatByKey = new ConcurrentHashMap<>();
   private final Map<FontAtlas, Optional<SmallTextAtlasBaker.SmallTextAtlasBakerEntry3>> smallTextAtlasBakerEntry3ByKey = new ConcurrentHashMap<>();
   private final Map<FontAtlas, Optional<Font>> fontByKey = new ConcurrentHashMap<>();
   private final Set<FontAtlas> fontAtlasList = ConcurrentHashMap.newKeySet();
   private final Map<FontAtlas, Map<Long, SmallTextAtlasBaker.SmallTextAtlasBakerEntry2>> smallTextAtlasBakerEntry2ByKey = new HashMap<>();
   private final Map<Long, SmallTextAtlasBaker.SmallTextAtlasBakerEntry2> smallTextAtlasBakerEntry2ByKey2 = new HashMap<>();
   private final List<SmallTextAtlasBaker.SmallTextAtlasBakerEntry> smallTextAtlasBakerEntrys = new ArrayList<>();
   private boolean flag;
   private long time;
   private long nanoTime2 = 2000000L;

   void reset() {
      this.releasePages();
      this.smallTextAtlasBakerEntry3ByKey.clear();
      this.fontByKey.clear();
      this.fontAtlasList.clear();
      this.flag = false;
   }

   static boolean isWhitespace2(int count7) {
      return count7 > 32 && !Character.isWhitespace(count7) && Character.isDefined(count7) && font3.canDisplay(count7);
   }

   private void releasePages() {
      for (SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry : this.smallTextAtlasBakerEntrys) {
         smallTextAtlasBakerEntry.close();
      }

      this.smallTextAtlasBakerEntrys.clear();
      this.smallTextAtlasBakerEntry2ByKey.clear();
      this.smallTextAtlasBakerEntry2ByKey2.clear();
   }

   private SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 bakeMsdf(
      FontAtlas fontAtlas, int count7, MsdfGlyph msdfGlyph, float value2, float value3
   ) {
      Font font = this.getFont(fontAtlas);
      if (font != null) {
         SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 smallTextAtlasBakerEntry22 = this.bakeGlyph(font, count7, value2, value3);
         if (smallTextAtlasBakerEntry22 != null) {
            return smallTextAtlasBakerEntry22;
         }
      }

      return this.bakeFromMsdf(fontAtlas, msdfGlyph, value2, value3);
   }

   private SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 bakeGlyph(Font font, int count7, float value2, float value3) {
      float value4 = value2 * GuiScale.baseScale();
      int count8 = 3;
      Font font2 = font.deriveFont(0, value4 * count8);
      GlyphVector glyphVector = font2.createGlyphVector(fontRenderContext, new String(Character.toChars(count7)));
      if (glyphVector.getNumGlyphs() == 0) {
         return smallTextAtlasBakerEntry2;
      }

      float value5 = value3 * count8;
      Rectangle pixelBounds = glyphVector.getPixelBounds(fontRenderContext, value5, 0.0F);
      if (pixelBounds.width > 0 && pixelBounds.height > 0) {
         int floorDiv2 = Math.floorDiv(pixelBounds.x, count8);
         int floorDiv3 = Math.floorDiv(pixelBounds.y, count8);
         int floorDiv4 = -Math.floorDiv(-(pixelBounds.x + pixelBounds.width), count8);
         int floorDiv5 = -Math.floorDiv(-(pixelBounds.y + pixelBounds.height), count8);
         int count9 = floorDiv4 - floorDiv2 + 4;
         int count10 = floorDiv5 - floorDiv3 + 4;
         if (count9 <= 1024 && count10 <= 1024) {
            int count11 = count9 * count8;
            int count12 = count10 * count8;
            BufferedImage bufferedImage = new BufferedImage(count11, count12, 2);
            Graphics2D graphics2D = bufferedImage.createGraphics();
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics2D.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_NORMALIZE);
            graphics2D.setColor(Color.WHITE);
            graphics2D.drawGlyphVector(glyphVector, (2 - floorDiv2) * count8 + value5, (2 - floorDiv3) * count8);
            graphics2D.dispose();
            int[] rGB = bufferedImage.getRGB(0, 0, count11, count12, null, 0, count11);
            int[] intArray = new int[count9 * count10];
            int count13 = count8 * count8;

            for (int index = 0; index < count10; index++) {
               for (int index2 = 0; index2 < count9; index2++) {
                  int count14 = 0;
                  int count15 = index * count8 * count11 + index2 * count8;

                  for (int index3 = 0; index3 < count8; index3++) {
                     int count16 = count15 + index3 * count11;

                     for (int index4 = 0; index4 < count8; index4++) {
                        count14 += rGB[count16 + index4] >>> 24 & 0xFF;
                     }
                  }

                  intArray[index * count9 + index2] = gammaCorrect((float)count14 / count13);
               }
            }

            SmallTextAtlasBaker.SmallTextAtlasBakerEntry4 smallTextAtlasBakerEntry4 = this.allocate(count9, count10);
            if (smallTextAtlasBakerEntry4 == null) {
               return smallTextAtlasBakerEntry2;
            }

            smallTextAtlasBakerEntry4.page.blitPixels(intArray, count9, count10, smallTextAtlasBakerEntry4.x, smallTextAtlasBakerEntry4.y);
            float value6 = 9.765625E-4F;
            return new SmallTextAtlasBaker.SmallTextAtlasBakerEntry2(
               smallTextAtlasBakerEntry4.page,
               smallTextAtlasBakerEntry4.x * value6,
               smallTextAtlasBakerEntry4.y * value6,
               (smallTextAtlasBakerEntry4.x + count9) * value6,
               (smallTextAtlasBakerEntry4.y + count10) * value6,
               floorDiv2 - 2,
               -floorDiv3 + 2,
               count9,
               count10
            );
         } else {
            return smallTextAtlasBakerEntry2;
         }
      } else {
         return smallTextAtlasBakerEntry2;
      }
   }

   static boolean isPixelAligned(Matrix3x2f matrix3x2f) {
      float value2 = GuiScale.baseScale();
      int count7 = GuiScale.windowScale();
      return Math.abs(matrix3x2f.m01()) < 1.0E-4F
         && Math.abs(matrix3x2f.m10()) < 1.0E-4F
         && Math.abs(matrix3x2f.m00() * count7 - value2) < 0.001F
         && Math.abs(matrix3x2f.m11() * count7 - value2) < 0.001F;
   }

   SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 lookup(int count7, float value2, int count8) {
      long time3 = (long)count7 << 16 | (long)Math.round(value2 * 4.0F) << 2 | count8;
      SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 smallTextAtlasBakerEntry22 = this.smallTextAtlasBakerEntry2ByKey2.get(time3);
      if (smallTextAtlasBakerEntry22 == null) {
         long nanoTime3 = System.nanoTime();
         smallTextAtlasBakerEntry22 = this.bakeGlyph(font3, count7, value2, count8 / 4.0F);
         this.nanoTime2 = this.nanoTime2 - (System.nanoTime() - nanoTime3);
         this.smallTextAtlasBakerEntry2ByKey2.put(time3, smallTextAtlasBakerEntry22);
      }

      if (smallTextAtlasBakerEntry22.page() != null) {
         smallTextAtlasBakerEntry22.page().time2 = this.time;
      }

      return smallTextAtlasBakerEntry22;
   }

   void flush() {
      for (SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry : this.smallTextAtlasBakerEntrys) {
         smallTextAtlasBakerEntry.uploadDirty();
      }
   }

   private SmallTextAtlasBaker.SmallTextAtlasBakerEntry3 getAtlasInfo(FontAtlas fontAtlas) {
      Optional<SmallTextAtlasBaker.SmallTextAtlasBakerEntry3> nested0497 = this.smallTextAtlasBakerEntry3ByKey.get(fontAtlas);
      return nested0497 == null ? null : nested0497.orElse(null);
   }

   void resetBudget() {
      this.nanoTime2 = 2000000L;
      this.time++;
   }

   private static int gammaCorrect(float value2) {
      double amount = max6(value2 / 255.0F);
      return (int)Math.min(255L, Math.round(Math.pow(amount, 0.72) * 255.0));
   }

   boolean tryBake(FontAtlas fontAtlas, int count7, MsdfGlyph msdfGlyph, float value2, int count8) {
      Map<Long, SmallTextAtlasBaker.SmallTextAtlasBakerEntry2> ifAbsent = this.smallTextAtlasBakerEntry2ByKey.computeIfAbsent(fontAtlas, fontAtlas2 -> new HashMap<>());
      long time3 = (long)count7 << 16 | (long)Math.round(value2 * 4.0F) << 2 | count8;
      if (ifAbsent.containsKey(time3)) {
         return true;
      }

      if (this.nanoTime2 <= 0L) {
         return false;
      }

      long nanoTime3 = System.nanoTime();
      ifAbsent.put(time3, this.bakeMsdf(fontAtlas, count7, msdfGlyph, value2, count8 / 4.0F));
      this.nanoTime2 = this.nanoTime2 - (System.nanoTime() - nanoTime3);
      return true;
   }

   boolean hasBudget() {
      return this.nanoTime2 > 0L;
   }

   private static float glyphScale(
      SmallTextAtlasBaker.SmallTextAtlasBakerEntry3 smallTextAtlasBakerEntry3,
      FontAtlas fontAtlas,
      MsdfGlyph msdfGlyph,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8
   ) {
      float planeRight2 = msdfGlyph.planeRight() - msdfGlyph.planeLeft();
      float planeTop2 = msdfGlyph.planeTop() - msdfGlyph.planeBottom();
      float planeLeft2 = value2 + (value6 - msdfGlyph.planeLeft()) / planeRight2 * (value3 - value2);
      float planeTop3 = value4 + (msdfGlyph.planeTop() - value7) / planeTop2 * (value5 - value4);
      boolean planeLeft3 = value6 < msdfGlyph.planeLeft() + value8
         || value6 > msdfGlyph.planeRight() - value8
         || value7 < msdfGlyph.planeBottom() + value8
         || value7 > msdfGlyph.planeTop() - value8;
      planeLeft2 = max5(planeLeft2, value2 + 0.5F, value3 - 0.5F);
      planeTop3 = max5(planeTop3, value4 + 0.5F, value5 - 0.5F);
      float value9 = smallTextAtlasBakerEntry3.sampleAt(planeLeft2, planeTop3);
      float value10 = (value9 - 0.5F) * fontAtlas.getValue();
      return planeLeft3 ? Math.min(value10, -0.01F) : value10;
   }

   boolean isBaked(int count7, float value2, int count8) {
      long time3 = (long)count7 << 16 | (long)Math.round(value2 * 4.0F) << 2 | count8;
      if (this.smallTextAtlasBakerEntry2ByKey2.containsKey(time3)) {
         return true;
      }

      if (this.nanoTime2 <= 0L) {
         return false;
      }

      long nanoTime3 = System.nanoTime();
      this.smallTextAtlasBakerEntry2ByKey2.put(time3, this.bakeGlyph(font3, count7, value2, count8 / 4.0F));
      this.nanoTime2 = this.nanoTime2 - (System.nanoTime() - nanoTime3);
      return true;
   }

   private static float max5(float value2, float value3, float value4) {
      return Math.max(value3, Math.min(value4, value2));
   }

   private SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 bakeFromMsdf(FontAtlas fontAtlas, MsdfGlyph msdfGlyph, float value2, float value3) {
      SmallTextAtlasBaker.SmallTextAtlasBakerEntry3 smallTextAtlasBakerEntry3 = this.getAtlasInfo(fontAtlas);
      if (smallTextAtlasBakerEntry3 == null) {
         return smallTextAtlasBakerEntry2;
      }

      float planeRight2 = msdfGlyph.planeRight() - msdfGlyph.planeLeft();
      float planeTop2 = msdfGlyph.planeTop() - msdfGlyph.planeBottom();
      if (!(planeRight2 <= 0.0F) && !(planeTop2 <= 0.0F)) {
         float u02 = msdfGlyph.u0() * smallTextAtlasBakerEntry3.count5;
         float u12 = msdfGlyph.u1() * smallTextAtlasBakerEntry3.count5;
         float v02 = msdfGlyph.v0() * smallTextAtlasBakerEntry3.count6;
         float v12 = msdfGlyph.v1() * smallTextAtlasBakerEntry3.count6;
         float value4 = (u12 - u02) / planeRight2;
         if (value4 <= 0.0F) {
            return smallTextAtlasBakerEntry2;
         }

         float value5 = value2 * GuiScale.baseScale();
         int count7 = Math.round(msdfGlyph.planeLeft() * value5 + value3) - 2;
         int count8 = Math.round(msdfGlyph.planeTop() * value5) + 2;
         int count9 = (int)Math.ceil(planeRight2 * value5) + 4 + 2;
         int count10 = (int)Math.ceil(planeTop2 * value5) + 4 + 1;
         if (count9 <= 1024 && count10 <= 1024) {
            float value6 = value5 / value4;
            float value7 = 1.0F / value4;
            int[] intArray = new int[count9 * count10];

            for (int index = 0; index < count10; index++) {
               for (int index2 = 0; index2 < count9; index2++) {
                  float value9 = 0.0F;

                  for (int index3 = 0; index3 < 4; index3++) {
                     for (int index4 = 0; index4 < 4; index4++) {
                        float value10 = (index4 + 0.5F) / 4.0F - 0.5F;
                        float value11 = (index3 + 0.5F) / 4.0F - 0.5F;
                        float value12 = (count7 + index2 + 0.5F + value10 - value3) / value5;
                        float value13 = (count8 - index - 0.5F - value11) / value5;
                        float value14 = glyphScale(
                           smallTextAtlasBakerEntry3,
                           fontAtlas,
                           msdfGlyph,
                           u02,
                           u12,
                           v02,
                           v12,
                           value12,
                           value13,
                           value7
                        );
                        float value15 = value14 * value6;
                        value9 += max6(value15 * 4.0F + 0.5F);
                     }
                  }

                  intArray[index * count9 + index2] = gammaCorrect(value9 / 16.0F * 255.0F);
               }
            }

            SmallTextAtlasBaker.SmallTextAtlasBakerEntry4 smallTextAtlasBakerEntry4 = this.allocate(count9, count10);
            if (smallTextAtlasBakerEntry4 == null) {
               return smallTextAtlasBakerEntry2;
            }

            smallTextAtlasBakerEntry4.page.blitPixels(intArray, count9, count10, smallTextAtlasBakerEntry4.x, smallTextAtlasBakerEntry4.y);
            float value8 = 9.765625E-4F;
            return new SmallTextAtlasBaker.SmallTextAtlasBakerEntry2(
               smallTextAtlasBakerEntry4.page,
               smallTextAtlasBakerEntry4.x * value8,
               smallTextAtlasBakerEntry4.y * value8,
               (smallTextAtlasBakerEntry4.x + count9) * value8,
               (smallTextAtlasBakerEntry4.y + count10) * value8,
               count7,
               count8,
               count9,
               count10
            );
         } else {
            return smallTextAtlasBakerEntry2;
         }
      } else {
         return smallTextAtlasBakerEntry2;
      }
   }

   @Override
   public void close() {
      this.reset();
   }

   private static Font loadFont(FontAtlas fontAtlas) {
      String text = fontPath(fontAtlas);
      if (text == null) {
         return null;
      }

      try (InputStream resourceAsStream = SmallTextAtlasBaker.class.getResourceAsStream(text)) {
         if (resourceAsStream == null) {
            OverlayCore.logger().warn("[MSDF] Inter OTF not found for small-text bake: {}", text);
            return null;
         } else {
            return Font.createFont(0, resourceAsStream).deriveFont(0, 1.0F);
         }
      } catch (Exception exception) {
         OverlayCore.logger().warn("[MSDF] Failed to load Inter OTF {}", text, exception);
         return null;
      }
   }

   private void loadAsync(FontAtlas fontAtlas) {
      if (this.fontAtlasList.add(fontAtlas)) {
         executorService.submit(
            () -> {
               try {
                  font3.canDisplay('A');
                  if (MinecraftClient.getInstance() == null) {
                     this.fontAtlasList.remove(fontAtlas);
                     return;
                  }

                  Optional<Font> ofNullable2 = Optional.ofNullable(loadFont(fontAtlas));
                  this.smallTextAtlasBakerEntry3ByKey
                     .put(fontAtlas, ofNullable2.isPresent() ? Optional.empty() : Optional.ofNullable(SmallTextAtlasBaker.SmallTextAtlasBakerEntry3.loadAtlasInfo(fontAtlas)));
                  this.fontByKey.put(fontAtlas, ofNullable2);
               } catch (Throwable throwable) {
                  this.smallTextAtlasBakerEntry3ByKey.putIfAbsent(fontAtlas, Optional.empty());
                  this.fontByKey.putIfAbsent(fontAtlas, Optional.empty());
               }
            }
         );
      }
   }

   private static String fontPath(FontAtlas fontAtlas) {
      String path = fontAtlas.getIdentifier2().getPath();
      String substring2 = path.substring(path.lastIndexOf(47) + 1);
      if (substring2.endsWith(".png")) {
         substring2 = substring2.substring(0, substring2.length() - 4);
      }

      String text = "/assets/apple/fonts/inter/";

      return switch (substring2.toLowerCase(Locale.ROOT)) {
         case "thin" -> text + "Inter-Thin.otf";
         case "mini" -> text + "Inter-Light.otf";
         case "semi" -> text + "Inter-Medium.otf";
         case "semi_bold" -> text + "Inter-SemiBold.otf";
         case "bold" -> text + "Inter-Bold.otf";
         default -> null;
      };
   }

   private SmallTextAtlasBaker.SmallTextAtlasBakerEntry currentPage() {
      SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry = null;

      for (SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry4 : this.smallTextAtlasBakerEntrys) {
         if (smallTextAtlasBakerEntry4.time2 != this.time && (smallTextAtlasBakerEntry == null || smallTextAtlasBakerEntry4.time2 < smallTextAtlasBakerEntry.time2)) {
            smallTextAtlasBakerEntry = smallTextAtlasBakerEntry4;
         }
      }

      if (smallTextAtlasBakerEntry == null) {
         return null;
      }

      SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry3 = smallTextAtlasBakerEntry;

      for (Map<Long, SmallTextAtlasBaker.SmallTextAtlasBakerEntry2> nested0496 : this.smallTextAtlasBakerEntry2ByKey.values()) {
         nested0496.values().removeIf(value2 -> value2.page() == smallTextAtlasBakerEntry3);
      }

      this.smallTextAtlasBakerEntry2ByKey2.values().removeIf(value2 -> value2.page() == smallTextAtlasBakerEntry3);
      smallTextAtlasBakerEntry3.clearPage();
      return smallTextAtlasBakerEntry3;
   }

   static float getComputeIfAbsent(int count7) {
      return floatByKey.computeIfAbsent(
         count7,
         it -> font3.createGlyphVector(fontRenderContext, new String(Character.toChars(it))).getGlyphMetrics(0).getAdvance() / 32.0F
      );
   }

   private static float max6(float value2) {
      return Math.max(0.0F, Math.min(1.0F, value2));
   }

   private Font getFont(FontAtlas fontAtlas) {
      Optional<Font> optional = this.fontByKey.get(fontAtlas);
      return optional == null ? null : optional.orElse(null);
   }

   void flushIfDirty() {
      if (this.flag) {
         this.flag = false;
         this.releasePages();
      }
   }

   static float max7(float value2) {
      return Math.max(0.5F, Math.round(value2 * 4.0F) / 4.0F);
   }

   SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 getOrBake(FontAtlas fontAtlas, int count7, MsdfGlyph msdfGlyph, float value2, int count8) {
      Map<Long, SmallTextAtlasBaker.SmallTextAtlasBakerEntry2> ifAbsent = this.smallTextAtlasBakerEntry2ByKey.computeIfAbsent(fontAtlas, fontAtlas2 -> new HashMap<>());
      long time3 = (long)count7 << 16 | (long)Math.round(value2 * 4.0F) << 2 | count8;
      SmallTextAtlasBaker.SmallTextAtlasBakerEntry2 smallTextAtlasBakerEntry22 = ifAbsent.get(time3);
      if (smallTextAtlasBakerEntry22 == null) {
         long nanoTime3 = System.nanoTime();
         smallTextAtlasBakerEntry22 = this.bakeMsdf(fontAtlas, count7, msdfGlyph, value2, count8 / 4.0F);
         this.nanoTime2 = this.nanoTime2 - (System.nanoTime() - nanoTime3);
         ifAbsent.put(time3, smallTextAtlasBakerEntry22);
      }

      if (smallTextAtlasBakerEntry22.page() != null) {
         smallTextAtlasBakerEntry22.page().time2 = this.time;
      }

      return smallTextAtlasBakerEntry22;
   }

   private SmallTextAtlasBaker.SmallTextAtlasBakerEntry4 allocate(int count7, int count8) {
      for (SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry3 : this.smallTextAtlasBakerEntrys) {
         SmallTextAtlasBaker.SmallTextAtlasBakerEntry4 smallTextAtlasBakerEntry4 = smallTextAtlasBakerEntry3.allocateIn(count7, count8);
         if (smallTextAtlasBakerEntry4 != null) {
            return smallTextAtlasBakerEntry4;
         }
      }

      if (this.smallTextAtlasBakerEntrys.size() >= 16) {
         SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry = this.currentPage();
         if (smallTextAtlasBakerEntry == null) {
            this.flag = true;
            OverlayCore.logger().warn("[MSDF] Small-text atlas overflow ({} pages), reset scheduled", this.smallTextAtlasBakerEntrys.size() + 1);
            return null;
         } else {
            return smallTextAtlasBakerEntry.allocateIn(count7, count8);
         }
      } else {
         SmallTextAtlasBaker.SmallTextAtlasBakerEntry smallTextAtlasBakerEntry = new SmallTextAtlasBaker.SmallTextAtlasBakerEntry();
         this.smallTextAtlasBakerEntrys.add(smallTextAtlasBakerEntry);
         return smallTextAtlasBakerEntry.allocateIn(count7, count8);
      }
   }

   boolean isReady(FontAtlas fontAtlas) {
      Optional<Font> optional = this.fontByKey.get(fontAtlas);
      Optional<SmallTextAtlasBaker.SmallTextAtlasBakerEntry3> nested0497 = this.smallTextAtlasBakerEntry3ByKey.get(fontAtlas);
      if (optional != null && nested0497 != null) {
         return optional.isPresent() || nested0497.isPresent();
      }

      this.loadAsync(fontAtlas);
      return false;
   }

   static final class SmallTextAtlasBakerEntry implements AutoCloseable {
      private static int count2;
      private final NativeImage nativeImage;
      private final NativeImageBackedTexture nativeImageBackedTexture;
      private final TextureSetup textureSetup;
      private int count3 = 1;
      private int count4 = 1;
      private int max2;
      private long time2;
      private int min2 = Integer.MAX_VALUE;
      private int min3 = Integer.MAX_VALUE;
      private int max3 = Integer.MIN_VALUE;
      private int max4 = Integer.MIN_VALUE;

      @Override
      public void close() {
         this.nativeImageBackedTexture.close();
      }

      private void blitPixels(int[] intArray, int count7, int count8, int count9, int count10) {
         for (int index = 0; index < count8; index++) {
            for (int index2 = 0; index2 < count7; index2++) {
               int count11 = intArray[index * count7 + index2];
               this.nativeImage.setColor(count9 + index2, count10 + index, count11 << 24 | 16777215);
            }
         }

         this.min2 = Math.min(this.min2, count9);
         this.min3 = Math.min(this.min3, count10);
         this.max3 = Math.max(this.max3, count9 + count7);
         this.max4 = Math.max(this.max4, count10 + count8);
      }

      private SmallTextAtlasBaker.SmallTextAtlasBakerEntry4 allocateIn(int count7, int count8) {
         int count9 = count7 + 1;
         int count10 = count8 + 1;
         if (this.count3 + count9 > 1024) {
            this.count3 = 1;
            this.count4 = this.count4 + this.max2;
            this.max2 = 0;
         }

         if (this.count4 + count10 <= 1024 && count9 <= 1024) {
            int count32 = this.count3;
            int count42 = this.count4;
            this.count3 += count9;
            this.max2 = Math.max(this.max2, count10);
            return new SmallTextAtlasBaker.SmallTextAtlasBakerEntry4(this, count32, count42);
         } else {
            return null;
         }
      }

      private void clearPage() {
         this.nativeImage.fillRect(0, 0, 1024, 1024, 0);
         this.count3 = 1;
         this.count4 = 1;
         this.max2 = 0;
         this.min2 = 0;
         this.min3 = 0;
         this.max3 = 1024;
         this.max4 = 1024;
      }

      SmallTextAtlasBakerEntry() {
         this.nativeImage = new NativeImage(1024, 1024, true);
         this.nativeImageBackedTexture = new NativeImageBackedTexture(() -> "apple_msdf_small_atlas_" + count2++, this.nativeImage);
         this.textureSetup = TextureSetup.of(this.nativeImageBackedTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
      }

      private void uploadDirty() {
         if (this.max3 > this.min2 && this.max4 > this.min3) {
            if (this.nativeImageBackedTexture.getGlTexture() != null) {
               int count7 = Math.max(0, this.min2);
               int count8 = Math.max(0, this.min3);
               int count9 = Math.min(1024, this.max3) - count7;
               int count10 = Math.min(1024, this.max4) - count8;
               if (count9 > 0 && count10 > 0) {
                  RenderSystem.getDevice()
                     .createCommandEncoder()
                     .writeToTexture(
                        this.nativeImageBackedTexture.getGlTexture(), this.nativeImage, 0, 0, count7, count8, count9, count10, count7, count8
                     );
               }

               this.min2 = Integer.MAX_VALUE;
               this.min3 = Integer.MAX_VALUE;
               this.max3 = Integer.MIN_VALUE;
               this.max4 = Integer.MIN_VALUE;
            }
         }
      }

      TextureSetup getTextureSetup() {
         return this.textureSetup;
      }
   }

   record SmallTextAtlasBakerEntry2(
      SmallTextAtlasBaker.SmallTextAtlasBakerEntry page,
      float u0,
      float v0,
      float u1,
      float v1,
      int offsetX,
      int offsetY,
      int width,
      int height
   ) {
      boolean drawable() {
         return this.page != null && this.width > 0 && this.height > 0;
      }
   }

   private static final class SmallTextAtlasBakerEntry3 {
      final int count5;
      final int count6;
      private final int[] ints;

      private float sample(int count7, int count8, int count9) {
         count7 = Math.max(0, Math.min(this.count5 - 1, count7));
         count8 = Math.max(0, Math.min(this.count6 - 1, count8));
         return (this.ints[count8 * this.count5 + count7] >>> count9 & 0xFF) / 255.0F;
      }

      static SmallTextAtlasBaker.SmallTextAtlasBakerEntry3 loadAtlasInfo(FontAtlas fontAtlas) {
         MinecraftClient minecraftClient = MinecraftClient.getInstance();
         if (minecraftClient == null) {
            return null;
         }

         Optional<Resource> resourceManager = minecraftClient.getResourceManager().getResource(fontAtlas.getIdentifier2());
         if (resourceManager.isEmpty()) {
            OverlayCore.logger().warn("[MSDF] Atlas PNG not readable for small-text bake: {}", fontAtlas.getIdentifier2());
            return null;
         }

         try (InputStream inputStream = resourceManager.get().getInputStream()) {
            BufferedImage bufferedImage = ImageIO.read(inputStream);
            if (bufferedImage == null) {
               return null;
            }

            int currentWidth = bufferedImage.getWidth();
            int currentHeight = bufferedImage.getHeight();
            return new SmallTextAtlasBaker.SmallTextAtlasBakerEntry3(currentWidth, currentHeight, bufferedImage.getRGB(0, 0, currentWidth, currentHeight, null, 0, currentWidth));
         } catch (Exception exception) {
            OverlayCore.logger().warn("[MSDF] Failed to load atlas PNG for small-text bake: {}", fontAtlas.getIdentifier2(), exception);
            return null;
         }
      }

      private float sampleBilinear(int count7, int count8, float value2, float value3, int count9) {
         float value4 = this.sample(count7, count8, count9);
         float value5 = this.sample(count7 + 1, count8, count9);
         float value6 = this.sample(count7, count8 + 1, count9);
         float value7 = this.sample(count7 + 1, count8 + 1, count9);
         float value8 = value4 + (value5 - value4) * value2;
         float value9 = value6 + (value7 - value6) * value2;
         return value8 + (value9 - value8) * value3;
      }

      float sampleAt(float value2, float value3) {
         value2 -= 0.5F;
         value3 -= 0.5F;
         int count7 = (int)Math.floor(value2);
         int count8 = (int)Math.floor(value3);
         float value4 = value2 - count7;
         float value5 = value3 - count8;
         float value6 = this.sampleBilinear(count7, count8, value4, value5, 16);
         float value7 = this.sampleBilinear(count7, count8, value4, value5, 8);
         float value8 = this.sampleBilinear(count7, count8, value4, value5, 0);
         return Math.max(Math.min(value6, value7), Math.min(Math.max(value6, value7), value8));
      }

      private SmallTextAtlasBakerEntry3(int count7, int count8, int[] intArray) {
         this.count5 = count7;
         this.count6 = count8;
         this.ints = intArray;
      }
   }

   private record SmallTextAtlasBakerEntry4(SmallTextAtlasBaker.SmallTextAtlasBakerEntry page, int x, int y) {
   }
}
