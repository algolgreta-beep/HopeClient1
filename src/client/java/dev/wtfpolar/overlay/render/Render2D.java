package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.util.FormattedText;
import dev.wtfpolar.overlay.module.misc.NameProtectModule;
import dev.wtfpolar.overlay.render.RasterTextDrawData;
import dev.wtfpolar.overlay.render.Outline360DrawData;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.GuiLayerSerialAccess;
import dev.wtfpolar.overlay.render.ArcColorSpan;
import dev.wtfpolar.overlay.render.WarpTextDrawData;
import dev.wtfpolar.overlay.render.BlobDrawData;
import dev.wtfpolar.overlay.render.RippleDrawData;
import dev.wtfpolar.overlay.render.LineDrawData;
import dev.wtfpolar.overlay.render.PickerDrawData;
import dev.wtfpolar.overlay.render.CircleDrawData;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.ImageDrawData;
import dev.wtfpolar.overlay.render.CornerBracketDrawData;
import dev.wtfpolar.overlay.render.SoftGlowDrawData;
import dev.wtfpolar.overlay.render.ArcDividerDrawData;
import dev.wtfpolar.overlay.render.MenuGridDrawData;
import dev.wtfpolar.overlay.render.HalfIconDrawData;
import dev.wtfpolar.overlay.render.DitherDrawData;
import dev.wtfpolar.overlay.render.GlassDrawData;
import dev.wtfpolar.overlay.render.ShapeDrawData;
import dev.wtfpolar.overlay.render.BlurDrawBuilder;
import dev.wtfpolar.overlay.render.RectDrawData;
import dev.wtfpolar.overlay.render.GlassOutlineDrawData;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.BlurDrawData;
import dev.wtfpolar.overlay.render.MsdfTextDrawData;
import dev.wtfpolar.overlay.render.GlowCompositeDrawData;
import dev.wtfpolar.overlay.render.ShimmerDrawData;
import dev.wtfpolar.overlay.render.OutlineDrawData;
import dev.wtfpolar.overlay.render.RoundedClipStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraft.util.Identifier;

public final class Render2D {
   private static boolean flag;
   private static boolean flag2;
   private static String returnValue = "∅∆∏∑√∞∫≈≠₡₣₤₦₩₫₭₮₱₲₴₵₸₹₺₼₽ƏƒƠƷǅǎǓǤǯǺȞȫȷʒѢѫѲҊҝҠӿḈḝṚẅẎẓẞΔΩμπ№™℮‰†‡ĐđĦħĿŀŁłŊŋŒœŦŧĲĳĸſǆǇǈǉǊǋǌǪǫǮǻǼǽǾǿȀȁȂȃȄȅȆȇȈȉȊȋȌȍȎȏȐȑȒȓȘșȚțȟȪȬȭȰȱȲȳəʹʻʾˆˇ˘˙˚˛˜˝ЀЂЃЄЅІЇЈЉЊЋЌЍЎЏѣѳѴѵҋҌҍҎҏҐґҒғҔҕҖҗҘҙҚқҜҡҢңҤҥҦҧҨҩҪҫҬҭҮүҰұҲҳҴҵҶҷҸҹҺһҼҽҾҿӀӁӂӃӄӆӇӈӉӊӋӌӍӎӏӔӕӘәӚӛӜӝӞӟӠӡӢӣӤӥӦӧӨөӪӫӬӭӮӯӰӱӲӳӴӵӶӷӸӹӺӻӼӽӾԯḉḌḍḎḏḔḕḖḗḜḠḡḤḥḪḫḮḯḶḷḺḻṂṃṄṅṆṇṈṉṌṍṎṏṐṑṒṓṛṞṟṠṡṢṣṤṥṦṧṨṩṬṭṮṯṸṹṺṻẀẁẂẃẄẏẒẗẠạẢảẤấẦầẨẩẪẫẬậẮắẰằẲẳẴẵẶặẸẹẺẻẼẽẾếỀềỂểỄễỆệỈỉỊịỌọỎỏỐốỒồỔổỖỗỘộỚớỜờỞởỠỡỢợỤụỦủỨứỪừỬửỮữỰựỲỳỴỵỶỷỸỹ⁰⁴⁵⁶⁷⁸⁹₀₁₂₃₄₅₆₇₈₉€₧ℓ′″⁄⁒•…アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲン天地火水木金土日月山川風雨雷電光闇魔剣龍神鬼王力心目手口人大小中上下左右前後東西南北春夏秋冬星空海島城門道車馬鳥魚虎狼熊蛇竜獣霊魂死生愛憎戦争平和";
   private static final HashMap<String, String> stringByKey = new HashMap<>();
   private static final ArrayDeque<Float> floats = new ArrayDeque<>();
   private static float empty = 1.0F;

   public static void drawMsdf(String text2, String text3, float value, float value2, float value3, int count) {
      markDirty();
      if (text3 != null && text3.indexOf(167) >= 0) {
         StringBuilder stringBuilder = new StringBuilder();

         for (FormattedText.FormattedTextEntry formattedTextEntry : FormattedText.parse(text3, count)) {
            String text4 = formattedTextEntry.text().indexOf(167) >= 0 ? FormattedText.stripCodes(formattedTextEntry.text()) : formattedTextEntry.text();
            if (!text4.isEmpty()) {
               if (formattedTextEntry.obfuscated()) {
                  drawTextPerGlyph(
                     text2,
                     text4,
                     value + measureText(text2, stringBuilder.toString(), value3),
                     value2,
                     value3,
                     formattedTextEntry.color() & 16777215 | count & 0xFF000000
                  );
               } else {
                  drawProtectedText(
                     text2,
                     text4,
                     value + measureText(text2, stringBuilder.toString(), value3),
                     value2,
                     value3,
                     formattedTextEntry.color() & 16777215 | count & 0xFF000000
                  );
               }

               stringBuilder.append(text4);
            }
         }
      } else {
         drawProtectedText(text2, text3, value, value2, value3, count);
      }
   }

   private static WarpTextRenderer getWarpText() {
      return WarpTextRenderer.getInstance2();
   }

   private static RectHalfIconRenderer getRectHalfIconRenderer() {
      return RectHalfIconRenderer.getInstance();
   }

   public static void drawTextShadowedRaw(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6
   ) {
      markDirty();
      text3 = NameProtectModule.getNameProtect().protect(text3);
      String text4 = normalizeFontName(text2);
      if (text4 != null) {
         getMsdfText()
            .submit(
               new MsdfTextDrawData(
                  text4, text3, value, value2, value3, applyAlpha2(count), value4, value5, value6
               )
            );
      } else {
         getTextAtlasRenderer()
            .submit(
               new RasterTextDrawData(
                  text2,
                  text3,
                  value,
                  value2,
                  value3,
                  count,
                  count,
                  count,
                  count,
                  value4,
                  value5,
                  value6,
                  false,
                  false,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  true
               )
            );
      }
   }

