package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.wtfpolar.command.impl.BlockEspCommand;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.colors.ColorUtil;
import net.minecraft.block.Block;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

@ModuleInfo(name = "Block ESP", category = Category.RENDER, desc = "Подсвечивает добавленные вами блоки через .blockesp")
public class BlockEsp extends Module {

    private static BlockEsp instance;

    private final List<BlockPos> found = new CopyOnWriteArrayList<>();
    private final BufferAllocator allocator = new BufferAllocator(1 << 18);
    private ExecutorService renderExecutor;
    private Future<?> scanTask;
    private int renderTick;

    public BlockEsp() {
        instance = this;
    }

    public static BlockEsp getInstance() {
        return instance;
    }

    public void rescan() {
        renderTick = 11;
    }

    public boolean addBlock(Block block) {
        return addBlock(block, -1);
    }

    public boolean addBlock(Block block, int rgb) {
        BlockEspCommand cmd = BlockEspCommand.INSTANCE;
        if (cmd == null) return false;
        List<BlockEspCommand.EspEntry> entries = cmd.getEntries();
        entries.removeIf(e -> e.block() == block);
        entries.add(new BlockEspCommand.EspEntry(block, rgb));
        rescan();
        return true;
    }

    public boolean removeBlock(Block block) {
        BlockEspCommand cmd = BlockEspCommand.INSTANCE;
        if (cmd == null) return false;
        boolean removed = cmd.getEntries().removeIf(e -> e.block() == block);
        if (removed) rescan();
        return removed;
    }

    public Set<Block> getTargetBlocks() {
        BlockEspCommand cmd = BlockEspCommand.INSTANCE;
        if (cmd == null) return Set.of();
        return cmd.getEntries().stream().map(BlockEspCommand.EspEntry::block).collect(Collectors.toSet());
    }

    @Override
    protected void onEnable() {
        found.clear();
        renderExecutor = Executors.newSingleThreadExecutor();
        scanTask = null;
        renderTick = 0;
    }

    @Override
    protected void onDisable() {
        found.clear();
        if (renderExecutor != null) {
            renderExecutor.shutdownNow();
            renderExecutor = null;
        }
        scanTask = null;
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.world == null || mc.player == null) {
            found.clear();
            return;
        }

        if (renderExecutor == null) {
            renderExecutor = Executors.newSingleThreadExecutor();
        }
        if (++renderTick % 12 != 0) return;

