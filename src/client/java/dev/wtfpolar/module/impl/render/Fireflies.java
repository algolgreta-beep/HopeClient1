package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(
        name = "Fireflies",
        desc = "Светлячки, феи и угольки, которые парят вокруг тебя",
        category = Category.RENDER
)
public final class Fireflies extends Module {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0D;
    private static final int TRAIL_POINTS = 7;
    private static final float TRAIL_STEP = 0.035F;

    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");

    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/world/fireflies_glow"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer GLOW_LAYER = RenderLayer.of("fireflies_glow",
            RenderSetup.builder(GLOW_PIPELINE)
                    .texture("Sampler0", GLOW_TEXTURE)
                    .translucent()
                    .expectedBufferSize(4096)
                    .build());

    public final ModeSetting style = new ModeSetting(this, "Стиль", "Светлячки", "Феи", "Угольки");
    public final SliderSetting count = new SliderSetting(this, "Количество", 70.0F, 10.0F, 250.0F, 1.0F);
    public final SliderSetting radius = new SliderSetting(this, "Радиус", 11.0F, 4.0F, 28.0F, 0.5F);
    public final SliderSetting size = new SliderSetting(this, "Размер", 1.0F, 0.3F, 2.5F, 0.05F);
    public final SliderSetting speed = new SliderSetting(this, "Скорость", 1.0F, 0.2F, 3.0F, 0.05F);
    public final SliderSetting brightness = new SliderSetting(this, "Яркость", 1.0F, 0.2F, 2.0F, 0.05F);
    public final BooleanSetting trails = new BooleanSetting(this, "Хвосты", true);
    public final BooleanSetting nightOnly = new BooleanSetting(this, "Только ночью", false);
    public final ModeSetting colorMode = new ModeSetting(this, "Цвет", "Стиль", "Клиент", "Свой");
    public final ColorSetting customColor = new ColorSetting(this, "Свой цвет", 0xFFB8FF5A)
            .setVisible(() -> colorMode.is("Свой"));

    private final List<Fly> flies = new ArrayList<>();
    private final BufferAllocator allocator = new BufferAllocator(1 << 18);
    private long lastFrameAt;
    private float nightFade = 1.0F;
    private String lastStyle = "";

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null) return;

        long now = System.nanoTime();
        float dt = lastFrameAt == 0L ? 1.0F / 60.0F : (float) ((now - lastFrameAt) / NANOS_PER_SECOND);
        lastFrameAt = now;
        dt = MathHelper.clamp(dt, 0.0F, 0.1F);

        if (!style.getValue().equals(lastStyle)) {
            lastStyle = style.getValue();
            flies.clear();
        }

        float targetNight = nightOnly.getValue() ? nightFactor() : 1.0F;
        nightFade += (targetNight - nightFade) * Math.min(1.0F, dt * 1.5F);

        Vec3d center = mc.player.getLerpedPos(event.getTickDelta());
        float range = radius.getValue();
        int wanted = Math.round(count.getValue());

        boolean initialFill = flies.isEmpty();
        while (flies.size() < wanted) {
            Fly fly = spawn(center, range, initialFill);
            if (fly == null) break;
            flies.add(fly);
        }
        while (flies.size() > wanted) flies.remove(flies.size() - 1);

        if (nightFade < 0.01F) return;

        Vec3d camera = mc.getEntityRenderDispatcher().camera.getCameraPos();
        var rotation = mc.gameRenderer.getCamera().getRotation();
        MatrixStack matrix = event.getMatrixStack();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        VertexConsumer buffer = immediate.getBuffer(GLOW_LAYER);

        float sizeScale = size.getValue();
        float glow = brightness.getValue() * nightFade;
        double removeSq = (range * 1.6) * (range * 1.6);

        for (int i = 0; i < flies.size(); i++) {
            Fly fly = flies.get(i);
            update(fly, dt);

            double dx = fly.x - center.x;
            double dz = fly.z - center.z;
            if (fly.age >= fly.life || dx * dx + dz * dz > removeSq || Math.abs(fly.y - center.y) > range + 6) {
                Fly fresh = spawn(center, range, false);
                if (fresh != null) flies.set(i, fresh);
                continue;
            }

            float fadeIn = MathHelper.clamp(fly.age / 1.2F, 0.0F, 1.0F);
            float fadeOut = MathHelper.clamp((fly.life - fly.age) / 1.6F, 0.0F, 1.0F);
            float pulse = pulse(fly);
            float alpha = fadeIn * fadeOut * pulse * glow;
            if (alpha <= 0.01F) continue;

            int rgb = colorOf(fly);
            float s = fly.size * sizeScale;

            if (trails.getValue()) {
                for (int t = 1; t < fly.trailCount; t++) {
                    int idx = (fly.trailHead - t + TRAIL_POINTS) % TRAIL_POINTS;
                    float k = 1.0F - t / (float) TRAIL_POINTS;
                    quad(matrix, buffer, camera, rotation,
                            fly.trail[idx * 3], fly.trail[idx * 3 + 1], fly.trail[idx * 3 + 2],
                            s * (0.35F + 0.45F * k), rgb, alpha * k * 0.32F);
                }
            }

            quad(matrix, buffer, camera, rotation, fly.x, fly.y, fly.z, s * 3.2F, rgb, alpha * 0.22F);
            quad(matrix, buffer, camera, rotation, fly.x, fly.y, fly.z, s, rgb, alpha * 0.85F);
            quad(matrix, buffer, camera, rotation, fly.x, fly.y, fly.z, s * 0.38F, 0xFFFFFF, alpha * 0.9F);
        }

        immediate.draw();
    }

    private void update(Fly fly, float dt) {
        fly.age += dt;
        float spd = speed.getValue();
        float a = fly.age * spd;

        switch (lastStyle) {
            case "Угольки" -> {
                fly.vx = (float) (Math.sin(a * 1.7 + fly.p1) * 0.35 + Math.sin(a * 3.9 + fly.p2) * 0.12);
                fly.vz = (float) (Math.cos(a * 1.5 + fly.p3) * 0.35 + Math.cos(a * 4.3 + fly.p4) * 0.12);
                fly.vy = fly.rise;
            }
            case "Феи" -> {
                float orbit = a * fly.orbitSpeed + fly.p1;
                fly.vx = (float) (-Math.sin(orbit) * fly.orbitRadius * fly.orbitSpeed + Math.sin(a * 2.3 + fly.p2) * 0.25);
                fly.vz = (float) (Math.cos(orbit) * fly.orbitRadius * fly.orbitSpeed + Math.cos(a * 2.1 + fly.p3) * 0.25);
                fly.vy = (float) (Math.sin(a * 1.4 + fly.p4) * 0.45);
            }
            default -> {
                fly.vx = (float) ((Math.sin(a * 0.73 + fly.p1) + Math.sin(a * 1.91 + fly.p2) * 0.45) * 0.55);
                fly.vz = (float) ((Math.cos(a * 0.67 + fly.p3) + Math.cos(a * 2.07 + fly.p4) * 0.45) * 0.55);
                fly.vy = (float) ((Math.sin(a * 0.91 + fly.p3) * 0.6 + Math.sin(a * 2.6 + fly.p1) * 0.25) * 0.35);
            }
        }

        fly.x += fly.vx * spd * dt;
        fly.y += fly.vy * spd * dt;
        fly.z += fly.vz * spd * dt;

        fly.trailTimer += dt;
        if (fly.trailTimer >= TRAIL_STEP) {
            fly.trailTimer = 0.0F;
            fly.trailHead = (fly.trailHead + 1) % TRAIL_POINTS;
            fly.trail[fly.trailHead * 3] = fly.x;
            fly.trail[fly.trailHead * 3 + 1] = fly.y;
            fly.trail[fly.trailHead * 3 + 2] = fly.z;
            fly.trailCount = Math.min(TRAIL_POINTS, fly.trailCount + 1);
        }
    }

    private float pulse(Fly fly) {
        float t = fly.age * fly.pulseSpeed + fly.p2;
        return switch (lastStyle) {
            case "Угольки" -> 0.55F + 0.45F * (float) Math.abs(Math.sin(t * 2.7) * Math.sin(t * 1.3 + 1.0));
            case "Феи" -> 0.70F + 0.30F * (float) Math.sin(t * 2.0);
            default -> {
                float wave = 0.5F + 0.5F * (float) Math.sin(t);
                yield 0.12F + 0.88F * wave * wave * wave;
            }
        };
    }

    private int colorOf(Fly fly) {
        if (colorMode.is("Клиент")) return ColorUtil.getClientColor1((int) (fly.hue * 360.0F)) & 0xFFFFFF;
        if (colorMode.is("Свой")) return customColor.getValue() & 0xFFFFFF;
        return switch (lastStyle) {
            case "Угольки" -> {
                float heat = MathHelper.clamp(1.0F - fly.age / fly.life, 0.0F, 1.0F);
                yield lerpRgb(0xFF3A12, 0xFFC45A, heat * fly.hue);
            }
            case "Феи" -> Color.HSBtoRGB((fly.hue + fly.age * 0.05F) % 1.0F, 0.45F, 1.0F) & 0xFFFFFF;
            default -> lerpRgb(0xB8FF5A, 0xFFE27A, fly.hue);
        };
    }

    private Fly spawn(Vec3d center, float range, boolean anywhere) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        boolean embers = style.is("Угольки");
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = rnd.nextDouble(Math.PI * 2.0);
            double dist = Math.sqrt(rnd.nextDouble()) * range;
            double x = center.x + Math.cos(angle) * dist;
            double z = center.z + Math.sin(angle) * dist;
            double y = embers
                    ? center.y - 1.0 + rnd.nextDouble(anywhere ? range * 0.6 : 1.5)
                    : center.y + rnd.nextDouble(-0.5, 4.5);
            BlockPos pos = BlockPos.ofFloored(x, y, z);
            if (mc.world.getBlockState(pos).isOpaqueFullCube()) continue;

            Fly fly = new Fly();
            fly.x = x;
            fly.y = y;
            fly.z = z;
            fly.size = embers ? rnd.nextFloat(0.035F, 0.07F) : rnd.nextFloat(0.05F, 0.10F);
            fly.life = embers ? rnd.nextFloat(3.5F, 7.0F) : rnd.nextFloat(7.0F, 15.0F);
            fly.age = anywhere ? rnd.nextFloat(0.0F, fly.life * 0.6F) : 0.0F;
            fly.p1 = rnd.nextFloat(0.0F, 6.28F);
            fly.p2 = rnd.nextFloat(0.0F, 6.28F);
            fly.p3 = rnd.nextFloat(0.0F, 6.28F);
            fly.p4 = rnd.nextFloat(0.0F, 6.28F);
            fly.pulseSpeed = rnd.nextFloat(1.2F, 2.6F);
            fly.hue = rnd.nextFloat();
            fly.rise = rnd.nextFloat(0.55F, 1.25F);
            fly.orbitRadius = rnd.nextFloat(0.6F, 1.6F);
            fly.orbitSpeed = rnd.nextFloat(0.7F, 1.5F) * (rnd.nextBoolean() ? 1.0F : -1.0F);
            for (int i = 0; i < TRAIL_POINTS; i++) {
                fly.trail[i * 3] = x;
                fly.trail[i * 3 + 1] = y;
                fly.trail[i * 3 + 2] = z;
            }
            fly.trailCount = 1;
            return fly;
        }
        return null;
    }

    private void quad(MatrixStack matrix, VertexConsumer buffer, Vec3d camera, org.joml.Quaternionf rotation,
                      double x, double y, double z, float half, int rgb, float alpha) {
        int a = MathHelper.clamp((int) (alpha * 255.0F), 0, 255);
        if (a == 0) return;
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        matrix.push();
        matrix.translate(x - camera.x, y - camera.y, z - camera.z);
        matrix.multiply(rotation);
        Matrix4f pose = matrix.peek().getPositionMatrix();
        buffer.vertex(pose, -half, -half, 0.0F).texture(0.0F, 1.0F).color(r, g, b, a);
        buffer.vertex(pose, half, -half, 0.0F).texture(1.0F, 1.0F).color(r, g, b, a);
        buffer.vertex(pose, half, half, 0.0F).texture(1.0F, 0.0F).color(r, g, b, a);
        buffer.vertex(pose, -half, half, 0.0F).texture(0.0F, 0.0F).color(r, g, b, a);
        matrix.pop();
    }

    private float nightFactor() {
        long time = mc.world.getTimeOfDay() % 24000L;
        if (time >= 13000L && time <= 23000L) return 1.0F;
        if (time > 12000L && time < 13000L) return (time - 12000L) / 1000.0F;
        if (time > 23000L) return 1.0F - (time - 23000L) / 1000.0F;
        return 0.0F;
    }

    private static int lerpRgb(int from, int to, float t) {
        t = MathHelper.clamp(t, 0.0F, 1.0F);
        int r = (int) MathHelper.lerp(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = (int) MathHelper.lerp(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = (int) MathHelper.lerp(t, from & 0xFF, to & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        flies.clear();
        lastFrameAt = 0L;
    }

    @Override
    protected void onEnable() {
        flies.clear();
        lastFrameAt = 0L;
        nightFade = nightOnly.getValue() && mc.world != null ? nightFactor() : 1.0F;
    }

    @Override
    protected void onDisable() {
        flies.clear();
        allocator.clear();
    }

    private static final class Fly {
        private double x;
        private double y;
        private double z;
        private float vx;
        private float vy;
        private float vz;
        private float size;
        private float life;
        private float age;
        private float p1;
        private float p2;
        private float p3;
        private float p4;
        private float pulseSpeed;
        private float hue;
        private float rise;
        private float orbitRadius;
        private float orbitSpeed;
        private final double[] trail = new double[TRAIL_POINTS * 3];
        private int trailHead;
        private int trailCount;
        private float trailTimer;
    }
}