   public static void drawOutline360(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count,
      List<ArcColorSpan> list
   ) {
      markDirty();
      count = applyAlpha(count);
      list = fadeArcSpans(list);
      getOutline360Renderer()
         .submit(
            new Outline360DrawData(
               value, value2, value3, value4, value5, value6, value7, value8, value9, count, list
            )
         );
   }

   private static ImageRenderer getImages() {
      return ImageRenderer.getInstance2();
   }

   public static void drawSoftGlow(
      float value, float value2, float value3, float value4, float value5, int count, float value6, float value7
   ) {
      drawSoftGlowData(new SoftGlowDrawData(value, value2, value3, value4, value5, count, value6).withIntensity(value7));
   }

   private static void drawProtectedText(String text2, String text3, float value, float value2, float value3, int count) {
      if (text3 != null && !NameProtectModule.getNameProtect().protect(text3).equals(text3)) {
         String text4 = NameProtectModule.getNameProtect().protect(text3);
         String text5 = NameProtectModule.getNameProtect().numericTextSetting.getText();
         float value4 = value;
         int count2 = 0;

         while (count2 < text4.length()) {
            int indexOf2 = text4.indexOf(text5, count2);
            if (indexOf2 < 0) {
               submitMsdfText(text2, text4.substring(count2), value4, value2, value3, count);
               return;
            }

            if (indexOf2 > count2) {
               submitMsdfText(text2, text4.substring(count2, indexOf2), value4, value2, value3, count);
               value4 += measureText(text2, text4.substring(count2, indexOf2), value3);
            }

            for (int index = 0; index < text5.length(); index++) {
               submitMsdfText(
                  text2,
                  String.valueOf(text5.charAt(index)),
                  value4,
                  value2,
                  value3,
                  NameProtectModule.getNameProtect().tintColor(index, count)
               );
               value4 += measureText(text2, String.valueOf(text5.charAt(index)), value3);
            }

            count2 = indexOf2 + text5.length();
         }
      } else {
         submitMsdfText(text2, text3, value, value2, value3, count);
      }
   }

   public static void drawImage(String text2, float value, float value2, float value3, float value4, int... intArray) {
      int[] intArray2 = new int[intArray.length];

      for (int index = 0; index < intArray.length; index++) {
         intArray2[index] = applyAlpha(intArray[index]);
      }

      getImages().submit(new ImageDrawData(text2, value, value2, value3, value4).withColors(intArray2));
   }

   private static GlowCompositeRenderer getGlowComposite() {
      return GlowCompositeRenderer.getInstance2();
   }

   public static void setBlurQuality(int count) {
      BatchedBlurRenderer.setQuality(count);
   }

   public static void popAlpha() {
      empty = floats.isEmpty() ? 1.0F : floats.pop();
   }

   private static TextAtlasRenderer getTextAtlasRenderer() {
      return TextAtlasRenderer.getInstance();
   }

   public static void onResourceReload() {
      ImageRenderer.getInstance2().clearCache();
      MsdfTextRenderer.getInstance2().clearCache2();
      EffectIconRenderer.getInstance2().clearCache();
      FontRegistry.clearCache();
      OverlayCore.logger().info("[Render2D] textures reloaded");
   }

   private static CornerBracketRenderer getCornerBracketRenderer() {
      return CornerBracketRenderer.getInstance();
   }

   public static void drawTextClippedRaw(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      int count3,
      int count4,
      float value4,
      float value5,
      float value6
   ) {
      markDirty();
      text3 = NameProtectModule.getNameProtect().protect(text3);
      String text4 = normalizeFontName(text2);
      if (text4 != null) {
         getMsdfText()
            .submit(
               new MsdfTextDrawData(
                  text4,
                  text3,
                  value,
                  value2,
                  value3,
                  applyAlpha2(count),
                  applyAlpha2(count2),
                  applyAlpha2(count3),
                  applyAlpha2(count4),
                  value4,
                  value5,
                  value6
               )
            );
      } else {
         getTextAtlasRenderer()
            .submit(
               new RasterTextDrawData(
                  text2,
                  text3,
                  value,
                  value2,
                  value3,
                  count,
                  count2,
                  count3,
                  count4,
                  value4,
                  value5,
                  value6,
                  false,
                  false,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  true
               )
            );
      }
   }

   public static float[] textBounds(String text2, String text3, float value) {
      return getMsdfText().bounds(text2, text3, value);
   }

   private static OutlineDefaultRenderer getOutlineDefaultRenderer() {
      return OutlineDefaultRenderer.getInstance();
   }

   public static void drawRippleDefault(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      int count2
   ) {
      drawRipple(value, value2, value3, value4, value5, 0.5F, value6, value7, value8, 25.0F, count, count2);
   }

   private Render2D() {
   }

   public static void drawImage2(
      String text2,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count
   ) {
      getImages()
         .submit(
            new ImageDrawData(text2, value, value2, value3, value4, applyAlpha(count))
               .withRotation(value5, value6, value7)
         );
   }

   public static void drawLineSegment(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      float value6,
      float value7,
      int count2
   ) {
      float value8 = value3 - value;
      float value9 = value4 - value2;
      float value10 = (float)Math.sqrt(value8 * value8 + value9 * value9);
      if (!(value10 < 0.01F) && count >>> 24 != 0 && !(value5 <= 0.0F)) {
         float value11 = value8 / value10;
         float value12 = value9 / value10;
         float value13 = Math.max(0.5F, value6 + value7);
         int count3 = (int)Math.ceil(value10 / value13);
         if (count2 > 0 && count3 > count2) {
            count3 = count2;
         }

         for (int index = 0; index < count3; index++) {
            float value14 = index * value13;
            float value15 = Math.min(value14 + value6, value10);
            if (!(value15 <= value14)) {
               drawLine(
                  value + value11 * value14,
                  value2 + value12 * value14,
                  value + value11 * value15,
                  value2 + value12 * value15,
                  value5,
                  count
               );
            }
         }
      }
   }

   public static void drawMsdfText(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6,
      float value7
   ) {
      markDirty();
      getMsdfText()
         .submitClipped(
            new MsdfTextDrawData(text2, text3, value, value2, value3, count),
            value4,
            value5,
            value6,
            value7
         );
   }

   public static void popScissor(DrawContext drawContext) {
      ScissorStack.popField13694();
      if (drawContext != null) {
         drawContext.disableScissor();
      }
   }

   public static void drawSoftGlow2(
      float value, float value2, float value3, float value4, float value5, int count, float value6
   ) {
      drawSoftGlowData(new SoftGlowDrawData(value, value2, value3, value4, value5, count, value6));
   }

   private static DitherRenderer getDitherRenderer() {
      return DitherRenderer.getInstance();
   }

   public static void drawCircle(float value, float value2, float value3, float value4, int count) {
      markDirty();
      getCircleRenderer().submit(new CircleDrawData(value, value2, value3, applyAlpha(count)).withThickness(value4));
   }

