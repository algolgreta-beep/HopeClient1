package dev.wtfpolar.module.impl.utils.autowarden;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.goals.GoalNear;
import dev.wtfpolar.friend.FriendUtils;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.module.impl.render.WardenESP;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.math.ServerUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

@ModuleInfo(name = "Auto Warden", desc = "Лутает сундуки в городе вардена и носит добычу домой", category = Category.PVE)
public final class AutoWarden extends Module {
    private static final long COMMAND_SETTLE_TICKS = 160L;
    private static final int MAX_SWITCH_ATTEMPTS = 3;
    private static final long ACTION_INTERVAL_TICKS = 4L;
    private static final long OPEN_RETRY_TICKS = 30L;
    private static final int MAX_OPEN_ATTEMPTS = 5;
    private static final long OWN_TELEPORT_GRACE_MS = 20_000L;
    private static final int PRE_OPEN_SECONDS = 2;
    private static final int SCAN_RADIUS = 64;
    private static final int CROWD_RADIUS = 12;
    private static final double CROWD_PENALTY = 20.0;
    private static final int STORAGE_RADIUS = 24;
    private static final long RECONNECT_DELAY_MS = 5_000L;
    private static final int[][] PATROL = {{24, 0}, {0, 24}, {-24, 0}, {0, -24}, {16, 16}, {-16, 16}, {-16, -16}, {16, -16}};

    private final StringSetting homeName = new StringSetting(this, "Название дома", "");
    private final StringSetting homeAnarchy = new StringSetting(this, "Домашняя анархия", "", true);
    private final StringSetting lootAnarchies = new StringSetting(this, "Анархии для лута", "");
    private final SliderSetting maxChestWait = new SliderSetting(this, "Макс. ожидание сундука (с)", 900.0F, 0.0F, 3600.0F, 30.0F);
    private final SliderSetting homeWaitThreshold = new SliderSetting(this, "Ждать дома от (с)", 180.0F, 0.0F, 1800.0F, 10.0F);
    private final SliderSetting returnBuffer = new SliderSetting(this, "Запас на возврат (с)", 12.0F, 1.0F, 60.0F, 1.0F);
    private final BooleanSetting needInvisibility = new BooleanSetting(this, "Невидимость", true);
    private final SliderSetting minInvisibility = new SliderSetting(this, "Мин. невидимости", 2.0F, 1.0F, 16.0F, 1.0F)
            .setVisible(() -> this.needInvisibility.getValue());
    private final BooleanSetting needFood = new BooleanSetting(this, "Еда", true);
    private final SliderSetting minFood = new SliderSetting(this, "Мин. еды", 32.0F, 1.0F, 128.0F, 1.0F)
            .setVisible(() -> this.needFood.getValue());
    private final BooleanSetting needSpeed = new BooleanSetting(this, "Скорость", false);
    private final SliderSetting minSpeed = new SliderSetting(this, "Мин. скорости", 1.0F, 1.0F, 16.0F, 1.0F)
            .setVisible(() -> this.needSpeed.getValue());
    private final BooleanSetting fleeWarden = new BooleanSetting(this, "Убегать от вардена", true);
    private final BooleanSetting autoReconnect = new BooleanSetting(this, "Автореконнект", true);

    private final WardenScanner scanner = new WardenScanner();
    private final Rotation rotation = new Rotation();
    private final Map<Phase, Long> timeouts = new EnumMap<>(Phase.class);

    private Phase phase = Phase.IDLE;
    private List<Integer> lootList = List.of();
    private int homeAnarchyNumber = -1;
    private int currentAnarchy = -1;
    private int targetAnarchy = -1;
    private long tick;
    private long phaseEnteredTick;
    private long actionTick;
    private boolean actionStarted;
    private int substep;
    private long lastOpenTick = Long.MIN_VALUE / 2;
    private long storageRetryUntil;
    private long combatHoldUntil;
    private boolean wasDead;
    private boolean configInvalid;
    private BlockPos cityCenter;
    private BlockPos targetChest;
    private WardenScanner.ChestObservation targetObservation;
    private BlockPos storageCenter;
    private BlockPos activeStorageChest;
    private int patrolIndex;
    private int cycleLoot;
    private boolean[] ownSlots = new boolean[36];
    private long restockGaveUpUntil;
    private int depositedThisCycle;

    private int drinkTicks = -1;
    private int drinkSlot = -1;
    private long drinkCooldownUntil;

    private ServerInfo reconnectServer;
    private long reconnectAt;
    private boolean wasInWorld;
    private long lastCommandAt;

