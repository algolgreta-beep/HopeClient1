package dev.wtfpolar.overlay.ui;

public final class AnimatedValue {
   private final DirectionalAnimation directionalAnimation = new DirectionalAnimation();
   private double amount;
   private double amount2;

   public void setTarget(double amount3) {
      if (!(Math.abs(amount3 - this.amount2) < 1.0E-6)) {
         this.amount = this.get();
         this.amount2 = amount3;
         this.directionalAnimation.directionalAnimationEntry.restart();
      }
   }

   public AnimatedValue setImmediate(double amount3) {
      this.amount = amount3;
      this.amount2 = amount3;
      this.directionalAnimation.directionalAnimationEntry.restart();
      return this;
   }

   public double get() {
      return this.amount + (this.amount2 - this.amount) * this.directionalAnimation.progress();
   }

   public double getAmount2() {
      return this.amount2;
   }

   public AnimatedValue(long time) {
      this.directionalAnimation.setTime(time);
      this.directionalAnimation.setAmount(1.0);
      this.directionalAnimation.setAnimationDirection(AnimationDirection.IN);
   }
}