   public static void drawBlur(float value, float value2, float value3, float value4, float value5, int count) {
      markDirty();
      getBlur()
         .submitBlurBatch(new BlurDrawData(value, value2, value3, value4, value5, 1.0F, 36.0F).withColor(applyAlpha(count)));
   }

   public static void drawGlass(
      float value,
      float value2,
      float value3,
      float value4,
      float[] floatArray,
      int count,
      float value5,
      float value6,
      int count2,
      float value7,
      boolean flag3,
      float value8,
      float value9,
      float value10,
      float value11
   ) {
      markDirty();
      getGlassRenderer()
         .submit(
            new GlassDrawData(
               value,
               value2,
               value3,
               value4,
               floatArray,
               count,
               value5,
               value6,
               count2,
               value7,
               flag3,
               value8,
               value9,
               value10,
               value11
            )
         );
   }

   public static void drawHalfIcon(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      int count2,
      String text2,
      String text3,
      float value9,
      float value10,
      float value11,
      float value12,
      float value13,
      float value14,
      float value15,
      float value16,
      long time
   ) {
      drawHalfIcon2(
         new HalfIconDrawData(
            value,
            value2,
            value3,
            value4,
            value5,
            value6,
            value7,
            value8,
            count,
            count,
            count,
            count,
            0.0F,
            text2,
            text3,
            value9,
            count2,
            value10,
            value11,
            value12,
            value13,
            value14,
            value15,
            value16,
            time
         )
      );
   }

   public static void drawGlowComposite(GlowCompositeDrawData glowCompositeDrawData) {
      if (glowCompositeDrawData != null) {
         getGlowComposite().submit(glowCompositeDrawData);
      }
   }

   public static void drawTextGradientRaw(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      markDirty();
      text3 = NameProtectModule.getNameProtect().protect(text3);
      String text4 = normalizeFontName(text2);
      if (text4 != null) {
         getMsdfText()
            .submit(
               new MsdfTextDrawData(
                  text4,
                  text3,
                  value,
                  value2,
                  value3,
                  applyAlpha2(count),
                  applyAlpha2(count2),
                  applyAlpha2(count3),
                  applyAlpha2(count4)
               )
            );
      } else {
         getTextAtlasRenderer()
            .submit(
               new RasterTextDrawData(text2, text3, value, value2, value3, count, count2, count3, count4)
            );
      }
   }

   private static SoftGlowRenderer getSoftGlowRenderer() {
      return SoftGlowRenderer.getInstance();
   }

   public static void drawOutline(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count
   ) {
      markDirty();
      getOutlineDefaultRenderer()
         .submit(
            new OutlineDrawData(
               value, value2, value3, value4, value5, value6, value7, value8, value9, applyAlpha(count)
            )
         );
   }

   public static void drawShapeData(ShapeDrawData shapeDrawData) {
      markDirty();
      getShapeRenderer().submit(shapeDrawData);
   }

   public static void drawImage3(
      String text2,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count
   ) {
      getImages()
         .submit(
            new ImageDrawData(text2, value, value2, value3, value4, applyAlpha(count))
               .withRotation(value5, value6, value7)
               .withGlow()
         );
   }

   public static void drawMsdfText2(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7
   ) {
      markDirty();
      getMsdfText()
         .submitClipped(
            new MsdfTextDrawData(text2, text3, value, value2, value3, -1), value4, value5, value6, value7
         );
   }

   public static void drawGlassOutlineData(GlassOutlineDrawData glassOutlineDrawData) {
      markDirty();
      getOutlineGlassRenderer().submit(glassOutlineDrawData);
   }

   public static void drawBlurDefault(float value, float value2, float value3, float value4, float value5, float value6) {
      drawBlur5(value, value2, value3, value4, value5, value6, 1.0F, -1);
   }

   public static void drawImage4(
      String text2,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      int count
   ) {
      if (!(value3 <= 0.0F) && !(value4 <= 0.0F)) {
         getImages()
            .submit(
               new ImageDrawData(text2, value, value2, value3, value4, value5, applyAlpha(count))
                  .withSmoothness(value6)
                  .withUv(value7, value8, value9, value10)
                  .withNearest()
            );
      }
   }

   public static void pushScissor(DrawContext drawContext, float value, float value2, float value3, float value4) {
      if (drawContext == null) {
         ScissorStack.push2(value, value2, value3, value4);
      } else {
         ScissorStack.pushTransformed(GuiScale.guiMatrix(drawContext), value, value2, value3, value4);
         drawContext.enableScissor(
            GuiScale.round2(value),
            GuiScale.round2(value2),
            GuiScale.round2(value + value3),
            GuiScale.round2(value2 + value4)
         );
      }
   }

   public static void drawLine(float value, float value2, float value3, float value4, float value5, int count) {
      getLineRenderer().submit(new LineDrawData(value, value2, value3, value4, value5, count));
   }

   public static void drawGlassOutlineUniform(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count
   ) {
      drawGlassOutline(
         value,
         value2,
         value3,
         value4,
         new float[]{value7 * value5 / 2.0F, value7 * value5 / 2.0F, value7 * value5 / 2.0F, value7 * value5 / 2.0F},
         value8,
         count,
         (count >>> 24 & 0xFF) / 255.0F,
         value4 == 240.0F ? 100.0F : 50.0F,
         count | 0xFF000000,
         1.0F,
         true,
         0.0F,
         value6,
         value5,
         0.0F
      );
   }

   public static void drawEffectIcon(RegistryEntry<StatusEffect> registryEntry, float value, float value2, float value3, int count) {
      getEffectIcons().submit(new EffectIconDraw(registryEntry, value, value2, value3, applyAlpha(count)));
   }

   public static void drawCircle2(float value, float value2, float value3, float value4, int count) {
      markDirty();
      getCircleRenderer().submit(new CircleDrawData(value, value2, value3, applyAlpha(count)).withSmoothness(value4));
   }

   public static void drawEffectInstanceIcon(StatusEffectInstance statusEffectInstance, float value, float value2, float value3, int count) {
      if (statusEffectInstance != null && statusEffectInstance.shouldShowIcon()) {
         getEffectIcons().submit(new EffectIconDraw(statusEffectInstance, value, value2, value3, applyAlpha(count)));
      }
   }

   private static OutlineGlassRenderer getOutlineGlassRenderer() {
      return OutlineGlassRenderer.getInstance();
   }

   public static void drawRipple(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      int count,
      int count2
   ) {
      getRippleRenderer()
         .submit(
            new RippleDrawData(
               value,
               value2,
               value3,
               value4,
               value5,
               value5,
               value5,
               value5,
               value6,
               value7,
               value8,
               value9,
               value10,
               count,
               count2,
               false
            )
         );
   }

   public static void drawMsdfIn(
      DrawContext drawContext, String text2, String text3, float value, float value2, float value3, int count
   ) {
      begin(drawContext);
      drawMsdf(text2, text3, value, value2, value3, count);
      end();
   }

