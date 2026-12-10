package dev.wtfpolar.module.impl.utils;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.utils.math.ChatUtils;

@ModuleInfo(name = "Ancient Xray", desc = "Подсвечивает древние обломки", category = Category.PVE)
public class AncientXray extends Module {

    private final ColorSetting color = new ColorSetting(this, "Цвет", 0xFFC3A278);
    private final ModeSetting renderMode = new ModeSetting(this, "Режим", "Обводка", "Заливка", "Обе");

    private static final float FADE_DURATION_MILLIS = 250.0F;
    private static final float LINE_WIDTH = 1.5F;
    private static final float SMOOTHSTEP_BASE = 3.0F;
    private static final float MIN_BOX_SCALE = 0.3F;
    private static final float VISIBLE_BOX_SCALE = 0.7F;
    private static final double CENTER_X_OFFSET = 0.5;
    private static final double CENTER_Y_OFFSET = 0.5;
    private static final double CENTER_Z_OFFSET = 0.5;
    private static final double HALF_BOX_SIZE = 0.5;
    private static final long MINED_ORE_SUPPRESSION_MILLIS = 600000L;
    private static final long HIDDEN_ORE_SUPPRESSION_MILLIS = 30000L;
    private static final long DISCOVERY_MESSAGE_INTERVAL_MILLIS = 1000L;
    private static final long CACHE_UPDATE_INTERVAL_MILLIS = 1000L;
    private static final long EXPOSURE_CHECK_INTERVAL_MILLIS = 2000L;
    private static final double MIN_PRUNE_DISTANCE_SQUARED = 36.0;

    private static final Set<BlockPos> packetOres = new LinkedHashSet<>();
    private static final Set<BlockPos> exposedOres = new LinkedHashSet<>();
    private static final Map<BlockPos, OreBox> oreBoxes = new LinkedHashMap<>();
    private static final Map<BlockPos, Long> suppressedUntilMillis = new HashMap<>();
    private static long scanMillis;
    private static long exposureCheckMillis;
    private static long lastDiscoveryMessageMillis;
    private static int suppressedDiscoveryCount;
    private static final List<BlockPos> legacyBlocks = new CopyOnWriteArrayList<>();

    private final BufferAllocator allocator = new BufferAllocator(262144);

