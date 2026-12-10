package dev.wtfpolar.effects.pulse;

import java.util.Arrays;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.world.ClientWorld;

final class ShahedScar {
   private static int nextId = Integer.MIN_VALUE;
   private static final double DURATION = 9.0;
   private final List<ShahedGround.Contact> contacts;
   private final int firstId;
   private final int[] stages;

   ShahedScar(List<ShahedGround.Contact> contacts) {
      this.contacts = contacts;
      this.firstId = nextId;
      nextId = nextId + contacts.size();
      this.stages = new int[contacts.size()];
      Arrays.fill(this.stages, -1);
   }

   void tick(ClientWorld level, double tau) {
      float fade = (float)ShahedTiming.smooth(7.4, 8.7, tau);
      double radius = 4.8 * ShahedTiming.smooth(0.0, 0.5, tau + 0.05);

      for (int i = 0; i < this.contacts.size(); i++) {
         ShahedGround.Contact contact = this.contacts.get(i);
         BlockPos block = contact.block();
         if (this.stages[i] >= 0 || !(contact.distance() > radius)) {
            int stage = !(fade >= 1.0F) && level.getBlockState(block) == contact.state() ? (int)Math.ceil(contact.stage() * (1.0F - fade)) : -1;
            if (this.stages[i] != stage) {
               level.setBlockBreakingInfo(this.firstId + i, block, stage);
               this.stages[i] = stage;
            }
         }
      }
   }

   void clear(ClientWorld level) {
      for (int i = 0; i < this.contacts.size(); i++) {
         if (this.stages[i] != -1) {
            level.setBlockBreakingInfo(this.firstId + i, this.contacts.get(i).block(), -1);
            this.stages[i] = -1;
         }
      }
   }
}
