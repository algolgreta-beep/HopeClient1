package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

import java.util.ArrayList;
import java.util.List;

@ModuleInfo(
        name = "Bow Predict",
        desc = "Куда прилетит стрела и попадёт ли она во врага",
        category = Category.RENDER
)
public class BowPredict extends Module {

    public BooleanSetting bow = new BooleanSetting(this, "Лук", true);
    public BooleanSetting crossbow = new BooleanSetting(this, "Арбалет", true);
    public BooleanSetting trident = new BooleanSetting(this, "Трезубец", true);
    public BooleanSetting throughWalls = new BooleanSetting(this, "Сквозь стены", true);
    public BooleanSetting highlightTarget = new BooleanSetting(this, "Обводить цель", true);
    public SliderSetting lineWidth = new SliderSetting(this, "Толщина линии", 1.0F, 0.4F, 3.0F, 0.1F);
    public ColorSetting hitColor = new ColorSetting(this, "Цвет попадания", 0xFF3DFF6E);
    public ColorSetting missColor = new ColorSetting(this, "Цвет промаха", 0xFFFF4A4A);

    private static final int MAX_TICKS = 300;
    private static final double ARROW_GRAVITY = 0.05;
    private static final double AIR_DRAG = 0.99;
    private static final double WATER_DRAG_ARROW = 0.6;
    private static final double WATER_DRAG_TRIDENT = 0.99;

    private final BufferAllocator allocator = new BufferAllocator(1 << 17);

    private record Shot(List<Vec3d> points, Vec3d impact, Direction side, Entity hitEntity, boolean enemy) {}


    private List<Shot> collectShots(float partial) {
        List<Shot> shots = new ArrayList<>();
        if (mc.player == null || mc.world == null) return shots;

        ItemStack active = mc.player.isUsingItem() ? mc.player.getActiveItem() : ItemStack.EMPTY;

        if (bow.getValue() && active.isOf(Items.BOW)) {
            float pull = BowItem.getPullProgress((int) mc.player.getItemUseTime(partial));
            if (pull >= 0.1F) {
                addShot(shots, partial, pull * 3.0, 0.0F, ARROW_GRAVITY, AIR_DRAG, WATER_DRAG_ARROW);
            }
            return shots;
        }

        if (trident.getValue() && active.isOf(Items.TRIDENT)) {
            addShot(shots, partial, 2.5, 0.0F, ARROW_GRAVITY, AIR_DRAG, WATER_DRAG_TRIDENT);
            return shots;
        }

        if (crossbow.getValue()) {
            ItemStack stack = mc.player.getStackInHand(Hand.MAIN_HAND);
            if (!stack.isOf(Items.CROSSBOW) || !isCharged(stack)) {
                stack = mc.player.getStackInHand(Hand.OFF_HAND);
            }
            if (stack.isOf(Items.CROSSBOW) && isCharged(stack)) {
                ChargedProjectilesComponent charged = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
                List<ItemStack> projectiles = charged.getProjectiles();
                int count = projectiles.size();
                float step = count <= 1 ? 0.0F : 20.0F / (count - 1);
                float sign = 1.0F;
                for (int i = 0; i < count; i++) {
                    float angle = (count - 1) % 2 * step / 2.0F + sign * ((i + 1) / 2) * step;
                    sign = -sign;
                    if (projectiles.get(i).isOf(Items.FIREWORK_ROCKET)) {
                        addShot(shots, partial, 1.6, angle, 0.0, 1.0, 1.0);
                    } else {
                        addShot(shots, partial, 3.15, angle, ARROW_GRAVITY, AIR_DRAG, WATER_DRAG_ARROW);
                    }
                }
            }
        }
        return shots;
    }

    private static boolean isCharged(ItemStack stack) {
        ChargedProjectilesComponent charged = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
        return charged != null && !charged.isEmpty();
    }

