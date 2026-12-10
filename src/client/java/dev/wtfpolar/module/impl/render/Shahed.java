package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.manager.event_impl.AttackEvent;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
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
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

@ModuleInfo(
        name = "Shahed",
        desc = "Шахед прилетает на место убийства и взрывается",
        category = Category.RENDER
)
public class Shahed extends Module implements ModulePreview {

    public ButtonSetting previewButton = PreviewSettings.button(this);

    public SliderSetting flightTime = new SliderSetting(this, "Время полёта", 4.5F, 2.0F, 8.0F, 0.1F);
    public SliderSetting explosionScale = new SliderSetting(this, "Размер взрыва", 1.0F, 0.5F, 2.0F, 0.05F);
    public BooleanSetting victimWaits = new BooleanSetting(this, "Жертва ждёт шахед", true);
    public BooleanSetting victimFlies = new BooleanSetting(this, "Отбросить жертву", true).setVisible(() -> victimWaits.getValue());
    public BooleanSetting engineSound = new BooleanSetting(this, "Звук мотора", true);
    public BooleanSetting blastSound = new BooleanSetting(this, "Звук взрыва", true);
    public SliderSetting volume = new SliderSetting(this, "Громкость", 1.0F, 0.2F, 2.0F, 0.05F)
            .setVisible(() -> engineSound.getValue() || blastSound.getValue());

    private final PreviewSettings previewSettings = PreviewSettings.of(this, 6F, 0F, 3F);

    private static final SoundEvent ENGINE_SOUND = SoundEvent.of(Identifier.of("client", "shahed_engine"));
    private static final byte DEATH_STATUS = 3;
    private static final long KILL_WINDOW_MS = 6500L;
    private static final long DUPLICATE_WINDOW_MS = 1500L;
    private static final float GHOST_FLY_TIME = 1.4F;

    private final BufferAllocator allocator = new BufferAllocator(1 << 18);

    private LivingEntity lastTarget;
    private Vec3d lastPoint;
    private int lastTargetId = -1;
    private long lastAttackTime;
    private int lastSpawnedId = -1;
    private long lastSpawnTime;
    private int nextGhostId = -7_000_000;


