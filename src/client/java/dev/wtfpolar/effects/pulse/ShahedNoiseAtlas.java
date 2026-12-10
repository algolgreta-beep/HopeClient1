package dev.wtfpolar.effects.pulse;

import java.nio.ByteBuffer;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

final class ShahedNoiseAtlas {
   static final int TILE = 64;
   static final int TILE_WITH_BORDER = 66;
   static final int COLUMNS = 8;
   static final int SIZE = 528;
   private static CompletableFuture<ByteBuffer> data;

   private ShahedNoiseAtlas() {
   }

   static synchronized CompletableFuture<ByteBuffer> data() {
      if (data == null) {
         data = CompletableFuture.supplyAsync(ShahedNoiseAtlas::generate);
      }

      return data;
   }

   private static ByteBuffer generate() {
      byte[] volume = ShahedNoiseAtlas.Voxels.DATA;
      ByteBuffer atlas = ByteBuffer.allocateDirect(557568);

      for (int z = 0; z < 64; z++) {
         int tileX = z % 8 * 66;
         int tileY = z / 8 * 66;

         for (int y = 0; y < 66; y++) {
            int sy = Math.floorMod(y - 1, 64);

            for (int x = 0; x < 66; x++) {
               int sx = Math.floorMod(x - 1, 64);
               int offset = ((tileY + y) * 528 + tileX + x) * 2;
               int source = ((z * 64 + sy) * 64 + sx) * 2;
               atlas.put(offset, volume[source]);
               atlas.put(offset + 1, volume[source + 1]);
            }
         }
      }

      atlas.position(0);
      return atlas;
   }

   static double sample(double x, double y, double z, int channel) {
      double px = (x - Math.floor(x)) * 64.0 - 0.5;
      double py = (y - Math.floor(y)) * 64.0 - 0.5;
      double pz = (z - Math.floor(z)) * 64.0 - 0.5;
      int ix = (int)Math.floor(px);
      int iy = (int)Math.floor(py);
      int iz = (int)Math.floor(pz);
      double fx = px - ix;
      double fy = py - iy;
      double fz = pz - iz;
      double value = 0.0;

      for (int corner = 0; corner < 8; corner++) {
         int dx = corner & 1;
         int dy = corner >> 1 & 1;
         int dz = corner >> 2;
         int index = (((iz + dz & 63) * 64 + (iy + dy & 63)) * 64 + (ix + dx & 63)) * 2;
         value += (ShahedNoiseAtlas.Voxels.DATA[index + channel] & 0xFF)
            / 255.0
            * (dx == 0 ? 1.0 - fx : fx)
            * (dy == 0 ? 1.0 - fy : fy)
            * (dz == 0 ? 1.0 - fz : fz);
      }

      return value;
   }

   static byte[] generateVolume() {
      Random random = new Random(1337L);
      float[] perlin = new float[262144];
      float[] worley = new float[perlin.length];
      float amplitude = 0.5F;

      for (int frequency : new int[]{4, 8, 16, 32}) {
         addPerlin(perlin, frequency, amplitude, random);
         amplitude *= 0.5F;
      }

      addWorley(worley, 4, 0.625F, random);
      addWorley(worley, 8, 0.25F, random);
      addWorley(worley, 16, 0.125F, random);
      float min = Float.MAX_VALUE;
      float max = -Float.MAX_VALUE;

      for (float value : perlin) {
         min = Math.min(min, value);
         max = Math.max(max, value);
      }

      byte[] result = new byte[perlin.length * 2];

      for (int i = 0; i < perlin.length; i++) {
         result[2 * i] = (byte)Math.round((perlin[i] - min) / (max - min) * 255.0F);
         result[2 * i + 1] = (byte)Math.round(Math.max(0.0F, Math.min(1.0F, worley[i])) * 255.0F);
      }

      return result;
   }

   private static void addPerlin(float[] out, int frequency, float amplitude, Random random) {
      float[] gradients = new float[frequency * frequency * frequency * 3];

      for (int i = 0; i < gradients.length; i += 3) {
         float x;
         float y;
         float z;
         float squared;
         do {
            x = random.nextFloat() * 2.0F - 1.0F;
            y = random.nextFloat() * 2.0F - 1.0F;
            z = random.nextFloat() * 2.0F - 1.0F;
            squared = x * x + y * y + z * z;
         } while (squared > 1.0F || squared < 0.001F);

         float length = (float)Math.sqrt(squared);
         gradients[i] = x / length;
         gradients[i + 1] = y / length;
         gradients[i + 2] = z / length;
      }

      float cellSize = 64.0F / frequency;

      for (int z = 0; z < 64; z++) {
         for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
               float px = x / cellSize;
               float py = y / cellSize;
               float pz = z / cellSize;
               int ix = (int)px;
               int iy = (int)py;
               int iz = (int)pz;
               float fx = px - ix;
               float fy = py - iy;
               float fz = pz - iz;
               float value = 0.0F;

               for (int corner = 0; corner < 8; corner++) {
                  int dx = corner & 1;
                  int dy = corner >> 1 & 1;
                  int dz = corner >> 2;
                  int index = (((iz + dz) % frequency * frequency + (iy + dy) % frequency) * frequency + (ix + dx) % frequency) * 3;
                  float dot = gradients[index] * (fx - dx) + gradients[index + 1] * (fy - dy) + gradients[index + 2] * (fz - dz);
                  dot *= fade(dx == 1 ? fx : 1.0F - fx);
                  dot *= fade(dy == 1 ? fy : 1.0F - fy);
                  dot *= fade(dz == 1 ? fz : 1.0F - fz);
                  value += dot;
               }

               int index = (z * 64 + y) * 64 + x;
               out[index] += value * amplitude;
            }
         }
      }
   }

   private static void addWorley(float[] out, int frequency, float amplitude, Random random) {
      float[] points = new float[frequency * frequency * frequency * 3];

      for (int i = 0; i < points.length; i++) {
         points[i] = random.nextFloat();
      }

      float cellSize = 64.0F / frequency;

      for (int z = 0; z < 64; z++) {
         for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
               float px = (x + 0.5F) / cellSize;
               float py = (y + 0.5F) / cellSize;
               float pz = (z + 0.5F) / cellSize;
               float squared = Float.MAX_VALUE;

               for (int dz = -1; dz <= 1; dz++) {
                  for (int dy = -1; dy <= 1; dy++) {
                     for (int dx = -1; dx <= 1; dx++) {
                        int cx = (int)px + dx;
                        int cy = (int)py + dy;
                        int cz = (int)pz + dz;
                        int index = ((Math.floorMod(cz, frequency) * frequency + Math.floorMod(cy, frequency)) * frequency + Math.floorMod(cx, frequency)) * 3;
                        float ax = cx + points[index] - px;
                        float ay = cy + points[index + 1] - py;
                        float az = cz + points[index + 2] - pz;
                        squared = Math.min(squared, ax * ax + ay * ay + az * az);
                     }
                  }
               }

               out[(z * 64 + y) * 64 + x] = out[(z * 64 + y) * 64 + x] + (1.0F - Math.min(1.0F, (float)Math.sqrt(squared))) * amplitude;
            }
         }
      }
   }

   private static float fade(float t) {
      return t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
   }

   private static final class Voxels {
      static final byte[] DATA = ShahedNoiseAtlas.generateVolume();
   }
}