    private void addShot(List<Shot> shots, float partial, double speed, float yawOffset,
                         double gravity, double airDrag, double waterDrag) {
        float yaw = mc.player.getYaw(partial);
        float pitch = mc.player.getPitch(partial);
        Vec3d look = Vec3d.fromPolar(pitch, yaw);
        if (yawOffset != 0.0F) {
            Vec3d up = Vec3d.fromPolar(pitch - 90.0F, yaw);
            look = rotateAround(look, up, (float) Math.toRadians(yawOffset));
        }
        Vec3d velocity = look.normalize().multiply(speed);
        Vec3d movement = mc.player.getMovement();
        velocity = velocity.add(movement.x, mc.player.isOnGround() ? 0.0 : movement.y, movement.z);

        Vec3d feet = mc.player.getLerpedPos(partial);
        Vec3d start = new Vec3d(feet.x, feet.y + mc.player.getStandingEyeHeight() - 0.1, feet.z);
        Shot shot = simulate(start, velocity, gravity, airDrag, waterDrag);
        if (shot != null) shots.add(shot);
    }

    private static Vec3d rotateAround(Vec3d v, Vec3d axis, float angle) {
        Vec3d k = axis.normalize();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return v.multiply(cos).add(k.crossProduct(v).multiply(sin)).add(k.multiply(k.dotProduct(v) * (1.0 - cos)));
    }


    private Shot simulate(Vec3d pos, Vec3d vel, double gravity, double airDrag, double waterDrag) {
        List<Vec3d> points = new ArrayList<>(96);
        points.add(pos);

        for (int tick = 0; tick < MAX_TICKS; tick++) {
            Vec3d next = pos.add(vel);

            HitResult blockHit = mc.world.raycast(new RaycastContext(
                    pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            Vec3d segmentEnd = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getPos() : next;

            Entity hitEntity = null;
            Vec3d entityImpact = null;
            double closest = Double.MAX_VALUE;
            Box sweep = new Box(pos, segmentEnd).expand(1.0);
            for (Entity entity : mc.world.getOtherEntities(mc.player, sweep,
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
                Vec3d clip = entity.getBoundingBox().expand(0.3).raycast(pos, segmentEnd).orElse(null);
                if (clip == null) continue;
                double dist = clip.squaredDistanceTo(pos);
                if (dist < closest) {
                    closest = dist;
                    hitEntity = entity;
                    entityImpact = clip;
                }
            }

            if (hitEntity != null) {
                points.add(entityImpact);
                return new Shot(points, entityImpact, null, hitEntity, isEnemy(hitEntity));
            }
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                points.add(segmentEnd);
                return new Shot(points, segmentEnd, ((BlockHitResult) blockHit).getSide(), null, false);
            }

            points.add(next);
            pos = next;
            boolean inWater = mc.world.getFluidState(net.minecraft.util.math.BlockPos.ofFloored(pos)).isIn(net.minecraft.registry.tag.FluidTags.WATER);
            vel = vel.multiply(inWater ? waterDrag : airDrag).subtract(0.0, gravity, 0.0);

            if (pos.y < mc.world.getBottomY() - 32) {
                return new Shot(points, null, null, null, false);
            }
        }
        return new Shot(points, null, null, null, false);
    }

    private static boolean isEnemy(Entity entity) {
        if (!(entity instanceof LivingEntity)) return false;
        if (entity instanceof PlayerEntity player) {
            try {
                return !Client.get().friendManager().isFriend(player.getName().getString());
            } catch (Exception ignored) {
                return true;
            }
        }
        return true;
    }


    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.player == null || mc.world == null) return;
        float partial = e.getTickDelta();
        List<Shot> shots = collectShots(partial);
        if (shots.isEmpty()) return;

        Matrix4f matrix = e.getMatrixStack().peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        RenderLayer layer = throughWalls.getValue() ? LAYER_NO_DEPTH : LAYER_DEPTH;

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        VertexConsumer buf = immediate.getBuffer(layer);

        for (Shot shot : shots) {
            int color = (shot.enemy ? hitColor.getValue() : missColor.getValue()) | 0xFF000000;
            drawTrajectory(buf, matrix, cam, shot.points, color);
            if (shot.impact != null) {
                if (shot.hitEntity != null) {
                    Vec3d dir = shot.points.size() >= 2
                            ? shot.points.get(shot.points.size() - 1).subtract(shot.points.get(shot.points.size() - 2))
                            : new Vec3d(0, 0, 1);
                    drawSquare(buf, matrix, cam, shot.impact, dir.normalize().multiply(-1), color, 0.35);
                    if (highlightTarget.getValue()) {
                        drawEntityBox(buf, matrix, cam, shot.hitEntity, partial, color);
                    }
                } else if (shot.side != null) {
                    Vec3d normal = new Vec3d(shot.side.getOffsetX(), shot.side.getOffsetY(), shot.side.getOffsetZ());
                    drawSquare(buf, matrix, cam, shot.impact.add(normal.multiply(0.01)), normal, color, 0.4);
                }
            }
        }
        immediate.draw(layer);
    }

