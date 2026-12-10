package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@ModuleInfo(
        name = "BaseFYNDERFT",
        category = Category.RENDER,
        desc = "Ищет перевёрнутый (лежащий на боку) базальт — маркер чужой базы на FunTime"
)
public class BaseFYNDERFT extends Module {

    public final SliderSetting range = new SliderSetting(this, "Дистанция", 128f, 16f, 256f, 8f);
    public final SliderSetting refresh = new SliderSetting(this, "Обновление (сек)", 1.5f, 0.5f, 5f, 0.1f);

    public final BooleanSetting onlyFlipped = new BooleanSetting(this, "Только перевёрнутый (на боку)", true);
    public final BooleanSetting polished = new BooleanSetting(this, "Полированный базальт", true);

    public final BooleanSetting box = new BooleanSetting(this, "Боксы", true);
    public final BooleanSetting fill = new BooleanSetting(this, "Заливка", false);
    public final BooleanSetting tracers = new BooleanSetting(this, "Трейсеры", true);
    public final SliderSetting tracerLimit = new SliderSetting(this, "Трейсеров", 16f, 1f, 64f, 1f)
            .setVisible(tracers::getValue);
    public final ColorSetting color = new ColorSetting(this, "Цвет", 0xFFFF4D4D);

    private final List<BlockPos> found = new CopyOnWriteArrayList<>();

    private final BufferAllocator allocator = new BufferAllocator(1 << 18);
    private ExecutorService executor;
    private Future<?> scanTask;
    private int ticks;

    @Override
    protected void onEnable() {
        found.clear();
        ticks = 0;
        executor = newExecutor();
    }

    @Override
    protected void onDisable() {
        found.clear();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        scanTask = null;
    }

