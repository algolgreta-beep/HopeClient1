package dev.wtfpolar.overlay.render;

import net.minecraft.client.texture.TextureSetup;

public final class BlurDrawBatch {
   public float value2;
   public float value3;
   public float value4 = 1.0F;
   public float value5 = 1.0F;
   public TextureSetup textureSetup4 = TextureSetup.empty();

   public void reset() {
      this.value2 = 0.0F;
      this.value3 = 0.0F;
      this.value4 = 1.0F;
      this.value5 = 1.0F;
      this.textureSetup4 = TextureSetup.empty();
   }
}
