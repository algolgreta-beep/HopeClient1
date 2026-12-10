package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.theme.ThemeColor;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.shader.BlockGlowRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@ModuleInfo(name = "BlockOverlay", desc = "Светящийся каркас выбранного блока", category = Category.RENDER)
public class BlockOverlay extends Module {
    private static final int MAX_EDGES = 96;
    private static final int MAX_FACE_BOXES = 24;
    private static final double SNAP_DISTANCE = 12.0;
    private static final float SHOW_SECONDS = 0.16F;
    private static final float HIDE_SECONDS = 0.24F;
    private static final float SHAPE_FADE_SECONDS = 0.18F;

    private static BlockOverlay instance;

    private final BooleanSetting themeColor = new BooleanSetting(this, "Цвет темы", true);
    private final ColorSetting color = new ColorSetting(this, "Цвет", 0xFF528BEE).setVisible(() -> !themeColor.getValue());
    private final SliderSetting glowSize = new SliderSetting(this, "Размер ореола", 0.3F, 0.08F, 0.6F, 0.01F);
    private final SliderSetting glowIntensity = new SliderSetting(this, "Яркость ореола", 1.0F, 0.2F, 2.0F, 0.05F);
    private final SliderSetting coreSize = new SliderSetting(this, "Толщина линии", 0.03F, 0.005F, 0.1F, 0.005F);
    private final SliderSetting coreWhiteness = new SliderSetting(this, "Белизна линии", 0.72F, 0F, 1F, 0.02F);
    private final SliderSetting fill = new SliderSetting(this, "Заливка", 0.1F, 0F, 0.6F, 0.01F);
    private final BooleanSetting shine = new BooleanSetting(this, "Блик", true);
    private final SliderSetting pulse = new SliderSetting(this, "Пульс", 0.25F, 0F, 1F, 0.05F);
    private final SliderSetting speed = new SliderSetting(this, "Скорость", 1F, 0.1F, 3F, 0.1F);
    private final SliderSetting smoothness = new SliderSetting(this, "Плавность", 3.5F, 1F, 8F, 0.25F);
    private final SliderSetting bounce = new SliderSetting(this, "Пружинистость", 0.35F, 0F, 1F, 0.05F);
    private final BooleanSetting hideVanilla = new BooleanSetting(this, "Скрыть обводку", true);

    private final Spring[] envelope = new Spring[6];
    private final Tween visibility = new Tween(0F);
    private final Tween shapeFade = new Tween(1F);
    private final long startMillis = System.currentTimeMillis();
    private Shape shape;
    private Shape previousShape;
    private VoxelShape cachedVoxel;
    private Shape cachedShape;
    private long lastFrameNanos;
    private boolean hasTarget;

    public BlockOverlay() {
        instance = this;
        for (int i = 0; i < envelope.length; i++) envelope[i] = new Spring();
    }

    public static BlockOverlay getInstance() {
        return instance;
    }

    public boolean shouldHideVanillaOutline() {
        return isEnabled() && hideVanilla.getValue() && hasTarget;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        reset();
    }

    @EventHandler
    public void render(EventRender3D event) {
        if (mc.player == null || mc.world == null) {
            reset();
            return;
        }
        float delta = frameDelta();
        Target target = crosshairTarget();
        hasTarget = target != null;
        if (target != null) updateTarget(target);

        float goal = target != null ? 1F : 0F;
        if (visibility.to != goal) visibility.run(goal, target != null ? SHOW_SECONDS : HIDE_SECONDS);
        visibility.update(delta);
        shapeFade.update(delta);
        if (shape == null) return;

        float shown = Math.clamp(visibility.get(), 0F, 1F);
        if (shown <= 0.01F) {
            if (target == null) {
                shape = null;
                previousShape = null;
            }
            return;
        }

        float frequency = 9F / smoothness.getValue();
        float damping = 1F - 0.6F * bounce.getValue();
        for (Spring spring : envelope) spring.step(delta, frequency, damping);

        Box bounds = envelopeBounds();
        if (!finite(bounds)) {
            reset();
            return;
        }
        draw(event, bounds, shown);
    }

    private void draw(EventRender3D event, Box bounds, float shown) {
        int accent = themeColor.getValue() ? ThemeColor.getVisualColor() : color.getValue();
        int core = lerpColor(accent, 0xFFFFFFFF, coreWhiteness.getValue());
        int halo = lerpColor(accent, 0xFFFFFFFF, 0.06F);
        float halfWidth = glowSize.getValue() * (0.55F + 0.45F * shown);
        float pop = 0.88F + 0.12F * shown;
        float time = (System.currentTimeMillis() - startMillis) / 1000F * speed.getValue();
        float fade = Math.clamp(shapeFade.get(), 0F, 1F);
        boolean crossFading = previousShape != null && fade < 0.999F;

        BlockGlowRenderer.begin(halfWidth);
        if (crossFading) drawShape(previousShape, bounds, pop, shown * (1F - fade));
        drawShape(shape, bounds, pop, crossFading ? shown * fade : shown);
        BlockGlowRenderer.end(
                new BlockGlowRenderer.BlockGlowParameters(core, halo, 1F, glowIntensity.getValue(), coreSize.getValue(),
                        halfWidth * 0.38F, time, shine.getValue() ? 1F : 0F, 1F, pulse.getValue(), fill.getValue()),
                bounds, RenderUtil.Render3D.lastProjMat, event.getMatrixStack().peek().getPositionMatrix());
        if (!crossFading) previousShape = null;
    }