    private ExecutorService newExecutor() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Apple-BaseFYNDERFT");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world == null || mc.player == null) {
            found.clear();
            return;
        }

        int interval = Math.max(1, Math.round(refresh.getValue() * 20f));
        if (++ticks < interval) return;
        ticks = 0;

        if (executor == null) executor = newExecutor();
        if (scanTask != null && !scanTask.isDone()) return;

        boolean flippedOnly = onlyFlipped.getValue();
        boolean withPolished = polished.getValue();
        scanTask = executor.submit(() -> scan(flippedOnly, withPolished));
    }

    private void scan(boolean flippedOnly, boolean withPolished) {
        List<BlockPos> out = new ArrayList<>();
        try {
            if (mc.world == null || mc.player == null) return;

            BlockPos center = mc.player.getBlockPos();
            int radius = Math.round(range.getValue());
            int radiusSq = radius * radius;
            int minChunkX = (center.getX() - radius) >> 4;
            int maxChunkX = (center.getX() + radius) >> 4;
            int minChunkZ = (center.getZ() - radius) >> 4;
            int maxChunkZ = (center.getZ() + radius) >> 4;
            int bottomY = mc.world.getBottomY();

            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                    if (!mc.world.getChunkManager().isChunkLoaded(chunkX, chunkZ)) continue;

                    WorldChunk chunk = mc.world.getChunk(chunkX, chunkZ);
                    ChunkSection[] sections = chunk.getSectionArray();
                    int baseX = chunkX << 4;
                    int baseZ = chunkZ << 4;

                    for (int index = 0; index < sections.length; index++) {
                        ChunkSection section = sections[index];
                        if (section == null || section.isEmpty()) continue;
                        if (!section.getBlockStateContainer().hasAny(s -> isTarget(s, withPolished))) continue;

                        int baseY = bottomY + (index << 4);
                        for (int y = 0; y < 16; y++) {
                            for (int x = 0; x < 16; x++) {
                                for (int z = 0; z < 16; z++) {
                                    BlockState state = section.getBlockState(x, y, z);
                                    if (!isTarget(state, withPolished)) continue;
                                    if (flippedOnly && !isFlipped(state)) continue;

                                    int worldX = baseX + x;
                                    int worldZ = baseZ + z;
                                    int dx = worldX - center.getX();
                                    int dz = worldZ - center.getZ();
                                    if (dx * dx + dz * dz > radiusSq) continue;

                                    out.add(new BlockPos(worldX, baseY + y, worldZ));
                                }
                            }
                        }
                    }
                }
            }

            found.clear();
            found.addAll(out);
        } catch (Throwable ignored) {
        }
    }

    private static boolean isTarget(BlockState state, boolean withPolished) {
        Block block = state.getBlock();
        return block == Blocks.BASALT || (withPolished && block == Blocks.POLISHED_BASALT);
    }

    private static boolean isFlipped(BlockState state) {
        if (!state.contains(Properties.AXIS)) return false;
        return state.get(Properties.AXIS) != Direction.Axis.Y;
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world == null || mc.player == null || found.isEmpty()) return;

        int lineCol = ColorUtil.replAlpha(color.getValue(), 0.9f);

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();

        VertexConsumer lines = immediate.getBuffer(BOX_LAYER);
        if (box.getValue()) {
            for (BlockPos pos : found) drawOutline(lines, matrix, cam, pos, lineCol);
        }
        if (fill.getValue()) {
            int fillCol = ColorUtil.replAlpha(color.getValue(), 0.16f);
            VertexConsumer quads = immediate.getBuffer(FILL_LAYER);
            for (BlockPos pos : found) drawFill(quads, matrix, cam, pos, fillCol);
        }
        if (tracers.getValue()) {
            drawTracers(lines, matrix, cam, ColorUtil.replAlpha(color.getValue(), 1f));
        }

        immediate.draw();
    }

    private void drawTracers(VertexConsumer buffer, Matrix4f matrix, Vec3d cam, int col) {
        var camera = mc.gameRenderer.getCamera();
        float yaw = (float) Math.toRadians(camera.getYaw());
        float pitch = (float) Math.toRadians(camera.getPitch());
        float cosPitch = MathHelper.cos(pitch);
        float lookX = -MathHelper.sin(yaw) * cosPitch;
        float lookY = -MathHelper.sin(pitch);
        float lookZ = MathHelper.cos(yaw) * cosPitch;
        float sx = lookX * 1.2f;
        float sy = lookY * 1.2f - 0.5f;
        float sz = lookZ * 1.2f;

        int limit = Math.max(1, Math.round(tracerLimit.getValue()));
        BlockPos[] positions = new BlockPos[limit];
        double[] distances = new double[limit];
        int size = collectNearest(found, cam, positions, distances, 0, limit);

        for (int i = 0; i < size; i++) {
            BlockPos pos = positions[i];
            line(buffer, matrix, sx, sy, sz,
                    (float) (pos.getX() + 0.5 - cam.x),
                    (float) (pos.getY() + 0.5 - cam.y),
                    (float) (pos.getZ() + 0.5 - cam.z),
                    col);
        }
    }

    private static int collectNearest(List<BlockPos> source, Vec3d cam,
                                      BlockPos[] positions, double[] distances, int size, int limit) {
        for (BlockPos pos : source) {
            double dx = pos.getX() + 0.5 - cam.x;
            double dy = pos.getY() + 0.5 - cam.y;
            double dz = pos.getZ() + 0.5 - cam.z;
            double distance = dx * dx + dy * dy + dz * dz;

            if (size == limit && distance >= distances[limit - 1]) continue;

            int index = size < limit ? size++ : limit - 1;
            while (index > 0 && distances[index - 1] > distance) {
                distances[index] = distances[index - 1];
                positions[index] = positions[index - 1];
                index--;
            }
            distances[index] = distance;
            positions[index] = pos;
        }
        return size;
    }

    private static void drawOutline(VertexConsumer buffer, Matrix4f matrix, Vec3d cam, BlockPos pos, int color) {
        float x0 = (float) (pos.getX() - cam.x);
        float y0 = (float) (pos.getY() - cam.y);
        float z0 = (float) (pos.getZ() - cam.z);
        float x1 = x0 + 1f;
        float y1 = y0 + 1f;
        float z1 = z0 + 1f;

        line(buffer, matrix, x0, y0, z0, x1, y0, z0, color);
        line(buffer, matrix, x1, y0, z0, x1, y0, z1, color);
        line(buffer, matrix, x1, y0, z1, x0, y0, z1, color);
        line(buffer, matrix, x0, y0, z1, x0, y0, z0, color);
        line(buffer, matrix, x0, y1, z0, x1, y1, z0, color);
        line(buffer, matrix, x1, y1, z0, x1, y1, z1, color);
        line(buffer, matrix, x1, y1, z1, x0, y1, z1, color);
        line(buffer, matrix, x0, y1, z1, x0, y1, z0, color);
        line(buffer, matrix, x0, y0, z0, x0, y1, z0, color);
        line(buffer, matrix, x1, y0, z0, x1, y1, z0, color);
        line(buffer, matrix, x1, y0, z1, x1, y1, z1, color);
        line(buffer, matrix, x0, y0, z1, x0, y1, z1, color);
    }

    private static void line(VertexConsumer buffer, Matrix4f matrix,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1, int color) {
        buffer.vertex(matrix, x0, y0, z0).color(color);
        buffer.vertex(matrix, x1, y1, z1).color(color);
    }

    private static void drawFill(VertexConsumer buffer, Matrix4f matrix, Vec3d cam, BlockPos pos, int color) {
        float x0 = (float) (pos.getX() - cam.x);
        float y0 = (float) (pos.getY() - cam.y);
        float z0 = (float) (pos.getZ() - cam.z);
        float x1 = x0 + 1f;
        float y1 = y0 + 1f;
        float z1 = z0 + 1f;

        quad(buffer, matrix, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color);
        quad(buffer, matrix, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, color);
        quad(buffer, matrix, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, color);
        quad(buffer, matrix, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, color);
        quad(buffer, matrix, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color);
        quad(buffer, matrix, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color);
    }

    private static void quad(VertexConsumer buffer, Matrix4f matrix,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3, int color) {
        buffer.vertex(matrix, x0, y0, z0).color(color);
        buffer.vertex(matrix, x1, y1, z1).color(color);
        buffer.vertex(matrix, x2, y2, z2).color(color);
        buffer.vertex(matrix, x3, y3, z3).color(color);
    }

    private static final RenderPipeline BOX_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "basefynderft"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer BOX_LAYER = RenderLayer.of(
            "basefynderft",
            RenderSetup.builder(BOX_PIPELINE).expectedBufferSize(1 << 16).build()
    );

    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "basefynderft_fill"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer FILL_LAYER = RenderLayer.of(
            "basefynderft_fill",
            RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(1 << 16).build()
    );
}
