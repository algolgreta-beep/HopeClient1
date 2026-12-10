package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.CloneTrailEffects;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(name = "CloneTrails", desc = "Стеклянные клоны, светящиеся силуэты и осколки скина", category = Category.RENDER)
public final class CloneTrails extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Режим", "Стекло + свет", "Свет", "Кусочки");
    public final SliderSetting cloneDistance = new SliderSetting(this, "Клон каждые, блоков", 1.8f, 0.5f, 6, 0.1f)
            .setVisible(() -> !mode.is("Свет"));
    public final SliderSetting breakDelay = new SliderSetting(this, "Бьётся через, с", 0.26f, 0.1f, 1, 0.02f)
            .setVisible(() -> mode.is("Стекло + свет"));
    public final SliderSetting silhouetteDistance = new SliderSetting(this, "Силуэт каждые, блоков", 0.5f, 0.2f, 2, 0.05f)
            .setVisible(() -> !mode.is("Кусочки"));
    public final SliderSetting silhouetteFade = new SliderSetting(this, "Силуэт гаснет за, с", 0.6f, 0.2f, 2, 0.05f)
            .setVisible(() -> !mode.is("Кусочки"));
    public final SliderSetting bloomStrength = new SliderSetting(this, "Сила свечения", 1, 0.2f, 2, 0.05f)
            .setVisible(() -> !mode.is("Кусочки"));
    public final SliderSetting subdivision = new SliderSetting(this, "Мелкость осколков", 2, 1, 4, 1)
            .setVisible(() -> !mode.is("Свет"));
    public final ModeSetting sourceRegion = new ModeSetting(this, "Откуда", "Спина", "Спина и голова", "Вся спина")
            .setVisible(() -> mode.is("Кусочки"));
    public final SliderSetting density = new SliderSetting(this, "Плотность", 16, 2, 40, 1)
            .setVisible(() -> mode.is("Кусочки"));
    public final SliderSetting idleEmission = new SliderSetting(this, "Сыпаться стоя", 4, 0, 30, 1)
            .setVisible(() -> mode.is("Кусочки"));
    public final SliderSetting pieceSize = new SliderSetting(this, "Размер кусочков", 1, 1, 3, 1)
            .setVisible(() -> mode.is("Кусочки"));
    public final SliderSetting fallSpeed = new SliderSetting(this, "Падение", 0.45f, 0.15f, 1.5f, 0.05f)
            .setVisible(() -> mode.is("Кусочки"));
    public final SliderSetting sandLifetime = new SliderSetting(this, "Время песка", 1, 0.3f, 3, 0.1f)
            .setVisible(() -> mode.is("Кусочки"));
    public final SliderSetting spread = new SliderSetting(this, "Разлёт", 1, 0, 2, 0.1f)
            .setVisible(() -> mode.is("Кусочки"));
    public final BooleanSetting themeSand = new BooleanSetting(this, "Песок цветом темы", false)
            .setVisible(() -> mode.is("Кусочки"));
    public final BooleanSetting firstPerson = new BooleanSetting(this, "От первого лица", true);

    private static final int MAX_CLONES = 8;
    private static final EntityModelLayer SLIM_PLAYER_LAYER = new EntityModelLayer(Identifier.ofVanilla("player_slim"), "main");
    private static final int MAX_SILHOUETTES = 48;
    private static final float SHARD_LIFE = 0.62f;
    private static final RenderPipeline GLASS_PIPELINE = pipeline("clone_trails_glass", BlendFunction.TRANSLUCENT);
    private static final RenderPipeline LIGHT_PIPELINE = pipeline("clone_trails_light", BlendFunction.ADDITIVE);
    private static final RenderPipeline DEPTH_PIPELINE = pipeline("clone_trails_depth", BlendFunction.TRANSLUCENT);
    private static final RenderPipeline SKIN_PIPELINE = pipeline("clone_trails_skin", BlendFunction.TRANSLUCENT);
    private final CloneTrailEffects effects = new CloneTrailEffects();
    private final List<Echo> clones = new ArrayList<>();
    private final List<Echo> silhouettes = new ArrayList<>();
    private final List<Echo> pieces = new ArrayList<>();
    private final Map<Identifier, RenderLayer> glassLayers = new HashMap<>();
    private final Map<Identifier, RenderLayer> lightLayers = new HashMap<>();
    private final Map<Identifier, RenderLayer> skinLayers = new HashMap<>();
    private final Map<Identifier, RenderLayer> depthLayers = new HashMap<>();
    private PlayerEntityModel wideModel;
    private PlayerEntityModel slimModel;
    private Object modelResources;
    private final Quaternionf shardRotation = new Quaternionf();
    private BufferAllocator allocator;
    private Vec3d lastPosition;
    private Vec3d lastClonePosition;
    private Vec3d lastSilhouettePosition;
    private String previousMode;
    private long lastFrame;
    private double pieceBudget;

    private static RenderPipeline pipeline(String name, BlendFunction blend) {
        var builder = RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", name))
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false)
                .withCull(false).withBlend(blend);
        if (name.equals("clone_trails_glass")) {
            builder.withVertexShader(Identifier.of("client", "core/clone_trails_glass"))
                    .withFragmentShader(Identifier.of("client", "core/clone_trails_glass")).withSampler("Scene");
        }
        if (name.equals("clone_trails_light")) {
            builder.withVertexShader(Identifier.of("client", "core/clone_trails_glass"))
                    .withFragmentShader(Identifier.of("client", "core/clone_trails_glow"));
        }
        if (name.equals("clone_trails_depth")) {
            builder.withFragmentShader(Identifier.of("client", "core/clone_trails_depth"))
                    .withColorWrite(false).withDepthWrite(true).withoutBlend();
        }
        return RenderPipelines.register(builder.build());
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.world == null || mc.player == null) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue()) {
            clear();
            return;
        }
        Vec3d position = mc.player.getLerpedPos(event.getTickDelta());
        if (lastPosition == null || lastPosition.squaredDistanceTo(position) > 64
                || !mode.getValue().equals(previousMode)) {
            clear();
            lastPosition = lastClonePosition = lastSilhouettePosition = position;
            previousMode = mode.getValue();
            return;
        }
        boolean moving = position.squaredDistanceTo(lastPosition) > 0.00001;
        lastPosition = position;
        long frame = System.nanoTime();
        double dt = lastFrame == 0 ? 0 : Math.min(0.1, (frame - lastFrame) * 1.0e-9);
        lastFrame = frame;
        double now = System.nanoTime() * 1.0e-9;
        clones.removeIf(echo -> now - echo.born > echo.lifetime);
        silhouettes.removeIf(echo -> now - echo.born > echo.lifetime);
        pieces.removeIf(echo -> now - echo.born > echo.lifetime);
        if (mode.is("Кусочки")) pieceBudget += dt * (moving ? density.getValue() : idleEmission.getValue());
        int emit = Math.min(8, (int) pieceBudget);
        pieceBudget -= emit;
        boolean clone = mode.is("Стекло + свет") && clones.size() < MAX_CLONES
                && lastClonePosition.distanceTo(position) >= cloneDistance.getValue();
        boolean silhouette = !mode.is("Кусочки") && silhouettes.size() < MAX_SILHOUETTES
                && lastSilhouettePosition.distanceTo(position) >= silhouetteDistance.getValue();
        if ((clone || silhouette || emit > 0) && !mc.player.isInvisible() && !mc.player.isSpectator()) {
            Mesh mesh = capture(event.getTickDelta());
            if (clone) {
                double delay = mode.is("Кусочки") ? 0 : breakDelay.getValue();
                clones.add(new Echo(mesh, position, now, delay, delay + SHARD_LIFE + 0.15,
                        fragment(mesh, subdivision.getValue().intValue())));
                lastClonePosition = position;
            }
            if (silhouette) {
                silhouettes.add(new Echo(mesh, position, now, Double.POSITIVE_INFINITY,
                        silhouetteFade.getValue(), List.of()));
                lastSilhouettePosition = position;
            }
            for (int i = 0; i < emit && pieces.size() < 512; i++) emitPiece(mesh, position, now);
        }
        if (clones.isEmpty() && silhouettes.isEmpty() && pieces.isEmpty()) return;
        if (!mode.is("Кусочки") && !effects.prepare()) return;
        if (allocator == null) allocator = new BufferAllocator(1 << 18);
        VertexConsumerProvider.Immediate buffers = VertexConsumerProvider.immediate(allocator);
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = event.getMatrixStack();
        int tint = ColorUtil.getClientColor1(1);
        for (Echo echo : clones) {
            float age = (float) (now - echo.born);
            float fade = nearFade(echo.position, camera);
            if (age < echo.shatterAt) {
                drawMesh(echo, matrices, buffers, camera, tint, Math.min(1, age / 0.09f) * fade, Pass.DEPTH, 1);
            } else {
                drawShards(echo, age - (float) echo.shatterAt, matrices, buffers, camera, tint, fade, Pass.DEPTH);
            }
        }
        buffers.draw();
        for (Echo echo : clones) {
            float age = (float) (now - echo.born);
            float fade = nearFade(echo.position, camera);
            if (age < echo.shatterAt) {
                float alpha = Math.min(1, age / 0.09f) * fade;
                drawMesh(echo, matrices, buffers, camera, tint, alpha, Pass.GLASS, 1);
            } else {
                drawShards(echo, age - (float) echo.shatterAt, matrices, buffers, camera, tint, fade, Pass.GLASS);
            }
        }
        for (Echo echo : pieces) {
            drawShards(echo, (float) (now - echo.born), matrices, buffers, camera,
                    themeSand.getValue() ? tint : 0xFFFFFF, nearFade(echo.position, camera), Pass.SKIN);
        }
        buffers.draw();
        if (!mode.is("Кусочки")) {
            for (Echo echo : silhouettes) {
                float age = (float) (now - echo.born);
                float alpha = (float) Math.pow(Math.max(0, 1 - age / echo.lifetime), 1.3) * 0.6f;
                alpha *= nearFade(echo.position, camera);
                drawMesh(echo, matrices, buffers, camera, 0xFFFFFF, alpha, Pass.GLOW, 1);
            }
            effects.drawMask(buffers::draw);
            effects.composite(tint, bloomStrength.getValue());
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private Mesh capture(float tickDelta) {
        var resources = mc.getLoadedEntityModels();
        if (modelResources != resources) {
            modelResources = resources;
            wideModel = new PlayerEntityModel(resources.getModelPart(EntityModelLayers.PLAYER), false);
            slimModel = new PlayerEntityModel(resources.getModelPart(SLIM_PLAYER_LAYER), true);
        }
        PlayerEntityRenderer renderer = (PlayerEntityRenderer) mc.getEntityRenderDispatcher().getRenderer(mc.player);
        PlayerEntityRenderState state = renderer.createRenderState();
        renderer.updateRenderState(mc.player, state, tickDelta);
        PlayerEntityModel model = state.skinTextures.model() == PlayerSkinType.SLIM ? slimModel : wideModel;
        model.setAngles(state);
        MatrixStack pose = new MatrixStack();
        pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - state.bodyYaw));
        pose.scale(-0.9375f, -0.9375f, 0.9375f);
        pose.translate(0, -1.501f, 0);
        Recorder recorder = new Recorder();
        model.render(pose, recorder, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
        float[] vertices = Arrays.copyOf(recorder.vertices, recorder.count * 5);
        for (int i = 0; i + 4 < vertices.length; i += 5) {
            vertices[i] *= 0.985f;
            vertices[i + 1] = 0.9f + (vertices[i + 1] - 0.9f) * 0.985f;
            vertices[i + 2] *= 0.985f;
        }
        double bodyYaw = Math.toRadians(state.bodyYaw);
        return new Mesh(vertices, state.skinTextures.body().texturePath(),
                new Vec3d(Math.sin(bodyYaw), 0, -Math.cos(bodyYaw)));
    }

    private enum Pass { GLASS, GLOW, SKIN, DEPTH }

    private RenderLayer layer(Identifier skin, Pass pass) {
        Map<Identifier, RenderLayer> cache = switch (pass) {
            case GLASS -> glassLayers;
            case GLOW -> lightLayers;
            case SKIN -> skinLayers;
            case DEPTH -> depthLayers;
        };
        return cache.computeIfAbsent(skin, texture -> {
            RenderPipeline pipeline = switch (pass) {
                case GLASS -> GLASS_PIPELINE;
                case GLOW -> LIGHT_PIPELINE;
                case SKIN -> SKIN_PIPELINE;
                case DEPTH -> DEPTH_PIPELINE;
            };
            var setup = RenderSetup.builder(pipeline).texture("Sampler0", texture).expectedBufferSize(1 << 16);
            if (pass != Pass.DEPTH) setup.translucent();
            if (pass == Pass.GLOW) setup.outputTarget(effects.bloomOutput);
            if (pass == Pass.GLASS) setup.texture("Scene", CloneTrailEffects.SCENE_TEXTURE);
            return RenderLayer.of("clone_trails_" + pass.name().toLowerCase(java.util.Locale.ROOT), setup.build());
        });
    }

    private void drawMesh(Echo echo, MatrixStack matrices, VertexConsumerProvider buffers, Vec3d camera,
                          int tint, float alpha, Pass pass, float scale) {
        if (alpha < 0.004f) return;
        matrices.push();
        try {
            matrices.translate(echo.position.x - camera.x, echo.position.y - camera.y, echo.position.z - camera.z);
            VertexConsumer consumer = buffers.getBuffer(layer(echo.mesh.skin, pass));
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            int color = color(tint, alpha);
            float[] data = echo.mesh.vertices;
            for (int i = 0; i + 4 < data.length; i += 5) {
                consumer.vertex(matrix, data[i] * scale, 0.9f + (data[i + 1] - 0.9f) * scale, data[i + 2] * scale)
                        .texture(data[i + 3], data[i + 4]).color(color);
            }
        } finally {
            matrices.pop();
        }
    }

    private void drawShards(Echo echo, float age, MatrixStack matrices, VertexConsumerProvider buffers,
                            Vec3d camera, int tint, float fade, Pass pass) {
        boolean sand = pass == Pass.SKIN;
        VertexConsumer consumer = buffers.getBuffer(layer(echo.mesh.skin, pass));
        float lifetime = sand ? (float) echo.lifetime : SHARD_LIFE;
        for (Shard shard : echo.shards) {
            float t = age - shard.delay;
            if (t > lifetime) continue;
            t = Math.max(0, t);
            float alpha = fade * (1 - MathHelper.clamp((t / lifetime - 0.4f) / 0.6f, 0, 1));
            float shrink = 1 - 0.4f * MathHelper.clamp(t / lifetime, 0, 1);
            matrices.push();
            try {
                double gravity = sand ? fallSpeed.getValue() : 2.6;
                Vec3d pos = echo.position.add(shard.center).add(shard.velocity.multiply(t)).add(0, -gravity * t * t, 0);
                matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
                matrices.multiply(shardRotation.rotationAxis(t * shard.spin, (float) shard.axis.x,
                        (float) shard.axis.y, (float) shard.axis.z));
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                int color = color(tint, alpha);
                for (int i = 0; i < 4; i++) {
                    int offset = i * 5;
                    consumer.vertex(matrix, shard.vertices[offset] * shrink, shard.vertices[offset + 1] * shrink,
                                    shard.vertices[offset + 2] * shrink)
                            .texture(shard.vertices[offset + 3], shard.vertices[offset + 4]).color(color);
                }
            } finally {
                matrices.pop();
            }
        }
    }

    private void emitPiece(Mesh mesh, Vec3d position, double now) {
        var random = ThreadLocalRandom.current();
        int faces = mesh.vertices.length / 20;
        if (faces == 0) return;
        double yaw = Math.toRadians(mc.player.getBodyYaw());
        for (int attempt = 0; attempt < 24; attempt++) {
            int face = random.nextInt(faces) * 20;
            float[] data = mesh.vertices;
            double x = (data[face] + data[face + 10]) * 0.5;
            double y = (data[face + 1] + data[face + 11]) * 0.5;
            double z = (data[face + 2] + data[face + 12]) * 0.5;
            if (x * Math.sin(yaw) - z * Math.cos(yaw) < 0.02) continue;
            if (sourceRegion.is("Спина") && (y < 0.65 || y > 1.45)) continue;
            if (sourceRegion.is("Спина и голова") && y < 0.65) continue;
            int divisions = Math.max(2, subdivision.getValue().intValue() * 2);
            float u0 = random.nextInt(divisions) / (float) divisions;
            float v0 = random.nextInt(divisions) / (float) divisions;
            float width = 1f / divisions;
            float[] quad = new float[20];
            sampleFace(data, face, u0, v0, quad, 0);
            sampleFace(data, face, u0 + width, v0, quad, 5);
            sampleFace(data, face, u0 + width, v0 + width, quad, 10);
            sampleFace(data, face, u0, v0 + width, quad, 15);
            Vec3d center = new Vec3d((quad[0] + quad[10]) * 0.5, (quad[1] + quad[11]) * 0.5,
                    (quad[2] + quad[12]) * 0.5);
            for (int vertex = 0; vertex < 20; vertex += 5) {
                quad[vertex] = (quad[vertex] - (float) center.x) * pieceSize.getValue();
                quad[vertex + 1] = (quad[vertex + 1] - (float) center.y) * pieceSize.getValue();
                quad[vertex + 2] = (quad[vertex + 2] - (float) center.z) * pieceSize.getValue();
            }
            double scatter = spread.getValue();
            Vec3d velocity = new Vec3d(Math.sin(yaw) * 0.12 + random.nextDouble(-0.2, 0.2) * scatter,
                    -0.08, -Math.cos(yaw) * 0.12 + random.nextDouble(-0.2, 0.2) * scatter);
            Shard shard = new Shard(quad, center, velocity, random.nextFloat(-4, 4), 0, randomAxis(random));
            pieces.add(new Echo(mesh, position, now, 0, sandLifetime.getValue(), List.of(shard)));
            return;
        }
    }

    private static List<Shard> fragment(Mesh mesh, int subdivision) {
        List<Shard> shards = new ArrayList<>();
        var random = ThreadLocalRandom.current();
        for (int face = 0; face + 19 < mesh.vertices.length; face += 20) {
            for (int row = 0; row < subdivision; row++) {
                for (int column = 0; column < subdivision; column++) {
                    float u0 = column / (float) subdivision, u1 = (column + 1f) / subdivision;
                    float v0 = row / (float) subdivision, v1 = (row + 1f) / subdivision;
                    float[] quad = new float[20];
                    sampleFace(mesh.vertices, face, u0, v0, quad, 0);
                    sampleFace(mesh.vertices, face, u1, v0, quad, 5);
                    sampleFace(mesh.vertices, face, u1, v1, quad, 10);
                    sampleFace(mesh.vertices, face, u0, v1, quad, 15);
                    Vec3d center = new Vec3d((quad[0] + quad[10]) * 0.5, (quad[1] + quad[11]) * 0.5,
                            (quad[2] + quad[12]) * 0.5);
                    for (int i = 0; i < 20; i += 5) {
                        quad[i] -= (float) center.x;
                        quad[i + 1] -= (float) center.y;
                        quad[i + 2] -= (float) center.z;
                    }
                    Vec3d radial = new Vec3d(center.x, 0, center.z).normalize();
                    if (radial.lengthSquared() < 0.00001) radial = mesh.backwards;
                    Vec3d velocity = radial.multiply(random.nextDouble(0.7, 1.5))
                            .add(mesh.backwards.multiply(random.nextDouble(0.4, 0.8)))
                            .add(0, random.nextDouble(0.35, 1.15), 0);
                    shards.add(new Shard(quad, center, velocity, random.nextFloat(7, 15),
                            (float) (0.1 * (1 - MathHelper.clamp(center.y / 1.9, 0, 1))) + random.nextFloat(0, 0.05f), randomAxis(random)));
                }
            }
        }
        return shards;
    }

    private static Vec3d randomAxis(ThreadLocalRandom random) {
        double y = random.nextDouble(-1, 1);
        double angle = random.nextDouble(0, Math.PI * 2);
        double radius = Math.sqrt(1 - y * y);
        return new Vec3d(radius * Math.cos(angle), y, radius * Math.sin(angle));
    }

    private static void sampleFace(float[] source, int face, float u, float v, float[] target, int offset) {
        for (int component = 0; component < 5; component++) {
            float bottom = MathHelper.lerp(u, source[face + component], source[face + 5 + component]);
            float top = MathHelper.lerp(u, source[face + 15 + component], source[face + 10 + component]);
            target[offset + component] = MathHelper.lerp(v, bottom, top);
        }
    }

    private static float nearFade(Vec3d position, Vec3d camera) {
        float t = (float) MathHelper.clamp((position.add(0, 0.9, 0).distanceTo(camera) - 0.8) / 1.0, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static int color(int rgb, float alpha) {
        return (MathHelper.clamp(Math.round(alpha * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private void clear() {
        clones.clear();
        silhouettes.clear();
        pieces.clear();
        lastFrame = 0;
        pieceBudget = 0;
        glassLayers.clear();
        lightLayers.clear();
        skinLayers.clear();
        depthLayers.clear();
        effects.close();
        lastPosition = lastClonePosition = lastSilhouettePosition = null;
        previousMode = null;
        if (allocator != null) {
            allocator.close();
            allocator = null;
        }
    }

    @Override
    public void onDisable() {
        clear();
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clear();
    }

    private record Mesh(float[] vertices, Identifier skin, Vec3d backwards) { }
    private record Shard(float[] vertices, Vec3d center, Vec3d velocity, float spin, float delay, Vec3d axis) { }
    private record Echo(Mesh mesh, Vec3d position, double born, double shatterAt, double lifetime, List<Shard> shards) { }

    private static final class Recorder implements VertexConsumer {
        private float[] vertices = new float[4096];
        private int count;

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            if ((count + 1) * 5 > vertices.length) vertices = Arrays.copyOf(vertices, vertices.length * 2);
            int offset = count++ * 5;
            vertices[offset] = x;
            vertices[offset + 1] = y;
            vertices[offset + 2] = z;
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            int offset = (count - 1) * 5;
            vertices[offset + 3] = u;
            vertices[offset + 4] = v;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer color(int argb) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public VertexConsumer lineWidth(float width) { return this; }
    }
}
