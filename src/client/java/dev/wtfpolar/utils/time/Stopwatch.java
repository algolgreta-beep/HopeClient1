package dev.wtfpolar.utils.time;

import java.util.Random;
import java.util.function.LongSupplier;

public class Stopwatch {
   private long lastReset;
   public long createdAt = nowMillis();
   private long cachedDelay;
   private static final Random RANDOM = new Random();
   private static final long NANOS_PER_MILLI = 1000000L;
   private static final double RANDOM_AVERAGING_DIVISOR = 2.0;
   private static final long RANDOM_RANGE_DIVISOR = 2L;

   public Stopwatch() {
      this.reset();
   }

   public long getCreatedAt() {
      return this.createdAt;
   }

   public void setLastReset(long lastReset) {
      this.lastReset = lastReset;
   }

   public boolean hasElapsedAtLeast(double delayMillis) {
      return nowMillis() - delayMillis >= this.lastReset;
   }

   public long elapsedMillis() {
      return nowMillis() - this.lastReset;
   }

   public boolean hasElapsed(long delayMillis) {
      return nowMillis() - this.lastReset > delayMillis;
   }

   public long getCachedDelay() {
      return this.cachedDelay;
   }

   public boolean hasElapsedCached(LongSupplier delaySupplier) {
      if (this.cachedDelay == 0L) {
         this.cachedDelay = Math.max(1L, delaySupplier.getAsLong());
      }

      return nowMillis() - this.lastReset > this.cachedDelay;
   }

   public void delayReset(long delayMillis) {
      this.lastReset = nowMillis() + delayMillis;
   }

   public long getLastReset() {
      return this.lastReset;
   }

   private static long nowMillis() {
      return System.nanoTime() / NANOS_PER_MILLI;
   }

   public void reset() {
      this.lastReset = nowMillis();
      this.cachedDelay = 0L;
   }

   public boolean hasElapsed(double delayMillis, boolean resetOnElapsed) {
      if (nowMillis() - this.lastReset > delayMillis) {
         if (resetOnElapsed) {
            this.reset();
         }

         return true;
      } else {
         return false;
      }
   }

   public void setElapsed(long elapsedMillis) {
      this.lastReset = nowMillis() - elapsedMillis;
   }

   public boolean hasElapsedRandomized(long baseDelayMillis, long randomRangeMillis) {
      if (this.cachedDelay == 0L) {
         double averagedRandom = (RANDOM.nextDouble() + RANDOM.nextDouble()) / RANDOM_AVERAGING_DIVISOR;
         this.cachedDelay = Math.max(
            1L, baseDelayMillis - randomRangeMillis / RANDOM_RANGE_DIVISOR + Math.round(averagedRandom * randomRangeMillis)
         );
      }

      if (nowMillis() - this.lastReset > this.cachedDelay) {
         this.cachedDelay = 0L;
         this.reset();
         return true;
      } else {
         return false;
      }
   }
}