    public AutoWarden() {
        timeouts.put(Phase.ENSURE_ANARCHY, 500L);
        timeouts.put(Phase.HOME_TO_CITY, 500L);
        timeouts.put(Phase.SEARCH_CHEST, 600L);
        timeouts.put(Phase.PATROL_CITY, 3600L);
        timeouts.put(Phase.MOVE_TO_CHEST, 1200L);
        timeouts.put(Phase.RETURN_TO_CITY, 1200L);
        timeouts.put(Phase.OPEN_AND_LOOT, 600L);
        timeouts.put(Phase.PVP_HIDE, 3600L);
        timeouts.put(Phase.GO_TO_STORAGE, 3600L);
        timeouts.put(Phase.DEPOSIT_LOOT, 1800L);
        timeouts.put(Phase.RESTOCK, 1800L);
        ClientTickEvents.END_CLIENT_TICK.register(this::tickReconnect);
    }


    @Override
    protected void onEnable() {
        homeAnarchyNumber = WardenParsers.parseHomeAnarchy(homeAnarchy.getValue());
        lootList = WardenParsers.parseLootAnarchies(lootAnarchies.getValue(), homeAnarchyNumber);
        configInvalid = homeAnarchyNumber < 0 || lootList.isEmpty();
        resetRuntime();
        if (mc.player != null) ownSlots = WardenInventory.occupiedSlots(mc.player);
        if (configInvalid) return;
        rememberServer();
        applyBaritoneSettings(true);
        WardenESP esp = WardenESP.get();
        if (esp != null && !esp.isEnabled()) esp.setEnabled(true);
        if (!baritonePresent()) say("&cBaritone не найден — ходить по городу бот не сможет");
        say("&7Домашняя &f" + homeAnarchyNumber + "&7, лут на &f" + lootList);
    }

    @Override
    protected void onDisable() {
        stopDrinking();
        cancelNav();
        closeContainer();
        applyBaritoneSettings(false);
        scanner.clearWorld();
        phase = Phase.IDLE;
        reconnectAt = 0L;
    }


