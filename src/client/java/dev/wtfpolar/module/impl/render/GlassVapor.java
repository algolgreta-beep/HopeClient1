package dev.wtfpolar.module.impl.render;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.*;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.GlassVaporRenderer;

@ModuleInfo(name = "Glass Vapor", category = Category.RENDER,
        desc = "Капли жидкого стекла от ног или спины при движении")
public final class GlassVapor extends Module {
    private static GlassVapor instance;
    public final ModeSetting source = new ModeSetting(this, "Источник", "Ноги", "Спина");
    public final SliderSetting density = new SliderSetting(this, "Плотность", 5, 1, 12, 1);
    public final SliderSetting spawnRate = new SliderSetting(this, "Капель в секунду", 14, 4, 30, 1);
    public final SliderSetting blobSize = new SliderSetting(this, "Размер", .3f, .15f, .55f, .01f);
    public final SliderSetting riseHeight = new SliderSetting(this, "Высота подъёма", 1.6f, .6f, 3, .1f);
    public final SliderSetting lifetime = new SliderSetting(this, "Время подъёма", 1600, 900, 3000, 50);
    public final SliderSetting distort = new SliderSetting(this, "Искривление", 1, .2f, 3, .1f);
    public final SliderSetting ripple = new SliderSetting(this, "Рябь", 1, 0, 3, .1f);
    public final SliderSetting rim = new SliderSetting(this, "Блик", .7f, 0, 1.5f, .05f);
    public final SliderSetting chroma = new SliderSetting(this, "Хрома", .35f, 0, 1, .05f);
    public final SliderSetting tintStrength = new SliderSetting(this, "Подкраска", 45, 0, 100, 1);
    public final ModeSetting colorMode = new ModeSetting(this, "Цвет", "Тема", "Радуга", "Свой");
    public final BooleanSetting useSecondColor = new BooleanSetting(this, "Второй цвет", false)
            .setVisible(() -> colorMode.is("Свой"));
    public final ColorSetting customColor = new ColorSetting(this, "Первый цвет", 0xFF7FF2FF)
            .setVisible(() -> colorMode.is("Свой"));
    public final ColorSetting customSecondColor = new ColorSetting(this, "Второй оттенок", 0xFFFF3296)
            .setVisible(() -> colorMode.is("Свой") && useSecondColor.getValue());

    private final List<Drop> drops = new ArrayList<>();
    private final float[] data = new float[GlassVaporRenderer.UNIFORM_FLOATS];
    private final Matrix4f viewProj = new Matrix4f();
    private final Vector4f centerClip = new Vector4f(), axisClip = new Vector4f();
    private final GlassVaporRenderer renderer = new GlassVaporRenderer();
    private Vec3d lastPos, lastSpawnPos;
    private ClientWorld lastWorld;
    private long nextBurstMs, seq;
    private long previousFrameMs, simulationMs;
    private float centerU, centerV, centerLin, axisV;

