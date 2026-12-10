package dev.wtfpolar.module.impl.combat.aura.rotation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
@Environment(EnvType.CLIENT)

public final class AppleCameraNet {
   public static final String EXPECTED_FORMAT = "neurotest-bc-camera-v1";
   public static final double REF_TOL_FEATURES = 1.0E-4;
   public static final double REF_TOL_LOGITS = 0.002;
   public int nf;
   public int hidden;
   public int layers;
   public int embDim;
   public int nb;
   public int ncls;
   public int clip;
   public int window;
   public boolean keysNow;
   public boolean intentEnabled;
   public int[] dropFeatures = new int[0];
   public double intentErrK;
   public volatile double intentHold = -1.0;
   public double[] intentErrEdges;
   public double[] intentErrProbs;
   public double guardMargin;
   public double guardFront = 45.0;
   public boolean guardMaskMode;
   public double[][] subTableP;
   public AppleCameraNet.LimitsConfig limits;
   public double temperature = 1.0;
   public double[] edges;
   public AppleCameraNet.LinearLayer inpLayer;
   public double[] inpBias;
   public double[] pemb0;
   public AppleCameraNet.LinearLayer[] rnnWih;
   public AppleCameraNet.LinearLayer[] rnnWhh;
   public double[][] rnnBih;
   public double[][] rnnBhh;
   public AppleCameraNet.LinearLayer yaw0;
   public AppleCameraNet.LinearLayer yaw2;
   public AppleCameraNet.LinearLayer pitch0;
   public AppleCameraNet.LinearLayer pitch2;
   public double[][] yembWeight;
   public double[] yaw0Bias;
   public double[] yaw2Bias;
   public double[] pitch0Bias;
   public double[] pitch2Bias;
   public String summary = "";
   public String source = "?";
   public AppleCameraNet.Discriminator[] discriminators = new AppleCameraNet.Discriminator[0];
   public int guideN;
   public double guideLambda;

   public static AppleCameraNet load(InputStream stream) throws IOException {
      InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);

      JsonObject root;
      try {
         root = JsonParser.parseReader(reader).getAsJsonObject();
      } catch (Throwable var16) {
         try {
            reader.close();
         } catch (Throwable var15) {
            var16.addSuppressed(var15);
         }

         throw var16;
      }

      reader.close();
      String var17 = root.get("format").getAsString();
      if (!"neurotest-bc-camera-v1".equals(var17)) {
         throw new IOException("Unexpected format " + var17 + ", expected neurotest-bc-camera-v1");
      }

      AppleCameraNet net = new AppleCameraNet();
      net.nf = root.get("nf").getAsInt();
      net.hidden = root.get("h").getAsInt();
      net.layers = root.get("layers").getAsInt();
      net.embDim = root.get("emb").getAsInt();
      net.nb = root.get("nb").getAsInt();
      net.ncls = root.get("ncls").getAsInt();
      net.clip = root.get("clip").getAsInt();
      net.window = root.get("window").getAsInt();
      net.keysNow = root.has("keys_now") && root.get("keys_now").getAsBoolean();
      net.intentEnabled = root.has("intent") && root.get("intent").getAsBoolean();
      if (root.has("intent_hold") && root.get("intent_hold").isJsonObject()) {
         net.intentHold = root.getAsJsonObject("intent_hold").get("ref").getAsDouble();
      }

      if (root.has("intent_err") && root.get("intent_err").isJsonObject()) {
         JsonObject intentErr = root.getAsJsonObject("intent_err");
         net.intentErrK = intentErr.get("k").getAsDouble();
         net.intentErrEdges = SzN1EHF(intentErr.getAsJsonArray("edges"));
         net.intentErrProbs = SzN1EHF(intentErr.getAsJsonArray("p"));
      }

      if (root.has("guard") && root.get("guard").isJsonObject()) {
         JsonObject guard = root.getAsJsonObject("guard");
         net.guardMargin = guard.get("m").getAsDouble();
         net.guardFront = guard.get("front").getAsDouble();
         net.guardMaskMode = guard.has("mode") && "mask".equals(guard.get("mode").getAsString());
         JsonObject ref = guard.getAsJsonObject("ref");
         JsonArray refX = ref.getAsJsonArray("x");
         JsonArray refD = ref.getAsJsonArray("d");
         JsonArray refOut = ref.getAsJsonArray("out");
         double maxErr = 0.0;

         for (int i = 0; i < refX.size(); i++) {
            double[] d = SzN1EHF(refD.get(i).getAsJsonArray());
            double[] out = SzN1EHF(refOut.get(i).getAsJsonArray());
            double[] pred = net.applyGuard(SzN1EHF(refX.get(i).getAsJsonArray()), d[0], d[1]);
            maxErr = Math.max(maxErr, Math.max(Math.abs(pred[0] - out[0]), Math.abs(pred[1] - out[1])));
         }

         if (!(maxErr < 1.0E-6)) {
            throw new IOException("Guard reference mismatch: max |delta| " + maxErr);
         }
      }

      if (root.has("sub_table") && root.get("sub_table").isJsonObject()) {
         JsonArray pArr = root.getAsJsonObject("sub_table").getAsJsonArray("p");
         net.subTableP = new double[pArr.size()][];

         for (int i = 0; i < pArr.size(); i++) {
            net.subTableP[i] = SzN1EHF(pArr.get(i).getAsJsonArray());
         }
      }

      if (root.has("drop")) {
         JsonArray dropArr = root.getAsJsonArray("drop");
         net.dropFeatures = new int[dropArr.size()];

         for (int i = 0; i < dropArr.size(); i++) {
            net.dropFeatures[i] = dropArr.get(i).getAsInt();
         }
      }

      JsonArray edgesArr = root.getAsJsonArray("edges");
      net.edges = new double[edgesArr.size()];

      for (int i = 0; i < edgesArr.size(); i++) {
         net.edges[i] = edgesArr.get(i).getAsDouble();
      }

      if (root.has("limits") && root.get("limits").isJsonObject()) {
         net.limits = qcqdLj7jR(root.getAsJsonObject("limits"), net);
      }

      JsonObject weights = root.getAsJsonObject("weights");
      net.inpLayer = ESXYdBGT(weights, "inp.0.weight");
      net.inpBias = KRxvkK(weights, "inp.0.bias");
      net.pemb0 = KRxvkK(weights, "pemb0");
      net.rnnWih = new AppleCameraNet.LinearLayer[net.layers];
      net.rnnWhh = new AppleCameraNet.LinearLayer[net.layers];
      net.rnnBih = new double[net.layers][];
      net.rnnBhh = new double[net.layers][];

      for (int l = 0; l < net.layers; l++) {
         net.rnnWih[l] = ESXYdBGT(weights, "rnn.weight_ih_l" + l);
         net.rnnWhh[l] = ESXYdBGT(weights, "rnn.weight_hh_l" + l);
         net.rnnBih[l] = KRxvkK(weights, "rnn.bias_ih_l" + l);
         net.rnnBhh[l] = KRxvkK(weights, "rnn.bias_hh_l" + l);
      }

      net.yaw0 = ESXYdBGT(weights, "yaw.0.weight");
      net.yaw0Bias = KRxvkK(weights, "yaw.0.bias");
      net.yaw2 = ESXYdBGT(weights, "yaw.2.weight");
      net.yaw2Bias = KRxvkK(weights, "yaw.2.bias");
      net.pitch0 = ESXYdBGT(weights, "pitch.0.weight");
      net.pitch0Bias = KRxvkK(weights, "pitch.0.bias");
      net.pitch2 = ESXYdBGT(weights, "pitch.2.weight");
      net.pitch2Bias = KRxvkK(weights, "pitch.2.bias");
      net.yembWeight = oogQXRsTEX2N(weights, "yemb.weight");
      if (root.has("guide") && !root.get("guide").isJsonNull()) {
         UDtreCGNY2(root.getAsJsonObject("guide"), net);
      }