   public static void drawGlass2(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      float value9,
      float value10,
      int count2,
      float value11,
      boolean flag3,
      float value12,
      float value13,
      float value14,
      float value15
   ) {
      markDirty();
      getGlassRenderer()
         .submit(
            new GlassDrawData(
               value,
               value2,
               value3,
               value4,
               value5,
               value6,
               value7,
               value8,
               count,
               value9,
               value10,
               count2,
               value11,
               flag3,
               value12,
               value13,
               value14,
               value15
            )
         );
   }

   public static void drawHalfIcon2(HalfIconDrawData halfIconDrawData) {
      markDirty();
      if (halfIconDrawData != null && halfIconDrawData.backgroundVisible()) {
         drawRect(
            halfIconDrawData.x(),
            halfIconDrawData.y(),
            halfIconDrawData.width(),
            halfIconDrawData.height(),
            halfIconDrawData.radiusTopLeft(),
            halfIconDrawData.radiusTopRight(),
            halfIconDrawData.radiusBottomRight(),
            halfIconDrawData.radiusBottomLeft(),
            halfIconDrawData.colorTopLeft(),
            halfIconDrawData.colorTopRight(),
            halfIconDrawData.colorBottomRight(),
            halfIconDrawData.colorBottomLeft()
         );
      }

      if (halfIconDrawData != null && halfIconDrawData.iconsVisible()) {
         getRectHalfIconRenderer().submit(halfIconDrawData);
      }
   }

   public static void drawSoftGlow3(
      float value, float value2, float value3, float value4, float value5, int count, float value6, float value7
   ) {
      drawSoftGlowData(
         new SoftGlowDrawData(value, value2, value3, value4, value5, count, value6).withIntensity(value7).asRing()
      );
   }

   public static void drawOutlineData(OutlineDrawData outlineDrawData) {
      markDirty();
      getOutlineDefaultRenderer().submit(outlineDrawData);
   }

   public static void drawRectUniform(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      drawRect(
         value,
         value2,
         value3,
         value4,
         value5,
         value5,
         value5,
         value5,
         count,
         count2,
         count3,
         count4
      );
   }

   public static void bumpLayer(DrawContext drawContext) {
      if (drawContext != null) {
         ((GuiLayerSerialAccess)((DrawContextMixin)drawContext).getGuiRenderState()).bumpLayerSerial();
      }
   }

   private static ShapeRenderer getShapeRenderer() {
      return ShapeRenderer.getInstance();
   }

   public static void drawMsdfText3(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8
   ) {
      markDirty();
      getMsdfText()
         .submit(
            new MsdfTextDrawData(text2, text3, value, value2, value3, applyAlpha2(count))
               .withHorizontalFade(value4, value5, value6, value7, value8)
         );
   }

   public static void drawImage5(
      String text2,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count
   ) {
      if (!(value3 <= 0.0F) && !(value4 <= 0.0F)) {
         getImages()
            .submit(
               new ImageDrawData(text2, value, value2, value3, value4, value5, applyAlpha(count))
                  .withUv(value6, value7, value8, value9)
            );
      }
   }

   public static void drawRect(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      markDirty();
      getRectDefaultRenderer()
         .submit(
            new RectDrawData(
               value,
               value2,
               value3,
               value4,
               value5,
               value6,
               value7,
               value8,
               applyAlpha(count),
               applyAlpha(count2),
               applyAlpha(count3),
               applyAlpha(count4),
               0.5F
            )
         );
   }

   private static GlassRenderer getGlassRenderer() {
      return GlassRenderer.getInstance();
   }

   public static void drawGlassOutline(
      float value,
      float value2,
      float value3,
      float value4,
      float[] floatArray,
      float value5,
      int count,
      float value6,
      float value7,
      int count2,
      float value8,
      boolean flag3,
      float value9,
      float value10,
      float value11,
      float value12
   ) {
      markDirty();
      getOutlineGlassRenderer()
         .submit(
            new GlassOutlineDrawData(
               value,
               value2,
               value3,
               value4,
               floatArray,
               value5,
               count,
               value6,
               value7,
               count2,
               value8,
               flag3,
               value9,
               value10,
               value11,
               value12
            )
         );
   }

   public static void drawOutline360Data(Outline360DrawData outline360DrawData) {
      markDirty();
      getOutline360Renderer().submit(outline360DrawData);
   }

   public static ArcColorSpan of2(float value, float value2, int count) {
      return ArcColorSpan.of(value, value2, count);
   }

   public static void drawWarpText(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count
   ) {
      FontAtlas fontAtlas = FontRegistry.getAtlas(text2);
      if (fontAtlas != null) {
         float[] floatArray = fontAtlas.layoutGlyphs(text3, value3);

         for (int index = 0; index < floatArray.length; index += 8) {
            floatArray[index] += value4;
            floatArray[index + 1] = floatArray[index + 1] + value4;
            floatArray[index + 2] = floatArray[index + 2] + value4;
            floatArray[index + 3] = floatArray[index + 3] + value4;
         }

         getWarpText()
            .submit(
               new WarpTextDrawData(
                  value - value4,
                  value2 - value4,
                  fontAtlas.measure(text3, value3) + value4 * 2.0F,
                  fontAtlas.ascent(value3) + value4 * 2.0F,
                  floatArray,
                  value5 - value + value4,
                  value6 - value2 + value4,
                  value7,
                  value8,
                  fontAtlas.getValue(),
                  fontAtlas.getIdentifier2(),
                  applyAlpha(count)
               )
            );
      }
   }

   public static void drawBlur2(float value, float value2, float value3, float value4, float value5) {
      markDirty();
      getBlur().submitBlurBatch(new BlurDrawData(value, value2, value3, value4, value5, 1.0F, 36.0F).withColor(applyAlpha(-1)));
   }

   private static ArcDividerRenderer getArcDividerRenderer() {
      return ArcDividerRenderer.getInstance();
   }

   public static void drawMsdfText4(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6
   ) {
      markDirty();
      getMsdfText()
         .submit(
            new MsdfTextDrawData(
               text2, text3, value, value2, value3, applyAlpha2(count), value4, value5, value6
            )
         );
   }

   public static void pushAlpha(float value) {
      floats.push(empty);
      empty = empty * Math.max(0.0F, Math.min(1.0F, value));
   }

   private static void registerReloadListener() {
      if (!flag) {
         Identifier identifier = Identifier.of("apple", "render2d_msdf_cache");
         ResourceLoader.get(ResourceType.CLIENT_RESOURCES)
            .registerReloader(identifier, (SynchronousResourceReloader)resourceManager -> MsdfTextRenderer.shutdown2());
         flag = true;
      }
   }

   public static void drawOutlineUniform(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      drawOutline3(
         value,
         value2,
         value3,
         value4,
         value5,
         value5,
         value5,
         value5,
         value6,
         count,
         count2,
         count3,
         count4
      );
   }

   private static BatchedBlurRenderer getBlur() {
      return BatchedBlurRenderer.getInstance2();
   }

