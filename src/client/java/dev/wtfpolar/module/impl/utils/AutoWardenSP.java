package dev.wtfpolar.module.impl.utils;
import dev.wtfpolar.module.impl.render.WardenESP;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.WallHangingSignBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.BossBarS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.manager.rotation.FreeLookUtil;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;

import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.math.MathUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(name = "AutoWardenSP", desc = "Авто лут данжа вардена на SpookyTime через Baritone", category = Category.PVE)
public class AutoWardenSP extends Module {

    public final StringSetting homeName = new StringSetting(this, "Название дома на базе", "дом");
    public final StringSetting warpName = new StringSetting(this, "Название варпа на вардене", "варден");
    public final SliderSetting chestsBeforeHome = new SliderSetting(this, "Сундуков до дома", 2, 1, 10, 1);
    public final ButtonSetting rememberHome = new ButtonSetting(this, "Запомнить дом здесь", () -> {
        if (mc.player != null && mc.world != null && !inZone(mc.player.getEntityPos())) {
            rememberHomePosition();
            chat("§aПоложение дома сохранено");
        } else chat("§eСначала встаньте дома, вне данжа");
    });
    public final SliderSetting lootDelay = new SliderSetting(this, "Задержка лута (мс)", 190.0F, 90.0F, 500.0F, 10.0F);
    public final BooleanSetting autoEat = new BooleanSetting(this, "Автоматически использовать еду", true);
    public final BooleanSetting speedPotion = new BooleanSetting(this, "Использовать зелье скорости", true);

    private enum State {
        TELEPORT, HOME_LOOT, DUNGEON, ESCAPE, WAIT_PVP, HOME_DUMP
    }

    private record Click(int slot, int button, SlotActionType type) {
    }

    private static class ChestData {
        long readyAtMs = -1;

        void update(long remainingSeconds) {
            long now = System.currentTimeMillis();
            long newReadyAt = now + remainingSeconds * 1000L;
            if (readyAtMs < 0 || Math.abs(remaining() - remainingSeconds) > 3) {
                readyAtMs = newReadyAt;
            }
        }

        void markFree() {
            readyAtMs = System.currentTimeMillis();
        }

        void reset() {
            readyAtMs = -1;
        }

        float remaining() {
            if (readyAtMs < 0) return -1;
            return Math.max(0, (readyAtMs - System.currentTimeMillis()) / 1000f);
        }
    }

    private static final Pattern PVP_PATTERN = Pattern.compile("PvP-режим активен,\\s*до конца\\s*(\\d{1,2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})");
    private static final Pattern SEC_PATTERN = Pattern.compile("(\\d+)\\s*(с|s|сек|sec)");
    private static final int READY_SECONDS = 15;


    private State state = State.TELEPORT;
    private int tickCounter;
    private int stateDelay;
    private String tpCmd;
    private Boolean tpZone;
    private State tpNext;
    private Vec3d tpFrom;
    private boolean tpSent;
    private int tpWait, tpTicks, tpSentAt, tpRetries;
    private volatile boolean homeTeleportReceived;
    private int homeStableTicks;
    private Vec3d homeLastPosition;
    private String tpDimension;
    private final Map<String, HomeLocation> homeLocations = new HashMap<>();
    private record HomeLocation(String dimension, Vec3d position) {}
    private BlockPos target;
    private int openDelay = -1, aimTicks, waitScreen, attempts, targetTicks;
    private final Map<BlockPos, Integer> blocked = new HashMap<>();
    private final Set<BlockPos> dumpFull = new HashSet<>();
    private final Set<BlockPos> trialChests = new HashSet<>();
    private final Map<BlockPos, ChestData> chests = new HashMap<>();
    private final Map<UUID, String> bossBars = new ConcurrentHashMap<>();
    private final BossBarS2CPacket.Consumer bossConsumer = new BossBarS2CPacket.Consumer() {
        @Override
        public void add(UUID uuid, Text name, float percent, BossBar.Color color, BossBar.Style style,
                        boolean darkenSky, boolean dragonMusic, boolean thickenFog) {
            bossBars.put(uuid, name.getString());
        }

        @Override
        public void remove(UUID uuid) {
            bossBars.remove(uuid);
        }

        @Override
        public void updateName(UUID uuid, Text name) {
            bossBars.put(uuid, name.getString());
        }
    };
    private int screenSyncId = -1;
    private final ArrayDeque<Click> queue = new ArrayDeque<>();
    private int actDelay, closeDelay = -1;
    private int lootedCount;
    private int lootInventoryBefore;
    private boolean inventoryFull, seeded;
    private final Set<UUID> seenPlayers = new HashSet<>();
    private Map<Item, Integer> baseline;
    private long nextLootClickAt;
    private int scanCooldown;
    private int timerCooldown;
    private BlockPos exploreGoal;
    private int patrolIndex = -1, exploreStarted;
    private int escapeTicks, pvpClear = -1, escapeRepath, fleeRepath;
    private boolean fleeing;
    private int pauseTicks, nextPause = 150;
    private final Map<BlockPos, Integer> dangerSpots = new HashMap<>();
    private int deathTicks, deathWait, stuckTicks;
    private boolean needRestart;
    private Vec3d lastPos;
    private BlockPos pathGoal;
    private int pathCooldown;
    private int consumeSlot = -1, consumeTicks, consumePhase;
    private boolean speedPending;

