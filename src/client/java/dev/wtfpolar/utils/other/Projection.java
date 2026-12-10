package dev.wtfpolar.utils.other;

import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.render.RenderUtil;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.*;
import org.joml.*;

import java.lang.Math;

import static java.lang.Math.hypot;
import static java.lang.Math.toDegrees;
import static net.minecraft.util.math.MathHelper.wrapDegrees;

@UtilityClass
public class Projection implements IMinecraft {

    private static final double NEAR_PLANE = 0.05;
    private static final Matrix4d WORLD = new Matrix4d();
    private static final Matrix4d PROJECTION = new Matrix4d();
    private static final Matrix4d MODEL = new Matrix4d();
    private static final Matrix4d COMBINED = new Matrix4d();
    private static final int[][] BOX_EDGES = {
            {0, 1}, {0, 2}, {1, 3}, {2, 3},
            {4, 5}, {4, 6}, {5, 7}, {6, 7},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    public static void beginFrame() {
        WORLD.set(RenderUtil.Render3D.lastWorldSpaceMatrix);
        PROJECTION.set(RenderUtil.Render3D.lastProjMat);
        MODEL.set(RenderUtil.Render3D.lastModMat);
        COMBINED.set(PROJECTION).mul(MODEL);
    }

    public Vec3d worldSpaceToScreenSpace(Vec3d pos) {
        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) return Vec3d.ZERO;

        int displayHeight = mc.getWindow().getFramebufferHeight();

        int[] viewport = {0, 0, mc.getWindow().getFramebufferWidth(), displayHeight};
        Vector3f target = new Vector3f();

        double deltaX = pos.x - camera.getCameraPos().x;
        double deltaY = pos.y - camera.getCameraPos().y;
        double deltaZ = pos.z - camera.getCameraPos().z;

        Vector4f transformedCoordinates = new Vector4f((float) deltaX, (float) deltaY, (float) deltaZ, 1.0F);
        transformedCoordinates.mul(RenderUtil.Render3D.lastWorldSpaceMatrix);

        Matrix4f matrixProj = new Matrix4f(RenderUtil.Render3D.lastProjMat);
        Matrix4f matrixModel = new Matrix4f(RenderUtil.Render3D.lastModMat);

        matrixProj.mul(matrixModel).project(transformedCoordinates.x(), transformedCoordinates.y(), transformedCoordinates.z(), viewport, target);

        return new Vec3d(
                target.x / 2.0,
                (displayHeight - target.y) / 2.0,
                target.z
        );
    }

    private double getViewZ(Vec3d pos, Vec3d cameraPos) {
        double deltaX = pos.x - cameraPos.x;
        double deltaY = pos.y - cameraPos.y;
        double deltaZ = pos.z - cameraPos.z;

        Vector4d view = new Vector4d(deltaX, deltaY, deltaZ, 1.0);
        WORLD.transform(view);

        return -view.z;
    }

    private ClipResult worldSpaceToClipSpaceDouble(Vec3d pos, Vec3d cameraPos) {
        return worldSpaceToClipSpaceDouble(pos.x, pos.y, pos.z, cameraPos);
    }

    private ClipResult worldSpaceToClipSpaceDouble(double x, double y, double z, Vec3d cameraPos) {
        Vector4d view = new Vector4d(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z, 1.0);
        WORLD.transform(view);

        double clipX = COMBINED.m00() * view.x + COMBINED.m10() * view.y + COMBINED.m20() * view.z + COMBINED.m30() * view.w;
        double clipY = COMBINED.m01() * view.x + COMBINED.m11() * view.y + COMBINED.m21() * view.z + COMBINED.m31() * view.w;
        double clipZ = COMBINED.m02() * view.x + COMBINED.m12() * view.y + COMBINED.m22() * view.z + COMBINED.m32() * view.w;
        double clipW = COMBINED.m03() * view.x + COMBINED.m13() * view.y + COMBINED.m23() * view.z + COMBINED.m33() * view.w;

        return new ClipResult(clipX, clipY, clipZ, clipW, -view.z);
    }

