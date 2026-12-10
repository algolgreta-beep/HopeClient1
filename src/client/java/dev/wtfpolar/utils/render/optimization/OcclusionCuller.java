package dev.wtfpolar.utils.render.optimization;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

public final class OcclusionCuller {
    private static final int[] BUDGET = {16, 24, 32};
    private static final long[] HIDDEN_TTL = {150L, 120L, 90L};
    private static final long[] VISIBLE_TTL = {450L, 350L, 250L};
    private static final double MIN_DIST_SQ = 64.0;
    private static final double MAX_ENTITY_SIZE = 6.0;
    private static final int MAX_RAY_STEPS = 172;
    private static final int EXPOSED_RAY_STEPS = 512;
    private static final long EXPOSED_HIDDEN_TTL = 100L;
    private static final long EXPOSED_VISIBLE_TTL = 200L;

    private static final Int2ObjectOpenHashMap<Entry> CACHE = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<Entry> EXPOSED_CACHE = new Int2ObjectOpenHashMap<>();
    private static final BlockPos.Mutable POS = new BlockPos.Mutable();

    private static ClientWorld lastLevel;
    private static int checksThisFrame;
    private static long lastSweep;

    private OcclusionCuller() {
    }

    public static void beginFrame() {
        MinecraftClient mc = MinecraftClient.getInstance();
        checksThisFrame = 0;
        if (mc.world != lastLevel) {
            CACHE.clear();
            EXPOSED_CACHE.clear();
            lastLevel = mc.world;
        }
        long now = System.currentTimeMillis();
        if (now - lastSweep > 5000L) {
            lastSweep = now;
            CACHE.int2ObjectEntrySet().removeIf(entry -> now - entry.getValue().next > 5000L);
            EXPOSED_CACHE.int2ObjectEntrySet().removeIf(entry -> now - entry.getValue().next > 5000L);
        }
    }

    public static boolean isExposed(Entity entity, double camX, double camY, double camZ) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld level = mc.world;
        if (level == null || entity == null || entity == mc.player) return true;

        long now = System.currentTimeMillis();
        Entry entry = EXPOSED_CACHE.get(entity.getId());
        if (entry != null && now < entry.next) return entry.visible;

        Box box = entity.getBoundingBox().expand(0.05);
        boolean visible = raycastVisible(level, camX, camY, camZ, box, EXPOSED_RAY_STEPS, true);
        if (entry == null) {
            entry = new Entry();
            EXPOSED_CACHE.put(entity.getId(), entry);
        }
        entry.visible = visible;
        entry.next = now + (visible ? EXPOSED_VISIBLE_TTL : EXPOSED_HIDDEN_TTL)
                + (entity.getId() * 17 & 0x1F);
        return visible;
    }

    public static boolean isVisible(Entity entity, double camX, double camY, double camZ, int tier) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld level = mc.world;
        if (level == null || entity == mc.player || entity.isGlowing() || entity instanceof PlayerEntity) {
            return true;
        }

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        if (dx * dx + dy * dy + dz * dz < MIN_DIST_SQ) return true;

        Box box = entity.getBoundingBox();
        if (box.getLengthX() > MAX_ENTITY_SIZE || box.getLengthY() > MAX_ENTITY_SIZE
                || box.getLengthZ() > MAX_ENTITY_SIZE) {
            return true;
        }

        int t = MathHelper.clamp(tier, 0, 2);
        long now = System.currentTimeMillis();
        Entry entry = CACHE.get(entity.getId());
        if (entry != null && now < entry.next) return entry.visible;
        if (checksThisFrame >= BUDGET[t]) return entry == null || entry.visible;

        checksThisFrame++;
        boolean visible = raycastVisible(level, camX, camY, camZ, box.expand(0.1), MAX_RAY_STEPS, false);
        if (entry == null) {
            entry = new Entry();
            CACHE.put(entity.getId(), entry);
        }
        entry.visible = visible;
        entry.next = now + (visible ? VISIBLE_TTL[t] : HIDDEN_TTL[t])
                + (entity.getId() * 31 & 0x3F);
        return visible;
    }

    private static boolean raycastVisible(ClientWorld level, double x0, double y0, double z0,
                                          Box box, int maxSteps, boolean blockedOnOverflow) {
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerY = (box.minY + box.maxY) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        if (!sightBlocked(level, x0, y0, z0, centerX, centerY, centerZ, maxSteps, blockedOnOverflow)) {
            return true;
        }

        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? box.minX : box.maxX;
            double y = (i & 2) == 0 ? box.minY : box.maxY;
            double z = (i & 4) == 0 ? box.minZ : box.maxZ;
            if (!sightBlocked(level, x0, y0, z0, x, y, z, maxSteps, blockedOnOverflow)) return true;
        }

        double midY = (box.minY + box.maxY) * 0.5;
        for (int i = 0; i < 4; i++) {
            double x = (i & 1) == 0 ? box.minX : box.maxX;
            double z = (i & 2) == 0 ? box.minZ : box.maxZ;
            if (!sightBlocked(level, x0, y0, z0, x, midY, z, maxSteps, blockedOnOverflow)) return true;
        }
        return false;
    }

    private static boolean sightBlocked(ClientWorld level, double x0, double y0, double z0,
                                        double x1, double y1, double z1, int maxSteps,
                                        boolean blockedOnOverflow) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        int x = MathHelper.floor(x0);
        int y = MathHelper.floor(y0);
        int z = MathHelper.floor(z0);
        int endX = MathHelper.floor(x1);
        int endY = MathHelper.floor(y1);
        int endZ = MathHelper.floor(z1);
        int stepX = dx > 0.0 ? 1 : (dx < 0.0 ? -1 : 0);
        int stepY = dy > 0.0 ? 1 : (dy < 0.0 ? -1 : 0);
        int stepZ = dz > 0.0 ? 1 : (dz < 0.0 ? -1 : 0);
        double deltaX = stepX == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dx);
        double deltaY = stepY == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dy);
        double deltaZ = stepZ == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dz);
        double maxX = stepX == 0 ? Double.MAX_VALUE
                : (stepX > 0 ? Math.floor(x0) + 1.0 - x0 : x0 - Math.floor(x0)) * deltaX;
        double maxY = stepY == 0 ? Double.MAX_VALUE
                : (stepY > 0 ? Math.floor(y0) + 1.0 - y0 : y0 - Math.floor(y0)) * deltaY;
        double maxZ = stepZ == 0 ? Double.MAX_VALUE
                : (stepZ > 0 ? Math.floor(z0) + 1.0 - z0 : z0 - Math.floor(z0)) * deltaZ;

        for (int i = 0; i < maxSteps; i++) {
            if (Math.min(maxX, Math.min(maxY, maxZ)) >= 1.0) return false;
            if (maxX <= maxY && maxX <= maxZ) {
                x += stepX;
                maxX += deltaX;
            } else if (maxY <= maxZ) {
                y += stepY;
                maxY += deltaY;
            } else {
                z += stepZ;
                maxZ += deltaZ;
            }
            if (x == endX && y == endY && z == endZ) return false;

            BlockState state = level.getBlockState(POS.set(x, y, z));
            if (!state.isAir() && state.isOpaque()) return true;
        }
        return blockedOnOverflow;
    }

    private static final class Entry {
        private boolean visible = true;
        private long next;
    }
}