      net.source = root.get("source").getAsString().replace(',', ';') + (net.hasGuide() ? "+guide" + net.discriminators.length : "");
      net.summary = net.ZOWkiqNKLg(root.getAsJsonArray("ref"));
      return net;
   }

   public static AppleCameraNet.LimitsConfig qcqdLj7jR(JsonObject limitsObj, AppleCameraNet net) throws IOException {
      AppleCameraNet.LimitsConfig cfg = new AppleCameraNet.LimitsConfig();
      JsonArray players = limitsObj.getAsJsonArray("players");
      cfg.players = new double[players.size()][];

      for (int i = 0; i < players.size(); i++) {
         cfg.players[i] = SzN1EHF(players.get(i).getAsJsonArray());
      }

      JsonObject win = limitsObj.getAsJsonObject("window");
      double[] huge = SzN1EHF(win.getAsJsonArray("huge"));
      double[] flip = SzN1EHF(win.getAsJsonArray("flip"));
      cfg.hugeLow = huge[0];
      cfg.hugeHigh = huge[1];
      cfg.flipLow = flip[0];
      cfg.flipHigh = flip[1];
      cfg.bigThreshold = limitsObj.get("big").getAsDouble();
      cfg.flipThreshold = limitsObj.get("flip").getAsDouble();
      cfg.histSize = limitsObj.get("hist").getAsInt();
      JsonArray ref = limitsObj.getAsJsonArray("ref");
      double maxErr = 0.0;
      int classDiffs = 0;

      for (int i = 0; i < ref.size(); i++) {
         JsonObject item = ref.get(i).getAsJsonObject();
         JsonArray h = item.getAsJsonArray("h");
         int n = h.size();
         double[] hy = new double[n];
         double[] hp = new double[n];
         boolean[] hm = new boolean[n];

         for (int j = 0; j < n; j++) {
            double[] row = SzN1EHF(h.get(j).getAsJsonArray());
            hy[j] = row[0];
            hp[j] = row[1];
            hm[j] = row[2] > 0.5;
         }

         double[] out = cfg.computeBounds(
            hy, hp, hm, n, cfg.players[item.get("player").getAsInt()], item.get("u_big").getAsDouble(), item.get("u_flip").getAsDouble()
         );
         double[] expected = SzN1EHF(item.getAsJsonArray("out"));

         for (int k = 0; k < 4; k++) {
            maxErr = Math.max(maxErr, Math.abs(out[k] - expected[k]));
         }

         double[] zeros = new double[net.ncls];
         double[] maskedYaw = net.psTovUq(zeros, out[0], out[1]);
         double[] maskedPitch = net.psTovUq(zeros, out[2], out[3]);
         double[] allowYaw = SzN1EHF(item.getAsJsonArray("allow_yaw"));
         double[] allowPitch = SzN1EHF(item.getAsJsonArray("allow_pitch"));

         for (int c = 0; c < net.ncls; c++) {
            if (maskedYaw[c] > -1.0E8 != allowYaw[c] > 0.5 || maskedPitch[c] > -1.0E8 != allowPitch[c] > 0.5) {
               classDiffs++;
            }
         }
      }

      if (maxErr < 1.0E-6 && classDiffs <= 0) {
         return cfg;
      } else {
         throw new IOException("Limits reference mismatch: max |delta| " + maxErr + ", diffs " + classDiffs);
      }
   }

   public static void UDtreCGNY2(JsonObject guide, AppleCameraNet net) throws IOException {
      net.guideN = guide.get("n").getAsInt();
      net.guideLambda = guide.get("lam").getAsDouble();
      JsonArray discsArr = guide.getAsJsonArray("discs");
      net.discriminators = new AppleCameraNet.Discriminator[discsArr.size()];
      JsonArray refRows = guide.getAsJsonArray("ref_rows");
      double maxErr = 0.0;

      for (int i = 0; i < discsArr.size(); i++) {
         JsonObject discObj = discsArr.get(i).getAsJsonObject();
         JsonObject wObj = discObj.getAsJsonObject("weights");
         AppleCameraNet.Discriminator disc = new AppleCameraNet.Discriminator();
         double[] cols = SzN1EHF(discObj.getAsJsonArray("cols"));
         disc.cols = new int[cols.length];

         for (int c = 0; c < cols.length; c++) {
            disc.cols[c] = (int)cols[c];
         }

         disc.hidden = discObj.get("h").getAsInt();
         disc.inpWeight = ESXYdBGT(wObj, "inp.0.weight");
         disc.inpBias = KRxvkK(wObj, "inp.0.bias");
         disc.rnnWih = ESXYdBGT(wObj, "rnn.weight_ih_l0");
         disc.rnnWhh = ESXYdBGT(wObj, "rnn.weight_hh_l0");
         disc.rnnBih = KRxvkK(wObj, "rnn.bias_ih_l0");
         disc.rnnBhh = KRxvkK(wObj, "rnn.bias_hh_l0");
         disc.outWeight = oogQXRsTEX2N(wObj, "out.weight")[0];
         disc.outBias = KRxvkK(wObj, "out.bias")[0];
         net.discriminators[i] = disc;
         double[] refScores = SzN1EHF(discObj.getAsJsonArray("ref_scores"));
         double[] h = new double[disc.hidden];

         for (int r = 0; r < refRows.size(); r++) {
            h = disc.step(h, disc.encode(SzN1EHF(refRows.get(r).getAsJsonArray())));
            maxErr = Math.max(maxErr, Math.abs(disc.score(h) - refScores[r]));
         }
      }

      if (!(maxErr <= 0.002)) {
         throw new IOException("Discriminator reference mismatch: max |delta| " + maxErr);
      }
   }

   public AppleCameraNet.State newState() {
      return new AppleCameraNet.State();
   }

   public boolean hasGuide() {
      return this.discriminators.length > 0 && this.guideN > 1;
   }

   public double[] extractFeatures(AppleCameraNet.State state, double grid) {
      int size = state.size();
      AppleCameraNet.Sample[] samples = new AppleCameraNet.Sample[size];

      for (int i = 0; i < size; i++) {
         samples[i] = state.getRecent(size - 1 - i);
      }

      double[] feat = new double[this.nf];
      AppleCameraNet.Sample cur = samples[size - 1];
      double my = cur.mvOk ? cur.my : 0.0;
      double mp = cur.mvOk ? cur.mp : 0.0;
      feat[0] = GgYtEu2Yj(my / 10.0, -6.0, 6.0);
      feat[1] = lkuNNwRkaVtQ(my / 0.5) / 4.0;
      feat[2] = GgYtEu2Yj(mp / 10.0, -6.0, 6.0);
      feat[3] = lkuNNwRkaVtQ(mp / 0.5) / 4.0;
      feat[4] = cur.mvOk ? 1.0 : 0.0;
      feat[5] = cur.pitch / 90.0;
      feat[6] = Math.log(grid / 0.15);
      boolean[] idle = new boolean[size];
      boolean[] moving = new boolean[size];

      for (int i = 0; i < size; i++) {
         double sy = samples[i].mvOk ? samples[i].my : 0.0;
         double sp = samples[i].mvOk ? samples[i].mp : 0.0;
         moving[i] = sy != 0.0 || sp != 0.0;
         idle[i] = !moving[i];
      }

      feat[7] = this.okJcEMc(this.iXpoZwbIf(idle));
      feat[8] = this.okJcEMc(this.iXpoZwbIf(moving));
      feat[9] = cur.onGround ? 1.0 : 0.0;
      feat[10] = cur.hcoll ? 1.0 : 0.0;

      for (int k = 0; k < 7; k++) {
         feat[11 + k] = cur.keys >> k & 1;
      }

      double yawRad = Math.toRadians(cur.yaw);
      double[] fwd = new double[]{-Math.sin(yawRad), 0.0, Math.cos(yawRad)};
      double[] strafe = new double[]{-Math.cos(yawRad), 0.0, -Math.sin(yawRad)};
      AppleCameraNet.Sample prev = size > 1 ? samples[size - 2] : null;
      double dx = prev == null ? 0.0 : DZ9o0LszvM(cur.x - prev.x);
      double dy = prev == null ? 0.0 : DZ9o0LszvM(cur.y - prev.y);
      double dz = prev == null ? 0.0 : DZ9o0LszvM(cur.z - prev.z);
      feat[18] = GgYtEu2Yj((dx * fwd[0] + dz * fwd[2]) / 0.3, -3.0, 3.0);
      feat[19] = GgYtEu2Yj((dx * strafe[0] + dz * strafe[2]) / 0.3, -3.0, 3.0);
      feat[20] = GgYtEu2Yj(dy / 0.3, -3.0, 3.0);
      boolean[] hasTarget = new boolean[size];
      double[] aimYaws = new double[size];
      double[] aimPitches = new double[size];

      for (int i = 0; i < size; i++) {
         AppleCameraNet.Sample s = samples[i];
         hasTarget[i] = s.tgtId >= 0 && dZ7ZsvAA(s.tx, s.ty, s.tz) && dZ7ZsvAA(s.x, s.y, s.z);
         double[] rel = qaOPqJmpC(s, hasTarget[i]);
         double[] ang = RjL9NqEeW(rel[0], rel[1], rel[2]);
         aimYaws[i] = ang[0];
         aimPitches[i] = ang[1];
      }

      boolean tgtOk = hasTarget[size - 1];
      double[] rel = qaOPqJmpC(cur, tgtOk);
      double tgtH = cur.tgtSneak ? 1.5 : 1.8;
      double yawErr = tgtOk ? SNrfeMb6Qxze(aimYaws[size - 1] - cur.yaw) : 0.0;
      double pitchErr = tgtOk ? aimPitches[size - 1] - cur.pitch : 0.0;
      double topPitch = RjL9NqEeW(rel[0], rel[1] + tgtH / 2.0, rel[2])[1];
      double botPitch = RjL9NqEeW(rel[0], rel[1] - tgtH / 2.0, rel[2])[1];
      double horizDist = Math.max(Math.hypot(rel[0], rel[2]), 0.05);
      double dist3 = Math.max(Math.sqrt(rel[0] * rel[0] + rel[1] * rel[1] + rel[2] * rel[2]), 0.05);
      feat[21] = tgtOk ? 1.0 : 0.0;
      feat[22] = GgYtEu2Yj(yawErr / 30.0, -6.0, 6.0);
      feat[23] = lkuNNwRkaVtQ(yawErr / 2.0) / 3.0;
      feat[24] = GgYtEu2Yj(pitchErr / 30.0, -6.0, 6.0);
      feat[25] = lkuNNwRkaVtQ(pitchErr / 2.0) / 3.0;
      feat[26] = tgtOk ? lkuNNwRkaVtQ((topPitch - cur.pitch) / 2.0) / 3.0 : 0.0;
      feat[27] = tgtOk ? lkuNNwRkaVtQ((botPitch - cur.pitch) / 2.0) / 3.0 : 0.0;
      feat[28] = tgtOk ? Math.log(Math.toDegrees(Math.atan(0.3 / horizDist))) / 3.0 : 0.0;
      feat[29] = tgtOk ? Math.log(dist3) / 2.0 : 0.0;
      if (tgtOk) {
         feat[30] = J8mgAV4ZhoNK(QRqLxo(cur), jnYpRDGIGpo(cur.yaw, cur.pitch), new double[]{cur.tx, cur.ty, cur.tz}, tgtH) ? 1.0 : 0.0;
      }

      boolean[] sameTarget = new boolean[size];
      boolean[] targetSwitch = new boolean[size];

      for (int i = 0; i < size; i++) {
         sameTarget[i] = hasTarget[i] && i > 0 && hasTarget[i - 1] && samples[i].tgtId == samples[i - 1].tgtId;
         targetSwitch[i] = hasTarget[i] && !sameTarget[i] || !hasTarget[i];
      }

      boolean same = sameTarget[size - 1];
      if (same) {
         feat[31] = lkuNNwRkaVtQ(SNrfeMb6Qxze(aimYaws[size - 1] - aimYaws[size - 2]) / 0.5) / 4.0;
         feat[32] = lkuNNwRkaVtQ((aimPitches[size - 1] - aimPitches[size - 2]) / 0.5) / 4.0;
         double tdx = DZ9o0LszvM(cur.tx - prev.tx);
         double tdy = DZ9o0LszvM(cur.ty - prev.ty);
         double tdz = DZ9o0LszvM(cur.tz - prev.tz);
         feat[33] = GgYtEu2Yj((tdx * fwd[0] + tdz * fwd[2]) / 0.3, -3.0, 3.0);
         feat[34] = GgYtEu2Yj((tdx * strafe[0] + tdz * strafe[2]) / 0.3, -3.0, 3.0);
         feat[35] = GgYtEu2Yj(tdy / 0.3, -3.0, 3.0);
      }

      feat[36] = tgtOk && cur.tgtSneak ? 1.0 : 0.0;
      feat[37] = tgtOk ? Math.min(cur.nCand, 3) / 3.0 : 0.0;
      feat[38] = tgtOk && !same ? 1.0 : 0.0;
      feat[39] = tgtOk ? this.okJcEMc(this.iXpoZwbIf(targetSwitch)) : 0.0;
      boolean[] attacked = new boolean[size];

      for (int i = 0; i < size; i++) {
         attacked[i] = samples[i].attack;
      }

      feat[40] = cur.attack ? 1.0 : 0.0;
      feat[41] = this.okJcEMc(this.iXpoZwbIf(attacked));
      if (this.nf >= 43) {
         feat[42] = GgYtEu2Yj(this.iXpoZwbIf(attacked) / 10.0, 0.0, 1.0);
      }

      return feat;
   }

   public double[] buildInputVector(double[] feat, int keysNowMask) {
      double[] out = new double[this.nf + this.WBFIcU1btm()];
      System.arraycopy(feat, 0, out, 0, this.nf);

      for (int idx : this.dropFeatures) {
         out[idx] = 0.0;
      }

      int offset = this.nf;
      if (this.keysNow) {
         for (int k = 0; k < 7; k++) {
            out[offset++] = keysNowMask >> k & 1;
         }
      }

      if (this.intentEnabled) {
         out[offset] = this.hN47qOjwA(feat);
      }

      return out;
   }

   public double[] sampleAction(AppleCameraNet.State state, double[] inputVec, double grid, Random rng) {
      double[] h = this.FHfMOFGvPX(state, inputVec);
      int yCls = this.Kja8W4bwl(this.P3LENh(state, h), rng.nextDouble());
      int pCls = this.Kja8W4bwl(this.PwEpoFLs(state, h, yCls), rng.nextDouble());
      return new double[]{this.wpRKxo5HPihM(yCls, grid, rng), this.wpRKxo5HPihM(pCls, grid, rng)};
   }

   public double[] sampleActionWithGuardMask(AppleCameraNet.State state, double[] feat, double[] inputVec, double grid, Random rng) {
      double[] bounds = this.lhg4NjLX4i(feat);
      double[] h = this.FHfMOFGvPX(state, inputVec);
      int yCls = this.Kja8W4bwl(this.psTovUq(this.P3LENh(state, h), bounds[0], bounds[1]), rng.nextDouble());
      int pCls = this.Kja8W4bwl(this.psTovUq(this.PwEpoFLs(state, h, yCls), bounds[2], bounds[3]), rng.nextDouble());
      double dy = GgYtEu2Yj(this.wpRKxo5HPihM(yCls, grid, rng), bounds[0], bounds[1]);
      double dp = GgYtEu2Yj(this.wpRKxo5HPihM(pCls, grid, rng), bounds[2], bounds[3]);
      return new double[]{dy, dp};
   }

   public double[] sampleActionWithLimits(AppleCameraNet.State state, double[] feat, double[] inputVec, double grid, Random rng) {
      AppleCameraNet.LimitsConfig lim = this.limits;
      if (state.limPlayer == null) {
         state.limPlayer = lim.players[rng.nextInt(lim.players.length)];
         state.limHistYaw = new double[lim.histSize];
         state.limHistPitch = new double[lim.histSize];
         state.limHistOk = new boolean[lim.histSize];
      }

      if (state.limHistCount == lim.histSize) {
         System.arraycopy(state.limHistYaw, 1, state.limHistYaw, 0, lim.histSize - 1);
         System.arraycopy(state.limHistPitch, 1, state.limHistPitch, 0, lim.histSize - 1);
         System.arraycopy(state.limHistOk, 1, state.limHistOk, 0, lim.histSize - 1);
         state.limHistCount--;
      }

      state.limHistYaw[state.limHistCount] = Math.sinh(feat[1] * 4.0) * 0.5;
      state.limHistPitch[state.limHistCount] = Math.sinh(feat[3] * 4.0) * 0.5;
      state.limHistOk[state.limHistCount] = feat[4] > 0.5;
      state.limHistCount++;
      double[] bounds = lim.computeBounds(
         state.limHistYaw, state.limHistPitch, state.limHistOk, state.limHistCount, state.limPlayer, rng.nextDouble(), rng.nextDouble()
      );
      double[] h = this.FHfMOFGvPX(state, inputVec);
      int yCls = this.Kja8W4bwl(this.psTovUq(this.psTovUq(this.P3LENh(state, h), bounds[0], bounds[1]), bounds[0], bounds[1]), rng.nextDouble());
      int pCls = this.Kja8W4bwl(this.psTovUq(this.psTovUq(this.PwEpoFLs(state, h, yCls), bounds[2], bounds[3]), bounds[2], bounds[3]), rng.nextDouble());
      double rawDy = this.wpRKxo5HPihM(yCls, grid, rng);
      double rawDp = this.wpRKxo5HPihM(pCls, grid, rng);
      return new double[]{GgYtEu2Yj(rawDy, bounds[0], bounds[1]), GgYtEu2Yj(rawDp, bounds[2], bounds[3])};
   }

   public double[] sampleActionGuided(AppleCameraNet.State state, double[] feat, double[] inputVec, double grid, Random rng) {
      for (int i = 0; i < this.discriminators.length; i++) {
         state.discHidden[i] = this.discriminators[i].step(state.discHidden[i], this.discriminators[i].encode(feat));
      }

      double[] h = this.FHfMOFGvPX(state, inputVec);
      double[] yLogits = this.P3LENh(state, h);
      int n = this.guideN;
      double[][] candidates = new double[n][];
      double[] scores = new double[n];
      double maxScore = Double.NEGATIVE_INFINITY;

      for (int i = 0; i < n; i++) {
         int yCls = this.Kja8W4bwl(yLogits, rng.nextDouble());
         int pCls = this.Kja8W4bwl(this.PwEpoFLs(state, h, yCls), rng.nextDouble());
         double dy = this.wpRKxo5HPihM(yCls, grid, rng);
         double dp = this.wpRKxo5HPihM(pCls, grid, rng);
         candidates[i] = new double[]{dy, dp};
         double[] nextFeat = fQZ0Hq(feat, dy, dp);
         double totalScore = 0.0;

         for (int d = 0; d < this.discriminators.length; d++) {
            AppleCameraNet.Discriminator disc = this.discriminators[d];
            totalScore += disc.score(disc.step(state.discHidden[d], disc.encode(nextFeat)));
         }

         scores[i] = this.guideLambda * totalScore;
         maxScore = Math.max(maxScore, scores[i]);
      }

      double sum = 0.0;

      for (int i = 0; i < n; i++) {
         scores[i] = Math.exp(scores[i] - maxScore);
         sum += scores[i];
      }

      double target = rng.nextDouble() * sum;
      double cum = 0.0;

      for (int i = 0; i < n; i++) {
         cum += scores[i];
         if (target < cum) {
            return candidates[i];
         }
      }

      return candidates[n - 1];
   }

   public double[] applyGuard(double[] feat, double dy, double dp) {
      if (this.guardMargin > 0.0 && !(feat[21] <= 0.5)) {
         double yawErr = BBgzu9jWgDvq(feat[23]);
         double topErr = BBgzu9jWgDvq(feat[26]);
         double botErr = BBgzu9jWgDvq(feat[27]);
         double boxAng = Math.exp(feat[28] * 3.0);
         if (!(Math.abs(yawErr) < this.guardFront)) {
            return new double[]{dy, dp};
         }

         double maxYaw = Math.max(Math.abs(yawErr), boxAng + this.guardMargin);
         double rem = yawErr - dy;
         if (Math.abs(rem) > maxYaw) {
            dy = yawErr - Math.signum(rem) * maxYaw;
         }

         double minP = Math.min(topErr - this.guardMargin, 0.0);
         double maxP = Math.max(botErr + this.guardMargin, 0.0);
         dp = Math.max(minP, Math.min(maxP, dp));
         return new double[]{dy, dp};
      } else {
         return new double[]{dy, dp};
      }
   }

   public static double[] quantizeStep(AppleCameraNet.State state, double dy, double dp, double grid, double currentPitch) {
      state.accumYaw += dy;
      state.accumPitch += dp;
      double qYaw = Math.rint(state.accumYaw / grid) * grid;
      double qPitch = Math.rint(state.accumPitch / grid) * grid;
      state.accumYaw -= qYaw;
      state.accumPitch -= qPitch;
      double clampedPitch = Math.max(-90.0, Math.min(90.0, currentPitch + qPitch));
      return new double[]{qYaw, clampedPitch - currentPitch};
   }

   public double[] lhg4NjLX4i(double[] feat) {
      double inf = 1.0E9;
      if (this.guardMargin > 0.0 && !(feat[21] <= 0.5) && Math.abs(BBgzu9jWgDvq(feat[23])) < this.guardFront) {
         double yawErr = BBgzu9jWgDvq(feat[23]);
         double topErr = BBgzu9jWgDvq(feat[26]);
         double botErr = BBgzu9jWgDvq(feat[27]);
         double halfWin = Math.max(Math.abs(yawErr), Math.exp(feat[28] * 3.0) + this.guardMargin);
         return new double[]{yawErr - halfWin, yawErr + halfWin, Math.min(topErr - this.guardMargin, 0.0), Math.max(botErr + this.guardMargin, 0.0)};
      } else {
         return new double[]{-inf, inf, -inf, inf};
      }
   }

   public double[] psTovUq(double[] logits, double minVal, double maxVal) {
      double[] masked = (double[])logits.clone();

      for (int c = 0; c < masked.length; c++) {
         if (this.IxpEUuEJOxY(c) < minVal || this.ljlho3Kw(c) > maxVal) {
            masked[c] = -1.0E9;
         }
      }

      for (double v : masked) {
         if (v > -1.0E8) {
            return masked;
         }
      }

      return logits;
   }

   public double ljlho3Kw(int cls) {
      if (cls == 0) {
         return 0.0;
      } else {
         return cls <= this.nb ? this.edges[cls - 1] : -this.edges[cls - this.nb];
      }
   }

   public double IxpEUuEJOxY(int cls) {
      if (cls == 0) {
         return 0.0;
      } else {
         return cls <= this.nb ? this.edges[cls] : -this.edges[cls - 1 - this.nb];
      }
   }

   public double[] FHfMOFGvPX(AppleCameraNet.State state, double[] inputVec) {
      int inLen = this.nf + this.WBFIcU1btm();
      double[] fullIn = state.fullInput = DVoEcMEMB7a(state.fullInput, inLen + this.embDim);
      System.arraycopy(inputVec, 0, fullIn, 0, inLen);
      System.arraycopy(this.pemb0, 0, fullIn, inLen, this.embDim);
      double[] h = state.inpOut = DVoEcMEMB7a(state.inpOut, this.inpLayer.outDim);
      linearAddBias(this.inpLayer, this.inpBias, fullIn, h);

      for (int i = 0; i < h.length; i++) {
         h[i] = gelu(h[i]);
      }

      for (int l = 0; l < this.layers; l++) {
         double[] rnnState = state.rnnHidden[l];
         double[] gIh = state.gIh = DVoEcMEMB7a(state.gIh, this.rnnWih[l].outDim);
         double[] gHh = state.gHh = DVoEcMEMB7a(state.gHh, this.rnnWhh[l].outDim);
         linearAddBias(this.rnnWih[l], this.rnnBih[l], h, gIh);
         linearAddBias(this.rnnWhh[l], this.rnnBhh[l], rnnState, gHh);

         for (int j = 0; j < this.hidden; j++) {
            double r = sigmoid(gIh[j] + gHh[j]);
            double z = sigmoid(gIh[this.hidden + j] + gHh[this.hidden + j]);
            double n = Math.tanh(gIh[2 * this.hidden + j] + r * gHh[2 * this.hidden + j]);
            rnnState[j] = (1.0 - z) * n + z * rnnState[j];
         }

         h = rnnState;
      }

      return h;
   }

   public double[] P3LENh(AppleCameraNet.State state, double[] h) {
      double[] mid = state.yawMid = DVoEcMEMB7a(state.yawMid, this.yaw0.outDim);
      double[] out = state.yawOut = DVoEcMEMB7a(state.yawOut, this.yaw2.outDim);
      linearAddBias(this.yaw0, this.yaw0Bias, h, mid);

      for (int i = 0; i < mid.length; i++) {
         mid[i] = gelu(mid[i]);
      }

      linearAddBias(this.yaw2, this.yaw2Bias, mid, out);
      return out;
   }

   public double[] PwEpoFLs(AppleCameraNet.State state, double[] h, int yCls) {
      double[] yEmb = this.yembWeight[yCls];
      double[] cat = state.pitchCat = DVoEcMEMB7a(state.pitchCat, h.length + yEmb.length);
      System.arraycopy(h, 0, cat, 0, h.length);
      System.arraycopy(yEmb, 0, cat, h.length, yEmb.length);
      double[] mid = state.pitchMid = DVoEcMEMB7a(state.pitchMid, this.pitch0.outDim);
      double[] out = state.pitchOut = DVoEcMEMB7a(state.pitchOut, this.pitch2.outDim);
      linearAddBias(this.pitch0, this.pitch0Bias, cat, mid);

      for (int i = 0; i < mid.length; i++) {
         mid[i] = gelu(mid[i]);
      }

      linearAddBias(this.pitch2, this.pitch2Bias, mid, out);
      return out;
   }

   public int Kja8W4bwl(double[] logits, double uniform) {
      double max = Double.NEGATIVE_INFINITY;

      for (double v : logits) {
         max = Math.max(max, v);
      }

      double sum = 0.0;
      double[] probs = new double[logits.length];

      for (int i = 0; i < probs.length; i++) {
         probs[i] = Math.exp(logits[i] - max);
         sum += probs[i];
      }

      if (this.temperature != 1.0) {
         double pZero = probs[0] / sum;
         double maxScaled = Double.NEGATIVE_INFINITY;

         for (int i = 1; i < probs.length; i++) {
            maxScaled = Math.max(maxScaled, logits[i] / this.temperature);
         }

         double nonZeroSum = 0.0;

         for (int i = 1; i < probs.length; i++) {
            probs[i] = Math.exp(logits[i] / this.temperature - maxScaled);
            nonZeroSum += probs[i];
         }

         for (int i = 1; i < probs.length; i++) {
            probs[i] = probs[i] / nonZeroSum * (1.0 - pZero);
         }

         probs[0] = pZero;
         sum = 1.0;
      }

      double cum = 0.0;
      double thresh = uniform * sum;

      for (int i = 0; i < probs.length; i++) {
         cum += probs[i];
         if (thresh < cum) {
            return i;
         }
      }

      return probs.length - 1;
   }

   public double wpRKxo5HPihM(int cls, double grid, Random rng) {
      if (cls == 0) {
         return 0.0;
      }

      boolean pos = cls <= this.nb;
      int idx = Math.max(0, Math.min(this.nb - 1, pos ? cls - 1 : cls - 1 - this.nb));
      double lo = Math.log(this.edges[idx]);
      double hi = Math.log(this.edges[idx + 1]);
      if (this.subTableP != null) {
         double[] subProbs = this.subTableP[cls];
         double u = rng.nextDouble();
         double cum = 0.0;
         int sub = subProbs.length - 1;

         for (int i = 0; i < subProbs.length; i++) {
            cum += subProbs[i];
            if (u < cum) {
               sub = i;
               break;
            }
         }

         double step = (hi - lo) / subProbs.length;
         lo += step * sub;
         hi = lo + step;
      }

      double cont = Math.exp(lo + (hi - lo) * rng.nextDouble());
      double qMin = Math.ceil(Math.exp(lo) / grid);
      double qMax = Math.ceil(Math.exp(hi) / grid) - 1.0;
      double u = rng.nextDouble();
      double val = qMax >= qMin ? (qMin + Math.floor(u * (qMax - qMin + 1.0))) * grid : cont;
      return pos ? val : -val;
   }

   public double hN47qOjwA(double[] feat) {
      if (this.intentHold >= 0.0) {
         return feat[21] > 0.5 ? this.intentHold : 0.0;
      }

      if (this.intentErrProbs == null) {
         return 1.0;
      }

      if (feat[21] <= 0.5) {
         return 0.0;
      }

      double err = Math.abs(Math.sinh(feat[23] * 3.0) * 2.0);
      int idx = 0;

      while (idx + 1 < this.intentErrEdges.length && this.intentErrEdges[idx + 1] <= err) {
         idx++;
      }

      idx = Math.min(idx, this.intentErrProbs.length - 1);
      return Math.min(1.0, this.intentErrK * this.intentErrProbs[idx]);
   }

   public int WBFIcU1btm() {
      return (this.keysNow ? 7 : 0) + (this.intentEnabled ? 1 : 0);
   }

   public String ZOWkiqNKLg(JsonArray refArr) throws IOException {
      double maxFeatDiff = 0.0;
      double maxLogitDiff = 0.0;
      int ticks = 0;

      for (JsonElement elem : refArr) {
         JsonObject ep = elem.getAsJsonObject();
         double grid = ep.get("grid").getAsDouble();
         double[] yaw = SzN1EHF(ep.getAsJsonArray("yaw"));
         double[] pitch = SzN1EHF(ep.getAsJsonArray("pitch"));
         double[] my = SzN1EHF(ep.getAsJsonArray("my"));
         double[] mp = SzN1EHF(ep.getAsJsonArray("mp"));
         double[] ok = SzN1EHF(ep.getAsJsonArray("ok"));
         JsonObject rec = ep.getAsJsonObject("rec");
         JsonArray posArr = rec.getAsJsonArray("pos");
         JsonArray tgtArr = rec.getAsJsonArray("tgt");
         double[] keys = SzN1EHF(rec.getAsJsonArray("keys"));
         double[] attack = SzN1EHF(rec.getAsJsonArray("attack"));
         double[] tgtId = SzN1EHF(rec.getAsJsonArray("tgt_id"));
         double[] nCand = SzN1EHF(rec.getAsJsonArray("n_cand"));
         double[] tgtSneak = SzN1EHF(rec.getAsJsonArray("tgt_sneak"));
         double[] onGround = SzN1EHF(rec.getAsJsonArray("on_ground"));
         double[] hcoll = SzN1EHF(rec.getAsJsonArray("hcoll"));
         JsonArray expectedFeat = ep.getAsJsonArray("G");
         int start = ep.get("start").getAsInt();
         JsonArray refLy = ep.getAsJsonArray("ly");
         JsonArray refLp = ep.getAsJsonArray("lp");
         double[] yc = SzN1EHF(ep.getAsJsonArray("yc"));
         AppleCameraNet.State state = this.newState();

         for (int t = 0; t < yaw.length; t++) {
            AppleCameraNet.Sample s = new AppleCameraNet.Sample();
            JsonArray p = posArr.get(t).getAsJsonArray();
            JsonArray tp = tgtArr.get(t).getAsJsonArray();
            s.x = QqaAJT7H(p.get(0).getAsDouble());
            s.y = QqaAJT7H(p.get(1).getAsDouble());
            s.z = QqaAJT7H(p.get(2).getAsDouble());
            s.tx = QqaAJT7H(tp.get(0).getAsDouble());
            s.ty = QqaAJT7H(tp.get(1).getAsDouble());
            s.tz = QqaAJT7H(tp.get(2).getAsDouble());
            s.keys = (int)keys[t];
            s.attack = attack[t] > 0.0;
            s.tgtId = (int)tgtId[t];
            s.nCand = (int)nCand[t];
            s.tgtSneak = tgtSneak[t] > 0.0;
            s.onGround = onGround[t] > 0.0;
            s.hcoll = hcoll[t] > 0.0;
            s.yaw = yaw[t];
            s.pitch = pitch[t];
            s.my = my[t];
            s.mp = mp[t];
            s.mvOk = ok[t] > 0.0;
            state.record(s);
            double[] feat = this.extractFeatures(state, grid);
            double[] refG = SzN1EHF(expectedFeat.get(t).getAsJsonArray());

            for (int j = 0; j < this.nf; j++) {
               maxFeatDiff = Math.max(maxFeatDiff, Math.abs(feat[j] - refG[j]));
            }

            if (t >= start) {
               double[] prevG = t == 0 ? new double[this.nf] : SzN1EHF(expectedFeat.get(t - 1).getAsJsonArray());
               double[] h = this.FHfMOFGvPX(state, this.buildInputVector(prevG, (int)keys[t]));
               double[] ly = this.P3LENh(state, h);
               double[] lp = this.PwEpoFLs(state, h, (int)yc[t - start]);
               double[] expLy = SzN1EHF(refLy.get(t - start).getAsJsonArray());
               double[] expLp = SzN1EHF(refLp.get(t - start).getAsJsonArray());

               for (int c = 0; c < this.ncls; c++) {
                  maxLogitDiff = Math.max(maxLogitDiff, Math.max(Math.abs(ly[c] - expLy[c]), Math.abs(lp[c] - expLp[c])));
               }
            }

            ticks++;
         }
      }

      String info = String.format("ref: %d ticks, max feat diff %.2e, logit diff %.2e", ticks, maxFeatDiff, maxLogitDiff);
      if (maxFeatDiff <= 1.0E-4 && maxLogitDiff <= 0.002) {
         return info;
      } else {
         throw new IOException("Reference verification failed: " + info);
      }
   }

   public static double[] fQZ0Hq(double[] feat, double dy, double dp) {
      double[] next = (double[])feat.clone();
      next[0] = GgYtEu2Yj(dy / 10.0, -6.0, 6.0);
      next[1] = lkuNNwRkaVtQ(dy / 0.5) / 4.0;
      next[2] = GgYtEu2Yj(dp / 10.0, -6.0, 6.0);
      next[3] = lkuNNwRkaVtQ(dp / 0.5) / 4.0;
      next[4] = 1.0;
      next[5] = GgYtEu2Yj(feat[5] * 90.0 + dp, -90.0, 90.0) / 90.0;
      boolean tgtOk = feat[21] > 0.5;
      double nextYawErr = BBgzu9jWgDvq(feat[23]) - dy;
      double nextPitchErr = BBgzu9jWgDvq(feat[25]) - dp;
      next[22] = tgtOk ? GgYtEu2Yj(nextYawErr / 30.0, -6.0, 6.0) : 0.0;
      next[23] = tgtOk ? lkuNNwRkaVtQ(nextYawErr / 2.0) / 3.0 : 0.0;
      next[24] = tgtOk ? GgYtEu2Yj(nextPitchErr / 30.0, -6.0, 6.0) : 0.0;
      next[25] = tgtOk ? lkuNNwRkaVtQ(nextPitchErr / 2.0) / 3.0 : 0.0;
      next[26] = tgtOk ? lkuNNwRkaVtQ((BBgzu9jWgDvq(feat[26]) - dp) / 2.0) / 3.0 : 0.0;
      next[27] = tgtOk ? lkuNNwRkaVtQ((BBgzu9jWgDvq(feat[27]) - dp) / 2.0) / 3.0 : 0.0;
      double halfYawWin = Math.exp(feat[28] * 3.0);
      double nextTop = BBgzu9jWgDvq(next[26]);
      double nextBot = BBgzu9jWgDvq(next[27]);
      next[30] = tgtOk && Math.abs(nextYawErr) < halfYawWin && nextTop <= 0.0 && nextBot >= 0.0 ? 1.0 : 0.0;
      return next;
   }

   public double okJcEMc(double v) {
      return Math.log1p(v) / Math.log1p(this.clip);
   }

   public double iXpoZwbIf(boolean[] flags) {
      int last = flags.length - 1;

      for (int i = last; i >= 0; i--) {
         if (flags[i]) {
            return Math.min(last - i, this.clip);
         }
      }

      return this.clip;
   }

   public static double BBgzu9jWgDvq(double v) {
      return Math.sinh(v * 3.0) * 2.0;
   }

   public static double SNrfeMb6Qxze(double deg) {
      double w = (deg + 180.0) % 360.0;
      if (w < 0.0) {
         w += 360.0;
      }

      return w - 180.0;
   }

   public static double lkuNNwRkaVtQ(double x) {
      double ax = Math.abs(x);
      return Math.copySign(Math.log(ax + Math.sqrt(ax * ax + 1.0)), x);
   }

   public static double GgYtEu2Yj(double v, double lo, double hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   public static boolean dZ7ZsvAA(double x, double y, double z) {
      return !Double.isNaN(x) && !Double.isNaN(y) && !Double.isNaN(z);
   }

   public static double DZ9o0LszvM(double v) {
      return Double.isNaN(v) ? 0.0 : v;
   }

   public static double QqaAJT7H(double v) {
      return v > 1.0E29 ? Double.NaN : v;
   }

   public static double[] QRqLxo(AppleCameraNet.Sample s) {
      boolean sneaking = (s.keys >> 5 & 1) != 0;
      return new double[]{s.x, s.y + (sneaking ? 1.27 : 1.62), s.z};
   }

   public static double[] qaOPqJmpC(AppleCameraNet.Sample s, boolean valid) {
      if (!valid) {
         return new double[]{0.0, 0.0, 1.0};
      }

      double h = s.tgtSneak ? 1.5 : 1.8;
      double[] eye = QRqLxo(s);
      return new double[]{s.tx - eye[0], s.ty + h / 2.0 - eye[1], s.tz - eye[2]};
   }

   public static double[] RjL9NqEeW(double dx, double dy, double dz) {
      return new double[]{Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
   }

   public static double[] jnYpRDGIGpo(double yawDeg, double pitchDeg) {
      double yr = Math.toRadians(yawDeg);
      double pr = Math.toRadians(pitchDeg);
      return new double[]{-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)};
   }

   public static boolean J8mgAV4ZhoNK(double[] orig, double[] dir, double[] tgtPos, double tgtH) {
      double[] bMin = new double[]{tgtPos[0] - 0.3, tgtPos[1], tgtPos[2] - 0.3};
      double[] bMax = new double[]{tgtPos[0] + 0.3, tgtPos[1] + tgtH, tgtPos[2] + 0.3};
      double tMin = Double.NEGATIVE_INFINITY;
      double tMax = Double.POSITIVE_INFINITY;
      boolean hasMin = false;
      boolean hasMax = false;

      for (int i = 0; i < 3; i++) {
         double inv = 1.0 / dir[i];
         double t0 = (bMin[i] - orig[i]) * inv;
         double t1 = (bMax[i] - orig[i]) * inv;
         double lo = !Double.isNaN(t0) && !Double.isNaN(t1) ? Math.min(t0, t1) : Double.NaN;
         double hi = !Double.isNaN(t0) && !Double.isNaN(t1) ? Math.max(t0, t1) : Double.NaN;
         if (!Double.isNaN(lo)) {
            tMin = hasMin ? Math.max(tMin, lo) : lo;
            hasMin = true;
         }

         if (!Double.isNaN(hi)) {
            tMax = hasMax ? Math.min(tMax, hi) : hi;
            hasMax = true;
         }
      }

      return hasMin && hasMax && tMax >= Math.max(tMin, 0.0) && tMin < 6.0;
   }

   public static double gelu(double x) {
      return 0.5 * x * (1.0 + T2ZzGba(x / Math.sqrt(2.0)));
   }

   public static double T2ZzGba(double x) {
      double a = Math.abs(x);
      double t = 1.0 / (1.0 + 0.5 * a);
      double poly = t
         * Math.exp(
            -a * a
               - 1.26551223
               + t
                  * (
                     1.00002368
                        + t
                           * (
                              0.37409196
                                 + t
                                    * (
                                       0.09678418
                                          + t * (-0.18628806 + t * (0.27886807 + t * (-1.13520398 + t * (1.48851587 + t * (-0.82215223 + t * 0.17087277)))))
                                    )
                           )
                  )
         );
      return x >= 0.0 ? 1.0 - poly : poly - 1.0;
   }

   public static double sigmoid(double x) {
      return 1.0 / (1.0 + Math.exp(-x));
   }

   public static void linearAddBias(AppleCameraNet.LinearLayer layer, double[] bias, double[] in, double[] out) {
      int outDim = layer.outDim;
      float[] colMajor = layer.colMajorWeights;
      System.arraycopy(bias, 0, out, 0, outDim);

      for (int c = 0; c < in.length; c++) {
         double v = in[c];
         int off = c * outDim;

         for (int r = 0; r < outDim; r++) {
            out[r] += colMajor[off + r] * v;
         }
      }
   }

   public static double[] DVoEcMEMB7a(double[] arr, int len) {
      return arr != null && arr.length == len ? arr : new double[len];
   }

   public static double[] SzN1EHF(JsonArray arr) {
      double[] out = new double[arr.size()];

      for (int i = 0; i < out.length; i++) {
         out[i] = arr.get(i).getAsDouble();
      }

      return out;
   }

   public static double[] KRxvkK(JsonObject obj, String key) {
      byte[] bytes = Base64.getDecoder().decode(obj.getAsJsonObject(key).get("b64").getAsString());
      ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
      double[] out = new double[bytes.length / 4];

      for (int i = 0; i < out.length; i++) {
         out[i] = buf.getFloat();
      }

      return out;
   }

   public static double[][] oogQXRsTEX2N(JsonObject obj, String key) {
      JsonArray shape = obj.getAsJsonObject(key).getAsJsonArray("shape");
      int rows = shape.get(0).getAsInt();
      int cols = shape.get(1).getAsInt();
      double[] flat = KRxvkK(obj, key);
      double[][] out = new double[rows][cols];

      for (int r = 0; r < rows; r++) {
         System.arraycopy(flat, r * cols, out[r], 0, cols);
      }

      return out;
   }

   public static AppleCameraNet.LinearLayer ESXYdBGT(JsonObject obj, String key) {
      JsonObject tensor = obj.getAsJsonObject(key);
      JsonArray shape = tensor.getAsJsonArray("shape");
      int rows = shape.get(0).getAsInt();
      int cols = shape.get(1).getAsInt();
      byte[] bytes = Base64.getDecoder().decode(tensor.get("b64").getAsString());
      ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
      if (bytes.length / 4 < rows * cols) {
         throw new IllegalArgumentException(key + ": weights " + bytes.length / 4 + " < shape " + rows + "x" + cols);
      }

      float[] colMajor = new float[rows * cols];

      for (int r = 0; r < rows; r++) {
         for (int c = 0; c < cols; c++) {
            colMajor[c * rows + r] = buf.getFloat();
         }
      }

      return new AppleCameraNet.LinearLayer(colMajor, rows, cols);
   }

   @Environment(EnvType.CLIENT)

   public static final class Discriminator {
      public int[] cols;
      public int hidden;
      public AppleCameraNet.LinearLayer inpWeight;
      public AppleCameraNet.LinearLayer rnnWih;
      public AppleCameraNet.LinearLayer rnnWhh;
      public double[] inpBias;
      public double[] rnnBih;
      public double[] rnnBhh;
      public double[] outWeight;
      public double outBias;

      public double[] encode(double[] feat) {
         double[] in = new double[this.cols.length];

         for (int i = 0; i < this.cols.length; i++) {
            in[i] = feat[this.cols[i]];
         }

         double[] out = new double[this.inpWeight.outDim];
         AppleCameraNet.linearAddBias(this.inpWeight, this.inpBias, in, out);

         for (int i = 0; i < out.length; i++) {
            out[i] = AppleCameraNet.gelu(out[i]);
         }

         return out;
      }

      public double[] step(double[] prevH, double[] inp) {
         double[] gIh = new double[this.rnnWih.outDim];
         double[] gHh = new double[this.rnnWhh.outDim];
         AppleCameraNet.linearAddBias(this.rnnWih, this.rnnBih, inp, gIh);
         AppleCameraNet.linearAddBias(this.rnnWhh, this.rnnBhh, prevH, gHh);
         double[] nextH = new double[this.hidden];

         for (int j = 0; j < this.hidden; j++) {
            double r = AppleCameraNet.sigmoid(gIh[j] + gHh[j]);
            double z = AppleCameraNet.sigmoid(gIh[this.hidden + j] + gHh[this.hidden + j]);
            double n = Math.tanh(gIh[2 * this.hidden + j] + r * gHh[2 * this.hidden + j]);
            nextH[j] = (1.0 - z) * n + z * prevH[j];
         }

         return nextH;
      }

      public double score(double[] h) {
         double s = this.outBias;

         for (int j = 0; j < this.hidden; j++) {
            s += this.outWeight[j] * h[j];
         }

         return s;
      }
   }

   @Environment(EnvType.CLIENT)

   public static final class LimitsConfig {
      public double[][] players;
      public double hugeLow;
      public double hugeHigh;
      public double flipLow;
      public double flipHigh;
      public double bigThreshold = 40.0;
      public double flipThreshold = 15.0;
      public int histSize = 200;

      public double[] computeBounds(double[] hy, double[] hp, boolean[] ok, int len, double[] player, double uBig, double uFlip) {
         double[] yawMoves = new double[len];
         double[] pitchMoves = new double[len];

         for (int i = 0; i < len; i++) {
            yawMoves[i] = ok[i] ? hy[i] : 0.0;
            pitchMoves[i] = ok[i] ? hp[i] : 0.0;
         }

         double prevYaw = len > 0 ? yawMoves[len - 1] : 0.0;
         double prevPitch = len > 0 ? pitchMoves[len - 1] : 0.0;
         double minY = Math.max(-player[0], prevYaw - player[1]);
         double maxY = Math.min(player[0], prevYaw + player[1]);
         double sum3 = 0.0;

         for (int i = Math.max(0, len - 3); i < len; i++) {
            sum3 += yawMoves[i];
         }

         minY = Math.max(minY, -player[2] - sum3);
         maxY = Math.min(maxY, player[2] - sum3);
         double sum19 = 0.0;

         for (int i = Math.max(0, len - 19); i < len; i++) {
            sum19 += Math.abs(yawMoves[i]);
         }

         double budget19 = Math.max(20.0 * player[3] - sum19, 0.0);
         minY = Math.max(minY, -budget19);
         maxY = Math.min(maxY, budget19);
         int start = Math.max(0, len - 199);
         int hugeCount = 0;
         int flipCount = 0;

         for (int i = start; i < len; i++) {
            if (ok[i] && Math.abs(yawMoves[i]) > this.bigThreshold) {
               hugeCount++;
            }

            boolean isFlip = false;

            for (int k = 1; k <= 3 && i - k >= start; k++) {
               int prevIdx = i - k;
               if (Math.abs(yawMoves[i]) > this.flipThreshold
                  && Math.abs(yawMoves[prevIdx]) > this.flipThreshold
                  && Math.signum(yawMoves[i]) != Math.signum(yawMoves[prevIdx])
                  && ok[i]
                  && ok[prevIdx]) {
                  isFlip = true;
               }
            }

            if (isFlip) {
               flipCount++;
            }
         }

         double pHuge = Math.max(0.0, Math.min(1.0, (this.hugeHigh - hugeCount) / Math.max(this.hugeHigh - this.hugeLow, 1.0E-9)));
         if (uBig > (hugeCount >= this.hugeLow ? pHuge : 1.0)) {
            minY = Math.max(minY, -this.bigThreshold);
            maxY = Math.min(maxY, this.bigThreshold);
         }

         double pFlip = Math.max(0.0, Math.min(1.0, (this.flipHigh - flipCount) / Math.max(this.flipHigh - this.flipLow, 1.0E-9)));
         boolean clampFlip = uFlip > (flipCount >= this.flipLow ? pFlip : 1.0);
         double lastDir = 0.0;

         for (int i = 0; i < Math.min(3, len); i++) {
            double m = yawMoves[len - 1 - i];
            if (lastDir == 0.0 && Math.abs(m) > this.flipThreshold) {
               lastDir = Math.signum(m);
            }
         }

         if (clampFlip && lastDir > 0.0) {
            minY = Math.max(minY, -this.flipThreshold);
         }

         if (clampFlip && lastDir < 0.0) {
            maxY = Math.min(maxY, this.flipThreshold);
         }

         double minP = Math.max(-player[4], prevPitch - player[5]);
         double maxP = Math.min(player[4], prevPitch + player[5]);
         if (minY > maxY) {
            minY = maxY = (minY + maxY) / 2.0;
         }

         if (minP > maxP) {
            minP = maxP = (minP + maxP) / 2.0;
         }

         return new double[]{minY, maxY, minP, maxP};
      }
   }

   @Environment(EnvType.CLIENT)

   public static final class LinearLayer {
      public final float[] colMajorWeights;
      public final int outDim;
      public final int inDim;

      public LinearLayer(float[] colMajorWeights, int outDim, int inDim) {
         this.colMajorWeights = colMajorWeights;
         this.outDim = outDim;
         this.inDim = inDim;
      }
   }

   @Environment(EnvType.CLIENT)

   public static final class Sample {
      public double x = Double.NaN;
      public double y = Double.NaN;
      public double z = Double.NaN;
      public int keys;
      public boolean onGround;
      public boolean hcoll;
      public boolean attack;
      public double tx = Double.NaN;
      public double ty = Double.NaN;
      public double tz = Double.NaN;
      public int tgtId = -1;
      public int nCand;
      public boolean tgtSneak;
      public double yaw;
      public double pitch;
      public double my;
      public double mp;
      public boolean mvOk = true;
   }

   @Environment(EnvType.CLIENT)

   public final class State {
      public final AppleCameraNet.Sample[] ring = new AppleCameraNet.Sample[AppleCameraNet.this.window];
      public int count;
      public double[][] rnnHidden = new double[AppleCameraNet.this.layers][AppleCameraNet.this.hidden];
      public double accumYaw;
      public double accumPitch;
      public final double[][] discHidden = new double[AppleCameraNet.this.discriminators.length][];
      public double[] limPlayer;
      public double[] limHistYaw;
      public double[] limHistPitch;
      public boolean[] limHistOk;
      public int limHistCount;
      public double[] fullInput;
      public double[] inpOut;
      public double[] gIh;
      public double[] gHh;
      public double[] yawMid;
      public double[] yawOut;
      public double[] pitchCat;
      public double[] pitchMid;
      public double[] pitchOut;

      public State() {
         for (int i = 0; i < AppleCameraNet.this.discriminators.length; i++) {
            this.discHidden[i] = new double[AppleCameraNet.this.discriminators[i].hidden];
         }
      }

      public void record(AppleCameraNet.Sample s) {
         this.ring[this.count % AppleCameraNet.this.window] = s;
         this.count++;
      }

      public AppleCameraNet.Sample getRecent(int age) {
         return this.ring[(this.count - 1 - age) % AppleCameraNet.this.window];
      }

      public int size() {
         return Math.min(this.count, AppleCameraNet.this.window);
      }

      public void resetHiddenAndAccum() {
         for (double[] arr : this.rnnHidden) {
            Arrays.fill(arr, 0.0);
         }

         for (double[] arr : this.discHidden) {
            Arrays.fill(arr, 0.0);
         }

         this.accumYaw = 0.0;
         this.accumPitch = 0.0;
      }

      public void resetAccum() {
         this.accumYaw = 0.0;
         this.accumPitch = 0.0;
      }
   }
}
