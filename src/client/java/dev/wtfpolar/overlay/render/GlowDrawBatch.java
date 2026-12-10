package dev.wtfpolar.overlay.render;

import net.minecraft.client.texture.TextureSetup;

public final class GlowDrawBatch {
   public float value7 = 0.0F;
   public float value8 = 0.0F;
   public float value9 = 1.0F;
   public float value10 = 1.0F;
   public int count2 = 0;
   public TextureSetup textureSetup2 = TextureSetup.empty();

   public void reset() {
      this.value7 = 0.0F;
      this.value8 = 0.0F;
      this.value9 = 1.0F;
      this.value10 = 1.0F;
      this.textureSetup2 = TextureSetup.empty();
   }
}