    private void drawShape(Shape target, Box bounds, float pop, float alpha) {
        double cx = (bounds.minX + bounds.maxX) * 0.5, cy = (bounds.minY + bounds.maxY) * 0.5, cz = (bounds.minZ + bounds.maxZ) * 0.5;
        double sx = bounds.getLengthX(), sy = bounds.getLengthY(), sz = bounds.getLengthZ();
        for (Segment e : target.edges) {
            BlockGlowRenderer.edge(
                    cx + (bounds.minX + e.x1 * sx - cx) * pop, cy + (bounds.minY + e.y1 * sy - cy) * pop, cz + (bounds.minZ + e.z1 * sz - cz) * pop,
                    cx + (bounds.minX + e.x2 * sx - cx) * pop, cy + (bounds.minY + e.y2 * sy - cy) * pop, cz + (bounds.minZ + e.z2 * sz - cz) * pop,
                    alpha);
        }
        if (fill.getValue() <= 0.001F) return;
        for (Box f : target.faces) {
            Box box = new Box(
                    cx + (bounds.minX + f.minX * sx - cx) * pop, cy + (bounds.minY + f.minY * sy - cy) * pop, cz + (bounds.minZ + f.minZ * sz - cz) * pop,
                    cx + (bounds.minX + f.maxX * sx - cx) * pop, cy + (bounds.minY + f.maxY * sy - cy) * pop, cz + (bounds.minZ + f.maxZ * sz - cz) * pop
            ).expand(0.004);
            BlockGlowRenderer.fill(box, alpha);
        }
    }

    private Target crosshairTarget() {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        if (ignored(state)) return null;
        VoxelShape voxel = state.getOutlineShape(mc.world, pos);
        if (voxel.isEmpty()) voxel = state.getCollisionShape(mc.world, pos);
        if (voxel.isEmpty()) voxel = VoxelShapes.fullCube();
        Box bounds = voxel.getBoundingBox();
        if (!finite(bounds)) return null;
        if (voxel != cachedVoxel || cachedShape == null) {
            cachedVoxel = voxel;
            cachedShape = Shape.of(voxel, bounds);
        }
        return new Target(cachedShape, bounds.offset(pos));
    }

    private void updateTarget(Target target) {
        Box box = target.bounds;
        Box current = envelopeBounds();
        boolean snap = shape == null || visibility.get() < 0.05F
                || current.getCenter().distanceTo(box.getCenter()) > SNAP_DISTANCE;
        if (snap) {
            envelope[0].snap(box.minX); envelope[1].snap(box.minY); envelope[2].snap(box.minZ);
            envelope[3].snap(box.maxX); envelope[4].snap(box.maxY); envelope[5].snap(box.maxZ);
            shape = target.shape;
            previousShape = null;
            shapeFade.set(1F);
            return;
        }
        if (!target.shape.equals(shape)) {
            previousShape = shape;
            shape = target.shape;
            shapeFade.set(0F);
            shapeFade.run(1F, SHAPE_FADE_SECONDS);
        }
        envelope[0].target = box.minX; envelope[1].target = box.minY; envelope[2].target = box.minZ;
        envelope[3].target = box.maxX; envelope[4].target = box.maxY; envelope[5].target = box.maxZ;
    }

    private Box envelopeBounds() {
        return new Box(
                Math.min(envelope[0].value, envelope[3].value), Math.min(envelope[1].value, envelope[4].value), Math.min(envelope[2].value, envelope[5].value),
                Math.max(envelope[0].value, envelope[3].value), Math.max(envelope[1].value, envelope[4].value), Math.max(envelope[2].value, envelope[5].value));
    }

    private float frameDelta() {
        long now = System.nanoTime();
        float delta = lastFrameNanos == 0L ? 1F / 60F : (now - lastFrameNanos) / 1.0E9F;
        lastFrameNanos = now;
        return Math.clamp(Float.isFinite(delta) ? delta : 1F / 60F, 0F, 0.1F);
    }

    private void reset() {
        shape = null;
        previousShape = null;
        hasTarget = false;
        lastFrameNanos = 0L;
        visibility.set(0F);
        shapeFade.set(1F);
        for (Spring spring : envelope) spring.snap(0.0);
    }

