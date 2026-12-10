package dev.wtfpolar.effects.pulse;

import java.util.List;
import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.client.world.ClientWorld;

final class ParticleEffect {
   private static final double FULL_TURN = Math.PI * 2;
   private final Vec3d origin;
   private final double feetOffset;
   private final float height;
   private final double yaw;
   private final EffectMode mode;
   private final DustParticleEffect primary;
   private final DustParticleEffect accent;
   private final float volume;
   private final boolean starBurst;
   private final Random random = new Random();
   private final ShahedFlight shahedFlight;
   private final ShahedScar shahedScar;
   private final boolean shahedFromLeft;
   private final ShahedAudio shahedAudio;
   private final ShahedEmbers shahedEmbers;
   private final LivingEntity hiddenTarget;
   private final long hiddenUntilNanos;
   private final ShahedVisual shahedVisual;
   private final EntityVisual entityVisual;
   private final EnergyVisual energyVisual;
   private final PrisonVisual prisonVisual;
   private int age;
   private final long startedAtNanos;
   private boolean prisonClosed;
   private boolean prisonLanded;
   private boolean throwPuff;
   private boolean loggedRender;

   ParticleEffect(
      ClientWorld level,
      LivingEntity target,
      Vec3d feet,
      Vec3d camera,
      EffectConfig config,
      ShahedSurface surface,
      ShahedGround ground,
      double phase,
      double ambient,
      EntityVisual entityVisual,
      EntitySnapshot shahedModel,
      long startedAtNanos
   ) {
      float height = target.getHeight();
      EntityDimensions standingDimensions = shahedModel == null ? null : target.getDimensions(EntityPose.STANDING);
      this.origin = surface == null ? feet : surface.origin();
      this.feetOffset = feet.y - this.origin.y;
      this.height = Math.max(0.35F, height);
      this.yaw = Math.toRadians(target.getYaw());
      this.mode = config.mode;
      this.primary = GameCompat.dust(config.primaryColor(), 1.1F);
      this.accent = GameCompat.dust(config.accentColor(), 0.9F);
      this.volume = config.sounds ? config.volume : 0.0F;
      this.starBurst = config.starBurst;
      this.shahedFromLeft = this.mode == EffectMode.SHAHED && this.random.nextBoolean();
      this.shahedFlight = this.mode == EffectMode.SHAHED
         ? new ShahedFlight(camera.subtract(this.origin), standingDimensions == null ? height : standingDimensions.height(), this.shahedFromLeft)
         : null;
      ShahedTargetVisual shahedTarget = shahedModel == null
         ? null
         : ShahedTargetVisual.create(shahedModel, feet.subtract(this.origin), this.shahedFlight, standingDimensions.eyeHeight());
      this.shahedScar = ground.contacts().isEmpty() ? null : new ShahedScar(ground.contacts());
      this.hiddenTarget = entityVisual == null && shahedTarget == null ? null : target;
      this.hiddenUntilNanos = this.mode == EffectMode.SHAHED ? 10900000000L : this.mode.durationNanos;
      this.entityVisual = entityVisual;
      this.energyVisual = this.mode != EffectMode.LIGHTNING && this.mode != EffectMode.SHOCKWAVE
         ? null
         : new EnergyVisual(this.mode, this.origin, height, config.primaryColor(), startedAtNanos);
      this.prisonVisual = this.mode == EffectMode.PRISON_REALM ? PrisonVisual.facing(this.origin, camera, height, ambient, startedAtNanos) : null;
      if (this.shahedFlight == null) {
         this.startedAtNanos = startedAtNanos;
         this.shahedVisual = null;
         this.shahedAudio = null;
         this.shahedEmbers = null;
      } else {
         ShahedDebrisTerrain terrain = new ShahedDebrisTerrain(level, this.origin);
         ShahedFlight.Frame impactFrame = this.shahedFlight.frame(1900000000L, phase);
         List<ShahedFragment.Path> debris = ShahedFragment.split(impactFrame, phase, terrain);
         boolean grounded = surface != null && surface.block() != null;
         Vec3d hit = this.shahedFlight.impactPoint();
         Vec3d strikeDirection = this.shahedFlight.retreatDirection();
         ShahedBlast blast = ShahedBlast.create(hit, phase, ambient, grounded, debris, Math.atan2(strikeDirection.z, strikeDirection.x));
         this.startedAtNanos = startedAtNanos;
         this.shahedVisual = new ShahedVisual(
            this.origin,
            this.shahedFlight,
            this.startedAtNanos,
            phase,
            config.shahedPaint == EffectConfig.ShahedPaint.GRAY,
            ambient,
            ground.cells(),
            shahedTarget,
            debris,
            blast
         );
         this.shahedAudio = new ShahedAudio(this.origin, camera, debris, this.volume);
         this.shahedEmbers = new ShahedEmbers(hit, grounded ? terrain : null, phase);
      }
   }