    @Override
    public void onEnable() {
        super.onEnable();
        if (!AutoWardenSPBaritone.isAvailable()) {
            chat("§cBaritone не найден, модуль выключен");
            setEnabled(false, false);
            return;
        }
        WardenESP esp = WardenESP.get();
        if (esp != null && !esp.isEnabled()) esp.setEnabled(true);
        configureBaritone();
        loadHomePositions();
        resetAll();
        startTeleport("home " + homeName.getValue().trim(), false, State.HOME_LOOT);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        cancelBaritone();
        releaseControls();
        resetAll();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend()) return;
        if (state == State.TELEPORT && tpSent && event.getPacket() instanceof PlayerPositionLookS2CPacket)
            homeTeleportReceived = true;
        if (event.getPacket() instanceof BossBarS2CPacket packet) {
            try {
                packet.accept(bossConsumer);
            } catch (Throwable ignored) {
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        bossBars.clear();
        chests.clear();
        blocked.clear();
        cancelBaritone();
        queue.clear();
        screenSyncId = -1;
    }

    private void resetAll() {
        tickCounter = 0;
        patrolIndex = -1;
        stateDelay = 0;
        target = null;
        blocked.clear();
        chests.clear();
        trialChests.clear();
        bossBars.clear();
        dumpFull.clear();
        seenPlayers.clear();
        queue.clear();
        screenSyncId = -1;
        lootedCount = 0;
        nextLootClickAt = 0L;
        inventoryFull = false;
        seeded = false;
        baseline = null;
        exploreGoal = null;
        pathGoal = null;
        consumeSlot = -1;
        consumePhase = 0;
        speedPending = false;
        pvpClear = -1;
        tpRetries = 0;
    }

    private void configureBaritone() {
        AutoWardenSPBaritone.configure();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }
        if (mc.player.isDead()) {
            needRestart = true;
            if (deathWait == 0) deathWait = MathUtil.randomInt(30, 70);
            if (++deathTicks > deathWait) {
                mc.player.requestRespawn();
                deathTicks = 0;
                deathWait = 0;
            }
            return;
        }
        deathTicks = 0;
        deathWait = 0;
        if (needRestart) {
            needRestart = false;
            cancelBaritone();
            queue.clear();
            screenSyncId = -1;
            consumePhase = 0;
            mc.options.useKey.setPressed(false);
            lootedCount = 0;
            fleeing = false;
            dangerSpots.clear();
            startTeleport("home " + homeName.getValue().trim(), false, State.HOME_LOOT);
            return;
        }
        tickCounter++;
        if (pathCooldown > 0) pathCooldown--;

        if ((state == State.HOME_LOOT || state == State.HOME_DUMP) && !isAtHome()) {
            State resume = state;
            releaseControls();
            queue.clear();
            screenSyncId = -1;
            chat("§eМы не дома, возвращаюсь на базу");
            startTeleport("home " + homeName.getValue().trim(), false, resume);
            return;
        }

        if (tickConsume()) return;
        if (stateDelay > 0) {
            stateDelay--;
            return;
        }
        if (mc.currentScreen == null) maybeStartConsume();

        switch (state) {
            case TELEPORT -> tickTeleport();
            case HOME_LOOT -> tickHomeLoot();
            case DUNGEON -> tickDungeon();
            case ESCAPE -> tickEscape();
            case WAIT_PVP -> tickWaitPvp();
            case HOME_DUMP -> tickHomeDump();
        }
    }

    private void startTeleport(String cmd, Boolean expectZone, State next) {
        tpCmd = cmd;
        tpZone = expectZone;
        tpNext = next;
        tpSent = false;
        tpWait = MathUtil.randomInt(15, 40);
        tpTicks = 0;
        tpSentAt = 0;
        tpFrom = mc.player == null ? Vec3d.ZERO : mc.player.getEntityPos();
        tpDimension = mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
        homeTeleportReceived = false;
        homeStableTicks = 0;
        homeLastPosition = null;
        target = null;
        cancelBaritone();
        state = State.TELEPORT;
    }

    private void tickTeleport() {
        tpTicks++;
        boolean goingHome = tpNext == State.HOME_LOOT || tpNext == State.HOME_DUMP;
        if (goingHome && !tpSent && isAtHome() && !pvpActive()) {
            tpRetries = 0;
            onTeleported();
            return;
        }
        if (!tpSent) {
            if (--tpWait <= 0 && mc.currentScreen == null && !pvpActive()) {
                mc.player.networkHandler.sendChatCommand(tpCmd);
                tpSent = true;
                tpSentAt = tpTicks;
            }
            return;
        }
        boolean moved = mc.player.getEntityPos().distanceTo(tpFrom) > 8.0;
        boolean zoneOk = tpZone == null || inZone(mc.player.getEntityPos()) == tpZone;
        boolean changedDimension = !tpDimension.equals(mc.world.getRegistryKey().getValue().toString());
        boolean arrived;
        if (goingHome) {
            Vec3d position = mc.player.getEntityPos();
            homeStableTicks = homeLastPosition != null && position.squaredDistanceTo(homeLastPosition) < 0.04
                    ? homeStableTicks + 1 : 0;
            homeLastPosition = position;
            if (!homeLocations.containsKey(homeKey()) && zoneOk && homeTeleportReceived && homeStableTicks >= 10
                    && (moved || changedDimension || scanChests(16).stream().anyMatch(this::hasSign)))
                rememberHomePosition();
            arrived = isAtHome() && homeStableTicks >= 10;
        } else {
            arrived = zoneOk && (moved || changedDimension);
        }
        if (arrived) {
            tpRetries = 0;
            onTeleported();
            return;
        }
        if (tpTicks - tpSentAt > 240) {
            if (++tpRetries > 4) {
                chat("§cТелепорт §f/" + tpCmd + "§c не удался, модуль выключен");
                setEnabled(false);
                return;
            }
            tpSent = false;
            tpWait = MathUtil.randomInt(20, 60);
        }
    }

