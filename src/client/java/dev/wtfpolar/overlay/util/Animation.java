package dev.wtfpolar.overlay.util;

import dev.wtfpolar.overlay.util.EasingFunction;
import dev.wtfpolar.overlay.util.Easings;

public class Animation {
   private long startedAtMillis;
   private boolean running;
   private double durationMillis;
   private double startValue;
   private double targetValue;
   private double value;
   private double previousValue;
   private EasingFunction easingFunction = Easings.LINEAR;

   public Animation animateTo(double newTargetValue, double amount, EasingFunction newEasingFunction) {
      if (this.alreadyAtTarget(newTargetValue)) {
         return this;
      }

      this.easingFunction = newEasingFunction;
      this.durationMillis = amount * 1000.0;
      this.startedAtMillis = System.currentTimeMillis();
      this.startValue = this.value;
      this.targetValue = newTargetValue;
      this.running = true;
      return this;
   }

   public Animation animateToLinear(double newTargetValue, double amount) {
      return this.animateTo(newTargetValue, amount, Easings.LINEAR);
   }

   public boolean isInProgress() {
      return !this.isFinished();
   }

   public float floatValue() {
      return (float)this.value;
   }

   private boolean alreadyAtTarget(double amount) {
      return this.running ? this.nearlyEqual(amount, this.targetValue) : this.nearlyEqual(amount, this.value);
   }

   public double getProgress() {
      return this.running && !(this.durationMillis <= 0.0) ? (System.currentTimeMillis() - this.startedAtMillis) / this.durationMillis : 1.0;
   }

   public float previousFloatValue() {
      return (float)this.previousValue;
   }

   public double lerp(double amount, double amount2, double amount3) {
      return amount + (amount2 - amount) * amount3;
   }

   public boolean isFinished() {
      return !this.running || this.getProgress() >= 1.0;
   }

   public void resetTo(double newValue) {
      this.running = false;
      this.startedAtMillis = 0L;
      this.value = newValue;
      this.targetValue = newValue;
   }

   private boolean nearlyEqual(double amount, double amount2) {
      return Math.abs(amount - amount2) <= 1.0E-6;
   }

   public boolean update() {
      this.previousValue = this.value;
      if (!this.running) {
         return false;
      }

      boolean isInProgress = this.isInProgress();
      if (isInProgress) {
         this.value = this.lerp(this.startValue, this.targetValue, this.easingFunction.apply(this.getProgress()));
      } else {
         this.startedAtMillis = 0L;
         this.running = false;
         this.value = this.targetValue;
      }

      return isInProgress;
   }
}