    private static final RenderPipeline BOX_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "ancient_xray_esp"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build());
    private static final RenderLayer BOX_LAYER = RenderLayer.of("ancient_xray_esp",
            RenderSetup.builder(BOX_PIPELINE).expectedBufferSize(4096).build());

    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "ancient_xray_lines"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build());
    private static final RenderLayer LINE_LAYER = RenderLayer.of("ancient_xray_lines",
            RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(4096).build());

    @Override
    public void onEnable() {
        super.onEnable();
        clearState();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        clearState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clearState();
    }

    private static void clearState() {
        packetOres.clear();
        exposedOres.clear();
        oreBoxes.clear();
        suppressedUntilMillis.clear();
        legacyBlocks.clear();
        scanMillis = 0L;
        exposureCheckMillis = 0L;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() || mc.world == null) {
            return;
        }
        if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket chunkDelta) {
            chunkDelta.visitUpdates((pos, state) -> {
                if (state.isOf(Blocks.ANCIENT_DEBRIS)) {
                    trackPacketOre(pos.toImmutable());
                }
            });
        } else if (event.getPacket() instanceof BlockUpdateS2CPacket blockUpdate) {
            if (blockUpdate.getState().isOf(Blocks.ANCIENT_DEBRIS)) {
                trackPacketOre(blockUpdate.getPos().toImmutable());
            }
        }
    }

    private static void trackPacketOre(BlockPos position) {
        if (position != null && !isSuppressed(position)) {
            packetOres.add(position);
            ensureOreBox(position);
            announceDiscovery(position);
        }
    }

    private static void ensureOreBox(BlockPos position) {
        if (!oreBoxes.containsKey(position)) {
            oreBoxes.put(position, new OreBox(position));
        }
    }

    public static void suppressMinedOre(BlockPos position) {
        suppressOre(position, MINED_ORE_SUPPRESSION_MILLIS);
    }

    public static void suppressOre(BlockPos position, long durationMillis) {
        if (position != null) {
            BlockPos immutablePosition = position.toImmutable() == position ? position : position.toImmutable();
            suppressedUntilMillis.put(immutablePosition, System.currentTimeMillis() + durationMillis);
            packetOres.remove(immutablePosition);
            exposedOres.remove(immutablePosition);
            oreBoxes.remove(immutablePosition);
        }
    }

    public static boolean isOreSuppressed(BlockPos position) {
        return position != null && isSuppressed(position);
    }

    public static Map<BlockPos, OreBox> getOreBoxes() {
        return oreBoxes;
    }

    public static void forceRescan() {
        scanMillis = 0L;
    }

    private static boolean isSuppressed(BlockPos position) {
        Long expiryMillis = suppressedUntilMillis.get(position);
        if (expiryMillis == null) {
            return false;
        } else if (System.currentTimeMillis() > expiryMillis) {
            suppressedUntilMillis.remove(position);
            return false;
        } else {
            return true;
        }
    }

    private static void announceDiscovery(BlockPos position) {
        long nowMillis = System.currentTimeMillis();
        if (nowMillis - lastDiscoveryMessageMillis < DISCOVERY_MESSAGE_INTERVAL_MILLIS) {
            suppressedDiscoveryCount++;
        } else {
            lastDiscoveryMessageMillis = nowMillis;
            String suppressedSuffix = suppressedDiscoveryCount > 0 ? " (и ещё " + suppressedDiscoveryCount + ")" : "";
            suppressedDiscoveryCount = 0;
            ChatUtils.addChatMessage(
                "Нашёл обломок на координатах "
                    + position.getX() + " " + position.getY() + " " + position.getZ()
                    + suppressedSuffix
            );
        }
    }

    private static void pruneOres() {
        if (mc.world == null) {
            return;
        }
        if (!suppressedUntilMillis.isEmpty()) {
            suppressedUntilMillis.entrySet().removeIf(suppression -> System.currentTimeMillis() > suppression.getValue());
            if (!suppressedUntilMillis.isEmpty()) {
                packetOres.removeAll(new HashSet<>(suppressedUntilMillis.keySet()));
                exposedOres.removeAll(new HashSet<>(suppressedUntilMillis.keySet()));
                oreBoxes.keySet().removeAll(new HashSet<>(suppressedUntilMillis.keySet()));
            }
        }

        packetOres.removeIf(position -> !isAncientDebris(position));
        exposedOres.removeIf(position -> !isAncientDebris(position));

        long nowMillis = System.currentTimeMillis();
        if (mc.player != null && nowMillis - exposureCheckMillis >= EXPOSURE_CHECK_INTERVAL_MILLIS) {
            exposureCheckMillis = nowMillis;
            BlockPos playerPosition = mc.player.getBlockPos();
            List<BlockPos> toSuppress = new ArrayList<>();

            for (BlockPos exposedPosition : exposedOres) {
                if (playerPosition.getSquaredDistance(exposedPosition) > MIN_PRUNE_DISTANCE_SQUARED
                        && findOpenDirection(exposedPosition) == null) {
                    toSuppress.add(exposedPosition);
                }
            }

            for (BlockPos position : toSuppress) {
                suppressOre(position, HIDDEN_ORE_SUPPRESSION_MILLIS);
            }
        }
    }

    private static boolean isAncientDebris(BlockPos position) {
        return mc.world != null && mc.world.getBlockState(position).getBlock() == Blocks.ANCIENT_DEBRIS;
    }

    private static Direction findOpenDirection(BlockPos position) {
        if (mc.world == null) {
            return null;
        }

        for (Direction direction : Direction.values()) {
            if (isOpenBlock(mc.world.getBlockState(position.offset(direction)))
                    && isOpenBlock(mc.world.getBlockState(position.offset(direction, 2)))
                    && isOpenBlock(mc.world.getBlockState(position.offset(direction, 3)))) {
                return direction;
            }
        }

        return null;
    }

    private static boolean isOpenBlock(BlockState state) {
        return state.isAir() || state.getBlock() == Blocks.LAVA;
    }

    public static void updateOreCache() {
        if (mc.world != null && mc.player != null) {
            long nowMillis = System.currentTimeMillis();
            if (nowMillis - scanMillis >= CACHE_UPDATE_INTERVAL_MILLIS) {
                scanMillis = nowMillis;
                pruneOres();
                scanExposedOres();
            }
        }
    }

    private static void scanExposedOres() {
        if (mc.world == null || mc.player == null) {
            return;
        }
        if (mc.world.getRegistryKey() != World.NETHER) {
            return;
        }

        BlockPos playerPosition = mc.player.getBlockPos();
        BlockPos.Mutable position = new BlockPos.Mutable();

        for (int offsetX = -32; offsetX <= 32; offsetX++) {
            int x = playerPosition.getX() + offsetX;

            for (int offsetZ = -32; offsetZ <= 32; offsetZ++) {
                int z = playerPosition.getZ() + offsetZ;
                if (mc.world.getChunkManager().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false) != null) {
                    for (int offsetY = -32; offsetY <= 32; offsetY++) {
                        position.set(x, playerPosition.getY() + offsetY, z);
                        if (mc.world.getBlockState(position).getBlock() == Blocks.ANCIENT_DEBRIS) {
                            BlockPos orePosition = position.toImmutable();
                            if (!packetOres.contains(orePosition)
                                    && !exposedOres.contains(orePosition)
                                    && !isSuppressed(orePosition)) {
                                Direction openDirection = findOpenDirection(orePosition);
                                if (openDirection != null) {
                                    exposedOres.add(orePosition);
                                    ensureOreBox(orePosition);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = -500)
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        updateOreCache();

        if (oreBoxes.isEmpty()) {
            return;
        }

        long nowMillis = System.currentTimeMillis();
        net.minecraft.util.math.Vec3d cameraPosition = mc.gameRenderer.getCamera().getCameraPos();
        List<OreBox> visibleBoxes = new ArrayList<>();
        Iterator<Map.Entry<BlockPos, OreBox>> iterator = oreBoxes.entrySet().iterator();

        while (iterator.hasNext()) {
            OreBox box = iterator.next().getValue();
            boolean tracked = packetOres.contains(box.position) || exposedOres.contains(box.position);
            box.visible = tracked;
            float deltaProgress = (float) (nowMillis - box.updateMillis) / FADE_DURATION_MILLIS;
            box.updateMillis = nowMillis;
            if (box.visible) {
                box.visibilityProgress = Math.min(1.0F, box.visibilityProgress + deltaProgress);
            } else {
                box.visibilityProgress = Math.max(0.0F, box.visibilityProgress - deltaProgress);
            }

            if (!box.visible && box.visibilityProgress <= 0.0F) {
                iterator.remove();
            } else {
                visibleBoxes.add(box);
            }
        }

        if (visibleBoxes.isEmpty()) {
            return;
        }

        boolean outline = !this.renderMode.is("Заливка");
        boolean fill = !this.renderMode.is("Обводка");
        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        net.minecraft.client.render.VertexConsumerProvider.Immediate immediate =
                net.minecraft.client.render.VertexConsumerProvider.immediate(this.allocator);

        int themeColor = this.color.getValue();
        int red = (themeColor >> 16) & 0xFF;
        int green = (themeColor >> 8) & 0xFF;
        int blue = themeColor & 0xFF;

        if (fill) {
            net.minecraft.client.render.VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);
            for (OreBox visibleBox : visibleBoxes) {
                float[] bounds = easedBounds(visibleBox, cameraPosition);
                int bottomAlpha = (int) (128 * bounds[6]);
                int topAlpha = (int) (31 * bounds[6]);
                this.drawBox(buffer, matrix,
                        bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5],
                        red, green, blue, bottomAlpha, topAlpha);
            }
        }
        if (outline) {
            net.minecraft.client.render.VertexConsumer lineBuffer = immediate.getBuffer(LINE_LAYER);
            for (OreBox visibleBox : visibleBoxes) {
                float[] bounds = easedBounds(visibleBox, cameraPosition);
                int lineAlpha = (int) (255 * bounds[6]);
                this.drawEdges(lineBuffer, matrix,
                        bounds[0] - 0.01F, bounds[1] - 0.01F, bounds[2] - 0.01F,
                        bounds[3] + 0.02F, bounds[4] + 0.02F, bounds[5] + 0.02F,
                        red, green, blue, lineAlpha);
            }
        }
        immediate.draw();
    }

    private static float[] easedBounds(OreBox box, net.minecraft.util.math.Vec3d cameraPosition) {
        float progress = box.visibilityProgress;
        float easedProgress = progress * progress * (SMOOTHSTEP_BASE - 2.0F * progress);
        float scale = MIN_BOX_SCALE + VISIBLE_BOX_SCALE * easedProgress;
        double halfSize = HALF_BOX_SIZE * scale;
        double centerX = box.position.getX() + CENTER_X_OFFSET - cameraPosition.x;
        double centerY = box.position.getY() + CENTER_Y_OFFSET - cameraPosition.y;
        double centerZ = box.position.getZ() + CENTER_Z_OFFSET - cameraPosition.z;
        return new float[]{
                (float) (centerX - halfSize), (float) (centerY - halfSize), (float) (centerZ - halfSize),
                (float) (2 * halfSize), (float) (2 * halfSize), (float) (2 * halfSize),
                easedProgress
        };
    }

    private void drawBox(net.minecraft.client.render.VertexConsumer b, Matrix4f m,
                         float x1, float y1, float z1, float dx, float dy, float dz,
                         int red, int green, int blue, int cBottom, int cTop) {
        float x2 = x1 + dx;
        float z2 = z1 + dz;
        float y2 = y1 + dy;
        b.vertex(m, x1, y1, z1).color(red, green, blue, cBottom);
        b.vertex(m, x2, y1, z1).color(red, green, blue, cBottom);
        b.vertex(m, x2, y1, z2).color(red, green, blue, cBottom);
        b.vertex(m, x1, y1, z2).color(red, green, blue, cBottom);
        b.vertex(m, x1, y2, z1).color(red, green, blue, cTop);
        b.vertex(m, x1, y2, z2).color(red, green, blue, cTop);
        b.vertex(m, x2, y2, z2).color(red, green, blue, cTop);
        b.vertex(m, x2, y2, z1).color(red, green, blue, cTop);
        b.vertex(m, x1, y1, z1).color(red, green, blue, cBottom);
        b.vertex(m, x1, y2, z1).color(red, green, blue, cTop);
        b.vertex(m, x2, y2, z1).color(red, green, blue, cTop);
        b.vertex(m, x2, y1, z1).color(red, green, blue, cBottom);
        b.vertex(m, x1, y1, z2).color(red, green, blue, cBottom);
        b.vertex(m, x2, y1, z2).color(red, green, blue, cBottom);
        b.vertex(m, x2, y2, z2).color(red, green, blue, cTop);
        b.vertex(m, x1, y2, z2).color(red, green, blue, cTop);
        b.vertex(m, x1, y1, z1).color(red, green, blue, cBottom);
        b.vertex(m, x1, y1, z2).color(red, green, blue, cBottom);
        b.vertex(m, x1, y2, z2).color(red, green, blue, cTop);
        b.vertex(m, x1, y2, z1).color(red, green, blue, cTop);
        b.vertex(m, x2, y1, z1).color(red, green, blue, cBottom);
        b.vertex(m, x2, y2, z1).color(red, green, blue, cTop);
        b.vertex(m, x2, y2, z2).color(red, green, blue, cTop);
        b.vertex(m, x2, y1, z2).color(red, green, blue, cBottom);
    }

    private void drawEdges(net.minecraft.client.render.VertexConsumer b, Matrix4f m,
                           float x1, float y1, float z1, float dx, float dy, float dz,
                           int red, int green, int blue, int color) {
        float x2 = x1 + dx;
        float y2 = y1 + dy;
        float z2 = z1 + dz;
        b.vertex(m, x1, y1, z1).color(red, green, blue, color);
        b.vertex(m, x2, y1, z1).color(red, green, blue, color);
        b.vertex(m, x2, y1, z1).color(red, green, blue, color);
        b.vertex(m, x2, y1, z2).color(red, green, blue, color);
        b.vertex(m, x2, y1, z2).color(red, green, blue, color);
        b.vertex(m, x1, y1, z2).color(red, green, blue, color);
        b.vertex(m, x1, y1, z2).color(red, green, blue, color);
        b.vertex(m, x1, y1, z1).color(red, green, blue, color);
        b.vertex(m, x1, y2, z1).color(red, green, blue, color);
        b.vertex(m, x2, y2, z1).color(red, green, blue, color);
        b.vertex(m, x2, y2, z1).color(red, green, blue, color);
        b.vertex(m, x2, y2, z2).color(red, green, blue, color);
        b.vertex(m, x2, y2, z2).color(red, green, blue, color);
        b.vertex(m, x1, y2, z2).color(red, green, blue, color);
        b.vertex(m, x1, y2, z2).color(red, green, blue, color);
        b.vertex(m, x1, y2, z1).color(red, green, blue, color);
        b.vertex(m, x1, y1, z1).color(red, green, blue, color);
        b.vertex(m, x1, y2, z1).color(red, green, blue, color);
        b.vertex(m, x2, y1, z1).color(red, green, blue, color);
        b.vertex(m, x2, y2, z1).color(red, green, blue, color);
        b.vertex(m, x2, y1, z2).color(red, green, blue, color);
        b.vertex(m, x2, y2, z2).color(red, green, blue, color);
        b.vertex(m, x1, y1, z2).color(red, green, blue, color);
        b.vertex(m, x1, y2, z2).color(red, green, blue, color);
    }

    public static class OreBox {
        public final BlockPos position;
        float visibilityProgress = 0.0F;
        boolean visible = true;
        long updateMillis = System.currentTimeMillis();

        OreBox(BlockPos position) {
            this.position = position;
        }
    }
}
