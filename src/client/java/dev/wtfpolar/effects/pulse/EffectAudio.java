package dev.wtfpolar.effects.pulse;

import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;

final class EffectAudio {
   private EffectAudio() {
   }

   static float distanceGain(Vec3d camera, Vec3d origin, double near, double far) {
      return (float)Math.clamp(1.0 - (camera.distanceTo(origin) - near) / (far - near), 0.0, 1.0);
   }

   static void playUi(SoundEvent event, float gain) {
      if (gain > 0.0F) {
         MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, 1.0F, gain));
      }
   }
}
