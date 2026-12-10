package dev.wtfpolar.module.impl.render;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.render.optimization.OcclusionCuller;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(
        name = "Optimka",
        desc = "Буст FPS на слабых ПК: дальность, сущности, частицы и настройки графики",
        category = Category.RENDER
)
public final class Optimka extends Module {
    private final ModeSetting profile = new ModeSetting(this, "Профиль", "Сбалансированный", "Лёгкий", "Максимальный");
    private final SliderSetting viewDistance = new SliderSetting(this, "Дальность прорисовки", 6, 2, 16, 1);
    private final SliderSetting entityDistance = new SliderSetting(this, "Дальность сущностей", 48, 16, 128, 4);
    private final SliderSetting particleDistance = new SliderSetting(this, "Дальность частиц", 24, 8, 64, 4);
    private final BooleanSetting occlusion = new BooleanSetting(this, "Отсечение за блоками", true);
    private final BooleanSetting noClouds = new BooleanSetting(this, "Убрать облака", true);
    private final BooleanSetting noEntityShadows = new BooleanSetting(this, "Убрать тени сущностей", true);
    private final BooleanSetting noBiomeBlend = new BooleanSetting(this, "Отключить смешение биомов", true);
    private final BooleanSetting lessParticles = new BooleanSetting(this, "Меньше частиц", true);
    private final BooleanSetting noVsync = new BooleanSetting(this, "Отключить VSync", true);
    private final BooleanSetting unlimitedFps = new BooleanSetting(this, "Максимальный FPS", true);
    private final BooleanSetting adaptive = new BooleanSetting(this, "Адаптивно под FPS", true);
    private final SliderSetting targetFps = new SliderSetting(this, "Целевой FPS", 120, 60, 240, 10);
    private final BooleanSetting systemBoost = new BooleanSetting(this, "Буст системы (Windows)", true);

