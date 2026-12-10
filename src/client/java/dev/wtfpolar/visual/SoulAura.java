package dev.wtfpolar.visual;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Instance;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(
        name = "Soul Aura",
        desc = "Светящиеся души со шлейфами, руническая печать под ногами и искры",
        category = Category.RENDER
)
public class SoulAura extends Module {

    public static SoulAura getInstance() {
        return Instance.get(SoulAura.class);
    }

    public final ModeSetting style = new ModeSetting(this, "Стиль", "Души", "Атом", "Вихрь");
    public final ModeSetting palette = new ModeSetting(this, "Палитра", "Неон", "Радуга", "Закат", "Лёд", "Токсик", "Сакура");
    public final SliderSetting count = new SliderSetting(this, "Количество душ", 4F, 1F, 8F, 1F);
    public final SliderSetting radius = new SliderSetting(this, "Радиус", 0.75F, 0.4F, 1.6F, 0.05F);
    public final SliderSetting speed = new SliderSetting(this, "Скорость", 1.0F, 0.2F, 3.0F, 0.05F);
    public final SliderSetting trailLength = new SliderSetting(this, "Длина шлейфа", 22F, 4F, 48F, 1F);
    public final SliderSetting orbSize = new SliderSetting(this, "Размер души", 1.0F, 0.4F, 2.0F, 0.05F);
    public final SliderSetting brightness = new SliderSetting(this, "Яркость", 0.85F, 0.2F, 1.0F, 0.05F);
    public final BooleanSetting runes = new BooleanSetting(this, "Руны под ногами", true);
    public final BooleanSetting sparks = new BooleanSetting(this, "Искры", true);
    public final BooleanSetting firstPerson = new BooleanSetting(this, "В первом лице", false);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Сквозь стены", false);

    {
        settings(style, palette, count, radius, speed, trailLength, orbSize, brightness,
                runes, sparks, firstPerson, throughWalls);
    }


    private static final int MAX_ORBS = 8;
    private static final int MAX_TRAIL = 64;
    private static final int MAX_SPARKS = 90;
    private static final float TAU = (float) (Math.PI * 2);

    private final Orb[] orbs = new Orb[MAX_ORBS];
    private final List<Spark> sparkList = new ArrayList<>();
    private float time;
    private float appear;
    private float sparkAccumulator;
    private long lastNanos;

    private static final int GLOW_SEGMENTS = 18;
    private final float[] bx = new float[GLOW_SEGMENTS + 1];
    private final float[] by = new float[GLOW_SEGMENTS + 1];
    private final float[] bz = new float[GLOW_SEGMENTS + 1];
    private final Vector3f camRight = new Vector3f();
    private final Vector3f camUp = new Vector3f();

    private double cx, cy, cz;
    private Matrix4f matrix;
    private VertexConsumer vc;

    public SoulAura() {
        for (int i = 0; i < MAX_ORBS; i++) orbs[i] = new Orb();
    }

    @Override
    protected void onEnable() {
        appear = 0f;
        lastNanos = 0L;
        resetTrails();
        sparkList.clear();
    }

    @Override
    protected void onDisable() {
        resetTrails();
        sparkList.clear();
    }

