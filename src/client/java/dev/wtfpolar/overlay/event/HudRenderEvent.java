package dev.wtfpolar.overlay.event;

import net.minecraft.client.gui.DrawContext;

public class HudRenderEvent extends TickEvent {
   private final DrawContext drawContext2;
   private final float value;
   private final int count;
   private final int count2;

   public DrawContext getDrawContext2() {
      return this.drawContext2;
   }

   public HudRenderEvent(DrawContext drawContext, float value2, int count3, int count4) {
      this.drawContext2 = drawContext;
      this.value = value2;
      this.count = count3;
      this.count2 = count4;
   }

   public int getCount2() {
      return this.count2;
   }

   public float getValue() {
      return this.value;
   }

   public int getCount() {
      return this.count;
   }
}
