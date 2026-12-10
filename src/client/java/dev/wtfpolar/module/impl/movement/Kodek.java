package dev.wtfpolar.module.impl.movement;

import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.impl.movement.kodek.KodekBikeModel;

import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

@ModuleInfo(
        name = "KODEK",
        desc = "Клиентский питбайк: садись и катайся. Видно только тебе.",
        category = Category.MOVEMENT
)
public class Kodek extends Module {

    public static Kodek INSTANCE;

    private static final String CAMOKAT = "pitbike_camokat";
    private static final String SUPREME = "pitbike_supreme";
    private static final String SUPREME_RED = "pitbike_supreme_red";
    private static final String SUPREME_BLACK = "pitbike_supreme_black";
    private static final String SUPREME_PINK = "pitbike_supreme_pink";
    private static final String BAG = "pitbike_bag";
    private static final String M2 = "pitbike_m2";
    private static final String FRAME = "pitbike_frame";
    private static final String NO_ENGINE = "pitbike_m";

    public final ModeSetting modelSetting = new ModeSetting(this, "Модель",
            "Camokat", "Supreme", "Supreme Red", "Supreme Black", "Supreme Pink",
            "Camokat Bag", "Camokat M2", "Camokat Frame", "Camokat NoEngine");
    public final SliderSetting driveSpeed = new SliderSetting(this, "Скорость (км/ч)", 72f, 30f, 180f, 1f);
    public final BooleanSetting firstPerson = new BooleanSetting(this, "Модель от 1-го лица", true);
    public final SliderSetting camHeight = new SliderSetting(this, "Высота камеры", 0.20f, 0f, 1.2f, 0.05f)
            .setVisible(() -> firstPerson.getValue());
    public final BooleanSetting stepAssist = new BooleanSetting(this, "Автошаг", true);
    public final BooleanSetting particles = new BooleanSetting(this, "Дым из-под колеса", true);
    public final BooleanSetting motorSound = new BooleanSetting(this, "Звук мотора", true);
    public final BindSetting stuntKey = new BindSetting(this, "Кранк (вилли)", GLFW.GLFW_KEY_LEFT_ALT);

    private final Map<String, KodekBikeModel> models = new HashMap<>();
    private final BufferAllocator allocator = new BufferAllocator(1 << 23);

    private Vec3d parkedPosition;
    private float parkedYaw;
    private boolean riding;
    private boolean previousUse;

    private float previousYaw, yaw;
    private float previousPitch, pitch;
    private float previousRoll, roll;
    private float previousSteer, steer;
    private float previousWheel, wheel;
    private float drive;
    private float wheelSpin;
    private int soundCooldown;
    private double originalStepHeight = Double.NaN;

    public Kodek() {
        INSTANCE = this;
    }

    public boolean riding() {
        return isEnabled() && riding && mc.player != null;
    }

    public float steering() { return steer; }
    public float pitch() { return pitch; }
    public float roll() { return roll; }

    public float seatHeight() { return 0.12f; }

    public float cameraHeight() {
        return riding() && firstPerson.getValue() ? camHeight.getValue() : 0f;
    }

    public float speedKmh() {
        return mc.player == null ? 0 : (float) mc.player.getVelocity().horizontalLength() * 72f;
    }

    @Override
    public void onEnable() {
        riding = false;
        previousUse = false;
        drive = 0f;
        wheelSpin = 0f;
        getModel();
        parkAhead();
    }

    @Override
    public void onDisable() {
        restoreStepHeight();
        riding = false;
        parkedPosition = null;
        drive = 0f;
        previousUse = false;
    }

    private void parkAhead() {
        if (mc.player == null) return;
        Vec3d look = mc.player.getRotationVec(1f);
        Vec3d flat = new Vec3d(look.x, 0, look.z);
        if (flat.lengthSquared() < 1.0e-4) flat = new Vec3d(0, 0, 1);
        parkedPosition = mc.player.getEntityPos().add(flat.normalize().multiply(1.8));
        parkedYaw = mc.player.getYaw();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!isEnabled()) return;
        if (mc.player == null || mc.world == null) {
            riding = false;
            return;
        }
        if (!riding && parkedPosition == null) parkAhead();

        if (mc.currentScreen != null) {
            previousUse = mc.options.useKey.isPressed();
            rememberPose();
            return;
        }

        boolean use = mc.options.useKey.isPressed();
        if (!riding && use && !previousUse && parkedPosition != null
                && mc.player.getEntityPos().distanceTo(parkedPosition) < 2.8) {
            riding = true;
            parkedPosition = null;
            resetPose();
        }
        previousUse = use;

        if (riding && mc.options.sneakKey.isPressed()) {
            restoreStepHeight();
            riding = false;
            drive = 0f;
            parkAhead();
        }
        if (!riding) return;

        rememberPose();
        yaw = mc.player.getYaw();

        boolean left = mc.options.leftKey.isPressed();
        boolean right = mc.options.rightKey.isPressed();
        boolean forward = mc.options.forwardKey.isPressed();
        boolean back = mc.options.backKey.isPressed();

        steer = MathHelper.lerp(0.35f, steer, (right ? 24f : 0f) - (left ? 24f : 0f));
        roll = MathHelper.lerp(0.25f, roll, (right ? 14f : 0f) - (left ? 14f : 0f));

        double speed = mc.player.getVelocity().horizontalLength();
        boolean stunt = keyPressed(stuntKey.getValue()) && forward && speed > 0.15;
        pitch = MathHelper.lerp(0.25f, pitch, stunt ? 24f : back && speed > 0.25 ? -16f : 0f);

