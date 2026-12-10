package dev.wtfpolar.overlay.render;

import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;

public record CachedTexture(Identifier id, TextureSetup linearSetup, TextureSetup nearestSetup, int width, int height) {
   public TextureSetup setup(boolean flag) {
      return flag ? this.nearestSetup : this.linearSetup;
   }

   public float drawWidth(float value) {
      return this.width > 0 && this.height > 0 && this.width < this.height ? value * ((float)this.width / this.height) : value;
   }

   public float drawHeight(float value) {
      return this.width > 0 && this.height > 0 && this.height < this.width ? value * ((float)this.height / this.width) : value;
   }
}
