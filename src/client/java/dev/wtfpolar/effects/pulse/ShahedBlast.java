package dev.wtfpolar.effects.pulse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack.Entry;

final class ShahedBlast {
   static final double DURATION = 2.3000000000000003;
   static final String ATLAS = "killeffect_java:textures/effect/shahed_blast.png";
   private static final Vec3d UP = new Vec3d(0.0, 1.0, 0.0);
   private static final int FULL_BRIGHT = 15728880;
   private final List<ShahedBlast.Puff> puffs;
   private final List<ShahedBlast.Puff> groundJets;
   private final List<ShahedBlast.Puff> contactSparks;
   private final List<ShahedBlast.Smoke> smoke;
   private final ShahedVolume centralVolume;
   private final Vec3d wind;
   private final double ambient;
   private final boolean grounded;

   private ShahedBlast(
      List<ShahedBlast.Puff> puffs,
      List<ShahedBlast.Puff> groundJets,
      List<ShahedBlast.Puff> contactSparks,
      List<ShahedBlast.Smoke> smoke,
      ShahedVolume centralVolume,
      Vec3d wind,
      double ambient,
      boolean grounded
   ) {
      this.puffs = List.copyOf(puffs);
      this.groundJets = List.copyOf(groundJets);
      this.contactSparks = List.copyOf(contactSparks);
      this.smoke = List.copyOf(smoke);
      this.centralVolume = centralVolume;
      this.wind = wind;
      this.ambient = ambient;
      this.grounded = grounded;
   }

   static ShahedBlast create(Vec3d hit, double phase, double ambient, boolean grounded, List<ShahedFragment.Path> debris) {
      return create(hit, phase, ambient, grounded, debris, phase);
   }

