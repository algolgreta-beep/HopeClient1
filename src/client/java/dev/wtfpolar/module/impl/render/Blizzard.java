package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.utils.other.Instance;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(
        name = "Blizzard",
        desc = "Снежная буря: вихри снежинок, белая метель и снег на земле",
        category = Category.RENDER
)
public class Blizzard extends Module {

    private static final int MAX_FLAKES = 18000;
    private static final int MAX_MIST = 110;
    private static final float FALL_SPEED_BASE = 1.7F;
    private static final float FLAKE_RADIUS = 0.030F;
    private static final float FLAKE_MIN_ANGULAR_RADIUS = 0.0026F;
    private static final float STREAK_TIME = 0.024F;
    private static final float STREAK_FRONT_SHARE = 0.3F;
    private static final float FADE_IN_SECONDS = 0.45F;
    private static final double SPAWN_CEILING = 8.5;
    private static final double SPAWN_FLOOR_MARGIN = 6.0;
    private static final double NEAR_FADE_START = 0.25;
    private static final double NEAR_FADE_END = 0.9;
    private static final float WIND_SPEED_MAX = 22.0F;
    private static final float WIND_LIFT = 0.12F;
    private static final float TURBULENCE_AMPLITUDE = 1.1F;
    private static final float STRENGTH_RISE_PER_SECOND = 0.45F;
    private static final float STRENGTH_FALL_PER_SECOND = 0.6F;
    private static final float EXPOSURE_RATE_PER_SECOND = 1.4F;

    public static Blizzard getInstance() {
        return Instance.get(Blizzard.class);
    }

    public final SliderSetting intensity = new SliderSetting(this, "Интенсивность", 0.85F, 0.1F, 1.0F, 0.01F);
    public final SliderSetting density = new SliderSetting(this, "Плотность", 1.0F, 0.2F, 3.0F, 0.01F);
    public final SliderSetting wind = new SliderSetting(this, "Ветер", 0.7F, 0.0F, 1.0F, 0.01F);
    public final SliderSetting turbulence = new SliderSetting(this, "Турбулентность", 0.6F, 0.0F, 1.0F, 0.01F);
    public final SliderSetting flakeSize = new SliderSetting(this, "Размер хлопьев", 1.0F, 0.5F, 2.5F, 0.01F);
    public final SliderSetting radius = new SliderSetting(this, "Радиус", 12.0F, 6.0F, 24.0F, 1.0F);
    public final SliderSetting opacity = new SliderSetting(this, "Прозрачность", 0.8F, 0.1F, 1.0F, 0.01F);
    public final BooleanSetting whiteout = new BooleanSetting(this, "Белая метель", true);
    public final SliderSetting visibility = new SliderSetting(this, "Видимость", 28.0F, 8.0F, 128.0F, 1.0F).setVisible(() -> whiteout.getValue());
    public final BooleanSetting cover = new BooleanSetting(this, "Накопление снега", true);
    public final SliderSetting coverRadius = new SliderSetting(this, "Радиус покрова", 64.0F, 8.0F, 128.0F, 1.0F).setVisible(() -> cover.getValue());
    public final ModeSetting coverQuality = coverQualityInit();
    public final SliderSetting coverTime = new SliderSetting(this, "Время накопления", 10.0F, 3.0F, 60.0F, 1.0F).setVisible(() -> cover.getValue());
    public final SliderSetting coverDepth = new SliderSetting(this, "Толщина снега", 0.16F, 0.04F, 0.24F, 0.01F).setVisible(() -> cover.getValue());
    public final BooleanSetting snowTrees = new BooleanSetting(this, "Снег на деревьях", true).setVisible(() -> cover.getValue());
    public final BooleanSetting icicles = new BooleanSetting(this, "Сосульки по краям", true).setVisible(() -> cover.getValue());
    public final BooleanSetting parallax = new BooleanSetting(this, "3D Параллакс", true).setVisible(() -> cover.getValue());
    public final BooleanSetting footprints = new BooleanSetting(this, "Следы игроков", true).setVisible(() -> cover.getValue());
    public final BooleanSetting snowfallOnly = new BooleanSetting(this, "Только в снегопад", false);
    public final BooleanSetting hideVanilla = new BooleanSetting(this, "Скрыть ванильную погоду", true);
    public final ColorSetting flakeColor = new ColorSetting(this, "Цвет", 0xFFECF3FF);