    private Vec3d clipToScreenDouble(ClipResult clip, int[] viewport, int displayHeight, double scale) {
        double w = clip.w;
        if (Math.abs(w) < 1e-14) {
            return new Vec3d(viewport[2] / scale / 2.0, displayHeight / scale / 2.0, 0);
        }

        double invW = 1.0 / w;
        double ndcX = clip.x * invW;
        double ndcY = clip.y * invW;
        double ndcZ = clip.z * invW;

        double screenX = (ndcX * 0.5 + 0.5) * viewport[2] / scale;
        double screenY = (displayHeight - (ndcY * 0.5 + 0.5) * viewport[3]) / scale;
        double screenZ = ndcZ * 0.5 + 0.5;

        return new Vec3d(screenX, screenY, w > 0 ? screenZ : -1);
    }

    public static double getDistanceToGround() {
        if (mc.player == null || mc.world == null) return 256;
        for (double y = mc.player.getY(); y > 0; y -= 0.1) {
            if (!mc.world.getBlockState(mc.player.getBlockPos().down((int) ((mc.player.getY() - y) + 1))).isAir()) {
                return mc.player.getY() - y;
            }
        }
        return 256;
    }

    public Vec3d interpolate(Entity entity) {
        float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
        return entity.getLerpedPos(tickDelta);
    }

    public Vec3d interpolate(Entity entity, float tickDelta) {
        return entity.getLerpedPos(tickDelta);
    }

    public Vector4d getVector4D(Entity ent) {
        return getVector4D(ent, mc.getRenderTickCounter().getTickProgress(true));
    }

    public Vector4d getVector4D(Entity ent, float tickDelta) {
        if (ent == null) return null;
        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) return null;

        Vec3d cameraPos = camera.getCameraPos();
        Vec3d interp = ent.getLerpedPos(tickDelta);
        Vec3d entityPos = ent.getEntityPos();
        Box box = ent.getBoundingBox().offset(interp.subtract(entityPos));

        Vec3d boxCenter = box.getCenter();

        double centerViewZ = getViewZ(boxCenter, cameraPos);
        if (centerViewZ < -5.0) {
            return null;
        }

        int displayHeight = mc.getWindow().getFramebufferHeight();
        int[] viewport = {0, 0, mc.getWindow().getFramebufferWidth(), displayHeight};
        double scale = 2.0;

        double screenW = mc.getWindow().getFramebufferWidth() / 2.0;
        double screenH = mc.getWindow().getFramebufferHeight() / 2.0;

        ClipResult[] clipResults = new ClipResult[8];
        for (int i = 0; i < 8; i++) {
            double x = (i & 2) == 0 ? box.minX : box.maxX;
            double y = (i & 4) == 0 ? box.minY : box.maxY;
            double z = (i & 1) == 0 ? box.minZ : box.maxZ;
            clipResults[i] = worldSpaceToClipSpaceDouble(x, y, z, cameraPos);
        }

        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;

        int visibleCount = 0;

        for (int i = 0; i < 8; i++) {
            ClipResult clip = clipResults[i];
            if (clip.viewZ > NEAR_PLANE) {
                visibleCount++;
                Vec3d screen = clipToScreenDouble(clip, viewport, displayHeight, scale);
                double px = clampScreenX(screen.x, screenW);
                double py = clampScreenY(screen.y, screenH);

                minX = Math.min(minX, px);
                minY = Math.min(minY, py);
                maxX = Math.max(maxX, px);
                maxY = Math.max(maxY, py);
            }
        }

        for (int[] edge : BOX_EDGES) {
            ClipResult c0 = clipResults[edge[0]];
            ClipResult c1 = clipResults[edge[1]];

            boolean v0 = c0.viewZ > NEAR_PLANE;
            boolean v1 = c1.viewZ > NEAR_PLANE;

            if (v0 != v1) {
                double denom = c1.viewZ - c0.viewZ;
                if (Math.abs(denom) < 1e-14) continue;

                double t = (NEAR_PLANE - c0.viewZ) / denom;
                t = Math.max(0.0, Math.min(1.0, t));

                ClipResult clipped = new ClipResult(
                        c0.x + t * (c1.x - c0.x),
                        c0.y + t * (c1.y - c0.y),
                        c0.z + t * (c1.z - c0.z),
                        c0.w + t * (c1.w - c0.w),
                        NEAR_PLANE
                );

                Vec3d screen = clipToScreenDouble(clipped, viewport, displayHeight, scale);
                double px = clampScreenX(screen.x, screenW);
                double py = clampScreenY(screen.y, screenH);

                minX = Math.min(minX, px);
                minY = Math.min(minY, py);
                maxX = Math.max(maxX, px);
                maxY = Math.max(maxY, py);
            }
        }

