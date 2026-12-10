package dev.wtfpolar.manager.rotation;


import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.events.orbit.EventPriority;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.module.impl.player.ClickHelper;
import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.aura.GCDUtil;
import dev.wtfpolar.utils.aura.RayTraceUtil;
import dev.wtfpolar.utils.aura.UAttack;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.math.ServerUtil;
import dev.wtfpolar.utils.player.MoveUtil;
import net.minecraft.util.math.MathHelper;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

import static net.minecraft.client.gl.RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET;
import static net.minecraft.util.math.MathHelper.wrapDegrees;

public class RotationProcess extends Component {

    public static RotationTask currentTask = RotationTask.IDLE;
    public static float currentYawSpeed;
    public static float currentPitchSpeed;
    public static float currentYawReturnSpeed;
    public static float currentPitchReturnSpeed;
    public static int currentPriority;
    public static int currentTimeout;
    public static int idleTicks;
    public static Rotation targetRotation;

    public static boolean isRotating() {
        return currentTask != RotationTask.IDLE;
    }

    public static void resetParentTimeout() {
        clearState();
        FreeLookUtil.setActive(false);
    }

    private static void clearState() {
        currentTask = RotationTask.IDLE;
        currentPriority = 0;
        currentTimeout = 0;
        idleTicks = 0;
        targetRotation = null;
    }

    @EventHandler
    public void onEventMovement(EventMoveInput event) {
        if (mc.player != null && currentTask == RotationTask.RESET) {
            MoveUtil.fixMovement(event, mc.player.getYaw(), mc.gameRenderer.getCamera().getYaw());
        }
    }

    @EventHandler
    public void onEvent(EventTick event) {
        if (mc.player == null || mc.world == null) {
            resetParentTimeout();
            return;
        }
        if (currentTask == RotationTask.AIM && ++idleTicks > currentTimeout) {
            currentTask = RotationTask.RESET;
        }
        if (currentTask == RotationTask.RESET) {
            Rotation destination = new Rotation(FreeLookUtil.freeYaw, FreeLookUtil.freePitch);
            if (!FreeLookUtil.active || ServerUtil.isHolyWorld() || ServerUtil.isCopyTime()
                    || updateRotation(destination, currentYawReturnSpeed, currentPitchReturnSpeed)) {
                stopRotation();
            }
        }
    }

    public static void update(Rotation target, float yawSpeed, float pitchSpeed, float yawReturnSpeed,
                              float pitchReturnSpeed, int timeout, int priority, boolean clientRotation) {
        if (mc.player == null || !valid(target) || (isRotating() && currentPriority > priority)) return;
        if (currentTask == RotationTask.IDLE && !clientRotation) {
            if (!FreeLookUtil.active && mc.gameRenderer != null) {
                FreeLookUtil.freeYaw = mc.gameRenderer.getCamera().getYaw();
                FreeLookUtil.freePitch = mc.gameRenderer.getCamera().getPitch();
            }
            FreeLookUtil.setActive(true);
        } else if (clientRotation && FreeLookUtil.active) {
            FreeLookUtil.setActive(false);
        }
        currentYawSpeed = speed(yawSpeed);
        currentPitchSpeed = speed(pitchSpeed);
        currentYawReturnSpeed = Math.max(0.1F, speed(yawReturnSpeed));
        currentPitchReturnSpeed = Math.max(0.1F, speed(pitchReturnSpeed));
        currentTimeout = Math.max(0, timeout);
        currentPriority = priority;
        currentTask = RotationTask.AIM;
        targetRotation = new Rotation(target.yaw, MathHelper.clamp(target.pitch, -90F, 90F));
        idleTicks = 0;
        updateRotation(targetRotation, currentYawSpeed, currentPitchSpeed);
    }

    public static void update(Rotation target, float turnSpeed, float returnSpeed, int timeout, int priority) {
        update(target, turnSpeed, turnSpeed, returnSpeed, returnSpeed, timeout, priority, false);
    }

    private static boolean valid(Rotation rotation) {
        return rotation != null && Float.isFinite(rotation.yaw) && Float.isFinite(rotation.pitch);
    }

    private static float speed(float value) {
        return Float.isFinite(value) ? MathHelper.clamp(value, 0F, 360F) : 0F;
    }

    private static float step(float error, float limit) {
        float magnitude = Math.abs(error);
        if (magnitude < 0.0001F || limit <= 0F) return 0F;
        java.util.concurrent.ThreadLocalRandom rnd = java.util.concurrent.ThreadLocalRandom.current();
        float factor = 0.38F + rnd.nextFloat() * 0.16F;
        float eased = Math.min(limit, magnitude * factor);
        eased += (float) rnd.nextGaussian() * 0.35F * Math.min(1F, magnitude / 8F);
        if (eased <= 0F) return 0F;
        float quantized = GCDUtil.getSensitivity(Math.copySign(eased, error));
        if (!Float.isFinite(quantized)) return 0F;
        return MathHelper.clamp(quantized, -Math.min(magnitude, limit), Math.min(magnitude, limit));
    }

    static boolean updateRotation(Rotation target, float yawSpeed, float pitchSpeed) {
        if (mc.player == null || !valid(target)) return false;
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float yawError = wrapDegrees(target.yaw - yaw);
        float pitchError = MathHelper.clamp(target.pitch, -90F, 90F) - pitch;
        float nextYaw = yaw + step(yawError, speed(yawSpeed));
        float nextPitch = MathHelper.clamp(pitch + step(pitchError, speed(pitchSpeed)), -90F, 90F);
        mc.player.setYaw(nextYaw);
        mc.player.headYaw = nextYaw;
        mc.player.setPitch(nextPitch);
        return Math.abs(wrapDegrees(target.yaw - nextYaw)) < 1F
                && Math.abs(MathHelper.clamp(target.pitch, -90F, 90F) - nextPitch) < 1F;
    }

    public void stopRotation() {
        clearState();
        FreeLookUtil.setActive(false);
    }


    public enum RotationTask {
        AIM,
        RESET,
        IDLE
    }

    private final BufferAllocator boxAllocator = new BufferAllocator(1 << 18);
    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        boxAllocator.clear();
    }
    private float animationNurik = 0.0F;
    private long currentTimeSpirits = 0;
    private float crystalSpin = 0.0F;
    private long crystalSpinLast = 0;
    public LivingEntity target = null;
    public Animation alpha = new Animation();
    public Animation alpha_2 = new Animation();

    public static final RenderPipeline ROMB_ESP_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/wtex")
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );
    public static final Function<Identifier, RenderLayer> ROMB_ESP =
            Util.memoize(texture -> {
                RenderSetup setup = RenderSetup.builder(ROMB_ESP_PIPELINE)
                        .texture("Sampler0", texture)
                        .translucent()
                        .expectedBufferSize(1536)
                        .build();
                return RenderLayer.of("wtex", setup);
            });
    private static final RenderPipeline RING_FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "ring_esp_fill"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );
    private static final RenderPipeline RING_LINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "ring_esp_line"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );
    public static final RenderLayer RING_FILL_LAYER = RenderLayer.of("ring_esp_fill",
            RenderSetup.builder(RING_FILL_PIPELINE).expectedBufferSize(1 << 16).build());
    public static final RenderLayer RING_LINE_LAYER = RenderLayer.of("ring_esp_line",
            RenderSetup.builder(RING_LINE_PIPELINE).expectedBufferSize(1 << 14).build());



}