    @EventHandler
    public void onTick(EventTick event) {
        ClientPlayerEntity player = mc.player;
        ClientWorld world = mc.world;
        if (player == null || world == null || mc.interactionManager == null) return;
        if (configInvalid) {
            say("&cУкажи домашнюю анархию и хотя бы одну анархию для лута");
            setEnabled(false);
            return;
        }
        rememberServer();
        tick++;
        int scoreboard = ServerUtil.getAnarchy();
        if (scoreboard > 0) currentAnarchy = scoreboard;

        if (mc.currentScreen instanceof DeathScreen) player.requestRespawn();
        handleDeath(player);
        if (player.isDead()) return;

        if (cityPhase() && dangerNearby(player, world)) {
            if (phase != Phase.PVP_HIDE) setPhase(Phase.PVP_HIDE, "опасность рядом");
        } else if (phase == Phase.PVP_HIDE && System.currentTimeMillis() >= combatHoldUntil && !ServerUtil.isInPvp()) {
            setPhase(carryingLoot(player) ? Phase.GO_TO_STORAGE : Phase.SEARCH_CHEST, "опасность ушла");
        }

        long timeout = phase == Phase.HOME_WAIT
                ? Math.round((maxChestWait.getValue() + 24.0) * 20.0)
                : timeouts.getOrDefault(phase, Long.MAX_VALUE);
        if (timeout != Long.MAX_VALUE && tick - phaseEnteredTick >= timeout) {
            failCurrentPhase("фаза " + phase + " зависла");
        }

        if (cityPhase() && onHomeAnarchy()) {
            cancelNav();
            closeContainer();
            setPhase(Phase.ENSURE_ANARCHY, "я на домашней анархии — тут ничего не делаю, иду на анку фарма");
        }

        if (tickDrink(player)) return;

        switch (phase) {
            case IDLE -> tickIdle(player);
            case ENSURE_ANARCHY -> tickEnsureAnarchy();
            case HOME_TO_CITY -> tickHomeToCity(player);
            case SEARCH_CHEST -> tickSearchChest(player, world);
            case PATROL_CITY -> tickPatrol(player, world);
            case MOVE_TO_CHEST -> tickMoveToChest(player);
            case HOME_WAIT -> tickHomeWait();
            case RETURN_TO_CITY -> tickReturnToCity();
            case OPEN_AND_LOOT -> tickOpenAndLoot(player);
            case PVP_HIDE -> tickHide(player, world);
            case GO_TO_STORAGE -> tickGoStorage(player);
            case DEPOSIT_LOOT -> tickDeposit(player, world);
            case RESTOCK -> tickRestock(player, world);
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isReceive() || !(event.getPacket() instanceof GameMessageS2CPacket message)) return;
        String text = message.content().getString();
        WardenParsers.parseAnarchy(text).ifPresent(value -> currentAnarchy = value);
        WardenParsers.parseCombatHoldMillis(text)
                .ifPresent(ms -> combatHoldUntil = Math.max(combatHoldUntil, System.currentTimeMillis() + ms));
        if (WardenParsers.indicatesFullAnarchy(text) && targetAnarchy >= 0) {
            rotation.avoidFor(targetAnarchy, 120_000L, System.currentTimeMillis());
            setPhase(Phase.ENSURE_ANARCHY, "анархия " + targetAnarchy + " заполнена");
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        reconnectAt = 0L;
        if (System.currentTimeMillis() - lastCommandAt < OWN_TELEPORT_GRACE_MS) return;
        if (!configInvalid && phase != Phase.IDLE) {
            scanner.clearWorld();
            setPhase(Phase.ENSURE_ANARCHY, "переподключение");
        }
    }


    private void tickIdle(ClientPlayerEntity player) {
        if (tick < storageRetryUntil) return;
        boolean needsStorage = carryingLoot(player) || needRestock(player);
        setPhase(needsStorage ? Phase.GO_TO_STORAGE : Phase.ENSURE_ANARCHY,
                needsStorage ? "сначала домой: лут или расходники" : "старт ротации");
    }

    private void tickEnsureAnarchy() {
        if (!actionStarted) {
            targetAnarchy = rotation.pickNext(lootList, System.currentTimeMillis());
            if (targetAnarchy < 0) {
                failSafe("нет доступной анархии для лута");
                return;
            }
            if (currentAnarchy != targetAnarchy) {
                scanner.clearWorld();
                switchAnarchy(targetAnarchy);
            }
            substep = 0;
            startAction();
        } else if (currentAnarchy == targetAnarchy || !anarchyKnown() && elapsed(COMMAND_SETTLE_TICKS)) {
            currentAnarchy = targetAnarchy;
            setPhase(Phase.HOME_TO_CITY, "анархия " + targetAnarchy);
        } else if (elapsed(COMMAND_SETTLE_TICKS)) {
            if (++substep < MAX_SWITCH_ATTEMPTS) {
                switchAnarchy(targetAnarchy);
                actionTick = tick;
            } else {
                rotation.avoidFor(targetAnarchy, 120_000L, System.currentTimeMillis());
                say("&cНе удалось зайти на анку &f" + targetAnarchy + "&c, пробую другую");
                actionStarted = false;
            }
        }
    }

    private void tickHomeToCity(ClientPlayerEntity player) {
        if (needRestock(player)) {
            setPhase(Phase.GO_TO_STORAGE, "не хватает расходников");
        } else if (!actionStarted) {
            home();
            startAction();
        } else if (elapsed(COMMAND_SETTLE_TICKS)) {
            cityCenter = player.getBlockPos();
            setPhase(Phase.SEARCH_CHEST, "в городе вардена");
        }
    }

    private void tickSearchChest(ClientPlayerEntity player, ClientWorld world) {
        long now = System.currentTimeMillis();
        Optional<WardenScanner.ChestObservation> selected = findChest(player, world, now);
        if (selected.isEmpty()) {
            setPhase(Phase.PATROL_CITY, "сундуков не видно, патруль");
            return;
        }
        selectChest(selected.get());
        int remaining = selected.get().remainingSeconds(now);
        if (remaining > homeWaitThreshold.getValue().intValue()) {
            setPhase(Phase.HOME_WAIT, "сундук через " + remaining + "с, жду дома");
        } else {
            setPhase(Phase.MOVE_TO_CHEST, "иду к сундуку");
        }
    }

    private void tickPatrol(ClientPlayerEntity player, ClientWorld world) {
        Optional<WardenScanner.ChestObservation> selected = findChest(player, world, System.currentTimeMillis());
        if (selected.isPresent()) {
            selectChest(selected.get());
            setPhase(Phase.MOVE_TO_CHEST, "патруль нашёл сундук");
        } else if (!isPathing() || elapsed(200L)) {
            BlockPos center = cityCenter == null ? player.getBlockPos() : cityCenter;
            int[] offset = PATROL[Math.floorMod(patrolIndex++, PATROL.length)];
            pathTo(center.add(offset[0], 0, offset[1]), 3);
            startAction();
        }
    }

    private void tickMoveToChest(ClientPlayerEntity player) {
        if (targetChest == null) {
            setPhase(Phase.SEARCH_CHEST, "цели нет");
        } else if (player.squaredDistanceTo(Vec3d.ofCenter(targetChest)) <= 16.0) {
            cancelNav();
            setPhase(Phase.OPEN_AND_LOOT, "у сундука");
        } else if (!isPathing()) {
            pathTo(targetChest, 2);
        }
    }

    private void tickHomeWait() {
        if (!actionStarted) {
            if (currentAnarchy != homeAnarchyNumber) {
                switchAnarchy(homeAnarchyNumber);
                substep = 0;
            } else {
                home();
                substep = 1;
            }
            startAction();
        } else if (substep == 0 && elapsed(COMMAND_SETTLE_TICKS)) {
            currentAnarchy = homeAnarchyNumber;
            home();
            substep = 1;
            actionTick = tick;
        } else if (substep == 1 && elapsed(COMMAND_SETTLE_TICKS)) {
            int remaining = targetObservation == null ? 0 : targetObservation.remainingSeconds(System.currentTimeMillis());
            if (remaining <= returnBuffer.getValue().intValue() + PRE_OPEN_SECONDS) {
                setPhase(Phase.RETURN_TO_CITY, "пора возвращаться к сундуку");
            }
        }
    }

    private void tickReturnToCity() {
        if (!actionStarted) {
            switchAnarchy(targetAnarchy);
            startAction();
        } else if (substep == 0 && elapsed(COMMAND_SETTLE_TICKS)) {
            home();
            currentAnarchy = targetAnarchy;
            substep = 1;
            actionTick = tick;
        } else if (substep == 1 && elapsed(COMMAND_SETTLE_TICKS)) {
            setPhase(Phase.MOVE_TO_CHEST, "вернулся к сундуку");
        }
    }

    private void tickOpenAndLoot(ClientPlayerEntity player) {
        ScreenHandler handler = foreignHandler();
        if (handler == null) {
            if (!actionStarted || elapsed(OPEN_RETRY_TICKS)) {
                if (targetChest != null && substep < MAX_OPEN_ATTEMPTS && openContainer(targetChest)) {
                    substep++;
                    startAction();
                } else {
                    scanner.markFailed(targetChest, System.currentTimeMillis());
                    setPhase(Phase.SEARCH_CHEST, "не открылся сундук");
                }
            }
            return;
        }
        if (!actionReady()) return;
        if (WardenInventory.freeSlots(player) > 0 && WardenInventory.takeFirst(handler, WardenInventory::isValuable)) {
            cycleLoot++;
            actionTick = tick;
            return;
        }
        closeContainer();
        scanner.markLooted(targetChest);
        rotation.onChestLooted(targetAnarchy);
        say("&7Сундук облутан: &f" + cycleLoot + " &7предм.");
        boolean store = cycleLoot >= 1 || WardenInventory.freeSlots(player) <= 2 || needRestock(player);
        setPhase(store ? Phase.GO_TO_STORAGE : Phase.SEARCH_CHEST, store ? "несу лут домой" : "ищу следующий сундук");
    }

    private void tickHide(ClientPlayerEntity player, ClientWorld world) {
        Optional<Vec3d> danger = nearestDanger(player, world);
        if (danger.isEmpty()) return;
        Vec3d away = player.getEntityPos().subtract(danger.get()).normalize();
        if (away.lengthSquared() < 1.0E-6) away = new Vec3d(1.0, 0.0, 0.0);
        if (!isPathing() || elapsed(100L)) {
            pathTo(BlockPos.ofFloored(player.getEntityPos().add(away.multiply(24.0))), 3);
            startAction();
        }
    }

    private void tickGoStorage(ClientPlayerEntity player) {
        if (!actionStarted) {
            if (currentAnarchy != homeAnarchyNumber) {
                switchAnarchy(homeAnarchyNumber);
                substep = 0;
            } else {
                home();
                substep = 1;
            }
            startAction();
        } else if (substep == 0 && (currentAnarchy == homeAnarchyNumber && actionReady() || elapsed(COMMAND_SETTLE_TICKS))) {
            if (anarchyKnown() && currentAnarchy != homeAnarchyNumber) {
                switchAnarchy(homeAnarchyNumber);
                actionTick = tick;
                return;
            }
            currentAnarchy = homeAnarchyNumber;
            home();
            substep = 1;
            actionTick = tick;
        } else if (substep == 1 && elapsed(COMMAND_SETTLE_TICKS)) {
            storageCenter = player.getBlockPos();
            setPhase(Phase.DEPOSIT_LOOT, "дома у склада");
        }
    }

    private void tickDeposit(ClientPlayerEntity player, ClientWorld world) {
        if (foreignHandler() == null && !carryingLoot(player)) {
            afterDeposit(player);
            return;
        }
        WardenScanner.StorageChest deposit = storage(world, WardenScanner.StorageKind.DEPOSIT);
        if (deposit == null) {
            delayStorageRetry("Не найден сундук без таблички для лута");
            return;
        }
        if (!ensureStorageOpen(player, deposit.position())) return;
        ScreenHandler handler = foreignHandler();
        if (handler == null || !actionReady()) return;
        if (WardenInventory.putLoot(handler, player, ownSlots)) {
            depositedThisCycle++;
            actionTick = tick;
            return;
        }
        closeContainer();
        rotation.onDeposited(targetAnarchy, depositedThisCycle);
        afterDeposit(player);
    }

    private void afterDeposit(ClientPlayerEntity player) {
        if (needRestock(player)) {
            setPhase(Phase.RESTOCK, "пополняю расходники");
        } else {
            completeCycle();
        }
    }

    private void tickRestock(ClientPlayerEntity player, ClientWorld world) {
        if (!suppliesMissing(player)) {
            closeContainer();
            completeCycle();
            return;
        }
        WardenScanner.StorageChest chest = storage(world, WardenScanner.StorageKind.RESTOCK);
        if (chest == null) {
            giveUpRestock("Не найден сундук с табличкой (в " + STORAGE_RADIUS + " блоках от /home) для расходников");
            return;
        }
        if (!ensureStorageOpen(player, chest.position())) return;
        ScreenHandler handler = foreignHandler();
        if (handler == null || !actionReady()) return;
        if (take(handler, needInvisibility, WardenInventory.countInvisibility(player), minInvisibility, WardenInventory::isInvisibility)
                || take(handler, needFood, WardenInventory.countFood(player), minFood, WardenInventory::isFood)
                || take(handler, needSpeed, WardenInventory.countSpeed(player), minSpeed, WardenInventory::isSpeed)) {
            actionTick = tick;
        } else {
            giveUpRestock("В сундуке с табличкой не хватает расходников");
        }
    }


    private boolean take(ScreenHandler handler, BooleanSetting enabled, int have, SliderSetting min, Predicate<ItemStack> predicate) {
        return enabled.getValue() && have < min.getValue().intValue()
                && WardenInventory.takeUpTo(handler, predicate, min.getValue().intValue() - have);
    }


    private boolean tickDrink(ClientPlayerEntity player) {
        boolean want = needInvisibility.getValue() && drinkPhase() && tick >= drinkCooldownUntil
                && mc.currentScreen == null && lacksInvisibility(player);
        if (!want) {
            stopDrinking();
            return false;
        }
        if (drinkTicks < 0) {
            int slot = WardenInventory.findSlot(player, WardenInventory::isInvisibility, 0, 9);
            if (slot < 0) {
                int main = WardenInventory.findSlot(player, WardenInventory::isInvisibility, 9, 36);
                if (main < 0) return false;
                mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, main,
                        player.getInventory().getSelectedSlot(), SlotActionType.SWAP, player);
                return true;
            }
            cancelNav();
            drinkSlot = slot;
            drinkTicks = 0;
        }
        if (++drinkTicks > 80) {
            stopDrinking();
            drinkCooldownUntil = tick + 200L;
            return false;
        }
        player.getInventory().setSelectedSlot(drinkSlot);
        player.setPitch(-60.0F);
        mc.options.useKey.setPressed(true);
        if (!player.isUsingItem() && drinkTicks % 10 == 1) mc.interactionManager.interactItem(player, Hand.MAIN_HAND);
        return true;
    }

