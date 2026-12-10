package dev.wtfpolar.module.impl.utils;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;
import dev.wtfpolar.utils.colors.ColorUtil;

@ModuleInfo(name="Warden Helper", desc="Отслеживание сундуков в Варден зоне: таймеры, ESP и неймтеги", category=Category.PVE)
public class WardenHelper
extends Module {
    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    private static final Pattern SECONDS_PATTERN = Pattern.compile("(\\d+)\\s*(с|s|сек|sec)");
    private final Map<net.minecraft.util.math.BlockPos, ChestData> trackedChests = new ConcurrentHashMap<net.minecraft.util.math.BlockPos, ChestData>();
    private final Set<net.minecraft.util.math.BlockPos> gpsNotified = new HashSet<net.minecraft.util.math.BlockPos>();
    private final Set<net.minecraft.util.math.BlockPos> chatNotified = new HashSet<net.minecraft.util.math.BlockPos>();
    private static final int COLOR_RED = ColorUtil.getColor(255, 60, 60, 180);
    private static final int COLOR_YELLOW = ColorUtil.getColor(255, 220, 50, 180);
    private static final int COLOR_GREEN = ColorUtil.getColor(60, 255, 60, 180);
    private static final int COLOR_UNKNOWN = ColorUtil.getColor(180, 180, 180, 120);
    private final net.minecraft.client.util.BufferAllocator allocator = new net.minecraft.client.util.BufferAllocator(262144);
    private static final RenderPipeline BOX_PIPELINE = net.minecraft.client.gl.RenderPipelines.register((RenderPipeline)RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[]{net.minecraft.client.gl.RenderPipelines.POSITION_COLOR_SNIPPET}).withLocation(net.minecraft.util.Identifier.of((String)"client", (String)"warden_helper_esp")).withVertexFormat(net.minecraft.client.render.VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS).withCull(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.LIGHTNING).build());
    private static final net.minecraft.client.render.RenderLayer BOX_LAYER = net.minecraft.client.render.RenderLayer.of((String)"warden_helper_esp", (net.minecraft.client.render.RenderSetup)net.minecraft.client.render.RenderSetup.builder((RenderPipeline)BOX_PIPELINE).expectedBufferSize(4096).build());
    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET).withLocation(Identifier.of("client", "warden_helper_lines")).withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.LINES).withCull(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.LIGHTNING).build());
    private static final RenderLayer LINE_LAYER = RenderLayer.of("warden_helper_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(4096).build());

    @Override
    public void onEnable() {
        super.onEnable();
        this.trackedChests.clear();
        this.gpsNotified.clear();
        this.chatNotified.clear();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.trackedChests.clear();
        this.gpsNotified.clear();
        this.chatNotified.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.trackedChests.clear();
        this.gpsNotified.clear();
        this.chatNotified.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (!this.isInWardenZone()) {
            return;
        }
        if (--this.scanDelay > 0) {
            return;
        }
        this.scanDelay = 10;
        this.scanChests();
        this.updateTimersFromHolograms();
    }

    private int scanDelay;

    public Set<net.minecraft.util.math.BlockPos> getTrackedChests() {
        return this.trackedChests.keySet();
    }

    public long getRemainingMs(net.minecraft.util.math.BlockPos pos) {
        ChestData data = this.trackedChests.get(pos);
        if (data == null || !data.hasTimer()) {
            return -1L;
        }
        return (long)(data.getRemainingSeconds() * 1000.0f);
    }

    private void scanChests() {
        net.minecraft.util.math.ChunkPos playerChunkPos = mc.player.getChunkPos();
        int renderDistance = (Integer)mc.options.getViewDistance().getValue();
        for (int chunkX = playerChunkPos.x - renderDistance; chunkX <= playerChunkPos.x + renderDistance; ++chunkX) {
            for (int chunkZ = playerChunkPos.z - renderDistance; chunkZ <= playerChunkPos.z + renderDistance; ++chunkZ) {
                net.minecraft.world.chunk.WorldChunk chunk = mc.world.getChunk(chunkX, chunkZ);
                if (chunk == null) continue;
                for (net.minecraft.block.entity.BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    net.minecraft.util.math.BlockPos pos;
                    if (!(blockEntity instanceof net.minecraft.block.entity.ChestBlockEntity) || !this.isChestInZone(pos = blockEntity.getPos())) continue;
                    this.trackedChests.computeIfAbsent(pos, ChestData::new);
                }
            }
        }
    }

    private boolean isInWardenZone() {
        if (mc.player == null) {
            return false;
        }
        double x = mc.player.getX();
        double z = mc.player.getZ();
        return Math.abs(Math.abs(x) - 2000.0) <= 150.0 && Math.abs(Math.abs(z) - 2000.0) <= 150.0;
    }

    private boolean isChestInZone(net.minecraft.util.math.BlockPos pos) {
        if (mc.player == null) {
            return false;
        }
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        boolean inXZ = Math.abs(Math.abs(x) - 2000.0) <= 150.0 && Math.abs(Math.abs(z) - 2000.0) <= 150.0;
        boolean inY = Math.abs(y - mc.player.getY()) <= 30.0;
        return inXZ && inY;
    }

    private void updateTimersFromHolograms() {
        for (Map.Entry<net.minecraft.util.math.BlockPos, ChestData> entry : this.trackedChests.entrySet()) {
            net.minecraft.util.math.BlockPos pos = entry.getKey();
            ChestData data = entry.getValue();
            net.minecraft.util.math.Box searchBox = new net.minecraft.util.math.Box(pos).expand(1.0, 3.0, 1.0);
            List<net.minecraft.entity.decoration.ArmorStandEntity> stands = mc.world.getEntitiesByClass(net.minecraft.entity.decoration.ArmorStandEntity.class, searchBox, e -> e.hasCustomName());
            boolean foundTimer = false;
            for (net.minecraft.entity.decoration.ArmorStandEntity stand : stands) {
                long seconds;
                String name = stand.getCustomName().getString();
                String clean = name.replaceAll("§[0-9a-fk-or]", "");
                if (clean == null || (seconds = this.parseTimeToSeconds(clean)) < 0L) continue;
                data.updateFromHologram(seconds);
                foundTimer = true;
                break;
            }
            if (foundTimer) continue;
            data.hologramVisible = false;
        }
    }

    private long parseTimeToSeconds(String text) {
        long val;
        Matcher timeMatcher = TIME_PATTERN.matcher(text);
        if (timeMatcher.find()) {
            if (timeMatcher.group(3) != null) {
                int hours = Integer.parseInt(timeMatcher.group(1));
                int minutes = Integer.parseInt(timeMatcher.group(2));
                int seconds = Integer.parseInt(timeMatcher.group(3));
                return (long)hours * 3600L + (long)minutes * 60L + (long)seconds;
            }
            int minutes = Integer.parseInt(timeMatcher.group(1));
            int seconds = Integer.parseInt(timeMatcher.group(2));
            return (long)minutes * 60L + (long)seconds;
        }
        Matcher secMatcher = SECONDS_PATTERN.matcher(text);
        if (secMatcher.find()) {
            return Long.parseLong(secMatcher.group(1));
        }
        String stripped = text.replaceAll("[^0-9:]", "").trim();
        if (!stripped.isEmpty() && stripped.matches("\\d+") && (val = Long.parseLong(stripped)) > 0L && val < 36000L) {
            return val;
        }
        return -1L;
    }

    @EventHandler(priority=-500)
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (!this.isInWardenZone()) {
            return;
        }
        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        net.minecraft.util.math.Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();
        net.minecraft.client.render.VertexConsumerProvider.Immediate immediate = net.minecraft.client.render.VertexConsumerProvider.immediate((net.minecraft.client.util.BufferAllocator)this.allocator);
        net.minecraft.client.render.VertexConsumer buffer = immediate.getBuffer(BOX_LAYER);
        this.scanChests();
        for (Map.Entry<net.minecraft.util.math.BlockPos, ChestData> entry : this.trackedChests.entrySet()) {
            net.minecraft.util.math.BlockPos pos = entry.getKey();
            ChestData data = entry.getValue();
            float x1 = (float)((double)pos.getX() - camPos.x);
            float y1 = (float)((double)pos.getY() - camPos.y);
            float z1 = (float)((double)pos.getZ() - camPos.z);
            if (!data.hasTimer()) {
                int lineColor = ColorUtil.replAlpha(ColorUtil.getColor(255, 100, 100, 255), 0.9f);
                VertexConsumer lineBuffer = immediate.getBuffer(LINE_LAYER);
                this.drawEdges(lineBuffer, matrix, x1 - 0.01f, y1 - 0.01f, z1 - 0.01f, 1.02f, 1.02f, 1.02f, lineColor);
                continue;
            }
            int color = this.getTimerColor(data);
            int cB = ColorUtil.replAlpha(color, 0.8f);
            int cT = ColorUtil.replAlpha(color, 0.0f);
            this.drawGradientBox(buffer, matrix, x1, y1, z1, x1 + 1.0f, y1 + 1.0f, z1 + 1.0f, cB, cT);
        }
        immediate.draw();
    }

    private void drawEdges(net.minecraft.client.render.VertexConsumer b, Matrix4f m,
                           float x1, float y1, float z1, float dx, float dy, float dz, int color) {
        float x2 = x1 + dx;
        float y2 = y1 + dy;
        float z2 = z1 + dz;
        b.vertex((Matrix4fc)m, x1, y1, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y1, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y1, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y1, z2).color(color);
        b.vertex((Matrix4fc)m, x2, y1, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y1, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y1, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y1, z1).color(color);
        b.vertex((Matrix4fc)m, x1, y2, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y2, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y2, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y2, z2).color(color);
        b.vertex((Matrix4fc)m, x2, y2, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y2, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y2, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y2, z1).color(color);
        b.vertex((Matrix4fc)m, x1, y1, z1).color(color);
        b.vertex((Matrix4fc)m, x1, y2, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y1, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y2, z1).color(color);
        b.vertex((Matrix4fc)m, x2, y1, z2).color(color);
        b.vertex((Matrix4fc)m, x2, y2, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y1, z2).color(color);
        b.vertex((Matrix4fc)m, x1, y2, z2).color(color);
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player == null || mc.world == null || this.trackedChests.isEmpty()) {
            return;
        }
        if (!this.isInWardenZone() || mc.options.hudHidden) {
            return;
        }
        Font font = Fonts.sf_medium;
        float fontSize = 8.0f;
        Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();
        for (Map.Entry<net.minecraft.util.math.BlockPos, ChestData> entry : this.trackedChests.entrySet()) {
            BlockPos pos = entry.getKey();
            ChestData data = entry.getValue();
            if (!data.hasTimer()) {
                continue;
            }
            Vec3d worldPos = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
            if (camPos.distanceTo(worldPos) > 64.0) {
                continue;
            }
            Vec3d screen = Projection.worldSpaceToScreenSpace(worldPos);
            if (screen.z <= 0.0 || screen.z >= 1.0) {
                continue;
            }
            int totalSec = Math.max(0, (int) data.getRemainingSeconds());
            String text = String.format("%02d:%02d", totalSec / 60, totalSec % 60);
            float wr = font.getWidth(text, fontSize) + 14.0f;
            float h = 12.0f;
            float x = (float) screen.x - wr / 2.0f;
            float y = (float) screen.y - h - 6.0f;
            RenderUtil.Blur.blur(x, y, wr, h, 1, 4, ColorUtil.getColor(11, 11, 13, 170));
            RenderUtil.Render2D.outline(x, y, wr, h, 0.5F, ColorUtil.getColor(255, 255, 255, 60), 4);
            font.drawCentered(text, x + wr / 2.0f, y + 2.2F, fontSize, ColorUtil.getColor(255, 255, 255, 255));
        }
    }

    private String formatSeconds(int totalSec) {
        if (totalSec <= 0) {
            return "0:00";
        }
        int m = totalSec / 60;
        int s = totalSec % 60;
        return String.format("%d:%02d", m, s);
    }

    private int getTimerColor(ChestData data) {
        if (!data.hasTimer()) {
            return COLOR_UNKNOWN;
        }
        float remaining = data.getRemainingSeconds();
        if (remaining <= 0.0f) {
            float pulse = (float)(Math.sin((double)System.currentTimeMillis() / 200.0) * 0.3 + 0.7);
            int g = (int)(255.0f * pulse);
            return ColorUtil.getColor(0, g, (int)(128.0f * pulse), 220);
        }
        if (remaining > 120.0f) {
            return COLOR_RED;
        }
        if (remaining > 20.0f) {
            float factor = 1.0f - (remaining - 20.0f) / 100.0f;
            return ColorUtil.interpolateColor(COLOR_RED, COLOR_YELLOW, factor);
        }
        float factor = 1.0f - remaining / 20.0f;
        return ColorUtil.interpolateColor(COLOR_YELLOW, COLOR_GREEN, factor);
    }

    private void drawGradientBox(net.minecraft.client.render.VertexConsumer b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int cB, int cT) {
        b.vertex((Matrix4fc)m, x1, y1, z1).color(cB);
        b.vertex((Matrix4fc)m, x2, y1, z1).color(cB);
        b.vertex((Matrix4fc)m, x2, y1, z2).color(cB);
        b.vertex((Matrix4fc)m, x1, y1, z2).color(cB);
        b.vertex((Matrix4fc)m, x1, y2, z1).color(cT);
        b.vertex((Matrix4fc)m, x1, y2, z2).color(cT);
        b.vertex((Matrix4fc)m, x2, y2, z2).color(cT);
        b.vertex((Matrix4fc)m, x2, y2, z1).color(cT);
        b.vertex((Matrix4fc)m, x1, y1, z1).color(cB);
        b.vertex((Matrix4fc)m, x1, y2, z1).color(cT);
        b.vertex((Matrix4fc)m, x2, y2, z1).color(cT);
        b.vertex((Matrix4fc)m, x2, y1, z1).color(cB);
        b.vertex((Matrix4fc)m, x1, y1, z2).color(cB);
        b.vertex((Matrix4fc)m, x2, y1, z2).color(cB);
        b.vertex((Matrix4fc)m, x2, y2, z2).color(cT);
        b.vertex((Matrix4fc)m, x1, y2, z2).color(cT);
        b.vertex((Matrix4fc)m, x1, y1, z1).color(cB);
        b.vertex((Matrix4fc)m, x1, y1, z2).color(cB);
        b.vertex((Matrix4fc)m, x1, y2, z2).color(cT);
        b.vertex((Matrix4fc)m, x1, y2, z1).color(cT);
        b.vertex((Matrix4fc)m, x2, y1, z1).color(cB);
        b.vertex((Matrix4fc)m, x2, y2, z1).color(cT);
        b.vertex((Matrix4fc)m, x2, y2, z2).color(cT);
        b.vertex((Matrix4fc)m, x2, y1, z2).color(cB);
    }

    private static class ChestData {
        final net.minecraft.util.math.BlockPos pos;
        long readyAtMs = -1L;
        long lastHologramUpdateMs = 0L;
        boolean hologramVisible = false;
        long lastReadSeconds = -1L;

        ChestData(net.minecraft.util.math.BlockPos pos) {
            this.pos = pos;
        }

        void updateFromHologram(long remainingSeconds) {
            this.hologramVisible = true;
            this.lastHologramUpdateMs = System.currentTimeMillis();
            long newReadyAt = System.currentTimeMillis() + remainingSeconds * 1000L;
            if (this.readyAtMs == -1L) {
                this.readyAtMs = newReadyAt;
                this.lastReadSeconds = remainingSeconds;
            } else {
                float currentEstimate = this.getRemainingSeconds();
                float diff = Math.abs(currentEstimate - (float)remainingSeconds);
                if (diff > 3.0f) {
                    this.readyAtMs = newReadyAt;
                }
                this.lastReadSeconds = remainingSeconds;
            }
        }

        boolean hasTimer() {
            return this.readyAtMs > 0L;
        }

        float getRemainingSeconds() {
            if (this.readyAtMs <= 0L) {
                return -1.0f;
            }
            float remaining = (float)(this.readyAtMs - System.currentTimeMillis()) / 1000.0f;
            return Math.max(0.0f, remaining);
        }

        void reset() {
            this.readyAtMs = -1L;
            this.hologramVisible = false;
            this.lastReadSeconds = -1L;
        }
    }
}