   boolean tick(ClientWorld level) {
      long elapsed = System.nanoTime() - this.startedAtNanos;
      if (elapsed >= this.mode.durationNanos) {
         this.clear(level);
         return true;
      }

      double progress = (double)elapsed / this.mode.durationNanos;
      if (this.age == 0) {
         this.startSound(level);
         if (this.starBurst) {
            this.burst(level, this.accent, this.feetOffset + this.height * 0.55, 28, 0.21);
         }
      }

      switch (this.mode) {
         case LIGHTNING:
            if (this.age == 0) {
               this.burst(level, ParticleTypes.ELECTRIC_SPARK, 0.16, 18, 0.29);
            }
            break;
         case SHOCKWAVE:
            if (this.age == 0) {
               this.burst(level, ParticleTypes.CLOUD, 0.2, 18, 0.23);
            }
            break;
         case SPIRIT:
            this.spirit(level, progress);
            break;
         case BURN:
            this.burn(level, progress);
            break;
         case FREEZE:
            this.freeze(level, progress);
            break;
         case SINGULARITY:
            this.singularity(level, progress);
            break;
         case PRISON_REALM:
            this.prison(level, elapsed * 1.0E-9);
            break;
         case SHAHED:
            this.flyby(level, elapsed);
            break;
         case KNEEL:
            this.kneel(level, progress);
            break;
         case KNOCKOUT:
            this.knockout(level, progress);
            break;
         case THROW:
            this.throwTrail(level, progress);
            break;
         case TELEKINESIS:
            this.telekinesis(level, progress);
      }

      this.age++;
      return false;
   }

   private void spirit(ClientWorld level, double t) {
      double y = this.height * 0.25 + t * 3.5;
      if (this.age % 4 == 0) {
         this.emit(level, ParticleTypes.SOUL, 0.0, y, 0.0, 0.0, 0.07, 0.0);
      }

      this.helix(level, y, 0.55 * (1.0 - t) + 0.12, 0.4, 8);
   }

   private void burn(ClientWorld level, double t) {
      double y = this.height * t;
      this.ring(level, this.primary, y + 0.05, 0.48 * (1.0 - t) + 0.13, 12, t * (Math.PI * 2));

      for (int i = 0; i < 4; i++) {
         this.emit(level, ParticleTypes.FLAME, this.signed(0.45), y + this.signed(0.15), this.signed(0.45), 0.0, 0.07, 0.0);
      }

      if (this.age % 3 == 0) {
         this.emit(level, ParticleTypes.SMOKE, this.signed(0.3), y, this.signed(0.3), 0.0, 0.1, 0.0);
      }
   }

   private void freeze(ClientWorld level, double t) {
      if (this.age % 2 == 0) {
         this.ring(level, this.primary, this.height * (1.0 - t), 0.45 + 0.4 * t, 16, t * Math.PI);
      }

      if (this.age % 7 == 0) {
         this.burst(level, ParticleTypes.SNOWFLAKE, this.height * 0.55, 15, 0.17);
      }
   }

   private void singularity(ClientWorld level, double t) {
      double radius = 1.8 * (1.0 - t) + 0.08;
      this.helix(level, this.height * 0.55, radius, 0.45 * (1.0 - t), 16);
      if (this.age % 5 == 0) {
         this.emit(level, ParticleTypes.REVERSE_PORTAL, 0.0, this.height * 0.55, 0.0, 0.0, 0.08, 0.0);
      }
   }

