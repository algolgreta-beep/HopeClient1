package dev.wtfpolar.effects.pulse.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.wtfpolar.effects.pulse.GameCompat;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
abstract class ShahedLegacyRenderMixin {
   @Inject(method = "render", at = @At("RETURN"))
   private void killeffect$renderGpu(
      ObjectAllocator allocator,
      RenderTickCounter delta,
      boolean outline,
      Camera camera,
      Matrix4f view,
      Matrix4f projection,
      Matrix4f cullingProjection,
      GpuBufferSlice fog,
      Vector4f fogColor,
      boolean sky,
      CallbackInfo ci
   ) {
      GameCompat.renderShahedGpu(camera.getCameraPos(), view, projection);
   }
}
