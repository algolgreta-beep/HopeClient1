package dev.wtfpolar.effects.pulse;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.math.Vec3d;

final class ShahedMesh {
   static final double PROP_X = -1.79;
   static final double PROP_RADIUS = 0.39;
   static final double PROP_HUB = 0.075;
   static final double CUT_Z = 0.8;
   static final double CUT_X = -1.1;
   static final int FIRST_SHARD = 4;
   static final int PIECE_COUNT = 12;
   private static final double[] BODY_STATIONS = new double[]{
      -1.66F,
      -1.58F,
      -1.5,
      -1.4F,
      -1.3F,
      -1.2F,
      -1.1F,
      -1.0,
      -0.9F,
      -0.55F,
      -0.2F,
      0.2F,
      0.55F,
      0.9F,
      1.27F,
      1.33F,
      1.41F,
      1.49F,
      1.56F,
      1.62F,
      1.67F,
      1.7F,
      1.715F,
      1.72F
   };
   private static final double[] WING_STATIONS = cosineRange(16);
   private static final int BODY_SIDES = 32;
   private static final int WING_CHORD_STEPS = 14;
   static final List<ShahedMesh.Face> AIRFRAME = airframe();
   private static final List<ShahedMesh.Piece> SHARDS = shards();

   private ShahedMesh() {
   }

   private static List<ShahedMesh.Face> airframe() {
      List<ShahedMesh.Face> faces = new ArrayList<>();

      for (int i = 1; i < BODY_STATIONS.length; i++) {
         for (int j = 0; j < 32; j++) {
            double a = (Math.PI * 2) * j / 32.0;
            double b = (Math.PI * 2) * ((j + 1) % 32) / 32.0;
            face(
               faces,
               body(BODY_STATIONS[i - 1], a),
               body(BODY_STATIONS[i], a),
               body(BODY_STATIONS[i], b),
               body(BODY_STATIONS[i - 1], b),
               false,
               0,
               BODY_STATIONS[i] <= -1.1 ? 3 : 0
            );
         }
      }

      for (int side : new int[]{-1, 1}) {
         for (boolean upper : new boolean[]{true, false}) {
            for (int s = 1; s < WING_STATIONS.length; s++) {
               double root = WING_STATIONS[s - 1];
               double tip = WING_STATIONS[s];

               for (int c = 0; c < 14; c++) {
                  double lead = chordSample(c);
                  double trail = chordSample(c + 1);
                  face(
                     faces,
                     wing(root, lead, side, upper),
                     wing(root, trail, side, upper),
                     wing(tip, trail, side, upper),
                     wing(tip, lead, side, upper),
                     upper != side > 0,
                     2,
                     0.12 + 1.13 * tip >= 0.8 ? wingPiece(side) : 0
                  );
               }
            }
         }

         for (int c = 0; c < 14; c++) {
            double lead = chordSample(c);
            double trail = chordSample(c + 1);
            face(
               faces,
               wing(1.0, lead, side, true),
               wing(1.0, lead, side, false),
               wing(1.0, trail, side, false),
               wing(1.0, trail, side, true),
               side > 0,
               3,
               wingPiece(side)
            );
         }

         winglet(faces, side);
      }

      for (int j = 0; j < 32; j++) {
         double a = (Math.PI * 2) * j / 32.0;
         double b = (Math.PI * 2) * ((j + 1) % 32) / 32.0;
         Vec3d rear = new Vec3d(-1.79, 0.075 * Math.sin(a), 0.075 * Math.cos(a));
         Vec3d rearNext = new Vec3d(-1.79, 0.075 * Math.sin(b), 0.075 * Math.cos(b));
         face(faces, rear, body(BODY_STATIONS[0], a), body(BODY_STATIONS[0], b), rearNext, false, 4, 3);
      }

      return List.copyOf(faces);
   }

   static ShahedMesh.Piece detached(int piece, double seed) {
      if (piece >= 4) {
         return SHARDS.get(piece - 4);
      } else {
         return piece == 3 ? detachedTail(seed) : detachedWing(piece == 1 ? -1 : 1, seed);
      }
   }

