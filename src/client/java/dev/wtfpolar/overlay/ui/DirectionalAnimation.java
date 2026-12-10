package dev.wtfpolar.overlay.ui;

public class DirectionalAnimation {
   public final DirectionalAnimation.DirectionalAnimationEntry directionalAnimationEntry = new DirectionalAnimation.DirectionalAnimationEntry();
   private long time = 200L;
   private double amount = 1.0;
   private AnimationDirection animationDirection = AnimationDirection.IN;

   public boolean isFinished() {
      return this.directionalAnimationEntry.elapsedMs() >= this.time;
   }

   public void setAmount(double amount2) {
      this.amount = amount2;
   }

   public void setTime(long time2) {
      this.time = time2;
   }

   public void setAnimationDirection(AnimationDirection newAnimationDirection) {
      this.animationDirection = newAnimationDirection;
   }

   public double progress() {
      double amount2 = this.directionalAnimationEntry.elapsedMs();
      double amount3 = this.time > 0L ? Math.min(amount2 / this.time, 1.0) : 1.0;
      double amount4 = 1.0 - (1.0 - amount3) * (1.0 - amount3);
      return this.animationDirection == AnimationDirection.OUT ? this.amount * (1.0 - amount4) : this.amount * amount4;
   }

   public AnimationDirection getAnimationDirection() {
      return this.animationDirection;
   }

   public static class DirectionalAnimationEntry {
      private long nanoTime2 = System.nanoTime();

      public long elapsedMs() {
         return (System.nanoTime() - this.nanoTime2) / 1000000L;
      }

      public void setNanoTime2(long time2) {
         this.nanoTime2 = time2;
      }

      public void restart() {
         this.nanoTime2 = System.nanoTime();
      }
   }
}