    private void onTeleported() {
        seenPlayers.clear();
        seeded = false;
        scanCooldown = 0;
        timerCooldown = 0;
        lastPos = null;
        stuckTicks = 0;
        fleeing = false;
        blocked.clear();
        cancelBaritone();
        state = tpNext;
        stateDelay = MathUtil.randomInt(20, 40);
        if (state == State.DUNGEON) {
            lootedCount = 0;
            inventoryFull = false;
            snapshotInventory();
            if (speedPotion.getValue()) speedPending = true;
        }
        if (state == State.HOME_LOOT || state == State.HOME_DUMP) dumpFull.clear();
    }

    private void tickHomeLoot() {
        if (mc.currentScreen instanceof GenericContainerScreen) {
            tickScreen();
            return;
        }
        if (!autoEat.getValue() && !speedPotion.getValue()) {
            startTeleport("warp " + warpName.getValue().trim(), true, State.DUNGEON);
            return;
        }
        if (target == null) {
            BlockPos chest = null;
            for (BlockPos p : scanChests(16)) {
                if (isBlocked(p) || !hasSign(p)) continue;
                chest = p;
                break;
            }
            if (chest == null) {
                if (++scanCooldown > 60) {
                    scanCooldown = 0;
                    chat("§eСундук с табличкой не найден, иду на варп без припасов");
                    startTeleport("warp " + warpName.getValue().trim(), true, State.DUNGEON);
                }
                return;
            }
            scanCooldown = 0;
            setTarget(chest);
        }
        tickOpen(true);
    }

    private void tickDungeon() {
        WardenEntity warden = nearestWarden(48.0);
        if (warden != null) {
            double d = mc.player.distanceTo(warden);
            boolean dark = mc.player.hasStatusEffect(StatusEffects.DARKNESS);
            if (d < 16.0 || (dark && d < 28.0)) {
                startEscape();
                return;
            }
            dangerSpots.put(warden.getBlockPos().toImmutable(), tickCounter + 1200);
            if (d < 30.0 || (fleeing && d < 40.0)) {
                fleeing = true;
                if (mc.currentScreen != null) mc.player.closeHandledScreen();
                target = null;
                if (--fleeRepath <= 0) {
                    fleeRepath = 15;
                    runAway();
                }
                return;
            }
        }
        fleeing = false;
        if (mc.currentScreen instanceof GenericContainerScreen) {
            tickScreen();
            return;
        }
        if (++stuckTicks >= 100) {
            stuckTicks = 0;
            Vec3d now = mc.player.getEntityPos();
            boolean waiting = target != null && mc.player.getEyePos().distanceTo(target.toCenterPos()) <= 4.0;
            if (lastPos != null && now.distanceTo(lastPos) < 1.0 && !waiting) {
                if (target != null) block(target, 600);
                target = null;
                cancelBaritone();
            }
            lastPos = now;
        }
        if (!seeded) {
            seeded = true;
            for (PlayerEntity p : nearbyPlayers(6.0)) seenPlayers.add(p.getUuid());
        }
        if (lootedCount >= MathHelper.clamp(Math.round(chestsBeforeHome.getValue()), 1, 10) || inventoryFull || mc.player.getHealth() < 8.0F) {
            startEscape();
            return;
        }
        for (PlayerEntity p : nearbyPlayers(6.0)) {
            if (seenPlayers.add(p.getUuid())) {
                startEscape();
                return;
            }
        }

        if (--timerCooldown <= 0) {
            timerCooldown = 5;
            updateTimers();
        }

        if (waitScreen <= 0 && --scanCooldown <= 0) {
            scanCooldown = 10;
            if (target != null && (isBlocked(target) || !eligible(target, 20.0) || nearWarden(target, 24.0))) target = null;
            BlockPos best = pickDungeonTarget();
            if (best != null && (target == null || isReady(best) && !isReady(target))) setTarget(best);
        }

        if (target != null) {
            exploreGoal = null;
            tickOpen(isReady(target));
        } else {
            explore();
        }
    }

    private void updateTimers() {
        WardenESP esp = WardenESP.get();
        if (esp == null) return;
        if (!esp.isEnabled()) esp.setEnabled(true);
        List<BlockPos> visibleChests = esp.scanChests();
        chests.keySet().retainAll(visibleChests);
        for (BlockPos p : visibleChests) {
            if (!inZone(p.toCenterPos())) continue;
            List<ArmorStandEntity> stands = standsAround(p);
            if (isOpenedDungeonChest(p)) { chests.remove(p); continue; }
            if (hasTrialLabel(trialEntities(p))) {
                trialChests.add(p);
                BlockPos other = otherHalf(p);
                if (other != null) trialChests.add(other.toImmutable());
                chests.remove(p);
                continue;
            }
            if (trialChests.contains(p)) continue;
            ChestData data = chests.computeIfAbsent(p, k -> new ChestData());
            long remaining = esp.getRemainingTime(p);
            if (remaining >= 0) data.update((remaining + 999L) / 1000L);
            else data.markFree();
        }
        chests.keySet().removeIf(p -> mc.world.getChunkManager().isChunkLoaded(p.getX() >> 4, p.getZ() >> 4)
                && !(mc.world.getBlockState(p).getBlock() instanceof ChestBlock));
    }