    private ModeSetting coverQualityInit() {
        ModeSetting m = new ModeSetting(this, "Качество покрова", "Быстро", "Баланс", "Высокое", "Ультра");
        m.set("Высокое");
        m.setVisible(() -> cover.getValue());
        return m;
    }

    private final double[] flakeX = new double[MAX_FLAKES];
    private final double[] flakeY = new double[MAX_FLAKES];
    private final double[] flakeZ = new double[MAX_FLAKES];
    private final float[] flakeFall = new float[MAX_FLAKES];
    private final float[] flakeSizeArr = new float[MAX_FLAKES];
    private final float[] flakeAlpha = new float[MAX_FLAKES];
    private final float[] flakePhase = new float[MAX_FLAKES];
    private final float[] flakeRate = new float[MAX_FLAKES];
    private final float[] flakeAge = new float[MAX_FLAKES];
    private final float[] flakeVelX = new float[MAX_FLAKES];
    private final float[] flakeVelY = new float[MAX_FLAKES];
    private final float[] flakeVelZ = new float[MAX_FLAKES];
    private final float[] flakeGround = new float[MAX_FLAKES];
    private final int[] flakeColumnX = new int[MAX_FLAKES];
    private final int[] flakeColumnZ = new int[MAX_FLAKES];

    private final double[] mistX = new double[MAX_MIST];
    private final double[] mistY = new double[MAX_MIST];
    private final double[] mistZ = new double[MAX_MIST];
    private final float[] mistSize = new float[MAX_MIST];
    private final float[] mistAlpha = new float[MAX_MIST];
    private final float[] mistAge = new float[MAX_MIST];
    private final float[] mistLife = new float[MAX_MIST];
    private final int[] mistSeed = new int[MAX_MIST];
    private int mistCount = 0;

    private int flakeCount = 0;
    private long lastFrameNanos = 0L;
    private float strength = 0.0F;
    private float exposure = 0.0F;
    private float coverProgress = 0.0F;
    private boolean frameActive = false;
    private double windX = 0.0;
    private double windY = 0.0;
    private double windZ = 0.0;
    private double seconds = 0.0;

    private final SnowCoverMesh snowCoverMesh = new SnowCoverMesh();
    private BlizzardSoundInstance soundInstance = null;

    public float getStrength() { return strength; }
    public float getExposure() { return exposure; }
    public float getCoverProgress() { return coverProgress; }

    public static class BlizzardSoundInstance extends MovingSoundInstance {
        private final Blizzard blizzard;
        public BlizzardSoundInstance(Blizzard blizzard) {
            super(SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.AMBIENT, SoundInstance.createRandom());
            this.blizzard = blizzard;
            this.repeat = true;
            this.repeatDelay = 0;
            this.relative = true;
            this.attenuationType = SoundInstance.AttenuationType.NONE;
            this.volume = 0.08F;
            this.pitch = 0.62F;
        }
        @Override
        public void tick() {
            if (!blizzard.isEnabled() || mc.player == null || mc.world == null) { setDone(); return; }
            float windFactor = blizzard.wind.getValue();
            float targetVol = blizzard.getStrength() * (0.14F + 0.46F * windFactor);
            this.volume = MathHelper.clamp(targetVol, 0.02F, 0.65F);
            this.pitch = 0.56F + 0.24F * windFactor;
        }
        public void stopSound() { setDone(); }
    }

