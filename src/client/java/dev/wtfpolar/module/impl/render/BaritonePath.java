package dev.wtfpolar.module.impl.render;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.calc.IPath;
import baritone.api.pathing.path.IPathExecutor;
import baritone.api.utils.BetterBlockPos;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.math.ChatUtils;

@ModuleInfo(
        name = "BaritonePath",
        desc = "Неоновая линия текущего пути Baritone",
        category = Category.RENDER,
        autoEnabled = true
)
public class BaritonePath extends Module {

    public final ColorSetting pathColor = new ColorSetting(this, "Цвет пути", 0xFF35D6FF);
    public final ColorSetting goalColor = new ColorSetting(this, "Цвет цели", 0xFFFF4FD8);
    public final BooleanSetting showGoal = new BooleanSetting(this, "Показывать цель", true);
    public final BooleanSetting ignoreDepth = new BooleanSetting(this, "Сквозь стены", true);
    public final BooleanSetting flow = new BooleanSetting(this, "Бегущий свет", true);
    public final SliderSetting thickness = new SliderSetting(this, "Толщина", 2f, 1f, 5f, 1f);
    public final SliderSetting alpha = new SliderSetting(this, "Прозрачность", 1f, 0.1f, 1f, 0.05f);
    public final SliderSetting goalSize = new SliderSetting(this, "Размер цели", 0.5f, 0.1f, 2f, 0.05f)
            .setVisible(showGoal::getValue);
    public final BooleanSetting debug = new BooleanSetting(this, "Отладка в чат", false);

    private static final double PATH_Y = 0.2;
    private static final double STEP = 0.25;
    private static final int MAX_POINTS = 4000;
    private static final int GLOW_EVERY = 3;

    private static final Identifier GLOW_BALL = Identifier.of("client", "textures/visuals/particles_1.png");
    private static final Identifier GLOW_CORE = Identifier.of("client", "textures/visuals/particles_2.png");

    private static final RenderPipeline SPRITE_DEPTH = sprite("depth", DepthTestFunction.LEQUAL_DEPTH_TEST);
    private static final RenderPipeline SPRITE_NO_DEPTH = sprite("no_depth", DepthTestFunction.NO_DEPTH_TEST);
    private static final RenderPipeline STRIP_DEPTH = strip("depth", DepthTestFunction.LEQUAL_DEPTH_TEST);
    private static final RenderPipeline STRIP_NO_DEPTH = strip("no_depth", DepthTestFunction.NO_DEPTH_TEST);

    private static final RenderLayer BALL_DEPTH = spriteLayer("ball_depth", SPRITE_DEPTH, GLOW_BALL);
    private static final RenderLayer BALL_NO_DEPTH = spriteLayer("ball_no_depth", SPRITE_NO_DEPTH, GLOW_BALL);
    private static final RenderLayer CORE_DEPTH = spriteLayer("core_depth", SPRITE_DEPTH, GLOW_CORE);
    private static final RenderLayer CORE_NO_DEPTH = spriteLayer("core_no_depth", SPRITE_NO_DEPTH, GLOW_CORE);
    private static final RenderLayer TUBE_DEPTH = RenderLayer.of("baritone_tube_depth",
            RenderSetup.builder(STRIP_DEPTH).expectedBufferSize(1 << 16).build());
    private static final RenderLayer TUBE_NO_DEPTH = RenderLayer.of("baritone_tube_no_depth",
            RenderSetup.builder(STRIP_NO_DEPTH).expectedBufferSize(1 << 16).build());