   public static void drawArcDivider(
      float value, float value2, float value3, float value4, float value5, float value6, float value7, int count
   ) {
      getShimmerRenderer().submit(new ArcDividerDrawData(value, value2, value3, value4, value5, value6, value7, count));
   }

   public static void drawGradientLine(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      float value6,
      float value7,
      int count2,
      float value8,
      float value9
   ) {
      float value10 = value3 - value;
      float value11 = value4 - value2;
      float value12 = (float)Math.sqrt(value10 * value10 + value11 * value11);
      if (!(value12 < 0.01F) && count >>> 24 != 0 && !(value5 <= 0.0F)) {
         float value13 = value10 / value12;
         float value14 = value11 / value12;
         float value15 = Math.max(0.5F, value6 + value7);
         int count3 = (int)Math.ceil(value12 / value15);
         if (count2 > 0 && count3 > count2) {
            count3 = count2;
         }

         for (int index = 0; index < count3; index++) {
            float value16 = index * value15;
            float value17 = Math.min(value16 + value6, value12);
            if (!(value17 <= value16)) {
               float value18 = pulse(value16 / value12, value8, value9);
               float value19 = pulse(value17 / value12, value8, value9);
               drawLine2(
                  value + value13 * value16,
                  value2 + value14 * value16,
                  value + value13 * value17,
                  value2 + value14 * value17,
                  value5,
                  count,
                  value18,
                  value19
               );
            }
         }
      }
   }

   public static void drawBlur3(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      markDirty();
      getBlur()
         .submit(
            new BlurDrawData(value, value2, value3, value4, value5, value7, value6)
               .withColors(count, count2, count3, count4)
         );
   }

   public static void begin(DrawContext drawContext) {
      if (!flag2) {
         flag2 = true;
         empty = 1.0F;
         floats.clear();
         ScissorStack.clear2();
         RoundedClipStack.clear2();
         getBlur().setDrawContext2(drawContext);
         getGlassRenderer().setDrawContext2(drawContext);
         getShapeRenderer().setDrawContext2(drawContext);
         getOutlineGlassRenderer().setDrawContext2(drawContext);
         getCircleRenderer().setDrawContext2(drawContext);
         getCornerBracketRenderer().setDrawContext2(drawContext);
         getBlobRenderer().setDrawContext2(drawContext);
         getArcDividerRenderer().setDrawContext2(drawContext);
         getPickerRenderer().setDrawContext2(drawContext);
         getRectDefaultRenderer().setDrawContext2(drawContext);
         getRectHalfIconRenderer().beginContext(drawContext);
         getOutlineDefaultRenderer().setDrawContext2(drawContext);
         getOutline360Renderer().setDrawContext2(drawContext);
         getTextAtlasRenderer().beginContext(drawContext);
         getMsdfText().beginContext(drawContext);
         getShimmerRenderer().beginContext(drawContext);
         getDitherRenderer().beginContext(drawContext);
         getMenuGridRenderer().beginContext(drawContext);
         getWarpText().setDrawContext2(drawContext);
         getImages().beginContext(drawContext);
         getLineRenderer().setDrawContext2(drawContext);
         getEffectIcons().beginContext(drawContext);
         getRippleRenderer().setDrawContext2(drawContext);
         getGlowComposite().setDrawContext2(drawContext);
         getSoftGlowRenderer().setDrawContext2(drawContext);
         ItemRenderCache.begin(drawContext);
      }
   }

   public static void shutdownAll() {
      BatchedBlurRenderer.shutdown();
      GlassRenderer.shutdown();
      ShapeRenderer.shutdown();
      OutlineGlassRenderer.shutdown();
      CircleRenderer.shutdown();
      CornerBracketRenderer.shutdown();
      BlobRenderer.shutdown();
      ArcDividerRenderer.shutdown();
      PickerRenderer.shutdown();
      RectDefaultRenderer.shutdown();
      RectHalfIconRenderer.shutdown();
      OutlineDefaultRenderer.shutdown();
      Outline360Renderer.shutdown();
      TextAtlasRenderer.shutdown();
      MsdfTextRenderer.shutdown();
      ShimmerRenderer.shutdown();
      DitherRenderer.shutdown();
      MenuGridRenderer.shutdown();
      WarpTextRenderer.shutdown();
      ImageRenderer.shutdown();
      LineRenderer.shutdown();
      EffectIconRenderer.shutdown();
      RippleRenderer.shutdown();
      GlowCompositeRenderer.shutdown();
      SoftGlowRenderer.shutdown();
      ThemePaletteBuffer.closeBuffer();
      OverlayCore.logger().info("[Render2D] Render2D closed");
   }

   public static void drawRect2(float value, float value2, float value3, float value4, float value5, int count) {
      markDirty();
      getRectDefaultRenderer().submit(new RectDrawData(value, value2, value3, value4, value5, applyAlpha(count)));
   }

   public static void drawOutline360Arcs(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count,
      ArcColorSpan... arcSpans
   ) {
      markDirty();
      drawOutline360(
         value,
         value2,
         value3,
         value4,
         value5,
         value6,
         value7,
         value8,
         value9,
         count,
         Arrays.asList(arcSpans)
      );
   }

   public static void drawImage6(
      String text2,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count
   ) {
      int count2 = applyAlpha(count);
      getImages()
         .submit(
            new ImageDrawData(
               text2,
               value,
               value2,
               value3,
               value4,
               value5,
               value6,
               value7,
               count2,
               count2,
               count2,
               count2
            )
         );
   }

   public static void drawTextPerGlyph(String text2, String text3, float value, float value2, float value3, int count) {
      String text4 = resolveFont(text2);
      getMsdfText().setFlag(true);
      float value4 = value;
      int count2 = 0;

      while (count2 < text3.length()) {
         int codePointAt2 = text3.codePointAt(count2);
         count2 += Character.charCount(codePointAt2);
         if (!Character.isWhitespace(codePointAt2)) {
            String text5 = String.valueOf(
               text4.charAt((int)(((System.currentTimeMillis() / 10L + count2 * 1337L) * -7046029254386353131L >>> 10) % text4.length()))
            );
            drawMsdf(
               text2,
               text5,
               value4
                  + (measureText(text2, new String(Character.toChars(codePointAt2)), value3) - measureText(text2, text5, value3))
                     / 2.0F,
               value2,
               value3,
               count
            );
         }

         value4 += measureText(text2, new String(Character.toChars(codePointAt2)), value3);
      }

      getMsdfText().setFlag(false);
   }

   public static void drawCircle3(float value, float value2, float value3, int count) {
      markDirty();
      getCircleRenderer().submit(new CircleDrawData(value, value2, value3, applyAlpha(count)));
   }

   public static void drawHuePicker(float value, float value2, float value3, float value4, float value5) {
      markDirty();
      getPickerRenderer().submit(PickerDrawData.hue(value, value2, value3, value4, value5 * empty));
   }