    private void resetTrails() {
        for (Orb orb : orbs) orb.size = 0;
    }


    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null) return;

        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0f : (now - lastNanos) / 1_000_000_000f;
        lastNanos = now;
        dt = MathHelper.clamp(dt, 0f, 0.1f);

        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue()) {
            resetTrails();
            sparkList.clear();
            return;
        }

        time += dt * speed.getValue();
        appear = Math.min(1f, appear + dt * 2.2f);

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        cx = camPos.x;
        cy = camPos.y;
        cz = camPos.z;
        prepareBillboard(camera.getRotation());

        Vec3d base = mc.player.getLerpedPos(event.getTickDelta());
        float heightScale = mc.player.getHeight() / 1.8f;

        int n = Math.round(MathHelper.clamp(count.getValue(), 1f, MAX_ORBS));
        updateOrbs(base, n, heightScale);
        if (sparks.getValue()) updateSparks(base, dt);
        else sparkList.clear();

        RenderLayer layer = throughWalls.getValue() ? Layers.NO_DEPTH : Layers.DEPTH;
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(Layers.ALLOCATOR);
        vc = immediate.getBuffer(layer);
        matrix = event.getMatrixStack().peek().getPositionMatrix();

        try {
            if (runes.getValue()) drawRunes(base);
            for (int i = 0; i < n; i++) drawTrail(orbs[i], i, n);
            for (int i = 0; i < n; i++) drawOrb(orbs[i], i, n);
            if (sparks.getValue()) drawSparks();
        } finally {
            immediate.draw();
            vc = null;
            matrix = null;
        }
    }


    private void updateOrbs(Vec3d base, int n, float hs) {
        float r = radius.getValue();
        String mode = currentStyle();

        for (int i = 0; i < n; i++) {
            Orb orb = orbs[i];
            float phase = i / (float) n * TAU;
            double x, y, z;

            switch (mode) {
                case "Атом" -> {
                    float a = time * 3.0f + i * 1.3f;
                    float incline = (float) Math.toRadians(62);
                    float tilt = i * (float) Math.PI / n;
                    double px = Math.cos(a) * r * 1.05;
                    double pz = Math.sin(a) * r * 1.05;
                    double py = -pz * Math.sin(incline);
                    pz = pz * Math.cos(incline);
                    double rx = px * Math.cos(tilt) - pz * Math.sin(tilt);
                    double rz = px * Math.sin(tilt) + pz * Math.cos(tilt);
                    x = rx;
                    y = 1.0 * hs + py;
                    z = rz;
                }
                case "Вихрь" -> {
                    float u = frac(time * 0.25f + i / (float) n);
                    float rr = r * (1.25f - 0.65f * u);
                    float a = time * 3.5f + phase + u * 6f;
                    x = Math.cos(a) * rr;
                    y = u * 2.15 * hs;
                    z = Math.sin(a) * rr;
                }
                default -> {
                    float a = time * 2.2f + phase;
                    float rr = r * (1f + 0.12f * MathHelper.sin(time * 1.7f + i * 2.1f));
                    x = Math.cos(a) * rr;
                    y = (0.15 + 1.6 * (0.5 + 0.5 * Math.sin(time * 1.1f + i * 1.9f))) * hs;
                    z = Math.sin(a) * rr;
                }
            }

            orb.x = base.x + x;
            orb.y = base.y + y;
            orb.z = base.z + z;
            orb.push();
        }
        for (int i = n; i < MAX_ORBS; i++) orbs[i].size = 0;
    }

    private void updateSparks(Vec3d base, float dt) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        float r = radius.getValue() * 1.25f;

        sparkAccumulator += dt * 22f;
        while (sparkAccumulator >= 1f && sparkList.size() < MAX_SPARKS) {
            sparkAccumulator -= 1f;
            Spark s = new Spark();
            float a = rnd.nextFloat() * TAU;
            float d = 0.15f + rnd.nextFloat() * r;
            s.x = base.x + Math.cos(a) * d;
            s.y = base.y + rnd.nextFloat() * 0.35;
            s.z = base.z + Math.sin(a) * d;
            s.vx = (rnd.nextFloat() - 0.5f) * 0.12f;
            s.vy = 0.35f + rnd.nextFloat() * 0.65f;
            s.vz = (rnd.nextFloat() - 0.5f) * 0.12f;
            s.life = 1.1f + rnd.nextFloat() * 1.2f;
            s.hue = rnd.nextFloat();
            s.twinkle = rnd.nextFloat() * TAU;
            s.scale = 0.6f + rnd.nextFloat() * 0.8f;
            sparkList.add(s);
        }
        if (sparkAccumulator > 1f) sparkAccumulator = 1f;

        Iterator<Spark> it = sparkList.iterator();
        while (it.hasNext()) {
            Spark s = it.next();
            s.age += dt;
            if (s.age >= s.life) {
                it.remove();
                continue;
            }
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.z += s.vz * dt;
            s.vy *= (1f - dt * 0.6f);
        }
    }


    private void drawOrb(Orb orb, int i, int n) {
        float s = orbSize.getValue();
        float pulse = 0.85f + 0.15f * MathHelper.sin(time * 6f + i * 1.7f);
        int rgb = colorAt(time * 0.15f + i / (float) n);

        glow(orb.x, orb.y, orb.z, 0.42f * s * pulse, rgb, 0.32f);
        glow(orb.x, orb.y, orb.z, 0.16f * s, whiten(rgb, 0.35f), 0.9f);
        glow(orb.x, orb.y, orb.z, 0.065f * s, 0xFFFFFF, 1.0f);
        star(orb.x, orb.y, orb.z, 0.3f * s * pulse, 0.012f * s, whiten(rgb, 0.6f), 0.55f, time * 0.8f + i);
    }

    private void drawTrail(Orb orb, int index, int n) {
        int len = Math.min(orb.size, Math.round(trailLength.getValue()));
        if (len < 2) return;
        float s = orbSize.getValue();
        float colorBase = time * 0.15f + index / (float) n;

        for (int k = 0; k < len - 1; k++) {
            Vec3d a = orb.get(k);
            Vec3d b = orb.get(k + 1);
            float t0 = k / (float) (len - 1);
            float t1 = (k + 1) / (float) (len - 1);

            float w0 = 0.11f * s * (1f - t0);
            float w1 = 0.11f * s * (1f - t1);
            float al0 = (float) Math.pow(1f - t0, 1.6) * 0.7f;
            float al1 = (float) Math.pow(1f - t1, 1.6) * 0.7f;
            int c0 = colorAt(colorBase + t0 * 0.35f);
            int c1 = colorAt(colorBase + t1 * 0.35f);

            ribbon(a, b, w0, w1, c0, al0 * 0.55f, c1, al1 * 0.55f);
            ribbon(a, b, w0 * 0.3f, w1 * 0.3f, whiten(c0, 0.55f), al0, whiten(c1, 0.55f), al1);
        }
    }

    private void drawRunes(Vec3d base) {
        double y = base.y + 0.02;
        float r0 = radius.getValue() * 1.25f;
        float breathe = 0.8f + 0.2f * MathHelper.sin(time * 2.4f);

        groundDisc(base.x, y, base.z, r0 * 1.15f, colorAt(time * 0.1f), 0.12f * breathe);

        final int seg = 96;
        for (int i = 0; i < seg; i++) {
            float a0 = i / (float) seg * TAU;
            float a1 = (i + 1) / (float) seg * TAU;
            int c0 = colorAt(a0 / TAU + time * 0.12f);
            int c1 = colorAt(a1 / TAU + time * 0.12f);
            ringSeg(base.x, y, base.z, a0, a1, r0 - 0.16f, r0, c0, c1, 0f, 0.45f * breathe);
            ringSeg(base.x, y, base.z, a0, a1, r0, r0 + 0.16f, c0, c1, 0.45f * breathe, 0f);
            ringSeg(base.x, y, base.z, a0, a1, r0 - 0.018f, r0 + 0.018f, whiten(c0, 0.5f), whiten(c1, 0.5f), 0.95f, 0.95f);
        }

        float r1 = r0 * 0.74f;
        final int dashes = 12;
        float rot = -time * 0.7f;
        for (int d = 0; d < dashes; d++) {
            float start = rot + d / (float) dashes * TAU;
            float span = TAU / dashes * 0.58f;
            int sub = 6;
            for (int k = 0; k < sub; k++) {
                float a0 = start + span * k / sub;
                float a1 = start + span * (k + 1) / sub;
                int c = colorAt(d / (float) dashes + time * 0.2f);
                ringSeg(base.x, y, base.z, a0, a1, r1 - 0.03f, r1 + 0.03f, c, c, 0.75f, 0.75f);
            }
        }

        float r2 = r1 * 0.9f;
        for (int tri = 0; tri < 2; tri++) {
            float off = (tri == 0 ? time * 0.35f : -time * 0.35f + (float) Math.PI / 3f);
            for (int v = 0; v < 3; v++) {
                float a0 = off + v * TAU / 3f;
                float a1 = off + (v + 1) * TAU / 3f;
                double x0 = base.x + Math.cos(a0) * r2, z0 = base.z + Math.sin(a0) * r2;
                double x1 = base.x + Math.cos(a1) * r2, z1 = base.z + Math.sin(a1) * r2;
                int c = colorAt(tri * 0.5f + time * 0.15f);
                groundLine(x0, y + 0.001, z0, x1, z1, 0.06f, c, 0.25f);
                groundLine(x0, y + 0.002, z0, x1, z1, 0.018f, whiten(c, 0.4f), 0.85f);
            }
        }

        float r3 = r0 * 0.3f;
        for (int i = 0; i < 48; i++) {
            float a0 = i / 48f * TAU, a1 = (i + 1) / 48f * TAU;
            int c = colorAt(time * 0.3f + i / 48f);
            ringSeg(base.x, y, base.z, a0, a1, r3 - 0.015f, r3 + 0.015f, c, c, 0.8f, 0.8f);
        }

        float p = frac(time * 0.55f);
        float pr = r0 * (0.25f + 1.2f * p);
        float pa = (1f - p) * 0.55f;
        for (int i = 0; i < 64; i++) {
            float a0 = i / 64f * TAU, a1 = (i + 1) / 64f * TAU;
            int c = colorAt(time * 0.2f + i / 64f);
            ringSeg(base.x, y, base.z, a0, a1, pr - 0.09f, pr, c, c, 0f, pa);
            ringSeg(base.x, y, base.z, a0, a1, pr, pr + 0.03f, c, c, pa, 0f);
        }
    }

    private void drawSparks() {
        for (Spark s : sparkList) {
            float k = s.age / s.life;
            float fade = MathHelper.sin(k * (float) Math.PI);
            float tw = 0.55f + 0.45f * MathHelper.sin(time * 9f + s.twinkle);
            float a = fade * tw;
            int rgb = colorAt(s.hue + time * 0.1f);
            glow(s.x, s.y, s.z, 0.07f * s.scale, rgb, a * 0.55f);
            star(s.x, s.y, s.z, 0.085f * s.scale * tw, 0.008f, whiten(rgb, 0.65f), a, s.twinkle);
        }
    }


    private void prepareBillboard(Quaternionf rot) {
        Vector3f tmp = new Vector3f();
        for (int i = 0; i <= GLOW_SEGMENTS; i++) {
            float a = i / (float) GLOW_SEGMENTS * TAU;
            tmp.set(MathHelper.cos(a), MathHelper.sin(a), 0f);
            rot.transform(tmp);
            bx[i] = tmp.x;
            by[i] = tmp.y;
            bz[i] = tmp.z;
        }
        rot.transform(camRight.set(1f, 0f, 0f));
        rot.transform(camUp.set(0f, 1f, 0f));
    }

    private void glow(double x, double y, double z, float r, int rgb, float alpha) {
        float px = (float) (x - cx), py = (float) (y - cy), pz = (float) (z - cz);
        int center = argb(rgb, alpha);
        int edge = argb(rgb, 0f);
        for (int i = 0; i < GLOW_SEGMENTS; i++) {
            v(px, py, pz, center);
            v(px + bx[i] * r, py + by[i] * r, pz + bz[i] * r, edge);
            v(px + bx[i + 1] * r, py + by[i + 1] * r, pz + bz[i + 1] * r, edge);
        }
    }

    private void star(double x, double y, double z, float len, float thick, int rgb, float alpha, float spin) {
        float px = (float) (x - cx), py = (float) (y - cy), pz = (float) (z - cz);
        float cs = MathHelper.cos(spin * 0.5f), sn = MathHelper.sin(spin * 0.5f);
        float ax = camRight.x * cs + camUp.x * sn, ay = camRight.y * cs + camUp.y * sn, az = camRight.z * cs + camUp.z * sn;
        float bxv = -camRight.x * sn + camUp.x * cs, byv = -camRight.y * sn + camUp.y * cs, bzv = -camRight.z * sn + camUp.z * cs;
        beam(px, py, pz, ax, ay, az, bxv, byv, bzv, len, thick, rgb, alpha);
        beam(px, py, pz, bxv, byv, bzv, ax, ay, az, len, thick, rgb, alpha);
    }

    private void beam(float px, float py, float pz, float dx, float dy, float dz,
                      float sx, float sy, float sz, float len, float thick, int rgb, float alpha) {
        int c = argb(rgb, alpha);
        int e = argb(rgb, 0f);
        float tx = sx * thick, ty = sy * thick, tz = sz * thick;
        float ex = dx * len, ey = dy * len, ez = dz * len;
        v(px + ex, py + ey, pz + ez, e); v(px + tx, py + ty, pz + tz, c); v(px, py, pz, c);
        v(px + ex, py + ey, pz + ez, e); v(px, py, pz, c); v(px - tx, py - ty, pz - tz, c);
        v(px - ex, py - ey, pz - ez, e); v(px + tx, py + ty, pz + tz, c); v(px, py, pz, c);
        v(px - ex, py - ey, pz - ez, e); v(px, py, pz, c); v(px - tx, py - ty, pz - tz, c);
    }

    private void ribbon(Vec3d a, Vec3d b, float w0, float w1, int c0, float a0, int c1, float a1) {
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        double vx = a.x - cx, vy = a.y - cy, vz = a.z - cz;
        double sx = dy * vz - dz * vy;
        double sy = dz * vx - dx * vz;
        double sz = dx * vy - dy * vx;
        double l = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1.0e-6) return;
        sx /= l; sy /= l; sz /= l;

        float ax = (float) (a.x - cx), ay = (float) (a.y - cy), az = (float) (a.z - cz);
        float bxp = (float) (b.x - cx), byp = (float) (b.y - cy), bzp = (float) (b.z - cz);
        int ca = argb(c0, a0), cb = argb(c1, a1);
        int ea = argb(c0, 0f), eb = argb(c1, 0f);

        float s0x = (float) sx * w0, s0y = (float) sy * w0, s0z = (float) sz * w0;
        float s1x = (float) sx * w1, s1y = (float) sy * w1, s1z = (float) sz * w1;

        quad(ax, ay, az, ca, bxp, byp, bzp, cb,
                bxp + s1x, byp + s1y, bzp + s1z, eb, ax + s0x, ay + s0y, az + s0z, ea);
        quad(ax, ay, az, ca, bxp, byp, bzp, cb,
                bxp - s1x, byp - s1y, bzp - s1z, eb, ax - s0x, ay - s0y, az - s0z, ea);
    }

    private void ringSeg(double ox, double y, double oz, float a0, float a1, float rIn, float rOut,
                         int c0, int c1, float alphaIn, float alphaOut) {
        if (rIn < 0f) rIn = 0f;
        float c0s = MathHelper.cos(a0), s0 = MathHelper.sin(a0);
        float c1s = MathHelper.cos(a1), s1 = MathHelper.sin(a1);
        float bxp = (float) (ox - cx), byp = (float) (y - cy), bzp = (float) (oz - cz);
        quad(bxp + c0s * rIn, byp, bzp + s0 * rIn, argb(c0, alphaIn),
                bxp + c1s * rIn, byp, bzp + s1 * rIn, argb(c1, alphaIn),
                bxp + c1s * rOut, byp, bzp + s1 * rOut, argb(c1, alphaOut),
                bxp + c0s * rOut, byp, bzp + s0 * rOut, argb(c0, alphaOut));
    }

    private void groundDisc(double ox, double y, double oz, float r, int rgb, float alpha) {
        float bxp = (float) (ox - cx), byp = (float) (y - cy), bzp = (float) (oz - cz);
        int c = argb(rgb, alpha), e = argb(rgb, 0f);
        int seg = 48;
        for (int i = 0; i < seg; i++) {
            float a0 = i / (float) seg * TAU, a1 = (i + 1) / (float) seg * TAU;
            v(bxp, byp, bzp, c);
            v(bxp + MathHelper.cos(a0) * r, byp, bzp + MathHelper.sin(a0) * r, e);
            v(bxp + MathHelper.cos(a1) * r, byp, bzp + MathHelper.sin(a1) * r, e);
        }
    }

    private void groundLine(double x0, double y, double z0, double x1, double z1, float w, int rgb, float alpha) {
        double dx = x1 - x0, dz = z1 - z0;
        double l = Math.sqrt(dx * dx + dz * dz);
        if (l < 1.0e-6) return;
        float nx = (float) (-dz / l) * w, nz = (float) (dx / l) * w;
        float ax = (float) (x0 - cx), ay = (float) (y - cy), az = (float) (z0 - cz);
        float bxp = (float) (x1 - cx), bzp = (float) (z1 - cz);
        int c = argb(rgb, alpha), e = argb(rgb, 0f);
        quad(ax, ay, az, c, bxp, ay, bzp, c, bxp + nx, ay, bzp + nz, e, ax + nx, ay, az + nz, e);
        quad(ax, ay, az, c, bxp, ay, bzp, c, bxp - nx, ay, bzp - nz, e, ax - nx, ay, az - nz, e);
    }

    private void quad(float x0, float y0, float z0, int c0,
                      float x1, float y1, float z1, int c1,
                      float x2, float y2, float z2, int c2,
                      float x3, float y3, float z3, int c3) {
        v(x0, y0, z0, c0); v(x1, y1, z1, c1); v(x2, y2, z2, c2);
        v(x0, y0, z0, c0); v(x2, y2, z2, c2); v(x3, y3, z3, c3);
    }

    private void v(float x, float y, float z, int argb) {
        vc.vertex(matrix, x, y, z).color(argb);
    }


    private static final int[] NEON = {0x00E5FF, 0x7C4DFF, 0xFF2BD6};
    private static final int[] SUNSET = {0xFF5F6D, 0xFFC371, 0xFF2E63};
    private static final int[] ICE = {0xE0F7FF, 0x7FDBFF, 0x3D7BFF};
    private static final int[] TOXIC = {0xB6FF3B, 0x2BFFB1, 0x00C853};
    private static final int[] SAKURA = {0xFFB7D5, 0xFF6FB5, 0xC77DFF};

    private int colorAt(float t) {
        t = frac(t);
        String p = currentPalette();
        if (p.equals("Радуга")) {
            return java.awt.Color.HSBtoRGB(t, 0.7f, 1f) & 0xFFFFFF;
        }
        int[] pal = switch (p) {
            case "Закат" -> SUNSET;
            case "Лёд" -> ICE;
            case "Токсик" -> TOXIC;
            case "Сакура" -> SAKURA;
            default -> NEON;
        };
        float f = t * pal.length;
        int i = (int) f;
        float k = f - i;
        k = k * k * (3f - 2f * k);
        return lerpRgb(pal[i % pal.length], pal[(i + 1) % pal.length], k);
    }

    private String currentPalette() {
        for (String s : new String[]{"Радуга", "Закат", "Лёд", "Токсик", "Сакура"}) {
            if (palette.is(s)) return s;
        }
        return "Неон";
    }

    private String currentStyle() {
        if (style.is("Атом")) return "Атом";
        if (style.is("Вихрь")) return "Вихрь";
        return "Души";
    }

    private int argb(int rgb, float alpha) {
        float a = MathHelper.clamp(alpha * brightness.getValue() * appear, 0f, 1f);
        return ((int) (a * 255f) << 24) | (rgb & 0xFFFFFF);
    }

    private static int whiten(int rgb, float f) {
        return lerpRgb(rgb, 0xFFFFFF, f);
    }

    private static int lerpRgb(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }


    private static final class Orb {
        final double[] tx = new double[MAX_TRAIL];
        final double[] ty = new double[MAX_TRAIL];
        final double[] tz = new double[MAX_TRAIL];
        int head = -1;
        int size;
        double x, y, z;

        void push() {
            if (size > 0) {
                double dx = x - tx[head], dy = y - ty[head], dz = z - tz[head];
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 > 0.9 * 0.9) {
                    size = 0;
                } else if (d2 < 0.03 * 0.03) {
                    return;
                }
            }
            head = (head + 1) % MAX_TRAIL;
            tx[head] = x;
            ty[head] = y;
            tz[head] = z;
            if (size < MAX_TRAIL) size++;
        }

        Vec3d get(int k) {
            if (k == 0) return new Vec3d(x, y, z);
            int idx = Math.floorMod(head - (k - 1), MAX_TRAIL);
            return new Vec3d(tx[idx], ty[idx], tz[idx]);
        }
    }

    private static final class Spark {
        double x, y, z;
        float vx, vy, vz;
        float age, life, hue, twinkle, scale;
    }

    private static final class Layers {
        static final BufferAllocator ALLOCATOR = new BufferAllocator(1 << 18);

        static final RenderPipeline DEPTH_PIPELINE = RenderPipelines.register(
                RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                        .withLocation(Identifier.of("client", "pipeline/soul_aura"))
                        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
                        .withCull(false)
                        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withBlend(BlendFunction.LIGHTNING)
                        .build());

        static final RenderPipeline NO_DEPTH_PIPELINE = RenderPipelines.register(
                RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                        .withLocation(Identifier.of("client", "pipeline/soul_aura_xray"))
                        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
                        .withCull(false)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withBlend(BlendFunction.LIGHTNING)
                        .build());

        static final RenderLayer DEPTH = RenderLayer.of("soul_aura",
                RenderSetup.builder(DEPTH_PIPELINE).expectedBufferSize(1 << 16).build());

        static final RenderLayer NO_DEPTH = RenderLayer.of("soul_aura_xray",
                RenderSetup.builder(NO_DEPTH_PIPELINE).expectedBufferSize(1 << 16).build());
    }
}