    private static boolean anarchyKnown() {
        return ServerUtil.getAnarchy() > 0;
    }

    private boolean onHomeAnarchy() {
        return anarchyKnown() && ServerUtil.getAnarchy() == homeAnarchyNumber;
    }

    private boolean cityPhase() {
        return switch (phase) {
            case SEARCH_CHEST, PATROL_CITY, MOVE_TO_CHEST, OPEN_AND_LOOT, PVP_HIDE -> true;
            default -> false;
        };
    }

    private boolean drinkPhase() {
        return switch (phase) {
            case SEARCH_CHEST, PATROL_CITY, MOVE_TO_CHEST, OPEN_AND_LOOT, PVP_HIDE -> true;
            case RETURN_TO_CITY -> substep == 1;
            default -> false;
        };
    }

    private static boolean lacksInvisibility(ClientPlayerEntity player) {
        StatusEffectInstance effect = player.getStatusEffect(StatusEffects.INVISIBILITY);
        return effect == null || !effect.isInfinite() && effect.getDuration() <= 200;
    }

    private void stopDrinking() {
        if (drinkTicks >= 0 && mc.options != null) mc.options.useKey.setPressed(false);
        drinkTicks = -1;
        drinkSlot = -1;
    }

    private Optional<WardenScanner.ChestObservation> findChest(ClientPlayerEntity player, ClientWorld world, long now) {
        return scanner.selectBest(
                scanner.scanLootChests(world, player, SCAN_RADIUS, CROWD_RADIUS, now),
                player.getEntityPos(), maxChestWait.getValue().intValue(), CROWD_PENALTY, now);
    }

