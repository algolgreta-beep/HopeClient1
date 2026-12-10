package dev.wtfpolar.utils.aura;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import dev.wtfpolar.utils.annotation.IMinecraft;

import java.util.concurrent.ThreadLocalRandom;

public final class BodyAimPoints implements IMinecraft {
    private LivingEntity target;
    private Vec3d current = new Vec3d(0.5, 0.42, 0.5);
    private Vec3d destination = current;
    private long lastUpdate;
    private long nextChange;
    private int region;

    public Vec3d sample(LivingEntity entity) {
        long now = System.nanoTime();
        double dt = lastUpdate == 0 ? 0 : (now - lastUpdate) * 1.0e-9;
        if (target != entity || dt > 0.3) {
            reset();
            target = entity;
            dt = 0;
        }
        lastUpdate = now;
        Box box = entity.getBoundingBox();
        if (now >= nextChange) {
            var random = ThreadLocalRandom.current();
            region = (region + 1 + random.nextInt(3)) % 4;
            double minY = 0.08 + region * 0.155;
            for (int attempt = 0; attempt < 8; attempt++) {
                Vec3d candidate = new Vec3d(random.nextDouble(0.12, 0.88),
                        random.nextDouble(minY, minY + 0.155), random.nextDouble(0.12, 0.88));
                if (visible(toWorld(box, candidate))) {
                    destination = candidate;
                    break;
                }
            }
            nextChange = now + random.nextLong(450_000_000L, 900_000_000L);
        }
        current = current.lerp(destination, 1 - Math.exp(-7 * Math.min(dt, 0.05)));
        Vec3d point = toWorld(box, current);
        if (visible(point)) return point;
        Vec3d goal = toWorld(box, destination);
        if (visible(goal)) return goal;
        Box body = new Box(box.minX, MathHelper.lerp(0.08, box.minY, box.maxY), box.minZ,
                box.maxX, MathHelper.lerp(0.70, box.minY, box.maxY), box.maxZ);
        Vec3d fallback = UBoxPoints.getBestVector3dOnEntityBox(body, true);
        return new Vec3d(MathHelper.clamp(fallback.x, body.minX, body.maxX),
                MathHelper.clamp(fallback.y, body.minY, body.maxY), MathHelper.clamp(fallback.z, body.minZ, body.maxZ));
    }

    private Vec3d toWorld(Box box, Vec3d relative) {
        return new Vec3d(MathHelper.lerp(relative.x, box.minX, box.maxX),
                MathHelper.lerp(relative.y, box.minY, box.maxY), MathHelper.lerp(relative.z, box.minZ, box.maxZ));
    }

    private boolean visible(Vec3d point) {
        return UBoxPoints.traceBlock(mc.player.getEyePos(), point, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE).getType() == HitResult.Type.MISS;
    }

    public void reset() {
        target = null;
        current = destination = new Vec3d(0.5, 0.42, 0.5);
        lastUpdate = nextChange = 0;
        region = 0;
    }
}