   private void prison(ClientWorld level, double t) {
      if (!this.prisonClosed && t >= 3.35) {
         this.prisonClosed = true;
         Vec3d camera = GameCompat.camera(MinecraftClient.getInstance());
         float gain = 0.4F + 0.6F * EffectAudio.distanceGain(camera, this.origin, 6.0, 40.0);
         EffectAudio.playUi(customSound("prison_close"), this.volume * gain);
      }

      if (!this.prisonLanded && t >= 4.2) {
         this.prisonLanded = true;
         if (t < 4.45) {
            this.burst(level, ParticleTypes.POOF, 0.08, 18, 0.16);
         }
      }
   }

   private void flyby(ClientWorld level, long elapsedNanos) {
      if (elapsedNanos < 1900000000L) {
         ShahedFlight.Frame frame = this.shahedFlight.frame(elapsedNanos, this.shahedVisual.phase());
         Vec3d forward = frame.forward();
         Vec3d tail = frame.position().add(frame.rotate(new Vec3d(-1.75, -0.08, 0.0)));
         this.emit(
            level, ParticleTypes.SMOKE, tail.x, tail.y, tail.z, -forward.x * 0.04, 0.02, -forward.z * 0.04
         );
      } else {
         double tau = (elapsedNanos - 1900000000L) * 1.0E-9;
         this.shahedAudio.tick(level, tau, this.random);
         this.shahedEmbers
            .tick(
               tau,
               (position, velocity) -> this.emit(
                  level,
                  ParticleTypes.FLAME,
                  position.x,
                  position.y,
                  position.z,
                  velocity.x,
                  velocity.y,
                  velocity.z
               )
            );
         if (this.shahedScar != null) {
            this.shahedScar.tick(level, tau);
         }
      }
   }

   void clear(ClientWorld level) {
      if (this.shahedScar != null) {
         this.shahedScar.clear(level);
      }
   }

   ShahedVisual shahedVisual() {
      return this.shahedVisual;
   }

   EntityVisual entityVisual() {
      return this.entityVisual;
   }

   EnergyVisual energyVisual() {
      return this.energyVisual;
   }

   PrisonVisual prisonVisual() {
      return this.prisonVisual;
   }

   boolean hasVisual() {
      return this.shahedVisual != null || this.entityVisual != null || this.energyVisual != null || this.prisonVisual != null;
   }

   boolean markFirstRender() {
      if (this.loggedRender) {
         return false;
      }

      this.loggedRender = true;
      return true;
   }

   boolean hides(Entity entity, long now) {
      return entity == this.hiddenTarget && now - this.startedAtNanos < this.hiddenUntilNanos;
   }

   private void kneel(ClientWorld level, double t) {
      this.ring(level, this.primary, Math.max(0.12, this.height * (1.0 - t)), 0.46 + 0.14 * t, 12, t);
      if (this.age == 0) {
         this.burst(level, ParticleTypes.CRIT, this.height * 0.6, 12, 0.15);
      }
   }

   private void knockout(ClientWorld level, double t) {
      this.ring(level, this.primary, this.height + 0.35, 0.55 + t * 0.2, 9, t * (Math.PI * 2) * 2.0);
      if (this.age % 5 == 0) {
         this.burst(level, ParticleTypes.CRIT, this.height * 0.8, 10, 0.17);
      }
   }

   private void throwTrail(ClientWorld level, double t) {
      double distance = 3.6 * t;
      double y = this.height * 0.5 + 1.7 * Math.sin(Math.PI * t);

      for (int i = 0; i < 5; i++) {
         this.point(
            level, this.primary, Math.sin(this.yaw) * distance + this.signed(0.2), y + this.signed(0.2), -Math.cos(this.yaw) * distance + this.signed(0.2)
         );
      }

      if (t >= 0.9 && !this.throwPuff) {
         this.throwPuff = true;
         this.emit(level, ParticleTypes.POOF, Math.sin(this.yaw) * distance, y, -Math.cos(this.yaw) * distance, 0.0, 0.1, 0.0);
      }
   }

