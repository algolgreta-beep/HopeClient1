package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.preview.ModulePreview;
import dev.wtfpolar.module.api.preview.PreviewContext;
import dev.wtfpolar.module.api.preview.PreviewSettings;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;

@ModuleInfo(
        name = "Trails",
        desc = "Плавный шлейф за игроком",
        category = Category.RENDER
)
public class Trails extends Module implements ModulePreview {

    public ButtonSetting previewButton = PreviewSettings.button(this);

    public final ModeSetting    style       = new ModeSetting(this, "Стиль", "Лента", "Линия");
    public final ModeSetting    colorMode   = new ModeSetting(this, "Цвет", "Клиент", "Радуга");
    public final SliderSetting  length      = new SliderSetting(this, "Длина (сек)", 1.0f, 0.2f, 3.0f, 0.05f);
    public final SliderSetting  height      = new SliderSetting(this, "Высота", 0.55f, 0.1f, 1.0f, 0.05f);
    public final SliderSetting  thickness   = new SliderSetting(this, "Толщина", 0.07f, 0.02f, 0.25f, 0.01f)
            .setVisible(() -> style.is("Линия"));
    public final SliderSetting  opacity     = new SliderSetting(this, "Непрозрачность", 0.7f, 0.1f, 1.0f, 0.05f);
    public final BooleanSetting glow        = new BooleanSetting(this, "Свечение", true);
    public final BooleanSetting others      = new BooleanSetting(this, "Другие игроки", false);
    public final BooleanSetting firstPerson = new BooleanSetting(this, "От 1-го лица", true);

    private final PreviewSettings previewSettings = PreviewSettings.withoutInterval(this, 4F, 0F);
    private static final double PREVIEW_ORBIT_MS = 4000.0;

    private static final int    MAX_POINTS   = 512;
    private static final double MIN_STEP_SQ  = 0.05 * 0.05;
    private static final double TELEPORT_SQ  = 6.0 * 6.0;
    private static final double OTHERS_RANGE = 64.0 * 64.0;

    private static final RenderPipeline BODY_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/trails/body"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build());

    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/trails/glow"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build());

    private static final RenderLayer BODY_LAYER = RenderLayer.of("trails_body",
            RenderSetup.builder(BODY_PIPELINE).expectedBufferSize(1 << 16).build());
    private static final RenderLayer GLOW_LAYER = RenderLayer.of("trails_glow",
            RenderSetup.builder(GLOW_PIPELINE).expectedBufferSize(1 << 16).build());

    private final BufferAllocator allocator = new BufferAllocator(1 << 18);
    private final Map<Integer, Trail> trails = new HashMap<>();
    private final List<Trail> visible = new ArrayList<>();
    private final List<Entity> tracked = new ArrayList<>();
    private long frame;
    private long lastNanos;
    private float stateAnim;

    private LivingEntity previewEntity;


    @Override
    protected void onEnable() {
        trails.clear();
        stateAnim = 0f;
        lastNanos = 0L;
    }

    @Override
    protected void onDisable() {
        trails.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        trails.clear();
    }


    @Override
    public PreviewSettings previewSettings() {
        return previewSettings;
    }

    @Override
    public boolean previewNeedsDummy() {
        return true;
    }

    @Override
    public boolean previewControlsDummy() {
        return true;
    }

    @Override
    public void previewStart(PreviewContext ctx) {
        previewEntity = ctx.dummy();
    }

    @Override
    public void previewTick(PreviewContext ctx) {
        previewEntity = ctx.dummy();
        if (previewEntity == null) return;
        double angle = ctx.elapsedMs() / PREVIEW_ORBIT_MS * Math.PI * 2.0;
        double radius = 1.6;
        Vec3d anchor = ctx.anchor();
        previewEntity.setPosition(anchor.x + Math.cos(angle) * radius, anchor.y, anchor.z + Math.sin(angle) * radius);
        float yaw = (float) Math.toDegrees(angle);
        previewEntity.setYaw(yaw);
        previewEntity.setBodyYaw(yaw);
        previewEntity.setHeadYaw(yaw);
    }

    @Override
    public void previewSpawn(PreviewContext ctx) {
    }