   private static ShahedMesh.Piece detachedWing(int side, double seed) {
      List<ShahedMesh.Face> faces = new ArrayList<>();
      int piece = wingPiece(side);
      int samples = 72;
      Vec3d[][] edge = new Vec3d[73][6];

      for (int i = 0; i <= 72; i++) {
         double x = ShahedPaint.mix(-1.45, -0.18584070796460206, i / 72.0);
         double span = Math.min(1.0, (0.62 - x) / 1.57);
         double tip = 0.12 + 1.13 * span;
         double cut = Math.min(tip, wingCut(x, seed, piece));

         for (int j = 0; j < 3; j++) {
            double z = j == 0 ? cut : (j == 1 ? Math.min(tip, cut + 0.065) : tip);
            double s = (z - 0.12) / 1.13;
            double leading = 0.62 - 1.57 * s;
            double chord = Math.clamp((leading - x) / (leading + 1.45), 0.0, 1.0);
            edge[i][2 * j] = wing(s, chord, side, true);
            edge[i][2 * j + 1] = wing(s, chord, side, false);
         }

         if (i != 0) {
            for (int layer = 0; layer < 2; layer++) {
               for (int row = 0; row < 4; row += 2) {
                  int j = layer + row;
                  face(faces, edge[i][j], edge[i - 1][j], edge[i - 1][j + 2], edge[i][j + 2], layer == 0 == side > 0, 2, piece);
               }
            }

            face(faces, edge[i][4], edge[i][5], edge[i - 1][5], edge[i - 1][4], side < 0, 3, piece);
         }
      }

      winglet(faces, side);
      return new ShahedMesh.Piece(new Vec3d(-1.05, -0.05, side * 1.03), withCutHeat(faces, seed));
   }

   private static void winglet(List<ShahedMesh.Face> faces, int side) {
      double[][] outline = new double[][]{{-0.93F, -0.02F}, {-1.24F, 0.38F}, {-1.5, 0.38F}, {-1.47F, -0.26F}, {-1.16F, -0.26F}};
      Vec3d[][] ring = new Vec3d[2][outline.length];

      for (int layer = 0; layer < 2; layer++) {
         for (int i = 0; i < outline.length; i++) {
            ring[layer][i] = new Vec3d(outline[i][0], outline[i][1], side * 1.254F + (layer == 0 ? -0.018F : 0.018F));
         }
      }

      for (int layer = 0; layer < 2; layer++) {
         for (int i = 1; i < outline.length - 1; i++) {
            face(faces, ring[layer][0], ring[layer][i], ring[layer][i + 1], ring[layer][i + 1], layer == 0, 3, wingPiece(side));
         }
      }

      for (int i = 0; i < outline.length; i++) {
         int next = (i + 1) % outline.length;
         face(faces, ring[0][i], ring[0][next], ring[1][next], ring[1][i], false, 3, wingPiece(side));
      }
   }

   private static ShahedMesh.Piece detachedTail(double seed) {
      List<ShahedMesh.Face> faces = new ArrayList<>();
      int sides = 64;
      Vec3d[][] rings = new Vec3d[64][5];

      for (int i = 0; i < 64; i++) {
         double a = (Math.PI * 2) * i / 64.0;
         Vec3d rim = body(-1.1, a);
         double cut = tailCut(Math.atan2(rim.y, rim.z), seed);
         rings[i] = new Vec3d[]{
            new Vec3d(-1.79, 0.075 * Math.sin(a), 0.075 * Math.cos(a)), body(-1.66, a), body(-1.4, a), body(cut - 0.065, a), body(cut, a)
         };
      }

      for (int i = 0; i < 64; i++) {
         Vec3d[] a = rings[i];
         Vec3d[] b = rings[(i + 1) % 64];

         for (int j = 1; j < a.length; j++) {
            face(faces, a[j - 1], a[j], b[j], b[j - 1], false, j == 1 ? 4 : 0, 3);
         }
      }

      return new ShahedMesh.Piece(new Vec3d(-1.45, 0.0, 0.0), withCutHeat(faces, seed));
   }