    @Override
    protected void onDisable() {
        clearState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        strikes.clear();
        lastTarget = null;
        lastPoint = null;
        lastTargetId = -1;
        lastSpawnedId = -1;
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
    public void previewSpawn(PreviewContext ctx) {
        LivingEntity target = ctx.dummy();
        Vec3d pos = target != null ? target.getEntityPos() : ctx.anchor();
        strikes.add(newStrike(pos));
    }

    @Override
    public void previewStop() {
        clearState();
    }


    @EventHandler
    public void onAttack(AttackEvent e) {
        if (!(e.getTarget() instanceof LivingEntity living) || living == mc.player) return;
        lastTarget = living;
        lastTargetId = living.getId();
        lastAttackTime = System.currentTimeMillis();
        lastPoint = living.getEntityPos();
    }

    @EventHandler
    public void onPacket(EventPacket e) {
        if (!(e.getPacket() instanceof EntityStatusS2CPacket packet)) return;
        if (packet.getStatus() != DEATH_STATUS || mc.world == null) return;
        Entity entity = packet.getEntity(mc.world);
        if (entity instanceof LivingEntity living) {
            trySpawn(living, false);
        }
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (lastTarget == null) return;
        if (System.currentTimeMillis() - lastAttackTime > KILL_WINDOW_MS) {
            lastTarget = null;
            lastPoint = null;
            return;
        }
        if (!lastTarget.isAlive() || lastTarget.isRemoved() || lastTarget.getHealth() <= 0.0F) {
            trySpawn(lastTarget, true);
        }
    }

    private void trySpawn(LivingEntity entity, boolean allowCachedPoint) {
        long now = System.currentTimeMillis();
        if (entity.getId() != lastTargetId || now - lastAttackTime > KILL_WINDOW_MS) return;
        if (lastSpawnedId == entity.getId() && now - lastSpawnTime < DUPLICATE_WINDOW_MS) return;

        Vec3d pos = allowCachedPoint && lastPoint != null ? lastPoint : entity.getEntityPos();
        ShahedStrike strike = newStrike(pos);
        if (victimWaits.getValue()) {
            strike.ghost = createGhost(entity);
        }
        strikes.add(strike);

        lastSpawnedId = entity.getId();
        lastSpawnTime = now;
        lastTarget = null;
        lastPoint = null;
    }

    private ShahedStrike newStrike(Vec3d pos) {
        ShahedStrike strike = new ShahedStrike(pos, explosionScale.getValue(), flightTime.getValue());
        if (engineSound.getValue()) {
            mc.getSoundManager().play(new EngineSound(strike));
        }
        return strike;
    }


    private LivingEntity createGhost(LivingEntity source) {
        if (mc.world == null) return null;
        try {
            LivingEntity ghost;
            if (source instanceof PlayerEntity player) {
                ghost = new OtherClientPlayerEntity(mc.world, player.getGameProfile());
            } else {
                Entity created = source.getType().create(mc.world, SpawnReason.LOAD);
                if (!(created instanceof LivingEntity living)) return null;
                ghost = living;
            }
            ghost.setId(nextGhostId--);
            ghost.setUuid(UUID.randomUUID());
            ghost.refreshPositionAndAngles(source.getX(), source.getY(), source.getZ(), source.getYaw(), 0.0F);
            ghost.setHeadYaw(source.getHeadYaw());
            ghost.setBodyYaw(source.bodyYaw);
            if (ghost instanceof MobEntity ghostMob && source instanceof MobEntity sourceMob) {
                ghostMob.setBaby(sourceMob.isBaby());
            }
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ghost.equipStack(slot, source.getEquippedStack(slot).copy());
            }
            ghost.setHealth(ghost.getMaxHealth());
            mc.world.addEntity(ghost);

            source.setInvisible(true);
            source.setPosition(source.getX(), source.getY() - 512.0, source.getZ());
            return ghost;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void updateGhost(ShahedStrike strike, float age) {
        LivingEntity ghost = strike.ghost;
        if (ghost == null) return;

        if (!strike.exploded) {
            Vec3d drone = strike.dronePos(age);
            double dx = drone.x - ghost.getX();
            double dy = drone.y - ghost.getEyeY();
            double dz = drone.z - ghost.getZ();
            float targetYaw = (float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            float targetPitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0 / Math.PI));
            float yaw = ghost.getYaw() + MathHelper.wrapDegrees(targetYaw - ghost.getYaw()) * 0.12F;
            float pitch = ghost.getPitch() + (targetPitch - ghost.getPitch()) * 0.12F;
            setGhostPose(ghost, ghost.getX(), ghost.getY(), ghost.getZ(), yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
            return;
        }

        if (!strike.ghostLaunched) {
            removeGhost(strike);
            return;
        }

        float t = age - strike.flight;
        if (t >= GHOST_FLY_TIME) {
            strike.vanishPos = ghost.getEntityPos().add(0.0, ghost.getHeight() * 0.5, 0.0);
            strike.vanishAt = age;
            removeGhost(strike);
            return;
        }
        double px = strike.x + strike.ghostVx * t;
        double py = strike.y + strike.ghostVy * t - 0.5 * 22.0 * t * t;
        double pz = strike.z + strike.ghostVz * t;
        py = Math.max(py, strike.y - 2.0);
        float yaw = ghost.getYaw() + strike.ghostSpin * 0.016F;
        setGhostPose(ghost, px, py, pz, yaw, MathHelper.clamp(-60.0F + t * 160.0F, -90.0F, 90.0F));
    }

    private static void setGhostPose(LivingEntity ghost, double x, double y, double z, float yaw, float pitch) {
        ghost.setPosition(x, y, z);
        ghost.lastX = x;
        ghost.lastY = y;
        ghost.lastZ = z;
        ghost.lastRenderX = x;
        ghost.lastRenderY = y;
        ghost.lastRenderZ = z;
        ghost.setYaw(yaw);
        ghost.lastYaw = yaw;
        ghost.setPitch(pitch);
        ghost.lastPitch = pitch;
        ghost.setHeadYaw(yaw);
        ghost.lastHeadYaw = yaw;
        ghost.setBodyYaw(yaw);
        ghost.lastBodyYaw = yaw;
        ghost.setVelocity(Vec3d.ZERO);
    }

    private void removeGhost(ShahedStrike strike) {
        if (strike.ghost == null) return;
        if (mc.world != null) {
            mc.world.removeEntity(strike.ghost.getId(), Entity.RemovalReason.DISCARDED);
        }
        strike.ghost = null;
    }

    private void onExplode(ShahedStrike strike) {
        if (blastSound.getValue() && mc.world != null) {
            mc.world.playSoundClient(strike.x, strike.y, strike.z,
                    SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS,
                    2.5F * volume.getValue(), 0.7F + (float) Math.random() * 0.12F, false);
        }
        LivingEntity ghost = strike.ghost;
        if (ghost == null) return;
        if (!victimFlies.getValue()) {
            removeGhost(strike);
            return;
        }
        Vec3d before = strike.dronePos(strike.flight - 0.25F);
        double dx = strike.x - before.x;
        double dz = strike.z - before.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4) { dx = 1.0; dz = 0.0; len = 1.0; }
        double angle = Math.atan2(dz, dx) + (Math.random() - 0.5) * 0.9;
        double speed = 11.0 + Math.random() * 5.0;
        strike.ghostVx = Math.cos(angle) * speed;
        strike.ghostVz = Math.sin(angle) * speed;
        strike.ghostVy = 12.0 + Math.random() * 4.0;
        strike.ghostSpin = (Math.random() < 0.5 ? -1.0F : 1.0F) * (900.0F + (float) Math.random() * 500.0F);
        strike.ghostLaunched = true;
    }

    private void drawVanish(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                            ShahedStrike strike, float age) {
        if (strike.vanishPos == null || strike.vanishAt < 0.0F) return;
        float t = age - strike.vanishAt;
        if (t > 0.8F) return;
        float k = t / 0.8F;
        for (int i = 0; i < 7; i++) {
            float a = i / 7.0F * MathHelper.TAU;
            double px = strike.vanishPos.x + MathHelper.cos(a) * 0.5 * k;
            double py = strike.vanishPos.y + MathHelper.sin(a * 2.0F) * 0.25 * k + k * 0.4;
            double pz = strike.vanishPos.z + MathHelper.sin(a) * 0.5 * k;
            drawSprite(buf, mat, cam, right, up, px, py, pz, 0.45F + k * 0.9F, 90, 85, 80, (int) (190 * (1.0F - k)));
        }
    }

    private void clearState() {
        for (ShahedStrike strike : strikes) {
            removeGhost(strike);
        }
        strikes.clear();
        lastTarget = null;
        lastPoint = null;
        lastTargetId = -1;
        lastSpawnedId = -1;
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.player == null || mc.world == null) return;
        renderStrikes(e);
    }


    private final class EngineSound extends MovingSoundInstance {
        private final ShahedStrike strike;

        EngineSound(ShahedStrike strike) {
            super(ENGINE_SOUND, SoundCategory.PLAYERS, SoundInstance.createRandom());
            this.strike = strike;
            this.repeat = true;
            this.repeatDelay = 0;
            this.volume = 0.01F;
            this.pitch = 0.95F;
            Vec3d p = strike.dronePos(0.0F);
            this.x = p.x;
            this.y = p.y;
            this.z = p.z;
        }