    private double travelSeconds(BlockPos p) {
        return mc.player.getEntityPos().distanceTo(p.toCenterPos()) / 5.0;
    }

    private boolean eligible(BlockPos p) {
        return eligible(p, 0.0);
    }

    private boolean eligible(BlockPos p, double slack) {
        ChestData data = chests.get(p);
        if (data == null || isOpenedDungeonChest(p)) return false;
        float rem = data.remaining();
        return rem >= 0 && rem <= READY_SECONDS;
    }

    private boolean isReady(BlockPos p) {
        ChestData data = chests.get(p);
        if (data == null || data.remaining() > 0.5F) return false;
        List<ArmorStandEntity> stands = standsAround(p);
        return stands.isEmpty() || minSeconds(stands) == 0;
    }

    private BlockPos pickDungeonTarget() {
        BlockPos best = null;
        int bestTier = Integer.MAX_VALUE;
        double bestDistance = Double.MAX_VALUE;
        for (Map.Entry<BlockPos, ChestData> entry : chests.entrySet()) {
            BlockPos position = entry.getKey();
            if (isBlocked(position) || !eligible(position) || nearWarden(position, 24.0)) continue;
            double distance = mc.player.getEyePos().squaredDistanceTo(position.toCenterPos());
            float remaining = entry.getValue().remaining();
            int tier = remaining <= 0.5F ? (distance <= 25.0 ? 0 : distance <= 144.0 ? 2 : 4)
                    : remaining <= 5.0F && distance <= 144.0 ? 1 : 3;
            double height = position.getY() + 0.5 - mc.player.getEyeY();
            double score = distance + (height > 0 ? height * height : 0);
            if (tier < bestTier || tier == bestTier && score < bestDistance) {
                bestTier = tier;
                bestDistance = score;
                best = position;
            }
        }
        return best;
    }

    private boolean isOpenedDungeonChest(BlockPos chest) {
        for (Entity entity : trialEntities(chest)) {
            String label = net.minecraft.util.Formatting.strip(entity.getName().getString());
            if (label == null) continue;
            label = label.toLowerCase(java.util.Locale.ROOT);
            if (label.contains("сундук открыт") || label.contains("закроется через")) return true;
        }
        return false;
    }

