package dev.wtfpolar.effects.pulse;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;

record EffectRenderContext(
   MatrixStack poseStack,
   Vec3d camera,
   Consumer<BiConsumer<Entry, VertexConsumer>> geometry,
   Consumer<EntitySnapshot> entities,
   BiConsumer<String, BiConsumer<Entry, VertexConsumer>> skins,
   BiConsumer<String, BiConsumer<Entry, VertexConsumer>> effectTextures
) {
   void submitQuads(BiConsumer<Entry, VertexConsumer> draw) {
      this.geometry.accept(draw);
   }

   void submitEntity(EntitySnapshot snapshot) {
      this.entities.accept(snapshot);
   }

   void submitSkin(String texture, BiConsumer<Entry, VertexConsumer> draw) {
      this.skins.accept(texture, draw);
   }

   void submitTexture(String texture, BiConsumer<Entry, VertexConsumer> draw) {
      this.effectTextures.accept(texture, draw);
   }
}