    @Override
    protected void onEnable() {
        super.onEnable();
        reset();
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        reset();
        if (soundInstance != null) { mc.getSoundManager().stop(soundInstance); soundInstance = null; }
        snowCoverMesh.reset();
        SnowFootprints.INSTANCE.clear();
    }

    private void reset() {
        this.flakeCount = 0; this.mistCount = 0; this.strength = 0.0F;
        this.exposure = 0.0F; this.coverProgress = 0.0F; this.frameActive = false; this.lastFrameNanos = 0L;
    }

    private void updateSound() {
        if (!isEnabled() || strength <= 0.01F || mc.player == null) {
            if (soundInstance != null) { soundInstance.stopSound(); soundInstance = null; }
            return;
        }
        if (soundInstance == null || soundInstance.isDone() || !mc.getSoundManager().isPlaying(soundInstance)) {
            if (soundInstance != null) soundInstance.stopSound();
            soundInstance = new BlizzardSoundInstance(this);
            mc.getSoundManager().play(soundInstance);
        }
    }

    public boolean hidesVanillaWeather() {
        return isEnabled() && hideVanilla.getValue() && (frameActive || strength > 0.01F);
    }

    public boolean isWhiteoutActive() {
        return isEnabled() && whiteout.getValue() && (strength > 0.01F);
    }

    private static float approach(float current, float target, float rate, float dt) {
        float step = rate * dt;
        return Math.abs(target - current) <= step ? target : current + (target > current ? step : -step);
    }

    private float frameDelta() {
        long now = System.nanoTime();
        if (this.lastFrameNanos == 0L) { this.lastFrameNanos = now; return 0.0F; }
        double deltaSec = (now - this.lastFrameNanos) / 1.0E9;
        this.lastFrameNanos = now;
        return (float) Math.min(deltaSec, 0.1);
    }

    private float targetStrength(ClientWorld world, float partialTicks) {
        float maxVal = intensity.getValue();
        if (!snowfallOnly.getValue()) return maxVal;
        float rainLevel = world.getRainGradient(partialTicks);
        if (rainLevel <= 0.02F || mc.player == null) return 0.0F;
        var pos = mc.player.getBlockPos();
        Biome biome = world.getBiome(pos).value();
        if (biome.getPrecipitation(pos, world.getSeaLevel()) != Biome.Precipitation.SNOW) return 0.0F;
        return MathHelper.clamp(rainLevel, 0.0F, 1.0F) * maxVal;
    }

