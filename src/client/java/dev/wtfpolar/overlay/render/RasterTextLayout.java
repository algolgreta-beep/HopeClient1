package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.FontTexture;

import java.util.List;

public final class RasterTextLayout {
   static final RasterTextLayout rasterTextLayout = new RasterTextLayout(List.of(), 0.0F, 0.0F);
   private final List<RasterTextLayout.RasterTextLayoutEntry> rasterTextLayoutEntrys;
   private final float value;
   private final float value2;

   public boolean isEmpty2() {
      return this.rasterTextLayoutEntrys.isEmpty();
   }

   public float getValue2() {
      return this.value2;
   }

   public RasterTextLayout(List<RasterTextLayout.RasterTextLayoutEntry> nested0515, float value3, float value4) {
      this.rasterTextLayoutEntrys = List.copyOf(nested0515);
      this.value = value3;
      this.value2 = value4;
   }

   public float getValue() {
      return this.value;
   }

   public List<RasterTextLayout.RasterTextLayoutEntry> getRasterTextLayoutEntrys() {
      return this.rasterTextLayoutEntrys;
   }

   public record RasterTextLayoutEntry(FontTexture page, List<RasterGlyphQuad> glyphs) {
      public RasterTextLayoutEntry {
         glyphs = List.copyOf(glyphs);
      }
   }
}
