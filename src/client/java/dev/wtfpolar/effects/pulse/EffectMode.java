package dev.wtfpolar.effects.pulse;

public enum EffectMode {
   LIGHTNING(1500, 12111103),
   SHOCKWAVE(1500, 15985151),
   SPIRIT(3000, 8451546),
   BURN(2800, 16747824),
   FREEZE(2600, 10414335),
   SINGULARITY(2400, 10973951),
   PRISON_REALM(6800, 11231964),
   SHAHED(10900, 15969350),
   KNEEL(3500, 16266070),
   KNOCKOUT(4400, 16767872),
   THROW(4600, 14636134),
   TELEKINESIS(5300, 12154367);

   final long durationNanos;
   final int color;

   EffectMode(int durationMillis, int color) {
      this.durationNanos = durationMillis * 1000000L;
      this.color = color;
   }
}