    private void explore() {
        if (exploreGoal != null) {
            double dx = mc.player.getX() - exploreGoal.getX();
            double dz = mc.player.getZ() - exploreGoal.getZ();
            if (dx * dx + dz * dz >= 9.0 && tickCounter - exploreStarted < 500
                    && (AutoWardenSPBaritone.isCustomGoalActive() || pathCooldown > 0)) return;
        }
        double centerX = mc.player.getX() < 0 ? -2000 : 2000;
        double centerZ = mc.player.getZ() < 0 ? -2000 : 2000;
        WardenESP esp = WardenESP.get();
        if (esp != null) {
            double x = 0, z = 0;
            int count = 0;
            for (BlockPos chest : esp.scanChests()) {
                if (!inZone(chest.toCenterPos())) continue;
                x += chest.getX(); z += chest.getZ(); count++;
            }
            if (count > 0) { centerX = x / count; centerZ = z / count; }
        }
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = java.util.concurrent.ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            double radius = java.util.concurrent.ThreadLocalRandom.current().nextDouble(6, 40);
            BlockPos point = BlockPos.ofFloored(centerX + Math.cos(angle) * radius,
                    mc.player.getY(), centerZ + Math.sin(angle) * radius);
            if (!inZone(point.toCenterPos()) || nearWarden(point, 24.0)) continue;
            exploreGoal = point;
            exploreStarted = tickCounter;
            releaseRotation();
            AutoWardenSPBaritone.goToXZ(point.getX(), point.getZ());
            pathCooldown = 40;
            return;
        }
        cancelBaritone();
    }

    private void startEscape() {
        if (mc.currentScreen != null) mc.player.closeHandledScreen();
        target = null;
        state = State.ESCAPE;
        escapeTicks = MathUtil.randomInt(50, 90);
        escapeRepath = 0;
        cancelBaritone();
    }

    private void runAway() {
        List<BlockPos> from = new ArrayList<>();
        for (PlayerEntity p : nearbyPlayers(40.0)) from.add(p.getBlockPos());
        for (WardenEntity w : wardens(56.0)) from.add(w.getBlockPos());
        if (from.isEmpty()) return;
        releaseRotation();
        AutoWardenSPBaritone.runAway(from.toArray(new BlockPos[0]), 35.0);
    }

    private void tickEscape() {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            return;
        }
        if (escapeRepath-- <= 0) {
            escapeRepath = 20;
            runAway();
        }
        if (--escapeTicks <= 0) {
            state = State.WAIT_PVP;
            pvpClear = -1;
        }
    }

    private void tickWaitPvp() {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            return;
        }
        if (pvpActive()) {
            pvpClear = -1;
            if (escapeRepath-- <= 0) {
                escapeRepath = 20;
                if (!nearbyPlayers(10.0).isEmpty()) runAway();
            }
            return;
        }
        if (pvpClear < 0) pvpClear = MathUtil.randomInt(15, 40);
        if (--pvpClear > 0) return;
        pvpClear = -1;
        startTeleport("home " + homeName.getValue().trim(), false, State.HOME_DUMP);
    }

    private boolean pvpActive() {
        for (String name : bossBars.values()) {
            if (PVP_PATTERN.matcher(name).find()) return true;
        }
        return false;
    }

    private void tickHomeDump() {
        if (mc.currentScreen instanceof GenericContainerScreen) {
            tickScreen();
            return;
        }
        if (dumpIndexes(inventoryStacks()).isEmpty()) {
            state = State.HOME_LOOT;
            target = null;
            return;
        }
        if (target == null) {
            BlockPos chest = null;
            for (BlockPos p : scanChests(16)) {
                if (isBlocked(p) || dumpFull.contains(p) || hasSign(p)) continue;
                chest = p;
                break;
            }
            if (chest == null) {
                chat("§eНет свободного сундука без таблички, пропускаю выгрузку");
                state = State.HOME_LOOT;
                return;
            }
            setTarget(chest);
        }
        tickOpen(true);
    }

    private void setTarget(BlockPos p) {
        if (Objects.equals(target, p)) return;
        target = p;
        openDelay = -1;
        aimTicks = 0;
        waitScreen = 0;
        attempts = 0;
        targetTicks = 0;
    }

    private void tickOpen(boolean ready) {
        if (target == null) return;
        if (waitScreen > 0) {
            if (--waitScreen == 0 && !(mc.currentScreen instanceof GenericContainerScreen)) {
                if (++attempts >= 3) dropTarget(1200);
            }
            return;
        }
        if (ready && ++targetTicks > 1800) {
            dropTarget(1200);
            return;
        }
        if (state == State.HOME_LOOT && !hasSign(target) || state == State.HOME_DUMP && hasSign(target)) {
            dropTarget(20 * 600);
            return;
        }
        if (state == State.DUNGEON && (trialChests.contains(target) || hasTrialLabel(trialEntities(target)) || isOpenedDungeonChest(target))) {
            if (hasTrialLabel(trialEntities(target))) trialChests.add(target);
            dropTarget(isOpenedDungeonChest(target) ? 100 : 20 * 600);
            return;
        }
        Vec3d c = target.toCenterPos();
        if (mc.player.getEyePos().distanceTo(c) > 3.4) {
            goToBlock(target);
            return;
        }
        if (isPathing()) cancelBaritone();
        aim(c);
        if (!ready) return;

        HitResult h = mc.crosshairTarget;
        if (h instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && sameChest(hit.getBlockPos(), target)) {
            if (openDelay < 0) openDelay = MathUtil.randomInt(3, 8);
            if (--openDelay <= 0) {
                openDelay = -1;
                if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
                waitScreen = 25;
            }
        } else if (++aimTicks > 80) {
            dropTarget(1200);
        }
    }

    private void dropTarget(int blockTicks) {
        if (target != null) block(target, blockTicks);
        target = null;
        releaseRotation();
    }

    private void tickScreen() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) return;
        ScreenHandler h = screen.getScreenHandler();
        if (h.syncId != screenSyncId) {
            screenSyncId = h.syncId;
            queue.clear();
            actDelay = MathUtil.randomInt(4, 9);
            nextLootClickAt = System.currentTimeMillis() + actDelay * 50L;
            closeDelay = -1;
            planScreen(h);
            return;
        }
        if (actDelay > 0) {
            actDelay--;
            return;
        }
        if (System.currentTimeMillis() < nextLootClickAt) return;
        Click c = queue.poll();
        if (c != null) {
            mc.interactionManager.clickSlot(h.syncId, c.slot(), c.button(), c.type(), mc.player);
            actDelay = 0;
            nextLootClickAt = System.currentTimeMillis() + Math.max(50L, Math.round(lootDelay.getValue()));
            return;
        }
        if (closeDelay < 0) {
            closeDelay = MathUtil.randomInt(5, 10);
            return;
        }
        if (--closeDelay > 0) return;
        finishScreen(h);
    }

    private void planScreen(ScreenHandler h) {
        int size = h.slots.size() - 36;
        switch (state) {
            case DUNGEON -> {
                lootInventoryBefore = screenPlayerStacks(h, size).stream().mapToInt(ItemStack::getCount).sum();
                for (int i = 0; i < size; i++) {
                    if (h.getSlot(i).hasStack()) queue.add(new Click(i, 0, SlotActionType.QUICK_MOVE));
                }
            }
            case HOME_LOOT -> planSupplies(h, size);
            case HOME_DUMP -> {
                for (int idx : dumpIndexes(screenPlayerStacks(h, size))) {
                    queue.add(new Click(size + idx, 0, SlotActionType.QUICK_MOVE));
                }
            }
            default -> {
            }
        }
    }
    private void planSupplies(ScreenHandler h, int size) {
        int foodNeed = autoEat.getValue() ? MathUtil.randomInt(3, 4) : 0;
        boolean needPotion = speedPotion.getValue();
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < size; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (st.isEmpty()) continue;
            if (needPotion && isSpeedPotion(st)) {
                queue.add(new Click(i, 0, SlotActionType.QUICK_MOVE));
                needPotion = false;
                continue;
            }
            if (foodNeed > 0 && isFood(st)) {
                int take = Math.min(foodNeed, st.getCount());
                if (take >= st.getCount()) {
                    queue.add(new Click(i, 0, SlotActionType.QUICK_MOVE));
                } else {
                    int dst = emptyPlayerSlot(h, size, used);
                    if (dst < 0) continue;
                    used.add(dst);
                    queue.add(new Click(i, 0, SlotActionType.PICKUP));
                    for (int k = 0; k < take; k++) queue.add(new Click(dst, 1, SlotActionType.PICKUP));
                    queue.add(new Click(i, 0, SlotActionType.PICKUP));
                }
                foodNeed -= take;
            }
        }
    }

    private int emptyPlayerSlot(ScreenHandler h, int size, Set<Integer> used) {
        for (int i = h.slots.size() - 1; i >= size; i--) {
            if (!used.contains(i) && !h.getSlot(i).hasStack()) return i;
        }
        return -1;
    }

    private void finishScreen(ScreenHandler h) {
        int size = h.slots.size() - 36;
        switch (state) {
            case DUNGEON -> {
                for (int i = 0; i < size; i++) {
                    if (h.getSlot(i).hasStack()) {
                        inventoryFull = true;
                        break;
                    }
                }
                if (target != null) {
                    block(target, 20 * 90);
                    ChestData d = chests.get(target);
                    if (d != null) d.reset();
                    BlockPos o = otherHalf(target);
                    if (o != null && chests.get(o) != null) chests.get(o).reset();
                }
                if (screenPlayerStacks(h, size).stream().mapToInt(ItemStack::getCount).sum() > lootInventoryBefore)
                    lootedCount++;
            }
            case HOME_LOOT -> {
                if (target != null) block(target, 20 * 600);
                mc.player.closeHandledScreen();
                target = null;
                startTeleport("warp " + warpName.getValue().trim(), true, State.DUNGEON);
                return;
            }
            case HOME_DUMP -> {
                if (!dumpIndexes(screenPlayerStacks(h, size)).isEmpty() && target != null) {
                    dumpFull.add(target);
                    BlockPos other = otherHalf(target);
                    if (other != null) dumpFull.add(other);
                }
            }
            default -> {
            }
        }
        mc.player.closeHandledScreen();
        target = null;
        screenSyncId = -1;
        releaseRotation();
    }

    private void snapshotInventory() {
        baseline = new HashMap<>();
        for (ItemStack st : inventoryStacks()) {
            if (!st.isEmpty()) baseline.merge(st.getItem(), st.getCount(), Integer::sum);
        }
    }

    private List<ItemStack> inventoryStacks() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < 36; i++) list.add(mc.player.getInventory().getStack(i));
        return list;
    }

    private List<ItemStack> screenPlayerStacks(ScreenHandler h, int size) {
        List<ItemStack> list = new ArrayList<>();
        for (int i = size; i < h.slots.size(); i++) list.add(h.getSlot(i).getStack());
        return list;
    }
    private List<Integer> dumpIndexes(List<ItemStack> stacks) {
        Map<Item, Integer> own = new HashMap<>(baseline == null ? Map.of() : baseline);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack st = stacks.get(i);
            if (st.isEmpty()) continue;
            int left = own.getOrDefault(st.getItem(), 0);
            if (left >= st.getCount()) {
                own.put(st.getItem(), left - st.getCount());
                continue;
            }
            out.add(i);
        }
        return out;
    }

    private void maybeStartConsume() {
        if (consumePhase != 0 || mc.player.isUsingItem()) return;
        if (state == State.TELEPORT || state == State.ESCAPE) return;
        if (speedPending && state == State.DUNGEON) {
            speedPending = false;
            if (!mc.player.hasStatusEffect(StatusEffects.SPEED)) {
                int slot = findInventory(true);
                if (slot >= 0) beginConsume(slot);
            }
            return;
        }
        if (autoEat.getValue() && mc.player.getHungerManager().getFoodLevel() <= 13) {
            int slot = findInventory(false);
            if (slot >= 0) beginConsume(slot);
        }
    }

    private int findInventory(boolean potion) {
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isEmpty()) continue;
            if (potion ? isSpeedPotion(st) : isFood(st)) return i;
        }
        return -1;
    }

    private void beginConsume(int invSlot) {
        int hotbar = invSlot;
        if (invSlot >= 9) {
            hotbar = mc.player.getInventory().getSelectedSlot();
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, invSlot, hotbar,
                    SlotActionType.SWAP, mc.player);
        }
        consumeSlot = hotbar;
        consumeTicks = MathUtil.randomInt(2, 5);
        consumePhase = 1;
    }
    private boolean tickConsume() {
        if (consumePhase == 0) return false;
        if (mc.currentScreen != null) {
            mc.options.useKey.setPressed(false);
            consumePhase = 0;
            return false;
        }
        if (consumePhase == 1) {
            mc.player.getInventory().setSelectedSlot(consumeSlot);
            if (--consumeTicks > 0) return true;
            mc.options.useKey.setPressed(true);
            consumePhase = 2;
            consumeTicks = 0;
            return true;
        }
        consumeTicks++;
        if ((!mc.player.isUsingItem() && consumeTicks > 4) || consumeTicks > 50) {
            mc.options.useKey.setPressed(false);
            consumePhase = 0;
            stateDelay = Math.max(stateDelay, MathUtil.randomInt(5, 12));
        }
        return true;
    }

    private boolean isFood(ItemStack st) {
        return !st.isEmpty() && st.get(DataComponentTypes.FOOD) != null;
    }

    private boolean isSpeedPotion(ItemStack st) {
        if (st.getItem() != Items.POTION) return false;
        PotionContentsComponent contents = st.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance e : contents.getEffects()) {
            if (e.getEffectType().value() == StatusEffects.SPEED.value()) return true;
        }
        return false;
    }

    private List<BlockPos> scanChests(double radius) {
        List<BlockPos> out = new ArrayList<>();
        ChunkPos cp = mc.player.getChunkPos();
        int r = (int) Math.ceil(radius / 16.0) + 1;
        double r2 = radius * radius;
        Vec3d me = mc.player.getEntityPos();
        for (int cx = cp.x - r; cx <= cp.x + r; cx++) {
            for (int cz = cp.z - r; cz <= cp.z + r; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk;
                try {
                    chunk = mc.world.getChunk(cx, cz);
                } catch (Throwable ignored) {
                    continue;
                }
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity)) continue;
                    BlockPos p = be.getPos();
                    if (p.toCenterPos().squaredDistanceTo(me) <= r2) out.add(p.toImmutable());
                }
            }
        }
        out.sort((a, b) -> Double.compare(a.toCenterPos().squaredDistanceTo(me), b.toCenterPos().squaredDistanceTo(me)));
        return out;
    }

    private List<ArmorStandEntity> standsAround(BlockPos chest) {
        Box box = new Box(chest).expand(1.0, 0.0, 1.0).stretch(0.0, 3.0, 0.0);
        return mc.world.getEntitiesByClass(ArmorStandEntity.class, box, e -> true);
    }

    private List<Entity> trialEntities(BlockPos chest) {
        Box box = new Box(chest).expand(1.5, 0.0, 1.5).stretch(0.0, 6.0, 0.0);
        return mc.world.getEntitiesByClass(Entity.class, box, e -> e.hasCustomName());
    }

    private boolean hasTrialLabel(List<Entity> entities) {
        for (Entity en : entities) {
            if (en.getCustomName() == null) continue;
            String raw = en.getCustomName().getString();
            String clean = ColorUtil.removeFormatting(raw);
            if (clean == null) clean = raw;
            String low = clean.toLowerCase();
            if (low.contains("испытани") || low.contains("trial")) return true;
        }
        return false;
    }

    private int minSeconds(List<ArmorStandEntity> stands) {
        int best = -1;
        for (ArmorStandEntity s : stands) {
            if (!s.hasCustomName()) continue;
            String clean = ColorUtil.removeFormatting(s.getCustomName().getString());
            if (clean == null) continue;
            int sec = parseSeconds(clean);
            if (sec >= 0 && (best < 0 || sec < best)) best = sec;
        }
        return best;
    }

    private int parseSeconds(String text) {
        Matcher m = TIME_PATTERN.matcher(text);
        if (m.find()) return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
        Matcher s = SEC_PATTERN.matcher(text);
        if (s.find()) return Integer.parseInt(s.group(1));
        return -1;
    }

    private boolean hasSign(BlockPos chest) {
        if (signAround(chest)) return true;
        BlockPos other = otherHalf(chest);
        return other != null && signAround(other);
    }

    private boolean signAround(BlockPos p) {
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockState st = mc.world.getBlockState(p.offset(d));
            if (st.getBlock() instanceof WallSignBlock && st.get(HorizontalFacingBlock.FACING) == d) return true;
            if (st.getBlock() instanceof WallHangingSignBlock) return true;
        }
        return mc.world.getBlockState(p.up()).getBlock() instanceof SignBlock;
    }

    private BlockPos otherHalf(BlockPos p) {
        BlockState s = mc.world.getBlockState(p);
        if (!(s.getBlock() instanceof ChestBlock)) return null;
        ChestType type = s.get(ChestBlock.CHEST_TYPE);
        if (type == ChestType.SINGLE) return null;
        Direction f = s.get(ChestBlock.FACING);
        return p.offset(type == ChestType.LEFT ? f.rotateYClockwise() : f.rotateYCounterclockwise());
    }

    private boolean sameChest(BlockPos a, BlockPos b) {
        if (a.equals(b)) return true;
        BlockPos o = otherHalf(b);
        return o != null && a.equals(o);
    }

    private void block(BlockPos p, int ticks) {
        blocked.put(p.toImmutable(), tickCounter + ticks);
        BlockPos o = otherHalf(p);
        if (o != null) blocked.put(o.toImmutable(), tickCounter + ticks);
    }

    private boolean isBlocked(BlockPos p) {
        if (trialChests.contains(p)) return true;
        Integer until = blocked.get(p);
        return until != null && until > tickCounter;
    }

    private boolean inZone(Vec3d pos) {
        return Math.abs(Math.abs(pos.x) - 2000.0) <= 150.0 && Math.abs(Math.abs(pos.z) - 2000.0) <= 150.0;
    }

    private String homeKey() {
        String server = mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null
                ? mc.getNetworkHandler().getServerInfo().address : "singleplayer";
        return server.toLowerCase(java.util.Locale.ROOT) + "|" + mc.player.getUuid() + "|" + homeName.getValue().trim();
    }

    private boolean isAtHome() {
        if (mc.player == null || mc.world == null) return false;
        HomeLocation home = homeLocations.get(homeKey());
        return home != null && home.dimension().equals(mc.world.getRegistryKey().getValue().toString())
                && mc.player.getEntityPos().squaredDistanceTo(home.position()) <= 24 * 24;
    }

    private java.nio.file.Path homeFile() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("apple-autowardensp-homes.json");
    }

    private void loadHomePositions() {
        try {
            if (!java.nio.file.Files.exists(homeFile())) return;
            var json = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(homeFile())).getAsJsonObject();
            for (var entry : json.entrySet()) {
                var home = entry.getValue().getAsJsonObject();
                Vec3d position = new Vec3d(home.get("x").getAsDouble(), home.get("y").getAsDouble(), home.get("z").getAsDouble());
                if (Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z))
                    homeLocations.put(entry.getKey(), new HomeLocation(home.get("dimension").getAsString(), position));
            }
        } catch (Exception error) {
            System.err.println("[AutoWardenSP] Cannot read home positions: " + error.getClass().getSimpleName());
        }
    }

    private void rememberHomePosition() {
        homeLocations.put(homeKey(), new HomeLocation(mc.world.getRegistryKey().getValue().toString(), mc.player.getEntityPos()));
        try {
            var json = new com.google.gson.JsonObject();
            for (var entry : homeLocations.entrySet()) {
                HomeLocation home = entry.getValue();
                var data = new com.google.gson.JsonObject();
                data.addProperty("dimension", home.dimension());
                data.addProperty("x", home.position().x);
                data.addProperty("y", home.position().y);
                data.addProperty("z", home.position().z);
                json.add(entry.getKey(), data);
            }
            java.nio.file.Files.createDirectories(homeFile().getParent());
            java.nio.file.Files.writeString(homeFile(), json.toString());
        } catch (Exception error) {
            chat("§eНе удалось сохранить положение дома на диск");
        }
    }

    private List<WardenEntity> wardens(double r) {
        return mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(r), e -> e.isAlive());
    }

    private WardenEntity nearestWarden(double r) {
        WardenEntity best = null;
        for (WardenEntity w : wardens(r)) {
            if (best == null || mc.player.distanceTo(w) < mc.player.distanceTo(best)) best = w;
        }
        return best;
    }

    private boolean nearWarden(BlockPos p, double r) {
        for (WardenEntity w : wardens(80.0)) {
            if (w.getEntityPos().distanceTo(p.toCenterPos()) <= r) return true;
        }
        dangerSpots.values().removeIf(t -> t <= tickCounter);
        for (BlockPos d : dangerSpots.keySet()) {
            if (d.toCenterPos().distanceTo(p.toCenterPos()) <= r + 12.0) return true;
        }
        return false;
    }

    private List<PlayerEntity> nearbyPlayers(double r) {
        List<PlayerEntity> out = new ArrayList<>();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isSpectator()) continue;
            if (mc.player.distanceTo(p) <= r) out.add(p);
        }
        return out;
    }

    private boolean isPathing() {
        return AutoWardenSPBaritone.isPathing();
    }

    private void goToBlock(BlockPos p) {
        releaseRotation();
        boolean idle = !AutoWardenSPBaritone.isPathing() && !AutoWardenSPBaritone.isCustomGoalActive();
        if (!p.equals(pathGoal) || (pathCooldown <= 0 && idle)) {
            AutoWardenSPBaritone.goToBlock(p);
            pathGoal = p;
            pathCooldown = 20;
        }
    }

    private void cancelBaritone() {
        AutoWardenSPBaritone.cancel();
        pathGoal = null;
        exploreGoal = null;
    }

    private void aim(Vec3d point) {
        Vec3d eyes = mc.player.getEyePos();
        double dx = point.x - eyes.x;
        double dy = point.y - eyes.y;
        double dz = point.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(dy, horizontal)), -90.0, 90.0);
        Rotation rot = new Rotation(yaw, pitch);

        float sy = MathUtil.randomLerp(35.0F, 40.0F);
        float sp = MathUtil.randomLerp(4.0F, 8.0F);
        if (Math.abs(MathHelper.wrapDegrees(yaw - mc.player.getYaw())) < 6.0F) {
            sp = Math.max(sp, MathUtil.randomLerp(18.0F, 26.0F));
        }
        if (new Rotation(mc.player).getDelta(rot) < 3.0F) {
            sy = 0.0F;
            sp = 0.0F;
        }
        RotationProcess.update(rot, sy, sp, MathUtil.random(360, 390), MathUtil.random(360, 390),
                (int) MathUtil.random(3, 5), 1, false);
    }

    private void releaseRotation() {
        RotationProcess.currentTask = RotationProcess.RotationTask.IDLE;
        RotationProcess.currentPriority = 0;
        RotationProcess.targetRotation = null;
        FreeLookUtil.active = false;
    }

    private void releaseControls() {
        releaseRotation();
        if (mc.options != null) mc.options.useKey.setPressed(false);
        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) mc.player.closeHandledScreen();
    }

    private void chat(String text) {
        ChatUtils.addChatMessage("§b[AutoWarden] §f" + text);
    }
}