   public static void drawHalfIcon3(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      int count2,
      String text2,
      String text3,
      float value6,
      float value7,
      float value8,
      float value9
   ) {
      drawHalfIcon2(
         new HalfIconDrawData(
            value,
            value2,
            value3,
            value4,
            value5,
            count,
            text2,
            text3,
            value6,
            count2,
            value7,
            value8,
            value9
         )
      );
   }

   public static void drawSoftGlowData(SoftGlowDrawData softGlowDrawData) {
      if (softGlowDrawData != null) {
         markDirty();
         getSoftGlowRenderer().submit(softGlowDrawData);
      }
   }

   public static void drawOutline3602(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      int count,
      List<ArcColorSpan> list
   ) {
      markDirty();
      getOutline360Renderer()
         .submit(
            new Outline360DrawData(
               value, value2, value3, value4, value5, value6, applyAlpha(count), fadeArcSpans(list)
            )
         );
   }

   public static int applyAlpha(int count) {
      if (empty >= 0.999F) {
         return count;
      }

      int count2 = Math.round((count >>> 24 & 0xFF) * empty);
      return count2 << 24 | count & 16777215;
   }

   public static void drawBlur4(
      float value, float value2, float value3, float value4, float value5, float value6, float value7, int count
   ) {
      markDirty();
      getBlur()
         .submitBlurDirect(
            new BlurDrawData(value, value2, value3, value4, value5, value7, value6)
               .withColor(applyAlpha(count))
         );
   }

   public static void drawGlassData(GlassDrawData glassDrawData) {
      markDirty();
      getGlassRenderer().submit(glassDrawData);
   }

   public static void fillRect(float value, float value2, float value3, float value4, int count) {
      drawRect2(value, value2, value3, value4, 0.0F, count);
   }

   public static void init() {
      registerReloadListener();
      OverlayCore.logger().info("[Render2D] Render2D initialized");
   }

   public static void drawImage7(String text2, float value, float value2, float value3, float value4) {
      getImages().submit(new ImageDrawData(text2, value, value2, value3, value4));
   }

   public static void fillRectIn(
      DrawContext drawContext, float value, float value2, float value3, float value4, float value5, int count
   ) {
      begin(drawContext);
      drawRect2(value, value2, value3, value4, value5, count);
      end();
   }

   public static void drawBlur5(
      float value, float value2, float value3, float value4, float value5, float value6, float value7, int count
   ) {
      markDirty();
      getBlur()
         .submit(new BlurDrawData(value, value2, value3, value4, value5, value7, value6).withColor(count));
   }

   public static void drawMsdfText5(RasterTextDrawData rasterTextDrawData) {
      markDirty();
      if (rasterTextDrawData != null && !rasterTextDrawData.hasHorizontalFade() && Math.abs(rasterTextDrawData.rotationDegrees()) < 0.001F) {
         String fontName2 = normalizeFontName(rasterTextDrawData.fontName());
         if (fontName2 != null) {
            getMsdfText()
               .submit(
                  new MsdfTextDrawData(
                     fontName2,
                     rasterTextDrawData.text(),
                     rasterTextDrawData.x(),
                     rasterTextDrawData.y(),
                     rasterTextDrawData.size(),
                     applyAlpha2(rasterTextDrawData.colorTopLeft()),
                     applyAlpha2(rasterTextDrawData.colorTopRight()),
                     applyAlpha2(rasterTextDrawData.colorBottomRight()),
                     applyAlpha2(rasterTextDrawData.colorBottomLeft())
                  )
               );
            return;
         }
      }

      getTextAtlasRenderer().submit(rasterTextDrawData);
   }

   public static void drawMsdfText6(MsdfTextDrawData msdfTextDrawData) {
      markDirty();
      if (msdfTextDrawData != null) {
         getMsdfText()
            .submit(
               new MsdfTextDrawData(
                     msdfTextDrawData.fontName(),
                     msdfTextDrawData.text(),
                     msdfTextDrawData.x(),
                     msdfTextDrawData.y(),
                     msdfTextDrawData.size(),
                     applyAlpha2(msdfTextDrawData.colorTopLeft()),
                     applyAlpha2(msdfTextDrawData.colorTopRight()),
                     applyAlpha2(msdfTextDrawData.colorBottomRight()),
                     applyAlpha2(msdfTextDrawData.colorBottomLeft()),
                     msdfTextDrawData.rotationDegrees(),
                     msdfTextDrawData.rotationOriginX(),
                     msdfTextDrawData.rotationOriginY()
                  )
                  .withHorizontalFade(
                     msdfTextDrawData.fadeLeftX(),
                     msdfTextDrawData.fadeRightX(),
                     msdfTextDrawData.fadeWidth(),
                     msdfTextDrawData.fadeLeftStrength(),
                     msdfTextDrawData.fadeRightStrength()
                  )
            );
      }
   }

   public static void drawBlurIn(
      DrawContext drawContext, float value, float value2, float value3, float value4, float value5, float value6
   ) {
      begin(drawContext);
      drawBlurDefault(value, value2, value3, value4, value5, value6);
      end();
   }

   private static List<ArcColorSpan> fadeArcSpans(List<ArcColorSpan> list) {
      if (!(empty >= 0.999F) && list != null && !list.isEmpty()) {
         List<ArcColorSpan> arrayList = new ArrayList<>(list.size());

         for (ArcColorSpan arcColorSpan : list) {
            arrayList.add(new ArcColorSpan(arcColorSpan.startDegrees(), arcColorSpan.endDegrees(), applyAlpha(arcColorSpan.color())));
         }

         return arrayList;
      } else {
         return list;
      }
   }

   public static boolean hasImage(String text2) {
      return getImages().exists(text2);
   }

   public static void drawTextClippedProtected(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8
   ) {
      markDirty();
      text3 = NameProtectModule.getNameProtect().protect(text3);
      if (text3 != null && text3.indexOf(167) >= 0) {
         StringBuilder stringBuilder = new StringBuilder();

         for (FormattedText.FormattedTextEntry formattedTextEntry : FormattedText.parse(text3, count)) {
            String text5 = formattedTextEntry.text().indexOf(167) >= 0 ? FormattedText.stripCodes(formattedTextEntry.text()) : formattedTextEntry.text();
            if (!text5.isEmpty()) {
               if (formattedTextEntry.obfuscated()) {
                  drawTextPerGlyph(
                     text2,
                     text5,
                     value + measureText(text2, stringBuilder.toString(), value3),
                     value2,
                     value3,
                     formattedTextEntry.color() & 16777215 | count & 0xFF000000
                  );
               } else {
                  drawTextClippedProtected(
                     text2,
                     text5,
                     value + measureText(text2, stringBuilder.toString(), value3),
                     value2,
                     value3,
                     formattedTextEntry.color() & 16777215 | count & 0xFF000000,
                     value4,
                     value5,
                     value6,
                     value7,
                     value8
                  );
               }

               stringBuilder.append(text5);
            }
         }
      } else {
         String text4 = normalizeFontName(text2);
         if (text4 != null) {
            getMsdfText()
               .submit(
                  new MsdfTextDrawData(text4, text3, value, value2, value3, applyAlpha2(count))
                     .withHorizontalFade(value4, value5, value6, value7, value8)
               );
         } else {
            getTextAtlasRenderer()
               .submit(
                  new RasterTextDrawData(text2, text3, value, value2, value3, count)
                     .withHorizontalFade(value4, value5, value6, value7, value8)
               );
         }
      }
   }