   static ShahedBlast create(Vec3d hit, double phase, double ambient, boolean grounded, List<ShahedFragment.Path> debris, double heading) {
      Random rng = new Random(Double.doubleToLongBits(phase));
      Random rigRandom = new Random(Double.doubleToLongBits(phase));
      ArrayList<ShahedBlast.Puff> puffs = new ArrayList<>(96);
      Vec3d base = grounded ? Vec3d.ZERO : hit.add(0.0, -0.65, 0.0);
      List<ShahedBlast.Puff> groundJets = groundJets(heading, rigRandom, grounded);
      double windAngle = heading + (rigRandom.nextBoolean() ? 1 : -1) * (0.9F + 0.6F * rigRandom.nextFloat());
      Vec3d drift = radial(windAngle).multiply(0.45F + 0.3F * rigRandom.nextFloat());
      puffs.add(new ShahedBlast.Puff(3, 0, hit, Vec3d.ZERO, 0.0, 0.0, 0.0, 0.15, 0.18, 1.68, 0.9, 0.96, 0.0, 0.0));
      puffs.add(new ShahedBlast.Puff(1, 0, hit, new Vec3d(0.0, 0.7, 0.0), 2.1, 0.0, 0.0, 0.44, 0.25, 1.56, 0.88, 0.96, -0.2, 0.5));

      for (int i = 0; i < 9; i++) {
         Vec3d direction = radial(phase + i * (Math.PI * 2) / 9.0 + signed(rng, 0.21));
         Vec3d center = base.add(direction.multiply(0.18)).add(0.0, 0.38 + rng.nextDouble() * 0.38, 0.0);
         double delay = 0.018 + rng.nextDouble() * 0.056;
         Vec3d travel = direction.multiply(4.2 + rng.nextDouble() * 2.4).add(0.0, 0.8 + rng.nextDouble() * 1.8, 0.0);
         puffs.add(
            new ShahedBlast.Puff(
               0,
               i % 4,
               center,
               travel,
               3.3,
               0.0,
               delay,
               1.25 + rng.nextDouble() * 0.75,
               0.25,
               0.95 + rng.nextDouble() * 0.55,
               0.82,
               0.62,
               signed(rng, 0.64),
               signed(rng, 0.84)
            )
         );
         if (i % 2 == 0) {
            puffs.add(
               new ShahedBlast.Puff(
                  1,
                  1 + i / 2 % 3,
                  center.add(0.0, 0.28, 0.0),
                  travel.multiply(0.65),
                  3.1,
                  0.0,
                  delay + 0.02,
                  0.44 + rng.nextDouble() * 0.4,
                  0.2,
                  0.78 + rng.nextDouble() * 0.46,
                  0.95,
                  0.78,
                  signed(rng, 0.58),
                  signed(rng, 0.72)
               )
            );
         }
      }

      for (int i = 0; i < 24; i++) {
         Vec3d direction = radial(rng.nextDouble() * (Math.PI * 2));
         Vec3d speed = direction.multiply(2.5 + rng.nextDouble() * 5.5).add(0.0, 1.2 + rng.nextDouble() * 4.3, 0.0);
         puffs.add(
            new ShahedBlast.Puff(
               3,
               1,
               hit.add(direction.multiply(0.18)),
               speed,
               0.68,
               6.9,
               rng.nextDouble() * 0.21,
               0.42 + rng.nextDouble() * 0.48,
               0.033,
               0.022 + rng.nextDouble() * 0.04,
               2.4,
               0.85,
               signed(rng, 1.25),
               signed(rng, 2.2)
            )
         );
      }

      ArrayList<ShahedBlast.Smoke> smoke = new ArrayList<>();
      if (grounded) {
         for (int i = 0; i < 24; i++) {
            Vec3d basePoint = radial(phase + i * 2.4).multiply(0.08 + rng.nextDouble() * 0.14).add(0.0, 0.14, 0.0);
            smoke.add(
               new ShahedBlast.Smoke(
                  i % 4,
                  basePoint,
                  0.55 + i * 0.32 + rng.nextDouble() * 0.07,
                  2.9 + rng.nextDouble() * 0.85,
                  0.73 + rng.nextDouble() * 0.29,
                  0.92 + rng.nextDouble() * 0.26,
                  0.43 + rng.nextDouble() * 0.15,
                  phase + i * 2.4,
                  true
               )
            );
         }
      }

      for (ShahedFragment.Path piece : debris) {
         if (piece.piece() < 4) {
            ShahedDebris.Track track = piece.track();
            ShahedDebris.Contact contact = track.firstContact();
            if (contact != null) {
               double start = contact.time() + 0.1 + 0.15 * piece.piece();

               for (double delay = start; delay < 6.9; delay += 0.63 + rng.nextDouble() * 0.31) {
                  ShahedDebris.Pose pose = track.at(delay);
                  if (pose == null) {
                     break;
                  }

                  smoke.add(
                     new ShahedBlast.Smoke(
                        rng.nextInt(4),
                        pose.center().add(0.0, 0.19, 0.0),
                        delay,
                        1.9 + rng.nextDouble() * 0.72,
                        0.44 + rng.nextDouble() * 0.21,
                        0.56 + rng.nextDouble() * 0.19,
                        0.27 + rng.nextDouble() * 0.16,
                        rng.nextDouble() * (Math.PI * 2),
                        false
                     )
                  );
               }
            }
         }
      }

      List<Vec3d> jetTips = groundJets.stream().map(jet -> jet.velocity).toList();
      ShahedVolume volume = new ShahedVolume(base, phase / (Math.PI * 2), ambient, grounded, drift, jetTips);
      return new ShahedBlast(puffs, groundJets, contactSparks(debris, rng), smoke, volume, drift, ambient, grounded);
   }

   private static List<ShahedBlast.Puff> groundJets(double phase, Random rng, boolean grounded) {
      if (!grounded) {
         return List.of();
      }

      ArrayList<ShahedBlast.Puff> jets = new ArrayList<>(8);

      for (int i = 0; i < 8; i++) {
         double angle = phase + ((i + 0.5F) * 0.125F - 0.5F) * 3.8F + (rng.nextFloat() - 0.5F) * 0.35F;
         double elevation = 0.55F + rng.nextFloat() * 0.65F;
         double speed = 5.5F + rng.nextFloat() * 3.0F;
         double strength = (speed - 5.5) / 3.0;
         Vec3d center = Vec3d.ZERO;
         Vec3d velocity = radial(angle).multiply(Math.cos(elevation) * speed).add(0.0, Math.sin(elevation) * speed, 0.0);
         jets.add(
            new ShahedBlast.Puff(
               0,
               i % 4,
               center,
               velocity,
               0.74,
               8.5,
               0.012 + 0.045 * rng.nextDouble(),
               0.82 + 0.24 * strength,
               0.12,
               0.34 + 0.14 * strength,
               2.8,
               0.42 + 0.14 * strength,
               angle,
               signed(rng, 0.2)
            )
         );
      }

      return jets;
   }

   int groundJetCount() {
      return this.groundJets.size();
   }

   ShahedVolume.FireParameters fireParameters(Vec3d cameraLocal, double tau) {
      return this.centralVolume.fireParameters(cameraLocal, tau);
   }