    @Override
    public void previewStop() {
        if (previewEntity != null) trails.remove(previewEntity.getId());
        previewEntity = null;
    }


    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.player == null || mc.world == null) return;

        long nanos = System.nanoTime();
        float dt = lastNanos == 0L ? 0.016f : Math.min(0.1f, (nanos - lastNanos) / 1.0E9f);
        lastNanos = nanos;
        stateAnim += (1f - stateAnim) * (1f - (float) Math.exp(-dt * 6f));

        float tickDelta = e.getTickDelta();
        long now = System.currentTimeMillis();
        long lifeMs = (long) (length.getValue() * 1000f);
        frame++;

        tracked.clear();
        tracked.add(mc.player);
        if (previewEntity != null && !previewEntity.isRemoved()) tracked.add(previewEntity);
        if (others.getValue()) {
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p != mc.player && !p.isInvisible() && p.squaredDistanceTo(mc.player) < OTHERS_RANGE) tracked.add(p);
            }
        }

        visible.clear();
        boolean hideSelf = mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue();
        for (Entity entity : tracked) {
            Vec3d pos = entity.getLerpedPos(tickDelta);
            Trail t = trails.computeIfAbsent(entity.getId(), id -> new Trail());
            t.seen = frame;
            t.height = entity.getHeight();
            t.sample(pos, now, lifeMs);
            if (!(hideSelf && entity == mc.player) && t.points.size() >= 1) {
                t.headX = pos.x;
                t.headY = pos.y;
                t.headZ = pos.z;
                visible.add(t);
            }
        }
        trails.values().removeIf(t -> t.seen != frame);
        if (visible.isEmpty() || stateAnim < 0.02f) return;

        Vec3d cam = mc.getEntityRenderDispatcher().camera.getCameraPos();
        Matrix4f mat = e.getMatrixStack().peek().getPositionMatrix();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        boolean line = style.is("Линия");
        float alphaMul = opacity.getValue() * stateAnim;

        VertexConsumer body = immediate.getBuffer(BODY_LAYER);
        for (Trail t : visible) {
            t.build(now, lifeMs);
            if (line) emitLine(body, mat, t, cam, thickness.getValue(), alphaMul, 1f);
            else emitRibbon(body, mat, t, cam, alphaMul);
        }
        if (glow.getValue()) {
            VertexConsumer glowBuf = immediate.getBuffer(GLOW_LAYER);
            for (Trail t : visible) {
                if (line) emitLine(glowBuf, mat, t, cam, thickness.getValue() * 3.2f, alphaMul * 0.35f, 0.6f);
                else emitRibbonGlow(glowBuf, mat, t, cam, alphaMul);
            }
        }
        immediate.draw();
    }

    private void emitRibbon(VertexConsumer buf, Matrix4f mat, Trail t, Vec3d cam, float alphaMul) {
        float h = height.getValue() * t.height;
        int n = t.count;
        for (int i = 0; i < n - 1; i++) {
            float ax = (float) (t.xs[i] - cam.x), ay = (float) (t.ys[i] - cam.y), az = (float) (t.zs[i] - cam.z);
            float bx = (float) (t.xs[i + 1] - cam.x), by = (float) (t.ys[i + 1] - cam.y), bz = (float) (t.zs[i + 1] - cam.z);
            int ca = t.colors[i], cb = t.colors[i + 1];
            float fa = t.fades[i] * alphaMul, fb = t.fades[i + 1] * alphaMul;
            vertex(buf, mat, ax, ay + 0.02f, az, ca, fa);
            vertex(buf, mat, bx, by + 0.02f, bz, cb, fb);
            vertex(buf, mat, bx, by + h, bz, cb, fb * 0.08f);
            vertex(buf, mat, ax, ay + h, az, ca, fa * 0.08f);
        }
    }

    private void emitRibbonGlow(VertexConsumer buf, Matrix4f mat, Trail t, Vec3d cam, float alphaMul) {
        int n = t.count;
        for (int i = 0; i < n - 1; i++) {
            float ax = (float) (t.xs[i] - cam.x), ay = (float) (t.ys[i] - cam.y), az = (float) (t.zs[i] - cam.z);
            float bx = (float) (t.xs[i + 1] - cam.x), by = (float) (t.ys[i + 1] - cam.y), bz = (float) (t.zs[i + 1] - cam.z);
            int ca = t.colors[i], cb = t.colors[i + 1];
            float fa = t.fades[i] * alphaMul, fb = t.fades[i + 1] * alphaMul;
            vertex(buf, mat, ax, ay + 0.02f, az, ca, fa * 0.9f);
            vertex(buf, mat, bx, by + 0.02f, bz, cb, fb * 0.9f);
            vertex(buf, mat, bx, by + 0.14f, bz, cb, 0f);
            vertex(buf, mat, ax, ay + 0.14f, az, ca, 0f);
        }
    }

    private void emitLine(VertexConsumer buf, Matrix4f mat, Trail t, Vec3d cam, float width, float alphaMul, float edge) {
        float yOff = height.getValue() * t.height;
        int n = t.count;
        if (n < 2) return;
        float half = width * 0.5f;
        float prevLx = 0, prevLy = 0, prevLz = 0, prevRx = 0, prevRy = 0, prevRz = 0;
        for (int i = 0; i < n; i++) {
            double px = t.xs[i], py = t.ys[i] + yOff, pz = t.zs[i];
            int i0 = Math.max(0, i - 1), i1 = Math.min(n - 1, i + 1);
            double dx = t.xs[i1] - t.xs[i0], dy = t.ys[i1] - t.ys[i0], dz = t.zs[i1] - t.zs[i0];
            double vx = cam.x - px, vy = cam.y - py, vz = cam.z - pz;
            double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
            double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (len < 1.0E-6) {
                sx = 0; sy = 1; sz = 0;
                len = 1;
            }
            float k = (float) (half * Math.min(1.0, 0.35 + t.fades[i]) / len);
            float cx = (float) (px - cam.x), cy = (float) (py - cam.y), cz = (float) (pz - cam.z);
            float lx = cx - (float) sx * k, ly = cy - (float) sy * k, lz = cz - (float) sz * k;
            float rx = cx + (float) sx * k, ry = cy + (float) sy * k, rz = cz + (float) sz * k;
            if (i > 0) {
                int ca = t.colors[i - 1], cb = t.colors[i];
                float fa = t.fades[i - 1] * alphaMul, fb = t.fades[i] * alphaMul;
                vertex(buf, mat, prevLx, prevLy, prevLz, ca, fa * edge);
                vertex(buf, mat, lx, ly, lz, cb, fb * edge);
                vertex(buf, mat, rx, ry, rz, cb, fb * edge);
                vertex(buf, mat, prevRx, prevRy, prevRz, ca, fa * edge);
            }
            prevLx = lx; prevLy = ly; prevLz = lz;
            prevRx = rx; prevRy = ry; prevRz = rz;
        }
    }

    private static void vertex(VertexConsumer buf, Matrix4f mat, float x, float y, float z, int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, (int) (alpha * 255f)));
        buf.vertex(mat, x, y, z).color(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, a);
    }

    private int colorAt(int index, long now) {
        if (colorMode.is("Радуга")) {
            float hue = (now % 4000L) / 4000f + index * 0.012f;
            return Color.HSBtoRGB(hue - (float) Math.floor(hue), 0.7f, 1f);
        }
        return ColorUtil.fade(index * 3);
    }


    private final class Trail {
        final ArrayDeque<double[]> points = new ArrayDeque<>();
        long seen;
        float height = 1.8f;
        double headX, headY, headZ;

        double[] xs = new double[64], ys = new double[64], zs = new double[64];
        float[] fades = new float[64];
        int[] colors = new int[64];
        int count;

        void sample(Vec3d pos, long now, long lifeMs) {
            double[] last = points.peekLast();
            if (last == null) {
                points.addLast(new double[]{pos.x, pos.y, pos.z, now});
            } else {
                double dx = pos.x - last[0], dy = pos.y - last[1], dz = pos.z - last[2];
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 > TELEPORT_SQ) {
                    points.clear();
                    points.addLast(new double[]{pos.x, pos.y, pos.z, now});
                } else if (d2 >= MIN_STEP_SQ) {
                    points.addLast(new double[]{pos.x, pos.y, pos.z, now});
                }
            }
            while (points.size() > MAX_POINTS) points.removeFirst();
            Iterator<double[]> it = points.iterator();
            while (it.hasNext()) {
                if (now - (long) it.next()[3] > lifeMs) it.remove();
                else break;
            }
        }

        void build(long now, long lifeMs) {
            int n = points.size() + 1;
            if (xs.length < n) {
                int cap = Math.max(n, xs.length * 2);
                xs = new double[cap];
                ys = new double[cap];
                zs = new double[cap];
                fades = new float[cap];
                colors = new int[cap];
            }
            int i = 0;
            for (double[] p : points) {
                xs[i] = p[0];
                ys[i] = p[1];
                zs[i] = p[2];
                float life = 1f - (now - (long) p[3]) / (float) lifeMs;
                life = Math.max(0f, Math.min(1f, life));
                fades[i] = life * life * (3f - 2f * life);
                i++;
            }
            xs[i] = headX;
            ys[i] = headY;
            zs[i] = headZ;
            fades[i] = 1f;
            count = i + 1;
            for (int k = 0; k < count; k++) {
                colors[k] = colorAt(count - 1 - k, now);
            }
        }
    }
}
