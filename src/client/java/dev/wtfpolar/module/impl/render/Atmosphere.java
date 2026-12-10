package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.block.BlockState;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.events.orbit.EventPriority;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

@ModuleInfo(
        name = "Atmosphere",
        desc = "Красивый мир: снег, пепел, пыль, дымка, грейд и виньетка",
        category = Category.RENDER
)
public final class Atmosphere extends Module {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0D;
    private static final double MAX_FRAME_SECONDS = 0.1D;
    private static final int MAX_FLAKES = 3200;
    private static final double SPAWN_RADIUS = 26.0D;
    private static final double REMOVE_RADIUS = SPAWN_RADIUS * 1.8D;

    private static final Identifier SNOWFLAKE_TEXTURE = Identifier.of("client", "textures/particles/snowflake.png");
    private static final Identifier CIRCLE_TEXTURE = Identifier.of("client", "textures/particles/circle.png");
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/sparkle.png");

    private static final RenderPipeline FLAKE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/world/atmosphere_flakes"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final Function<Identifier, RenderLayer> FLAKE_LAYER = Util.memoize(texture ->
            RenderLayer.of("atmosphere_flake", RenderSetup.builder(FLAKE_PIPELINE)
                    .texture("Sampler0", texture)
                    .translucent()
                    .expectedBufferSize(1536)
                    .build()));

    private static final Vector3f REUSABLE_NORMAL = new Vector3f(0.0F, 0.0F, 1.0F);

    public final ModeSetting mode = new ModeSetting(this, "Режим",
            "Снег", "Рассвет", "Закат", "Ночь", "Пыль", "Снег", "Пепел");
    public final SliderSetting density = new SliderSetting(this, "Плотность", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting scatterHeight = new SliderSetting(this, "Высота рассеивания", 64.0F, 0.0F, 320.0F, 1.0F);
    public final SliderSetting godRays = new SliderSetting(this, "Божественные лучи", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting softness = new SliderSetting(this, "Мягкость", 1.0F, 0.0F, 3.0F, 0.05F);
    public final ColorSetting dawnColor = new ColorSetting(this, "Цвет зари", 0xFFFFB060);
    public final SliderSetting amount = new SliderSetting(this, "Количество", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting speed = new SliderSetting(this, "Скорость", 1.0F, 0.0F, 5.0F, 0.05F);
    public final SliderSetting haze = new SliderSetting(this, "Дымка", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting grade = new SliderSetting(this, "Грейд", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting vignette = new SliderSetting(this, "Виньетка", 1.0F, 0.0F, 3.0F, 0.05F);
    public final BooleanSetting groundSnow = new BooleanSetting(this, "Снег на блоках", true)
            .setVisible(() -> mode.is("Снег"));
    public final BooleanSetting snowDrifts = new BooleanSetting(this, "Сугробы", true)
            .setVisible(() -> mode.is("Снег") && groundSnow.getValue());
    public final BooleanSetting snowPlayerTracks = new BooleanSetting(this, "Следы других игроков", true)
            .setVisible(() -> mode.is("Снег") && groundSnow.getValue());
    public final BooleanSetting snowSounds = new BooleanSetting(this, "Звуки снега", true)
            .setVisible(() -> mode.is("Снег"));
    public final SliderSetting snowThickness = new SliderSetting(this, "Толщина покрова", 1.0F, 0.05F, 1.0F, 0.05F)
            .setVisible(() -> mode.is("Снег") && groundSnow.getValue());
    public final ColorSetting snowColor = new ColorSetting(this, "Цвет снега", 0xFFF0F7FF)
            .setVisible(() -> mode.is("Снег") && groundSnow.getValue());
    private final dev.wtfpolar.module.impl.render.snow.SnowTerrainRenderer snowTerrain =
            new dev.wtfpolar.module.impl.render.snow.SnowTerrainRenderer();
    private boolean snowRenderFailed;
    private final dev.wtfpolar.module.impl.render.snow.SnowAudioController snowAudio =
            new dev.wtfpolar.module.impl.render.snow.SnowAudioController();

    public boolean replaceSnowStep(net.minecraft.entity.Entity entity, BlockPos position, boolean landing) {
        return entity == mc.player && isEnabled() && mode.is("Снег") && groundSnow.getValue()
                && snowSounds.getValue() && snowAudio.replaceStep(mc, position, landing);
    }

    public void renderTerrain(Matrix4f view, Matrix4f projection) {
        if (snowRenderFailed) return;
        if (!isEnabled() || !mode.is("Снег") || !groundSnow.getValue() || mc.world == null || mc.player == null) {
            snowTerrain.close();
            return;
        }
        float angle = (mc.world.getTimeOfDay() % 24000L) / 24000.0F * (float)(Math.PI * 2);
        float sunY = (float)Math.sin(angle);
        try {
            snowTerrain.render(mc, projection, view, true, snowPlayerTracks.getValue(), snowDrifts.getValue(),
                    snowThickness.getValue(), 1.5F, snowColor.getValue(), 1.0F, 0.0F,
                    (float)Math.cos(angle), Math.abs(sunY) + 0.2F, 0.35F);
        } catch (RuntimeException error) {
            snowRenderFailed = true;
            snowTerrain.close();
            System.err.println("[Atmosphere] Snow terrain renderer failed; toggle the module to retry: " + error);
        }
    }

    private final List<Flake> flakes = new ArrayList<>();

    private final BufferAllocator allocator = new BufferAllocator(1 << 19);

    private double spawnAccumulator;
    private long lastFrameAt;



    private String lastMode = "";
    private long startAt = System.currentTimeMillis();

    @EventHandler
    public void onTick(EventTick event) {
        snowAudio.tick(mc, isEnabled() && mode.is("Снег") && snowSounds.getValue());
        if (mc.player == null || mc.world == null) {
            return;
        }

        String currentMode = mode.getValue();
        if (!currentMode.equals(lastMode)) {
            lastMode = currentMode;
            flakes.clear();

            spawnAccumulator = 0.0D;

        }

        Palette palette = palette();
        float speedScale = speedScale();
        double perTick = 6.0D * amount.getValue() * density.getValue() * palette.count();

        if (perTick <= 0.001D) {
            return;
        }

        spawnAccumulator += perTick;
        int count = (int) spawnAccumulator;
        spawnAccumulator -= count;
        count = Math.min(count, 64);


        ThreadLocalRandom random = ThreadLocalRandom.current();
        double scatter = MathHelper.clamp(scatterHeight.getValue(), 0.0F, 320.0F);
        double top = MathHelper.clamp(scatter * 0.25D, 2.5D, palette.spawnTop());

        for (int i = 0; i < count && flakes.size() < MAX_FLAKES; i++) {
            double x = mc.player.getX() + random.nextDouble(-SPAWN_RADIUS, SPAWN_RADIUS);
            double z = mc.player.getZ() + random.nextDouble(-SPAWN_RADIUS, SPAWN_RADIUS);
            double y = palette.rising()
                    ? mc.player.getY() + random.nextDouble(-1.5D, top * 0.5D)
                    : mc.player.getY() + random.nextDouble(0.4D, top);

            if (y < mc.world.getBottomY() + 1 || y > mc.world.getTopYInclusive() - 1) {
                continue;
            }
            if (!mc.world.getBlockState(BlockPos.ofFloored(x, y, z)).isAir()) {
                continue;
            }

            Flake flake = new Flake();
            flake.x = x;
            flake.y = y;
            flake.z = z;
            flake.vx = random.nextDouble(-0.16D, 0.16D);
            flake.vz = random.nextDouble(-0.16D, 0.16D);
            flake.vy = (palette.rising() ? 1.0D : -1.0D) * palette.fall() * random.nextDouble(0.8D, 1.2D);
            flake.sway = (palette.rising() ? 0.4D : 0.55D) * random.nextDouble(0.6D, 1.4D);
            flake.phase = random.nextDouble(0.0D, Math.PI * 2.0D);
            flake.swaySpeed = random.nextDouble(0.6D, 1.8D);
            flake.size = (float) random.nextDouble(palette.sizeMin(), palette.sizeMax())
                    * (0.8F + softness.getValue() * 0.12F);
            flake.rot = random.nextFloat() * 360.0F;
            flake.spin = random.nextFloat() * 70.0F - 35.0F;
            flake.opacity = palette.opacity() * (float) random.nextDouble(0.65D, 1.0D);
            flake.life = (float) random.nextDouble(8.0D, 12.0D);
            flake.texture = palette.texture();

            float bright = (float) random.nextDouble(0.78D, 1.0D);
            int rgb = palette.flakeRgb();
            int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * bright));
            int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * bright));
            int b = Math.min(255, (int) ((rgb & 0xFF) * bright));
            flake.rgb = ColorUtil.getColor(r, g, b, 255);

            flakes.add(flake);
        }

        if (flakes.size() >= MAX_FLAKES) {
            spawnAccumulator = 0.0D;
        }

        if (speedScale <= 0.0F) {
            spawnAccumulator = 0.0D;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null || flakes.isEmpty()) {
            return;
        }

        long now = System.nanoTime();
        double dt = lastFrameAt == 0L ? 1.0D / 60.0D : (now - lastFrameAt) / NANOS_PER_SECOND;
        lastFrameAt = now;
        dt = Math.min(Math.max(dt, 0.0D), MAX_FRAME_SECONDS);

        float speedScale = speedScale();
        double playerX = mc.player.getX();
        double playerY = mc.player.getY();
        double playerZ = mc.player.getZ();
        double maxY = playerY + MathHelper.clamp(scatterHeight.getValue(), 0.0F, 320.0F) * 0.5D + 12.0D;
        double removeRadiusSq = REMOVE_RADIUS * REMOVE_RADIUS;

        MatrixStack matrix = event.getMatrixStack();
        matrix.push();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

        Iterator<Flake> iterator = flakes.iterator();
        while (iterator.hasNext()) {
            Flake flake = iterator.next();
            flake.age += dt;

            double swayX = Math.sin((flake.age + flake.phase) * flake.swaySpeed) * flake.sway * 0.35D;
            double swayZ = Math.cos((flake.age + flake.phase) * flake.swaySpeed) * flake.sway * 0.25D;
            flake.x += (flake.vx + swayX) * speedScale * dt;
            flake.y += flake.vy * speedScale * dt;
            flake.z += (flake.vz + swayZ) * speedScale * dt;
            flake.rot += flake.spin * dt;

            double dx = flake.x - playerX;
            double dz = flake.z - playerZ;

            if (flake.age >= flake.life
                    || flake.y < playerY - 8.0D
                    || flake.y > maxY
                    || dx * dx + dz * dz > removeRadiusSq) {
                iterator.remove();
                continue;
            }

            float fadeIn = MathHelper.clamp(flake.age / 0.8F, 0.0F, 1.0F);
            float fadeOut = MathHelper.clamp((flake.life - flake.age) / 1.6F, 0.0F, 1.0F);
            float soft = MathHelper.clamp(0.5F + softness.getValue() * 0.16F, 0.0F, 1.0F);
            int alpha = (int) (255.0F * flake.opacity * fadeIn * fadeOut * soft);
            if (alpha <= 0) {
                continue;
            }

            drawFlake(matrix, immediate, flake, alpha);
        }

        immediate.draw();
        matrix.pop();
    }

    private void drawFlake(MatrixStack matrix, VertexConsumerProvider.Immediate immediate, Flake flake, int alpha) {
        matrix.push();
        Vec3d camera = mc.getEntityRenderDispatcher().camera.getCameraPos();
        matrix.translate(flake.x - camera.x, flake.y - camera.y, flake.z - camera.z);
        matrix.multiply(mc.gameRenderer.getCamera().getRotation());
        matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(flake.rot));

        MatrixStack.Entry entry = matrix.peek();
        Matrix4f position = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();

        REUSABLE_NORMAL.set(0.0F, 0.0F, 1.0F);
        normal.transform(REUSABLE_NORMAL);
        REUSABLE_NORMAL.normalize();

        float size = flake.size;
        int r = (flake.rgb >> 16) & 0xFF;
        int g = (flake.rgb >> 8) & 0xFF;
        int b = flake.rgb & 0xFF;

        VertexConsumer buffer = immediate.getBuffer(FLAKE_LAYER.apply(flake.texture));
        buffer.vertex(position, -size, -size, 0.0F).color(r, g, b, alpha)
                .texture(0.0F, 1.0F).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0)
                .normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(position, size, -size, 0.0F).color(r, g, b, alpha)
                .texture(1.0F, 1.0F).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0)
                .normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(position, size, size, 0.0F).color(r, g, b, alpha)
                .texture(1.0F, 0.0F).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0)
                .normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);
        buffer.vertex(position, -size, size, 0.0F).color(r, g, b, alpha)
                .texture(0.0F, 0.0F).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0)
                .normal(REUSABLE_NORMAL.x, REUSABLE_NORMAL.y, REUSABLE_NORMAL.z);

        matrix.pop();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDisplay(EventDisplay event) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) {
            return;
        }

        Palette palette = palette();
        float width = mc.getWindow().getScaledWidth();
        float height = mc.getWindow().getScaledHeight();

        drawHaze(width, height, palette);
        drawGrade(width, height, palette);
        drawGodRays(width, height, palette);
        drawVignette(width, height);
    }

    private void drawHaze(float width, float height, Palette palette) {
        float value = haze.getValue();
        if (value <= 0.01F) {
            return;
        }

        int color = palette.tint();
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;

        int alpha = clamp255(value * 8.0F * palette.hazeMul());
        if (alpha > 0) {
            RenderUtil.Render2D.rect(0.0F, 0.0F, width, height, ColorUtil.getColor(red, green, blue, alpha));
        }

        boolean timeMode = mode.is("Рассвет") || mode.is("Закат") || mode.is("Ночь");
        if (timeMode) {
            int topAlpha = clamp255(value * 20.0F * palette.hazeMul());
            if (topAlpha > 0) {
                RenderUtil.Render2D.gradientRect(0.0F, 0.0F, width, height * 0.7F,
                        new int[]{ColorUtil.getColor(red, green, blue, topAlpha),
                                ColorUtil.getColor(red, green, blue, topAlpha),
                                ColorUtil.getColor(red, green, blue, 0),
                                ColorUtil.getColor(red, green, blue, 0)}, 0.0F);
            }
        }
    }

    private void drawGrade(float width, float height, Palette palette) {
        float value = grade.getValue();
        if (value <= 0.01F) {
            return;
        }

        int darken = clamp255(value * 9.0F);
        if (darken > 0) {
            RenderUtil.Render2D.rect(0.0F, 0.0F, width, height, ColorUtil.getColor(0, 0, 0, darken));
        }

        int tint = clamp255(value * 4.0F);
        int color = palette.tint();
        RenderUtil.Render2D.rect(0.0F, 0.0F, width, height,
                ColorUtil.getColor((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, tint));
    }

    private void drawGodRays(float width, float height, Palette palette) {
        float value = godRays.getValue();
        if (value <= 0.01F) {
            return;
        }

        boolean dawnMood = mode.is("Рассвет") || mode.is("Закат");
        int color = dawnMood ? dawnColor.getValue() : palette.flakeRgb();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        int bands = 9;
        float time = (System.currentTimeMillis() - startAt) / 1000.0F;

        for (int i = 0; i < bands; i++) {
            float center = (i + 0.5F) / bands * width;
            center += (float) Math.sin(time * 0.25F + i * 1.7F) * width * 0.015F;
            float bandWidth = width * (0.012F + 0.022F * (((i * 31) % 5) / 4.0F));
            int top = clamp255(value * 9.0F * (0.45F + 0.55F * (((i * 17) % 7) / 6.0F)));
            if (top <= 0) {
                continue;
            }

            int topColor = ColorUtil.getColor(r, g, b, top);
            int bottomColor = ColorUtil.getColor(r, g, b, 0);
            RenderUtil.Render2D.gradientRect(center - bandWidth * 0.5F, 0.0F, bandWidth, height * 0.72F,
                    new int[]{topColor, topColor, bottomColor, bottomColor}, 0.0F);
        }

        if (dawnMood) {
            int horizon = clamp255((mode.is("Рассвет") ? 30.0F : 24.0F) * (0.6F + haze.getValue() * 0.4F));
            if (horizon > 0) {
                int topColor = ColorUtil.getColor(r, g, b, horizon);
                int bottomColor = ColorUtil.getColor(r, g, b, 0);
                RenderUtil.Render2D.gradientRect(0.0F, 0.0F, width, height * 0.55F,
                        new int[]{topColor, topColor, bottomColor, bottomColor}, 0.0F);
            }
        }
    }

    private void drawVignette(float width, float height) {
        float value = vignette.getValue();
        if (value <= 0.01F) {
            return;
        }

        int strength = clamp255(value * 58.0F);
        int dark = ColorUtil.getColor(0, 0, 0, strength);
        int clear = ColorUtil.getColor(0, 0, 0, 0);

        float edgeWidth = width * 0.52F;
        float edgeHeight = height * 0.52F;

        RenderUtil.Render2D.gradientRect(0.0F, 0.0F, width, edgeHeight, new int[]{dark, dark, clear, clear}, 0.0F);
        RenderUtil.Render2D.gradientRect(0.0F, height - edgeHeight, width, edgeHeight,
                new int[]{clear, clear, dark, dark}, 0.0F);
        RenderUtil.Render2D.gradientRect(0.0F, 0.0F, edgeWidth, height, new int[]{dark, clear, clear, dark}, 0.0F);
        RenderUtil.Render2D.gradientRect(width - edgeWidth, 0.0F, edgeWidth, height,
                new int[]{clear, dark, dark, clear}, 0.0F);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        reset();
    }

    @Override
    protected void onEnable() {
        reset();
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        snowAudio.close();
        snowRenderFailed = false;
        snowTerrain.close();
        flakes.clear();

        allocator.clear();
        spawnAccumulator = 0.0D;
        lastFrameAt = 0L;



        startAt = System.currentTimeMillis();
    }

    private float speedScale() {
        return 0.35F + speed.getValue() * 0.65F;
    }

    private Palette palette() {
        String value = mode.getValue();
        return switch (value) {
            case "Рассвет" -> new Palette(0xFFB36B, 0xFFE2C4, SPARKLE_TEXTURE,
                    1.00F, 0.10D, 0.06F, 0.12F, 0.85F, 1.6F, false, 7.0D);
            case "Закат" -> new Palette(0xFF8A5B, 0xFFD0B0, SPARKLE_TEXTURE,
                    1.00F, 0.10D, 0.06F, 0.12F, 0.85F, 1.6F, false, 7.0D);
            case "Ночь" -> new Palette(0x2B3A66, 0xBFD4FF, SPARKLE_TEXTURE,
                    0.90F, 0.06D, 0.06F, 0.13F, 0.90F, 2.2F, false, 8.0D);
            case "Пыль" -> new Palette(0xD9B36B, 0xFFE7A3, SPARKLE_TEXTURE,
                    1.50F, 0.45D, 0.06F, 0.14F, 0.85F, 1.3F, true, 4.0D);
            case "Пепел" -> new Palette(0x8A8A8A, 0x9E9E9E, CIRCLE_TEXTURE,
                    1.60F, 1.00D, 0.08F, 0.18F, 0.90F, 1.2F, false, 9.0D);
            default -> new Palette(0xE6F6FF, 0xFFFFFF, SNOWFLAKE_TEXTURE,
                    1.50F, 1.4D, 0.10F, 0.28F, 0.90F, 1.2F, false, 16.0D);
        };
    }

    private static int clamp255(float value) {
        return (int) Math.max(0.0F, Math.min(255.0F, value));
    }

    private record Palette(int tint, int flakeRgb, Identifier texture, float count, double fall,
                           float sizeMin, float sizeMax, float opacity, float hazeMul, boolean rising,
                           double spawnTop) {
    }


    private static final class Flake {
        private double x;
        private double y;
        private double z;
        private double vx;
        private double vy;
        private double vz;
        private double sway;
        private double phase;
        private double swaySpeed;
        private float size;
        private float rot;
        private float spin;
        private float opacity;
        private float life;
        private float age;
        private int rgb;
        private Identifier texture;
    }
}