    private void selectChest(WardenScanner.ChestObservation observation) {
        targetObservation = observation;
        targetChest = observation.position();
    }

    private WardenScanner.StorageChest storage(ClientWorld world, WardenScanner.StorageKind kind) {
        BlockPos center = storageCenter == null ? mc.player.getBlockPos() : storageCenter;
        return scanner.scanStorage(world, center, STORAGE_RADIUS).stream()
                .filter(c -> c.kind() == kind)
                .findFirst()
                .orElse(null);
    }

    private void completeCycle() {
        say("&aЦикл завершён, сдано &f" + depositedThisCycle + " &aслотов");
        scanner.clearLootedCycle();
        cycleLoot = 0;
        depositedThisCycle = 0;
        setPhase(Phase.IDLE, "цикл завершён");
    }

    private boolean ensureStorageOpen(ClientPlayerEntity player, BlockPos pos) {
        if (foreignHandler() != null && pos.equals(activeStorageChest)) return true;
        if (player.squaredDistanceTo(Vec3d.ofCenter(pos)) > 16.0) {
            if (!isPathing()) pathTo(pos, 2);
            return false;
        }
        cancelNav();
        if (tick - lastOpenTick < OPEN_RETRY_TICKS) return false;
        activeStorageChest = pos;
        lastOpenTick = tick;
        return openContainer(pos);
    }

