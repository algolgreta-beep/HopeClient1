package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.overlay.render.RasterGlyphCache;
import dev.wtfpolar.overlay.render.SystemFontProvider;

import java.awt.Font;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;

final class RasterFontAtlas implements AutoCloseable {
   private final Map<String, SystemFontProvider> systemFontProviderByKey = new LinkedHashMap<>();
   private final List<Supplier<Font>> fonts = new ArrayList<>();
   private final Map<String, Font> fontByKey = new HashMap<>();
   private final ArrayList<RasterGlyphCache> rasterGlyphCaches = new ArrayList<>();
   private final Map<RasterFontAtlas.RasterFontAtlasEntry, RasterGlyphCache> value = new LinkedHashMap<RasterFontAtlas.RasterFontAtlasEntry, RasterGlyphCache>(
      64, 0.75F, true
   ) {
      @Override
      protected boolean removeEldestEntry(Entry<RasterFontAtlas.RasterFontAtlasEntry, RasterGlyphCache> rasterGlyphCache2) {
         if (this.size() <= 160) {
            return false;
         }

         RasterFontAtlas.this.rasterGlyphCaches.add(rasterGlyphCache2.getValue());
         return true;
      }
   };
   private final Font font3 = new Font("SansSerif", 0, 1);
   private Supplier<Font> supplier;

   void close2() {
      for (RasterGlyphCache rasterGlyphCache : this.rasterGlyphCaches) {
         rasterGlyphCache.close();
      }

      this.rasterGlyphCaches.clear();
   }

   @Override
   public void close() {
      for (RasterGlyphCache rasterGlyphCache : this.value.values()) {
         rasterGlyphCache.close();
      }

      this.value.clear();
      this.systemFontProviderByKey.clear();
      this.fonts.clear();
      this.fontByKey.clear();
   }

   private Font getFont(String text) {
      return this.getOrLoadFont(text, () -> this.supplier != null ? this.supplier.get() : this.font3);
   }

   private void registerDefaults() {
      Supplier<Font> supplier2 = this.lazyFont("SegoeProDisplay-Semibold.ttf", () -> this.font3);
      Supplier<Font> supplier3 = this.lazyFont("semi_bold.otf", supplier2);
      Supplier<Font> supplier4 = this.lazyFont("open-sans.bold.ttf", supplier2);
      Supplier<Font> supplier5 = this.lazyFont("open-sans.semibold.ttf", supplier4);
      Supplier<Font> supplier6 = this.lazyFont("bold.otf", supplier4);
      Supplier<Font> supplier7 = this.lazyFont("medium.otf", supplier3);
      Supplier<Font> supplier8 = this.lazyFont("ZenterSPDemo-Black.otf", supplier2);
      Supplier<Font> supplier9 = this.lazyFont("icons.ttf", supplier2);
      Supplier<Font> supplier10 = this.lazyFont("NotoSans-Regular.ttf", supplier2);
      Supplier<Font> supplier11 = this.lazyFont("NotoSansSymbols-Regular.ttf", supplier2);
      Supplier<Font> supplier12 = this.lazyFont("NotoSansSymbols2-Regular.ttf", supplier2);
      Supplier<Font> supplier13 = this.lazyFont("NotoNaskhArabic-Regular.ttf", supplier2);
      this.supplier = supplier10;
      this.setFallbacks(supplier9, supplier11, supplier12, supplier13, supplier2, supplier10);
      this.registerProvider("default", supplier2);
      this.registerProvider("segoe", supplier2);
      this.registerProvider("segoe_semibold", supplier2);
      this.registerProvider("semi_bold", supplier3);
      this.registerProvider("semibold", supplier3);
      this.registerProvider("open_sans_bold", supplier4);
      this.registerProvider("opensans_bold", supplier4);
      this.registerProvider("open_sans_semibold", supplier5);
      this.registerProvider("opensans_semibold", supplier5);
      this.registerProvider("open_sans", supplier5);
      this.registerProvider("opensans", supplier5);
      this.registerProvider("bold", supplier6);
      this.registerProvider("bold_otf", supplier6);
      this.registerProvider("medium", supplier7);
      this.registerProvider("medium_otf", supplier7);
      this.registerProvider("zenter", supplier8);
      this.registerProvider("zenter_black", supplier8);
      this.registerProvider("noto", supplier10);
      this.registerProvider("noto_sans", supplier10);
      this.registerProvider("noto_symbols", supplier11);
      this.registerProvider("noto_symbols_1", supplier11);
      this.registerProvider("noto_symbols_2", supplier12);
      this.registerProvider("noto_symbols2", supplier12);
      this.registerProvider("noto_arabic", supplier13);
      this.registerProvider("arabic", supplier13);
      this.registerProvider("noto_cjk_sc", supplier10);
      this.registerProvider("noto_chinese", supplier10);
      this.registerProvider("chinese", supplier10);
      this.registerProvider("noto_cjk_kr", supplier10);
      this.registerProvider("noto_korean", supplier10);
      this.registerProvider("korean", supplier10);
      this.registerProvider("noto_cjk_jp", supplier10);
      this.registerProvider("noto_japanese", supplier10);
      this.registerProvider("japanese", supplier10);
      this.registerProvider("icons", supplier9);
      this.registerProvider("icon", supplier9);
   }

