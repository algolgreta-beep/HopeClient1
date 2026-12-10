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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.StringSetting;

@ModuleInfo(
        name = "Mine Area",
        desc = "Отрисовка зоны шахты линиями по двум углам",
        category = Category.RENDER
)
public final class MineArea extends Module {

    public final StringSetting x1 = new StringSetting(this, "Угол 1: X", "-68.300");
    public final StringSetting y1 = new StringSetting(this, "Угол 1: Y", "69");
    public final StringSetting z1 = new StringSetting(this, "Угол 1: Z", "24.700");
    public final StringSetting x2 = new StringSetting(this, "Угол 2: X", "-48.300");
    public final StringSetting y2 = new StringSetting(this, "Угол 2: Y", "77");
    public final StringSetting z2 = new StringSetting(this, "Угол 2: Z", "44.700");

    private final BufferAllocator allocator = new BufferAllocator(1 << 14);

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world == null || mc.player == null) {
            return;
        }
        double ax = parse(x1, -68.300);
        double ay = parse(y1, 69.0);
        double az = parse(z1, 24.700);
        double bx = parse(x2, -48.300);
        double by = parse(y2, 77.0);
        double bz = parse(z2, 44.700);

        double minX = Math.min(ax, bx);
        double minY = Math.min(ay, by);
        double minZ = Math.min(az, bz);
        double maxX = Math.max(ax, bx);
        double maxY = Math.max(ay, by);
        double maxZ = Math.max(az, bz);

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        float ox = (float) (minX - cam.x);
        float oy = (float) (minY - cam.y);
        float oz = (float) (minZ - cam.z);
        float ex = (float) (maxX - cam.x);
        float ey = (float) (maxY - cam.y);
        float ez = (float) (maxZ - cam.z);

        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        VertexConsumer buffer = immediate.getBuffer(AREA_LAYER);

        int color = 0xFF7C5CFF;

        line(buffer, matrix, ox, oy, oz, ex, oy, oz, color);
        line(buffer, matrix, ex, oy, oz, ex, oy, ez, color);
        line(buffer, matrix, ex, oy, ez, ox, oy, ez, color);
        line(buffer, matrix, ox, oy, ez, ox, oy, oz, color);

        line(buffer, matrix, ox, ey, oz, ex, ey, oz, color);
        line(buffer, matrix, ex, ey, oz, ex, ey, ez, color);
        line(buffer, matrix, ex, ey, ez, ox, ey, ez, color);
        line(buffer, matrix, ox, ey, ez, ox, ey, oz, color);

        line(buffer, matrix, ox, oy, oz, ox, ey, oz, color);
        line(buffer, matrix, ex, oy, oz, ex, ey, oz, color);
        line(buffer, matrix, ex, oy, ez, ex, ey, ez, color);
        line(buffer, matrix, ox, oy, ez, ox, ey, ez, color);

        int gridColor = 0x607C5CFF;
        int step = 4;
        for (double gx = Math.ceil(minX / step) * step; gx < maxX; gx += step) {
            line(buffer, matrix, (float) (gx - cam.x), oy, oz, (float) (gx - cam.x), oy, ez, gridColor);
        }
        for (double gz = Math.ceil(minZ / step) * step; gz < maxZ; gz += step) {
            line(buffer, matrix, ox, oy, (float) (gz - cam.z), ex, oy, (float) (gz - cam.z), gridColor);
        }

        immediate.draw();
    }

    private static void line(VertexConsumer b, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1, int color) {
        b.vertex(m, x0, y0, z0).color(color);
        b.vertex(m, x1, y1, z1).color(color);
    }

    private static double parse(StringSetting setting, double fallback) {
        try {
            String raw = setting.getValue();
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return Double.parseDouble(raw.trim().replace(',', '.'));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static final RenderPipeline AREA_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "mine_area"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer AREA_LAYER = RenderLayer.of(
            "mine_area",
            RenderSetup.builder(AREA_PIPELINE).expectedBufferSize(1 << 14).build()
    );
}