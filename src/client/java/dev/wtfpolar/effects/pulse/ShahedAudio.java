package dev.wtfpolar.effects.pulse;

import java.util.List;
import java.util.Random;
import net.minecraft.util.math.Vec3d;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.world.ClientWorld;

final class ShahedAudio {
   private final float volume;
   private final float flybyGain;
   private final List<ShahedAudio.Contact> contacts;
   private int nextContact;

   ShahedAudio(Vec3d origin, Vec3d camera, List<ShahedFragment.Path> debris, float volume) {
      this.volume = volume;
      this.flybyGain = 0.35F + 0.65F * EffectAudio.distanceGain(camera, origin, 16.0, 90.0);
      this.contacts = volume <= 0.0F ? List.of() : ShahedFragment.contacts(debris).stream().map(contact -> {
         ShahedDebris.Contact hit = contact.hit();
         return new ShahedAudio.Contact(hit.time(), contact.piece(), origin.add(hit.point()), (float)Math.clamp(hit.speed() / 12.0, 0.0, 1.0));
      }).toList();
   }

   void flyby(SoundEvent recording) {
      EffectAudio.playUi(recording, this.volume * this.flybyGain);
   }

   void tick(ClientWorld level, double tau, Random random) {
      while (this.nextContact < this.contacts.size() && this.contacts.get(this.nextContact).time <= tau) {
         this.impact(level, this.contacts.get(this.nextContact++), random);
      }
   }

   private void impact(ClientWorld level, ShahedAudio.Contact contact, Random random) {
      boolean tail = contact.piece == 3;
      boolean small = contact.piece >= 4;
      SoundEvent sound = tail ? SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR : (small ? SoundEvents.BLOCK_CHAIN_FALL : SoundEvents.BLOCK_METAL_FALL);
      float gain = (!tail && !small ? 0.7F : 0.35F) * (0.3F + 0.7F * contact.strength);
      float pitch = tail ? 0.6F : (small ? 1.3F + 0.3F * random.nextFloat() : 0.8F + 0.2F * random.nextFloat());
      Vec3d p = contact.position;
      level.playSoundClient(p.x, p.y, p.z, sound, SoundCategory.PLAYERS, this.volume * gain, pitch, false);
   }

   private record Contact(double time, int piece, Vec3d position, float strength) {
   }
}