   RasterFontAtlas() {
      this.registerDefaults();
   }

   @SafeVarargs
   private void setFallbacks(Supplier<Font>... value2) {
      this.fonts.clear();

      for (Supplier<Font> supplier2 : value2) {
         this.addFallback(supplier2);
      }

      this.addFallback(() -> this.font3);
   }

   private static boolean isHangul(int count) {
      return count >= 4352 && count <= 4607
         || count >= 12592 && count <= 12687
         || count >= 43360 && count <= 43391
         || count >= 44032 && count <= 55215;
   }

   private static boolean isCjk(int count) {
      return count >= 13312 && count <= 19903
         || count >= 19968 && count <= 40959
         || count >= 63744 && count <= 64255
         || count >= 131072 && count <= 195103;
   }

   SystemFontProvider getProvider(String text) {
      SystemFontProvider systemFontProvider = this.systemFontProviderByKey.get(normalizeName(text));
      return systemFontProvider != null ? systemFontProvider : this.systemFontProviderByKey.get("default");
   }

   private void registerProvider(String text, Supplier<Font> supplier2) {
      this.systemFontProviderByKey.put(normalizeName(text), new SystemFontProvider(normalizeName(text), supplier2, this.fonts, this::fallbacksFor));
   }

   private Font loadFont(String text, Font font) {
      try (InputStream resourceAsStream = RasterFontAtlas.class.getResourceAsStream("/assets/client/fonts/" + text)) {
         if (resourceAsStream == null) {
            OverlayCore.logger().warn("[FontRenderer] Font asset is missing: {}", text);
            return font;
         } else {
            return Font.createFont(0, resourceAsStream).deriveFont(0, 1.0F);
         }
      } catch (Exception exception) {
         OverlayCore.logger().warn("[FontRenderer] Failed to load font asset: {}", text, exception);
         return font;
      }
   }

   private List<Font> fallbacksFor(int count) {
      if (isHangul(count)) {
         return Collections.singletonList(this.getFont("NotoSansCJKkr-Regular.otf"));
      } else if (isKana(count)) {
         return Collections.singletonList(this.getFont("NotoSansCJKjp-Regular.otf"));
      } else {
         return isCjk(count) ? Collections.singletonList(this.getFont("NotoSansCJKsc-Regular.otf")) : List.of();
      }
   }

   private static boolean isKana(int count) {
      return count >= 12352 && count <= 12543 || count >= 12784 && count <= 12799;
   }

   private Supplier<Font> lazyFont(String text, Supplier<Font> supplier2) {
      return () -> this.getOrLoadFont(text, supplier2);
   }

   private void addFallback(Supplier<Font> supplier2) {
      if (supplier2 != null) {
         this.fonts.add(supplier2);
      }
   }

   private static String normalizeName(String text) {
      return text != null && !text.isBlank() ? text.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_') : "default";
   }

   private static float max2(float value2) {
      return Math.max(1.0F, Math.min(512.0F, Math.round(value2 * 4.0F) / 4.0F));
   }

   private synchronized Font getOrLoadFont(String text, Supplier<Font> supplier2) {
      Font font = this.fontByKey.get(text);
      if (font != null) {
         return font;
      }

      Font font2 = this.loadFont(text, supplier2.get());
      this.fontByKey.put(text, font2);
      return font2;
   }

   RasterGlyphCache getCache(String text, float value2) {
      String text2 = normalizeName(text);
      SystemFontProvider systemFontProvider = this.getProvider(text2);
      float value3 = max2(value2);
      RasterFontAtlas.RasterFontAtlasEntry rasterFontAtlasEntry = new RasterFontAtlas.RasterFontAtlasEntry(systemFontProvider.getText(), value3);
      return this.value.computeIfAbsent(rasterFontAtlasEntry, it -> new RasterGlyphCache(systemFontProvider, value3));
   }

   private record RasterFontAtlasEntry(String name, float size) {
   }
}