    private static RenderPipeline sprite(String name, DepthTestFunction depth) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/baritone_path/sprite_" + name))
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                .withCull(false)
                .withDepthTestFunction(depth)
                .withDepthWrite(false)
                .withBlend(BlendFunction.LIGHTNING)
                .build());
    }

    private static RenderPipeline strip(String name, DepthTestFunction depth) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/baritone_path/strip_" + name))
                .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                .withCull(false)
                .withDepthTestFunction(depth)
                .withDepthWrite(false)
                .withBlend(BlendFunction.LIGHTNING)
                .build());
    }

    private static RenderLayer spriteLayer(String name, RenderPipeline pipeline, Identifier texture) {
        return RenderLayer.of("baritone_" + name,
                RenderSetup.builder(pipeline)
                        .texture("Sampler0", texture)
                        .translucent()
                        .expectedBufferSize(1 << 16)
                        .build());
    }

    private final BufferAllocator allocator = new BufferAllocator(1 << 20);
    private final Vector3f camRight = new Vector3f();
    private final Vector3f camUp = new Vector3f();

    private Object lastPathRef;
    private boolean noPathReported;
    private boolean errorReported;

    @Override
    protected void onEnable() {
        errorReported = false;
        noPathReported = false;
        lastPathRef = null;
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        try {
            renderPath(e);
        } catch (Throwable t) {
            if (!errorReported) {
                errorReported = true;
                ChatUtils.addChatMessage("§c[BaritonePath] ошибка рендера: " + t);
            }
        }
    }

    private void renderPath(EventRender3D e) {
        if (mc.player == null || mc.world == null) return;

        IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
        if (baritone == null) return;

        IPath path;
        int startIndex;
        IPathExecutor executor = baritone.getPathingBehavior().getCurrent();
        if (executor != null && executor.getPath() != null) {
            path = executor.getPath();
            startIndex = Math.max(0, executor.getPosition());
        } else {
            path = baritone.getPathingBehavior().getPath().orElse(null);
            startIndex = 0;
        }
        if (path == null) {
            if (debug.getValue() && !noPathReported) {
                noPathReported = true;
                ChatUtils.addChatMessage("§e[BaritonePath] пути baritone нет (бот не идёт?)");
            }
            lastPathRef = null;
            return;
        }
        noPathReported = false;
        if (debug.getValue() && lastPathRef != path) {
            lastPathRef = path;
            ChatUtils.addChatMessage("§b[BaritonePath] путь получен, точек: " + path.positions().size());
        }

        List<BetterBlockPos> positions = path.positions();
        if (positions == null || positions.size() < 2) return;
        int alpha255 = (int) (alpha.getValue() * 255);
        if (alpha255 <= 0) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        camRot.transform(camRight.set(1, 0, 0));
        camRot.transform(camUp.set(0, 1, 0));
        Matrix4f mat = e.getMatrixStack().peek().getPositionMatrix();
        float time = (float) (mc.world.getTime() + e.getTickDelta());

        int from = Math.min(startIndex, positions.size() - 1);
        List<double[]> pts = resample(positions, from, STEP, MAX_POINTS);
        if (pts.size() < 2) return;
        float[] pulse = pulses(pts, time);

        int color = pathColor.getValue();
        int gcolor = goalColor.getValue();
        float a = alpha255 / 255f;
        float t = thickness.getValue();
        boolean noDepth = ignoreDepth.getValue();
        BetterBlockPos dest = positions.get(positions.size() - 1);
        double gx = dest.getX() + 0.5, gy = dest.getY() + PATH_Y, gz = dest.getZ() + 0.5;
        double orbY = dest.getY() + 1.5 + Math.sin(time * 0.08f) * 0.35;
        float orbSize = goalSize.getValue() * 2.4f;

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);

        VertexConsumer ball = immediate.getBuffer(noDepth ? BALL_NO_DEPTH : BALL_DEPTH);
        float ballSize = 0.42f + t * 0.08f;
        for (int i = 0; i < pts.size(); i += GLOW_EVERY) {
            double[] p = pts.get(i);
            sprite(ball, mat, cam, p[0], p[1], p[2], ballSize, color, a * 0.45f * pulse[i]);
        }
        if (showGoal.getValue()) {
            sprite(ball, mat, cam, gx, orbY, gz, orbSize * 1.35f, gcolor, a * 0.35f);
        }

        VertexConsumer core = immediate.getBuffer(noDepth ? CORE_NO_DEPTH : CORE_DEPTH);
        float coreSize = 0.14f + t * 0.03f;
        for (int i = 0; i < pts.size(); i += GLOW_EVERY) {
            double[] p = pts.get(i);
            sprite(core, mat, cam, p[0], p[1], p[2], coreSize, color, a * 0.85f * pulse[i]);
        }
        if (showGoal.getValue()) {
            sprite(core, mat, cam, gx, orbY, gz, orbSize, gcolor, a * 0.9f);
        }

        VertexConsumer tube = immediate.getBuffer(noDepth ? TUBE_NO_DEPTH : TUBE_DEPTH);
        strip(tube, mat, cam, pts, pulse, 0.05f + t * 0.035f, color, a * 0.22f);
        strip(tube, mat, cam, pts, pulse, 0.012f + t * 0.008f, color, a * 0.95f);
        strip(tube, mat, cam, pts, pulse, 0.006f + t * 0.003f, 0xFFFFFFFF, a * 0.55f);
        if (showGoal.getValue()) {
            float ringR = Math.max(0.45f, goalSize.getValue() * 0.9f);
            List<double[]> ring = new ArrayList<>(49);
            for (int i = 0; i <= 48; i++) {
                double ang = Math.PI * 2.0 * i / 48;
                ring.add(new double[]{gx + Math.cos(ang) * ringR, gy - PATH_Y + 0.03, gz + Math.sin(ang) * ringR});
            }
            float[] flat = new float[ring.size()];
            java.util.Arrays.fill(flat, 1f);
            strip(tube, mat, cam, ring, flat, 0.06f, gcolor, a * 0.3f);
            strip(tube, mat, cam, ring, flat, 0.018f, gcolor, a * 0.9f);
        }

        immediate.draw();
    }

    private float[] pulses(List<double[]> pts, float time) {
        float[] out = new float[pts.size()];
        boolean on = flow.getValue();
        for (int i = 0; i < out.length; i++) {
            if (!on) {
                out[i] = 1f;
                continue;
            }
            double d = i * STEP;
            float w = (float) Math.sin(d * 0.9 - time * 0.35);
            out[i] = 0.55f + 0.45f * Math.max(0f, w) * Math.max(0f, w);
        }
        return out;
    }

    private void sprite(VertexConsumer buf, Matrix4f mat, Vec3d cam, double x, double y, double z, float size, int rgb, float alpha) {
        float cx = (float) (x - cam.x), cy = (float) (y - cam.y), cz = (float) (z - cam.z);
        float h = size * 0.5f;
        float rx = camRight.x * h, ry = camRight.y * h, rz = camRight.z * h;
        float ux = camUp.x * h, uy = camUp.y * h, uz = camUp.z * h;
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        int a = clamp255(alpha);
        buf.vertex(mat, cx - rx - ux, cy - ry - uy, cz - rz - uz).texture(0, 1).color(r, g, b, a);
        buf.vertex(mat, cx + rx - ux, cy + ry - uy, cz + rz - uz).texture(1, 1).color(r, g, b, a);
        buf.vertex(mat, cx + rx + ux, cy + ry + uy, cz + rz + uz).texture(1, 0).color(r, g, b, a);
        buf.vertex(mat, cx - rx + ux, cy - ry + uy, cz - rz + uz).texture(0, 0).color(r, g, b, a);
    }

    private void strip(VertexConsumer buf, Matrix4f mat, Vec3d cam, List<double[]> pts, float[] pulse, float width, int rgb, float alpha) {
        int n = pts.size();
        if (n < 2) return;
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        float half = width * 0.5f;
        float plx = 0, ply = 0, plz = 0, prx = 0, pry = 0, prz = 0;
        int pa = 0;
        for (int i = 0; i < n; i++) {
            double[] p = pts.get(i);
            double[] p0 = pts.get(Math.max(0, i - 1));
            double[] p1 = pts.get(Math.min(n - 1, i + 1));
            double dx = p1[0] - p0[0], dy = p1[1] - p0[1], dz = p1[2] - p0[2];
            double vx = cam.x - p[0], vy = cam.y - p[1], vz = cam.z - p[2];
            double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
            double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (len < 1.0E-6) {
                sx = 0; sy = 1; sz = 0;
                len = 1;
            }
            float k = (float) (half / len);
            float cx = (float) (p[0] - cam.x), cy = (float) (p[1] - cam.y), cz = (float) (p[2] - cam.z);
            float lx = cx - (float) sx * k, ly = cy - (float) sy * k, lz = cz - (float) sz * k;
            float rx = cx + (float) sx * k, ry = cy + (float) sy * k, rz = cz + (float) sz * k;
            int ca = clamp255(alpha * pulse[i]);
            if (i > 0) {
                buf.vertex(mat, plx, ply, plz).color(r, g, b, pa);
                buf.vertex(mat, lx, ly, lz).color(r, g, b, ca);
                buf.vertex(mat, rx, ry, rz).color(r, g, b, ca);
                buf.vertex(mat, prx, pry, prz).color(r, g, b, pa);
            }
            plx = lx; ply = ly; plz = lz;
            prx = rx; pry = ry; prz = rz;
            pa = ca;
        }
    }

    private static int clamp255(float a) {
        return Math.max(0, Math.min(255, (int) (a * 255f)));
    }

    private static List<double[]> resample(List<BetterBlockPos> positions, int from, double step, int maxPoints) {
        List<double[]> pts = new ArrayList<>();
        for (int i = from; i < positions.size(); i++) {
            BetterBlockPos p = positions.get(i);
            pts.add(new double[]{p.getX() + 0.5, p.getY() + PATH_Y, p.getZ() + 0.5});
        }
        if (pts.isEmpty()) return pts;

        List<double[]> out = new ArrayList<>();
        out.add(pts.get(0));
        double carry = 0.0;
        for (int i = 1; i < pts.size() && out.size() < maxPoints; i++) {
            double[] a = pts.get(i - 1);
            double[] b = pts.get(i);
            double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-4) continue;
            double ux = dx / len, uy = dy / len, uz = dz / len;
            double d = carry;
            while (d <= len && out.size() < maxPoints) {
                d += step;
                if (d <= len) {
                    out.add(new double[]{a[0] + ux * d, a[1] + uy * d, a[2] + uz * d});
                }
            }
            carry = d - len;
        }
        double[] last = pts.get(pts.size() - 1);
        out.add(last);
        return out;
    }
}