   public static float measureText(String text2, String text3, float value) {
      if (text3 != null && text3.indexOf(167) >= 0) {
         text3 = FormattedText.stripCodes(text3);
      }

      text3 = NameProtectModule.getNameProtect().protect(text3);
      String text4 = normalizeFontName(text2);
      return text4 != null
         ? getMsdfText().measure(text4, text3, value)
         : getTextAtlasRenderer().measure(text2, text3, value);
   }

   private static RectDefaultRenderer getRectDefaultRenderer() {
      return RectDefaultRenderer.getInstance();
   }

   private static void submitMsdfText(String text2, String text3, float value, float value2, float value3, int count) {
      String text4 = normalizeFontName(text2);
      if (text4 != null) {
         getMsdfText().submit(new MsdfTextDrawData(text4, text3, value, value2, value3, applyAlpha2(count)));
      } else {
         getTextAtlasRenderer().submit(new RasterTextDrawData(text2, text3, value, value2, value3, count));
      }
   }

   public static void drawEffectIconWhite(RegistryEntry<StatusEffect> registryEntry, float value, float value2, float value3) {
      getEffectIcons().submit(new EffectIconDraw(registryEntry, value, value2, value3, applyAlpha(-1)));
   }

   public static void drawCornerBracket(
      float value, float value2, float value3, float value4, float value5, int count, int count2
   ) {
      markDirty();
      getCornerBracketRenderer().submit(new CornerBracketDrawData(value, value2, value3, value4, value5, count, applyAlpha(count2)));
   }

   public static void drawEffectInstanceIconWhite(StatusEffectInstance statusEffectInstance, float value, float value2, float value3) {
      if (statusEffectInstance != null && statusEffectInstance.shouldShowIcon()) {
         getEffectIcons().submit(new EffectIconDraw(statusEffectInstance, value, value2, value3, applyAlpha(-1)));
      }
   }

   public static void drawRectData(RectDrawData rectDrawData) {
      getRectDefaultRenderer().submit(rectDrawData);
   }

   private static CircleRenderer getCircleRenderer() {
      return CircleRenderer.getInstance();
   }

   public static void drawMsdfText7(String text2, String text3, float value, float value2, float value3, int count) {
      markDirty();
      getMsdfText().submit(new MsdfTextDrawData(text2, text3, value, value2, value3, applyAlpha2(count)));
   }

   private static ShimmerRenderer getShimmerRenderer() {
      return ShimmerRenderer.getInstance();
   }

   public static void drawBlur6(
      float value, float value2, float value3, float value4, float value5, float value6, float value7, float value8
   ) {
      markDirty();
      getBlur()
         .submitBlurBatch(
            new BlurDrawData(
               value, value2, value3, value4, value5, value6, value7, value8, 1.0F, 36.0F, applyAlpha(-1)
            )
         );
   }

   public static void drawOutline360Spans(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      int count,
      ArcColorSpan... arcSpans
   ) {
      markDirty();
      drawOutline3602(value, value2, value3, value4, value5, value6, count, Arrays.asList(arcSpans));
   }

   private static RippleRenderer getRippleRenderer() {
      return RippleRenderer.getInstance();
   }

   public static void drawTextFadedRaw(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6,
      boolean flag3,
      boolean flag4
   ) {
      drawTextClippedProtected(
         text2,
         text3,
         value,
         value2,
         value3,
         count,
         value4,
         value5,
         value6,
         flag3 ? 1.0F : 0.0F,
         flag4 ? 1.0F : 0.0F
      );
   }

   private static PickerRenderer getPickerRenderer() {
      return PickerRenderer.getInstance();
   }

   public static void drawAlphaPicker(float value, float value2, float value3, float value4, int count, float value5) {
      markDirty();
      getPickerRenderer().submit(PickerDrawData.alpha(value, value2, value3, value4, count, value5 * empty));
   }

   public static void end() {
      if (flag2) {
         flag2 = false;
         getBlur().endContext();
         getGlassRenderer().endContext();
         getShapeRenderer().endContext();
         getOutlineGlassRenderer().endContext();
         getCircleRenderer().endContext();
         getCornerBracketRenderer().endContext();
         getBlobRenderer().endContext();
         getArcDividerRenderer().endContext();
         getPickerRenderer().endContext();
         getRectDefaultRenderer().endContext();
         getRectHalfIconRenderer().endContext();
         getOutlineDefaultRenderer().endContext();
         getOutline360Renderer().endContext();
         getTextAtlasRenderer().endContext();
         getMsdfText().endFrame();
         getShimmerRenderer().endContext();
         getDitherRenderer().endContext();
         getMenuGridRenderer().endContext();
         getWarpText().endContext();
         getImages().endContext();
         getLineRenderer().endContext();
         getEffectIcons().endContext();
         getRippleRenderer().endContext();
         getGlowComposite().endContext();
         getSoftGlowRenderer().endContext();
         ItemRenderCache.end();
      }
   }

   public static void drawMenuGrid(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count
   ) {
      getMenuGridRenderer()
         .submit(
            new MenuGridDrawData(
               value, value2, value3, value4, value5, value6, value7, value8, value9, count
            )
         );
   }

   private static int applyAlpha2(int count) {
      return applyAlpha(count);
   }

   public static void drawBlurData(BlurDrawData blurDrawData) {
      markDirty();
      getBlur().submit(blurDrawData);
   }

   public static void drawBlob(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      float value11,
      float value12,
      float value13,
      int count
   ) {
      markDirty();
      getBlobRenderer()
         .submit(
            new BlobDrawData(
               value,
               value2,
               value3,
               value4,
               value5,
               value6,
               value7,
               value8,
               value9,
               0.25F,
               value10,
               value11,
               value12,
               value13,
               applyAlpha(count)
            )
         );
   }

   public static void drawRipple2(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      int count2
   ) {
      getRippleRenderer()
         .submit(
            new RippleDrawData(
               value,
               value2,
               value3,
               value4,
               value5,
               value5,
               value5,
               value5,
               0.5F,
               value6,
               value7,
               value8,
               25.0F,
               count,
               count2,
               true
            )
         );
   }

