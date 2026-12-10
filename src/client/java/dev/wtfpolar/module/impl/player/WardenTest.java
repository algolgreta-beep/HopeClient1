package dev.wtfpolar.module.impl.player;

import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.Team;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.RaycastContext;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.utils.other.PvPExitGuard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.PriorityQueue;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

@ModuleInfo(name = "WardenTest", desc = "Облетает зону Вардена и собирает добычу из сундуков.",
        category = Category.PVE)
public final class WardenTest extends Module {
    private static final Pattern ANARCHY = Pattern.compile("(?iu)анархия[^\\p{L}\\d]*(\\d{1,6})\\b");
    private static final Pattern TIMER = Pattern.compile("(?<![\\d:])(\\d{1,2}):([0-5]\\d)(?![\\d:])");
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final int COMMAND_TIMEOUT = 20 * 25;
    private static final int FLIGHT_TIMEOUT = 20 * 60;
    private static final int EMPTY_CONFIRM_TICKS = 5;

    private enum Stage {
        START, WAIT_HOME, WAIT_FLY, SEARCH, APPROACH_FOR_COOLDOWN, WAIT_FIRST_OPEN,
        WAIT_COOLDOWN, FLY_HOME, WAIT_HUB, WAIT_ANARCHY,
        HOVER, WAIT_PONG, REMOVE_ELYTRA, APPROACH, WAIT_CHEST, LOOT, RECOVER, TO_STORE, STORE_FIND, STORE_OPEN, STORE_WAIT, STORE_MOVE, STORE_FINISH
    }

    private static final int THRESHOLD_SECONDS = 5;
    private static final float FLIGHT_SPEED = 2.3F;
    private final StringSetting clanHome = new StringSetting(this, "Дом склада", "");
    private final Map<LootItem, Integer> cargo = new HashMap<>();
    private final Set<BlockPos> triedStorage = new HashSet<>();
    private boolean returning, respawning;
    private int warehouseTeleport, pickupQuiet;
    private int splitSource = -1, splitTarget, splitRemaining;
    private LootItem splitItem;
    private final List<Vec3d> patrol = new ArrayList<>();
    private final StringSetting homeName = new StringSetting(this, "Название дома", "home");
    private final StringSetting homeCoordinates = new StringSetting(this, "Координаты дома (X Y Z)", "");
    private final BindSetting addLootChestBind = new BindSetting(this, "Сундук для лута", false);
    private final BindSetting addSupplyChestBind = new BindSetting(this, "Сундук расходников", false);
    private final Set<BlockPos> lootStorageChests = new HashSet<>();
    private final Set<BlockPos> supplyStorageChests = new HashSet<>();
    private boolean lootBindPressed;
    private boolean supplyBindPressed;