    public GlassVapor() {
        instance = this;
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (lastWorld != null && client.world == null) reset();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> reset());
    }
    public static GlassVapor getInstance() { return instance; }

    @Override protected void onEnable() { reset(); }
    @Override protected void onDisable() { reset(); }
    @EventHandler public void onWorldLoad(WorldLoadEvent event) { reset(); }

    public void reset() {
        drops.clear();
        lastPos = lastSpawnPos = null;
        lastWorld = null;
        nextBurstMs = seq = 0;
        previousFrameMs = simulationMs = 0;
        renderer.close();
    }

    public void render(Matrix4f position, Matrix4f projection, Camera camera, float tickDelta) {
        if (!isEnabled() || mc.player == null || mc.world == null || camera == null || !camera.isReady()) return;
        if (lastWorld != mc.world) { reset(); lastWorld = mc.world; }
        Framebuffer target = mc.getFramebuffer();
        if (target == null || target.textureWidth <= 0 || target.textureHeight <= 0) return;
        Vec3d pos = mc.player.getLerpedPos(tickDelta);
        if (!Double.isFinite(pos.x) || !Double.isFinite(pos.y) || !Double.isFinite(pos.z)) return;

        if (lastPos != null && lastPos.squaredDistanceTo(pos) > 64) {
            drops.clear(); lastPos = lastSpawnPos = null; nextBurstMs = 0;
        }
        long frameMs = System.nanoTime() / 1_000_000L;
        if (previousFrameMs != 0 && !mc.isPaused()) simulationMs += Math.max(0, frameMs - previousFrameMs);
        previousFrameMs = frameMs;
        long now = simulationMs;
        if (!mc.isPaused()) {
            boolean moving = lastPos != null && (source.is("Спина")
                    ? lastPos.squaredDistanceTo(pos) > 1e-6
                    : mc.player.isOnGround()
                        && MathHelper.square(pos.x - lastPos.x) + MathHelper.square(pos.z - lastPos.z) > 1e-6);
            spawnDrops(pos, moving, now);
            lastPos = pos;
        }
        drops.removeIf(d -> now - d.spawnMs >= d.delayMs + d.burstMs + d.riseMs);
        if (drops.isEmpty()) return;
        viewProj.set(projection).mul(position);
        Arrays.fill(data, 0);
        int count = 0;
        for (int i = drops.size() - 1; i >= 0 && count < GlassVaporRenderer.MAX_ELEMENTS; i--) {
            Drop d = drops.get(i);
            float age = now - d.spawnMs;
            if (age < d.delayMs) continue;
            float rx, ry, height, envelope, wobble;
            if (age < d.delayMs + d.burstMs) {
                float b = smooth((age - d.delayMs) / d.burstMs);
                rx = d.radius * b;
                ry = rx * (.55f + .3f * b);
                height = ry * .55f;
                envelope = smooth(Math.min(b * 2, 1));
                wobble = .15f * b;
            } else {
                float r = (age - d.delayMs - d.burstMs) / d.riseMs;
                rx = d.radius * (1 - .45f * r);
                ry = rx * (.85f + 1.15f * (float) Math.sin(Math.PI * smooth(Math.min(r * 1.2f, 1))));
                height = d.radius * .85f * .55f + riseHeight.getValue() * d.riseMul * (float) Math.pow(r, 1.3);
                envelope = 1 - smooth((r - .72f) / .28f);
                wobble = .15f + .85f * r;
            }
            if (envelope <= .01f || rx <= .01f) continue;

            float t = age * .001f;
            double x = d.x + Math.sin(t * d.wobSpeed + d.phase) * d.wobAmp * wobble;
            double z = d.z + Math.cos(t * d.wobSpeed * .83f + d.phase * 1.7f) * d.wobAmp * wobble;
            count = packEllipsoid(count, camera.getCameraPos(), x, d.y + height, z,
                    rx * 1.85f, ry * 1.85f, rx * 1.85f, envelope, d.colorIndex, d.phase);
        }
        if (count == 0) return;
        data[0] = count;
        data[1] = (float) target.textureWidth / target.textureHeight;
        data[2] = (now % 100_000) / 1000f;
        data[3] = .016f * distort.getValue();
        data[4] = rim.getValue();
        data[5] = tintStrength.getValue() / 100f;
        data[6] = .008f * ripple.getValue();
        data[7] = 1;

        data[8] = projection.m22();
        data[9] = projection.m32();
        data[10] = chroma.getValue() * .6f;
        renderer.render(target, data);
    }

    private void spawnDrops(Vec3d pos, boolean moving, long now) {
        if (!moving) return;
        float spacing = MathHelper.clamp(1.5f / density.getValue(), .1f, 1.5f);
        if (lastSpawnPos != null && lastSpawnPos.squaredDistanceTo(pos) < spacing * spacing) return;
        long seed = seq++;
        long burstAt = Math.max(now + (long) (40 + 160 * hash(seed + 2)), nextBurstMs);
        if (burstAt - now > 350) return;
        lastSpawnPos = pos;
        nextBurstMs = burstAt + (long) (1000 / spawnRate.getValue() * (.85f + .3f * hash(seed + 11)));
        if (drops.size() >= GlassVaporRenderer.MAX_ELEMENTS) drops.removeFirst();
        Drop d = new Drop();
        d.x = pos.x + (hash(seed) - .5f) * .9;
        d.y = pos.y + .02;
        d.z = pos.z + (hash(seed + 1) - .5f) * .9;
        if (source.is("Спина")) {

            float yaw = mc.player.getBodyYaw() * MathHelper.RADIANS_PER_DEGREE;
            double behind = mc.player.getWidth() * .5 + .12;
            d.x = pos.x + MathHelper.sin(yaw) * behind + (hash(seed) - .5f) * .18;
            d.y = pos.y + mc.player.getHeight() * (.55 + .15 * hash(seed + 5));
            d.z = pos.z - MathHelper.cos(yaw) * behind + (hash(seed + 1) - .5f) * .18;
        }
        d.spawnMs = now;
        d.delayMs = burstAt - now;
        d.burstMs = 320 * (.8f + .4f * hash(seed + 3));
        d.riseMs = lifetime.getValue() * (.85f + .3f * hash(seed + 4));
        d.radius = blobSize.getValue() * (.75f + .5f * hash(seed + 6));
        d.colorIndex = (int) (seed * 30 % 360);
        d.riseMul = .85f + hash(seed + 7) * .35f;
        d.wobAmp = .1f + hash(seed + 8) * .12f;
        d.wobSpeed = 1.6f + hash(seed + 9) * 1.8f;
        d.phase = hash(seed + 10) * (float) (Math.PI * 2);
        drops.add(d);
    }

    private int packEllipsoid(int count, Vec3d camera, double x, double y, double z,
                              float ax, float ay, float az, float env, int colorIndex, float phase) {
        float relX = (float) (x - camera.x), relY = (float) (y - camera.y), relZ = (float) (z - camera.z);
        float distance = (float) Math.sqrt(relX * relX + relY * relY + relZ * relZ);
        env *= smooth((distance - Math.max(ax, ay) * .55f - .05f) / .35f);
        centerClip.set(relX, relY, relZ, 1);
        viewProj.transform(centerClip);
        if (env <= .01f || centerClip.w <= .05f || !Float.isFinite(centerClip.w)) return count;
        centerU = centerClip.x / centerClip.w * .5f + .5f;
        centerV = centerClip.y / centerClip.w * .5f + .5f;
        centerLin = centerClip.w;
        float e1x = axisU(ax, 0, 0), e1y = axisV;
        float e2x = axisU(0, ay, 0), e2y = axisV;
        float e3x = axisU(0, 0, az), e3y = axisV;
        float bxx = e1x * e1x + e2x * e2x + e3x * e3x;
        float bxy = e1x * e1y + e2x * e2y + e3x * e3y;
        float byy = e1y * e1y + e2y * e2y + e3y * e3y;
        float mid = .5f * (bxx + byy);
        float disc = (float) Math.sqrt(.25f * (bxx - byy) * (bxx - byy) + bxy * bxy);
        float l1sq = mid + disc;
        float l1 = (float) Math.sqrt(l1sq), l2 = (float) Math.sqrt(Math.max(mid - disc, 1e-12f));
        if (!Float.isFinite(l1) || l1 < 1e-5f || l2 < 1e-5f) return count;
        env *= 1 - smooth((l1 - .35f) / .4f);
        if (env <= .01f) return count;
        float vx = Math.abs(bxy) > 1e-10f ? bxy : (bxx >= byy ? 1 : 0);
        float vy = Math.abs(bxy) > 1e-10f ? l1sq - bxx : (bxx >= byy ? 0 : 1);
        float length = (float) Math.sqrt(vx * vx + vy * vy);
        if (length < 1e-12f) { vx = 1; vy = 0; length = 1; }
        vx /= length; vy /= length;
        float extent = (l1 + l2) * 1.35f + .004f;
        if (centerU + extent < 0 || centerU - extent > 1 || centerV + extent < 0 || centerV - extent > 1) return count;
        int base = 16 + count * 16;
        data[base] = centerU; data[base + 1] = centerV;
        data[base + 2] = centerLin; data[base + 3] = env;
        data[base + 4] = vx * l1; data[base + 5] = vy * l1;
        data[base + 6] = -vy * l2; data[base + 7] = vx * l2;
        data[base + 9] = phase; data[base + 10] = .1f; data[base + 11] = 1;
        int color = getColor(colorIndex);
        data[base + 12] = (color >> 16 & 255) / 255f;
        data[base + 13] = (color >> 8 & 255) / 255f;
        data[base + 14] = (color & 255) / 255f;
        return count + 1;
    }

    private float axisU(float x, float y, float z) {
        viewProj.transform(axisClip.set(x, y, z, 0));
        float iw2 = 1 / (centerClip.w * centerClip.w);
        axisV = .5f * (axisClip.y * centerClip.w - centerClip.y * axisClip.w) * iw2;
        return .5f * (axisClip.x * centerClip.w - centerClip.x * axisClip.w) * iw2;
    }

    private int getColor(int index) {
        if (colorMode.is("Тема")) return ColorUtil.getClientColor1(index);
        float phase = (System.currentTimeMillis() % 8000) / 8000f + index / 360f;
        if (colorMode.is("Радуга")) return Color.HSBtoRGB(phase % 1, 1, 1);
        if (!useSecondColor.getValue()) return customColor.getValue();
        return ColorUtil.interpolateColor(customColor.getValue(), customSecondColor.getValue(),
                .5f + .5f * (float) Math.sin(phase * Math.PI * 2));
    }

    private static float smooth(float t) { t = MathHelper.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    private static float hash(long seed) {
        long n = (seed ^ (seed >>> 30)) * 0xbf58476d1ce4e5b9L;
        n = (n ^ (n >>> 27)) * 0x94d049bb133111ebL;
        return ((n ^ (n >>> 31)) >>> 40) / (float) (1 << 24);
    }

    private static final class Drop {
        double x, y, z;
        long spawnMs;
        int colorIndex;
        float delayMs, burstMs, riseMs, radius, riseMul, wobAmp, wobSpeed, phase;
    }
}