   private static List<ShahedBlast.Puff> contactSparks(List<ShahedFragment.Path> debris, Random rng) {
      ArrayList<ShahedBlast.Puff> sparks = new ArrayList<>();

      for (ShahedFragment.Contact contact : ShahedFragment.contacts(debris)) {
         ShahedDebris.Contact hit = contact.hit();
         double strength = Math.clamp(hit.speed() / 12.0, 0.0, 1.0);
         int count = contact.piece() >= 4 ? 2 : 4;

         for (int i = 0; i < count; i++) {
            Vec3d direction = radial(rng.nextDouble() * (Math.PI * 2));
            Vec3d travel = direction.multiply(0.4 + strength * rng.nextDouble()).add(0.0, 0.85 + strength * 1.5, 0.0);
            sparks.add(
               new ShahedBlast.Puff(
                  3,
                  1,
                  hit.point().add(0.0, 0.035, 0.0),
                  travel,
                  0.8,
                  5.0,
                  hit.time(),
                  0.14 + rng.nextDouble() * 0.13,
                  0.035,
                  0.016,
                  1.8,
                  0.4 + 0.5 * strength,
                  signed(rng, 1.0),
                  signed(rng, 4.0)
               )
            );
         }
      }

      return sparks;
   }

   void submit(EffectRenderContext context, Vec3d cameraLocal, double tau) {
      List<ShahedBlast.Card> cards = this.rendererCards(cameraLocal, tau, !GameCompat.shahedGpuBlast());
      if (!cards.isEmpty()) {
         context.submitTexture("killeffect_java:textures/effect/shahed_blast.png", (pose, out) -> {
            for (ShahedBlast.Card card : cards) {
               card.draw(pose, out);
            }
         });
      }
   }

   List<ShahedBlast.Card> rendererCards(Vec3d cameraLocal, double tau, boolean centralAccents) {
      if (!(tau < 0.0) && !(tau >= 9.0)) {
         ArrayList<ShahedBlast.Card> cards = new ArrayList<>(tau < 2.3000000000000003 ? this.puffs.size() + 96 : 32);
         if (centralAccents && tau < 2.3000000000000003) {
            double opacity = 1.0 - ShahedTiming.smooth(2.04, 2.3000000000000003, tau);
            this.addPuffCards(cards, this.puffs, cameraLocal, tau, opacity, this.grounded);
            this.addLegacyVolumeCards(cards, cameraLocal, tau);
         }

         this.addPuffCards(cards, this.contactSparks, cameraLocal, tau, ShahedTiming.smokeFade(tau), false);
         this.addSmokeCards(cards, cameraLocal, tau);
         cards.sort(Comparator.comparingDouble(ShahedBlast.Card::distance).reversed());
         return cards;
      } else {
         return List.of();
      }
   }

   private void addLegacyVolumeCards(List<ShahedBlast.Card> cards, Vec3d cameraLocal, double tau) {
      ShahedVolume.FireParameters p = this.centralVolume.fireParameters(cameraLocal, tau);
      double hot = Math.max(p.domeFire(), p.puffFire());
      double fireAlpha = Math.clamp(0.16 + 0.14 * hot, 0.0, 0.46);
      double smokeAlpha = Math.clamp(0.06 + 0.12 * (p.domeDensity() + p.puffDensity()), 0.0, 0.34);
      this.addVolumeBlob(cards, cameraLocal, p.domeCenter(), p.domeRadius(), p.domeDensity(), hot > 0.16 ? 1 : 0, fireAlpha, 10, 0.44, true, tau * 0.8);
      this.addVolumeBlob(
         cards, cameraLocal, p.puffCenter(), p.puffRadius(), p.puffDensity(), p.puffFire() > 0.08 ? 1 : 2, smokeAlpha, 8, 0.52, false, tau * -0.6
      );
      if (p.grounded()) {
         this.addDustCurtain(cards, cameraLocal, p, tau);
         this.addJetCards(cards, cameraLocal, p, tau);
      }

      if (p.column() > 0.01) {
         this.addColumnCards(cards, cameraLocal, p, tau);
      }
   }

