package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;

@ModuleInfo(
        name = "Base Finder",
        category = Category.RENDER,
        desc = "Ищет столбы cobblestone / cobbled_deepslate, уходящие вниз"
)
public class BaseFinder extends Module {

    public final SliderSetting range = new SliderSetting(this, "Дистанция", 96f, 16f, 192f, 8f);
    public final SliderSetting refresh = new SliderSetting(this, "Обновление (сек)", 1.5f, 0.5f, 5f, 0.1f);

    public final BooleanSetting cobblestone = new BooleanSetting(this, "Булыжник (cobblestone)", true);
    public final BooleanSetting cobbledDeepslate = new BooleanSetting(this, "Колотый сланец (cobbled_deepslate)", true);

    public final BooleanSetting columns = new BooleanSetting(this, "Только столбы вниз", true);
    public final SliderSetting columnDepth = new SliderSetting(this, "Глубина столба", 4f, 2f, 32f, 1f)
            .setVisible(columns::getValue);

    public final BooleanSetting onlyReal = new BooleanSetting(this, "Только реальные (анти-XRay)", false);

    public final BooleanSetting containers = new BooleanSetting(this, "Контейнеры (сундуки)", true);

    public final BooleanSetting fill = new BooleanSetting(this, "Заливка", false);
    public final BooleanSetting tracers = new BooleanSetting(this, "Трейсеры", true);
    public final SliderSetting tracerLimit = new SliderSetting(this, "Трейсеров", 16f, 1f, 64f, 1f)
            .setVisible(tracers::getValue);
    public final BooleanSetting tracerOnlyStone = new BooleanSetting(this, "Трейсер только на камень", false)
            .setVisible(tracers::getValue);
    public final ColorSetting stoneColor = new ColorSetting(this, "Цвет камня", 0xFFFF9A3C);
    public final ColorSetting slateColor = new ColorSetting(this, "Цвет сланца", 0xFFA46BFF);
    public final ColorSetting containerColor = new ColorSetting(this, "Цвет контейнеров", 0xFFFFD24A);

    private final List<BlockPos> stoneFound = new CopyOnWriteArrayList<>();
    private final List<BlockPos> slateFound = new CopyOnWriteArrayList<>();
    private final List<BlockPos> containerFound = new CopyOnWriteArrayList<>();

    private final BufferAllocator allocator = new BufferAllocator(1 << 18);
    private ExecutorService executor;
    private Future<?> scanTask;
    private int ticks;

    @Override
    protected void onEnable() {
        stoneFound.clear();
        slateFound.clear();
        containerFound.clear();
        ticks = 0;
        executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Apple-BaseFinder");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    protected void onDisable() {
        stoneFound.clear();
        slateFound.clear();
        containerFound.clear();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        scanTask = null;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world == null || mc.player == null) {
            stoneFound.clear();
            slateFound.clear();
            containerFound.clear();
            return;
        }

        int interval = Math.max(1, Math.round(refresh.getValue() * 20f));
        if (++ticks < interval) return;
        ticks = 0;