    private void drawTrajectory(VertexConsumer buf, Matrix4f m, Vec3d cam, List<Vec3d> points, int color) {
        int n = points.size();
        if (n < 2) return;
        float base = 0.018F * lineWidth.getValue();
        for (int i = 0; i < n - 1; i++) {
            Vec3d a = points.get(i).subtract(cam);
            Vec3d b = points.get(i + 1).subtract(cam);
            Vec3d dir = b.subtract(a);
            if (dir.lengthSquared() < 1.0E-8) continue;
            Vec3d toCam = a.add(b).multiply(-0.5);
            Vec3d side = dir.crossProduct(toCam);
            if (side.lengthSquared() < 1.0E-10) continue;
            side = side.normalize();
            double widthA = base * Math.max(1.0, a.length() * 0.12);
            double widthB = base * Math.max(1.0, b.length() * 0.12);
            float fadeA = MathHelper.clamp(i / 3.0F, 0.0F, 1.0F);
            float fadeB = MathHelper.clamp((i + 1) / 3.0F, 0.0F, 1.0F);
            int coreA = withAlpha(color, 230 * fadeA);
            int coreB = withAlpha(color, 230 * fadeB);
            int glowA = withAlpha(color, 70 * fadeA);
            int glowB = withAlpha(color, 70 * fadeB);
            int clear = withAlpha(color, 0);
            quad(buf, m, a.add(side.multiply(-widthA)), b.add(side.multiply(-widthB)),
                    b.add(side.multiply(widthB)), a.add(side.multiply(widthA)), coreA, coreB, coreB, coreA);
            for (int s = -1; s <= 1; s += 2) {
                quad(buf, m, a.add(side.multiply(s * widthA)), b.add(side.multiply(s * widthB)),
                        b.add(side.multiply(s * widthB * 3.0)), a.add(side.multiply(s * widthA * 3.0)),
                        glowA, glowB, clear, clear);
            }
        }
    }