    private float skyExposure(ClientWorld world, Vec3d camPos) {
        int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(camPos.x), MathHelper.floor(camPos.z));
        return camPos.y >= topY ? 1.0F : 0.0F;
    }

    private void updateWind() {
        double turn = seconds * 0.02 + Math.sin(seconds * 0.9 * 0.5) * 0.35;
        double gust = 1.0 + Math.sin(seconds * 0.9) * 0.35F + Math.sin(seconds * 2.3) * 0.15F;
        double speed = wind.getValue() * WIND_SPEED_MAX * gust * strength;
        this.windX = Math.cos(turn) * speed; this.windZ = Math.sin(turn) * speed;
        this.windY = Math.sin(seconds * 2.3) * speed * WIND_LIFT;
    }

    private int targetFlakeCount(float rad) {
        double area = Math.PI * rad * rad;
        float windBoost = 1.0F + wind.getValue() * 0.45F;
        return (int) Math.min(MAX_FLAKES, area * density.getValue() * 13.0 * windBoost * strength);
    }

    private void moveFlake(int from, int to) {
        if (from == to) return;
        flakeX[to] = flakeX[from]; flakeY[to] = flakeY[from]; flakeZ[to] = flakeZ[from];
        flakeFall[to] = flakeFall[from]; flakeSizeArr[to] = flakeSizeArr[from]; flakeAlpha[to] = flakeAlpha[from];
        flakePhase[to] = flakePhase[from]; flakeRate[to] = flakeRate[from]; flakeAge[to] = flakeAge[from];
        flakeVelX[to] = flakeVelX[from]; flakeVelY[to] = flakeVelY[from]; flakeVelZ[to] = flakeVelZ[from];
        flakeGround[to] = flakeGround[from]; flakeColumnX[to] = flakeColumnX[from]; flakeColumnZ[to] = flakeColumnZ[from];
    }

    private boolean respawnFlake(ClientWorld world, Vec3d camPos, float rad, int index) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 3; attempt++) {
            double angle = rnd.nextDouble() * (Math.PI * 2);
            double dist = rad * Math.sqrt(rnd.nextDouble());
            double sx = camPos.x + Math.cos(angle) * dist;
            double sz = camPos.z + Math.sin(angle) * dist;
            int colX = MathHelper.floor(sx);
            int colZ = MathHelper.floor(sz);
            float groundY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, colX, colZ);
            double topY = camPos.y + SPAWN_CEILING;
            double bottomY = Math.max((double) groundY, camPos.y - SPAWN_FLOOR_MARGIN);
            if (topY <= bottomY) continue;
            flakeX[index] = sx; flakeY[index] = bottomY + rnd.nextDouble() * (topY - bottomY); flakeZ[index] = sz;
            flakeFall[index] = (float) rnd.nextDouble(0.6, 1.5); flakeSizeArr[index] = (float) rnd.nextDouble(0.55, 1.45);
            flakeAlpha[index] = (float) rnd.nextDouble(0.45, 1.0); flakePhase[index] = (float) (rnd.nextDouble() * (Math.PI * 2));
            flakeRate[index] = (float) rnd.nextDouble(1.2, 3.4); flakeAge[index] = 0.0F;
            flakeVelX[index] = (float) windX; flakeVelY[index] = -FALL_SPEED_BASE; flakeVelZ[index] = (float) windZ;
            flakeGround[index] = groundY; flakeColumnX[index] = colX; flakeColumnZ[index] = colZ;
            return true;
        }
        return false;
    }

    private void simulate(ClientWorld world, Vec3d camPos, float dt) {
        float rad = radius.getValue();
        int targetCount = frameActive ? targetFlakeCount(rad) : 0;
        double maxDistSq = rad * 1.25 * rad * 1.25;
        float turb = turbulence.getValue() * TURBULENCE_AMPLITUDE;
        float secFloat = (float) seconds;
        for (int i = flakeCount - 1; i >= 0; i--) {
            float phase = flakePhase[i]; float rate = flakeRate[i];
            float turbX = MathHelper.sin(secFloat * rate + phase) * turb;
            float turbZ = MathHelper.cos(secFloat * rate * 0.83F + phase * 1.7F) * turb;
            float vx = (float) windX + turbX;
            float vy = (float) windY - FALL_SPEED_BASE * flakeFall[i];
            float vz = (float) windZ + turbZ;
            double nx = flakeX[i] + vx * dt;
            double ny = flakeY[i] + vy * dt;
            double nz = flakeZ[i] + vz * dt;
            int colX = MathHelper.floor(nx); int colZ = MathHelper.floor(nz);
            if (colX != flakeColumnX[i] || colZ != flakeColumnZ[i]) {
                flakeColumnX[i] = colX; flakeColumnZ[i] = colZ;
                flakeGround[i] = world.getTopY(Heightmap.Type.MOTION_BLOCKING, colX, colZ);
            }
            double dx = nx - camPos.x, dz = nz - camPos.z;
            boolean dead = ny <= flakeGround[i] || (dx * dx + dz * dz > maxDistSq) || ny > camPos.y + 16.0;
            if (dead) {
                if (i < targetCount) {
                    if (!respawnFlake(world, camPos, rad, i)) { flakeCount--; moveFlake(flakeCount, i); }
                } else { flakeCount--; moveFlake(flakeCount, i); }
            } else { flakeX[i] = nx; flakeY[i] = ny; flakeZ[i] = nz; flakeVelX[i] = vx; flakeVelY[i] = vy; flakeVelZ[i] = vz; flakeAge[i] += dt; }
        }
        while (flakeCount < targetCount) {
            if (!respawnFlake(world, camPos, rad, flakeCount)) break;
            flakeCount++;
        }
    }

    private static int withAlpha(int rgb, float alphaNorm) {
        int a = MathHelper.clamp(Math.round(alphaNorm * 255.0F), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    @EventHandler
    public void onWorldRender(EventRender3D event) {
        if (!isEnabled() || mc.world == null || mc.player == null || mc.gameRenderer == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;
        ClientWorld world = mc.world;
        Vec3d camPos = camera.getCameraPos();
        float dt = frameDelta();
        this.seconds = (System.currentTimeMillis() % 600000L) / 1000.0;
        float partialTicks = event.getTickDelta();

        float targetStr = targetStrength(world, partialTicks);
        this.strength = approach(this.strength, targetStr, targetStr > this.strength ? STRENGTH_RISE_PER_SECOND : STRENGTH_FALL_PER_SECOND, dt);
        this.exposure = approach(this.exposure, skyExposure(world, camPos), EXPOSURE_RATE_PER_SECOND, dt);
        this.frameActive = this.strength > 0.01F;
        updateSound();
        updateWind();

        if (cover.getValue()) {
            updateCover(dt);
            renderCover(event, camera, camPos);
            if (footprints.getValue()) {
                SnowFootprints.INSTANCE.update(snowCoverMesh, this.coverProgress, coverTime.getValue(), dt);
                SnowFootprints.INSTANCE.render(event.getMatrixStack(), camPos, snowCoverMesh,
                        this.coverProgress, coverTime.getValue(), coverDepth.getValue(), opacity.getValue());
            }
        }
        if (!frameActive && flakeCount == 0 && mistCount == 0) return;
        simulate(world, camPos, dt);
        simulateMist(world, camPos, dt);
        MatrixStack matrices = event.getMatrixStack();
        if (matrices == null) return;
        if (mistCount > 0) renderMist(matrices, camera, camPos);
        if (flakeCount > 0) renderFlakes(matrices, camera, camPos);
    }

    private void simulateMist(ClientWorld world, Vec3d camPos, float dt) {
        float wFactor = wind.getValue();
        float dFactor = MathHelper.clamp(density.getValue() * 0.6F, 0.35F, 1.5F);
        float mistIntensity = strength * (0.20F + 0.80F * wFactor) * dFactor * (whiteout.getValue() ? 1.0F : 0.65F);
        int targetMist = frameActive ? MathHelper.clamp(Math.round(MAX_MIST * mistIntensity), 0, MAX_MIST) : 0;
        float maxRad = 24.0F, maxRadSq = maxRad * maxRad;
        float vx = (float) windX * 0.58F, vz = (float) windZ * 0.58F;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = mistCount - 1; i >= 0; i--) {
            mistAge[i] += dt; mistX[i] += vx * dt; mistZ[i] += vz * dt;
            double dx = mistX[i] - camPos.x, dz = mistZ[i] - camPos.z;
            if (mistAge[i] >= mistLife[i] || dx * dx + dz * dz > maxRadSq * 1.4F) {
                if (i < targetMist) respawnMist(world, camPos, maxRad, i, rnd);
                else { mistCount--; if (i != mistCount) { mistX[i] = mistX[mistCount]; mistY[i] = mistY[mistCount]; mistZ[i] = mistZ[mistCount]; mistSize[i] = mistSize[mistCount]; mistAlpha[i] = mistAlpha[mistCount]; mistAge[i] = mistAge[mistCount]; mistLife[i] = mistLife[mistCount]; mistSeed[i] = mistSeed[mistCount]; } }
            }
        }
        while (mistCount < targetMist) { respawnMist(world, camPos, maxRad, mistCount, rnd); mistCount++; }
    }

    private void respawnMist(ClientWorld world, Vec3d camPos, float maxRad, int idx, ThreadLocalRandom rnd) {
        double angle = rnd.nextDouble() * (Math.PI * 2.0);
        double dist = 2.5 + rnd.nextDouble() * (maxRad - 2.5);
        double sx = camPos.x + Math.cos(angle) * dist, sz = camPos.z + Math.sin(angle) * dist;
        int colX = MathHelper.floor(sx), colZ = MathHelper.floor(sz);
        float groundY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, colX, colZ);
        if (Math.abs(groundY - camPos.y) > 12.0) groundY = (float) camPos.y - 1.5F;
        mistX[idx] = sx; mistY[idx] = groundY + 0.6F + rnd.nextDouble() * 3.6; mistZ[idx] = sz;
        mistSize[idx] = (float) rnd.nextDouble(2.4, 4.8);
        mistAlpha[idx] = (float) rnd.nextDouble(0.16, 0.34); mistAge[idx] = 0.0F;
        mistLife[idx] = (float) rnd.nextDouble(2.6, 5.2); mistSeed[idx] = 1 + rnd.nextInt(9);
    }

    private void renderMist(MatrixStack matrices, Camera camera, Vec3d camPos) {
        if (mc.world == null) return;
        boolean fb = (mc.player != null && mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION));
        float lightNorm = fb ? 1.0F : MathHelper.clamp(1.0F - (mc.world.getAmbientDarkness() / 15.0F), 0.40F, 1.0F);
        int rLight = fb ? 255 : MathHelper.clamp(Math.round(lightNorm * 255.0F), 0, 255);
        float windScale = 0.35F + 0.65F * wind.getValue();
        Quaternionf camRot = camera.getRotation();
        Vector3f rightVec = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);
        Vector3f upVec = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);
        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer consumer = immediate.getBuffer(BlizzardPipelines.SNOW_WORLD);
        MatrixStack.Entry entry = matrices.peek();
        for (int i = 0; i < mistCount; i++) {
            float fx = (float) (mistX[i] - camPos.x), fy = (float) (mistY[i] - camPos.y), fz = (float) (mistZ[i] - camPos.z);
            float distSq = fx * fx + fy * fy + fz * fz; if (distSq < 2.25F) continue;
            float lifeT = mistAge[i] / mistLife[i];
            float fade = MathHelper.clamp(lifeT / 0.25F, 0.0F, 1.0F) * MathHelper.clamp((1.0F - lifeT) / 0.30F, 0.0F, 1.0F);
            float nearFade = MathHelper.clamp((MathHelper.sqrt(distSq) - 1.5F) / 3.5F, 0.0F, 1.0F);
            float a = mistAlpha[i] * fade * nearFade * windScale * opacity.getValue() * strength;
            int aAlpha = MathHelper.clamp(Math.round(a * 255.0F), 0, 255); if (aAlpha <= 3) continue;
            float hw = mistSize[i] * 0.65F, hh = mistSize[i] * 0.36F;
            float rx = rightVec.x() * hw, ry = rightVec.y() * hw, rz = rightVec.z() * hw;
            float ux = upVec.x() * hh, uy = upVec.y() * hh, uz = upVec.z() * hh;
            int bMat = mistSeed[i];
            consumer.vertex(entry, fx - rx - ux, fy - ry - uy, fz - rz - uz).texture(0.0F, 1.0F).color(rLight, 255, bMat, aAlpha);
            consumer.vertex(entry, fx - rx + ux, fy - ry + uy, fz - rz + uz).texture(0.0F, 0.0F).color(rLight, 255, bMat, aAlpha);
            consumer.vertex(entry, fx + rx + ux, fy + ry + uy, fz + rz + uz).texture(1.0F, 0.0F).color(rLight, 255, bMat, aAlpha);
            consumer.vertex(entry, fx + rx - ux, fy + ry - uy, fz + rz - uz).texture(1.0F, 1.0F).color(rLight, 255, bMat, aAlpha);
        }
        immediate.draw(BlizzardPipelines.SNOW_WORLD);
    }

    private void updateCover(float dt) {
        if (frameActive) {
            float rate = strength / Math.max(1.0F, coverTime.getValue());
            this.coverProgress = Math.min(1.0F, this.coverProgress + rate * dt);
        } else { this.coverProgress = Math.max(0.0F, this.coverProgress - 0.05F * dt); }
    }

    private void renderCover(EventRender3D event, Camera camera, Vec3d camPos) {
        if (this.coverProgress <= 0.001F || mc.world == null || event.getMatrixStack() == null) return;
        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer consumer = immediate.getBuffer(BlizzardPipelines.SNOW_WORLD);
        float wMag = (float) Math.hypot(this.windX, this.windZ);
        float wDirX = wMag > 0.05F ? (float) (this.windX / wMag) : 1.0F;
        float wDirZ = wMag > 0.05F ? (float) (this.windZ / wMag) : 0.0F;
        float wStrength = wind.getValue() * strength;
        snowCoverMesh.render(event.getMatrixStack(), consumer, camera, camPos, mc.world,
                (int) (float) coverRadius.getValue(), this.coverProgress, coverTime.getValue(), coverDepth.getValue(),
                opacity.getValue(), snowTrees.getValue(), icicles.getValue(), parallax.getValue(),
                wDirX, wDirZ, wStrength);
        immediate.draw(BlizzardPipelines.SNOW_WORLD);
    }

    private void renderFlakes(MatrixStack matrices, Camera camera, Vec3d camPos) {
        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer consumer = immediate.getBuffer(BlizzardPipelines.QUADS_DEPTH_LAYER);
        MatrixStack.Entry entry = matrices.peek();
        int tintRgb = flakeColor.getValue() & 0xFFFFFF;
        renderFlakesToConsumer(entry, consumer, camera, camPos, tintRgb);
        immediate.draw(BlizzardPipelines.QUADS_DEPTH_LAYER);
    }

    private void renderFlakesToConsumer(MatrixStack.Entry entry, VertexConsumer consumer, Camera camera, Vec3d camPos, int tintRgb) {
        Quaternionf camRot = camera.getRotation();
        Vector3f forwardVec = new Vector3f(0.0F, 0.0F, -1.0F).rotate(camRot);
        Vector3f upVec = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);
        float fwdX = forwardVec.x(), fwdY = forwardVec.y(), fwdZ = forwardVec.z();
        float upX = upVec.x(), upY = upVec.y(), upZ = upVec.z();
        float baseRadius = FLAKE_RADIUS * flakeSize.getValue();
        float baseAlpha = opacity.getValue() * MathHelper.clamp(strength / Math.max(intensity.getValue(), 0.01F), 0.0F, 1.0F);
        boolean fb = (mc.player != null && mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION));
        float lightNorm = fb ? 1.0F : MathHelper.clamp(1.0F - (mc.world != null ? mc.world.getAmbientDarkness() / 15.0F : 0.0F), 0.40F, 1.0F);
        float effLight = fb ? 1.0F : (0.08F + 0.92F * (float) Math.pow(lightNorm, 1.10));
        float rTint = MathHelper.lerp(lightNorm, 0.64F, 1.0F) * effLight;
        float gTint = MathHelper.lerp(lightNorm, 0.72F, 1.0F) * effLight;
        float bTint = MathHelper.lerp(lightNorm, 0.96F, 1.0F) * effLight;
        int rr = MathHelper.clamp(Math.round(((tintRgb >> 16) & 0xFF) * rTint), 0, 255);
        int gg = MathHelper.clamp(Math.round(((tintRgb >> 8) & 0xFF) * gTint), 0, 255);
        int bb = MathHelper.clamp(Math.round((tintRgb & 0xFF) * bTint), 0, 255);
        int litRgb = (rr << 16) | (gg << 8) | bb;
        for (int i = 0; i < flakeCount; i++) {
            float fx = (float) (flakeX[i] - camPos.x), fy = (float) (flakeY[i] - camPos.y), fz = (float) (flakeZ[i] - camPos.z);
            float dist = MathHelper.sqrt(fx * fx + fy * fy + fz * fz); if (dist <= 0.001F) continue;
            float dirX = fx / dist, dirY = fy / dist, dirZ = fz / dist;
            if (dist > 3.0F && (dirX * fwdX + dirY * fwdY + dirZ * fwdZ < -0.35F)) continue;
            float nearFade = (float) MathHelper.clamp((dist - NEAR_FADE_START) / (NEAR_FADE_END - NEAR_FADE_START), 0.0, 1.0) * Math.min(flakeAge[i] / FADE_IN_SECONDS, 1.0F);
            if (nearFade <= 0.0F) continue;
            float vx = flakeVelX[i], vy = flakeVelY[i], vz = flakeVelZ[i];
            float speed = MathHelper.sqrt(vx * vx + vy * vy + vz * vz);
            float tx, ty, tz;
            if (speed > 1.0E-4F) { tx = vx / speed; ty = vy / speed; tz = vz / speed; }
            else { tx = upX; ty = upY; tz = upZ; }
            float nx = ty * dirZ - tz * dirY, ny = tz * dirX - tx * dirZ, nz = tx * dirY - ty * dirX;
            float nLen = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
            if (nLen <= 1.0E-4F) { nx = upY * dirZ - upZ * dirY; ny = upZ * dirX - upX * dirZ; nz = upX * dirY - upY * dirX; nLen = MathHelper.sqrt(nx * nx + ny * ny + nz * nz); if (nLen <= 1.0E-4F) continue; }
            nx /= nLen; ny /= nLen; nz /= nLen;
            float flakeR = Math.max(baseRadius * flakeSizeArr[i], dist * FLAKE_MIN_ANGULAR_RADIUS);
            float streakScale = STREAK_TIME * (1.0F + wind.getValue() * 1.45F);
            float streakLen = flakeR + speed * streakScale * flakeSizeArr[i];
            float frontLen = streakLen * STREAK_FRONT_SHARE + flakeR * 0.7F, backLen = streakLen;
            int cCenter = withAlpha(litRgb, baseAlpha * nearFade * flakeAlpha[i]);
            int cEdge = withAlpha(litRgb, 0.0F);
            float pLeftX = fx - nx * flakeR, pLeftY = fy - ny * flakeR, pLeftZ = fz - nz * flakeR;
            float pRightX = fx + nx * flakeR, pRightY = fy + ny * flakeR, pRightZ = fz + nz * flakeR;
            float pFrontX = fx + tx * frontLen, pFrontY = fy + ty * frontLen, pFrontZ = fz + tz * frontLen;
            float pBackX = fx - tx * backLen, pBackY = fy - ty * backLen, pBackZ = fz - tz * backLen;
            consumer.vertex(entry, fx, fy, fz).color(cCenter);
            consumer.vertex(entry, pLeftX, pLeftY, pLeftZ).color(cEdge);
            consumer.vertex(entry, pFrontX, pFrontY, pFrontZ).color(cEdge);
            consumer.vertex(entry, pRightX, pRightY, pRightZ).color(cEdge);
            consumer.vertex(entry, fx, fy, fz).color(cCenter);
            consumer.vertex(entry, pRightX, pRightY, pRightZ).color(cEdge);
            consumer.vertex(entry, pBackX, pBackY, pBackZ).color(cEdge);
            consumer.vertex(entry, pLeftX, pLeftY, pLeftZ).color(cEdge);
        }
    }
}