    private static boolean ignored(BlockState state) {
        return state.isAir() || state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.FERN)
                || state.isOf(Blocks.LARGE_FERN) || state.isOf(Blocks.SEAGRASS) || state.isOf(Blocks.TALL_SEAGRASS);
    }

    private static boolean finite(Box b) {
        return b != null && Double.isFinite(b.minX) && Double.isFinite(b.minY) && Double.isFinite(b.minZ)
                && Double.isFinite(b.maxX) && Double.isFinite(b.maxY) && Double.isFinite(b.maxZ)
                && b.getLengthX() <= 4.0 && b.getLengthY() <= 4.0 && b.getLengthZ() <= 4.0;
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.clamp(t, 0F, 1F);
        int aa = a >>> 24, ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
        int ba = b >>> 24, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16
                | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    private static final class Tween {
        float from, to, value, duration, elapsed;

        Tween(float start) { set(start); }

        void set(float v) { from = to = value = v; duration = 0F; elapsed = 0F; }

        void run(float target, float seconds) {
            from = value; to = target; duration = Math.max(seconds, 1.0E-3F); elapsed = 0F;
        }

        void update(float delta) {
            if (value == to) return;
            elapsed += delta;
            float t = Math.min(1F, elapsed / duration);
            float eased = 1F - (1F - t) * (1F - t) * (1F - t);
            value = t >= 1F ? to : from + (to - from) * eased;
        }

        float get() { return value; }
    }

    private static final class Spring {
        private static final double SUB_STEP = 1.0 / 240.0;
        double value, velocity, target;

        void snap(double position) {
            value = target = position;
            velocity = 0.0;
        }

        void step(float delta, float frequencyHz, float damping) {
            if (delta <= 0F) return;
            double omega = Math.PI * 2 * frequencyHz;
            int steps = (int) Math.min(32.0, Math.max(1.0, Math.ceil(delta / SUB_STEP)));
            double h = (double) delta / steps;
            for (int i = 0; i < steps; i++) {
                double acc = -omega * omega * (value - target) - 2.0 * damping * omega * velocity;
                velocity += acc * h;
                value += velocity * h;
            }
            if (Math.abs(value - target) < 1.0E-5 && Math.abs(velocity) < 1.0E-4) {
                value = target;
                velocity = 0.0;
            }
        }
    }

    private record Target(Shape shape, Box bounds) {
    }

    private record Segment(double x1, double y1, double z1, double x2, double y2, double z2) {
        static final Comparator<Segment> ORDER = Comparator.comparingDouble(Segment::x1).thenComparingDouble(Segment::y1)
                .thenComparingDouble(Segment::z1).thenComparingDouble(Segment::x2).thenComparingDouble(Segment::y2).thenComparingDouble(Segment::z2);

        static Segment canonical(double x1, double y1, double z1, double x2, double y2, double z2) {
            boolean swap = x1 > x2 || x1 == x2 && (y1 > y2 || y1 == y2 && z1 > z2);
            return swap ? new Segment(x2, y2, z2, x1, y1, z1) : new Segment(x1, y1, z1, x2, y2, z2);
        }
    }

    private record Shape(List<Segment> edges, List<Box> faces) {
        private static final Comparator<Box> FACE_ORDER = Comparator.<Box>comparingDouble(b -> b.minX).thenComparingDouble(b -> b.minY)
                .thenComparingDouble(b -> b.minZ).thenComparingDouble(b -> b.maxX).thenComparingDouble(b -> b.maxY).thenComparingDouble(b -> b.maxZ);
        private static final Shape UNIT_CUBE = of(VoxelShapes.fullCube(), VoxelShapes.fullCube().getBoundingBox());

        static Shape of(VoxelShape voxel, Box bounds) {
            List<Segment> edges = new ArrayList<>();
            voxel.forEachEdge((x1, y1, z1, x2, y2, z2) -> {
                if (edges.size() <= MAX_EDGES) {
                    edges.add(Segment.canonical(
                            norm(x1, bounds.minX, bounds.getLengthX()), norm(y1, bounds.minY, bounds.getLengthY()), norm(z1, bounds.minZ, bounds.getLengthZ()),
                            norm(x2, bounds.minX, bounds.getLengthX()), norm(y2, bounds.minY, bounds.getLengthY()), norm(z2, bounds.minZ, bounds.getLengthZ())));
                }
            });
            List<Box> boxes = voxel.getBoundingBoxes();
            if (edges.isEmpty() || edges.size() > MAX_EDGES || boxes.isEmpty() || boxes.size() > MAX_FACE_BOXES) {
                return UNIT_CUBE != null ? UNIT_CUBE : new Shape(List.copyOf(edges), List.of());
            }
            List<Box> faces = new ArrayList<>(boxes.size());
            for (Box b : boxes) {
                faces.add(new Box(
                        norm(b.minX, bounds.minX, bounds.getLengthX()), norm(b.minY, bounds.minY, bounds.getLengthY()), norm(b.minZ, bounds.minZ, bounds.getLengthZ()),
                        norm(b.maxX, bounds.minX, bounds.getLengthX()), norm(b.maxY, bounds.minY, bounds.getLengthY()), norm(b.maxZ, bounds.minZ, bounds.getLengthZ())));
            }
            edges.sort(Segment.ORDER);
            faces.sort(FACE_ORDER);
            return new Shape(List.copyOf(edges), List.copyOf(faces));
        }

        private static double norm(double value, double min, double size) {
            double n = size < 1.0E-9 ? 0.0 : (value - min) / size;
            return Math.round(n / 1.0E-6) * 1.0E-6;
        }
    }
}