        @Override
        public void tick() {
            if (strike.exploded || !strikes.contains(strike) || !isEnabled()) {
                setDone();
                return;
            }
            float age = strike.age();
            Vec3d p = strike.dronePos(age);
            this.x = p.x;
            this.y = p.y;
            this.z = p.z;
            float k = MathHelper.clamp(age / strike.flight, 0.0F, 1.0F);
            this.volume = (0.45F + 0.75F * k) * Shahed.this.volume.getValue();
            this.pitch = 0.95F + 0.18F * k * k;
        }

        @Override
        public boolean shouldAlwaysPlay() {
            return true;
        }
    }

    private static float smooth(float t) {
        t = MathHelper.clamp(t, 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    private static void drawRing(VertexConsumer buf, Matrix4f mat, float x, float y, float z,
                                 float radius, float width, int r, int g, int b, int alpha) {
        if (alpha <= 0 || radius <= width) return;
        int segments = 64;
        for (int i = 0; i < segments; i++) {
            float a0 = i / (float) segments * MathHelper.TAU;
            float a1 = (i + 1) / (float) segments * MathHelper.TAU;
            float x0 = MathHelper.cos(a0), z0 = MathHelper.sin(a0);
            float x1 = MathHelper.cos(a1), z1 = MathHelper.sin(a1);
            buf.vertex(mat, x + x0 * (radius - width), y, z + z0 * (radius - width)).color(r, g, b, 0);
            buf.vertex(mat, x + x0 * radius, y, z + z0 * radius).color(r, g, b, alpha);
            buf.vertex(mat, x + x1 * radius, y, z + z1 * radius).color(r, g, b, alpha);
            buf.vertex(mat, x + x1 * (radius - width), y, z + z1 * (radius - width)).color(r, g, b, 0);
        }
    }

    private static final float STRIKE_BLAST = 8.0F;
    private static final float CRATER_FADE = 2.0F;
    private static final float GRAVITY = 16.0F;

    private final List<ShahedStrike> strikes = new ArrayList<>();

    private static final class Puff {
        float ox, oy, oz;
        float vx, vy, vz;
        float size0, size1;
        float life;
        float delay;
        int shade;
    }

    private static final class Debris {
        float vx, vy, vz;
        float size;
        float spin;
        float life;
        int color;
    }

    private static final class ShahedStrike {
        final double x, y, z;
        final float scale;
        final float flight;
        final long start;
        LivingEntity ghost;
        double ghostVx, ghostVy, ghostVz;
        float ghostSpin;
        boolean ghostLaunched;
        Vec3d vanishPos;
        float vanishAt = -1.0F;
        final double fromX, fromY, fromZ;
        final double ctrlX, ctrlY, ctrlZ;
        boolean exploded;
        final List<Puff> fire = new ArrayList<>();
        final List<Puff> column = new ArrayList<>();
        final List<Puff> embers = new ArrayList<>();
        final List<float[]> craterSpots = new ArrayList<>();
        final List<Puff> smoke = new ArrayList<>();
        final List<Puff> dust = new ArrayList<>();
        final List<Puff> sparks = new ArrayList<>();
        final List<Debris> debris = new ArrayList<>();

        ShahedStrike(Vec3d pos, float scale, float flight) {
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.scale = scale;
            this.flight = flight;
            this.start = System.currentTimeMillis();

            java.util.Random random = new java.util.Random(this.start ^ Double.doubleToLongBits(x * 31 + z));
            double angle = random.nextDouble() * Math.PI * 2.0;
            double dirX = Math.cos(angle);
            double dirZ = Math.sin(angle);
            this.fromX = x + dirX * 40.0;
            this.fromY = y + 36.0;
            this.fromZ = z + dirZ * 40.0;
            this.ctrlX = x + dirX * 17.0;
            this.ctrlY = y + 27.0;
            this.ctrlZ = z + dirZ * 17.0;

            for (int i = 0; i < 26; i++) {
                Puff p = new Puff();
                p.ox = gauss(random) * 0.9F; p.oy = Math.abs(gauss(random)) * 0.9F + 0.4F; p.oz = gauss(random) * 0.9F;
                p.vx = p.ox * 1.8F; p.vy = 1.6F + random.nextFloat() * 2.2F; p.vz = p.oz * 1.8F;
                p.size0 = 0.7F + random.nextFloat() * 0.5F; p.size1 = 2.2F + random.nextFloat() * 1.4F;
                p.life = 0.75F + random.nextFloat() * 0.5F; p.delay = random.nextFloat() * 0.15F;
                fire.add(p);
            }
            for (int i = 0; i < 20; i++) {
                Puff p = new Puff();
                p.ox = gauss(random) * 0.5F; p.oy = 0.6F + i * 0.12F; p.oz = gauss(random) * 0.5F;
                p.vx = gauss(random) * 0.6F; p.vy = 3.0F + random.nextFloat() * 3.0F; p.vz = gauss(random) * 0.6F;
                p.size0 = 0.9F + random.nextFloat() * 0.5F; p.size1 = 2.6F + random.nextFloat() * 1.6F;
                p.life = 3.8F + random.nextFloat() * 1.6F; p.delay = 0.1F + i * 0.06F;
                p.shade = 28 + random.nextInt(26);
                column.add(p);
            }
            for (int i = 0; i < 7; i++) {
                Puff p = new Puff();
                float a = random.nextFloat() * 6.2831F;
                float r = 0.6F + random.nextFloat() * 1.6F;
                p.ox = (float) Math.cos(a) * r; p.oy = 0.15F; p.oz = (float) Math.sin(a) * r;
                p.size0 = 0.18F + random.nextFloat() * 0.18F;
                p.life = 3.5F + random.nextFloat() * 3.0F; p.delay = 0.4F + random.nextFloat() * 0.6F;
                p.vx = random.nextFloat() * 10.0F;
                embers.add(p);
            }
            for (int i = 0; i < 18; i++) {
                float a = random.nextFloat() * 6.2831F;
                float r = (float) Math.sqrt(random.nextFloat()) * 2.4F;
                craterSpots.add(new float[]{(float) Math.cos(a) * r, (float) Math.sin(a) * r, 0.08F + random.nextFloat() * 0.22F});
            }
            for (int i = 0; i < 30; i++) {
                Puff p = new Puff();
                float a = random.nextFloat() * 6.2831F;
                float r = random.nextFloat() * 1.3F;
                p.ox = (float) Math.cos(a) * r; p.oy = 0.2F + random.nextFloat() * 1.4F; p.oz = (float) Math.sin(a) * r;
                p.vx = p.ox * (0.6F + random.nextFloat() * 0.6F); p.vy = 0.8F + random.nextFloat() * 1.6F; p.vz = p.oz * (0.6F + random.nextFloat() * 0.6F);
                p.size0 = 0.9F + random.nextFloat() * 0.6F; p.size1 = 2.8F + random.nextFloat() * 2.0F;
                p.life = 2.3F + random.nextFloat() * 1.0F; p.delay = 0.05F + random.nextFloat() * 0.2F;
                p.shade = 55 + random.nextInt(50);
                smoke.add(p);
            }
            for (int i = 0; i < 14; i++) {
                Puff p = new Puff();
                float a = i / 14.0F * 6.2831F + random.nextFloat() * 0.3F;
                p.ox = (float) Math.cos(a) * 0.6F; p.oy = 0.25F; p.oz = (float) Math.sin(a) * 0.6F;
                float speed = 4.5F + random.nextFloat() * 2.0F;
                p.vx = (float) Math.cos(a) * speed; p.vy = 0.15F; p.vz = (float) Math.sin(a) * speed;
                p.size0 = 0.6F; p.size1 = 2.2F + random.nextFloat();
                p.life = 1.6F + random.nextFloat() * 0.6F; p.delay = 0.02F;
                p.shade = 120 + random.nextInt(40);
                dust.add(p);
            }
            for (int i = 0; i < 36; i++) {
                Puff p = new Puff();
                float yaw = random.nextFloat() * 6.2831F;
                float pitch = 0.15F + random.nextFloat() * 1.3F;
                float speed = 7.0F + random.nextFloat() * 9.0F;
                p.vx = (float) (Math.cos(yaw) * Math.cos(pitch)) * speed;
                p.vy = (float) Math.sin(pitch) * speed;
                p.vz = (float) (Math.sin(yaw) * Math.cos(pitch)) * speed;
                p.oy = 0.4F;
                p.size0 = 0.06F + random.nextFloat() * 0.06F;
                p.life = 0.5F + random.nextFloat() * 0.6F;
                sparks.add(p);
            }
            for (int i = 0; i < 24; i++) {
                Debris d = new Debris();
                float yaw = random.nextFloat() * 6.2831F;
                float pitch = 0.4F + random.nextFloat() * 1.0F;
                float speed = 5.0F + random.nextFloat() * 7.0F;
                d.vx = (float) (Math.cos(yaw) * Math.cos(pitch)) * speed;
                d.vy = (float) Math.sin(pitch) * speed;
                d.vz = (float) (Math.sin(yaw) * Math.cos(pitch)) * speed;
                d.size = 0.06F + random.nextFloat() * 0.12F;
                d.spin = (random.nextFloat() - 0.5F) * 20.0F;
                d.life = 5.0F + random.nextFloat() * 2.0F;
                int[] palette = {0xFF2B2622, 0xFF3D352E, 0xFF5A4A3A, 0xFF6B6F73, 0xFF1C1C1C};
                d.color = palette[random.nextInt(palette.length)];
                debris.add(d);
            }
        }

        private static float gauss(java.util.Random random) {
            return (float) Math.max(-2.0, Math.min(2.0, random.nextGaussian())) * 0.5F;
        }

        float age() {
            return (System.currentTimeMillis() - start) / 1000.0F;
        }

        Vec3d dronePos(float t) {
            float s = MathHelper.clamp(t / flight, 0.0F, 1.0F);
            s = 0.78F * s + 0.22F * s * s;
            double u = 1.0 - s;
            return new Vec3d(
                    u * u * fromX + 2 * u * s * ctrlX + s * s * x,
                    u * u * fromY + 2 * u * s * ctrlY + s * s * (y + 0.3),
                    u * u * fromZ + 2 * u * s * ctrlZ + s * s * z
            );
        }
    }

    private void renderStrikes(EventRender3D e) {
        if (strikes.isEmpty()) return;

        MatrixStack matrices = e.getMatrixStack();
        Matrix4f mat = matrices.peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        Vector3f camRight = camRot.transform(new Vector3f(1.0F, 0.0F, 0.0F));
        Vector3f camUp = camRot.transform(new Vector3f(0.0F, 1.0F, 0.0F));

        Iterator<ShahedStrike> it = strikes.iterator();
        while (it.hasNext()) {
            ShahedStrike strike = it.next();
            float age = strike.age();
            if (age > strike.flight + STRIKE_BLAST) {
                removeGhost(strike);
                it.remove();
                continue;
            }
            if (!strike.exploded && age >= strike.flight) {
                strike.exploded = true;
                onExplode(strike);
            }
            updateGhost(strike, age);
        }
        if (strikes.isEmpty()) return;

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

        VertexConsumer solid = immediate.getBuffer(SOLID_LAYER);
        for (ShahedStrike strike : strikes) {
            float age = strike.age();
            if (age < strike.flight) {
                drawDrone(solid, mat, cam, strike, age);
            } else {
                drawDebris(solid, mat, cam, strike, age - strike.flight);
            }
        }
        immediate.draw(SOLID_LAYER);

        VertexConsumer smokeBuf = immediate.getBuffer(SMOKE_LAYER);
        for (ShahedStrike strike : strikes) {
            float age = strike.age();
            if (age < strike.flight) {
                drawTrail(smokeBuf, mat, cam, camRight, camUp, strike, age);
            } else {
                drawCrater(smokeBuf, mat, cam, strike, age - strike.flight);
                drawSmoke(smokeBuf, mat, cam, camRight, camUp, strike, age - strike.flight);
                drawColumnAndTrails(smokeBuf, mat, cam, camRight, camUp, strike, age - strike.flight);
                drawVanish(smokeBuf, mat, cam, camRight, camUp, strike, age);
            }
        }
        immediate.draw(SMOKE_LAYER);

        VertexConsumer glow = immediate.getBuffer(BEAM_LAYER);
        for (ShahedStrike strike : strikes) {
            float age = strike.age();
            if (age < strike.flight) {
                Vec3d p = strike.dronePos(age);
                Vec3d prev = strike.dronePos(Math.max(0.0F, age - 0.03F));
                Vec3d dir = p.subtract(prev);
                if (dir.lengthSquared() > 1.0E-6) {
                    dir = dir.normalize();
                    Vec3d engine = p.subtract(dir.multiply(1.4 * strike.scale));
                    float flicker = 0.7F + 0.3F * MathHelper.sin(age * 60.0F);
                    drawSprite(glow, mat, cam, camRight, camUp, engine.x, engine.y, engine.z,
                            0.35F * strike.scale * flicker, 255, 170, 60, (int) (160 * flicker));
                }
            } else {
                drawFire(glow, mat, cam, camRight, camUp, strike, age - strike.flight);
                drawEmbers(glow, mat, cam, camRight, camUp, strike, age - strike.flight);
            }
        }
        immediate.draw(BEAM_LAYER);
    }


    private void drawDrone(VertexConsumer buf, Matrix4f mat, Vec3d cam, ShahedStrike strike, float age) {
        Vec3d pos = strike.dronePos(age);
        Vec3d prev = strike.dronePos(Math.max(0.0F, age - 0.02F));
        Vec3d fwdD = pos.subtract(prev);
        if (fwdD.lengthSquared() < 1.0E-8) {
            fwdD = strike.dronePos(age + 0.02F).subtract(pos);
        }
        Vector3f fwd = new Vector3f((float) fwdD.x, (float) fwdD.y, (float) fwdD.z).normalize();
        Vector3f right = new Vector3f(fwd).cross(0.0F, 1.0F, 0.0F);
        if (right.lengthSquared() < 1.0E-6F) right.set(1.0F, 0.0F, 0.0F);
        right.normalize();
        Vector3f up = new Vector3f(right).cross(fwd).normalize();

        float s = 1.35F;
        Vector3f origin = new Vector3f((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z));
        DroneFrame f = new DroneFrame(origin, right, up, fwd, s);

        int body = 0xFF4A4E52;
        int bodyDark = 0xFF2E3134;
        int wing = 0xFF3C4044;
        int wingDark = 0xFF25282B;

        float w = 0.14F;
        float zBack = -1.25F;
        float zFront = 1.05F;
        box(buf, mat, f, -w, -w, zBack, w, w, zFront, body, bodyDark);
        Vector3f tip = f.p(0.0F, 0.0F, 1.55F);
        Vector3f a = f.p(-w, -w, zFront), b = f.p(w, -w, zFront), c = f.p(w, w, zFront), d = f.p(-w, w, zFront);
        tri(buf, mat, a, b, tip, bodyDark);
        tri(buf, mat, b, c, tip, body);
        tri(buf, mat, c, d, tip, body);
        tri(buf, mat, d, a, tip, bodyDark);

        for (int side = -1; side <= 1; side += 2) {
            Vector3f root1 = f.p(side * w, 0.0F, 0.75F);
            Vector3f tip1 = f.p(side * 1.25F, 0.0F, -0.95F);
            Vector3f tip2 = f.p(side * 1.25F, 0.0F, -1.25F);
            Vector3f root2 = f.p(side * w, 0.0F, -1.25F);
            quad(buf, mat, root1, tip1, tip2, root2, wing);
            Vector3f k1 = f.p(side * 1.25F, -0.18F, -0.98F);
            Vector3f k2 = f.p(side * 1.25F, 0.34F, -1.12F);
            Vector3f k3 = f.p(side * 1.25F, 0.34F, -1.28F);
            Vector3f k4 = f.p(side * 1.25F, -0.18F, -1.28F);
            quad(buf, mat, k1, k2, k3, k4, wingDark);
        }

        float spin = age * 90.0F;
        for (int blade = 0; blade < 2; blade++) {
            float ang = spin + blade * (float) Math.PI;
            float cx = MathHelper.cos(ang) * 0.42F;
            float cy = MathHelper.sin(ang) * 0.42F;
            float px = -MathHelper.sin(ang) * 0.05F;
            float py = MathHelper.cos(ang) * 0.05F;
            Vector3f h1 = f.p(px, py, zBack - 0.05F);
            Vector3f h2 = f.p(-px, -py, zBack - 0.05F);
            Vector3f t1 = f.p(cx - px, cy - py, zBack - 0.05F);
            Vector3f t2 = f.p(cx + px, cy + py, zBack - 0.05F);
            quad(buf, mat, h1, t2, t1, h2, 0xFF2A2A2A);
        }
    }

    private record DroneFrame(Vector3f origin, Vector3f right, Vector3f up, Vector3f fwd, float scale) {
        Vector3f p(float x, float y, float z) {
            return new Vector3f(origin)
                    .add(new Vector3f(right).mul(x * scale))
                    .add(new Vector3f(up).mul(y * scale))
                    .add(new Vector3f(fwd).mul(z * scale));
        }
    }

    private static void box(VertexConsumer buf, Matrix4f mat, DroneFrame f,
                            float x0, float y0, float z0, float x1, float y1, float z1, int light, int dark) {
        Vector3f p000 = f.p(x0, y0, z0), p100 = f.p(x1, y0, z0), p110 = f.p(x1, y1, z0), p010 = f.p(x0, y1, z0);
        Vector3f p001 = f.p(x0, y0, z1), p101 = f.p(x1, y0, z1), p111 = f.p(x1, y1, z1), p011 = f.p(x0, y1, z1);
        quad(buf, mat, p010, p110, p111, p011, light);
        quad(buf, mat, p000, p001, p101, p100, dark);
        quad(buf, mat, p100, p101, p111, p110, light);
        quad(buf, mat, p000, p010, p011, p001, dark);
        quad(buf, mat, p000, p100, p110, p010, dark);
        quad(buf, mat, p001, p011, p111, p101, light);
    }

    private static void quad(VertexConsumer buf, Matrix4f mat, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {
        buf.vertex(mat, a.x, a.y, a.z).color(color);
        buf.vertex(mat, b.x, b.y, b.z).color(color);
        buf.vertex(mat, c.x, c.y, c.z).color(color);
        buf.vertex(mat, d.x, d.y, d.z).color(color);
    }

    private static void tri(VertexConsumer buf, Matrix4f mat, Vector3f a, Vector3f b, Vector3f c, int color) {
        quad(buf, mat, a, b, c, c, color);
    }


    private void drawTrail(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                           ShahedStrike strike, float age) {
        for (int i = 1; i <= 14; i++) {
            float t = age - i * 0.045F;
            if (t < 0.0F) break;
            Vec3d p = strike.dronePos(t);
            float fade = 1.0F - i / 15.0F;
            drawSprite(buf, mat, cam, right, up, p.x, p.y, p.z, (0.18F + i * 0.035F) * strike.scale,
                    150, 150, 150, (int) (70 * fade));
        }
    }

    private void drawSmoke(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                           ShahedStrike strike, float t) {
        float sc = strike.scale;
        for (Puff p : strike.dust) {
            float lt = t - p.delay;
            if (lt <= 0.0F || lt > p.life) continue;
            float k = lt / p.life;
            float slow = 1.0F - (float) Math.exp(-lt * 2.2F);
            double px = strike.x + (p.ox + p.vx * slow / 2.2F) * sc;
            double py = strike.y + p.oy * sc + lt * 0.25F;
            double pz = strike.z + (p.oz + p.vz * slow / 2.2F) * sc;
            float size = (p.size0 + (p.size1 - p.size0) * smooth(k)) * sc;
            int alpha = (int) (110 * (1.0F - k) * smooth(Math.min(1.0F, lt * 6.0F)));
            drawSprite(buf, mat, cam, right, up, px, py, pz, size, p.shade, p.shade - 10, p.shade - 22, alpha);
        }
        for (Puff p : strike.smoke) {
            float lt = t - p.delay;
            if (lt <= 0.0F || lt > p.life) continue;
            float k = lt / p.life;
            float slow = 1.0F - (float) Math.exp(-lt * 1.4F);
            double px = strike.x + (p.ox + p.vx * slow) * sc;
            double py = strike.y + (p.oy + p.vy * slow) * sc + lt * 0.55F;
            double pz = strike.z + (p.oz + p.vz * slow) * sc;
            float size = (p.size0 + (p.size1 - p.size0) * smooth(Math.min(1.0F, k * 1.4F))) * sc;
            float hot = MathHelper.clamp(1.0F - lt / 0.55F, 0.0F, 1.0F);
            int r = (int) (p.shade + (230 - p.shade) * hot);
            int g = (int) (p.shade - 8 + (120 - p.shade) * hot);
            int b = (int) (p.shade - 18 + (40 - p.shade) * hot);
            int alpha = (int) (200 * (1.0F - smooth(k)) * smooth(Math.min(1.0F, lt * 8.0F)));
            drawSprite(buf, mat, cam, right, up, px, py, pz, size,
                    MathHelper.clamp(r, 0, 255), MathHelper.clamp(g, 0, 255), MathHelper.clamp(b, 0, 255), alpha);
        }
    }

    private void drawFire(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                          ShahedStrike strike, float t) {
        float sc = strike.scale;
        float x = (float) (strike.x - cam.x);
        float y = (float) (strike.y - cam.y);
        float z = (float) (strike.z - cam.z);

        if (t < 0.3F) {
            float k = t / 0.3F;
            drawSprite(buf, mat, cam, right, up, strike.x, strike.y + 0.8 * sc, strike.z,
                    (2.5F + 3.5F * k) * sc, 255, 240, 200, (int) (255 * (1.0F - k)));
        }

        for (Puff p : strike.fire) {
            float lt = t - p.delay;
            if (lt <= 0.0F || lt > p.life) continue;
            float k = lt / p.life;
            double px = strike.x + (p.ox + p.vx * lt * 0.5F) * sc;
            double py = strike.y + (p.oy + p.vy * lt) * sc;
            double pz = strike.z + (p.oz + p.vz * lt * 0.5F) * sc;
            float size = (p.size0 + (p.size1 - p.size0) * smooth(k)) * sc;
            int r = 255;
            int g = (int) (200 - 140 * k);
            int b = (int) (90 - 85 * k);
            int alpha = (int) (240 * (1.0F - k * k));
            drawSprite(buf, mat, cam, right, up, px, py, pz, size, r, Math.max(0, g), Math.max(0, b), alpha);
        }

        for (Puff p : strike.sparks) {
            if (t > p.life) continue;
            float k = t / p.life;
            double px = strike.x + p.vx * t * sc * 0.6F;
            double py = strike.y + (p.oy + (p.vy * t - 0.5F * GRAVITY * t * t)) * sc * 0.6F;
            double pz = strike.z + p.vz * t * sc * 0.6F;
            if (py < strike.y) continue;
            drawSprite(buf, mat, cam, right, up, px, py, pz, p.size0 * sc * 1.5F, 255, 200, 90, (int) (255 * (1.0F - k)));
        }

        if (t < 0.7F) {
            float k = t / 0.7F;
            float radius = (0.5F + 7.5F * smooth(k)) * sc;
            int alpha = (int) (170 * (1.0F - k));
            drawRing(buf, mat, x, y + 0.06F, z, radius, (0.25F + 0.6F * k) * sc, 255, 190, 120, alpha);
        }
    }


    private void drawCrater(VertexConsumer buf, Matrix4f mat, Vec3d cam, ShahedStrike strike, float t) {
        float appear = smooth(Math.min(1.0F, t * 4.0F));
        float fade = t > STRIKE_BLAST - CRATER_FADE ? Math.max(0.0F, (STRIKE_BLAST - t) / CRATER_FADE) : 1.0F;
        float a = appear * fade;
        if (a <= 0.01F) return;
        float sc = strike.scale;
        float x = (float) (strike.x - cam.x);
        float y = (float) (strike.y - cam.y) + 0.03F;
        float z = (float) (strike.z - cam.z);
        float radius = 2.6F * sc;
        int segments = 40;
        for (int i = 0; i < segments; i++) {
            float a0 = i / (float) segments * MathHelper.TAU;
            float a1 = (i + 1) / (float) segments * MathHelper.TAU;
            float wob0 = 1.0F + 0.08F * MathHelper.sin(a0 * 5.0F + (float) strike.x);
            float wob1 = 1.0F + 0.08F * MathHelper.sin(a1 * 5.0F + (float) strike.x);
            float c0 = MathHelper.cos(a0), s0 = MathHelper.sin(a0);
            float c1 = MathHelper.cos(a1), s1 = MathHelper.sin(a1);
            float rIn0 = radius * 0.78F * wob0, rIn1 = radius * 0.78F * wob1;
            float rOut0 = radius * wob0, rOut1 = radius * wob1;
            float rEdge0 = radius * 1.25F * wob0, rEdge1 = radius * 1.25F * wob1;
            int core = (int) (235 * a);
            buf.vertex(mat, x, y, z).color(62, 42, 28, core);
            buf.vertex(mat, x + c0 * rIn0, y, z + s0 * rIn0).color(88, 60, 38, core);
            buf.vertex(mat, x + c1 * rIn1, y, z + s1 * rIn1).color(88, 60, 38, core);
            buf.vertex(mat, x, y, z).color(62, 42, 28, core);
            buf.vertex(mat, x + c0 * rIn0, y + 0.002F, z + s0 * rIn0).color(88, 60, 38, core);
            buf.vertex(mat, x + c0 * rOut0, y + 0.002F, z + s0 * rOut0).color(128, 92, 58, core);
            buf.vertex(mat, x + c1 * rOut1, y + 0.002F, z + s1 * rOut1).color(128, 92, 58, core);
            buf.vertex(mat, x + c1 * rIn1, y + 0.002F, z + s1 * rIn1).color(88, 60, 38, core);
            buf.vertex(mat, x + c0 * rOut0, y + 0.001F, z + s0 * rOut0).color(128, 92, 58, core);
            buf.vertex(mat, x + c0 * rEdge0, y + 0.001F, z + s0 * rEdge0).color(110, 80, 50, 0);
            buf.vertex(mat, x + c1 * rEdge1, y + 0.001F, z + s1 * rEdge1).color(110, 80, 50, 0);
            buf.vertex(mat, x + c1 * rOut1, y + 0.001F, z + s1 * rOut1).color(128, 92, 58, core);
        }
        for (float[] spot : strike.craterSpots) {
            float sx = x + spot[0] * sc, sz = z + spot[1] * sc, sr = spot[2] * sc;
            int sa = (int) (200 * a);
            for (int i = 0; i < 8; i++) {
                float a0 = i / 8.0F * MathHelper.TAU, a1 = (i + 1) / 8.0F * MathHelper.TAU;
                buf.vertex(mat, sx, y + 0.004F, sz).color(30, 24, 20, sa);
                buf.vertex(mat, sx + MathHelper.cos(a0) * sr, y + 0.004F, sz + MathHelper.sin(a0) * sr).color(30, 24, 20, 0);
                buf.vertex(mat, sx + MathHelper.cos(a1) * sr, y + 0.004F, sz + MathHelper.sin(a1) * sr).color(30, 24, 20, 0);
                buf.vertex(mat, sx, y + 0.004F, sz).color(30, 24, 20, sa);
            }
        }
    }

    private void drawColumnAndTrails(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                                     ShahedStrike strike, float t) {
        float sc = strike.scale;
        for (Puff p : strike.column) {
            float lt = t - p.delay;
            if (lt <= 0.0F || lt > p.life) continue;
            float k = lt / p.life;
            float rise = p.vy * (1.0F - (float) Math.exp(-lt * 0.55F)) / 0.55F;
            double px = strike.x + (p.ox + p.vx * lt) * sc;
            double py = strike.y + (p.oy + rise) * sc;
            double pz = strike.z + (p.oz + p.vz * lt) * sc;
            float size = (p.size0 + (p.size1 - p.size0) * smooth(Math.min(1.0F, k * 1.3F))) * sc;
            float hot = MathHelper.clamp(1.0F - lt / 0.7F, 0.0F, 1.0F);
            int r = (int) (p.shade + 8 + (200 - p.shade) * hot);
            int g = (int) (p.shade + (90 - p.shade) * hot);
            int b = (int) (p.shade - 6 + (30 - p.shade) * hot);
            int alpha = (int) (215 * (1.0F - smooth(k)) * smooth(Math.min(1.0F, lt * 5.0F)));
            drawSprite(buf, mat, cam, right, up, px, py, pz, size,
                    MathHelper.clamp(r, 0, 255), MathHelper.clamp(g, 0, 255), MathHelper.clamp(b, 0, 255), alpha);
        }
        for (Debris d : strike.debris) {
            float tLand = (d.vy + (float) Math.sqrt(d.vy * d.vy + 2.0F * GRAVITY * 0.4F)) / GRAVITY;
            if (t > tLand + 0.6F) continue;
            for (int i = 1; i <= 6; i++) {
                float tt = t - i * 0.05F;
                if (tt <= 0.0F || tt > tLand) continue;
                double px = strike.x + d.vx * tt * sc * 0.7F;
                double py = strike.y + Math.max(0.0F, 0.4F + d.vy * tt - 0.5F * GRAVITY * tt * tt) * sc * 0.7F;
                double pz = strike.z + d.vz * tt * sc * 0.7F;
                float fade = (1.0F - i / 7.0F) * MathHelper.clamp(1.0F - (t - tLand) / 0.6F, 0.0F, 1.0F);
                drawSprite(buf, mat, cam, right, up, px, py, pz, (0.12F + i * 0.05F) * sc,
                        70, 62, 56, (int) (150 * fade));
            }
        }
    }

    private void drawEmbers(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                            ShahedStrike strike, float t) {
        float sc = strike.scale;
        for (Puff p : strike.embers) {
            float lt = t - p.delay;
            if (lt <= 0.0F || lt > p.life) continue;
            float k = lt / p.life;
            float flicker = 0.65F + 0.35F * MathHelper.sin(lt * 18.0F + p.vx);
            float size = p.size0 * sc * flicker * (1.0F - k * 0.6F);
            int alpha = (int) (220 * (1.0F - k) * smooth(Math.min(1.0F, lt * 4.0F)));
            double px = strike.x + p.ox * sc;
            double py = strike.y + (p.oy + size * 0.6F);
            double pz = strike.z + p.oz * sc;
            drawSprite(buf, mat, cam, right, up, px, py, pz, size, 255, 150, 50, alpha);
            drawSprite(buf, mat, cam, right, up, px, py + size * 0.7F, pz, size * 0.6F, 255, 210, 120, (int) (alpha * 0.7F));
        }
    }

    private void drawDebris(VertexConsumer buf, Matrix4f mat, Vec3d cam, ShahedStrike strike, float t) {
        float sc = strike.scale;
        for (Debris d : strike.debris) {
            if (t > d.life) continue;
            float tLand = (d.vy + (float) Math.sqrt(d.vy * d.vy + 2.0F * GRAVITY * 0.4F)) / GRAVITY;
            float tt = Math.min(t, tLand);
            double px = strike.x + d.vx * tt * sc * 0.7F;
            double py = strike.y + Math.max(0.0F, 0.4F + d.vy * tt - 0.5F * GRAVITY * tt * tt) * sc * 0.7F;
            double pz = strike.z + d.vz * tt * sc * 0.7F;
            float fade = t > d.life - 0.5F ? (d.life - t) / 0.5F : 1.0F;
            float size = d.size * sc * fade;
            if (size <= 0.005F) continue;

            Vector3f origin = new Vector3f((float) (px - cam.x), (float) (py - cam.y + size), (float) (pz - cam.z));
            float ang = d.spin * tt;
            Vector3f r = new Vector3f(MathHelper.cos(ang), 0.0F, MathHelper.sin(ang));
            Vector3f u = new Vector3f(-MathHelper.sin(ang) * MathHelper.sin(ang * 0.7F), MathHelper.cos(ang * 0.7F), MathHelper.cos(ang) * MathHelper.sin(ang * 0.7F)).normalize();
            Vector3f fw = new Vector3f(r).cross(u).normalize();
            DroneFrame frame = new DroneFrame(origin, r, u, fw, size);
            int dark = 0xFF000000 | ((((d.color >> 16) & 0xFF) * 3 / 4) << 16) | ((((d.color >> 8) & 0xFF) * 3 / 4) << 8) | ((d.color & 0xFF) * 3 / 4);
            box(buf, mat, frame, -1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F, d.color, dark);
        }
    }

    private static void drawSprite(VertexConsumer buf, Matrix4f mat, Vec3d cam, Vector3f right, Vector3f up,
                                   double wx, double wy, double wz, float radius, int r, int g, int b, int alpha) {
        if (alpha <= 2 || radius <= 0.005F) return;
        alpha = Math.min(255, alpha);
        float x = (float) (wx - cam.x);
        float y = (float) (wy - cam.y);
        float z = (float) (wz - cam.z);
        int segments = 14;
        for (int i = 0; i < segments; i++) {
            float a0 = i / (float) segments * MathHelper.TAU;
            float a1 = (i + 1) / (float) segments * MathHelper.TAU;
            float c0 = MathHelper.cos(a0) * radius, s0 = MathHelper.sin(a0) * radius;
            float c1 = MathHelper.cos(a1) * radius, s1 = MathHelper.sin(a1) * radius;
            buf.vertex(mat, x, y, z).color(r, g, b, alpha);
            buf.vertex(mat, x + right.x * c0 + up.x * s0, y + right.y * c0 + up.y * s0, z + right.z * c0 + up.z * s0).color(r, g, b, 0);
            buf.vertex(mat, x + right.x * c1 + up.x * s1, y + right.y * c1 + up.y * s1, z + right.z * c1 + up.z * s1).color(r, g, b, 0);
            buf.vertex(mat, x, y, z).color(r, g, b, alpha);
        }
    }

    private static final RenderPipeline SOLID_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "shahed_solid"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(true)
                    .build()
    );

    private static final RenderLayer SOLID_LAYER = RenderLayer.of(
            "shahed_solid",
            RenderSetup.builder(SOLID_PIPELINE).expectedBufferSize(1 << 15).build()
    );

    private static final RenderPipeline SMOKE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "shahed_smoke"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer SMOKE_LAYER = RenderLayer.of(
            "shahed_smoke",
            RenderSetup.builder(SMOKE_PIPELINE).translucent().expectedBufferSize(1 << 16).build()
    );

    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "shahed_glow"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer BEAM_LAYER = RenderLayer.of(
            "shahed_glow",
            RenderSetup.builder(GLOW_PIPELINE).expectedBufferSize(1 << 15).build()
    );
}