    private static final double[] ENTITY_SCALE = {1.0, 0.8, 0.6};
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    private static final String HIGH_PERFORMANCE = "8c5e7fda-e8bf-4a96-9a85-a6e23a8c635c";
    private static final Pattern GUID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final ExecutorService SYSTEM = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Optimka-System");
        thread.setDaemon(true);
        return thread;
    });

    private interface Kernel32 extends Library {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);

        Pointer GetCurrentProcess();

        int GetPriorityClass(Pointer process);

        boolean SetPriorityClass(Pointer process, int priorityClass);
    }

    private interface Winmm extends Library {
        Winmm INSTANCE = Native.load("winmm", Winmm.class);

        int timeBeginPeriod(int period);

        int timeEndPeriod(int period);
    }

    private boolean applied;
    private boolean systemApplied;
    private boolean timerApplied;
    private int oldPriority;
    private String oldPowerPlan;
    private int oldViewDistance;
    private int oldMaxFps;
    private int oldBiomeBlend;
    private CloudRenderMode oldClouds;
    private ParticlesMode oldParticles;
    private boolean oldEntityShadows;
    private boolean oldVsync;
    private float entityLimit = -1;
    private float particleLimit = -1;
    private long lastAdapt;
    private int pendingChunks = -1;
    private int pendingBlend = -1;
    private long lastHeavyChange;

    @EventHandler
    public void onTick(EventTick event) {
        apply();
        if (systemBoost.getValue()) applySystem();
        else restoreSystem();
        updateAdaptive();
    }

    @Override
    protected void onEnable() {
        apply();
    }

    @Override
    protected void onDisable() {
        restore();
        restoreSystem();
    }

    private void apply() {
        if (mc.options == null) return;
        if (!applied) {
            oldViewDistance = mc.options.getViewDistance().getValue();
            oldMaxFps = mc.options.getMaxFps().getValue();
            oldBiomeBlend = mc.options.getBiomeBlendRadius().getValue();
            oldClouds = mc.options.getCloudRenderMode().getValue();
            oldParticles = mc.options.getParticles().getValue();
            oldEntityShadows = mc.options.getEntityShadows().getValue();
            oldVsync = mc.options.getEnableVsync().getValue();
            entityLimit = entityDistance.getValue();
            particleLimit = particleDistance.getValue();
            applied = true;
        }
        int chunks = Math.round(viewDistance.getValue());
        if (mc.options.getViewDistance().getValue() != chunks) {
            if (pendingChunks != chunks) {
                pendingChunks = chunks;
                lastHeavyChange = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - lastHeavyChange > 400L) {
                mc.options.getViewDistance().setValue(chunks);
                pendingChunks = -1;
            }
        } else {
            pendingChunks = -1;
        }
        CloudRenderMode clouds = noClouds.getValue() ? CloudRenderMode.OFF : oldClouds;
        if (mc.options.getCloudRenderMode().getValue() != clouds)
            mc.options.getCloudRenderMode().setValue(clouds);
        ParticlesMode particles = lessParticles.getValue() ? ParticlesMode.MINIMAL : oldParticles;
        if (mc.options.getParticles().getValue() != particles)
            mc.options.getParticles().setValue(particles);
        int blend = noBiomeBlend.getValue() ? 0 : oldBiomeBlend;
        if (mc.options.getBiomeBlendRadius().getValue() != blend) {
            if (pendingBlend != blend) {
                pendingBlend = blend;
                lastHeavyChange = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - lastHeavyChange > 400L) {
                mc.options.getBiomeBlendRadius().setValue(blend);
                pendingBlend = -1;
            }
        } else {
            pendingBlend = -1;
        }
        boolean shadows = !noEntityShadows.getValue() && oldEntityShadows;
        if (mc.options.getEntityShadows().getValue() != shadows)
            mc.options.getEntityShadows().setValue(shadows);
        boolean vsync = !noVsync.getValue() && oldVsync;
        if (mc.options.getEnableVsync().getValue() != vsync)
            mc.options.getEnableVsync().setValue(vsync);
        int fps = unlimitedFps.getValue() ? 260 : oldMaxFps;
        if (mc.options.getMaxFps().getValue() != fps)
            mc.options.getMaxFps().setValue(fps);
    }

    private void restore() {
        if (!applied || mc.options == null) return;
        mc.options.getViewDistance().setValue(oldViewDistance);
        mc.options.getMaxFps().setValue(oldMaxFps);
        mc.options.getBiomeBlendRadius().setValue(oldBiomeBlend);
        mc.options.getCloudRenderMode().setValue(oldClouds);
        mc.options.getParticles().setValue(oldParticles);
        mc.options.getEntityShadows().setValue(oldEntityShadows);
        mc.options.getEnableVsync().setValue(oldVsync);
        applied = false;
        entityLimit = -1;
        particleLimit = -1;
        lastAdapt = 0;
        pendingChunks = -1;
        pendingBlend = -1;
    }

    private void updateAdaptive() {
        float configuredEntity = entityDistance.getValue();
        float configuredParticle = particleDistance.getValue();
        if (!adaptive.getValue()) {
            entityLimit = configuredEntity;
            particleLimit = configuredParticle;
            return;
        }
        if (entityLimit < 0) entityLimit = configuredEntity;
        if (particleLimit < 0) particleLimit = configuredParticle;
        long now = System.currentTimeMillis();
        if (now - lastAdapt < 1000) return;
        lastAdapt = now;
        int fps = mc.getCurrentFps();
        float target = targetFps.getValue();
        if (fps < target * 0.85F) {
            entityLimit = Math.max(32, entityLimit - 8);
            particleLimit = Math.max(8, particleLimit - 4);
        } else if (fps > target * 1.1F) {
            entityLimit = Math.min(configuredEntity, entityLimit + 4);
            particleLimit = Math.min(configuredParticle, particleLimit + 2);
        }
    }

    private void applySystem() {
        if (!WINDOWS || systemApplied) return;
        systemApplied = true;
        try {
            Pointer process = Kernel32.INSTANCE.GetCurrentProcess();
            oldPriority = Kernel32.INSTANCE.GetPriorityClass(process);
            Kernel32.INSTANCE.SetPriorityClass(process, 0x80);
            timerApplied = Winmm.INSTANCE.timeBeginPeriod(1) == 0;
        } catch (Throwable ignored) {
        }
        SYSTEM.submit(() -> {
            String current = activePowerPlan();
            if (current != null) {
                oldPowerPlan = current;
                if (!current.equalsIgnoreCase(HIGH_PERFORMANCE)) {
                    try {
                        new ProcessBuilder("powercfg", "/setactive", HIGH_PERFORMANCE).start();
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
    }

    private void restoreSystem() {
        if (!systemApplied) return;
        systemApplied = false;
        try {
            Pointer process = Kernel32.INSTANCE.GetCurrentProcess();
            Kernel32.INSTANCE.SetPriorityClass(process, oldPriority > 0 ? oldPriority : 0x20);
            if (timerApplied) Winmm.INSTANCE.timeEndPeriod(1);
        } catch (Throwable ignored) {
        }
        timerApplied = false;
        SYSTEM.submit(() -> {
            if (oldPowerPlan != null) {
                try {
                    new ProcessBuilder("powercfg", "/setactive", oldPowerPlan).start();
                } catch (Throwable ignored) {
                }
                oldPowerPlan = null;
            }
        });
    }

    private static String activePowerPlan() {
        try {
            Process process = new ProcessBuilder("powercfg", "/getactivescheme")
                    .redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor();
            Matcher matcher = GUID.matcher(output);
            return matcher.find() ? matcher.group() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public int tier() {
        return switch (profile.getIndex()) {
            case 1 -> 0;
            case 2 -> 2;
            default -> 1;
        };
    }

    private float entityLimit() {
        float configured = entityLimit < 0 ? entityDistance.getValue() : entityLimit;
        return (float) (configured * ENTITY_SCALE[tier()]);
    }

    private float particleLimit() {
        return particleLimit < 0 ? particleDistance.getValue() : particleLimit;
    }

    public boolean cullsEntity(Entity entity, double camX, double camY, double camZ) {
        if (!isEnabled() || entity == null || entity == mc.player) return false;
        if (entity instanceof PlayerEntity) return false;
        if (entity.isGlowing()) return false;
        double distance = entityLimit();
        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        if (dx * dx + dy * dy + dz * dz > distance * distance) return true;
        return occlusion.getValue() && !OcclusionCuller.isVisible(entity, camX, camY, camZ, tier());
    }

    public boolean cullsParticle(double x, double y, double z) {
        if (!isEnabled()) return false;
        Vec3d camera = cameraPos();
        if (camera == null) return false;
        double distance = particleLimit();
        return camera.squaredDistanceTo(x, y, z) > distance * distance;
    }

    public boolean cullsBlockEntity(BlockPos pos, Vec3d camera) {
        if (!isEnabled() || pos == null || camera == null) return false;
        double distance = entityLimit();
        return camera.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > distance * distance;
    }

    private static Vec3d cameraPos() {
        if (mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) return null;
        return mc.gameRenderer.getCamera().getCameraPos();
    }
}