   private static String normalizeFontName(String text2) {
      if (text2 != null && !text2.isBlank()) {
         String trim2 = text2.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');

         return switch (trim2) {
            case "montserrat", "montserrat_regular" -> "montserrat-regular";
            case "montserrat_medium" -> "montserrat-medium";
            case "montserrat_semibold", "montserrat_semi_bold" -> "montserrat-semibold";
            case "montserrat_bold" -> "montserrat-bold";
            case "montserrat_extrabold", "montserrat_extra_bold" -> "montserrat-extrabold";
            case "montserrat_black" -> "montserrat-black";
            case "montserrat_light" -> "montserrat-light";
            case "montserrat_extralight", "montserrat_extra_light" -> "montserrat-extralight";
            case "montserrat_thin" -> "montserrat-thin";
            case "sf", "sf_regular" -> "sf-regular";
            case "sf_medium" -> "sf-medium";
            case "sf_bold" -> "sf-bold";
            case "kimiko" -> "kimiko";
            case "event_icons", "events_icons", "eventicons" -> "event-icons";
            case "icons", "icon" -> "icons";
            case "test", "semibold" -> "test";
            case "thin" -> "thin";
            case "mini", "light" -> "mini";
            case "semi", "medium" -> "semi";
            case "semi_bold", "semi-bold" -> "semi_bold";
            case "bold" -> "bold";
            default -> null;
         };
      } else {
         return null;
      }
   }

   public static void drawLine2(
      float value, float value2, float value3, float value4, float value5, int count, float value6, float value7
   ) {
      getLineRenderer().submit(new LineDrawData(value, value2, value3, value4, value5, count, value6, value7));
   }

   public static float msdfTextWidth(String text2, String text3, float value) {
      return getMsdfText().measure(text2, text3, value);
   }

   private static Outline360Renderer getOutline360Renderer() {
      return Outline360Renderer.getInstance();
   }

   public static void drawDither(
      float value, float value2, float value3, float value4, float value5, float value6, float value7, int count
   ) {
      getDitherRenderer().submit(new DitherDrawData(value, value2, value3, value4, value5, value6, value7, count));
   }

   public static BlurDrawBuilder blurBuilder() {
      return new BlurDrawBuilder();
   }

   private static EffectIconRenderer getEffectIcons() {
      return EffectIconRenderer.getInstance2();
   }

   public static void drawRect3(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count
   ) {
      markDirty();
      getRectDefaultRenderer()
         .submit(
            new RectDrawData(
               value, value2, value3, value4, value5, value6, value7, value8, applyAlpha(count)
            )
         );
   }

   public static void drawGlassUniform(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      float value6,
      float value7,
      int count2,
      float value8,
      boolean flag3,
      float value9,
      float value10,
      float value11,
      float value12
   ) {
      drawGlass2(
         value,
         value2,
         value3,
         value4,
         value5,
         value5,
         value5,
         value5,
         count,
         value6,
         value7,
         count2,
         value8,
         flag3,
         value9,
         value10,
         value11,
         value12
      );
   }

   public static void drawOutline2(
      float value, float value2, float value3, float value4, float value5, float value6, int count
   ) {
      markDirty();
      getOutlineDefaultRenderer().submit(new OutlineDrawData(value, value2, value3, value4, value5, value6, applyAlpha(count)));
   }

   private static LineRenderer getLineRenderer() {
      return LineRenderer.getInstance();
   }

   private static float pulse(float value, float value2, float value3) {
      value = Math.max(0.0F, Math.min(1.0F, value));
      float value4 = value < 0.5F ? value2 : value3;
      float value5 = 1.0F - Math.abs(value - 0.5F) * 2.0F;
      return value4 + (1.0F - value4) * value5;
   }

   public static void drawShimmer(float value, float value2, float value3, float value4, float value5, int count) {
      markDirty();
      getArcDividerRenderer().submit(new ShimmerDrawData(value, value2, value3, value4, value5, 0.85F, count));
   }

   private static void markDirty() {
      ImageRenderer.getInstance2().clearStates();
      EffectIconRenderer.getInstance2().clearStates();
   }

   private static BlobRenderer getBlobRenderer() {
      return BlobRenderer.getInstance();
   }

   private static String resolveFont(String text2) {
      String text3 = normalizeFontName(text2);
      if (text3 == null) {
         return returnValue;
      }

      String text4 = stringByKey.get(text3);
      if (text4 != null) {
         return text4;
      }

      StringBuilder stringBuilder = new StringBuilder(returnValue.length());

      for (int index = 0; index < returnValue.length(); index++) {
         if (getMsdfText().canDisplay(text3, returnValue.charAt(index))) {
            stringBuilder.append(returnValue.charAt(index));
         }
      }

      text4 = stringBuilder.length() < 16 ? returnValue : stringBuilder.toString();
      stringByKey.put(text3, text4);
      return text4;
   }

   public static void drawMsdfText8(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      markDirty();
      getMsdfText()
         .submit(
            new MsdfTextDrawData(
               text2,
               text3,
               value,
               value2,
               value3,
               applyAlpha2(count),
               applyAlpha2(count2),
               applyAlpha2(count3),
               applyAlpha2(count4)
            )
         );
   }

   public static void drawImage8(
      String text2, float value, float value2, float value3, float value4, float value5, int count
   ) {
      getImages().submit(new ImageDrawData(text2, value, value2, value3, value4, value5, applyAlpha(count)));
   }

   public static void drawOutlineIn(
      DrawContext drawContext,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      int count
   ) {
      begin(drawContext);
      drawOutline2(value, value2, value3, value4, value5, value6, count);
      end();
   }

   public static void drawBlurStrong(float value, float value2, float value3, float value4, float value5) {
      drawBlur5(value, value2, value3, value4, value5, 16.0F, 1.0F, -1);
   }

   public static void drawSoftGlow4(float value, float value2, int count, float value3, float value4) {
      drawSoftGlowData(new SoftGlowDrawData(value, value2, 0.0F, 0.0F, 0.0F, count, value3).withIntensity(value4));
   }

   public static void drawOutline3(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      markDirty();
      getOutlineDefaultRenderer()
         .submit(
            new OutlineDrawData(
               value,
               value2,
               value3,
               value4,
               value5,
               value6,
               value7,
               value8,
               value9,
               applyAlpha(count),
               applyAlpha(count2),
               applyAlpha(count3),
               applyAlpha(count4),
               0.5F,
               null
            )
         );
   }

   public static void drawGlassRounded(
      float value, float value2, float value3, float value4, float value5, float value6, float value7, int count
   ) {
      drawGlass(
         value,
         value2,
         value3,
         value4,
         new float[]{value7 * value5 / 2.0F, value7 * value5 / 2.0F, value7 * value5 / 2.0F, value7 * value5 / 2.0F},
         count,
         (count >>> 24 & 0xFF) / 255.0F,
         value4 == 240.0F ? 100.0F : 50.0F,
         count | 0xFF000000,
         1.0F,
         true,
         0.0F,
         value6,
         value5,
         0.0F
      );
   }

   private static MsdfTextRenderer getMsdfText() {
      return MsdfTextRenderer.getInstance2();
   }

   private static MenuGridRenderer getMenuGridRenderer() {
      return MenuGridRenderer.getInstance();
   }
}
