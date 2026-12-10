package dev.wtfpolar.module.impl.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import dev.wtfpolar.module.impl.render.BlizzardPipelines;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class SnowFootprints {

    private static final int   MAX_PRINTS        = 160;
    private static final float MIN_SNOW_PROGRESS = 0.32F;
    private static final float STEP_DIST         = 0.60F;
    private static final float FADE_TIME         = 16.0F;
    private static final float FADE_IN           = 0.25F;
    private static final float PRINT_W           = 0.34F;
    private static final float PRINT_L           = 0.44F;
    private static final float PRINT_LIFT        = 0.006F;
    private static final float TRACK_RADIUS      = 36.0F;

    public static final SnowFootprints INSTANCE = new SnowFootprints();

    private final Deque<Footprint> prints = new ArrayDeque<>();
    private final Map<Integer, StepTracker> trackers = new HashMap<>();

    private static final class StepTracker {
        float lastX = Float.NaN;
        float lastZ = Float.NaN;
        boolean leftFoot = true;
        long lastSeenTick = 0L;
    }

    private static final class Footprint {
        final float wx, groundY, wz;
        final float yaw;
        final float light;
        float age;

        Footprint(float wx, float groundY, float wz, float yaw, float light) {
            this.wx = wx;
            this.groundY = groundY;
            this.wz = wz;
            this.yaw = yaw;
            this.light = light;
            this.age = 0.0F;
        }
    }

    public void clear() {
        prints.clear();
        trackers.clear();
    }

    public void update(SnowCoverMesh coverMesh, float coverProgress, float coverTimeSec, float dt) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;

        for (Footprint fp : prints) {
            fp.age += dt;
        }
        while (!prints.isEmpty() && prints.peekFirst().age > FADE_TIME) {
            prints.pollFirst();
        }

        if (coverProgress < MIN_SNOW_PROGRESS) {
            if (coverProgress < 0.10F && !prints.isEmpty()) {
                prints.clear();
            }
            return;
        }

        World world = mc.world;
        long nowTick = mc.player.age;
        float skyFactor = MathHelper.clamp(1.0F - (world.getAmbientDarkness() / 15.0F), 0.40F, 1.0F);
        boolean fb = (mc.player != null && mc.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION))
                || mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION);

        for (PlayerEntity p : mc.world.getPlayers()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            if (p != mc.player && p.squaredDistanceTo(mc.player) > TRACK_RADIUS * TRACK_RADIUS) continue;

            StepTracker tr = trackers.computeIfAbsent(p.getId(), id -> new StepTracker());
            tr.lastSeenTick = nowTick;

            if (!p.isOnGround()) continue;

            float px = (float) p.getX();
            float pz = (float) p.getZ();

            float dist = Float.isNaN(tr.lastX)
                    ? STEP_DIST + 1.0F
                    : MathHelper.sqrt((px - tr.lastX) * (px - tr.lastX) + (pz - tr.lastZ) * (pz - tr.lastZ));

            if (dist < STEP_DIST) continue;

            if (Float.isNaN(tr.lastX) || dist > 6.0F) {
                tr.lastX = px;
                tr.lastZ = pz;
                continue;
            }

            tr.lastX = px;
            tr.lastZ = pz;

            if (coverMesh != null) {
                if (!coverMesh.hasSnowAt(px, pz, p.getY())) continue;
                float localProg = coverMesh.getLocalProgressAt(px, pz, coverProgress, coverTimeSec);
                if (localProg < MIN_SNOW_PROGRESS || !coverMesh.hasVisualSnowCover(px, pz, localProg)) continue;
            }

            BlockPos bp = p.getBlockPos();
            if (!world.getFluidState(bp).isEmpty() || !world.getFluidState(bp.down()).isEmpty()) continue;

            BlockPos above = bp.up();
            int skyLight = world.getLightLevel(LightType.SKY, above);
            if (skyLight == 0) continue;

            int blockLight = world.getLightLevel(LightType.BLOCK, above);
            float effLight = fb ? 1.0F : MathHelper.clamp(Math.max(blockLight, skyLight * skyFactor) / 15.0F, 0.0F, 1.0F);

            float groundY = (float) p.getY();
            float yawRad = (float) Math.toRadians(p.getYaw());
            float sideDir = tr.leftFoot ? -1.0F : 1.0F;
            float sideX = (float) Math.cos(yawRad) * 0.16F * sideDir;
            float sideZ = (float) Math.sin(yawRad) * 0.16F * sideDir;
            tr.leftFoot = !tr.leftFoot;

            while (prints.size() >= MAX_PRINTS) prints.pollFirst();
            prints.addLast(new Footprint(px + sideX, groundY, pz + sideZ, p.getYaw(), effLight));
        }

        if (nowTick % 40 == 0) {
            Iterator<Map.Entry<Integer, StepTracker>> it = trackers.entrySet().iterator();
            while (it.hasNext()) {
                if (nowTick - it.next().getValue().lastSeenTick > 100L) {
                    it.remove();
                }
            }
        }
    }

    public void render(MatrixStack matrices, Vec3d camPos, SnowCoverMesh coverMesh,
                       float coverProgress, float coverTimeSec, float maxDepth, float opacity) {
        if (prints.isEmpty() || coverProgress < MIN_SNOW_PROGRESS || matrices == null) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;

        boolean fb = (mc.player != null && mc.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION))
                || (mc.player != null && mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION));

        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer consumer = immediate.getBuffer(BlizzardPipelines.SNOW_WORLD);

        MatrixStack.Entry entry = matrices.peek();
        float camX = (float) camPos.x;
        float camY = (float) camPos.y;
        float camZ = (float) camPos.z;

        for (Footprint fp : prints) {
            if (coverMesh != null && !coverMesh.hasSnowAt(fp.wx, fp.wz, fp.groundY)) continue;

            float localProg = coverMesh != null
                    ? coverMesh.getLocalProgressAt(fp.wx, fp.wz, coverProgress, coverTimeSec)
                    : coverProgress;
            if (localProg < MIN_SNOW_PROGRESS || (coverMesh != null && !coverMesh.hasVisualSnowCover(fp.wx, fp.wz, localProg))) continue;

            float t = fp.age / FADE_TIME;
            float fadeIn = MathHelper.clamp(fp.age / FADE_IN, 0.0F, 1.0F);
            float fadeOut = 1.0F - t * t;
            float alpha = fadeIn * fadeOut * opacity;
            if (alpha < 0.015F) continue;

            float dxCam = fp.wx - camX;
            float dzCam = fp.wz - camZ;
            if (dxCam * dxCam + dzCam * dzCam > TRACK_RADIUS * TRACK_RADIUS) continue;

            int aAlpha = MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255);
            int rLight = fb ? 255 : MathHelper.clamp(Math.round(fp.light * 255.0F), 0, 255);
            int gProg = MathHelper.clamp(Math.round(localProg * 255.0F), 0, 255);

            float wrappedYaw = ((fp.yaw % 360.0F) + 360.0F) % 360.0F;
            int bFootprintMat = 120 + Math.round((wrappedYaw / 360.0F) * 54.0F);

            float topY = coverMesh != null
                    ? coverMesh.getSnowTopAt(fp.wx, fp.wz, fp.groundY, localProg, maxDepth)
                    : (fp.groundY + 0.01F);
            float fy = topY + PRINT_LIFT - camY;

            float yawRad = (float) Math.toRadians(fp.yaw);
            float fwdX = -(float) Math.sin(yawRad);
            float fwdZ = (float) Math.cos(yawRad);
            float rightX = -fwdZ;
            float rightZ = fwdX;

            float hL = PRINT_L * 0.5F;
            float hW = PRINT_W * 0.5F;

            float ax = fp.wx + fwdX * hL - rightX * hW - camX;
            float az = fp.wz + fwdZ * hL - rightZ * hW - camZ;

            float bx = fp.wx + fwdX * hL + rightX * hW - camX;
            float bz = fp.wz + fwdZ * hL + rightZ * hW - camZ;

            float cx = fp.wx - fwdX * hL + rightX * hW - camX;
            float cz = fp.wz - fwdZ * hL + rightZ * hW - camZ;

            float dx = fp.wx - fwdX * hL - rightX * hW - camX;
            float dz = fp.wz - fwdZ * hL - rightZ * hW - camZ;

            consumer.vertex(entry, ax, fy, az).texture(0.0F, 0.0F).color(rLight, gProg, bFootprintMat, aAlpha);
            consumer.vertex(entry, bx, fy, bz).texture(1.0F, 0.0F).color(rLight, gProg, bFootprintMat, aAlpha);
            consumer.vertex(entry, cx, fy, cz).texture(1.0F, 1.0F).color(rLight, gProg, bFootprintMat, aAlpha);
            consumer.vertex(entry, dx, fy, dz).texture(0.0F, 1.0F).color(rLight, gProg, bFootprintMat, aAlpha);
        }

        try {
            immediate.draw(BlizzardPipelines.SNOW_WORLD);
        } catch (Throwable ignored) {}
    }
}