    private boolean openContainer(BlockPos pos) {
        if (mc.player == null || mc.interactionManager == null || pos == null) return false;
        Vec3d center = Vec3d.ofCenter(pos);
        Vec3d eye = mc.player.getEyePos();
        Vec3d diff = center.subtract(eye);
        mc.player.setYaw((float) (Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0));
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z))));
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                mc.player.getYaw(), mc.player.getPitch(), mc.player.isOnGround(), mc.player.horizontalCollision));
        Vec3d back = eye.subtract(center);
        Direction face = Direction.getFacing(back.x, back.y, back.z);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(center, face, pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private ScreenHandler foreignHandler() {
        ClientPlayerEntity player = mc.player;
        if (player == null || player.currentScreenHandler == null || player.currentScreenHandler == player.playerScreenHandler) return null;
        return player.currentScreenHandler;
    }

    private void closeContainer() {
        if (mc.player != null && foreignHandler() != null) mc.player.closeHandledScreen();
        activeStorageChest = null;
    }

    private boolean dangerNearby(ClientPlayerEntity player, ClientWorld world) {
        if (nearestDanger(player, world).isPresent()) {
            combatHoldUntil = Math.max(combatHoldUntil, System.currentTimeMillis() + 10_000L);
            return true;
        }
        return ServerUtil.isInPvp() || System.currentTimeMillis() < combatHoldUntil;
    }

    private Optional<Vec3d> nearestDanger(ClientPlayerEntity player, ClientWorld world) {
        List<Vec3d> positions = new ArrayList<>();
        if (fleeWarden.getValue()) {
            for (WardenEntity warden : world.getEntitiesByClass(WardenEntity.class, player.getBoundingBox().expand(32.0), e -> true)) {
                positions.add(warden.getEntityPos());
            }
        }
        if (phase == Phase.OPEN_AND_LOOT) {
            Vec3d self = player.getEntityPos();
            return positions.stream().min(Comparator.comparingDouble(self::squaredDistanceTo));
        }
        for (PlayerEntity other : world.getPlayers()) {
            if (other != player && other.isAlive() && !other.isCreative() && !other.isSpectator()
                    && !FriendUtils.isFriend(other) && player.squaredDistanceTo(other) <= 256.0) {
                positions.add(other.getEntityPos());
            }
        }
        Vec3d self = player.getEntityPos();
        return positions.stream().min(Comparator.comparingDouble(self::squaredDistanceTo));
    }

    private boolean suppliesMissing(ClientPlayerEntity player) {
        return needInvisibility.getValue() && WardenInventory.countInvisibility(player) < minInvisibility.getValue().intValue()
                || needFood.getValue() && WardenInventory.countFood(player) < minFood.getValue().intValue()
                || needSpeed.getValue() && WardenInventory.countSpeed(player) < minSpeed.getValue().intValue();
    }

    private boolean needRestock(ClientPlayerEntity player) {
        return tick >= restockGaveUpUntil && suppliesMissing(player);
    }

    private boolean carryingLoot(ClientPlayerEntity player) {
        return WardenInventory.carryingLoot(player, ownSlots);
    }

    private void giveUpRestock(String reason) {
        closeContainer();
        restockGaveUpUntil = tick + 6000L;
        say("&c" + reason + " &7— иду фармить с тем, что есть");
        completeCycle();
    }

    private void handleDeath(ClientPlayerEntity player) {
        boolean dead = player.isDead();
        if (dead && !wasDead) {
            wasDead = true;
            rotation.onDeath(targetAnarchy);
            cancelNav();
            say("&cУмер на анархии &f" + targetAnarchy);
            setPhase(Phase.IDLE, "смерть");
        } else if (!dead) {
            wasDead = false;
        }
    }

    private void failCurrentPhase(String reason) {
        rotation.onFailedCycle(targetAnarchy);
        scanner.markFailed(targetChest, System.currentTimeMillis());
        cancelNav();
        closeContainer();
        setPhase(Phase.ENSURE_ANARCHY, reason + ", меняю анархию");
    }

    private void failSafe(String reason) {
        say("&c" + reason);
        setPhase(Phase.IDLE, reason);
    }

    private void delayStorageRetry(String reason) {
        closeContainer();
        storageRetryUntil = tick + 1200L;
        failSafe(reason + " (повтор через минуту)");
    }

    private void setPhase(Phase next, String reason) {
        if (phase == next) return;
        if (next != Phase.PVP_HIDE && phase != Phase.PVP_HIDE) say("&7" + reason);
        phase = next;
        phaseEnteredTick = tick;
        actionStarted = false;
        substep = 0;
        actionTick = tick;
        lastOpenTick = Long.MIN_VALUE / 2;
        activeStorageChest = null;
    }

    private void startAction() {
        actionStarted = true;
        actionTick = tick;
    }

    private boolean elapsed(long ticks) {
        return actionStarted && tick - actionTick >= ticks;
    }

    private boolean actionReady() {
        return tick - actionTick >= ACTION_INTERVAL_TICKS;
    }

    private void switchAnarchy(int number) {
        if (number > 0) command("an" + number);
    }

    private void home() {
        String name = homeName.getValue() == null ? "" : homeName.getValue().trim();
        command(name.isEmpty() ? "home" : "home " + name);
    }

    private void command(String command) {
        if (mc.player != null && mc.player.networkHandler != null) {
            lastCommandAt = System.currentTimeMillis();
            mc.player.networkHandler.sendChatCommand(command);
        }
    }

    private void say(String text) {
        ChatUtils.addChatMessage("&7[AW] " + text);
    }

    private void resetRuntime() {
        tick = 0L;
        phase = Phase.IDLE;
        phaseEnteredTick = 0L;
        actionTick = 0L;
        actionStarted = false;
        substep = 0;
        lastOpenTick = Long.MIN_VALUE / 2;
        storageRetryUntil = 0L;
        restockGaveUpUntil = 0L;
        combatHoldUntil = 0L;
        wasDead = false;
        currentAnarchy = -1;
        targetAnarchy = -1;
        cityCenter = null;
        targetChest = null;
        targetObservation = null;
        storageCenter = null;
        activeStorageChest = null;
        patrolIndex = 0;
        cycleLoot = 0;
        depositedThisCycle = 0;
        reconnectAt = 0L;
        lastCommandAt = 0L;
        drinkCooldownUntil = 0L;
        stopDrinking();
        scanner.clearWorld();
        rotation.reset();
    }


    private void rememberServer() {
        ServerInfo info = mc.getCurrentServerEntry();
        if (info != null && !info.isLocal() && !info.isRealm()) reconnectServer = info;
    }

    private void tickReconnect(MinecraftClient client) {
        boolean inWorld = client.world != null && client.player != null;
        if (!isEnabled() || configInvalid || !autoReconnect.getValue() || reconnectServer == null) {
            wasInWorld = inWorld;
            return;
        }
        if (inWorld) {
            wasInWorld = true;
            reconnectAt = 0L;
            return;
        }
        if (wasInWorld) {
            wasInWorld = false;
            lastCommandAt = 0L;
            reconnectAt = System.currentTimeMillis() + RECONNECT_DELAY_MS;
            cancelNav();
        }
        if (reconnectAt != 0L && System.currentTimeMillis() >= reconnectAt && !(client.currentScreen instanceof ConnectScreen)) {
            reconnectAt = 0L;
            ConnectScreen.connect(new TitleScreen(), client, ServerAddress.parse(reconnectServer.address), reconnectServer, false, null);
        }
    }


    private static IBaritone baritone() {
        return BaritoneAPI.getProvider().getPrimaryBaritone();
    }

    private static boolean baritonePresent() {
        try {
            return baritone() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void pathTo(BlockPos pos, int radius) {
        if (pos == null) return;
        try {
            baritone().getCustomGoalProcess().setGoalAndPath(new GoalNear(pos, radius));
        } catch (Throwable ignored) {
        }
    }

    private boolean isPathing() {
        try {
            IBaritone b = baritone();
            return b.getCustomGoalProcess().isActive() || b.getPathingBehavior().isPathing();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void cancelNav() {
        try {
            baritone().getPathingBehavior().cancelEverything();
        } catch (Throwable ignored) {
        }
    }

    private static final Map<baritone.api.Settings.Setting<?>, Object> SAVED_BARITONE = new HashMap<>();

    private static <T> void setBaritone(baritone.api.Settings.Setting<T> setting, T value) {
        SAVED_BARITONE.putIfAbsent(setting, setting.value);
        setting.value = value;
    }

    @SuppressWarnings("unchecked")
    private static void applyBaritoneSettings(boolean enable) {
        if (!baritonePresent()) return;
        try {
            if (enable) {
                var s = BaritoneAPI.getSettings();
                setBaritone(s.allowBreak, false);
                setBaritone(s.allowPlace, false);
                setBaritone(s.allowParkour, false);
                setBaritone(s.allowWaterBucketFall, false);
                setBaritone(s.maxFallHeightNoWater, 3);
            } else {
                for (var entry : SAVED_BARITONE.entrySet()) {
                    ((baritone.api.Settings.Setting<Object>) entry.getKey()).value = entry.getValue();
                }
                SAVED_BARITONE.clear();
            }
        } catch (Throwable ignored) {
        }
    }


    private enum Phase {
        IDLE,
        ENSURE_ANARCHY,
        HOME_TO_CITY,
        SEARCH_CHEST,
        PATROL_CITY,
        MOVE_TO_CHEST,
        HOME_WAIT,
        RETURN_TO_CITY,
        OPEN_AND_LOOT,
        PVP_HIDE,
        GO_TO_STORAGE,
        DEPOSIT_LOOT,
        RESTOCK
    }

    private static final class Rotation {
        private final Map<Integer, Metrics> metrics = new HashMap<>();
        private int cursor;

        int pickNext(List<Integer> candidates, long now) {
            if (candidates.isEmpty()) return -1;
            boolean anyAvailable = candidates.stream().anyMatch(v -> !isAvoided(v, now));
            int selected = -1;
            double best = Double.NEGATIVE_INFINITY;
            for (int offset = 0; offset < candidates.size(); offset++) {
                int candidate = candidates.get(Math.floorMod(cursor + offset, candidates.size()));
                if (anyAvailable && isAvoided(candidate, now)) continue;
                double score = score(candidate, now);
                if (score > best) {
                    selected = candidate;
                    best = score;
                }
            }
            if (selected >= 0) {
                cursor = Math.floorMod(candidates.indexOf(selected) + 1, candidates.size());
                get(selected).visits++;
            }
            return selected;
        }

        private double score(int anarchy, long now) {
            Metrics m = get(anarchy);
            return m.deposited * 4.0 + m.looted * 2.0 + 12.0 / (m.visits + 1.0)
                    - m.deaths * 24.0 - m.failed * 8.0 - (isAvoided(anarchy, now) ? 1_000_000.0 : 0.0);
        }

        void onChestLooted(int anarchy) {
            if (anarchy >= 0) get(anarchy).looted++;
        }

        void onDeposited(int anarchy, int count) {
            if (anarchy >= 0 && count > 0) get(anarchy).deposited += count;
        }

        void onDeath(int anarchy) {
            if (anarchy >= 0) get(anarchy).deaths++;
        }

        void onFailedCycle(int anarchy) {
            if (anarchy >= 0) get(anarchy).failed++;
        }

        void avoidFor(int anarchy, long duration, long now) {
            if (anarchy >= 0) get(anarchy).avoidUntil = Math.max(get(anarchy).avoidUntil, now + duration);
        }

        boolean isAvoided(int anarchy, long now) {
            Metrics m = metrics.get(anarchy);
            return m != null && m.avoidUntil > now;
        }

        void reset() {
            metrics.clear();
            cursor = 0;
        }

        private Metrics get(int anarchy) {
            return metrics.computeIfAbsent(anarchy, k -> new Metrics());
        }

        private static final class Metrics {
            int visits;
            int deaths;
            int looted;
            int deposited;
            int failed;
            long avoidUntil;
        }
    }
}
