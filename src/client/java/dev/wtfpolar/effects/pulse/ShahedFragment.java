package dev.wtfpolar.effects.pulse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import net.minecraft.util.math.Vec3d;

record ShahedFragment(ShahedFlight.Frame frame, Vec3d pivot, Vec3d position, ShahedDebris.Rotation rotation) {
   static List<ShahedFragment.Path> split(ShahedFlight.Frame frame, double phase, ShahedDebris.Terrain terrain) {
      List<ShahedFragment.Path> paths = new ArrayList<>(11);
      Random random = new Random(Double.doubleToLongBits(phase));

      for (int piece = 1; piece < 12; piece++) {
         ShahedMesh.Piece mesh = ShahedMesh.detached(piece, phase / (Math.PI * 2));
         Vec3d start = frame.position().add(frame.rotate(mesh.pivot()));
         Vec3d velocity;
         Vec3d axis;
         double spin;
         double gravity;
         if (piece >= 4) {
            double direction = (Math.PI * 2) * random.nextDouble();
            double speed = 5.0F + 7.0F * random.nextFloat();
            velocity = new Vec3d(speed * Math.cos(direction), 4.0F + 7.0F * random.nextFloat(), speed * Math.sin(direction));
            axis = new Vec3d(Math.sin(direction), random.nextDouble() - 0.5, -Math.cos(direction)).normalize();
            spin = 12.0 + 18.0 * random.nextDouble();
            gravity = 18.0;
         } else {
            int side = piece == 1 ? -1 : (piece == 2 ? 1 : 0);
            Vec3d travel = frame.side()
               .multiply(side * 3.0 + 0.35 * Math.cos(phase + piece))
               .add(frame.forward().multiply(side == 0 ? -2.8 : 1.9));
            axis = frame.rotate(new Vec3d(0.8, 0.4 * side, 0.5)).normalize();
            velocity = new Vec3d(travel.x, 2.8 + 0.6 * Math.sin(phase + piece * 2.31), travel.z);
            spin = 4.4 + 0.9 * piece;
            gravity = 9.0;
         }

         List<Vec3d> hull = probes(mesh, piece >= 4).stream().map(point -> frame.rotate(point.subtract(mesh.pivot()))).toList();
         ShahedDebris.Track track = ShahedDebris.simulate(terrain, start, velocity, axis, spin, gravity, 9.0, hull);
         paths.add(new ShahedFragment.Path(piece, frame, mesh, axis, track));
      }

      return List.copyOf(paths);
   }

   private static List<Vec3d> probes(ShahedMesh.Piece mesh, boolean shard) {
      LinkedHashSet<Vec3d> unique = new LinkedHashSet<>();

      for (ShahedMesh.Face face : mesh.faces()) {
         unique.add(face.a());
         unique.add(face.b());
         unique.add(face.c());
         unique.add(face.d());
      }

      ArrayList<Vec3d> vertices = new ArrayList<>(unique);
      if (shard) {
         return vertices;
      }

      LinkedHashSet<Vec3d> probes = new LinkedHashSet<>();

      for (int x = -1; x <= 1; x++) {
         for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
               if ((x | y | z) != 0) {
                  Vec3d axis = new Vec3d(x, y, z);
                  Vec3d extreme = vertices.getFirst();

                  for (Vec3d v : vertices) {
                     if (v.dotProduct(axis) > extreme.dotProduct(axis)) {
                        extreme = v;
                     }
                  }

                  probes.add(extreme);
               }
            }
         }
      }

      ShahedMesh.Face lower = null;
      ShahedMesh.Face upper = null;
      Vec3d center = Vec3d.ZERO;

      for (Vec3d p : probes) {
         center = center.add(p);
      }

      center = center.multiply(1.0 / probes.size());
      double upperDist = Double.POSITIVE_INFINITY;
      double lowerDist = Double.POSITIVE_INFINITY;

      for (ShahedMesh.Face face : mesh.faces()) {
         double dist = face.center().squaredDistanceTo(center);
         if (face.normal().y < -0.15 && dist < lowerDist) {
            lower = face;
            lowerDist = dist;
         }

         if (face.normal().y > 0.15 && dist < upperDist) {
            upper = face;
            upperDist = dist;
         }
      }

      if (lower != null) {
         probes.add(lower.center());
      }

      if (upper != null) {
         probes.add(upper.center());
      }

      return List.copyOf(probes);
   }

   Vec3d transform(Vec3d vertex) {
      return this.position.add(this.rotate(vertex.subtract(this.pivot)));
   }

   Vec3d rotate(Vec3d vector) {
      return this.rotation.apply(this.frame.rotate(vector));
   }

   static List<ShahedFragment.Contact> contacts(List<ShahedFragment.Path> paths) {
      return paths.stream()
         .filter(path -> path.track.firstContact() != null)
         .map(path -> new ShahedFragment.Contact(path.piece, path.track.firstContact()))
         .sorted(Comparator.<ShahedFragment.Contact>comparingDouble(hit -> hit.hit.time()).thenComparingInt(ShahedFragment.Contact::piece))
         .toList();
   }

   record Contact(int piece, ShahedDebris.Contact hit) {
   }

   record Path(int piece, ShahedFlight.Frame frame, ShahedMesh.Piece mesh, Vec3d axis, ShahedDebris.Track track) {
      ShahedFragment at(double tau) {
         ShahedDebris.Pose pose = this.track.at(tau);
         return pose == null ? null : new ShahedFragment(this.frame, this.mesh.pivot(), pose.center(), new ShahedDebris.Rotation(this.axis, pose.angle()));
      }
   }
}