   private void telekinesis(ClientWorld level, double t) {
      double y = 0.18 + 2.7 * Math.sin(Math.PI * t);
      this.helix(level, y, 0.7 - t * 0.4, 0.68, 14);
      if (this.age % 7 == 0) {
         this.burst(level, ParticleTypes.WITCH, y, 8, 0.12);
      }
   }

   private void helix(ClientWorld level, double y, double radius, double rise, int points) {
      for (int i = 0; i < points; i++) {
         double angle = (Math.PI * 2) * i / points + this.age * 0.32;
         this.point(level, this.primary, Math.cos(angle) * radius, y + rise * i / points, Math.sin(angle) * radius);
      }
   }

   private void ring(ClientWorld level, net.minecraft.particle.ParticleEffect type, double y, double radius, int points, double angleOffset) {
      for (int i = 0; i < points; i++) {
         double angle = angleOffset + (Math.PI * 2) * i / points;
         this.point(level, type, Math.cos(angle) * radius, y, Math.sin(angle) * radius);
      }
   }

   private void burst(ClientWorld level, net.minecraft.particle.ParticleEffect type, double y, int count, double speed) {
      for (int i = 0; i < count; i++) {
         double angle = this.random.nextDouble() * (Math.PI * 2);
         this.emit(
            level,
            type,
            this.signed(0.24),
            y + this.signed(0.17),
            this.signed(0.24),
            Math.cos(angle) * speed,
            this.random.nextDouble() * speed + 0.03,
            Math.sin(angle) * speed
         );
      }
   }

   private void point(ClientWorld level, net.minecraft.particle.ParticleEffect particle, double x, double y, double z) {
      this.emit(level, particle, x, y, z, 0.0, 0.0, 0.0);
   }

   private void emit(ClientWorld level, net.minecraft.particle.ParticleEffect particle, double x, double y, double z, double dx, double dy, double dz) {
      level.addParticleClient(particle, this.origin.x + x, this.origin.y + y, this.origin.z + z, dx, dy, dz);
   }

   private double signed(double bound) {
      return (this.random.nextDouble() * 2.0 - 1.0) * bound;
   }

   private void startSound(ClientWorld level) {
      switch (this.mode) {
         case LIGHTNING:
            this.sound(level, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 3.0F, 1.2F);
            break;
         case SHOCKWAVE:
            this.sound(level, (SoundEvent)SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.MASTER, 3.0F, 1.5F);
            break;
         case SPIRIT:
            this.sound(level, (SoundEvent)SoundEvents.PARTICLE_SOUL_ESCAPE.value(), SoundCategory.PLAYERS, 2.0F, 0.7F);
            break;
         case BURN:
            this.sound(level, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 1.0F, 0.75F);
            break;
         case FREEZE:
            this.sound(level, SoundEvents.ENTITY_PLAYER_HURT_FREEZE, SoundCategory.PLAYERS, 1.2F, 0.7F);
            break;
         case SINGULARITY:
            this.sound(level, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.PLAYERS, 1.2F, 0.6F);
            break;
         case PRISON_REALM:
            EffectAudio.playUi(customSound("prison_open"), this.volume);
            break;
         case SHAHED:
            this.shahedAudio.flyby(customSound(this.shahedFromLeft ? "shahed_left" : "shahed_right"));
            break;
         case KNEEL:
         case KNOCKOUT:
         case THROW:
            this.sound(level, customSound("sever"), 1.0F);
            break;
         case TELEKINESIS:
            this.sound(level, (SoundEvent)SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), 1.3F);
      }
   }

   private void sound(ClientWorld level, SoundEvent event, float pitch) {
      this.sound(level, event, SoundCategory.PLAYERS, 1.0F, pitch);
   }

   private void sound(ClientWorld level, SoundEvent event, SoundCategory source, float gain, float pitch) {
      if (this.volume > 0.0F) {
         level.playSoundClient(this.origin.x, this.origin.y, this.origin.z, event, source, this.volume * gain, pitch, false);
      }
   }

   private static SoundEvent customSound(String name) {
      return GameCompat.customSound("kill." + name);
   }
}