        if (visibleCount == 0 && minX == Double.MAX_VALUE) {
            return null;
        }

        if (maxX <= minX || maxY <= minY) return null;

        minX = Math.max(-screenW, minX);
        minY = Math.max(-screenH, minY);
        maxX = Math.min(screenW * 2, maxX);
        maxY = Math.min(screenH * 2, maxY);

        return new Vector4d(minX, minY, maxX, maxY);
    }

    private double clampScreenX(double x, double screenW) {
        return Math.max(-screenW * 2, Math.min(screenW * 3, x));
    }

    private double clampScreenY(double y, double screenH) {
        return Math.max(-screenH * 2, Math.min(screenH * 3, y));
    }

    private boolean isPointInFrontDouble(Vec3d point, Vec3d cameraPos, Camera camera) {
        double toPointX = point.x - cameraPos.x;
        double toPointY = point.y - cameraPos.y;
        double toPointZ = point.z - cameraPos.z;

        double yaw = camera.getYaw();
        double pitch = camera.getPitch();

        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);

        double cosPitch = Math.cos(pitchRad);
        double lookX = -Math.sin(yawRad) * cosPitch;
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * cosPitch;

        double dot = lookX * toPointX + lookY * toPointY + lookZ * toPointZ;

        return dot > -10.0;
    }

    public boolean canSee(Vec3d vec3d) {
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return false;
        Vec2f angle = fromVec3d(vec3d.subtract(camera.getCameraPos()));
        return (Math.abs(MathHelper.wrapDegrees(angle.x - camera.getYaw())) < 90 &&
                Math.abs(MathHelper.wrapDegrees(angle.y - camera.getPitch())) < 60) ||
                canSee(new Box(BlockPos.ofFloored(vec3d)));
    }
    public Vec2f fromVec3d(Vec3d vector) {
        return new Vec2f((float) wrapDegrees(toDegrees(Math.atan2(vector.z, vector.x)) - 90), (float) wrapDegrees(toDegrees(-Math.atan2(vector.y, hypot(vector.x, vector.z)))));
    }
    public boolean canSee(Box box) {
        if (box == null || mc.gameRenderer == null) return false;

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return false;

        Vec3d cameraPos = camera.getCameraPos();

        Matrix4f viewMatrix = new Matrix4f().rotation(camera.getRotation());
        Matrix4f projectionMatrix = mc.gameRenderer.getBasicProjectionMatrix(mc.options.getFov().getValue().floatValue());

        Frustum frustum = new Frustum(viewMatrix, projectionMatrix);
        frustum.setPosition(cameraPos.x, cameraPos.y, cameraPos.z);

        return frustum.isVisible(box);
    }

    public Vec3d projectPoint(Vec3d pos) {
        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) return null;
        Vec3d cameraPos = camera.getCameraPos();
        ClipResult clip = worldSpaceToClipSpaceDouble(pos, cameraPos);
        if (clip.viewZ < NEAR_PLANE) return null;
        int displayHeight = mc.getWindow().getFramebufferHeight();
        int[] viewport = {0, 0, mc.getWindow().getFramebufferWidth(), displayHeight};
        Vec3d s = clipToScreenDouble(clip, viewport, displayHeight, 2.0);
        if (s.z < 0 || s.z >= 1) return null;
        return s;
    }

    public boolean cantSee(Vector4d vec) {        if (vec == null) return true;

        double screenWidth  = mc.getWindow().getFramebufferWidth()  / 2.0;
        double screenHeight = mc.getWindow().getFramebufferHeight() / 2.0;

        if (Double.isNaN(vec.x) || Double.isNaN(vec.y) || Double.isNaN(vec.z) || Double.isNaN(vec.w)) return true;
        if (Double.isInfinite(vec.x) || Double.isInfinite(vec.y) || Double.isInfinite(vec.z) || Double.isInfinite(vec.w)) return true;

        if (vec.z < -screenWidth || vec.x > screenWidth * 2) return true;
        if (vec.w < -screenHeight || vec.y > screenHeight * 2) return true;

        return false;
    }

    public double centerX(Vector4d vec) {
        return vec.x + (vec.z - vec.x) / 2;
    }

    public boolean isInFrontOfCamera(Vec3d worldPos) {
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return false;

        return isPointInFrontDouble(worldPos, camera.getCameraPos(), camera);
    }

    private record ClipResult(double x, double y, double z, double w, double viewZ) {}
}