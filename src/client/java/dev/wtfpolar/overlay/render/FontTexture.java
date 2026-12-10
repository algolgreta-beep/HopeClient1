package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.awt.image.BufferedImage;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureSetup;

public final class FontTexture implements AutoCloseable {
   private static int count;
   private final int count2;
   private final NativeImage nativeImage;
   private final NativeImageBackedTexture nativeImageBackedTexture;
   private final TextureSetup textureSetup;
   private int count3 = 1;
   private int count4 = 1;
   private int max2;
   private int min2 = Integer.MAX_VALUE;
   private int min3 = Integer.MAX_VALUE;
   private int max3 = Integer.MIN_VALUE;
   private int max4 = Integer.MIN_VALUE;

   TextureSetup getTextureSetup() {
      return this.textureSetup;
   }

   public FontTexture.FontTextureEntry allocate(int count5, int count6) {
      int count7 = count5 + 2;
      int count8 = count6 + 2;
      if (count7 <= this.count2 && count8 <= this.count2) {
         if (this.count3 + count7 > this.count2) {
            this.count3 = 1;
            this.count4 = this.count4 + this.max2;
            this.max2 = 0;
         }

         if (this.count4 + count8 > this.count2) {
            return null;
         }

         int count32 = this.count3;
         int count42 = this.count4;
         this.count3 += count7;
         this.max2 = Math.max(this.max2, count8);
         return new FontTexture.FontTextureEntry(
            this,
            count32,
            count42,
            (float)count32 / this.count2,
            (float)count42 / this.count2,
            (float)(count32 + count5) / this.count2,
            (float)(count42 + count6) / this.count2
         );
      } else {
         return null;
      }
   }

   @Override
   public void close() {
      this.nativeImageBackedTexture.close();
   }

   public void upload(BufferedImage bufferedImage, int count5, int count6) {
      int width = bufferedImage.getWidth();
      int height = bufferedImage.getHeight();

      for (int index = 0; index < height; index++) {
         for (int index2 = 0; index2 < width; index2++) {
            this.nativeImage.setColor(count5 + index2, count6 + index, premultiply(bufferedImage.getRGB(index2, index)));
         }
      }

      this.min2 = Math.min(this.min2, count5);
      this.min3 = Math.min(this.min3, count6);
      this.max3 = Math.max(this.max3, count5 + width);
      this.max4 = Math.max(this.max4, count6 + height);
   }

   public FontTexture(int count5) {
      this.count2 = count5;
      this.nativeImage = new NativeImage(count5, count5, true);
      this.nativeImageBackedTexture = new NativeImageBackedTexture(() -> "apple_font_atlas_" + count++, this.nativeImage);
      this.textureSetup = TextureSetup.of(this.nativeImageBackedTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
   }

   private static int premultiply(int count5) {
      int count6 = count5 >>> 24 & 0xFF;
      int count7 = count5 >>> 16 & 0xFF;
      int count8 = count5 >>> 8 & 0xFF;
      int count9 = count5 & 0xFF;
      return count6 << 24 | count9 << 16 | count8 << 8 | count7;
   }

   public void flushDirty() {
      if (this.max3 > this.min2 && this.max4 > this.min3) {
         if (this.nativeImageBackedTexture.getGlTexture() != null) {
            int count5 = Math.max(0, this.min2);
            int count6 = Math.max(0, this.min3);
            int count7 = Math.min(this.count2, this.max3) - count5;
            int count8 = Math.min(this.count2, this.max4) - count6;
            if (count7 > 0 && count8 > 0) {
               RenderSystem.getDevice()
                  .createCommandEncoder()
                  .writeToTexture(
                     this.nativeImageBackedTexture.getGlTexture(), this.nativeImage, 0, 0, count5, count6, count7, count8, count5, count6
                  );
            }

            this.min2 = Integer.MAX_VALUE;
            this.min3 = Integer.MAX_VALUE;
            this.max3 = Integer.MIN_VALUE;
            this.max4 = Integer.MIN_VALUE;
         }
      }
   }

   public record FontTextureEntry(FontTexture page, int x, int y, float u0, float v0, float u1, float v1) {
   }
}