    private static final Set<BlockPos> BLOCKED_CHESTS = Set.of(
            new BlockPos(-2021, -54, -2044));
    private final Set<BlockPos> collectedChests = new HashSet<>();
    private final Set<BlockPos> lockedChests = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final ArrayDeque<Vec3d> detour = new ArrayDeque<>();
    private final java.util.Queue<CommonPongC2SPacket> frozenPongs =
            new java.util.concurrent.ConcurrentLinkedQueue<>();
    private volatile boolean delayPongs;
    private int aimedAt = -1;
    private int openAttempts;
    private volatile int inventoryDestination = -1;
    private volatile int openedScreen = -1;
    private volatile Boolean armorCleared, hotbarEquipped;
    private int handledPositionUpdates;
    private int swapStarted;
    private final Map<BlockPos, Integer> opensAt = new HashMap<>();
    private volatile int positionUpdates;
    private volatile int syncedInventory = -1;
    @EventHandler
    public void onTick(EventTick event) {
        tick();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world == null || (lootStorageChests.isEmpty() && supplyStorageChests.isEmpty())) return;
        var cam = mc.gameRenderer.getCamera().getCameraPos();
        var consumers = mc.getBufferBuilders().getEntityVertexConsumers();
        var buffer = consumers.getBuffer(RenderLayers.lines());
        var unitBox = VoxelShapes.cuboid(new Box(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
        for (BlockPos pos : lootStorageChests) {
            event.getMatrixStack().push();
            event.getMatrixStack().translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            VertexRendering.drawOutline(event.getMatrixStack(), buffer, unitBox, 0.0, 0.0, 0.0, 0xFFFFFF00, 2.0F);
            event.getMatrixStack().pop();
        }
        for (BlockPos pos : supplyStorageChests) {
            event.getMatrixStack().push();
            event.getMatrixStack().translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            VertexRendering.drawOutline(event.getMatrixStack(), buffer, unitBox, 0.0, 0.0, 0.0, 0xFFA020F0, 2.0F);
            event.getMatrixStack().pop();
        }
        consumers.draw();
    }
    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() && !event.isCancelled() && event.getPacket() instanceof CommonPongC2SPacket pong) {
            synchronized (frozenPongs) {
                if (delayPongs) {
                    event.setCancelled(true);
                    frozenPongs.add(pong);
                }
            }
        }
        if (event.isReceive() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            positionUpdates++;
        }
        if (!event.isReceive() || event.isCancelled()) return;
        if (event.getPacket() instanceof net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket open) {
            openedScreen = open.getSyncId();
            syncedInventory = -1;
        }
        int destination = inventoryDestination;
        if (event.getPacket() instanceof net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket update
                && update.getSyncId() == 0 && destination >= 36) {
            if (update.getSlot() == 6) armorCleared = update.getStack().isEmpty();
            if (update.getSlot() == destination) hotbarEquipped = update.getStack().isOf(net.minecraft.item.Items.ELYTRA);
        }
        if (event.getPacket() instanceof InventoryS2CPacket inventory) {
            if (inventory.syncId() == 0 && destination >= 36 && inventory.contents().size() > destination) {
                armorCleared = inventory.contents().get(6).isEmpty();
                hotbarEquipped = inventory.contents().get(destination).isOf(net.minecraft.item.Items.ELYTRA);
            }
            if (inventory.syncId() == openedScreen) syncedInventory = inventory.syncId();
        }
        if (event.getPacket() instanceof net.minecraft.network.packet.s2c.play.GameMessageS2CPacket message) {
            String text = clean(message.content().getString()).toLowerCase(java.util.Locale.ROOT);
            if ((text.contains("заперт") || text.contains("ключ испыт")) && chest != null) {
                lockedChests.add(chest.toImmutable());
            }
        }
    }

    private Stage stage = Stage.START;
    private Stage stageAfterFly;
    private int resumeFlightTick;
    private boolean initialFlightRequestAllowed;
    private Vec3d home;
    private Vec3d cooldownPosition;
    private BlockPos chest;
    private String anarchy;
    private int stageTicks;
    private int patrolIndex;
    private int firstOpenAttempts;
    private int lastPatrolArrival;
    private Vec3d marker;
    private int markerSince;
    private static final double SCAN_RANGE = 10.0;
    private int searchClock;
    private final Map<BlockPos, Integer> retryAfter = new HashMap<>();
    private int containerSyncId;
    private boolean tookLoot;
    private boolean flying;
    private int homePositionUpdates;
    private long hubReconnectAt;
    private int homeArrivedTicks;
    private int emptySince;
    private BlockPos recoverTarget;
    private int nextRouteAttempt;

    @Override
    public void onEnable() {
        PvPExitGuard.setSuppressed(true);
        initialFlightRequestAllowed = mc.player == null || !mc.player.getAbilities().allowFlying;
        delayPongs = false;
        homeArrivedTicks = 0;
        splitSource = -1;
        cargo.clear();
        returning = respawning = false;
        opensAt.clear();
        patrol.clear();
        anarchy = null;
        collectedChests.clear();
        lootedTotal = 0;
        chestTotal = 0;
        marker = null;
        retryAfter.clear();
        enter(Stage.START);
    }

    private int lootedTotal, chestTotal;

    public record Report(int patrolStep, int patrolTotal, int looted, int ready, int timers,
                         int checked, int total, int nearestSeconds) {}

    public Report report() {
        int patrolTotal = patrol.isEmpty() ? 18 : patrol.size();
        int ready = 0, timers = 0, nearest = -1;
        for (var entry : opensAt.entrySet()) {
            if (collectedChests.contains(entry.getKey())) continue;
            int left = entry.getValue() - searchClock;
            if (left <= 0) {
                ready++;
            } else {
                timers++;
                int seconds = (left + 19) / 20;
                if (nearest < 0 || seconds < nearest) nearest = seconds;
            }
        }
        return new Report(Math.min(patrolIndex + 1, patrolTotal), patrolTotal, lootedTotal, ready, timers,
                opensAt.size(), Math.max(chestTotal, opensAt.size()), nearest);
    }

    @Override
    public void onDisable() {
        PvPExitGuard.setSuppressed(false);
        stopRecoverMovement();
        releasePong();
        stopFlying();
        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen screen
                && (stage == Stage.LOOT || stage == Stage.STORE_MOVE || stage == Stage.STORE_FINISH)
                && screen.getScreenHandler().syncId == containerSyncId) {
            mc.player.closeHandledScreen();
        }
        enter(Stage.START);
    }

    private void tick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            delayPongs = false;
            frozenPongs.clear();
            return;
        }
        handleChestBinds();
        if (!mc.player.isAlive()) {
            if (returning) {
                initialFlightRequestAllowed = true;
                if (!respawning) mc.player.requestRespawn();
                respawning = true;
            } else fail("Игрок погиб.");
            return;
        }
        if (respawning) {
            respawning = false;
            initialFlightRequestAllowed = true;
            enter(Stage.START);
        }
        if (mc.player.getAbilities().allowFlying) initialFlightRequestAllowed = false;
        if (delayPongs && frozenPongs.size() >= 1024) {
            fail("Очередь Pong переполнена. Задержка отключена.");
            return;
        }
        searchClock++;
        if (handledPositionUpdates != positionUpdates) {
            handledPositionUpdates = positionUpdates;
            routeGoal = null;
            planner = null;
            detour.clear();
            nextRouteAttempt = 0;
            stalledTicks = 0;
            aimedAt = -1;
            if (stage == Stage.APPROACH || stage == Stage.HOVER || stage == Stage.SEARCH
                    || stage == Stage.STORE_OPEN || stage == Stage.FLY_HOME) {
                stopFlying();
                return;
            }
        }
        if ((stage == Stage.SEARCH || stage == Stage.APPROACH_FOR_COOLDOWN
                || stage == Stage.WAIT_COOLDOWN || stage == Stage.HOVER
                || (!delayPongs && (stage == Stage.APPROACH || (stage == Stage.FLY_HOME && homeArrivedTicks == 0))))
                && !mc.player.getAbilities().allowFlying) {
            waitForFlight(stage, stageTicks);
            return;
        }
        stageTicks++;
        switch (stage) {
            case START -> startCycle();
            case WAIT_HOME -> {
                if (positionUpdates != homePositionUpdates && closeTo(home, 16)) {
                    if (!mc.player.getAbilities().allowFlying) {
                        initialFlightRequestAllowed = true;
                    }
                    if (returning) {
                        pickupQuiet = 0;
                        enter(Stage.RECOVER);
                    } else {
                        prepareFlight(Stage.SEARCH);
                    }
                } else if (stageTicks > 0 && stageTicks % 120 == 0 && mc.currentScreen == null) {
                    homePositionUpdates = positionUpdates;
                    mc.player.networkHandler.sendChatCommand("home " + homeName.getValue().strip());
                } else {
                    timeout(COMMAND_TIMEOUT, "Не удалось дождаться /home у заданных координат.");
                }
            }
            case WAIT_FLY -> {
                if (mc.player.getAbilities().allowFlying) {
                    activateFlight();
                    enter(stageAfterFly);
                    stageTicks = resumeFlightTick;
                } else if (stageTicks == 10 || stageTicks == 80) {
                    mc.player.networkHandler.sendChatCommand("fly");
                } else {
                    timeout(COMMAND_TIMEOUT, "Полёт недоступен. Проверь разрешение на сервере.");
                }
            }
            case SEARCH -> search();
            case APPROACH_FOR_COOLDOWN -> approachChest(Stage.WAIT_FIRST_OPEN);
            case WAIT_FIRST_OPEN -> waitForFirstOpen();
            case WAIT_COOLDOWN -> {
                if (hasCooldown()) {
                    enter(Stage.FLY_HOME);
                } else if (!timeout(COMMAND_TIMEOUT, "Кулдаун не появился в скорборде.")) {
                    holdPosition(cooldownPosition);
                }
            }
            case FLY_HOME -> {
                if (homeArrivedTicks == 0 && !closeTo(home, delayPongs ? 1.2 : 0.8)) {
                    if (delayPongs && pathClear(mc.player.getEntityPos(), home)) {
                        flyTo(home, 1.2);
                    } else {
                        cruiseTo(home);
                    }
                    timeout(FLIGHT_TIMEOUT, "Не удалось вернуться к координатам дома.");
                    return;
                }
                stopFlying();
                if (delayPongs) releasePong();
                if (!returning) {
                    homeArrivedTicks = 0;
                    chest = null;
                    lastPatrolArrival = 0;
                    prepareFlight(Stage.SEARCH);
                } else {
                    if (++homeArrivedTicks < 10) return;
                    homeArrivedTicks = 0;
                    hubReconnectAt = System.currentTimeMillis() + 2000L;
                    send("hub", Stage.WAIT_HUB);
                }
            }
            case WAIT_HUB -> {
                if (System.currentTimeMillis() >= hubReconnectAt) {
                    send("an" + anarchy, Stage.WAIT_ANARCHY);
                } else {
                    timeout(COMMAND_TIMEOUT, "Хаб не загрузился.");
                }
            }
            case WAIT_ANARCHY -> {
                if (stageTicks >= 20 && anarchy.equals(currentAnarchy()) && mc.currentScreen == null) {
                    initialFlightRequestAllowed = true;
                    enter(Stage.START);
                } else {
                    timeout(COMMAND_TIMEOUT, "Не удалось вернуться на анархию " + anarchy + ".");
                }
            }
            case HOVER -> hoverChest();
            case WAIT_PONG -> {
                holdPosition(mc.player.getEntityPos());
                if (hasCapturedPong() && stageTicks >= 2) {
                    enter(Stage.REMOVE_ELYTRA);
                    removeElytra();
                } else if (stageTicks > 100) {
                    resumeSearch();
                }
            }
            case REMOVE_ELYTRA -> removeElytra();
            case APPROACH -> approachChest(Stage.WAIT_CHEST);
            case WAIT_CHEST -> waitForContainer();
            case LOOT -> loot();
            case RECOVER -> recover();
            case TO_STORE -> {
                if (positionUpdates != warehouseTeleport && stageTicks >= 10) enter(Stage.STORE_FIND);
                else if (stageTicks > 0 && stageTicks % 120 == 0 && mc.currentScreen == null) {
                    warehouseTeleport = positionUpdates;
                    mc.player.networkHandler.sendChatCommand(("clan home " + clanHome.getValue().strip()).strip());
                } else timeout(COMMAND_TIMEOUT, "Не подтверждён телепорт на склад.");
            }
            case STORE_FIND -> findStorage();
            case STORE_OPEN -> openStorage();
            case STORE_WAIT -> {
                if (mc.currentScreen instanceof GenericContainerScreen screen
                        && (openedScreen == syncedInventory && syncedInventory == screen.getScreenHandler().syncId
                        || stageTicks >= 6)) {
                    containerSyncId = screen.getScreenHandler().syncId;
                    openAttempts = 0;
                    enter(Stage.STORE_MOVE);
                } else if (stageTicks >= 15 && mc.currentScreen == null) {
                    if (++openAttempts < 4) {
                        enter(Stage.STORE_OPEN);
                    } else {
                        openAttempts = 0;
                        triedStorage.add(chest);
                        enter(Stage.STORE_FIND);
                    }
                } else timeout(100, "Не открылся складской сундук.");
            }
            case STORE_MOVE -> moveStorage();
            case STORE_FINISH -> {
                if (stageTicks >= 3) {
                    mc.player.closeHandledScreen();
                    enter(Stage.STORE_FIND);
                }
            }
        }
    }

    private void startCycle() {
        String name = homeName.getValue().strip();
        String[] coordinates = homeCoordinates.getValue().strip().split("\\s+");
        if (name.isEmpty() || name.chars().anyMatch(Character::isISOControl) || coordinates.length != 3) {
            fail("Укажи название дома и координаты в формате X Y Z.");
            return;
        }
        try {
            home = new Vec3d(Double.parseDouble(coordinates[0]), Double.parseDouble(coordinates[1]),
                    Double.parseDouble(coordinates[2]));
            if (!Double.isFinite(home.lengthSquared()) || Math.abs(home.x) >= 30_000_000
                    || Math.abs(home.z) >= 30_000_000 || home.y < mc.world.getBottomY()
                    || home.y >= mc.world.getBottomY() + mc.world.getHeight()) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            fail("Некорректные координаты дома.");
            return;
        }
        if (anarchy == null) anarchy = currentAnarchy();
        if (anarchy == null) {
            timeout(COMMAND_TIMEOUT, "Номер анархии не найден в скорборде.");
            return;
        }
        if (PvPExitGuard.inCombat()) {
            timeout(COMMAND_TIMEOUT, "Дождись окончания режима боя для /home.");
            return;
        }
        if (mc.currentScreen != null) {
            return;
        }
        if (!anarchy.matches("[0-9]{1,6}")) {
            fail("Укажи номер анархии.");
            return;
        }
        if (!anarchy.equals(currentAnarchy())) {
            send("an" + anarchy, Stage.WAIT_ANARCHY);
            return;
        }
        patrol.clear();
        chest = null;
        patrolIndex = 0;
        lastPatrolArrival = 0;
        homePositionUpdates = positionUpdates;
        send("home " + name, Stage.WAIT_HOME);
    }

    private void search() {
        if (stageTicks % 10 == 1) {
            ensureElytraEquipped();
        }
        if (stageTicks % 4 == 1 || marker != null && mc.player.getEyePos().distanceTo(marker) <= SCAN_RANGE) {
            chest = findChest();
            if (chest != null) {
                marker = null;
                firstOpenAttempts = 0;
                openAttempts = 0;
                aimedAt = -1;
                stopFlying();
                enter(Stage.HOVER);
                return;
            }
        }
        if (marker != null) {
            lastPatrolArrival = stageTicks;
            flyWithinReach(marker, false);
            return;
        }
        int row = patrolIndex / 2;
        boolean east = (row % 2 == 0) == (patrolIndex % 2 == 1);
        Vec3d waypoint = new Vec3d(east ? -1934 : -2054, flightHeight(), -2063 + row * 15);
        if (!patrol.isEmpty()) waypoint = patrol.get(patrolIndex);
        if (stageTicks - lastPatrolArrival > 280 || flyTo(waypoint, 1.5)) {
            patrolIndex = (patrolIndex + 1) % (patrol.isEmpty() ? 18 : patrol.size());
            lastPatrolArrival = stageTicks;
            detour.clear();
        }
    }

    private boolean withinReach(Vec3d feet, Vec3d center, boolean opening) {
        Vec3d eye = feet.add(0, mc.player.getEyePos().y - mc.player.getEntityPos().y, 0);
        double range = opening ? mc.player.getBlockInteractionRange() : SCAN_RANGE;
        if (eye.squaredDistanceTo(center) > range * range) return false;
        if (!opening) return true;
        var hit = mc.world.raycast(new RaycastContext(eye, center,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(chest);
    }

    private void flyWithinReach(Vec3d center, boolean opening) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d delta = center.subtract(eye);
        double range = opening ? mc.player.getBlockInteractionRange() : SCAN_RANGE;
        Vec3d direct = mc.player.getEntityPos().add(delta.normalize()
                .multiply(Math.max(0, delta.length() - range + 0.7)));
        navigate(center, direct, point -> withinReach(point, center, opening));
    }

    private BlockPos findChest() {
        int now = searchClock;
        retryAfter.values().removeIf(until -> until <= now);
        if (marker != null && stageTicks - markerSince > 120) {
            retryAfter.put(BlockPos.ofFloored(marker), now + 300);
            marker = null;
            detour.clear();
        }
        List<BlockPos> chests = new ArrayList<>();
        for (int x = -2060 >> 4; x <= (-1928 >> 4); x++) {
            for (int z = -2069 >> 4; z <= (-1936 >> 4); z++) {
                if (!mc.world.isChunkLoaded(x, z)) {
                    continue;
                }
                for (var entity : mc.world.getChunk(x, z).getBlockEntities().values()) {
                    if (!(entity instanceof ChestBlockEntity)) {
                        continue;
                    }
                    BlockPos position = entity.getPos();
                    if (BLOCKED_CHESTS.contains(position) || lockedChests.contains(position)) continue;
                    if (position.getX() >= -2060 && position.getX() <= -1928
                            && position.getZ() >= -2069 && position.getZ() <= -1936) {
                        chests.add(position);
                    }
                }
            }
        }
        chestTotal = Math.max(chestTotal, chests.size());
        Box area = new Box(-2062, mc.world.getBottomY(), -2071,
                -1925, mc.world.getBottomY() + mc.world.getHeight(), -1933);
        Map<BlockPos, Integer> timers = new HashMap<>();
        Vec3d next = null;
        Vec3d eye = mc.player.getEyePos();
        double bestScore = Double.POSITIVE_INFINITY;
        for (var entity : mc.world.getOtherEntities(mc.player, area,
                candidate -> candidate instanceof TextDisplayEntity
                        || candidate instanceof ArmorStandEntity && candidate.hasCustomName())) {
            String text = entity instanceof TextDisplayEntity display
                    ? display.getText().getString() : entity.getName().getString();
            String cleaned = clean(text);
            Vec3d anchor = entity.getEntityPos();
            if (isNearBlocked(anchor)) continue;
            if (cleaned.toLowerCase(java.util.Locale.ROOT).contains("испыт")) {
                BlockPos locked = nearestChestToTimer(chests, anchor, entity instanceof ArmorStandEntity);
                if (locked != null) lockedChests.add(locked.toImmutable());
                continue;
            }
            var timer = TIMER.matcher(cleaned);
            if (!timer.find()) continue;
            int seconds = Integer.parseInt(timer.group(1)) * 60 + Integer.parseInt(timer.group(2));
            BlockPos known = nearestChestToTimer(chests, anchor, entity instanceof ArmorStandEntity);
            if (known != null) {
                timers.merge(known, seconds, Math::max);
                continue;
            }
            BlockPos key = BlockPos.ofFloored(anchor);
            if (retryAfter.containsKey(key)) continue;
            double distance = eye.distanceTo(anchor);
            if (distance <= SCAN_RANGE) {
                retryAfter.put(key, now + 300);
                continue;
            }
            if (distance + 3 < bestScore) {
                bestScore = distance + 3;
                next = anchor;
            }
        }

        chests.removeAll(lockedChests);
        lockedChests.forEach(opensAt::remove);
        for (BlockPos pos : chests) {
            if (eye.distanceTo(Vec3d.ofCenter(pos)) <= SCAN_RANGE) {
                Integer seconds = timers.get(pos);
                if (seconds != null && seconds > 0) collectedChests.remove(pos);
                opensAt.put(pos, now + (seconds == null ? 0 : seconds * 20));
            }
        }
        BlockPos scheduled = null;
        int earliest = Integer.MAX_VALUE;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos pos : chests) {
            if (collectedChests.contains(pos) || retryAfter.containsKey(pos) || !opensAt.containsKey(pos)) continue;
            int due = Math.max(now, opensAt.get(pos));
            if (due - now > THRESHOLD_SECONDS * 20) continue;
            double distance = eye.distanceTo(Vec3d.ofCenter(pos));
            if (due < earliest || due == earliest && distance < nearestDistance) {
                scheduled = pos;
                earliest = due;
                nearestDistance = distance;
            }
        }
        if (scheduled != null) return scheduled;
        for (BlockPos pos : chests) {
            if (collectedChests.contains(pos) || retryAfter.containsKey(pos) || opensAt.containsKey(pos)) continue;
            Vec3d center = Vec3d.ofCenter(pos);
            double distance = eye.distanceTo(center);
            double score = distance - (center.equals(marker) ? 2 : 0);
            if (score < bestScore) {
                bestScore = score;
                next = center;
            }
        }
        if (!java.util.Objects.equals(marker, next)) {
            markerSince = stageTicks;
            detour.clear();
            nextRouteAttempt = 0;
        }
        marker = next;
        return null;
    }

    private BlockPos nearestChestToTimer(List<BlockPos> chests, Vec3d anchor, boolean armorStand) {
        BlockPos nearest = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos position : chests) {
            Vec3d offset = anchor.subtract(Vec3d.ofCenter(position));
            double horizontal = offset.x * offset.x + offset.z * offset.z;
            if (horizontal > 1.5 * 1.5 || offset.y < (armorStand ? -2.5 : -0.75) || offset.y > 4) {
                continue;
            }
            double distance = horizontal + offset.y * offset.y * 0.2;
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = position;
            }
        }
        return nearest;
    }

    private void hoverChest() {
        Vec3d center = Vec3d.ofCenter(chest);
        Vec3d above = center.add(0, 4, 0);
        if (searchClock < opensAt.getOrDefault(chest, searchClock)) {
            boolean arrived = navigate(above, above, point -> point.squaredDistanceTo(above) <= 0.49
                    || (point.squaredDistanceTo(center) <= 20 && point.y >= center.y - 1
                    && !pathClear(point, above)));
            if (!arrived) {
                if (stalledTicks > 80) resumeSearch();
                return;
            }
        }
        Box area = new Box(chest).expand(5);
        Integer seconds = null;
        for (var entity : mc.world.getOtherEntities(mc.player, area,
                e -> e instanceof TextDisplayEntity || e instanceof ArmorStandEntity && e.hasCustomName())) {
            if (nearestChestToTimer(List.of(chest), entity.getEntityPos(), entity instanceof ArmorStandEntity) == null) continue;
            String text = entity instanceof TextDisplayEntity d ? d.getText().getString() : entity.getName().getString();
            var matcher = TIMER.matcher(clean(text));
            if (matcher.find()) {
                int value = Integer.parseInt(matcher.group(1)) * 60 + Integer.parseInt(matcher.group(2));
                seconds = seconds == null ? value : Math.max(seconds, value);
            }
        }
        if (seconds != null && mc.player.getEyePos().distanceTo(center) <= SCAN_RANGE) {
            opensAt.put(chest, searchClock + seconds * 20);
            if (seconds > THRESHOLD_SECONDS) {
                chest = null;
                marker = null;
                lastPatrolArrival = 0;
                enter(Stage.SEARCH);
                return;
            }
        }
        if (!withinReach(mc.player.getEntityPos(), center, true)) {
            flyWithinReach(center, true);
            if (stalledTicks > 80) resumeSearch();
            return;
        }
        beginPongWait();
    }

    private void beginPongWait() {
        stopFlying();
        inventoryDestination = -1;
        delayPongs = true;
        enter(Stage.WAIT_PONG);
    }

    private boolean hasCapturedPong() {
        synchronized (frozenPongs) {
            return delayPongs && !frozenPongs.isEmpty();
        }
    }

    private void removeElytra() {
        if (!hasCapturedPong()) {
            beginPongWait();
            return;
        }
        if (mc.currentScreen != null) {
            resumeSearch();
            return;
        }
        var handler = mc.player.playerScreenHandler;
        if (inventoryDestination >= 0) {
            boolean confirmed = Boolean.TRUE.equals(armorCleared) && Boolean.TRUE.equals(hotbarEquipped);
            boolean contradicted = Boolean.FALSE.equals(armorCleared) || Boolean.FALSE.equals(hotbarEquipped);
            if (!contradicted && (confirmed || searchClock - swapStarted >= 3)
                    && handler.getSlot(6).getStack().isEmpty()
                    && handler.getSlot(inventoryDestination).getStack().isOf(net.minecraft.item.Items.ELYTRA)
                    && handler.getCursorStack().isEmpty()) {
                enter(Stage.APPROACH);
                approachChest(Stage.WAIT_CHEST);
            } else if (searchClock - swapStarted > 40) {
                fail("Элитры не переместились в хотбар.");
            }
            return;
        }
        if (!handler.getSlot(6).getStack().isOf(net.minecraft.item.Items.ELYTRA)) {
            enter(Stage.APPROACH);
            approachChest(Stage.WAIT_CHEST);
            return;
        }
        if (!handler.getCursorStack().isEmpty()) {
            fail("Освободи курсор перед снятием элитр.");
            return;
        }
        int selectedHotbar = mc.player.getInventory().getSelectedSlot();
        int fallbackSlot = -1;
        for (int slot = 44; slot >= 36; slot--) {
            if (handler.getSlot(slot).hasStack()) continue;
            if (slot - 36 == selectedHotbar) {
                fallbackSlot = slot;
                continue;
            }
            swapElytraTo(handler, slot);
            return;
        }
        if (fallbackSlot >= 0) {
            swapElytraTo(handler, fallbackSlot);
            return;
        }
        fail("Освободи один слот хотбара для элитр.");
    }

    private void swapElytraTo(net.minecraft.screen.PlayerScreenHandler handler, int slot) {
        armorCleared = hotbarEquipped = null;
        swapStarted = searchClock;
        inventoryDestination = slot;
        mc.interactionManager.clickSlot(handler.syncId, 6, slot - 36,
                net.minecraft.screen.slot.SlotActionType.SWAP, mc.player);
    }
    private void approachChest(Stage waitStage) {
        if (stageTicks > 120 || stalledTicks > 60) {
            resumeSearch();
            return;
        }
        Vec3d center = Vec3d.ofCenter(chest);
        Vec3d eye = mc.player.getEyePos();
        if (eye.distanceTo(center) <= mc.player.getBlockInteractionRange()
                && mc.world.getBlockEntity(chest) instanceof ChestBlockEntity) {
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, center,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(chest)) {
                stopFlying();
                if (mc.currentScreen == null) {
                    if (!hasCapturedPong()) {
                        beginPongWait();
                        return;
                    }
                    if (searchClock < opensAt.getOrDefault(chest, searchClock)) return;
                    if (waitStage == Stage.WAIT_FIRST_OPEN) {
                        cooldownPosition = mc.player.getEntityPos();
                        firstOpenAttempts++;
                    }
                    Vec3d direction = center.subtract(eye);
                    mc.player.setYaw((float) (Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90));
                    mc.player.setPitch((float) -Math.toDegrees(Math.atan2(direction.y,
                            Math.sqrt(direction.x * direction.x + direction.z * direction.z))));
                    if (aimedAt != searchClock - 1) {
                        aimedAt = searchClock;
                        return;
                    }
                    aimedAt = -1;
                    if (mc.player.playerScreenHandler.getSlot(6).getStack().isOf(net.minecraft.item.Items.ELYTRA)) {
                        fail("Элитры остались надеты после свапа.");
                        return;
                    }
                    if (inventoryDestination >= 36 && (Boolean.FALSE.equals(armorCleared)
                            || Boolean.FALSE.equals(hotbarEquipped))) {
                        fail("Сервер отменил перенос элитр.");
                        return;
                    }
                    openedScreen = syncedInventory = -1;
                    openAttempts++;
                    mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                    enter(waitStage);
                }
                return;
            }
        }
        flyWithinReach(center, true);
    }

    private void resumeSearch() {
        if (delayPongs && !frozenPongs.isEmpty()) {
            retryAfter.put(chest, searchClock + 600);
            returning = false;
            prepareFlight(Stage.FLY_HOME);
            return;
        }
        releasePong();
        retryAfter.put(chest, searchClock + 600);
        chest = null;
        marker = null;
        lastPatrolArrival = 0;
        prepareFlight(Stage.SEARCH);
    }

    private void waitForFirstOpen() {
        boolean opened = mc.currentScreen instanceof GenericContainerScreen;
        if (opened) {
            mc.player.closeHandledScreen();
        }
        if (hasCooldown()) {
            enter(Stage.FLY_HOME);
        } else if (opened) {
            enter(Stage.WAIT_COOLDOWN);
        } else if (stageTicks > 20) {
            if (firstOpenAttempts < 5 && mc.currentScreen == null) {
                enter(Stage.APPROACH_FOR_COOLDOWN);
            } else {
                resumeSearch();
            }
        } else {
            holdPosition(cooldownPosition);
        }
    }

    private void waitForContainer() {
        if (mc.currentScreen instanceof GenericContainerScreen screen
                && openedScreen == syncedInventory && syncedInventory == screen.getScreenHandler().syncId) {
            String title = clean(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
            boolean enderTitle = title.contains("ender") || title.contains("эндера")
                    || title.contains("эндер") || title.contains("края");
            if (enderTitle) {
                fail("Открылся неожиданный контейнер: " + title);
                return;
            }
            containerSyncId = screen.getScreenHandler().syncId;
            emptySince = -1;
            tookLoot = false;
            enter(Stage.LOOT);
        } else if (stageTicks >= 8 && openedScreen < 0 && mc.currentScreen == null) {
            if (openAttempts < 4 && hasCapturedPong()) enter(Stage.APPROACH);
            else resumeSearch();
        } else if (stageTicks > 40) {
            resumeSearch();
        }
    }

    private GenericContainerScreenHandler activeContainer() {
        if (mc.currentScreen instanceof GenericContainerScreen screen
                && screen.getScreenHandler().syncId == containerSyncId) {
            return screen.getScreenHandler();
        }
        fail("Контейнер закрылся во время переноса.");
        return null;
    }

    private long lastStealMs;

    private void loot() {
        var handler = activeContainer();
        if (handler == null) return;
        if (!handler.getCursorStack().isEmpty()) {
            fail("Освободи курсор перед сбором лута.");
            return;
        }

        if (System.currentTimeMillis() - lastStealMs < 400L) return;
        lastStealMs = System.currentTimeMillis();

        var before = counts();
        var transfer = stealContainer(handler);
        if (transfer != Transfer.EMPTY) {
            emptySince = -1;
            if (transfer == Transfer.MOVED) {
                tookLoot = true;
                counts().forEach((id, count) -> {
                    if (id.sample().isOf(net.minecraft.item.Items.ELYTRA)) return;
                    int gained = count - before.getOrDefault(id, 0);
                    if (gained > 0) cargo.merge(id, gained, Integer::sum);
                });
            }
            if (transfer == Transfer.BLOCKED) {
                if (tookLoot) {
                    mc.player.closeHandledScreen();
                    returning = true;
                    prepareFlight(Stage.FLY_HOME);
                    return;
                }
                fail("Не удалось перенести предмет. Проверь место в инвентаре.");
            }
            return;
        }
        if (emptySince < 0) emptySince = stageTicks;
        if (stageTicks - emptySince < EMPTY_CONFIRM_TICKS) return;
        mc.player.closeHandledScreen();
        collectedChests.add(chest.toImmutable());
        lootedTotal++;
        returning = tookLoot;
        prepareFlight(Stage.FLY_HOME);
    }

    private record LootItem(net.minecraft.item.ItemStack sample) {
        LootItem {
            sample = sample.copyWithCount(1);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof LootItem item
                    && net.minecraft.item.ItemStack.areItemsAndComponentsEqual(sample, item.sample);
        }

        @Override
        public int hashCode() {
            return sample.getItem().hashCode();
        }
    }

    private Map<LootItem, Integer> counts() {
        Map<LootItem, Integer> result = new HashMap<>();
        for (int i = 0; i < 36; i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty()) result.merge(new LootItem(stack), stack.getCount(), Integer::sum);
        }
        return result;
    }


    private void recover() {
        if (timeout(1200, "Не удалось подобрать добычу возле дома.")) return;
        Box searchBox = new Box(home, home).expand(16).union(mc.player.getBoundingBox().expand(16));
        var drops = mc.world.getOtherEntities(mc.player, searchBox,
                e -> e instanceof net.minecraft.entity.ItemEntity);
        if (!drops.isEmpty() && stageTicks <= 200) {
            pickupQuiet = 0;
            var nearest = drops.stream().min(Comparator.comparingDouble(e -> mc.player.squaredDistanceTo(e))).orElseThrow();
            Vec3d drop = nearest.getEntityPos();
            if (mc.player.getAbilities().allowFlying) {
                stopRecoverMovement();
                flyTo(drop, 0.65);
            } else {
                Vec3d delta = drop.subtract(mc.player.getEntityPos());
                double horizSq = delta.x * delta.x + delta.z * delta.z;
                if (horizSq > 0.04) {
                    float targetYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
                    mc.player.setYaw(targetYaw);
                    mc.options.forwardKey.setPressed(true);
                    mc.options.jumpKey.setPressed(mc.player.horizontalCollision && mc.player.isOnGround());
                } else {
                    stopRecoverMovement();
                }
            }
            return;
        }
        stopRecoverMovement();
        stopFlying();
        if (++pickupQuiet < 25) return;
        cargo.clear();
        if (!hasDepositableItems()) {
            returning = false;
            enter(Stage.START);
            return;
        }
        goStore();
    }

    private void stopRecoverMovement() {
        if (mc.options != null) {
            mc.options.forwardKey.setPressed(false);
            mc.options.jumpKey.setPressed(false);
        }
    }

    private boolean hasDepositableItems() {
        for (int i = 0; i < 36; i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && !stack.isOf(net.minecraft.item.Items.ELYTRA)) return true;
        }
        return false;
    }

    private void ensureElytraEquipped() {
        if (mc.player == null || mc.interactionManager == null || mc.currentScreen != null) return;
        var handler = mc.player.playerScreenHandler;
        if (handler.getSlot(6).getStack().isOf(net.minecraft.item.Items.ELYTRA)) return;
        if (!handler.getCursorStack().isEmpty()) return;
        for (int slot = 36; slot <= 44; slot++) {
            if (handler.getSlot(slot).getStack().isOf(net.minecraft.item.Items.ELYTRA)) {
                mc.interactionManager.clickSlot(handler.syncId, 6, slot - 36,
                        net.minecraft.screen.slot.SlotActionType.SWAP, mc.player);
                return;
            }
        }
        for (int slot = 9; slot < 36; slot++) {
            if (handler.getSlot(slot).getStack().isOf(net.minecraft.item.Items.ELYTRA)) {
                mc.interactionManager.clickSlot(handler.syncId, slot, 0,
                        net.minecraft.screen.slot.SlotActionType.QUICK_MOVE, mc.player);
                return;
            }
        }
    }

    private void goStore() {
        stopFlying();
        triedStorage.clear();
        warehouseTeleport = positionUpdates;
        send(("clan home " + clanHome.getValue().strip()).strip(), Stage.TO_STORE);
    }

    private void handleChestBinds() {
        boolean lootNow = isBindPressed(addLootChestBind);
        if (lootNow && !lootBindPressed) {
            toggleLookedChest(lootStorageChests, supplyStorageChests, "лута (жёлтый)");
        }
        lootBindPressed = lootNow;

        boolean supplyNow = isBindPressed(addSupplyChestBind);
        if (supplyNow && !supplyBindPressed) {
            toggleLookedChest(supplyStorageChests, lootStorageChests, "расходников (фиолетовый)");
        }
        supplyBindPressed = supplyNow;
    }

    private void toggleLookedChest(Set<BlockPos> target, Set<BlockPos> other, String label) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)
                || !(mc.world.getBlockEntity(hit.getBlockPos()) instanceof ChestBlockEntity)) {
            return;
        }
        BlockPos pos = hit.getBlockPos().toImmutable();
        other.remove(pos);
        if (!target.remove(pos)) {
            target.add(pos);
        }
    }

    private void findStorage() {
        if (!hasDepositableItems()) {
            returning = false;
            chest = null;
            marker = null;
            opensAt.clear();
            ensureElytraEquipped();
            enter(Stage.START);
            return;
        }
        if (stageTicks % 10 != 1) return;
        BlockPos best = null;
        double distance = 3.0 * 3.0;
        BlockPos playerPos = mc.player.getBlockPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = playerPos.add(dx, dy, dz);
                    if (triedStorage.contains(pos) || supplyStorageChests.contains(pos)) continue;
                    if (!(mc.world.getBlockEntity(pos) instanceof ChestBlockEntity)) continue;
                    double d = mc.player.squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (d <= distance) {
                        best = pos.toImmutable();
                        distance = d;
                    }
                }
            }
        }
        if (best == null) {
            timeout(100, "Нет сундуков в радиусе 3 блоков.");
            return;
        }
        chest = best;
        enter(Stage.STORE_OPEN);
    }

    private void openStorage() {
        if (stageTicks > 60) {
            openAttempts = 0;
            triedStorage.add(chest);
            enter(Stage.STORE_FIND);
            return;
        }
        Vec3d center = Vec3d.ofCenter(chest);
        Vec3d eye = mc.player.getEyePos();
        if (eye.distanceTo(center) > mc.player.getBlockInteractionRange()) {
            if (mc.player.getAbilities().allowFlying) {
                flyWithinReach(center, true);
            } else {
                triedStorage.add(chest);
                enter(Stage.STORE_FIND);
            }
            return;
        }
        stopFlying();
        if (mc.currentScreen != null) return;
        Vec3d direction = center.subtract(eye);
        mc.player.setYaw((float) (Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90));
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(direction.y,
                Math.sqrt(direction.x * direction.x + direction.z * direction.z))));
        if (aimedAt != searchClock - 1) {
            aimedAt = searchClock;
            return;
        }
        aimedAt = -1;
        var ray = mc.world.raycast(new RaycastContext(eye, center,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        BlockHitResult hit = (ray.getType() == HitResult.Type.BLOCK && ray.getBlockPos().equals(chest))
                ? ray
                : new BlockHitResult(center, net.minecraft.util.math.Direction.UP, chest, false);
        openedScreen = syncedInventory = -1;
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        enter(Stage.STORE_WAIT);
    }

    private void moveStorage() {
        if (stageTicks % 2 != 1) return;
        var handler = activeContainer();
        if (handler == null) return;
        if (!handler.getCursorStack().isEmpty()) {
            fail("Освободи курсор на складе.");
            return;
        }
        int size = handler.getRows() * 9;
        for (int i = size; i < handler.slots.size(); i++) {
            var slot = handler.getSlot(i);
            if (!slot.hasStack() || slot.getStack().isOf(net.minecraft.item.Items.ELYTRA)) continue;
            int before = slot.getStack().getCount();
            mc.interactionManager.clickSlot(handler.syncId, i, 0, net.minecraft.screen.slot.SlotActionType.QUICK_MOVE, mc.player);
            int moved = before - slot.getStack().getCount();
            if (moved <= 0) continue;
            return;
        }
        triedStorage.add(chest);
        enter(Stage.STORE_FINISH);
    }

    private List<String> sidebar() {
        var scoreboard = mc.world.getScoreboard();
        var objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        lines.add(clean(objective.getDisplayName().getString()));
        for (var entry : scoreboard.getScoreboardEntries(objective)) {
            if (!entry.hidden()) {
                lines.add(clean(Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()),
                        entry.name()).getString()));
            }
        }
        return lines;
    }

    private String currentAnarchy() {
        for (String line : sidebar()) {
            var matcher = ANARCHY.matcher(line);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return null;
    }

    private boolean hasCooldown() {
        for (String line : sidebar()) {
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("кулдаун") || lower.contains("cooldown") || lower.contains("кд")
                    || lower.contains("pvp") || lower.contains("пвп") || lower.contains("режим боя")) {
                return true;
            }
        }
        return false;
    }

    private static String clean(String text) {
        return FORMATTING.matcher(text).replaceAll("");
    }

    private double flightHeight() {
        return Math.min(mc.world.getBottomY() + mc.world.getHeight() - 3, home.y + 10);
    }

    private boolean cruiseTo(Vec3d target) {
        Vec3d position = mc.player.getEntityPos();
        double height = Math.max(flightHeight(), target.y);
        Vec3d horizontal = new Vec3d(target.x - position.x, 0, target.z - position.z);
        if (horizontal.lengthSquared() > 4) {
            if (position.y < height - 1.5) {
                flyTo(new Vec3d(position.x, height, position.z), 0.75);
            } else {
                flyTo(new Vec3d(target.x, height, target.z), 0.75);
            }
            return false;
        }
        return flyTo(target, 0.8);
    }

    private Vec3d routeGoal;
    private Vec3d progressPoint;
    private int stalledTicks;
    private FlightSearch planner;

    private boolean flyTo(Vec3d target, double radius) {
        return navigate(target, target, p -> p.squaredDistanceTo(target) <= radius * radius);
    }

    private boolean navigate(Vec3d goal, Vec3d direct, java.util.function.Predicate<Vec3d> reached) {
        Vec3d here = mc.player.getEntityPos();
        if (routeGoal == null || routeGoal.squaredDistanceTo(goal) > 1) {
            routeGoal = goal;
            planner = null;
            detour.clear();
            nextRouteAttempt = 0;
            progressPoint = here;
            stalledTicks = 0;
        }
        if (reached.test(here)) {
            stopFlying();
            planner = null;
            detour.clear();
            stalledTicks = 0;
            return true;
        }
        if (!activateFlight()) return false;
        if (here.squaredDistanceTo(progressPoint) > 0.25) {
            progressPoint = here;
            stalledTicks = 0;
        } else if (++stalledTicks % 25 == 0 && planner == null) {
            detour.clear();
            nextRouteAttempt = 0;
        }

        Vec3d delta = direct.subtract(here);
        double length = delta.length();
        Vec3d ahead = length > 8 ? here.add(delta.multiply(8 / length)) : direct;
        boolean clear = (length > 8 || reached.test(direct)) && pathClear(here, ahead);
        while (!detour.isEmpty() && here.squaredDistanceTo(detour.peek()) < 0.12) detour.remove();
        if (clear && (detour.isEmpty() || length <= 8)) {
            detour.clear();
            planner = null;
        } else {
            if (!detour.isEmpty() && !pathClear(here, detour.peek())) detour.clear();
            if (detour.isEmpty() && stageTicks >= nextRouteAttempt) {
                if (planner == null) planner = new FlightSearch(here, goal);
                if (planner.advance(reached)) {
                    planner = null;
                    nextRouteAttempt = detour.isEmpty() ? stageTicks + 5 : 0;
                }
            }
            if (detour.isEmpty()) {
                stopFlying();
                return false;
            }
            var backwards = detour.descendingIterator();
            while (backwards.hasNext()) {
                Vec3d point = backwards.next();
                if (pathClear(here, point)) {
                    while (!detour.peek().equals(point)) detour.remove();
                    break;
                }
            }
            delta = detour.peek().subtract(here);
        }
        Vec3d wanted = flightVelocity(delta);
        Vec3d velocity;
        if (stage == Stage.FLY_HOME && delayPongs) {
            velocity = wanted;
        } else {
            Vec3d current = mc.player.getVelocity();
            Vec3d change = wanted.subtract(current);
            velocity = current.add(change.multiply(Math.min(1, 0.42 / Math.max(0.001, change.length()))));
            if (velocity.dotProduct(delta) <= 0 || velocity.length() > delta.length()
                    || !pathClear(here, here.add(velocity))) velocity = wanted;
        }
        if (mc.player.isOnGround() && velocity.y < 0.28 && delta.y >= -0.2) {
            Vec3d lift = new Vec3d(velocity.x, 0.28, velocity.z);
            if (pathClear(here, here.add(lift))) velocity = lift;
        }
        if (!pathClear(here, here.add(velocity))) {
            detour.clear();
            velocity = Vec3d.ZERO;
        }
        mc.player.setVelocity(velocity);
        flying = true;
        return false;
    }

    private Vec3d flightVelocity(Vec3d difference) {
        boolean fastReturn = stage == Stage.FLY_HOME && delayPongs;
        double maxSpeed = fastReturn ? Math.max(FLIGHT_SPEED, 2.5) : FLIGHT_SPEED;
        double maxVertical = fastReturn ? 1.5 : 0.65;
        double scale = Math.min(1, maxSpeed / Math.max(0.001, difference.length()));
        if (Math.abs(difference.y) * scale > maxVertical) scale = maxVertical / Math.abs(difference.y);
        return difference.multiply(scale);
    }

    private record FlightNode(BlockPos cell, double distance, double score) {}

    private final class FlightSearch {
        private final Vec3d start, goal;
        private final PriorityQueue<FlightNode> frontier = new PriorityQueue<>(Comparator.comparingDouble(FlightNode::score));
        private final Map<BlockPos, Double> distances = new HashMap<>();
        private final Map<BlockPos, BlockPos> previous = new HashMap<>();
        private int visited;

        FlightSearch(Vec3d start, Vec3d goal) {
            this.start = start;
            this.goal = goal;
            distances.put(BlockPos.ORIGIN, 0.0);
            frontier.add(new FlightNode(BlockPos.ORIGIN, 0, start.distanceTo(goal)));
        }

        private Vec3d point(BlockPos cell) {
            return start.add(cell.getX(), cell.getY(), cell.getZ());
        }

        boolean advance(java.util.function.Predicate<Vec3d> reached) {
            for (int budget = 0; budget < 96 && !frontier.isEmpty() && visited < 3200; budget++) {
                FlightNode node = frontier.remove();
                BlockPos cell = node.cell();
                if (node.distance() > distances.get(cell)) continue;
                visited++;
                Vec3d from = point(cell);
                double remaining = from.distanceTo(goal);
                boolean localExit = remaining > 8 && remaining + 2 < start.distanceTo(goal)
                        && pathClear(from, from.add(goal.subtract(from).normalize().multiply(8)));
                if (reached.test(from) || localExit) {
                    while (!cell.equals(BlockPos.ORIGIN)) {
                        detour.addFirst(point(cell));
                        cell = previous.get(cell);
                    }
                    return true;
                }
                for (var direction : net.minecraft.util.math.Direction.values()) {
                    BlockPos next = cell.offset(direction);
                    double cost = node.distance() + 1;
                    if (cost >= distances.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;
                    Vec3d to = point(next);
                    if (!pathClear(from, to)) continue;
                    distances.put(next, cost);
                    previous.put(next, cell);
                    frontier.add(new FlightNode(next, cost, cost + 1.35 * to.distanceTo(goal)));
                }
            }
            return frontier.isEmpty() || visited >= 3200;
        }
    }

    private boolean pathClear(Vec3d start, Vec3d end) {
        Vec3d movement = end.subtract(start);
        int steps = Math.max(1, (int) Math.ceil(movement.length() / 0.25));
        Box playerBox = mc.player.getBoundingBox().contract(0.001);
        Vec3d offset = start.subtract(mc.player.getEntityPos());
        for (int step = 1; step <= steps; step++) {
            Vec3d delta = offset.add(movement.multiply((double) step / steps));
            Vec3d sample = mc.player.getEntityPos().add(delta);
            BlockPos block = BlockPos.ofFloored(sample);
            Box moved = playerBox.offset(delta.x, delta.y, delta.z);
            if (block.getY() < mc.world.getBottomY()
                    || block.getY() >= mc.world.getBottomY() + mc.world.getHeight() - 1
                    || !mc.world.isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                    || !mc.world.isSpaceEmpty(mc.player, moved)
                    || touchesFire(moved)) {
                return false;
            }
        }
        return true;
    }

    private boolean touchesFire(Box box) {
        int minX = (int) Math.floor(box.minX);
        int minY = (int) Math.floor(box.minY);
        int minZ = (int) Math.floor(box.minZ);
        int maxX = (int) Math.floor(box.maxX);
        int maxY = (int) Math.floor(box.maxY);
        int maxZ = (int) Math.floor(box.maxZ);
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    var state = mc.world.getBlockState(mutable.set(x, y, z));
                    var b = state.getBlock();
                    if (b instanceof net.minecraft.block.AbstractFireBlock
                            || b instanceof net.minecraft.block.CampfireBlock
                            || state.isOf(net.minecraft.block.Blocks.LAVA)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean closeTo(Vec3d target, double radius) {
        return mc.player.squaredDistanceTo(target) <= radius * radius;
    }

    private void holdPosition(Vec3d target) {
        if (!activateFlight()) {
            return;
        }
        Vec3d position = mc.player.getEntityPos();
        Vec3d correction = flightVelocity(target.subtract(position).multiply(0.4));
        mc.player.setVelocity(pathClear(position, position.add(correction)) ? correction : Vec3d.ZERO);
        flying = true;
    }

    private void prepareFlight(Stage next) {
        if (next == Stage.SEARCH) ensureElytraEquipped();
        if (mc.player.getAbilities().allowFlying || (delayPongs && (next == Stage.FLY_HOME || next == Stage.APPROACH))) {
            if (mc.player.getAbilities().allowFlying) activateFlight();
            enter(next);
        } else {
            waitForFlight(next, 0);
        }
    }

    private void waitForFlight(Stage next, int elapsed) {
        stopFlying();
        stageAfterFly = next;
        resumeFlightTick = elapsed;
        enter(Stage.WAIT_FLY);
    }

    private boolean activateFlight() {
        var abilities = mc.player.getAbilities();
        if (!abilities.allowFlying) {
            if (delayPongs && (stage == Stage.FLY_HOME || stage == Stage.APPROACH)) {
                return true;
            }
            waitForFlight(stage, stageTicks);
            return false;
        }
        if (!abilities.flying) {
            abilities.flying = true;
            mc.player.sendAbilitiesUpdate();
        }
        return true;
    }

    private void releasePong() {
        synchronized (frozenPongs) {
            delayPongs = false;
            CommonPongC2SPacket packet;
            while ((packet = frozenPongs.poll()) != null) {
                if (mc.player != null) mc.player.networkHandler.sendPacket(packet);
            }
        }
    }

    private void stopFlying() {
        if (flying && mc.player != null) {
            mc.player.setVelocity(Vec3d.ZERO);
        }
        flying = false;
    }

    private void send(String command, Stage next) {
        enter(next);
        mc.player.networkHandler.sendChatCommand(command);
    }

    private void enter(Stage next) {
        if (next != Stage.RECOVER) {
            stopRecoverMovement();
        }
        dev.wtfpolar.module.impl.utils.ChestStealer.wardenManaged = next == Stage.WAIT_FIRST_OPEN
                || next == Stage.WAIT_CHEST || next == Stage.LOOT || next.name().startsWith("STORE_");
        routeGoal = null;
        planner = null;
        stalledTicks = 0;
        stage = next;
        stageTicks = 0;
        nextRouteAttempt = 0;
        detour.clear();
    }

    private boolean timeout(int ticks, String reason) {
        if (stageTicks <= ticks) {
            return false;
        }
        fail(reason);
        return true;
    }

    private void fail(String reason) {
        setEnabled(false);
    }

    private enum Transfer { MOVED, BLOCKED, EMPTY }

    private Transfer stealContainer(GenericContainerScreenHandler handler) {
        var inv = handler.getInventory();
        java.util.ArrayList<Integer> nonEmpty = new java.util.ArrayList<>();
        for (int i = 0; i < inv.size(); i++) {
            var stack = inv.getStack(i);
            if (!stack.isEmpty() && !isJunk(stack)) nonEmpty.add(i);
        }
        if (nonEmpty.isEmpty()) return Transfer.EMPTY;
        int slot = nonEmpty.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(nonEmpty.size()));
        int before = inv.getStack(slot).getCount();
        mc.interactionManager.clickSlot(handler.syncId, slot, 0,
                net.minecraft.screen.slot.SlotActionType.QUICK_MOVE, mc.player);
        return !inv.getStack(slot).isEmpty() && inv.getStack(slot).getCount() >= before ? Transfer.BLOCKED : Transfer.MOVED;
    }

    private static boolean isNearBlocked(Vec3d point) {
        for (BlockPos blocked : BLOCKED_CHESTS) {
            if (Vec3d.ofCenter(blocked).squaredDistanceTo(point) <= 9.0) return true;
        }
        return false;
    }

    private static boolean isJunk(net.minecraft.item.ItemStack stack) {
        if (stack.isOf(net.minecraft.item.Items.WITHER_ROSE)
                || stack.isOf(net.minecraft.item.Items.ZOMBIE_VILLAGER_SPAWN_EGG)
                || stack.isOf(net.minecraft.item.Items.SHULKER_SPAWN_EGG)
                || stack.isOf(net.minecraft.item.Items.HONEY_BOTTLE)) {
            return true;
        }
        if (stack.isOf(net.minecraft.item.Items.ENCHANTED_BOOK)) {
            var enchantments = stack.get(net.minecraft.component.DataComponentTypes.STORED_ENCHANTMENTS);
            if (enchantments == null) return true;
            for (var entry : enchantments.getEnchantments()) {
                if (entry.matchesKey(net.minecraft.enchantment.Enchantments.MENDING)) return false;
            }
            return true;
        }
        return false;
    }

    private boolean isBindPressed(BindSetting bind) {
        int key = bind.getValue();
        return key > 0 && mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow(), key);
    }
}
