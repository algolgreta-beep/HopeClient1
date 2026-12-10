package dev.wtfpolar.module.impl.combat.aura.rotation;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.module.impl.combat.aura.RotationAura;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
@Environment(EnvType.CLIENT)


public class AppleHolyWorldRotation implements RotationAura {
   public static final String MODEL_RESOURCE = "models/apple_motor.json";
   public static final String EXPECTED_FORMAT = "neurotest-motor-v1";
   public static final int EXPECTED_FEATURES = 47;
   public static final int HISTORY_CAP = 8;
   public static volatile AppleHolyWorldRotation.Model cachedModel;
   public static volatile boolean loadFailed;
   public static CompletableFuture<AppleHolyWorldRotation.Model> loadFuture;
   public final Random random = new Random();
   public double[][] gruHidden;
   public final AppleHolyWorldRotation.TargetSnapshot[] history = new AppleHolyWorldRotation.TargetSnapshot[8];
   public int historyCount;
   public final double[] prevMove = new double[2];
   public final double[] prevMove2 = new double[2];
   public final double[] ticksIdle = new double[2];
   public final double[] ticksNoFlip = new double[2];
   public final double[] peakMove = new double[2];
   public final double[] lastMoveSign = new double[2];
   public final double[] quantResidual = new double[2];
   public float lastCooldown = 1.0F;
   public boolean justAttacked;
   public int lastTargetId = Integer.MIN_VALUE;
   public int lastPlayerAge = Integer.MIN_VALUE;
   public Rotation pendingSameTick;
   public int pendingTickAge = Integer.MIN_VALUE;

   public void reset() {
      AppleHolyWorldRotation.Model m = cachedModel;
      this.gruHidden = m == null ? null : new double[m.layers][m.gruHidden];
      Arrays.fill(this.history, null);
      this.historyCount = 0;
      Arrays.fill(this.prevMove, 0.0);
      Arrays.fill(this.prevMove2, 0.0);
      Arrays.fill(this.ticksIdle, 0.0);
      Arrays.fill(this.ticksNoFlip, 0.0);
      Arrays.fill(this.peakMove, 0.0);
      Arrays.fill(this.lastMoveSign, 0.0);
      Arrays.fill(this.quantResidual, 0.0);
      this.lastCooldown = 1.0F;
      this.justAttacked = false;
      this.lastTargetId = Integer.MIN_VALUE;
      this.lastPlayerAge = Integer.MIN_VALUE;
      this.pendingTickAge = Integer.MIN_VALUE;
      this.pendingSameTick = null;
   }