        if (mc.isInSingleplayer()) {
            float max = driveSpeed.getValue() / 72f;
            float target = forward ? max : back ? -max * 0.35f : 0f;
            drive = MathHelper.lerp(0.20f, drive, target);
            if (mc.player.horizontalCollision) drive *= 0.3f;

            double rad = Math.toRadians(yaw);
            Vec3d velocity = mc.player.getVelocity();
            float strafe = (left ? max * 0.35f : 0f) - (right ? max * 0.35f : 0f);
            mc.player.setVelocity(
                    -Math.sin(rad) * drive + Math.cos(rad) * strafe,
                    velocity.y,
                    Math.cos(rad) * drive + Math.sin(rad) * strafe);
            updateStepHeight();
        } else {
            restoreStepHeight();
        }

        wheelSpin += (float) speed * 1.6f;

        if (particles.getValue() && speed > 0.12 && mc.world.getTime() % 3 == 0) {
            Vec3d pos = mc.player.getEntityPos();
            mc.world.addParticleClient(ParticleTypes.SMOKE, pos.x, pos.y + 0.4, pos.z, 0, 0.03, 0);
        }
        if (motorSound.getValue() && --soundCooldown <= 0 && speed > 0.08) {
            soundCooldown = 6;
            mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.18f, 1.1f);
        }
    }

    private void rememberPose() {
        previousYaw = yaw;
        previousPitch = pitch;
        previousRoll = roll;
        previousSteer = steer;
        previousWheel = wheel;
    }

    private void resetPose() {
        yaw = previousYaw = mc.player != null ? mc.player.getYaw() : 0f;
        pitch = previousPitch = roll = previousRoll = steer = previousSteer = 0f;
        wheel = previousWheel = 0f;
        wheelSpin = 0f;
        drive = 0f;
    }

    private void updateStepHeight() {
        if (!stepAssist.getValue()) {
            restoreStepHeight();
            return;
        }
        var attribute = mc.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
        if (attribute == null) return;
        if (Double.isNaN(originalStepHeight)) originalStepHeight = attribute.getBaseValue();
        if (attribute.getBaseValue() < 1.25) attribute.setBaseValue(1.25);
    }

    private void restoreStepHeight() {
        if (Double.isNaN(originalStepHeight)) return;
        if (mc.player != null) {
            var attribute = mc.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
            if (attribute != null) attribute.setBaseValue(originalStepHeight);
        }
        originalStepHeight = Double.NaN;
    }

    private boolean keyPressed(int key) {
        if (key <= 0) return false;
        long handle = mc.getWindow().getHandle();
        if (key >= 1000) return GLFW.glfwGetMouseButton(handle, key - 1000) == GLFW.GLFW_PRESS;
        return GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
    }

    private String currentModelKey() {
        return switch (modelSetting.getValue()) {
            case "Supreme" -> SUPREME;
            case "Supreme Red" -> SUPREME_RED;
            case "Supreme Black" -> SUPREME_BLACK;
            case "Supreme Pink" -> SUPREME_PINK;
            case "Camokat Bag" -> BAG;
            case "Camokat M2" -> M2;
            case "Camokat Frame" -> FRAME;
            case "Camokat NoEngine" -> NO_ENGINE;
            default -> CAMOKAT;
        };
    }

    private KodekBikeModel getModel() {
        String key = currentModelKey();
        return models.computeIfAbsent(key,
                k -> new KodekBikeModel("/assets/white/models/kodek/" + k + ".bin.gz"));
    }

    private Identifier getTexture() {
        String key = currentModelKey();
        return Identifier.of("white", "textures/entity/kodek/" + key + ".png");
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!isEnabled() || mc.player == null || mc.world == null) return;
        if (mc.options.getPerspective() == Perspective.FIRST_PERSON && !firstPerson.getValue()) return;

        KodekBikeModel bike = getModel();
        if (!bike.isLoaded()) return;

        Vec3d pos = riding ? mc.player.getLerpedPos(event.getTickDelta()) : parkedPosition;
        if (pos == null) return;

        Vec3d cam = mc.getEntityRenderDispatcher().camera.getCameraPos();
        float turn = riding ? MathHelper.lerpAngleDegrees(event.getTickDelta(), previousYaw, yaw) : parkedYaw;
        float bikePitch = riding ? MathHelper.lerp(event.getTickDelta(), previousPitch, pitch) : 0f;
        float bikeRoll = riding ? MathHelper.lerp(event.getTickDelta(), previousRoll, roll) : 0f;
        float bikeSteer = riding ? (float) Math.toRadians(MathHelper.lerp(event.getTickDelta(), previousSteer, steer)) : 0f;
        float wheel = riding ? (float) Math.toRadians(wheelSpin) : 0f;

        int sampled = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(pos));
        int light = LightmapTextureManager.pack(
                Math.max(8, LightmapTextureManager.getBlockLightCoordinates(sampled)),
                Math.max(8, LightmapTextureManager.getSkyLightCoordinates(sampled)));

        MatrixStack matrices = event.getMatrixStack();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

        matrices.push();
        matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        VertexConsumer vc = immediate.getBuffer(RenderLayers.entityCutoutNoCull(getTexture()));
        bike.render(matrices, vc, light, OverlayTexture.DEFAULT_UV,
                bikePitch, turn, bikeRoll, bikeSteer, wheel);
        immediate.draw();
        matrices.pop();
    }
}