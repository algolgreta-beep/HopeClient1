package dev.wtfpolar.effects.pulse;

import net.minecraft.entity.LivingEntity;

public final class ApplePulse {
 private ApplePulse() { }
 public static void configure(boolean enabled, String mode, boolean sounds, float volume,
     boolean players, boolean animals, boolean mobs, boolean netherite, boolean stars,
     boolean black, String color, String starColor) {
  KillEffectClient client = KillEffectClient.getOrCreate();
  EffectConfig c = client.config;
  if (c.enabled && !enabled) client.clearEffects();
  c.enabled = enabled;
  try { c.mode = EffectMode.valueOf(mode); } catch (IllegalArgumentException ignored) { c.mode = EffectMode.SHAHED; }
  c.sounds = sounds; c.volume = Math.clamp(volume,0,1); c.requireNetherite = netherite; c.starBurst = stars;
  c.shahedPaint = black ? EffectConfig.ShahedPaint.BLACK : EffectConfig.ShahedPaint.GRAY;
  c.targets = java.util.EnumSet.noneOf(EffectConfig.Target.class);
  if(players)c.targets.add(EffectConfig.Target.PLAYERS);
  if(animals)c.targets.add(EffectConfig.Target.ANIMALS);
  if(mobs)c.targets.add(EffectConfig.Target.MOBS);
  c.color = color; c.starColor = starColor;
 }
 public static void stop() { KillEffectClient c=KillEffectClient.getOrCreate(); c.config.enabled=false; c.clearEffects(); }
 public static void trackHit(LivingEntity target) {
  var mc=net.minecraft.client.MinecraftClient.getInstance();
  if (mc.world != null && mc.player != null) KillEffectClient.onDamageEvent(mc.world,target,mc.player);
 }
 public static void preview(LivingEntity target) { KillEffectClient.getOrCreate().preview(target); }
}