   static double wingCut(double x, double seed, int piece) {
      return 0.8 + (ShahedPaint.noise2(x * 8.0, seed * 31.0 + piece * 5) - 0.5) * 0.16 + (ShahedPaint.noise2(x * 30.0, seed * 7.0 + piece) - 0.5) * 0.04;
   }

   static double tailCut(double around, double seed) {
      return -1.1 + (ShahedPaint.noise2(around * 2.5 + 7.0, seed * 17.0) - 0.5) * 0.15 + (ShahedPaint.noise2(around * 9.0, seed * 3.0) - 0.5) * 0.04;
   }

   private static List<ShahedMesh.Face> withCutHeat(List<ShahedMesh.Face> faces, double seed) {
      return faces.stream()
         .map(
            f -> {
               Vec3d p = f.center;
               double edge = f.piece == 3
                  ? tailCut(Math.atan2(p.y, p.z), seed) - p.x
                  : Math.abs(p.z) - wingCut(p.x, seed, f.piece);
               return f.withEdge(Math.max(0.0, edge));
            }
         )
         .toList();
   }

   private static List<ShahedMesh.Piece> shards() {
      ArrayList<ShahedMesh.Piece> pieces = new ArrayList<>(8);
      Random random = new Random(1361L);

      for (int id = 4; id < 12; id++) {
         double x = -0.9F + random.nextFloat() * 2.1F;
         Vec3d center = body(x, (Math.PI * 2) * random.nextFloat());
         Vec3d normal = new Vec3d(0.0, center.y / 0.8464, center.z).normalize();
         Vec3d tangent = normal.crossProduct(new Vec3d(1.0, 0.0, 0.0));
         double radius = 0.12F + random.nextFloat() * 0.16F;
         int sides = 5 + random.nextInt(2);
         Vec3d[] rim = new Vec3d[sides];

         for (int j = 0; j < sides; j++) {
            double a = (Math.PI * 2) * (j + 0.6 * random.nextFloat()) / sides;
            double r = radius * (0.55 + 0.6 * random.nextFloat());
            double bend = r * Math.sin(a);
            double curve = -bend * bend / (2.0 * Math.max(0.15, bodyRadius(x)));
            rim[j] = center.add(r * Math.cos(a), 0.0, 0.0).add(tangent.multiply(bend)).add(normal.multiply(curve));
         }

         List<ShahedMesh.Face> faces = new ArrayList<>(sides);

         for (int j = 0; j < sides; j++) {
            Vec3d a = rim[j];
            Vec3d b = rim[(j + 1) % sides];
            faces.add(makeFace(center, a, b, b, false, 0, id, center.add(a).add(b).multiply(0.3333333333333333), 0.02));
         }

         pieces.add(new ShahedMesh.Piece(center, List.copyOf(faces)));
      }

      return List.copyOf(pieces);
   }

   private static int wingPiece(int side) {
      return side < 0 ? 1 : 2;
   }

   static Vec3d body(double x, double angle) {
      double radius = bodyRadius(x);
      return new Vec3d(x, 0.92 * radius * roundedAxis(Math.sin(angle)), radius * roundedAxis(Math.cos(angle)));
   }

   private static double bodyRadius(double x) {
      double radius = 0.225;
      if (x >= 1.72) {
         radius = 0.0;
      } else if (x > 1.27) {
         double t = (x - 1.27) / 0.44999999999999996;
         radius *= Math.sqrt(1.0 - t * t);
      } else if (x < -0.9) {
         double t = Math.min(1.0, (-0.9 - x) / 0.76);
         radius -= 0.125 * t * t;
      }

      return radius;
   }

   private static double roundedAxis(double x) {
      return Math.copySign(Math.pow(Math.abs(x), 0.76923078), x);
   }

   private static double chordSample(int step) {
      return (1.0 - Math.cos(Math.PI * step / 14.0)) * 0.5;
   }

   private static double[] cosineRange(int segments) {
      double[] result = new double[segments + 1];

      for (int i = 0; i <= segments; i++) {
         result[i] = (1.0 - Math.cos(Math.PI * i / segments)) * 0.5;
      }

      return result;
   }