   private void addVolumeBlob(
      List<ShahedBlast.Card> cards,
      Vec3d cameraLocal,
      Vec3d center,
      double radius,
      double density,
      int row,
      double opacity,
      int count,
      double spread,
      boolean clipAtGround,
      double spin
   ) {
      if (!(density <= 0.001) && !(radius <= 0.001)) {
         double strength = Math.clamp(density * opacity, 0.0, 0.62);

         for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2) * i / count + spin;
            double ring = 0.22 + 0.58 * (i % 3 / 2.0);
            Vec3d point = center.add(
               new Vec3d(Math.cos(angle) * radius * spread * ring, (i % 4 - 1.5) * radius * 0.16, Math.sin(angle) * radius * spread * ring)
            );
            Vec3d eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (!(distance < 1.0E-4)) {
               double alpha = strength * (0.72 + 0.28 * (1.0 - i % 4 / 4.0));
               addCard(
                  cards,
                  row,
                  (i * 3 + row) % 4,
                  point,
                  eye.multiply(1.0 / distance),
                  distance,
                  radius * (0.52 + 0.18 * (i % 3)),
                  0.82 + 0.24 * (i % 2),
                  angle,
                  ShahedVisual.channel(alpha) << 24 | ShahedVisual.rgb(1.0, 1.0, 1.0),
                  clipAtGround
               );
            }
         }
      }
   }

   private void addDustCurtain(List<ShahedBlast.Card> cards, Vec3d cameraLocal, ShahedVolume.FireParameters p, double tau) {
      double density = p.surgeDensity();
      if (!(density <= 0.001)) {
         int count = 18;
         double radius = Math.max(0.4, p.surgeFront());

         for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2) * i / count + p.seed() * 2.1;
            double r = radius + (i % 3 - 1) * p.surgeWidth() * 0.35;
            Vec3d point = p.crater().add(new Vec3d(Math.cos(angle) * r, p.surgeHeight() * (0.18 + i % 4 * 0.16), Math.sin(angle) * r));
            Vec3d eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (!(distance < 1.0E-4)) {
               int alpha = ShahedVisual.channel(Math.clamp(density * 0.18, 0.0, 0.28));
               addCard(
                  cards,
                  (i & 1) == 0 ? 0 : 2,
                  i * 5 % 4,
                  point,
                  eye.multiply(1.0 / distance),
                  distance,
                  0.48 + p.surgeWidth() * 0.38,
                  0.72 + (i & 1) * 0.2,
                  angle + tau,
                  alpha << 24 | ShahedVisual.rgb(0.9, 0.84, 0.72),
                  true
               );
            }
         }
      }
   }

   private void addJetCards(List<ShahedBlast.Card> cards, Vec3d cameraLocal, ShahedVolume.FireParameters p, double tau) {
      if (!(p.jetDensity() <= 0.001)) {
         for (int i = 0; i < p.jetTips().length; i++) {
            Vec3d start = p.crater();
            Vec3d end = p.jetTips()[i];
            Vec3d point = start.lerp(end, 0.52);
            Vec3d eye = cameraLocal.subtract(point);
            double distance = eye.length();
            if (!(distance < 1.0E-4)) {
               double length = start.distanceTo(end);
               int alpha = ShahedVisual.channel(Math.clamp(p.jetDensity() * 0.11, 0.0, 0.3));
               addCard(
                  cards,
                  (i & 1) == 0 ? 0 : 1,
                  i % 4,
                  point,
                  eye.multiply(1.0 / distance),
                  distance,
                  Math.max(0.18, length * 0.22),
                  2.8,
                  tau * 2.0 + i,
                  alpha << 24 | ShahedVisual.rgb(1.0, 0.86, 0.65),
                  false
               );
            }
         }
      }
   }

   private void addColumnCards(List<ShahedBlast.Card> cards, Vec3d cameraLocal, ShahedVolume.FireParameters p, double tau) {
      int count = 7;

      for (int i = 0; i < count; i++) {
         double y = p.crater().y + p.surgeHeight() * 0.45 + i * 0.42;
         Vec3d point = p.crater()
            .add(p.wind().multiply(y - p.crater().y).multiply(0.55))
            .add(0.0, y - p.crater().y, 0.0);
         Vec3d eye = cameraLocal.subtract(point);
         double distance = eye.length();
         if (!(distance < 1.0E-4)) {
            int alpha = ShahedVisual.channel(Math.clamp(p.column() * 0.12, 0.0, 0.2) * (1.0 - i / 10.0));
            addCard(
               cards,
               2,
               (i + 1) % 4,
               point,
               eye.multiply(1.0 / distance),
               distance,
               0.42 + i * 0.055,
               1.5,
               tau + i * 0.7,
               alpha << 24 | ShahedVisual.rgb(0.62, 0.62, 0.58),
               false
            );
         }
      }
   }

   List<ShahedBlast.Card> cards(Vec3d cameraLocal, double tau) {
      return this.cards(cameraLocal, tau, true);
   }

   private List<ShahedBlast.Card> cards(Vec3d cameraLocal, double tau, boolean centralAccents) {
      if (!(tau < 0.0) && !(tau >= 9.0)) {
         ArrayList<ShahedBlast.Card> cards = new ArrayList<>(tau < 2.3000000000000003 ? this.puffs.size() + 12 : 16);
         if (centralAccents && tau < 2.3000000000000003) {
            double opacity = 1.0 - ShahedTiming.smooth(2.04, 2.3000000000000003, tau);
            this.addPuffCards(cards, this.puffs, cameraLocal, tau, opacity, this.grounded);
         }

         this.addPuffCards(cards, this.contactSparks, cameraLocal, tau, ShahedTiming.smokeFade(tau), false);
         this.addSmokeCards(cards, cameraLocal, tau);
         cards.sort(Comparator.comparingDouble(ShahedBlast.Card::distance).reversed());
         return cards;
      } else {
         return List.of();
      }
   }

   private void addPuffCards(
      List<ShahedBlast.Card> cards, List<ShahedBlast.Puff> effects, Vec3d cameraLocal, double tau, double opacity, boolean clipAtGround
   ) {
      for (ShahedBlast.Puff puff : effects) {
         double age = tau - puff.delay;
         if (!(age < 0.0) && !(age >= puff.life)) {
            double t = age / puff.life;
            double travel = puff.drag == 0.0 ? age : -Math.expm1(-puff.drag * age) / puff.drag;
            Vec3d center = puff.center.add(puff.velocity.multiply(travel)).add(0.0, -0.5 * puff.gravity * age * age, 0.0);
            if (!clipAtGround || !(center.y < 0.0)) {
               Vec3d eye = cameraLocal.subtract(center);
               double distance = eye.length();
               if (!(distance < 1.0E-4)) {
                  double near = ShahedTiming.smooth(0.35, puff.row == 3 && puff.col == 0 ? 2.0 : 1.25, distance);
                  double fade = 1.0 - ShahedTiming.smooth(puff.row == 3 ? 0.18 : 0.22, 1.0, t);
                  double appear = puff.row == 3 && puff.col == 0 ? 1.0 : ShahedTiming.smooth(0.0, 0.075, age);
                  int alpha = ShahedVisual.channel(puff.opacity * near * appear * fade * opacity);
                  if (alpha > 1) {
                     double radius = puff.from + (puff.to - puff.from) * Math.pow(t, 0.48);
                     double brightness = puff.row != 1 && puff.row != 3 ? 0.49 + 0.51 * this.ambient : 1.0;
                     int rgb = ShahedVisual.rgb(brightness, brightness, brightness);
                     addCard(
                        cards,
                        puff.row,
                        puff.col,
                        center,
                        eye.multiply(1.0 / distance),
                        distance,
                        radius,
                        puff.aspect,
                        puff.roll + puff.spin * age,
                        alpha << 24 | rgb,
                        clipAtGround
                     );
                  }
               }
            }
         }
      }
   }

   private void addSmokeCards(List<ShahedBlast.Card> cards, Vec3d cameraLocal, double tau) {
      double sceneOpacity = ShahedTiming.smokeFade(tau);

      for (ShahedBlast.Smoke wisp : this.smoke) {
         double age = tau - wisp.delay;
         if (!(age <= 0.0) && !(age >= wisp.life)) {
            double t = age / wisp.life;
            double rise = age * wisp.speed * (1.0 - 0.24 * t);
            double curl = wisp.swirl + age * 0.95;
            Vec3d center = wisp.base
               .add(this.wind.multiply(0.8 * rise))
               .add(radial(curl).multiply(0.15 * rise))
               .add(0.0, rise, 0.0);
            Vec3d eye = cameraLocal.subtract(center);
            double distance = eye.length();
            double near = ShahedTiming.smooth(0.35, 1.25, distance);
            double lifeOpacity = ShahedTiming.smooth(0.0, 0.32, age) * (1.0 - ShahedTiming.smooth(0.32, 1.0, t));
            int alpha = ShahedVisual.channel(wisp.opacity * near * lifeOpacity * sceneOpacity);
            if (alpha > 1) {
               double radius = (0.25 + 0.14 * rise + 0.17 * Math.sqrt(t)) * wisp.width;
               double shade = (0.58 + 0.42 * this.ambient) * (0.87 + 0.13 * t);
               int color = alpha << 24 | ShahedVisual.rgb(shade, shade, shade);
               addCard(
                  cards,
                  2,
                  wisp.tile,
                  center,
                  eye.multiply(1.0 / distance),
                  distance,
                  radius,
                  wisp.crater ? 1.45 : 1.2,
                  0.46 * Math.sin(curl),
                  color,
                  wisp.crater
               );
            }
         }
      }
   }

   private static void addCard(
      List<ShahedBlast.Card> cards,
      int row,
      int col,
      Vec3d center,
      Vec3d face,
      double distance,
      double radius,
      double aspect,
      double roll,
      int color,
      boolean clipAtGround
   ) {
      Vec3d right = UP.crossProduct(face).normalize();
      if (right.lengthSquared() < 1.0E-6) {
         right = new Vec3d(1.0, 0.0, 0.0);
      }

      Vec3d up = face.crossProduct(right).normalize();
      double sin = Math.sin(roll);
      double cos = Math.cos(roll);
      Vec3d r = right.multiply(cos * radius).add(up.multiply(sin * radius));
      Vec3d u = up.multiply(cos * radius * aspect).subtract(right.multiply(sin * radius * aspect));
      float x = col * 0.25F + 0.001953125F;
      float y = row * 0.25F + 0.001953125F;
      float size = 0.24609375F;
      ShahedBlast.Vertex[] quad = new ShahedBlast.Vertex[]{
         new ShahedBlast.Vertex(center.subtract(r).subtract(u), x, y + size),
         new ShahedBlast.Vertex(center.add(r).subtract(u), x + size, y + size),
         new ShahedBlast.Vertex(center.add(r).add(u), x + size, y),
         new ShahedBlast.Vertex(center.subtract(r).add(u), x, y)
      };
      List<ShahedBlast.Vertex> polygon = clipAtGround ? clip(quad) : List.of(quad);
      if (polygon.size() >= 3) {
         cards.add(new ShahedBlast.Card(polygon, face, color, distance));
      }
   }

   private static List<ShahedBlast.Vertex> clip(ShahedBlast.Vertex[] quad) {
      double floor = 0.025;
      List<ShahedBlast.Vertex> result = new ArrayList<>(5);
      ShahedBlast.Vertex from = quad[3];

      for (ShahedBlast.Vertex to : quad) {
         boolean a = from.pos.y >= floor;
         boolean b = to.pos.y >= floor;
         if (a != b) {
            double t = (floor - from.pos.y) / (to.pos.y - from.pos.y);
            result.add(new ShahedBlast.Vertex(from.pos.lerp(to.pos, t), (float)(from.u + (to.u - from.u) * t), (float)(from.v + (to.v - from.v) * t)));
         }

         if (b) {
            result.add(to);
         }

         from = to;
      }

      return result;
   }

   private static Vec3d radial(double angle) {
      return new Vec3d(Math.cos(angle), 0.0, Math.sin(angle));
   }

   private static double signed(Random rng, double amount) {
      return (rng.nextDouble() * 2.0 - 1.0) * amount;
   }

   record Card(List<ShahedBlast.Vertex> polygon, Vec3d face, int color, double distance) {
      void draw(Entry pose, VertexConsumer out) {
         if (this.polygon.size() == 4) {
            for (ShahedBlast.Vertex v : this.polygon) {
               this.vertex(pose, out, v);
            }
         } else {
            for (int i = 1; i < this.polygon.size() - 1; i++) {
               this.vertex(pose, out, this.polygon.getFirst());
               this.vertex(pose, out, this.polygon.get(i));
               this.vertex(pose, out, this.polygon.get(i + 1));
               this.vertex(pose, out, this.polygon.get(i + 1));
            }
         }
      }

      private void vertex(Entry pose, VertexConsumer out, ShahedBlast.Vertex v) {
         out.vertex(pose, (float)v.pos.x, (float)v.pos.y, (float)v.pos.z)
            .color(this.color)
            .texture(v.u, v.v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(pose, (float)this.face.x, (float)this.face.y, (float)this.face.z);
      }
   }

   private record Puff(
      int row,
      int col,
      Vec3d center,
      Vec3d velocity,
      double drag,
      double gravity,
      double delay,
      double life,
      double from,
      double to,
      double aspect,
      double opacity,
      double roll,
      double spin
   ) {
   }

   private record Smoke(int tile, Vec3d base, double delay, double life, double speed, double width, double opacity, double swirl, boolean crater) {
   }

   record Vertex(Vec3d pos, float u, float v) {
   }
}