    private void drawSquare(VertexConsumer buf, Matrix4f m, Vec3d cam, Vec3d center, Vec3d normal, int color, double size) {
        Vec3d n = normal.lengthSquared() < 1.0E-6 ? new Vec3d(0, 1, 0) : normal.normalize();
        Vec3d ref = Math.abs(n.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d u = n.crossProduct(ref).normalize().multiply(size * 0.5);
        Vec3d v = n.crossProduct(u).normalize().multiply(size * 0.5);
        Vec3d c = center.subtract(cam);

        float pulse = 0.85F + 0.15F * MathHelper.sin((System.currentTimeMillis() % 1000L) / 1000.0F * MathHelper.TAU);
        u = u.multiply(pulse);
        v = v.multiply(pulse);

        Vec3d p0 = c.subtract(u).subtract(v), p1 = c.add(u).subtract(v), p2 = c.add(u).add(v), p3 = c.subtract(u).add(v);
        int fill = withAlpha(color, 70);
        quad(buf, m, p0, p1, p2, p3, fill, fill, fill, fill);

        double t = 0.16;
        Vec3d iu = u.multiply(1.0 - t * 2), iv = v.multiply(1.0 - t * 2);
        Vec3d q0 = c.subtract(iu).subtract(iv), q1 = c.add(iu).subtract(iv), q2 = c.add(iu).add(iv), q3 = c.subtract(iu).add(iv);
        int edge = withAlpha(color, 235);
        quad(buf, m, p0, p1, q1, q0, edge, edge, edge, edge);
        quad(buf, m, p1, p2, q2, q1, edge, edge, edge, edge);
        quad(buf, m, p2, p3, q3, q2, edge, edge, edge, edge);
        quad(buf, m, p3, p0, q0, q3, edge, edge, edge, edge);
    }

    private void drawEntityBox(VertexConsumer buf, Matrix4f m, Vec3d cam, Entity entity, float partial, int color) {
        Vec3d lerp = entity.getLerpedPos(partial);
        Box box = entity.getBoundingBox().offset(lerp.subtract(entity.getEntityPos())).expand(0.05).offset(cam.multiply(-1));
        int fill = withAlpha(color, 40);
        int edge = withAlpha(color, 200);
        Vec3d[] c = {
                new Vec3d(box.minX, box.minY, box.minZ), new Vec3d(box.maxX, box.minY, box.minZ),
                new Vec3d(box.maxX, box.minY, box.maxZ), new Vec3d(box.minX, box.minY, box.maxZ),
                new Vec3d(box.minX, box.maxY, box.minZ), new Vec3d(box.maxX, box.maxY, box.minZ),
                new Vec3d(box.maxX, box.maxY, box.maxZ), new Vec3d(box.minX, box.maxY, box.maxZ)
        };
        int[][] faces = {{0, 1, 2, 3}, {4, 7, 6, 5}, {0, 4, 5, 1}, {1, 5, 6, 2}, {2, 6, 7, 3}, {3, 7, 4, 0}};
        for (int[] f : faces) {
            quad(buf, m, c[f[0]], c[f[1]], c[f[2]], c[f[3]], fill, fill, fill, fill);
        }
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] ed : edges) {
            Vec3d a = c[ed[0]], b = c[ed[1]];
            Vec3d dir = b.subtract(a);
            Vec3d side = dir.crossProduct(a.add(b).multiply(-0.5));
            if (side.lengthSquared() < 1.0E-10) continue;
            side = side.normalize().multiply(0.012 * Math.max(1.0, a.length() * 0.1));
            quad(buf, m, a.subtract(side), b.subtract(side), b.add(side), a.add(side), edge, edge, edge, edge);
        }
    }

    private static void quad(VertexConsumer buf, Matrix4f m, Vec3d a, Vec3d b, Vec3d c, Vec3d d,
                             int ca, int cb, int cc, int cd) {
        buf.vertex(m, (float) a.x, (float) a.y, (float) a.z).color(ca);
        buf.vertex(m, (float) b.x, (float) b.y, (float) b.z).color(cb);
        buf.vertex(m, (float) c.x, (float) c.y, (float) c.z).color(cc);
        buf.vertex(m, (float) d.x, (float) d.y, (float) d.z).color(cd);
    }

    private static int withAlpha(int color, float alpha) {
        int a = MathHelper.clamp((int) alpha, 0, 255);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static final RenderPipeline PIPELINE_NO_DEPTH = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "bow_predict_no_depth"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderPipeline PIPELINE_DEPTH = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "bow_predict_depth"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer LAYER_NO_DEPTH = RenderLayer.of("bow_predict_no_depth",
            RenderSetup.builder(PIPELINE_NO_DEPTH).translucent().expectedBufferSize(1 << 16).build());

    private static final RenderLayer LAYER_DEPTH = RenderLayer.of("bow_predict_depth",
            RenderSetup.builder(PIPELINE_DEPTH).translucent().expectedBufferSize(1 << 16).build());
}