   static Vec3d vertexNormal(ShahedMesh.Face face, Vec3d position) {
      if (face.piece < 4 && face.material != 3 && face.material != 4) {
         Vec3d normal;
         if (face.material == 2) {
            int side = position.z < 0.0 ? -1 : 1;
            boolean upper = face.normal.y >= 0.0;
            double span = Math.clamp((Math.abs(position.z) - 0.12) / 1.13, 0.0, 1.0);
            double leading = 0.62 - 1.57 * span;
            double chord = Math.clamp((leading - position.x) / (leading + 1.45), 0.0, 1.0);
            Vec3d a = wing(span, Math.min(1.0, chord + 0.001), side, upper).subtract(wing(span, Math.max(0.0, chord - 0.001), side, upper));
            Vec3d b = wing(Math.min(1.0, span + 0.001), chord, side, upper).subtract(wing(Math.max(0.0, span - 0.001), chord, side, upper));
            normal = a.crossProduct(b);
         } else {
            double y = position.y / 0.92;
            double angle = Math.atan2(
               Math.copySign(Math.pow(Math.abs(y), 1.3), y), Math.copySign(Math.pow(Math.abs(position.z), 1.3), position.z)
            );
            Vec3d a = body(position.x + 0.001, angle).subtract(body(position.x - 0.001, angle));
            Vec3d b = body(position.x, angle + 0.001).subtract(body(position.x, angle - 0.001));
            normal = a.crossProduct(b);
         }

         if (normal.lengthSquared() < 1.0E-14) {
            return face.normal;
         }

         normal = normal.normalize();
         return normal.dotProduct(face.normal) < 0.0 ? normal.multiply(-1.0) : normal;
      } else {
         return face.normal;
      }
   }

   static Vec3d wing(double span, double chord, int side, boolean upper) {
      double z = side * (0.12 + 1.13 * span);
      double leading = 0.62 - 1.57 * span;
      double length = leading + 1.45;
      double t = Math.clamp(chord, 0.0, 1.0);
      double profile = 0.2969 * Math.sqrt(t) + t * (-0.126 + t * (-0.3516 + t * (0.2843 - 0.1036 * t)));
      double thickness = 5.0 * (0.09 - 0.03 * span) * length * Math.max(0.0, profile);
      return new Vec3d(leading - chord * length, -0.05 + (upper ? thickness : -thickness), z);
   }

   private static void face(List<ShahedMesh.Face> faces, Vec3d a, Vec3d b, Vec3d c, Vec3d d, boolean reverse, int material, int piece) {
      ShahedMesh.Face face = makeFace(a, b, c, d, reverse, material, piece, a.add(b).add(c).add(d).multiply(0.25), 1.0);
      if (face.normal.lengthSquared() != 0.0) {
         faces.add(face);
      }
   }

   private static ShahedMesh.Face makeFace(
      Vec3d a, Vec3d b, Vec3d c, Vec3d d, boolean reverse, int material, int piece, Vec3d center, double edge
   ) {
      Vec3d area = b.subtract(a).crossProduct(c.subtract(a)).add(c.subtract(a).crossProduct(d.subtract(a)));
      double length = area.length();
      Vec3d normal = length < 1.0E-10 ? Vec3d.ZERO : area.multiply((reverse ? -1 : 1) / length);
      ShahedPaint paint = ShahedPaint.sample(center, a, b, c, d, material, piece);
      return new ShahedMesh.Face(a, reverse ? d : b, c, reverse ? b : d, normal, center, material, piece, paint, edge);
   }

   record Face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, Vec3d normal, Vec3d center, int material, int piece, ShahedPaint paint, double edge) {
      ShahedMesh.Face withEdge(double edge) {
         return new ShahedMesh.Face(this.a, this.b, this.c, this.d, this.normal, this.center, this.material, this.piece, this.paint, edge);
      }

      ShahedMesh.Face withPiece(int piece) {
         return new ShahedMesh.Face(this.a, this.b, this.c, this.d, this.normal, this.center, this.material, piece, this.paint, this.edge);
      }
   }

   record Piece(Vec3d pivot, List<ShahedMesh.Face> faces) {
   }
}