   @Override
   public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
      if (mc.player != null && target.isAlive()) {
         AppleHolyWorldRotation.Model model = loadModelAsync();
         if (model != null) {
            int age = mc.player.age;
            if (age == this.pendingTickAge && this.pendingSameTick != null) {
               AppleModelRotation.apply(this.pendingSameTick);
            } else {
               if (this.gruHidden == null) {
                  this.gruHidden = new double[model.layers][model.gruHidden];
               }

               if (this.lastPlayerAge != Integer.MIN_VALUE && age != this.lastPlayerAge + 1) {
                  this.reset();
                  if (this.gruHidden == null) {
                     this.gruHidden = new double[model.layers][model.gruHidden];
                  }

                  this.lastTargetId = target.getId();
               } else if (target.getId() != this.lastTargetId) {
                  this.lastTargetId = target.getId();
                  this.pendingTickAge = Integer.MIN_VALUE;
                  this.pendingSameTick = null;
               }

               this.lastPlayerAge = age;
               float grid = aWFNdhW();
               if (Float.isFinite(grid) && !(grid <= 0.0F)) {
                  float cd = mc.player.getAttackCooldownProgress(0.0F);
                  this.justAttacked = cd < this.lastCooldown - 1.0E-4F;
                  this.lastCooldown = cd;
                  Rotation curRot = new Rotation(mc.player.getYaw(), mc.player.getPitch());
                  AppleHolyWorldRotation.TargetSnapshot snap = this.zsNhVA(curRot, target);
                  if (snap != null) {
                     this.WRSGce00sJ(snap);
                     double[] features = this.x35JCdUaURKS(model, curRot);

                     for (double v : features) {
                        if (!Double.isFinite(v)) {
                           return;
                        }
                     }

                     AppleHolyWorldRotation.Prediction pred = model.forward(features, this.gruHidden);
                     double[] action = this.cAyzWd(model, pred);
                     if (model.hasEnvelope()) {
                        for (int axis = 0; axis < 2; axis++) {
                           double recentPeak = Math.max(Math.abs(this.prevMove[axis]), Math.abs(this.prevMove2[axis])) / grid;
                           double cap = model.envelopeCap(axis, recentPeak) * grid;
                           action[axis] = egaNSgGLhxsv(action[axis], -cap, cap);
                        }
                     }

                     int stepYaw = this.YaCnHQ(action[0], 0, grid, model.actQuantRound, model);
                     int stepPitch = this.YaCnHQ(action[1], 1, grid, model.actQuantRound, model);
                     if (stepYaw == 0 && stepPitch == 0) {
                        this.pendingTickAge = age;
                        this.pendingSameTick = curRot;
                        this.ywBxCwmpdW(0.0, 0.0, model);
                     } else {
                        float nextYaw = curRot.yaw + stepYaw * grid;
                        float nextPitch = MathHelper.clamp(curRot.pitch + stepPitch * grid, -90.0F, 90.0F);
                        this.ywBxCwmpdW(MathHelper.wrapDegrees(nextYaw - curRot.yaw), nextPitch - curRot.pitch, model);
                        Rotation nextRot = new Rotation(nextYaw, nextPitch);
                        this.pendingTickAge = age;
                        this.pendingSameTick = nextRot;
                        AppleModelRotation.apply(nextRot);
                     }
                  }
               }
            }
         }
      } else {
         this.reset();
      }
   }

   public AppleHolyWorldRotation.TargetSnapshot zsNhVA(Rotation curRot, LivingEntity target) {
      Vec3d eye = mc.player.getEyePos();
      Box box = target.getBoundingBox();
      Vec3d center = box.getCenter();
      double dx = center.x - eye.x;
      double dy = center.y - eye.y;
      double dz = center.z - eye.z;
      if (dx * dx + dy * dy + dz * dz < 1.0E-10) {
         return null;
      }

      AppleHolyWorldRotation.TargetSnapshot s = new AppleHolyWorldRotation.TargetSnapshot();
      s.curYaw = curRot.yaw;
      s.curPitch = curRot.pitch;
      s.aimYaw = Math.toDegrees(Math.atan2(-dx, dz));
      s.aimPitch = Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
      s.distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      double minDyaw = Double.MAX_VALUE;
      double maxDyaw = -Double.MAX_VALUE;
      double minDpitch = Double.MAX_VALUE;
      double maxDpitch = -Double.MAX_VALUE;

      for (int mask = 0; mask < 8; mask++) {
         double cx = ((mask & 1) == 0 ? box.minX : box.maxX) - eye.x;
         double cy = ((mask & 2) == 0 ? box.minY : box.maxY) - eye.y;
         double cz = ((mask & 4) == 0 ? box.minZ : box.maxZ) - eye.z;
         double cyaw = Math.toDegrees(Math.atan2(-cx, cz));
         double cpitch = Math.toDegrees(Math.atan2(-cy, Math.hypot(cx, cz)));
         if (Double.isFinite(cyaw) && Double.isFinite(cpitch)) {
            double relY = MathHelper.wrapDegrees(cyaw - s.aimYaw);
            double relP = cpitch - s.aimPitch;
            minDyaw = Math.min(minDyaw, relY);
            maxDyaw = Math.max(maxDyaw, relY);
            minDpitch = Math.min(minDpitch, relP);
            maxDpitch = Math.max(maxDpitch, relP);
         }
      }

      if (minDyaw == Double.MAX_VALUE) {
         return null;
      }

      s.boxYawMin = minDyaw;
      s.boxYawMax = maxDyaw;
      s.boxPitchMin = minDpitch;
      s.boxPitchMax = maxDpitch;
      return s;
   }

   public void WRSGce00sJ(AppleHolyWorldRotation.TargetSnapshot s) {
      System.arraycopy(this.history, 0, this.history, 1, 7);
      this.history[0] = s;
      if (this.historyCount < 8) {
         this.historyCount++;
      }
   }

   public AppleHolyWorldRotation.TargetSnapshot S8Dl8rrqAdi(int ticksAgo) {
      return this.history[Math.min(ticksAgo, this.historyCount - 1)];
   }

   public double[] x35JCdUaURKS(AppleHolyWorldRotation.Model m, Rotation curRot) {
      int lat = m.latency;
      AppleHolyWorldRotation.TargetSnapshot s0 = this.S8Dl8rrqAdi(lat);
      AppleHolyWorldRotation.TargetSnapshot s1 = this.S8Dl8rrqAdi(lat + 1);
      AppleHolyWorldRotation.TargetSnapshot s2 = this.S8Dl8rrqAdi(lat + 2);
      double scale = m.asinhScale;
      double curY = curRot.yaw;
      double curP = curRot.pitch;
      double errYaw = CjLZJ1jVqOC(s0.aimYaw - curY);
      double errPitch = s0.aimPitch - curP;
      double dYawSelf = CjLZJ1jVqOC(s0.aimYaw - s0.curYaw);
      double dPitchSelf = s0.aimPitch - s0.curPitch;
      double velYaw = CjLZJ1jVqOC(s0.aimYaw - s1.aimYaw);
      double velPitch = s0.aimPitch - s1.aimPitch;
      double accYaw = velYaw - CjLZJ1jVqOC(s1.aimYaw - s2.aimYaw);
      double accPitch = velPitch - (s1.aimPitch - s2.aimPitch);
      double predErrYaw = CjLZJ1jVqOC(s0.aimYaw + (lat + 1) * velYaw - curY);
      double predErrPitch = s0.aimPitch + (lat + 1) * velPitch - curP;
      double errMag = Math.max(Math.hypot(errYaw, errPitch), 1.0E-6);
      double boxCenterY = 0.5 * (s0.boxYawMin + s0.boxYawMax);
      double boxCenterP = 0.5 * (s0.boxPitchMin + s0.boxPitchMax);
      double halfW = Math.max(0.5 * (s0.boxYawMax - s0.boxYawMin), 0.001);
      double halfH = Math.max(0.5 * (s0.boxPitchMax - s0.boxPitchMin), 0.001);
      double normX = (-errYaw - boxCenterY) / halfW;
      double normY = (-errPitch - boxCenterP) / halfH;
      double insideProb = wQaXMGDcWPS(m.insideSharp * (1.0 - Math.max(Math.abs(normX), Math.abs(normY))));
      double[] feat = new double[m.nFeatures];
      int i = 0;
      feat[i++] = HxW2RbWL(errYaw / scale);
      feat[i++] = HxW2RbWL(errPitch / scale);
      feat[i++] = HxW2RbWL(dYawSelf / scale);
      feat[i++] = HxW2RbWL(dPitchSelf / scale);
      feat[i++] = HxW2RbWL(predErrYaw / scale);
      feat[i++] = HxW2RbWL(predErrPitch / scale);
      feat[i++] = HxW2RbWL(errMag / scale);
      feat[i++] = errYaw / errMag;
      feat[i++] = errPitch / errMag;
      feat[i++] = HxW2RbWL(velYaw / scale);
      feat[i++] = HxW2RbWL(velPitch / scale);
      feat[i++] = HxW2RbWL(accYaw / scale);
      feat[i++] = HxW2RbWL(accPitch / scale);
      feat[i++] = egaNSgGLhxsv(normX, -4.0, 4.0);
      feat[i++] = egaNSgGLhxsv(normY, -4.0, 4.0);
      feat[i++] = insideProb;
      feat[i++] = HxW2RbWL(halfW / scale);
      feat[i++] = HxW2RbWL(halfH / scale);
      feat[i++] = Math.log1p(s0.distance);
      feat[i++] = egaNSgGLhxsv(s0.distance - s1.distance, -2.0, 2.0);
      feat[i++] = curP / 90.0;
      feat[i++] = (90.0 - Math.abs(curP)) / 90.0;
      feat[i++] = HxW2RbWL(this.prevMove[0] / scale);
      feat[i++] = HxW2RbWL(this.prevMove[1] / scale);
      feat[i++] = HxW2RbWL(this.prevMove2[0] / scale);
      feat[i++] = HxW2RbWL(this.prevMove2[1] / scale);
      feat[i++] = HxW2RbWL((this.prevMove[0] - this.prevMove2[0]) / scale);
      feat[i++] = HxW2RbWL((this.prevMove[1] - this.prevMove2[1]) / scale);
      feat[i++] = Math.tanh(this.ticksIdle[0] / 8.0);
      feat[i++] = Math.tanh(this.ticksIdle[1] / 8.0);
      feat[i++] = Math.tanh(this.ticksNoFlip[0] / 8.0);
      feat[i++] = Math.tanh(this.ticksNoFlip[1] / 8.0);
      feat[i++] = egaNSgGLhxsv(Math.abs(this.prevMove[0]) / Math.max(this.peakMove[0], 1.0E-6), 0.0, 4.0);
      feat[i++] = egaNSgGLhxsv(Math.abs(this.prevMove[1]) / Math.max(this.peakMove[1], 1.0E-6), 0.0, 4.0);
      feat[i++] = HxW2RbWL(this.peakMove[0] / scale);
      feat[i++] = HxW2RbWL(this.peakMove[1] / scale);
      feat[i++] = mc.options.forwardKey.isPressed() ? 1.0 : 0.0;
      feat[i++] = mc.options.backKey.isPressed() ? 1.0 : 0.0;
      feat[i++] = mc.options.leftKey.isPressed() ? 1.0 : 0.0;
      feat[i++] = mc.options.rightKey.isPressed() ? 1.0 : 0.0;
      feat[i++] = mc.options.jumpKey.isPressed() ? 1.0 : 0.0;
      feat[i++] = mc.player.isOnGround() ? 1.0 : 0.0;
      feat[i++] = mc.player.isSprinting() ? 1.0 : 0.0;
      feat[i++] = mc.player.isInSneakingPose() ? 1.0 : 0.0;
      feat[i++] = mc.player.getAttackCooldownProgress(0.0F);
      feat[i++] = MathHelper.clamp(mc.player.ticksSinceLastAttack, 0.0F, 50.0F);
      feat[i] = this.justAttacked ? 1.0 : 0.0;
      return feat;
   }

   public double[] cAyzWd(AppleHolyWorldRotation.Model m, AppleHolyWorldRotation.Prediction p) {
      if (this.random.nextDouble() < wQaXMGDcWPS(p.pause)) {
         return new double[]{0.0, 0.0};
      }

      int comp = this.QiajJNP(p.pi);
      double z1 = this.random.nextGaussian();
      double z2 = this.random.nextGaussian();
      double sigY = Math.exp(p.logSigma[comp][0]);
      double sigP = Math.exp(p.logSigma[comp][1]);
      double rho = p.rho[comp];
      double rawY = p.mu[comp][0] + sigY * z1;
      double rawP = p.mu[comp][1] + sigP * (rho * z1 + Math.sqrt(Math.max(1.0 - rho * rho, 1.0E-6)) * z2);
      rawY = egaNSgGLhxsv(rawY, -m.maxRawYaw, m.maxRawYaw);
      rawP = egaNSgGLhxsv(rawP, -m.maxRawPitch, m.maxRawPitch);
      double cmdY = egaNSgGLhxsv(m.actScaleYaw * Math.sinh(rawY), -m.maxCmdYaw, m.maxCmdYaw);
      double cmdP = egaNSgGLhxsv(m.actScalePitch * Math.sinh(rawP), -m.maxCmdPitch, m.maxCmdPitch);
      return new double[]{cmdY, cmdP};
   }

   public int QiajJNP(double[] logits) {
      double max = Double.NEGATIVE_INFINITY;

      for (double v : logits) {
         max = Math.max(max, v);
      }

      double sum = 0.0;
      double[] probs = new double[logits.length];

      for (int i = 0; i < logits.length; i++) {
         probs[i] = Math.exp(logits[i] - max);
         sum += probs[i];
      }

      double u = this.random.nextDouble() * sum;
      double cum = 0.0;

      for (int i = 0; i < probs.length; i++) {
         cum += probs[i];
         if (u <= cum) {
            return i;
         }
      }

      return probs.length - 1;
   }

   public int YaCnHQ(double delta, int axis, double grid, boolean round, AppleHolyWorldRotation.Model m) {
      double val = delta + (m.actResidual ? this.quantResidual[axis] : 0.0);
      double steps = val / grid;
      steps += Math.signum(steps) * 1.0E-4;
      long q = round ? Math.round(steps) : (long)steps;
      double applied = q * grid;
      this.quantResidual[axis] = m.actResidual ? egaNSgGLhxsv(val - applied, -grid, grid) : 0.0;
      return (int)q;
   }

   public void ywBxCwmpdW(double dy, double dp, AppleHolyWorldRotation.Model m) {
      double[] d = new double[]{dy, dp};

      for (int axis = 0; axis < 2; axis++) {
         double v = d[axis];
         boolean moved = Math.abs(v) > m.zeroEps;
         double sgn = Math.signum(v);
         boolean flipped = moved && sgn * this.lastMoveSign[axis] < 0.0;
         this.ticksIdle[axis] = moved ? 0.0 : this.ticksIdle[axis] + 1.0;
         this.ticksNoFlip[axis] = flipped ? 0.0 : this.ticksNoFlip[axis] + 1.0;
         this.peakMove[axis] = Math.max(this.peakMove[axis] * m.peakDecay, Math.abs(v));
         if (moved) {
            this.lastMoveSign[axis] = sgn;
         }

         this.prevMove2[axis] = this.prevMove[axis];
         this.prevMove[axis] = v;
      }
   }

   public static synchronized AppleHolyWorldRotation.Model loadModelAsync() {
      if (cachedModel != null || loadFailed) {
         return cachedModel;
      }

      if (loadFuture == null) {
         loadFuture = CompletableFuture.supplyAsync(() -> {
            try (InputStream is = AppleHolyWorldRotation.class.getClassLoader().getResourceAsStream("models/apple_motor.json")) {
               if (is == null) {
                  throw new IOException("models/apple_motor.json not found");
               }

               try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                  AppleHolyWorldRotation.Model m = AppleHolyWorldRotation.Model.parse(reader);
                  m.verifyGolden();
                  return m;
               }
            } catch (IOException e) {
               throw new CompletionException(e);
            }
         });
         return null;
      }

      if (!loadFuture.isDone()) {
         return null;
      }

      try {
         cachedModel = loadFuture.join();
      } catch (Exception e) {
         loadFailed = true;
         System.err.println("[Apple] Failed to load motor.json: " + e.getMessage());
      }

      loadFuture = null;
      return cachedModel;
   }

   public static float aWFNdhW() {
      float f = ((Double)mc.options.getMouseSensitivity().getValue()).floatValue() * 0.6F + 0.2F;
      return f * f * f * 8.0F * 0.15F;
   }

   public static double CjLZJ1jVqOC(double deg) {
      return MathHelper.wrapDegrees((float)deg);
   }

   public static double wQaXMGDcWPS(double x) {
      return 1.0 / (1.0 + Math.exp(-x));
   }

   public static double HxW2RbWL(double x) {
      return x >= 0.0 ? Math.log(x + Math.sqrt(x * x + 1.0)) : -Math.log(-x + Math.sqrt(x * x + 1.0));
   }

   public static double egaNSgGLhxsv(double v, double lo, double hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   @Environment(EnvType.CLIENT)

   public static final class GoldenTick {
      public double[] features;
      public double[] pi;
      public double[][] mu;
      public double[][] logSigma;
      public double[] rho;
      public double pause;
      public double[] hiddenOut;
   }

   @Environment(EnvType.CLIENT)

   public static final class GruCell {
      public final double[][] wIh;
      public final double[][] wHh;
      public final double[] bIh;
      public final double[] bHh;

      public GruCell(double[][] wIh, double[][] wHh, double[] bIh, double[] bHh) {
         this.wIh = wIh;
         this.wHh = wHh;
         this.bIh = bIh;
         this.bHh = bHh;
      }
   }

   @Environment(EnvType.CLIENT)


   public static final class Linear {
      public final double[][] w;
      public final double[] b;

      public Linear(double[][] w, double[] b) {
         this.w = w;
         this.b = b;
      }

      public double[] forward(double[] in) {
         double[] out = new double[this.w.length];

         for (int r = 0; r < this.w.length; r++) {
            double sum = this.b[r];
            double[] row = this.w[r];

            for (int c = 0; c < in.length; c++) {
               sum += row[c] * in[c];
            }

            out[r] = sum;
         }

         return out;
      }
   }

   @Environment(EnvType.CLIENT)

   public static final class Model {
      public int nFeatures;
      public int mlpHidden;
      public int gruHidden;
      public int layers;
      public int mix;
      public int latency;
      public double asinhScale;
      public double actScaleYaw;
      public double actScalePitch;
      public double insideSharp;
      public double maxCmdYaw;
      public double maxCmdPitch;
      public double peakDecay;
      public double zeroEps;
      public boolean actQuantRound;
      public boolean actResidual = true;
      public double logSigmaMin = -7.0;
      public double logSigmaMax = 2.0;
      public boolean usePlayer;
      public double maxRawYaw;
      public double maxRawPitch;
      public double[] envEdges;
      public double[] envCapsYaw;
      public double[] envCapsPitch;
      public double[] mean;
      public double[] var;
      public AppleHolyWorldRotation.Linear[] inpLayers;
      public AppleHolyWorldRotation.GruCell[] gruCells;
      public AppleHolyWorldRotation.Linear piHead;
      public AppleHolyWorldRotation.Linear muHead;
      public AppleHolyWorldRotation.Linear logSigmaHead;
      public AppleHolyWorldRotation.Linear rhoHead;
      public AppleHolyWorldRotation.Linear pauseHead;
      public final List<AppleHolyWorldRotation.GoldenTick> golden = new ArrayList<>();

      public boolean hasEnvelope() {
         return this.envEdges != null && this.envCapsYaw != null && this.envCapsPitch != null;
      }

      public double envelopeCap(int axis, double peak) {
         int idx = 0;

         while (idx < this.envEdges.length && this.envEdges[idx] < peak) {
            idx++;
         }

         double[] caps = axis == 0 ? this.envCapsYaw : this.envCapsPitch;
         return caps[Math.min(idx, caps.length - 1)];
      }

      public AppleHolyWorldRotation.Prediction forward(double[] features, double[][] hiddenState) {
         double[] x = new double[features.length];

         for (int i = 0; i < x.length; i++) {
            x[i] = (features[i] - this.mean[i]) / Math.sqrt(this.var[i] + 1.0E-4);
         }

         for (AppleHolyWorldRotation.Linear layer : this.inpLayers) {
            x = layer.forward(x);

            for (int i = 0; i < x.length; i++) {
               x[i] /= 1.0 + Math.exp(-x[i]);
            }
         }

         for (int l = 0; l < this.gruCells.length; l++) {
            AppleHolyWorldRotation.GruCell cell = this.gruCells[l];
            double[] prevH = hiddenState[l];
            double[] ih = JNab7l(cell.wIh, x, cell.bIh);
            double[] hh = JNab7l(cell.wHh, prevH, cell.bHh);
            double[] nextH = new double[this.gruHidden];

            for (int j = 0; j < this.gruHidden; j++) {
               double r = AppleHolyWorldRotation.wQaXMGDcWPS(ih[j] + hh[j]);
               double z = AppleHolyWorldRotation.wQaXMGDcWPS(ih[this.gruHidden + j] + hh[this.gruHidden + j]);
               double n = Math.tanh(ih[2 * this.gruHidden + j] + r * hh[2 * this.gruHidden + j]);
               nextH[j] = (1.0 - z) * n + z * prevH[j];
            }

            hiddenState[l] = nextH;
            x = nextH;
         }

         double[] rawMu = this.muHead.forward(x);
         double[] rawLs = this.logSigmaHead.forward(x);
         double[][] mu = new double[this.mix][2];
         double[][] logSigma = new double[this.mix][2];

         for (int k = 0; k < this.mix; k++) {
            mu[k][0] = rawMu[2 * k];
            mu[k][1] = rawMu[2 * k + 1];
            logSigma[k][0] = AppleHolyWorldRotation.egaNSgGLhxsv(rawLs[2 * k], this.logSigmaMin, this.logSigmaMax);
            logSigma[k][1] = AppleHolyWorldRotation.egaNSgGLhxsv(rawLs[2 * k + 1], this.logSigmaMin, this.logSigmaMax);
         }

         double[] rawRho = this.rhoHead.forward(x);
         double[] rho = new double[this.mix];

         for (int k = 0; k < this.mix; k++) {
            rho[k] = Math.tanh(rawRho[k]) * 0.95;
         }

         return new AppleHolyWorldRotation.Prediction(this.piHead.forward(x), mu, logSigma, rho, this.pauseHead.forward(x)[0]);
      }

      public void verifyGolden() {
         if (this.golden.isEmpty()) {
            throw new IllegalStateException("No golden ticks in motor.json");
         }

         double[][] h = new double[this.layers][this.gruHidden];

         for (int t = 0; t < this.golden.size(); t++) {
            AppleHolyWorldRotation.GoldenTick gt = this.golden.get(t);
            AppleHolyWorldRotation.Prediction p = this.forward(gt.features, h);
            double[] flatH = new double[this.layers * this.gruHidden];

            for (int l = 0; l < this.layers; l++) {
               System.arraycopy(h[l], 0, flatH, l * this.gruHidden, this.gruHidden);
            }

            double maxDiff = 0.0;

            for (int k = 0; k < this.mix; k++) {
               maxDiff = Math.max(maxDiff, WPISWmL(p.mu[k], gt.mu[k]));
               maxDiff = Math.max(maxDiff, WPISWmL(p.logSigma[k], gt.logSigma[k]));
            }

            maxDiff = Math.max(maxDiff, WPISWmL(p.pi, gt.pi));
            maxDiff = Math.max(maxDiff, WPISWmL(p.rho, gt.rho));
            maxDiff = Math.max(maxDiff, Math.abs(p.pause - gt.pause));
            maxDiff = Math.max(maxDiff, WPISWmL(flatH, gt.hiddenOut));
            if (!(maxDiff <= 1.0E-9)) {
               throw new IllegalStateException("Golden tick " + t + " mismatch: maxDiff=" + maxDiff);
            }
         }
      }

      public static double WPISWmL(double[] a, double[] b) {
         double m = 0.0;

         for (int i = 0; i < a.length; i++) {
            m = Math.max(m, Math.abs(a[i] - b[i]));
         }

         return m;
      }

      public static double[] JNab7l(double[][] w, double[] in, double[] b) {
         double[] out = new double[w.length];

         for (int r = 0; r < w.length; r++) {
            double sum = b[r];
            double[] row = w[r];

            for (int c = 0; c < in.length; c++) {
               sum += row[c] * in[c];
            }

            out[r] = sum;
         }

         return out;
      }

      public static AppleHolyWorldRotation.Model parse(InputStreamReader isr) throws IOException {
         AppleHolyWorldRotation.Model m = new AppleHolyWorldRotation.Model();
         List<AppleHolyWorldRotation.Linear> inpList = new ArrayList<>();
         List<AppleHolyWorldRotation.GruCell> gruList = new ArrayList<>();
         JsonReader r = new JsonReader(isr);

         try {
            r.beginObject();

            while (r.hasNext()) {
               String name = r.nextName();
               switch (name) {
                  case "format":
                     String fmt = r.nextString();
                     if (!"neurotest-motor-v1".equals(fmt)) {
                        throw new IllegalStateException("Unexpected format: " + fmt);
                     }
                     break;
                  case "config":
                     m.FrdbNC3KHiy(r);
                     break;
                  case "norm":
                     r.beginObject();

                     while (r.hasNext()) {
                        String k = r.nextName();
                        if ("mean".equals(k)) {
                           m.mean = yAbV5PJZeD(r);
                        } else if ("var".equals(k)) {
                           m.var = yAbV5PJZeD(r);
                        } else {
                           r.skipValue();
                        }
                     }

                     r.endObject();
                     break;
                  case "inp":
                     r.beginArray();

                     while (r.hasNext()) {
                        inpList.add(ZMaA1eyd(r));
                     }

                     r.endArray();
                     break;
                  case "gru":
                     r.beginArray();

                     while (r.hasNext()) {
                        gruList.add(iNdXFFomAh2(r));
                     }

                     r.endArray();
                     break;
                  case "heads":
                     m.cfNVrNgeP(r);
                     break;
                  case "golden":
                     m.WApwhwNN(r);
                     break;
                  default:
                     r.skipValue();
               }
            }

            r.endObject();
         } catch (Throwable var10) {
            try {
               r.close();
            } catch (Throwable var9) {
               var10.addSuppressed(var9);
            }

            throw var10;
         }

         r.close();
         m.inpLayers = inpList.toArray(new AppleHolyWorldRotation.Linear[0]);
         m.gruCells = gruList.toArray(new AppleHolyWorldRotation.GruCell[0]);
         m.i6nEVFLJtKzP();
         return m;
      }

      public void FrdbNC3KHiy(JsonReader r) throws IOException {
         r.beginObject();

         while (r.hasNext()) {
            switch (r.nextName()) {
               case "n_features":
                  this.nFeatures = r.nextInt();
                  break;
               case "mlp_hidden":
                  this.mlpHidden = r.nextInt();
                  break;
               case "gru_hidden":
                  this.gruHidden = r.nextInt();
                  break;
               case "gru_layers":
                  this.layers = r.nextInt();
                  break;
               case "mix":
                  this.mix = r.nextInt();
                  break;
               case "latency":
                  this.latency = r.nextInt();
                  break;
               case "asinh_scale":
                  this.asinhScale = r.nextDouble();
                  break;
               case "act_scale":
                  double[] arr = yAbV5PJZeD(r);
                  this.actScaleYaw = arr[0];
                  this.actScalePitch = arr.length > 1 ? arr[1] : arr[0];
                  break;
               case "inside_sharp":
                  this.insideSharp = r.nextDouble();
                  break;
               case "max_cmd_yaw":
                  this.maxCmdYaw = r.nextDouble();
                  break;
               case "max_cmd_pitch":
                  this.maxCmdPitch = r.nextDouble();
                  break;
               case "peak_decay":
                  this.peakDecay = r.nextDouble();
                  break;
               case "zero_eps":
                  this.zeroEps = r.nextDouble();
                  break;
               case "act_quant":
                  this.actQuantRound = "round".equals(r.nextString());
                  break;
               case "use_player":
                  this.usePlayer = r.nextBoolean();
                  break;
               case "log_sigma_min":
                  this.logSigmaMin = r.nextDouble();
                  break;
               case "log_sigma_max":
                  this.logSigmaMax = r.nextDouble();
                  break;
               case "act_residual":
                  this.actResidual = r.nextBoolean();
                  break;
               case "envelope":
                  this.Ivt1ECi(r);
                  break;
               default:
                  r.skipValue();
            }
         }

         r.endObject();
      }

      public void Ivt1ECi(JsonReader r) throws IOException {
         if (r.peek() == JsonToken.NULL) {
            r.nextNull();
         } else {
            r.beginObject();

            while (r.hasNext()) {
               switch (r.nextName()) {
                  case "edges_counts":
                     this.envEdges = yAbV5PJZeD(r);
                     break;
                  case "caps_yaw_counts":
                     this.envCapsYaw = yAbV5PJZeD(r);
                     break;
                  case "caps_pitch_counts":
                     this.envCapsPitch = yAbV5PJZeD(r);
                     break;
                  default:
                     r.skipValue();
               }
            }

            r.endObject();
         }
      }

      public void cfNVrNgeP(JsonReader r) throws IOException {
         r.beginObject();

         while (r.hasNext()) {
            String k = r.nextName();
            AppleHolyWorldRotation.Linear lin = ZMaA1eyd(r);
            switch (k) {
               case "pi":
                  this.piHead = lin;
                  break;
               case "mu":
                  this.muHead = lin;
                  break;
               case "log_sigma":
                  this.logSigmaHead = lin;
                  break;
               case "rho":
                  this.rhoHead = lin;
                  break;
               case "pause":
                  this.pauseHead = lin;
            }
         }

         r.endObject();
      }

      public void WApwhwNN(JsonReader r) throws IOException {
         r.beginArray();

         while (r.hasNext()) {
            AppleHolyWorldRotation.GoldenTick gt = new AppleHolyWorldRotation.GoldenTick();
            r.beginObject();

            while (r.hasNext()) {
               switch (r.nextName()) {
                  case "features":
                     gt.features = yAbV5PJZeD(r);
                     break;
                  case "pi":
                     gt.pi = yAbV5PJZeD(r);
                     break;
                  case "mu":
                     gt.mu = F2fRZ30yS(r);
                     break;
                  case "log_sigma":
                     gt.logSigma = F2fRZ30yS(r);
                     break;
                  case "rho":
                     gt.rho = yAbV5PJZeD(r);
                     break;
                  case "pause":
                     gt.pause = r.nextDouble();
                     break;
                  case "hidden_out":
                     gt.hiddenOut = yAbV5PJZeD(r);
                     break;
                  default:
                     r.skipValue();
               }
            }

            r.endObject();
            this.golden.add(gt);
         }

         r.endArray();
      }

      public void i6nEVFLJtKzP() {
         if (this.nFeatures != 47) {
            throw new IllegalStateException("Expected 47 features, got " + this.nFeatures);
         }

         if (this.usePlayer) {
            throw new IllegalStateException("Player-conditioned motor.json is not supported");
         }

         if (this.actScaleYaw <= 0.0) {
            this.actScaleYaw = this.asinhScale;
         }

         if (this.actScalePitch <= 0.0) {
            this.actScalePitch = this.asinhScale;
         }

         this.maxRawYaw = AppleHolyWorldRotation.HxW2RbWL(this.maxCmdYaw / this.actScaleYaw);
         this.maxRawPitch = AppleHolyWorldRotation.HxW2RbWL(this.maxCmdPitch / this.actScalePitch);
      }

      public static AppleHolyWorldRotation.Linear ZMaA1eyd(JsonReader r) throws IOException {
         double[][] w = null;
         double[] b = null;
         r.beginObject();

         while (r.hasNext()) {
            switch (r.nextName()) {
               case "w":
                  w = F2fRZ30yS(r);
                  break;
               case "b":
                  b = yAbV5PJZeD(r);
                  break;
               default:
                  r.skipValue();
            }
         }

         r.endObject();
         return new AppleHolyWorldRotation.Linear(w, b);
      }

      public static AppleHolyWorldRotation.GruCell iNdXFFomAh2(JsonReader r) throws IOException {
         double[][] wIh = null;
         double[][] wHh = null;
         double[] bIh = null;
         double[] bHh = null;
         r.beginObject();

         while (r.hasNext()) {
            switch (r.nextName()) {
               case "w_ih":
                  wIh = F2fRZ30yS(r);
                  break;
               case "w_hh":
                  wHh = F2fRZ30yS(r);
                  break;
               case "b_ih":
                  bIh = yAbV5PJZeD(r);
                  break;
               case "b_hh":
                  bHh = yAbV5PJZeD(r);
                  break;
               default:
                  r.skipValue();
            }
         }

         r.endObject();
         return new AppleHolyWorldRotation.GruCell(wIh, wHh, bIh, bHh);
      }

      public static double[] yAbV5PJZeD(JsonReader r) throws IOException {
         double[] arr = new double[32];
         int n = 0;
         r.beginArray();

         for (; r.hasNext(); arr[n++] = r.nextDouble()) {
            if (n == arr.length) {
               arr = Arrays.copyOf(arr, n * 2);
            }
         }

         r.endArray();
         return Arrays.copyOf(arr, n);
      }

      public static double[][] F2fRZ30yS(JsonReader r) throws IOException {
         List<double[]> rows = new ArrayList<>();
         r.beginArray();

         while (r.hasNext()) {
            rows.add(yAbV5PJZeD(r));
         }

         r.endArray();
         return rows.toArray(new double[0][]);
      }
   }

   @Environment(EnvType.CLIENT)

   public static final class Prediction {
      public final double[] pi;
      public final double[][] mu;
      public final double[][] logSigma;
      public final double[] rho;
      public final double pause;

      public Prediction(double[] pi, double[][] mu, double[][] logSigma, double[] rho, double pause) {
         this.pi = pi;
         this.mu = mu;
         this.logSigma = logSigma;
         this.rho = rho;
         this.pause = pause;
      }
   }

   @Environment(EnvType.CLIENT)

   public static final class TargetSnapshot {
      public double curYaw;
      public double curPitch;
      public double aimYaw;
      public double aimPitch;
      public double boxYawMin;
      public double boxYawMax;
      public double boxPitchMin;
      public double boxPitchMax;
      public double distance;
   }
}
