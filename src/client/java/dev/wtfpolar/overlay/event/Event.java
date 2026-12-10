package dev.wtfpolar.overlay.event;

import dev.wtfpolar.overlay.event.EventPhaseAccess;


public abstract class Event implements EventPhaseAccess {
   private Event.Stage stage;

   protected boolean canEqual(Object object) {
      return object instanceof Event;
   }

   @Override
   public boolean isPost() {
      return this.stage == Event.Stage.POST;
   }

   @Override
   public boolean isPre() {
      return this.stage == Event.Stage.PRE;
   }

   @Override
   public String toString() {
      return "EventBase(stage=" + this.getStage() + ")";
   }

   public void setStage(Event.Stage stage2) {
      this.stage = stage2;
   }

   public Event.Stage getStage() {
      return this.stage;
   }

   @Override
   public int hashCode() {
      int count = 59;
      int count2 = 1;
      Object stage2 = this.getStage();
      return count2 * 59 + (stage2 == null ? 43 : stage2.hashCode());
   }

   @Override
   public boolean equals(Object object) {
      if (object == this) {
         return true;
      } else if (!(object instanceof Event event)) {
         return false;
      } else {
         if (!event.canEqual(this)) {
            return false;
         }

         Object stage2 = this.getStage();
         Object stage3 = event.getStage();
         return stage2 == null ? stage3 == null : stage2.equals(stage3);
      }
   }

   public enum Stage {
      PRE,
      POST;
   }
}