        if (executor == null) {
            executor = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Apple-BaseFinder");
                thread.setDaemon(true);
                return thread;
            });
        }
        if (scanTask != null && !scanTask.isDone()) return;

        Set<Block> stoneBlocks = new HashSet<>();
        if (cobblestone.getValue()) stoneBlocks.add(Blocks.COBBLESTONE);

        Set<Block> slateBlocks = new HashSet<>();
        if (cobbledDeepslate.getValue()) slateBlocks.add(Blocks.COBBLED_DEEPSLATE);

        if (stoneBlocks.isEmpty() && slateBlocks.isEmpty() && !containers.getValue()) {
            stoneFound.clear();
            slateFound.clear();
            containerFound.clear();
            return;
        }

        boolean scanContainers = containers.getValue();
        boolean onlyColumns = columns.getValue();
        int minColumnDepth = Math.round(columnDepth.getValue());
        scanTask = executor.submit(() -> scan(stoneBlocks, slateBlocks, scanContainers, onlyColumns, minColumnDepth));
    }

    private void scan(Set<Block> stoneBlocks, Set<Block> slateBlocks, boolean scanContainers,
                      boolean onlyColumns, int minColumnDepth) {
        List<BlockPos> stoneOut = new ArrayList<>();
        List<BlockPos> slateOut = new ArrayList<>();
        List<BlockPos> containerOut = new ArrayList<>();
        try {
            if (mc.world == null || mc.player == null) return;

            Set<Block> all = new HashSet<>(stoneBlocks);
            all.addAll(slateBlocks);
            Predicate<BlockState> target = state -> all.contains(state.getBlock());

            BlockPos center = mc.player.getBlockPos();
            int radius = Math.round(range.getValue());
            int radiusSq = radius * radius;
            int minChunkX = (center.getX() - radius) >> 4;
            int maxChunkX = (center.getX() + radius) >> 4;
            int minChunkZ = (center.getZ() - radius) >> 4;
            int maxChunkZ = (center.getZ() + radius) >> 4;
            int bottomY = mc.world.getBottomY();
            boolean onlyExposed = onlyReal.getValue();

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
                        if (!section.getBlockStateContainer().hasAny(target)) continue;

                        int baseY = bottomY + (index << 4);
                        for (int y = 0; y < 16; y++) {
                            for (int x = 0; x < 16; x++) {
                                for (int z = 0; z < 16; z++) {
                                    Block block = section.getBlockState(x, y, z).getBlock();
                                    if (!all.contains(block)) continue;

                                    int worldX = baseX + x;
                                    int worldZ = baseZ + z;
                                    int dx = worldX - center.getX();
                                    int dz = worldZ - center.getZ();
                                    if (dx * dx + dz * dz > radiusSq) continue;

                                    BlockPos pos = new BlockPos(worldX, baseY + y, worldZ);
                                    if (onlyExposed && !isExposed(pos)) continue;
                                    if (onlyColumns && !isDownColumn(pos, block, minColumnDepth)) continue;
                                    if (stoneBlocks.contains(block)) {
                                        stoneOut.add(pos);
                                    } else {
                                        slateOut.add(pos);
                                    }
                                }
                            }
                        }
                    }

                    if (scanContainers) {
                        for (BlockPos blockEntityPos : chunk.getBlockEntityPositions()) {
                            int dx = blockEntityPos.getX() - center.getX();
                            int dz = blockEntityPos.getZ() - center.getZ();
                            if (dx * dx + dz * dz > radiusSq) continue;
                            if (!isContainer(chunk.getBlockState(blockEntityPos).getBlock())) continue;
                            containerOut.add(blockEntityPos.toImmutable());
                        }
                    }
                }
            }

            stoneFound.clear();
            stoneFound.addAll(stoneOut);
            slateFound.clear();
            slateFound.addAll(slateOut);
            containerFound.clear();
            containerFound.addAll(containerOut);
        } catch (Throwable ignored) {
        }
    }

    private boolean isExposed(BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (mc.world.getBlockState(pos.offset(direction)).isAir()) return true;
        }
        return false;
    }

    private boolean isDownColumn(BlockPos pos, Block block, int minDepth) {
        BlockPos.Mutable cursor = new BlockPos.Mutable(pos.getX(), pos.getY(), pos.getZ());

        int down = 0;
        for (int i = 1; i < minDepth; i++) {
            cursor.setY(pos.getY() - i);
            if (mc.world.getBlockState(cursor).getBlock() != block) break;
            down++;
        }
        if (down >= minDepth - 1) return true;

        int total = down + 1;
        for (int i = 1; total < minDepth; i++) {
            cursor.setY(pos.getY() + i);
            if (mc.world.getBlockState(cursor).getBlock() != block) break;
            total++;
        }
        return total >= minDepth;
    }

    private static boolean isContainer(Block block) {
        return block instanceof ShulkerBoxBlock
                || block == Blocks.CHEST
                || block == Blocks.TRAPPED_CHEST
                || block == Blocks.BARREL
                || block == Blocks.HOPPER
                || block == Blocks.FURNACE
                || block == Blocks.BLAST_FURNACE
                || block == Blocks.SMOKER
                || block == Blocks.DISPENSER
                || block == Blocks.DROPPER
                || block == Blocks.BREWING_STAND
                || block == Blocks.ENDER_CHEST
                || block == Blocks.BEACON;
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world == null || mc.player == null) return;
        if (stoneFound.isEmpty() && slateFound.isEmpty() && containerFound.isEmpty()) return;

        int stoneCol = ColorUtil.replAlpha(stoneColor.getValue(), 0.85f);
        int slateCol = ColorUtil.replAlpha(slateColor.getValue(), 0.85f);
        int containerCol = ColorUtil.replAlpha(containerColor.getValue(), 0.95f);

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();

        VertexConsumer lines = immediate.getBuffer(BOX_LAYER);
        for (BlockPos pos : stoneFound) drawOutline(lines, matrix, cam, pos, stoneCol);
        for (BlockPos pos : slateFound) drawOutline(lines, matrix, cam, pos, slateCol);
        for (BlockPos pos : containerFound) drawOutline(lines, matrix, cam, pos, containerCol);

        if (fill.getValue()) {
            int stoneFill = ColorUtil.replAlpha(stoneColor.getValue(), 0.14f);
            int slateFill = ColorUtil.replAlpha(slateColor.getValue(), 0.14f);
            VertexConsumer quads = immediate.getBuffer(FILL_LAYER);
            for (BlockPos pos : stoneFound) drawFill(quads, matrix, cam, pos, stoneFill);
            for (BlockPos pos : slateFound) drawFill(quads, matrix, cam, pos, slateFill);
        }

        if (tracers.getValue()) {
            drawTracers(lines, matrix, cam);
        }

        immediate.draw();
    }

    private void drawTracers(VertexConsumer buffer, Matrix4f matrix, Vec3d cam) {
        int limit = Math.max(1, Math.round(tracerLimit.getValue()));
        BlockPos[] positions = new BlockPos[limit];
        int[] colors = new int[limit];
        double[] distances = new double[limit];
        int size = 0;

        size = collectNearest(stoneFound, ColorUtil.replAlpha(stoneColor.getValue(), 1f),
                cam, positions, colors, distances, size, limit);
        if (!tracerOnlyStone.getValue()) {
            size = collectNearest(slateFound, ColorUtil.replAlpha(slateColor.getValue(), 1f),
                    cam, positions, colors, distances, size, limit);
        }
        size = collectNearest(containerFound, ColorUtil.replAlpha(containerColor.getValue(), 1f),
                cam, positions, colors, distances, size, limit);

        for (int i = 0; i < size; i++) {
            BlockPos pos = positions[i];
            line(buffer, matrix, 0f, 0f, 0f,
                    (float) (pos.getX() + 0.5 - cam.x),
                    (float) (pos.getY() + 0.5 - cam.y),
                    (float) (pos.getZ() + 0.5 - cam.z),
                    colors[i]);
        }
    }

    private static int collectNearest(List<BlockPos> source, int color, Vec3d cam,
                                      BlockPos[] positions, int[] colors, double[] distances,
                                      int size, int limit) {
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
                colors[index] = colors[index - 1];
                index--;
            }
            distances[index] = distance;
            positions[index] = pos;
            colors[index] = color;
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
                    .withLocation(Identifier.of("client", "base_finder"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer BOX_LAYER = RenderLayer.of(
            "base_finder",
            RenderSetup.builder(BOX_PIPELINE).expectedBufferSize(1 << 16).build()
    );

    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "base_finder_fill"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer FILL_LAYER = RenderLayer.of(
            "base_finder_fill",
            RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(1 << 16).build()
    );
}