        BlockEspCommand cmd = BlockEspCommand.INSTANCE;
        List<BlockEspCommand.EspEntry> entries = cmd == null ? List.of() : cmd.getEntries();
        if (entries.isEmpty()) {
            found.clear();
            return;
        }
        Set<Block> targets = entries.stream().map(BlockEspCommand.EspEntry::block).collect(Collectors.toSet());
        if (scanTask == null || scanTask.isDone()) {
            scanTask = renderExecutor.submit(() -> scanNearbyBlocks(targets));
        }
    }

    private void scanNearbyBlocks(Set<Block> targets) {
        try {
            List<BlockPos> out = new ArrayList<>();
            BlockPos center = mc.player.getBlockPos();
            int minX = center.getX() - 70, maxX = center.getX() + 70;
            int minZ = center.getZ() - 70, maxZ = center.getZ() + 70;
            int maxY = mc.world.getTopYInclusive();
            java.util.function.Predicate<net.minecraft.block.BlockState> isTarget = st -> targets.contains(st.getBlock());
            for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
                for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                    if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                    WorldChunk chunk = mc.world.getChunk(cx, cz);
                    net.minecraft.world.chunk.ChunkSection[] sections = chunk.getSectionArray();
                    int x0 = Math.max(minX, cx << 4), x1 = Math.min(maxX, (cx << 4) + 15);
                    int z0 = Math.max(minZ, cz << 4), z1 = Math.min(maxZ, (cz << 4) + 15);
                    for (int i = 0; i < sections.length; i++) {
                        net.minecraft.world.chunk.ChunkSection section = sections[i];
                        if (section == null || section.isEmpty() || !section.hasAny(isTarget)) continue;
                        int baseY = chunk.sectionIndexToCoord(i) << 4;
                        for (int ly = 0; ly < 16; ly++) {
                            int y = baseY + ly;
                            if (y >= maxY) break;
                            for (int x = x0; x <= x1; x++) {
                                for (int z = z0; z <= z1; z++) {
                                    if (targets.contains(section.getBlockState(x & 15, ly, z & 15).getBlock())) {
                                        out.add(new BlockPos(x, y, z));
                                    }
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

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (mc.world == null || mc.player == null) return;
        BlockEspCommand cmd = BlockEspCommand.INSTANCE;
        List<BlockEspCommand.EspEntry> entries = cmd == null ? List.of() : cmd.getEntries();
        if (entries.isEmpty()) return;

        Map<Block, Integer> colors = new HashMap<>();
        for (BlockEspCommand.EspEntry entry : entries) {
            colors.put(entry.block(), entry.color());
        }

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        Matrix4f matrix = e.getMatrixStack().peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);
        Set<BlockPos> rendered = new HashSet<>();

        int pcx = mc.player.getBlockX() >> 4;
        int pcz = mc.player.getBlockZ() >> 4;
        for (int cx = pcx - 4; cx <= pcx + 4; cx++) {
            for (int cz = pcz - 4; cz <= pcz + 4; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = mc.world.getChunk(cx, cz);
                for (BlockPos pos : chunk.getBlockEntityPositions()) {
                    if (rendered.add(pos)) renderBlock(buffer, matrix, cam, pos, colors);
                }
            }
        }

        for (BlockPos pos : found) {
            if (rendered.add(pos)) renderBlock(buffer, matrix, cam, pos, colors);
        }

        immediate.draw();
    }

    public void renderBlock(VertexConsumer buffer, Matrix4f matrix, Vec3d cam, BlockPos pos, Map<Block, Integer> colors) {
        Integer color = colors.get(mc.world.getBlockState(pos).getBlock());
        if (color == null) return;
        int col = color != -1 ? color : ColorUtil.replAlpha(ColorUtil.client(), 140 / 255f);
        float x0 = (float) (pos.getX() - cam.x);
        float y0 = (float) (pos.getY() - cam.y);
        float z0 = (float) (pos.getZ() - cam.z);
        drawOutlineBox(buffer, matrix, x0, y0, z0, x0 + 1f, y0 + 1f, z0 + 1f, col);
    }

    private static void drawOutlineBox(VertexConsumer b, Matrix4f m,
                                        float x0, float y0, float z0,
                                        float x1, float y1, float z1,
                                        int color) {

        line(b, m, x0, y0, z0, x1, y0, z0, color);
        line(b, m, x1, y0, z0, x1, y0, z1, color);
        line(b, m, x1, y0, z1, x0, y0, z1, color);
        line(b, m, x0, y0, z1, x0, y0, z0, color);
        line(b, m, x0, y1, z0, x1, y1, z0, color);
        line(b, m, x1, y1, z0, x1, y1, z1, color);
        line(b, m, x1, y1, z1, x0, y1, z1, color);
        line(b, m, x0, y1, z1, x0, y1, z0, color);
        line(b, m, x0, y0, z0, x0, y1, z0, color);
        line(b, m, x1, y0, z0, x1, y1, z0, color);
        line(b, m, x1, y0, z1, x1, y1, z1, color);
        line(b, m, x0, y0, z1, x0, y1, z1, color);
    }

    private static void line(VertexConsumer b, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1, int color) {
        b.vertex(m, x0, y0, z0).color(color);
        b.vertex(m, x1, y1, z1).color(color);
    }

    private static final RenderPipeline BOX_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "block_esp"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    private static final RenderLayer BOX_LAYER = RenderLayer.of(
            "block_esp",
            RenderSetup.builder(BOX_PIPELINE).expectedBufferSize(1 << 12).build()
    );
}
