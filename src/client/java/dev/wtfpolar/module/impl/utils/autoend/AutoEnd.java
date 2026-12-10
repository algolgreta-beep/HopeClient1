package dev.wtfpolar.module.impl.utils.autoend;

import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.InputEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.math.ServerUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.WallHangingSignBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.AxeItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

@ModuleInfo(name = "AutoEnd", desc = "Ломает кувшины, чистит археологические блоки и подбирает лут", category = Category.PVE)
public final class AutoEnd extends Module {
    private static final double REACH_SQ = 18.0625;
    private static final double SEARCH_MAX_SQ = 22500.0;
    private static final int TARGET_COOLDOWN = 1200;

    private final SliderSetting potsBeforeHome = new SliderSetting(this, "Кувшинов до дома", 5.0F, 1.0F, 64.0F, 1.0F);
    private final BooleanSetting skipJunk = new BooleanSetting(this, "Не брать мусор", true);
    private final BooleanSetting autoSupply = new BooleanSetting(this, "Авто-снабжение", true);
    private final StringSetting supplySign = new StringSetting(this, "Табличка снабжения", "ресы")
            .setVisible(() -> this.autoSupply.getValue());
    private final BooleanSetting takeFood = new BooleanSetting(this, "Брать еду", true)
            .setVisible(() -> this.autoSupply.getValue());
    private final SliderSetting foodCount = new SliderSetting(this, "Количество еды", 16.0F, 1.0F, 64.0F, 1.0F)
            .setVisible(() -> this.autoSupply.getValue() && this.takeFood.getValue());
    private final BooleanSetting takeInvisibility = new BooleanSetting(this, "Брать невидимость", true)
            .setVisible(() -> this.autoSupply.getValue());
    private final SliderSetting invisibilityCount = new SliderSetting(this, "Зелий невидимости", 3.0F, 1.0F, 16.0F, 1.0F)
            .setVisible(() -> this.autoSupply.getValue() && this.takeInvisibility.getValue());
    private final BooleanSetting takeSpeed = new BooleanSetting(this, "Брать скорость", true)
            .setVisible(() -> this.autoSupply.getValue());
    private final SliderSetting speedCount = new SliderSetting(this, "Зелий скорости", 3.0F, 1.0F, 16.0F, 1.0F)
            .setVisible(() -> this.autoSupply.getValue() && this.takeSpeed.getValue());
    private final StringSetting farmAnarchies = new StringSetting(this, "Анархия", "");
    private final StringSetting storageAnarchy = new StringSetting(this, "Анархия склада", "", true);
    private final SliderSetting deathsBeforeSwitch = new SliderSetting(this, "Смертей до смены анархии", 3.0F, 1.0F, 20.0F, 1.0F);

    private final EndNavigator nav = new EndNavigator(mc);

    private Phase phase = Phase.FARMING;
    private int phaseTicks;
    private BlockPos targetPosition;
    private boolean targetBrushable;
    private boolean potBreakingRequested;
    private int recentPotBreakingTicks;
    private int potAttackCooldown;
    private boolean brushUseRequested;
    private boolean navigationRequested;
    private int actionCooldownTicks;
    private int navigationRetryTicks;
    private int targetAimTicks;
    private int brushActionDelayTicks;
    private int initialBrushHotbarSlot = -1;
    private int brushInventorySlot = -1;
    private int brushHotbarSlot = -1;
    private boolean brushSwappedIntoHotbar;
    private final Map<BlockPos, Integer> targetCooldownTicks = new HashMap<>();
    private BlockPos patrolTarget;
    private int harvestedPotCount;
    private boolean returnHomeAfterLoot;

    private int searchChunkX = Integer.MIN_VALUE;
    private int searchChunkZ = Integer.MIN_VALUE;
    private int searchChunkRadius = -1;
    private int searchChunkIndex;
    private double searchBestDistanceSq = SEARCH_MAX_SQ;
    private BlockPos searchBest;
    private boolean searchBestBrushable;
    private boolean searchHasBrush;

    private BlockPos lootSourcePosition;
    private BlockPos lootNavigationTarget;
    private boolean lootFromPot;
    private int lootCollectionTicks;
    private int lootAbsentTicks;
    private final ItemStack[] hotbarSnapshot = new ItemStack[9];
    private final Set<Integer> pickedLootHotbarSlots = new HashSet<>();
    private boolean hotbarCleanupNeeded;
    private boolean hotbarCleanupInventoryOpen;
    private int hotbarCleanupDelayTicks;
    private int screenCloseDelayTicks;

    private BlockPos aimTarget;
    private boolean aimInitialized;
    private int aimProfileTicks;
    private float aimYawVelocity;
    private float aimPitchVelocity;
    private float aimYawSpeed = 12.0F;
    private float aimPitchSpeed = 9.0F;
    private float targetAimYawSpeed = 12.0F;
    private float targetAimPitchSpeed = 9.0F;
    private double aimOffsetX;
    private double aimOffsetY;
    private double aimOffsetZ;
    private double targetAimOffsetX;
    private double targetAimOffsetY;
    private double targetAimOffsetZ;

    private int containerActionDelayTicks;
    private int containerOpenTicks;
    private boolean managedContainerOpen;
    private BlockPos homeChestPosition;
    private BlockPos supplyChestPosition;
    private BlockPos portalPosition;
    private BlockPos portalApproachPosition;
    private int depositNextSlot;
    private final Set<BlockPos> checkedHomeChests = new HashSet<>();
    private final Set<BlockPos> checkedSupplyChests = new HashSet<>();
    private final EnumSet<Supply> checkedSupplyKinds = EnumSet.noneOf(Supply.class);
    private int initialPortalSearchTicks;

    private Supply activeConsumable;
    private int consumableHotbarSlot = -1;
    private int consumableStartDelayTicks;
    private int consumableUseTicks;
    private int consumableRetryTicks;
    private int postConsumableDelayTicks;
    private BlockPos consumableBlockingContainer;

    private boolean arenaCleanupActive;
    private int arenaCleanupNextSlot;
    private long arenaCleanupStartNanos;
    private int arenaDiscardDelayTicks;
    private int arenaCleanupStartDelayTicks;
    private boolean discardingFilteredLoot;
    private int arenaMenuClickDelayTicks;
    private int combatClearTicks;
    private Vec3d homeTeleportStartPosition;
    private Vec3d arenaTeleportStartPosition;
    private Vec3d portalTravelStartPosition;
    private Vec3d anarchyTeleportStartPosition;
    private ClientWorld homeTeleportStartWorld;
    private ClientWorld arenaTeleportStartWorld;
    private ClientWorld portalTravelStartWorld;
    private ClientWorld anarchyTeleportStartWorld;
    private volatile boolean homeTeleportConfirmed;

    private int selectedAnarchyIndex;
    private int deathsOnAnarchy;
    private String currentAnarchyId;
    private String pendingAnarchyId;
    private String returnFarmAnarchyId;
    private boolean returnToFarmAnarchyAfterDeposit;
    private boolean skipDepositAfterFarmReturn;
    private boolean deathAnarchySwitchPending;
    private boolean deathRecoveryPending;
    private volatile boolean deathChatPending;
    private boolean resupplyingAfterDeath;
    private int hubWaitTicks;
    private int hubCommandCooldownTicks;
    private boolean recoveringFromHub;

    private BlockPos progressRouteGoal;
    private double bestRouteDistanceSq = Double.MAX_VALUE;
    private int routeStallTicks;
    private BlockPos routeFailurePosition;
    private int consecutiveRouteFailures;


    @Override
    protected void onEnable() {
        resetHubRecovery();
        selectedAnarchyIndex = 0;
        deathsOnAnarchy = 0;
        currentAnarchyId = null;
        deathChatPending = false;
        deathAnarchySwitchPending = false;
        resetHotbarCleanup();
        clearWorkTarget(false);
        resetLootCollection();
        resetFarmingState();
        initialPortalSearchTicks = 100;
        targetCooldownTicks.clear();
        actionCooldownTicks = 0;
        resetWorkTargetSearch();
        nav.stop();
        EndNavigator.applySettings(true);
        if (!EndNavigator.available()) say("&cBaritone не найден — ходить бот не сможет");
    }

    @Override
    protected void onDisable() {
        resetHubRecovery();
        deathAnarchySwitchPending = false;
        deathChatPending = false;
        stopConsumableUse();
        closeHotbarCleanupInventory();
        resetHotbarCleanup();
        closeContainer();
        releaseMovementKeys();
        resetNavigation();
        clearWorkTarget(false);
        resetLootCollection();
        targetCooldownTicks.clear();
        resetWorkTargetSearch();
        if (mc.options != null) mc.options.attackKey.setPressed(false);
        EndNavigator.applySettings(false);
    }


    @EventHandler
    public void onTick(EventTick event) {
        ClientPlayerEntity player = mc.player;
        ClientWorld world = mc.world;
        if (player == null || world == null || mc.interactionManager == null) return;

        if (deathChatPending) {
            deathChatPending = false;
            queueDeathRecovery();
            return;
        }
        synchronizeScoreboardAnarchy();

        boolean dead = mc.currentScreen instanceof DeathScreen || player.isDead() || player.getHealth() <= 0.0F || player.deathTime > 0;
        if (dead) {
            queueDeathRecovery();
            if (mc.currentScreen instanceof DeathScreen) player.requestRespawn();
            return;
        }

        if (!(player.currentScreenHandler instanceof GenericContainerScreenHandler)) {
            managedContainerOpen = false;
            containerOpenTicks = 0;
        }
        if (potAttackCooldown > 0) potAttackCooldown--;
        if (handleHubRecovery()) return;
        if (deathRecoveryPending) {
            processDeathRecovery();
            return;
        }
        if (handleVoidEmergency()) return;
        if (handleContainerTimeout()) {
            resetRouteProgress();
            return;
        }

        if (phase == Phase.FARMING && initialPortalSearchTicks > 0 && !isFarmingDimension()) {
            initialPortalSearchTicks--;
            if (needsSupplies()) {
                initialPortalSearchTicks = 0;
                resetNavigation();
                releaseMovementKeys();
                portalPosition = null;
                portalApproachPosition = null;
                prepareSupplyThenFarmTravel();
                setPhase(Phase.SUPPLY_SEARCH);
            } else if (initialPortalSearchTicks % 10 == 0 && findEndPortal() != null) {
                initialPortalSearchTicks = 0;
                resetNavigation();
                releaseMovementKeys();
                portalPosition = null;
                portalApproachPosition = null;
                setPhase(Phase.PORTAL_SEARCH);
            }
        } else {
            initialPortalSearchTicks = 0;
        }

        if (phase == Phase.FARMING && !isFarmingDimension()) {
            resetNavigation();
            patrolTarget = null;
            clearWorkTarget(false);
            resetLootCollection();
            stopMovement();
            resetRouteProgress();
            return;
        }

        if (actionCooldownTicks > 0) actionCooldownTicks--;
        if (navigationRetryTicks > 0) navigationRetryTicks--;
        if (brushActionDelayTicks > 0) brushActionDelayTicks--;
        if (containerActionDelayTicks > 0) containerActionDelayTicks--;
        if (recentPotBreakingTicks > 0) recentPotBreakingTicks--;
        if (arenaMenuClickDelayTicks > 0) arenaMenuClickDelayTicks--;
        tickTargetCooldowns();

        if (player.currentScreenHandler instanceof GenericContainerScreenHandler handler && isManagedContainerPhase()) {
            stopConsumableUse();
            if (!managedContainerOpen) {
                managedContainerOpen = true;
                phaseTicks = 0;
                containerActionDelayTicks = 0;
            }
            phaseTicks++;
            stopMovement();
            processOpenContainer(handler);
            return;
        }
        if (phase == Phase.ARENA && (arenaCleanupActive || hasArenaTeleportArrived())) {
            tickArenaTravel();
            return;
        }
        if (phase == Phase.FARMING && isFarmingDimension() && player.getInventory().getEmptySlot() < 0) {
            closeHotbarCleanupInventory();
            resetHotbarCleanup();
            resetLootCollection();
            say("&7Инвентарь полон — иду на склад");
            beginStorageReturn();
            return;
        }

        detectPickedHotbarLoot();
        if (phase != Phase.COMBAT_WAIT && phase != Phase.ARENA && tickHotbarCleanup()) {
            stopMovement();
            return;
        }
        maintainEmptyWorkingSlot();

        if (hasBlockingScreen()) {
            if (activeConsumable != null) stopConsumableUse();
            stopMovement();
            if (!managedContainerOpen && !isManagedContainerPhase()) {
                screenCloseDelayTicks = 3;
                return;
            }
        } else if (screenCloseDelayTicks > 0) {
            screenCloseDelayTicks--;
            stopMovement();
            return;
        }

        boolean allowPotions = phase == Phase.FARMING || phase == Phase.PORTAL_SEARCH;
        if (canUseConsumablesInPhase() && handleConsumables(allowPotions)) {
            stopMovement();
            return;
        }

        nav.tick();
        monitorNavigationProgress();
        if (phase != Phase.FARMING) {
            tickTravelPhase();
        } else {
            tickFarming(player);
        }
        mc.options.attackKey.setPressed(false);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isReceive() || !(event.getPacket() instanceof GameMessageS2CPacket message)) return;
        String text = message.content().getString();
        if (text == null || text.isBlank()) return;
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("вы погибли")) deathChatPending = true;
        if (isHomeTeleportMessage(lower)) homeTeleportConfirmed = true;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (activeConsumable != null || discardingFilteredLoot || recoveringFromHub || screenCloseDelayTicks > 0
                || managedContainerOpen || hotbarCleanupInventoryOpen || hasBlockingScreen()) {
            event.inputNone();
            if (mc.player != null) mc.player.setSprinting(false);
        }
    }


    private void tickFarming(ClientPlayerEntity player) {
        if (lootSourcePosition != null) {
            tickLootCollection();
            return;
        }
        if (targetPosition != null && targetBrushable && brushUseRequested && !isSuspiciousBlock(targetPosition)) {
            BlockPos done = targetPosition.toImmutable();
            stopBrushUse();
            beginLootCollection(done, false);
            return;
        }
        if (targetPosition != null && !targetBrushable && !isDecoratedPot(targetPosition)) {
            BlockPos done = targetPosition.toImmutable();
            startLootCollection(done, true, recentPotBreakingTicks > 0);
            return;
        }

        if (!isTargetBlockPresent()) {
            if (targetPosition != null) clearWorkTarget(true);
            if (actionCooldownTicks > 0) {
                tickPatrol();
                return;
            }
            SearchResult result = searchWorkTargets();
            actionCooldownTicks = 1;
            if (!result.complete() || result.pos() == null) {
                tickPatrol();
                return;
            }
            stopPatrol();
            resetWorkTargetSearch();
            targetPosition = result.pos();
            targetBrushable = result.brushable();
            boolean needsRoute = targetBrushable
                    ? !isStandingAboveTarget(targetPosition)
                    : !isWithinInteractionReach(targetPosition) || !hasPlayerLineOfSight(targetPosition);
            if (needsRoute) {
                submitWorkTargetRoute(true);
                return;
            }
        }

        if (targetBrushable && !isStandingAboveTarget(targetPosition) || !isWithinInteractionReach(targetPosition)) {
            if (brushUseRequested) stopBrushUse();
            potBreakingRequested = false;
            targetAimTicks = 0;
            submitWorkTargetRoute(false);
            return;
        }

        boolean navActive = nav.isActive();
        if (targetBrushable) {
            if (navigationRequested || navActive) resetNavigation();
        } else if (navigationRequested) {
            if (navActive) return;
            if (!hasLineOfSightFrom(player.getBlockPos(), targetPosition)) {
                targetCooldownTicks.put(targetPosition.toImmutable(), TARGET_COOLDOWN);
                resetNavigation();
                clearWorkTarget(false);
                actionCooldownTicks = 1;
                return;
            }
            resetNavigation();
        }

        if (!hasPlayerLineOfSight(targetPosition)) {
            potBreakingRequested = false;
            targetAimTicks = 0;
            if (brushUseRequested) stopBrushUse();
            if (!navigationRequested && !nav.isActive()) submitWorkTargetRoute(true);
            return;
        }

        boolean aimed = rotateTowardTarget(targetPosition);
        targetAimTicks++;
        if ((aimed || targetAimTicks >= 12) && targetAimTicks >= 2) {
            if (targetBrushable) {
                tickBrushing();
            } else if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getBlockPos().equals(targetPosition)) {
                potBreakingRequested = true;
                recentPotBreakingTicks = 10;
                if (potAttackCooldown <= 0) {
                    mc.interactionManager.attackBlock(targetPosition, hit.getSide());
                    player.swingHand(Hand.MAIN_HAND);
                    potAttackCooldown = 4;
                }
            } else {
                potBreakingRequested = false;
                targetAimTicks = 0;
            }
        }
    }

    private void tickBrushing() {
        if (!ensureBrushHeld()) return;
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getBlockPos().equals(targetPosition)) {
            brushUseRequested = true;
            mc.options.useKey.setPressed(true);
            boolean brushing = mc.player.isUsingItem() && mc.player.getActiveItem().isOf(Items.BRUSH);
            if (!brushing && brushActionDelayTicks <= 0) {
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                brushActionDelayTicks = 4;
            }
            if (!isSuspiciousBlock(targetPosition)) {
                BlockPos done = targetPosition.toImmutable();
                stopBrushUse();
                beginLootCollection(done, false);
            }
        } else {
            brushUseRequested = false;
        }
    }


    private void beginLootCollection(BlockPos source, boolean fromPot) {
        startLootCollection(source, fromPot, true);
    }

    private void startLootCollection(BlockPos source, boolean fromPot, boolean countPot) {
        resetNavigation();
        snapshotHotbar();
        lootSourcePosition = source.toImmutable();
        lootFromPot = fromPot;
        if (fromPot && countPot) {
            harvestedPotCount++;
            returnHomeAfterLoot = harvestedPotCount >= Math.max(1, Math.round(potsBeforeHome.getValue()));
        }
        lootNavigationTarget = null;
        lootCollectionTicks = 0;
        lootAbsentTicks = 0;
        clearWorkTarget(false);
    }

    private void tickLootCollection() {
        lootCollectionTicks++;
        if (isDecoratedPot(lootSourcePosition) || hasBrush() && isSuspiciousBlock(lootSourcePosition)) {
            BlockPos source = lootSourcePosition.toImmutable();
            boolean brushable = isSuspiciousBlock(source);
            resetNavigation();
            resetLootCollection();
            clearWorkTarget(false);
            targetPosition = source;
            targetBrushable = brushable;
            actionCooldownTicks = 0;
            return;
        }

        ItemEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (ItemEntity entity : nearbyDroppedItems()) {
            if (skipJunk.getValue() && isJunk(entity.getStack())) continue;
            double d = mc.player.squaredDistanceTo(entity);
            if (d < best) {
                best = d;
                nearest = entity;
            }
        }

        if (nearest != null) {
            lootAbsentTicks = 0;
            if (!isAtPickupPosition(nearest)) {
                navigateToDroppedItem(nearest.getBlockPos());
            } else if (navigationRequested || nav.isActive()) {
                resetNavigation();
            }
            return;
        }

        if (lootCollectionTicks >= 12) lootAbsentTicks++;
        if (navigationRequested || lootNavigationTarget != null || nav.isActive()) {
            resetNavigation();
            lootNavigationTarget = null;
        }
        if (lootAbsentTicks >= 8 || lootCollectionTicks >= 120) finishLootCollection();
    }

    private List<ItemEntity> nearbyDroppedItems() {
        if (lootSourcePosition == null) return List.of();
        Box box = new Box(lootSourcePosition).expand(12.0, 3.0, 12.0);
        return mc.world.getEntitiesByClass(ItemEntity.class, box, e -> e.isAlive() && !e.getStack().isEmpty());
    }

    private boolean isAtPickupPosition(ItemEntity entity) {
        double dx = entity.getX() - mc.player.getX();
        double dz = entity.getZ() - mc.player.getZ();
        return dx * dx + dz * dz <= 0.2 && Math.abs(entity.getY() - mc.player.getY()) <= 1.5;
    }

    private void navigateToDroppedItem(BlockPos pos) {
        boolean changed = !pos.equals(lootNavigationTarget);
        if (changed || !navigationRequested || !nav.isActive() && navigationRetryTicks <= 0) {
            lootNavigationTarget = pos.toImmutable();
            navigationRequested = nav.navigateTo(lootNavigationTarget, 0, changed);
            navigationRetryTicks = 3;
        }
    }

    private void finishLootCollection() {
        resetNavigation();
        resetLootCollection();
        if (returnHomeAfterLoot) {
            say("&7Набрал &f" + harvestedPotCount + " &7кувшинов — иду на склад");
            beginStorageReturn();
        } else {
            actionCooldownTicks = 0;
        }
    }

    private void resetLootCollection() {
        lootSourcePosition = null;
        lootNavigationTarget = null;
        lootCollectionTicks = 0;
        lootAbsentTicks = 0;
        lootFromPot = false;
        clearHotbarSnapshot();
    }

    private void snapshotHotbar() {
        for (int i = 0; i < 9; i++) hotbarSnapshot[i] = mc.player.getInventory().getStack(i).copy();
    }

    private void clearHotbarSnapshot() {
        for (int i = 0; i < 9; i++) hotbarSnapshot[i] = null;
    }

    private void detectPickedHotbarLoot() {
        if (lootSourcePosition == null) return;
        for (int i = 0; i < 9; i++) {
            ItemStack now = mc.player.getInventory().getStack(i);
            ItemStack before = hotbarSnapshot[i];
            if (now.isEmpty() || isRetainedSupplyItem(now) || isArmorSlotItem(now)) continue;
            boolean wasEmpty = before == null || before.isEmpty();
            boolean changed = !wasEmpty && !ItemStack.areItemsAndComponentsEqual(before, now);
            boolean grew = !wasEmpty && !changed && now.getCount() > before.getCount();
            if (wasEmpty || changed || grew) {
                pickedLootHotbarSlots.add(i);
                hotbarCleanupNeeded = true;
            }
        }
    }


    private void beginStorageReturn() {
        resetArenaCleanup();
        skipDepositAfterFarmReturn = false;
        prepareStorageAnarchyReturn();
        stopConsumableUse();
        resetNavigation();
        patrolTarget = null;
        clearWorkTarget(false);
        releaseMovementKeys();
        closeContainer();
        checkedHomeChests.clear();
        checkedSupplyChests.clear();
        checkedSupplyKinds.clear();
        homeChestPosition = null;
        supplyChestPosition = null;
        portalPosition = null;
        portalApproachPosition = null;
        arenaTeleportStartPosition = null;
        arenaTeleportStartWorld = null;
        arenaMenuClickDelayTicks = 0;
        homeTeleportStartPosition = null;
        homeTeleportStartWorld = null;
        homeTeleportConfirmed = false;
        combatClearTicks = 0;
        portalTravelStartPosition = null;
        portalTravelStartWorld = null;
        containerActionDelayTicks = 0;
        setPhase(Phase.COMBAT_WAIT);
    }

    private void prepareStorageAnarchyReturn() {
        String storage = storageAnarchyId();
        returnToFarmAnarchyAfterDeposit = storage != null && currentAnarchyId != null && !storage.equals(currentAnarchyId);
        returnFarmAnarchyId = returnToFarmAnarchyAfterDeposit ? currentAnarchyId : null;
    }

    private String storageAnarchyId() {
        String raw = storageAnarchy.getValue();
        if (raw == null) return null;
        String digits = raw.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : digits;
    }

    private boolean isFarmingDimension() {
        if (mc.world == null) return false;
        if (mc.world.getRegistryKey().equals(World.END)) return true;
        String path = mc.world.getRegistryKey().getValue().getPath().toLowerCase(Locale.ROOT);
        return path.equals("funend") || path.startsWith("funend_");
    }

    private boolean handleVoidEmergency() {
        if (phase == Phase.HOME_TRAVEL || phase == Phase.STORAGE_TRAVEL || phase == Phase.FARM_RETURN) return false;
        int y = MathHelper.floor(mc.player.getY());
        if (y < 2 || y > 6) return false;
        stopConsumableUse();
        resetNavigation();
        patrolTarget = null;
        clearWorkTarget(false);
        resetLootCollection();
        resetHotbarCleanup();
        releaseMovementKeys();
        closeHotbarCleanupInventory();
        closeContainer();
        homeChestPosition = null;
        supplyChestPosition = null;
        portalPosition = null;
        portalApproachPosition = null;
        arenaTeleportStartPosition = null;
        arenaTeleportStartWorld = null;
        arenaMenuClickDelayTicks = 0;
        combatClearTicks = 0;
        portalTravelStartPosition = null;
        portalTravelStartWorld = null;
        deathRecoveryPending = false;
        resupplyingAfterDeath = false;
        returnHomeAfterLoot = false;
        containerActionDelayTicks = 0;
        say("&cПадаю в пустоту — /home");
        sendHomeCommand();
        setPhase(Phase.HOME_TRAVEL);
        stopMovement();
        return true;
    }


    private boolean handleHubRecovery() {
        if (hubCommandCooldownTicks > 0) hubCommandCooldownTicks--;
        if (!isAtServerSelection()) {
            hubWaitTicks = 0;
            recoveringFromHub = false;
            return false;
        }
        recoveringFromHub = true;
        stopMovement();
        releaseMovementKeys();
        hubWaitTicks++;
        if (hubWaitTicks < 80 || hubCommandCooldownTicks > 0) return true;

        Phase was = phase;
        boolean keepTravel = (was == Phase.STORAGE_TRAVEL || was == Phase.FARM_RETURN) && pendingAnarchyId != null;
        String pending = pendingAnarchyId;
        String command = keepTravel ? "an" + pending : selectedAnarchyCommand();
        if (command == null) {
            say("&cУкажи номер в настройке AutoEnd «Анархия»");
            hubCommandCooldownTicks = 200;
            return true;
        }
        boolean switchPending = deathAnarchySwitchPending;
        boolean returnFlag = returnToFarmAnarchyAfterDeposit;
        String returnId = returnFarmAnarchyId;
        boolean resupply = resupplyingAfterDeath;
        resetForHubTravel();
        anarchyTeleportStartPosition = playerPosition();
        anarchyTeleportStartWorld = mc.world;
        pendingAnarchyId = command.substring(2);
        command(command);
        say("&7Возвращаюсь на &f/" + command);
        hubWaitTicks = 0;
        hubCommandCooldownTicks = 200;
        recoveringFromHub = true;
        deathAnarchySwitchPending = false;
        if (keepTravel) {
            returnToFarmAnarchyAfterDeposit = returnFlag;
            returnFarmAnarchyId = returnId;
            resupplyingAfterDeath = resupply;
            pendingAnarchyId = pending;
            setPhase(was);
        } else if (switchPending) {
            resupplyingAfterDeath = true;
            setPhase(Phase.STORAGE_TRAVEL);
        }
        return true;
    }

    private boolean isAtServerSelection() {
        BlockPos pos = mc.player.getBlockPos();
        if (pos.getX() < -6 || pos.getX() > 6 || pos.getZ() < -6 || pos.getZ() > 6 || pos.getY() < 69 || pos.getY() > 71) return false;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(Items.COMPASS) && stack.getName().getString().toLowerCase(Locale.ROOT).contains("выбор сервера")) return true;
        }
        return false;
    }

    private List<String> farmAnarchyIds() {
        List<String> ids = new ArrayList<>();
        String raw = farmAnarchies.getValue();
        if (raw == null) return ids;
        for (String token : raw.split("[^0-9]+")) {
            if (!token.isEmpty() && !ids.contains(token)) ids.add(token);
        }
        return ids;
    }

    private String selectedAnarchyCommand() {
        List<String> ids = farmAnarchyIds();
        if (ids.isEmpty()) {
            selectedAnarchyIndex = 0;
            return null;
        }
        selectedAnarchyIndex = Math.floorMod(selectedAnarchyIndex, ids.size());
        return "an" + ids.get(selectedAnarchyIndex);
    }

    private void synchronizeScoreboardAnarchy() {
        int scoreboard = ServerUtil.getAnarchy();
        if (scoreboard <= 0) return;
        String id = Integer.toString(scoreboard);
        List<String> ids = farmAnarchyIds();
        boolean travelling = deathAnarchySwitchPending || phase == Phase.STORAGE_TRAVEL || phase == Phase.FARM_RETURN;
        if (travelling) {
            String expected = pendingAnarchyId;
            if (expected == null && !ids.isEmpty()) expected = ids.get(Math.floorMod(selectedAnarchyIndex, ids.size()));
            if (expected != null && !expected.equals(id)) return;
        }
        int index = ids.indexOf(id);
        if (index >= 0) {
            if (selectedAnarchyIndex != index) deathsOnAnarchy = 0;
            selectedAnarchyIndex = index;
        }
        currentAnarchyId = id;
    }

    private void resetForHubTravel() {
        stopConsumableUse();
        resetNavigation();
        patrolTarget = null;
        clearWorkTarget(false);
        resetLootCollection();
        resetHotbarCleanup();
        releaseMovementKeys();
        closeHotbarCleanupInventory();
        closeContainer();
        resetFarmingState();
        initialPortalSearchTicks = 100;
    }

    private void resetHubRecovery() {
        hubWaitTicks = 0;
        hubCommandCooldownTicks = 0;
        recoveringFromHub = false;
    }

    private void queueDeathRecovery() {
        if (deathRecoveryPending) return;
        returnToFarmAnarchyAfterDeposit = false;
        returnFarmAnarchyId = null;
        pendingAnarchyId = null;
        recordDeathAndRotateAnarchy();
        deathRecoveryPending = true;
        resupplyingAfterDeath = false;
        returnHomeAfterLoot = false;
        resetNavigation();
        patrolTarget = null;
        clearWorkTarget(false);
        resetLootCollection();
        releaseMovementKeys();
        closeContainer();
    }

    private void recordDeathAndRotateAnarchy() {
        List<String> ids = farmAnarchyIds();
        if (ids.isEmpty()) {
            selectedAnarchyIndex = 0;
            deathsOnAnarchy = 0;
            return;
        }
        selectedAnarchyIndex = Math.floorMod(selectedAnarchyIndex, ids.size());
        deathsOnAnarchy++;
        int limit = Math.max(1, Math.round(deathsBeforeSwitch.getValue()));
        say("&cСмерть на /an" + ids.get(selectedAnarchyIndex) + " (" + deathsOnAnarchy + "/" + limit + ")");
        if (deathsOnAnarchy >= limit) {
            deathsOnAnarchy = 0;
            if (ids.size() >= 2) {
                String from = ids.get(selectedAnarchyIndex);
                selectedAnarchyIndex = (selectedAnarchyIndex + 1) % ids.size();
                deathAnarchySwitchPending = true;
                say("&7Лимит смертей: &f/an" + from + " → /an" + ids.get(selectedAnarchyIndex));
            }
        }
    }

    private void processDeathRecovery() {
        stopConsumableUse();
        resetNavigation();
        patrolTarget = null;
        clearWorkTarget(false);
        resetLootCollection();
        releaseMovementKeys();
        closeContainer();
        checkedHomeChests.clear();
        checkedSupplyChests.clear();
        checkedSupplyKinds.clear();
        homeChestPosition = null;
        supplyChestPosition = null;
        portalPosition = null;
        portalApproachPosition = null;
        arenaTeleportStartPosition = null;
        arenaTeleportStartWorld = null;
        arenaMenuClickDelayTicks = 0;
        combatClearTicks = 0;
        portalTravelStartPosition = null;
        portalTravelStartWorld = null;
        harvestedPotCount = 0;
        returnHomeAfterLoot = false;
        containerActionDelayTicks = 0;
        deathRecoveryPending = false;
        resupplyingAfterDeath = true;
        if (deathAnarchySwitchPending) {
            String command = selectedAnarchyCommand();
            deathAnarchySwitchPending = false;
            if (command != null) {
                anarchyTeleportStartPosition = playerPosition();
                anarchyTeleportStartWorld = mc.world;
                pendingAnarchyId = command.substring(2);
                command(command);
                setPhase(Phase.STORAGE_TRAVEL);
                return;
            }
        }
        sendHomeCommand();
        setPhase(Phase.HOME_TRAVEL);
    }


    private void tickTravelPhase() {
        phaseTicks++;
        switch (phase) {
            case COMBAT_WAIT -> tickCombatWait();
            case ARENA -> tickArenaTravel();
            case STORAGE_TRAVEL -> tickStorageAnarchyTravel();
            case FARM_RETURN -> tickFarmAnarchyReturn();
            case HOME_TRAVEL -> tickHomeTravel();
            case HOME_CHEST_SEARCH -> tickHomeChestSearch();
            case HOME_CHEST_APPROACH -> tickHomeChestApproach();
            case HOME_CHEST_OPEN -> tickHomeChestOpen();
            case DEPOSIT -> tickLootDeposit();
            case SUPPLY_SEARCH -> tickSupplyChestSearch();
            case SUPPLY_APPROACH -> tickSupplyChestApproach();
            case SUPPLY_OPEN -> tickSupplyChestOpen();
            case SUPPLY_TRANSFER -> tickSupplyTransfer();
            case PORTAL_SEARCH -> tickPortalSearch();
            case PORTAL_APPROACH -> tickPortalApproach();
            case PORTAL_ENTRY -> tickDirectPortalEntry();
            default -> {
            }
        }
    }

    private void processOpenContainer(GenericContainerScreenHandler handler) {
        switch (phase) {
            case ARENA -> tickArenaTravel();
            case HOME_CHEST_OPEN, DEPOSIT -> {
                if (phase == Phase.HOME_CHEST_OPEN) depositNextSlot = handler.getInventory().size();
                phase = Phase.DEPOSIT;
                tickLootDeposit();
            }
            case SUPPLY_OPEN, SUPPLY_TRANSFER -> {
                phase = Phase.SUPPLY_TRANSFER;
                tickSupplyTransfer();
            }
            default -> {
            }
        }
    }

    private void tickCombatWait() {
        if (ServerUtil.isInPvp()) {
            combatClearTicks = 0;
            tickPatrol();
            return;
        }
        combatClearTicks++;
        if (combatClearTicks < 3) {
            tickPatrol();
            return;
        }
        stopPatrol();
        arenaTeleportStartPosition = playerPosition();
        arenaTeleportStartWorld = mc.world;
        command("darena");
        setPhase(Phase.ARENA);
    }

    private boolean isManagedContainerPhase() {
        return mc.player != null && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler
                && (phase == Phase.ARENA || phase == Phase.HOME_CHEST_OPEN || phase == Phase.DEPOSIT
                || phase == Phase.SUPPLY_OPEN || phase == Phase.SUPPLY_TRANSFER);
    }

    private boolean handleContainerTimeout() {
        boolean open = mc.player.currentScreenHandler instanceof GenericContainerScreenHandler;
        if (!open || !(managedContainerOpen || isManagedContainerPhase())) {
            containerOpenTicks = 0;
            return false;
        }
        if (++containerOpenTicks < 200) return false;
        stopMovement();
        closeContainer();
        containerOpenTicks = 0;
        containerActionDelayTicks = 0;
        screenCloseDelayTicks = 3;
        switch (phase) {
            case ARENA -> {
                arenaMenuClickDelayTicks = 0;
                phaseTicks = 59;
            }
            case HOME_CHEST_OPEN, DEPOSIT -> {
                homeChestPosition = null;
                setPhase(Phase.HOME_CHEST_SEARCH);
                actionCooldownTicks = 20;
                depositNextSlot = 0;
            }
            case SUPPLY_OPEN, SUPPLY_TRANSFER -> {
                if (supplyChestPosition != null) checkedSupplyChests.add(supplyChestPosition.toImmutable());
                supplyChestPosition = null;
                checkedSupplyKinds.clear();
                setPhase(Phase.SUPPLY_SEARCH);
                actionCooldownTicks = 20;
            }
            default -> {
            }
        }
        return true;
    }

    private void tickArenaTravel() {
        resetNavigation();
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (arenaMenuClickDelayTicks <= 0 && selectArenaMenuEntry(handler)) arenaMenuClickDelayTicks = 20;
            return;
        }
        if (hasArenaTeleportArrived()) {
            if (!isFarmingDimension()) {
                if (!arenaCleanupActive) {
                    arenaCleanupActive = true;
                    arenaCleanupNextSlot = 0;
                    arenaCleanupStartNanos = System.nanoTime();
                }
                if (tickArenaCleanup()) return;
                if (hotbarCleanupInventoryOpen) {
                    closeHotbarCleanupInventory();
                    return;
                }
            }
            resetArenaCleanup();
            if (!switchToStorageAnarchy()) {
                sendHomeCommand();
                setPhase(Phase.HOME_TRAVEL);
            }
        } else if (phaseTicks > 0 && phaseTicks % 60 == 0) {
            arenaTeleportStartPosition = playerPosition();
            arenaTeleportStartWorld = mc.world;
            arenaMenuClickDelayTicks = 0;
            command("darena");
        }
    }

    private boolean hasArenaTeleportArrived() {
        return arenaTeleportStartWorld != null
                && (mc.world != arenaTeleportStartWorld
                || arenaTeleportStartPosition != null && playerPosition().squaredDistanceTo(arenaTeleportStartPosition) > 64.0);
    }

    private void resetArenaCleanup() {
        arenaCleanupActive = false;
        arenaCleanupNextSlot = 0;
        arenaCleanupStartNanos = 0L;
        discardingFilteredLoot = false;
        arenaDiscardDelayTicks = 0;
        arenaCleanupStartDelayTicks = 0;
    }

    private boolean switchToStorageAnarchy() {
        if (!returnToFarmAnarchyAfterDeposit) return false;
        String storage = storageAnarchyId();
        if (storage == null || storage.equals(currentAnarchyId)) {
            returnToFarmAnarchyAfterDeposit = false;
            returnFarmAnarchyId = null;
            return false;
        }
        resetNavigation();
        releaseMovementKeys();
        anarchyTeleportStartPosition = playerPosition();
        anarchyTeleportStartWorld = mc.world;
        pendingAnarchyId = storage;
        command("an" + storage);
        setPhase(Phase.STORAGE_TRAVEL);
        say("&7Иду на склад &f/an" + storage);
        return true;
    }

    private void tickStorageAnarchyTravel() {
        resetNavigation();
        boolean onPending = pendingAnarchyId != null && pendingAnarchyId.equals(currentAnarchyId);
        boolean moved = anarchyTeleportStartWorld != null && mc.world != anarchyTeleportStartWorld;
        if (!moved && anarchyTeleportStartPosition != null) moved = playerPosition().squaredDistanceTo(anarchyTeleportStartPosition) > 64.0;
        boolean strict = returnToFarmAnarchyAfterDeposit && pendingAnarchyId != null && pendingAnarchyId.equals(storageAnarchyId());
        boolean arrived = strict ? onPending : moved || onPending;
        if (arrived && phaseTicks >= 20 || !strict && phaseTicks >= 100) {
            anarchyTeleportStartPosition = null;
            anarchyTeleportStartWorld = null;
            pendingAnarchyId = null;
            sendHomeCommand();
            setPhase(Phase.HOME_TRAVEL);
        } else if (strict && phaseTicks > 0 && phaseTicks % 100 == 0) {
            anarchyTeleportStartPosition = playerPosition();
            anarchyTeleportStartWorld = mc.world;
            command("an" + pendingAnarchyId);
        }
    }

    private void tickFarmAnarchyReturn() {
        resetNavigation();
        boolean onPending = pendingAnarchyId != null && pendingAnarchyId.equals(currentAnarchyId);
        if (onPending && phaseTicks >= 20) {
            returnToFarmAnarchyAfterDeposit = false;
            returnFarmAnarchyId = null;
            pendingAnarchyId = null;
            anarchyTeleportStartPosition = null;
            anarchyTeleportStartWorld = null;
            checkedHomeChests.clear();
            checkedSupplyChests.clear();
            homeChestPosition = null;
            supplyChestPosition = null;
            portalPosition = null;
            portalApproachPosition = null;
            skipDepositAfterFarmReturn = true;
            sendHomeCommand();
            setPhase(Phase.HOME_TRAVEL);
        } else if (phaseTicks > 0 && phaseTicks % 100 == 0 && returnFarmAnarchyId != null) {
            anarchyTeleportStartPosition = playerPosition();
            anarchyTeleportStartWorld = mc.world;
            pendingAnarchyId = returnFarmAnarchyId;
            command("an" + returnFarmAnarchyId);
        }
    }

    private boolean selectArenaMenuEntry(GenericContainerScreenHandler handler) {
        int size = handler.getRows() * 9;
        for (int i = 0; i < size; i++) {
            Slot slot = handler.getSlot(i);
            if (!slot.getStack().isEmpty() && slot.getStack().isOf(Items.PUFFERFISH)) {
                mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.PICKUP, mc.player);
                return true;
            }
        }
        return false;
    }

    private void tickHomeTravel() {
        resetNavigation();
        boolean confirmed = homeTeleportConfirmed;
        boolean arrived = confirmed || homeTeleportStartWorld != null && mc.world != homeTeleportStartWorld;
        if (!arrived && homeTeleportStartPosition != null) arrived = playerPosition().squaredDistanceTo(homeTeleportStartPosition) > 64.0;
        if (arrived) {
            Phase next = skipDepositAfterFarmReturn
                    ? Phase.PORTAL_SEARCH
                    : resupplyingAfterDeath ? (needsSupplies() ? Phase.SUPPLY_SEARCH : Phase.PORTAL_SEARCH) : Phase.HOME_CHEST_SEARCH;
            skipDepositAfterFarmReturn = false;
            homeTeleportConfirmed = false;
            setPhase(next);
        } else if (phaseTicks > 0 && phaseTicks % 120 == 0) {
            sendHomeCommand();
        }
    }

    private void sendHomeCommand() {
        homeTeleportConfirmed = false;
        homeTeleportStartPosition = playerPosition();
        homeTeleportStartWorld = mc.world;
        command("home");
    }

    private boolean isHomeTeleportMessage(String message) {
        return message.contains("home") && (message.contains("телепортирование к home") || message.contains("телепортирован к home")
                || message.contains("teleporting to home") || message.contains("teleported to home"));
    }


    private void tickHomeChestSearch() {
        if (ensureStorageAnarchy() || actionCooldownTicks > 0) return;
        actionCooldownTicks = 10;
        homeChestPosition = findHomeChest();
        if (homeChestPosition != null) {
            setPhase(Phase.HOME_CHEST_APPROACH);
            navigationRequested = false;
            navigationRetryTicks = 0;
        } else if (phaseTicks > 120) {
            say("&cРядом с /home нет сундука для лута (радиус 2 блока)");
            checkedHomeChests.clear();
            phaseTicks = 0;
        }
    }

    private void tickHomeChestApproach() {
        if (!isStorageContainer(homeChestPosition)) {
            resetNavigation();
            homeChestPosition = null;
            setPhase(Phase.HOME_CHEST_SEARCH);
        } else if (crosshairInteractionHit(homeChestPosition) == null && findInteractionHit(homeChestPosition) == null) {
            if (!navigationRequested || !nav.isActive() && navigationRetryTicks <= 0) {
                navigationRequested = nav.navigateTo(homeChestPosition, 1, false);
                navigationRetryTicks = 8;
            }
        } else {
            resetNavigation();
            setPhase(Phase.HOME_CHEST_OPEN);
            resetTargetRotation();
        }
    }

    private void tickHomeChestOpen() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            managedContainerOpen = true;
            depositNextSlot = handler.getInventory().size();
            setPhase(Phase.DEPOSIT);
            containerActionDelayTicks = 3;
            return;
        }
        if (!isStorageContainer(homeChestPosition)) {
            homeChestPosition = null;
            setPhase(Phase.HOME_CHEST_SEARCH);
            return;
        }
        if (containerActionDelayTicks > 0) return;
        boolean aimed = rotateTowardTarget(homeChestPosition);
        BlockHitResult hit = crosshairInteractionHit(homeChestPosition);
        if (hit == null && !aimed) {
            if (phaseTicks > 100) skipHomeChest();
            return;
        }
        if (hit == null) hit = findInteractionHit(homeChestPosition);
        if (hit == null) {
            setPhase(Phase.HOME_CHEST_APPROACH);
            navigationRequested = false;
            navigationRetryTicks = 0;
            resetTargetRotation();
            return;
        }
        stopMovement();
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
        containerActionDelayTicks = 12;
        if (phaseTicks > 100) skipHomeChest();
    }

    private void skipHomeChest() {
        if (homeChestPosition != null) checkedHomeChests.add(homeChestPosition.toImmutable());
        homeChestPosition = null;
        setPhase(Phase.HOME_CHEST_SEARCH);
        resetTargetRotation();
    }

    private void tickLootDeposit() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) {
            managedContainerOpen = false;
            homeChestPosition = null;
            setPhase(Phase.HOME_CHEST_SEARCH);
            return;
        }
        if (containerActionDelayTicks > 0) return;
        int containerSize = handler.getInventory().size();
        int slot = findDepositSlot(handler, Math.max(depositNextSlot, containerSize));
        if (slot >= 0) {
            mc.interactionManager.clickSlot(handler.syncId, handler.slots.get(slot).id, 0, SlotActionType.QUICK_MOVE, mc.player);
            depositNextSlot = slot + 1;
            containerActionDelayTicks = 3;
            return;
        }
        boolean leftovers = findDepositSlot(handler, containerSize) >= 0;
        closeContainer();
        if (leftovers) {
            if (homeChestPosition != null) checkedHomeChests.add(homeChestPosition.toImmutable());
            homeChestPosition = null;
            setPhase(Phase.HOME_CHEST_SEARCH);
        } else {
            homeChestPosition = null;
            say("&aЛут сдан");
            if (needsSupplies()) setPhase(Phase.SUPPLY_SEARCH);
            else finishStorageWork();
            resetTargetRotation();
        }
    }

    private int findDepositSlot(GenericContainerScreenHandler handler, int start) {
        for (int i = Math.max(0, start); i < handler.slots.size(); i++) {
            ItemStack stack = handler.slots.get(i).getStack();
            if (!stack.isEmpty() && !isRetainedSupplyItem(stack) && !(skipJunk.getValue() && isJunk(stack))) return i;
        }
        return -1;
    }

    private boolean isJunk(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.isOf(Items.EXPERIENCE_BOTTLE)) return false;
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        if (stack.isOf(Items.BRUSH) || name.contains("модификатор")) return false;
        if (stack.isOf(Items.ARROW) || stack.isOf(Items.SPECTRAL_ARROW) || stack.isOf(Items.TIPPED_ARROW)
                || stack.getItem() instanceof ShovelItem || stack.getItem() instanceof HoeItem
                || stack.getItem() instanceof BowItem || stack.getItem() instanceof AxeItem) {
            return true;
        }
        if (stack.getItem() instanceof SpawnEggItem && !stack.isOf(Items.VILLAGER_SPAWN_EGG)
                && !stack.isOf(Items.ZOMBIE_VILLAGER_SPAWN_EGG) && !stack.isOf(Items.CREEPER_SPAWN_EGG)) {
            return true;
        }
        String path = Registries.ITEM.getId(stack.getItem()).getPath();
        boolean keep = path.endsWith("_armor_trim_smithing_template") || path.endsWith("_horse_armor")
                || path.equals("book") || path.endsWith("_book")
                || name.contains("сингуляр") && name.contains("скин") || name.contains("хлопушк");
        if (keep) return false;
        return stack.isOf(Items.STONE) || stack.isOf(Items.FEATHER) || stack.isOf(Items.WHITE_BANNER) || stack.isOf(Items.LEATHER)
                || stack.isOf(Items.BONE) || stack.isOf(Items.STRING) || stack.isOf(Items.FERMENTED_SPIDER_EYE) || stack.isOf(Items.BOOKSHELF)
                || stack.isOf(Items.CHORUS_FRUIT) || stack.isOf(Items.LEAD) || stack.isOf(Items.CONDUIT) || stack.isOf(Items.NAME_TAG)
                || stack.isOf(Items.NAUTILUS_SHELL) || stack.isOf(Items.GLASS_BOTTLE) || stack.isOf(Items.SLIME_BALL) || stack.isOf(Items.IRON_INGOT)
                || stack.isOf(Items.EMERALD) || stack.isOf(Items.BLAZE_ROD) || stack.isOf(Items.GHAST_TEAR) || stack.isOf(Items.END_CRYSTAL)
                || stack.isOf(Items.ENCHANTING_TABLE) || stack.isOf(Items.WITHER_ROSE) || stack.isOf(Items.HONEY_BOTTLE) || stack.isOf(Items.PUFFERFISH);
    }

    private boolean tickArenaCleanup() {
        if (!arenaCleanupActive || phase != Phase.ARENA || !hasArenaTeleportArrived() || isFarmingDimension()) return false;
        if (!skipJunk.getValue() || System.nanoTime() - arenaCleanupStartNanos >= 15_000_000_000L) {
            discardingFilteredLoot = false;
            return false;
        }
        if (managedContainerOpen || activeConsumable != null || hasBlockingScreen() && !hotbarCleanupInventoryOpen
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            discardingFilteredLoot = false;
            arenaCleanupStartDelayTicks = 0;
            return true;
        }
        int slot = -1;
        for (int i = arenaCleanupNextSlot; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!isRetainedSupplyItem(stack) && isJunk(stack)) {
                slot = i;
                break;
            }
            arenaCleanupNextSlot = i + 1;
        }
        if (slot < 0 && arenaDiscardDelayTicks <= 0) {
            discardingFilteredLoot = false;
            arenaCleanupStartDelayTicks = 0;
            return false;
        }
        discardingFilteredLoot = true;
        stopMovement();
        if (!hotbarCleanupInventoryOpen && mc.currentScreen == null) {
            mc.setScreen(new InventoryScreen(mc.player));
            hotbarCleanupInventoryOpen = true;
            return true;
        }
        if (arenaDiscardDelayTicks > 0) {
            arenaDiscardDelayTicks--;
            return true;
        }
        if (arenaCleanupStartDelayTicks < 3) {
            arenaCleanupStartDelayTicks++;
            return true;
        }
        if (slot < 0) return true;
        arenaCleanupNextSlot = slot + 1;
        int handlerSlot = slot < 9 ? 36 + slot : slot;
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, handlerSlot, 1, SlotActionType.THROW, mc.player);
        if (slot < 9) pickedLootHotbarSlots.remove(slot);
        arenaDiscardDelayTicks = 3;
        return true;
    }

    private void closeContainer() {
        if (mc.player != null && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        managedContainerOpen = false;
        containerOpenTicks = 0;
    }

    private BlockPos findHomeChest() {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterateOutwards(origin, 2, 4, 2)) {
            int dx = pos.getX() - origin.getX();
            int dz = pos.getZ() - origin.getZ();
            if (dx * dx + dz * dz > 4 || !isStorageContainer(pos) || checkedHomeChests.contains(pos)) continue;
            BlockPos candidate = pos.toImmutable();
            double d = mc.player.getEyePos().squaredDistanceTo(candidate.toCenterPos());
            if (!hasSupplySign(candidate) && d < bestDist) {
                best = candidate;
                bestDist = d;
            }
        }
        return best;
    }

    private List<BlockPos> loadedChunkContainers(int chunkX, int chunkZ, int radius) {
        List<BlockPos> result = new ArrayList<>();
        for (int x = chunkX - radius; x <= chunkX + radius; x++) {
            for (int z = chunkZ - radius; z <= chunkZ + radius; z++) {
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(x, z);
                if (chunk == null) continue;
                for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                    if (isStorageContainer(pos)) result.add(pos.toImmutable());
                }
            }
        }
        return result;
    }

    private boolean isStorageContainer(BlockPos pos) {
        if (pos == null || mc.world == null) return false;
        BlockState state = mc.world.getBlockState(pos);
        return state.isOf(Blocks.CHEST) || state.isOf(Blocks.TRAPPED_CHEST);
    }

    private void finishStorageWork() {
        if (returnToFarmAnarchy()) return;
        setPhase(Phase.PORTAL_SEARCH);
        navigationRequested = false;
        navigationRetryTicks = 0;
        boolean wantsPotion = autoSupply.getValue()
                && (takeInvisibility.getValue() && needsPotionEffect(StatusEffects.INVISIBILITY) && findConsumableSlot(Supply.INVISIBILITY) >= 0
                || takeSpeed.getValue() && needsPotionEffect(StatusEffects.SPEED) && findConsumableSlot(Supply.SPEED) >= 0);
        if (!wantsPotion) tickPortalSearch();
    }

    private void prepareSupplyThenFarmTravel() {
        List<String> ids = farmAnarchyIds();
        if (ids.isEmpty()) {
            returnToFarmAnarchyAfterDeposit = false;
            returnFarmAnarchyId = null;
            return;
        }
        selectedAnarchyIndex = Math.floorMod(selectedAnarchyIndex, ids.size());
        String farm = ids.get(selectedAnarchyIndex);
        if (farm.equals(currentAnarchyId)) {
            returnToFarmAnarchyAfterDeposit = false;
            returnFarmAnarchyId = null;
            return;
        }
        returnToFarmAnarchyAfterDeposit = true;
        returnFarmAnarchyId = farm;
    }

    private boolean returnToFarmAnarchy() {
        if (!returnToFarmAnarchyAfterDeposit || returnFarmAnarchyId == null) return false;
        String id = returnFarmAnarchyId;
        stopConsumableUse();
        resetNavigation();
        releaseMovementKeys();
        closeContainer();
        anarchyTeleportStartPosition = playerPosition();
        anarchyTeleportStartWorld = mc.world;
        pendingAnarchyId = id;
        command("an" + id);
        setPhase(Phase.FARM_RETURN);
        say("&7Склад готов, возвращаюсь на &f/an" + id);
        return true;
    }

    private boolean ensureStorageAnarchy() {
        String storage = storageAnarchyId();
        if (storage == null) return false;
        if (currentAnarchyId == null) {
            resetNavigation();
            stopMovement();
            return true;
        }
        if (storage.equals(currentAnarchyId)) return false;
        if (!returnToFarmAnarchyAfterDeposit) {
            returnToFarmAnarchyAfterDeposit = true;
            returnFarmAnarchyId = currentAnarchyId;
        }
        return switchToStorageAnarchy();
    }


    private void tickSupplyChestSearch() {
        if (ensureStorageAnarchy()) return;
        if (!needsSupplies()) {
            finishStorageWork();
            return;
        }
        if (actionCooldownTicks > 0) return;
        actionCooldownTicks = 10;
        supplyChestPosition = findSupplyChest();
        if (supplyChestPosition != null) {
            checkedSupplyKinds.clear();
            setPhase(Phase.SUPPLY_APPROACH);
            navigationRequested = false;
            navigationRetryTicks = 0;
        } else if (!checkedSupplyChests.isEmpty() || phaseTicks > 20) {
            say("&cНе найден сундук с табличкой «" + supplySign.getValue() + "»");
            finishStorageWork();
        }
    }

    private void tickSupplyChestApproach() {
        if (!isStorageContainer(supplyChestPosition) || !hasSupplySign(supplyChestPosition)) {
            resetNavigation();
            supplyChestPosition = null;
            setPhase(Phase.SUPPLY_SEARCH);
        } else if (findInteractionHit(supplyChestPosition) != null) {
            resetNavigation();
            setPhase(Phase.SUPPLY_OPEN);
            resetTargetRotation();
        } else if (!navigationRequested || !nav.isActive() && navigationRetryTicks <= 0) {
            navigationRequested = nav.navigateTo(supplyChestPosition, 1, false);
            navigationRetryTicks = 8;
        }
    }

    private void tickSupplyChestOpen() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
            managedContainerOpen = true;
            setPhase(Phase.SUPPLY_TRANSFER);
            containerActionDelayTicks = 3;
            return;
        }
        if (!isStorageContainer(supplyChestPosition) || !hasSupplySign(supplyChestPosition)) {
            supplyChestPosition = null;
            setPhase(Phase.SUPPLY_SEARCH);
            return;
        }
        if (containerActionDelayTicks > 0) return;
        boolean aimed = rotateTowardTarget(supplyChestPosition);
        BlockHitResult hit = crosshairInteractionHit(supplyChestPosition);
        if (hit == null && !aimed) {
            if (phaseTicks > 100) skipSupplyChest();
            return;
        }
        if (hit == null) hit = findInteractionHit(supplyChestPosition);
        if (hit == null) {
            if (phaseTicks > 100) skipSupplyChest();
            return;
        }
        stopMovement();
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
        containerActionDelayTicks = 12;
        if (phaseTicks > 100) skipSupplyChest();
    }

    private void skipSupplyChest() {
        if (supplyChestPosition != null) checkedSupplyChests.add(supplyChestPosition.toImmutable());
        closeContainer();
        resetNavigation();
        supplyChestPosition = null;
        checkedSupplyKinds.clear();
        setPhase(Phase.SUPPLY_SEARCH);
        resetTargetRotation();
    }

    private void tickSupplyTransfer() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) {
            managedContainerOpen = false;
            supplyChestPosition = null;
            checkedSupplyKinds.clear();
            setPhase(Phase.SUPPLY_SEARCH);
            return;
        }
        if (containerActionDelayTicks > 0) return;
        if (!handler.getCursorStack().isEmpty()) {
            int size = handler.getRows() * 9;
            for (int i = 0; i < size; i++) {
                if (handler.getSlot(i).getStack().isEmpty()) {
                    mc.interactionManager.clickSlot(handler.syncId, handler.getSlot(i).id, 0, SlotActionType.PICKUP, mc.player);
                    break;
                }
            }
            containerActionDelayTicks = 3;
            return;
        }
        Supply kind = nextMissingSupply();
        if (kind == null) {
            boolean stillNeed = needsSupplies();
            closeContainer();
            if (stillNeed) {
                if (supplyChestPosition != null) checkedSupplyChests.add(supplyChestPosition.toImmutable());
                supplyChestPosition = null;
                checkedSupplyKinds.clear();
                setPhase(Phase.SUPPLY_SEARCH);
            } else {
                supplyChestPosition = null;
                say("&aСнабжение взято");
                finishStorageWork();
            }
            return;
        }
        int containerSize = handler.getRows() * 9;
        int hotbarStart = handler.slots.size() - 9;
        int source = -1;
        for (int i = containerSize; i < hotbarStart; i++) {
            if (matchesSupply(handler.getSlot(i).getStack(), kind)) {
                source = i;
                break;
            }
        }
        if (source < 0) {
            for (int i = 0; i < containerSize; i++) {
                if (matchesSupply(handler.getSlot(i).getStack(), kind)) {
                    source = i;
                    break;
                }
            }
        }
        if (source < 0) {
            checkedSupplyKinds.add(kind);
            containerActionDelayTicks = 1;
            return;
        }
        int hotbar = findEmptyWorkingHotbarSlot();
        if (hotbar < 0) {
            say("&cНет свободного слота в хотбаре для снабжения");
            skipSupplyChest();
            return;
        }
        int sourceId = handler.getSlot(source).id;
        ItemStack srcStack = handler.getSlot(source).getStack();
        int need = targetSupplyCount(kind) - hotbarSupplyCount(kind);
        if (need >= srcStack.getCount() || srcStack.getMaxCount() <= 1) {
            mc.interactionManager.clickSlot(handler.syncId, sourceId, hotbar, SlotActionType.SWAP, mc.player);
        } else {
            takePartial(handler, sourceId, hotbar, need);
        }
        containerActionDelayTicks = 3;
    }

    private void takePartial(GenericContainerScreenHandler handler, int sourceId, int hotbarIndex, int count) {
        int syncId = handler.syncId;
        int targetId = handler.slots.size() - 9 + hotbarIndex;
        mc.interactionManager.clickSlot(syncId, sourceId, 0, SlotActionType.PICKUP, mc.player);
        for (int i = 0; i < count; i++) {
            mc.interactionManager.clickSlot(syncId, targetId, 1, SlotActionType.PICKUP, mc.player);
        }
        if (!handler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, sourceId, 0, SlotActionType.PICKUP, mc.player);
        }
    }

    private BlockPos findSupplyChest() {
        BlockPos origin = mc.player.getBlockPos();
        int radius = Math.min(3, mc.options.getViewDistance().getValue());
        return loadedChunkContainers(origin.getX() >> 4, origin.getZ() >> 4, radius).stream()
                .filter(pos -> !checkedSupplyChests.contains(pos))
                .filter(this::hasSupplySign)
                .filter(pos -> origin.getSquaredDistance(pos) <= 1600.0)
                .min(Comparator.comparingDouble(origin::getSquaredDistance))
                .orElse(null);
    }

    private boolean hasSupplySign(BlockPos pos) {
        if (!isStorageContainer(pos)) return false;
        for (BlockPos signPos : BlockPos.iterate(pos.add(-1, -1, -1), pos.add(1, 2, 1))) {
            if (mc.world.getBlockEntity(signPos) instanceof SignBlockEntity sign && matchesSupplySign(sign)
                    && isSameContainer(pos, signContainerPosition(signPos.toImmutable()))) {
                return true;
            }
        }
        return false;
    }

    private BlockPos signContainerPosition(BlockPos signPos) {
        BlockState state = mc.world.getBlockState(signPos);
        if (state.getBlock() instanceof WallSignBlock) {
            BlockPos behind = signPos.offset(state.get(WallSignBlock.FACING).getOpposite());
            if (isStorageContainer(behind)) return behind.toImmutable();
        } else if (state.getBlock() instanceof WallHangingSignBlock) {
            BlockPos behind = signPos.offset(state.get(WallHangingSignBlock.FACING).getOpposite());
            if (isStorageContainer(behind)) return behind.toImmutable();
        }
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterateOutwards(signPos, 2, 2, 2)) {
            if (isStorageContainer(pos)) {
                double d = signPos.getSquaredDistance(pos);
                if (d < bestDist) {
                    best = pos.toImmutable();
                    bestDist = d;
                }
            }
        }
        return best;
    }

    private boolean isSameContainer(BlockPos left, BlockPos right) {
        if (right == null) return false;
        if (left.equals(right)) return true;
        BlockState state = mc.world.getBlockState(right);
        return state.getBlock() instanceof ChestBlock && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE
                && right.offset(ChestBlock.getFacing(state)).equals(left);
    }

    private boolean matchesSupplySign(SignBlockEntity sign) {
        String text = normalizeText(signSideText(sign.getBackText()) + " " + signSideText(sign.getFrontText()));
        for (String keyword : supplySignKeywords()) {
            if (!keyword.isBlank() && text.contains(keyword)) return true;
        }
        return false;
    }

    private static String signSideText(SignText side) {
        StringBuilder out = new StringBuilder();
        for (int line = 0; line < 4; line++) out.append(' ').append(side.getMessage(line, false).getString());
        return out.toString();
    }

    private List<String> supplySignKeywords() {
        List<String> keywords = new ArrayList<>();
        String raw = supplySign.getValue();
        if (raw != null) {
            for (String token : raw.split("[,;\\s]+")) {
                String k = normalizeText(token);
                if (!k.isBlank()) keywords.add(k);
            }
        }
        for (String builtin : new String[]{"снабжение", "ресы", "ресурсы"}) {
            if (!keywords.contains(builtin)) keywords.add(builtin);
        }
        return keywords;
    }

    private static String normalizeText(String text) {
        return text == null ? "" : text.replaceAll("§.", "").toLowerCase(Locale.ROOT).trim();
    }


    private boolean needsSupplies() {
        if (!autoSupply.getValue() || mc.player == null) return false;
        for (Supply kind : Supply.values()) {
            if (isSupplyEnabled(kind) && hotbarSupplyCount(kind) < targetSupplyCount(kind)) return true;
        }
        return false;
    }

    private Supply nextMissingSupply() {
        for (Supply kind : Supply.values()) {
            if (isSupplyEnabled(kind) && !checkedSupplyKinds.contains(kind) && hotbarSupplyCount(kind) < targetSupplyCount(kind)) return kind;
        }
        return null;
    }

    private boolean isSupplyEnabled(Supply kind) {
        return switch (kind) {
            case FOOD -> takeFood.getValue();
            case INVISIBILITY -> takeInvisibility.getValue();
            case SPEED -> takeSpeed.getValue();
        };
    }

    private int targetSupplyCount(Supply kind) {
        float value = switch (kind) {
            case FOOD -> foodCount.getValue();
            case INVISIBILITY -> invisibilityCount.getValue();
            case SPEED -> speedCount.getValue();
        };
        return Math.max(1, Math.round(value));
    }

    private int hotbarSupplyCount(Supply kind) {
        int count = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (matchesSupply(stack, kind)) count += stack.getCount();
        }
        return count;
    }

    private boolean isRetainedSupplyItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isOf(Items.BRUSH)) return true;
        for (Supply kind : Supply.values()) {
            if (isSupplyEnabled(kind) && matchesSupply(stack, kind)) return true;
        }
        return false;
    }

    private boolean matchesSupply(ItemStack stack, Supply kind) {
        if (stack == null || stack.isEmpty()) return false;
        return switch (kind) {
            case FOOD -> isOrdinaryFood(stack);
            case INVISIBILITY -> matchesPotionEffect(stack, StatusEffects.INVISIBILITY, "невид", "инвиз", "invis");
            case SPEED -> matchesPotionEffect(stack, StatusEffects.SPEED, "скорост", "speed");
        };
    }

    private boolean isOrdinaryFood(ItemStack stack) {
        FoodComponent food = stack.get(DataComponentTypes.FOOD);
        if (food == null || food.canAlwaysEat() || stack.isOf(Items.ROTTEN_FLESH) || stack.isOf(Items.PUFFERFISH)) return false;
        String name = normalizeText(stack.getName().getString());
        return !name.contains("пласт") && !name.contains("модификатор") && !name.contains("modifier");
    }

    private boolean matchesPotionEffect(ItemStack stack, RegistryEntry<StatusEffect> effect, String... keywords) {
        if (!stack.isOf(Items.POTION)) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents != null) {
            for (StatusEffectInstance instance : contents.getEffects()) {
                if (instance.getEffectType().equals(effect)) return true;
            }
        }
        String name = normalizeText(stack.getName().getString());
        for (String keyword : keywords) {
            if (name.contains(keyword)) return true;
        }
        return false;
    }

    private boolean handleConsumables(boolean allowPotions) {
        if (postConsumableDelayTicks > 0) {
            mc.options.useKey.setPressed(false);
            postConsumableDelayTicks--;
            return true;
        }
        if (activeConsumable != null) return tickConsumableUse();
        if (!autoSupply.getValue() || hasBlockingScreen()) return false;
        Supply kind = null;
        if (takeFood.getValue() && mc.player.getHungerManager().getFoodLevel() < 20) kind = Supply.FOOD;
        else if (allowPotions && takeInvisibility.getValue() && needsPotionEffect(StatusEffects.INVISIBILITY)) kind = Supply.INVISIBILITY;
        else if (allowPotions && takeSpeed.getValue() && needsPotionEffect(StatusEffects.SPEED)) kind = Supply.SPEED;
        return kind != null && beginConsumableUse(kind);
    }

    private boolean canUseConsumablesInPhase() {
        return switch (phase) {
            case ARENA, STORAGE_TRAVEL, FARM_RETURN, HOME_CHEST_OPEN, DEPOSIT, SUPPLY_OPEN, SUPPLY_TRANSFER, PORTAL_ENTRY -> false;
            default -> true;
        };
    }

    private boolean needsPotionEffect(RegistryEntry<StatusEffect> effect) {
        StatusEffectInstance instance = mc.player.getStatusEffect(effect);
        return instance == null || !instance.isInfinite() && instance.getDuration() <= 200;
    }

    private boolean beginConsumableUse(Supply kind) {
        int slot = findConsumableSlot(kind);
        if (slot < 0) return false;
        consumableHotbarSlot = slot;
        selectHotbarSlot(slot);
        activeConsumable = kind;
        consumableStartDelayTicks = 2;
        consumableUseTicks = 0;
        consumableRetryTicks = 0;
        consumableBlockingContainer = findUseBlockingContainer();
        return true;
    }

    private boolean tickConsumableUse() {
        if (hasBlockingScreen() || !needsConsumable(activeConsumable)) {
            stopConsumableUse();
            return postConsumableDelayTicks > 0;
        }
        if (consumableHotbarSlot < 0 || !matchesSupply(mc.player.getInventory().getStack(consumableHotbarSlot), activeConsumable)
                || ++consumableUseTicks > 140) {
            stopConsumableUse();
            return postConsumableDelayTicks > 0;
        }
        selectHotbarSlot(consumableHotbarSlot);
        boolean clearView = lookAwayForConsumption();
        if (!clearView && !mc.player.isUsingItem()) {
            mc.options.useKey.setPressed(false);
            return true;
        }
        if (consumableStartDelayTicks-- > 0) return true;
        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem()) {
            if (consumableRetryTicks <= 0) {
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                consumableRetryTicks = 10;
            } else {
                consumableRetryTicks--;
            }
        } else {
            consumableRetryTicks = 10;
        }
        return true;
    }

    private BlockPos findUseBlockingContainer() {
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && isUseBlockingContainer(hit.getBlockPos())) {
            return hit.getBlockPos().toImmutable();
        }
        for (BlockPos pos : BlockPos.iterateOutwards(mc.player.getBlockPos(), 6, 4, 6)) {
            if (isUseBlockingContainer(pos)) return pos.toImmutable();
        }
        return null;
    }

    private boolean lookAwayForConsumption() {
        if (consumableBlockingContainer == null) return true;
        if (!isUseBlockingContainer(consumableBlockingContainer)) {
            consumableBlockingContainer = findUseBlockingContainer();
            return consumableBlockingContainer == null;
        }
        Vec3d center = consumableBlockingContainer.toCenterPos();
        double dx = center.x - mc.player.getX();
        double dz = center.z - mc.player.getZ();
        float away = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F + 180.0F);
        float yawDelta = MathHelper.wrapDegrees(away - mc.player.getYaw());
        float pitchDelta = -28.0F - mc.player.getPitch();
        if (mc.player.isOnGround()) {
            mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(yawDelta, -14.0F, 14.0F));
            mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + MathHelper.clamp(pitchDelta, -7.0F, 7.0F), -90.0F, 90.0F));
        }
        boolean lookingAtContainer = mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && isUseBlockingContainer(hit.getBlockPos());
        return !lookingAtContainer && Math.abs(yawDelta) <= 12.0F && Math.abs(pitchDelta) <= 8.0F;
    }

    private boolean isUseBlockingContainer(BlockPos pos) {
        return isStorageContainer(pos) || pos != null && mc.world != null && mc.world.getBlockState(pos).isOf(Blocks.BARREL);
    }

    private boolean needsConsumable(Supply kind) {
        if (kind == null) return false;
        return switch (kind) {
            case FOOD -> mc.player.getHungerManager().getFoodLevel() < 20;
            case INVISIBILITY -> needsPotionEffect(StatusEffects.INVISIBILITY);
            case SPEED -> needsPotionEffect(StatusEffects.SPEED);
        };
    }

    private int findConsumableSlot(Supply kind) {
        for (int i = 0; i < 9; i++) {
            if (matchesSupply(mc.player.getInventory().getStack(i), kind)) return i;
        }
        return -1;
    }

    private void selectHotbarSlot(int slot) {
        if (slot >= 0 && slot <= 8 && mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
        }
    }

    private void stopConsumableUse() {
        boolean wasUsing = activeConsumable != null || mc.player != null && mc.player.isUsingItem();
        if (mc.options != null) {
            wasUsing |= mc.options.useKey.isPressed();
            mc.options.useKey.setPressed(false);
        }
        if (mc.player != null && consumableHotbarSlot >= 0) selectHotbarSlot(8);
        activeConsumable = null;
        consumableHotbarSlot = -1;
        consumableStartDelayTicks = 0;
        consumableUseTicks = 0;
        consumableRetryTicks = 0;
        consumableBlockingContainer = null;
        postConsumableDelayTicks = wasUsing ? 2 : 0;
    }


    private boolean tickHotbarCleanup() {
        ItemStack ninth = mc.player.getInventory().getStack(8);
        boolean ninthBusy = !ninth.isEmpty() && !isArmorSlotItem(ninth);
        boolean needed = hotbarCleanupNeeded || !pickedLootHotbarSlots.isEmpty() || ninthBusy || hotbarCleanupInventoryOpen;
        if (!needed) return false;
        if (activeConsumable != null || initialBrushHotbarSlot >= 0 || brushUseRequested || managedContainerOpen) return false;

        if (!hotbarCleanupInventoryOpen) {
            if (mc.currentScreen != null) return false;
            stopMovement();
            mc.setScreen(new InventoryScreen(mc.player));
            hotbarCleanupInventoryOpen = true;
            hotbarCleanupDelayTicks = 3;
            return true;
        }
        if (!(mc.currentScreen instanceof InventoryScreen) || mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            hotbarCleanupInventoryOpen = false;
            return false;
        }
        stopMovement();
        if (hotbarCleanupDelayTicks-- > 0) return true;

        int syncId = mc.player.playerScreenHandler.syncId;
        for (int slot : new ArrayList<>(pickedLootHotbarSlots)) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            pickedLootHotbarSlots.remove(slot);
            if (!stack.isEmpty() && !isRetainedSupplyItem(stack) && !isArmorSlotItem(stack)) {
                mc.interactionManager.clickSlot(syncId, 36 + slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                hotbarCleanupDelayTicks = 3;
                return true;
            }
        }
        ItemStack last = mc.player.getInventory().getStack(8);
        if (!last.isEmpty() && !isArmorSlotItem(last)) {
            int empty = findEmptyWorkingHotbarSlot();
            if (empty >= 0) mc.interactionManager.clickSlot(syncId, 44, empty, SlotActionType.SWAP, mc.player);
            else mc.interactionManager.clickSlot(syncId, 44, 0, SlotActionType.QUICK_MOVE, mc.player);
            hotbarCleanupDelayTicks = 3;
            return true;
        }
        hotbarCleanupNeeded = false;
        closeHotbarCleanupInventory();
        if (mc.player.getInventory().getStack(8).isEmpty()) selectHotbarSlot(8);
        screenCloseDelayTicks = 2;
        return true;
    }

    private int findEmptyWorkingHotbarSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) return i;
        }
        return -1;
    }

    private boolean isArmorSlotItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable == null) return false;
        EquipmentSlot slot = equippable.slot();
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }

    private void maintainEmptyWorkingSlot() {
        if (mc.currentScreen != null || activeConsumable != null || initialBrushHotbarSlot >= 0 || brushUseRequested || hotbarCleanupInventoryOpen) return;
        ItemStack ninth = mc.player.getInventory().getStack(8);
        if (!ninth.isEmpty()) {
            if (!isArmorSlotItem(ninth)) hotbarCleanupNeeded = true;
        } else {
            selectHotbarSlot(8);
        }
    }

    private void closeHotbarCleanupInventory() {
        if (hotbarCleanupInventoryOpen && mc.player != null && mc.currentScreen instanceof InventoryScreen) {
            mc.player.closeHandledScreen();
        }
        hotbarCleanupInventoryOpen = false;
        hotbarCleanupDelayTicks = 0;
    }

    private void resetHotbarCleanup() {
        resetArenaCleanup();
        pickedLootHotbarSlots.clear();
        hotbarCleanupNeeded = false;
        hotbarCleanupInventoryOpen = false;
        hotbarCleanupDelayTicks = 0;
        clearHotbarSnapshot();
    }


    private void tickPortalSearch() {
        if (actionCooldownTicks > 0) return;
        actionCooldownTicks = 20;
        portalPosition = findEndPortal();
        if (portalPosition != null) beginPortalApproach(portalPosition);
    }

    private void beginPortalApproach(BlockPos pos) {
        resetNavigation();
        releaseMovementKeys();
        portalPosition = connectedPortalCenter(pos);
        portalApproachPosition = findPortalApproachPosition(portalPosition);
        portalTravelStartWorld = mc.world;
        portalTravelStartPosition = playerPosition();
        setPhase(Phase.PORTAL_APPROACH);
        navigationRequested = false;
        navigationRetryTicks = 0;
        initialPortalSearchTicks = 0;
        tickPortalApproach();
    }

    private BlockPos findEndPortal() {
        for (BlockPos pos : BlockPos.iterateOutwards(mc.player.getBlockPos(), 48, 20, 48)) {
            if (isEndPortal(pos)) return connectedPortalCenter(pos.toImmutable());
        }
        return null;
    }

    private BlockPos connectedPortalCenter(BlockPos start) {
        if (!isEndPortal(start)) return start;
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> queue = new ArrayList<>();
        queue.add(start.toImmutable());
        seen.add(start.toImmutable());
        long sx = 0, sz = 0;
        for (int i = 0; i < queue.size() && queue.size() < 256; i++) {
            BlockPos p = queue.get(i);
            sx += p.getX();
            sz += p.getZ();
            for (Direction d : Direction.Type.HORIZONTAL) {
                BlockPos n = p.offset(d);
                if (seen.add(n) && isEndPortal(n)) queue.add(n);
            }
        }
        int n = queue.size();
        BlockPos center = new BlockPos((int) Math.floorDiv(sx, n), start.getY(), (int) Math.floorDiv(sz, n));
        if (isEndPortal(center)) return center;
        return queue.stream().min(Comparator.comparingDouble(p -> p.getSquaredDistance(center))).orElse(start);
    }

    private boolean isEndPortal(BlockPos pos) {
        return pos != null && mc.world != null && mc.world.getBlockState(pos).isOf(Blocks.END_PORTAL);
    }

    private void tickPortalApproach() {
        if (hasPortalTeleportArrived()) {
            finishPortalTravel();
            return;
        }
        if (!isEndPortal(portalPosition)) {
            resetNavigation();
            portalPosition = null;
            portalApproachPosition = null;
            setPhase(Phase.PORTAL_SEARCH);
            return;
        }
        double dx = mc.player.getX() - (portalPosition.getX() + 0.5);
        double dz = mc.player.getZ() - (portalPosition.getZ() + 0.5);
        double dy = mc.player.getY() - portalPosition.getY();
        double horizontal = dx * dx + dz * dz;
        if (horizontal <= 25.0 && Math.abs(dy) <= 3.5 && hasPortalEntryLineOfSight()) {
            beginDirectPortalEntry();
            return;
        }
        if (nav.hasFailed() && horizontal <= 64.0 && Math.abs(dy) <= 4.5) {
            beginDirectPortalEntry();
            return;
        }
        if (portalApproachPosition == null || !nav.isStandable(portalApproachPosition)) {
            portalApproachPosition = findPortalApproachPosition(portalPosition);
        }
        if (portalApproachPosition == null) {
            resetNavigation();
            portalPosition = null;
            setPhase(Phase.PORTAL_SEARCH);
            return;
        }
        if (!navigationRequested || !nav.isActive() && navigationRetryTicks <= 0) {
            navigationRequested = nav.navigateTo(portalApproachPosition, 0, false);
            navigationRetryTicks = 8;
        }
    }

    private void beginDirectPortalEntry() {
        resetNavigation();
        setPhase(Phase.PORTAL_ENTRY);
    }

    private boolean hasPortalEntryLineOfSight() {
        BlockHitResult hit = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), portalPosition.toCenterPos().add(0.0, 0.5, 0.0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS
                || mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.END_PORTAL_FRAME)
                || isEndPortal(hit.getBlockPos());
    }

    private BlockPos findPortalApproachPosition(BlockPos portal) {
        if (portal == null) return null;
        double dx = mc.player.getX() - (portal.getX() + 0.5);
        double dz = mc.player.getZ() - (portal.getZ() + 0.5);
        int ax, az;
        if (Math.abs(dx) >= Math.abs(dz)) {
            ax = dx >= 0.0 ? 1 : -1;
            az = 0;
        } else {
            ax = 0;
            az = dz >= 0.0 ? 1 : -1;
        }
        int sideX = -az;
        int sideZ = ax;
        for (int distance = 2; distance <= 4; distance++) {
            for (int spread = 0; spread <= 1; spread++) {
                int[] offsets = spread == 0 ? new int[]{0} : new int[]{-spread, spread};
                for (int offset : offsets) {
                    int x = portal.getX() + ax * distance + sideX * offset;
                    int z = portal.getZ() + az * distance + sideZ * offset;
                    for (int dyStep = 0; dyStep <= 4; dyStep++) {
                        BlockPos up = new BlockPos(x, portal.getY() + dyStep, z);
                        if (nav.isStandable(up)) return up;
                        if (dyStep > 0) {
                            BlockPos down = new BlockPos(x, portal.getY() - dyStep, z);
                            if (nav.isStandable(down)) return down;
                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean hasPortalTeleportArrived() {
        boolean otherWorld = portalTravelStartWorld != null && mc.world != portalTravelStartWorld;
        boolean moved = portalTravelStartPosition != null && playerPosition().squaredDistanceTo(portalTravelStartPosition) > 256.0;
        return phaseTicks > 8 && (otherWorld || moved);
    }

    private void tickDirectPortalEntry() {
        if (hasPortalTeleportArrived()) {
            finishPortalTravel();
            return;
        }
        if (!isEndPortal(portalPosition) || phaseTicks > 220) {
            releaseMovementKeys();
            resetNavigation();
            portalPosition = null;
            portalApproachPosition = null;
            setPhase(Phase.PORTAL_SEARCH);
            return;
        }
        double dx = portalPosition.getX() + 0.5 - mc.player.getX();
        double dz = portalPosition.getZ() + 0.5 - mc.player.getZ();
        boolean far = dx * dx + dz * dz > 0.04;
        nav.moveInWorldDirection(far ? dx : 0.0, far ? dz : 0.0);
        mc.options.sprintKey.setPressed(false);
        mc.player.setSprinting(false);
        mc.options.sneakKey.setPressed(false);
        mc.options.jumpKey.setPressed(true);
    }

    private void finishPortalTravel() {
        stopConsumableUse();
        releaseMovementKeys();
        resetNavigation();
        harvestedPotCount = 0;
        returnHomeAfterLoot = false;
        checkedHomeChests.clear();
        checkedSupplyChests.clear();
        checkedSupplyKinds.clear();
        homeChestPosition = null;
        supplyChestPosition = null;
        portalPosition = null;
        portalApproachPosition = null;
        patrolTarget = null;
        arenaTeleportStartPosition = null;
        arenaTeleportStartWorld = null;
        arenaMenuClickDelayTicks = 0;
        homeTeleportStartPosition = null;
        homeTeleportStartWorld = null;
        homeTeleportConfirmed = false;
        combatClearTicks = 0;
        portalTravelStartPosition = null;
        portalTravelStartWorld = null;
        deathRecoveryPending = false;
        resupplyingAfterDeath = false;
        skipDepositAfterFarmReturn = false;
        say("&aВ Энде, начинаю фарм");
        setPhase(Phase.FARMING);
    }

    private void releaseMovementKeys() {
        if (mc.options == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.sneakKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    private void resetFarmingState() {
        resetArenaCleanup();
        stopConsumableUse();
        phase = Phase.FARMING;
        harvestedPotCount = 0;
        returnHomeAfterLoot = false;
        deathRecoveryPending = false;
        resupplyingAfterDeath = false;
        initialPortalSearchTicks = 0;
        phaseTicks = 0;
        containerActionDelayTicks = 0;
        homeChestPosition = null;
        supplyChestPosition = null;
        portalPosition = null;
        portalApproachPosition = null;
        depositNextSlot = 0;
        managedContainerOpen = false;
        containerOpenTicks = 0;
        checkedHomeChests.clear();
        checkedSupplyChests.clear();
        checkedSupplyKinds.clear();
        patrolTarget = null;
        arenaTeleportStartPosition = null;
        arenaTeleportStartWorld = null;
        arenaMenuClickDelayTicks = 0;
        homeTeleportStartPosition = null;
        homeTeleportStartWorld = null;
        homeTeleportConfirmed = false;
        combatClearTicks = 0;
        portalTravelStartPosition = null;
        portalTravelStartWorld = null;
        anarchyTeleportStartPosition = null;
        anarchyTeleportStartWorld = null;
        pendingAnarchyId = null;
        returnFarmAnarchyId = null;
        returnToFarmAnarchyAfterDeposit = false;
        skipDepositAfterFarmReturn = false;
    }


    private void monitorNavigationProgress() {
        switch (phase) {
            case ARENA, STORAGE_TRAVEL, FARM_RETURN, HOME_TRAVEL, HOME_CHEST_OPEN, DEPOSIT, SUPPLY_OPEN, SUPPLY_TRANSFER, PORTAL_ENTRY -> {
                resetRouteProgress();
                return;
            }
            default -> {
            }
        }
        if (!nav.hasFailed()) {
            BlockPos goal = nav.targetPosition();
            if (!(navigationRequested || nav.isActive()) || goal == null) {
                resetRouteProgress();
                return;
            }
            double distance = mc.player.getEntityPos().squaredDistanceTo(goal.toCenterPos());
            if (!goal.equals(progressRouteGoal)) {
                progressRouteGoal = goal.toImmutable();
                bestRouteDistanceSq = distance;
                routeStallTicks = 0;
            } else if (distance + 1.0 < bestRouteDistanceSq) {
                bestRouteDistanceSq = distance;
                routeStallTicks = 0;
            } else if (++routeStallTicks >= 120) {
                say("&cМаршрут застрял — ухожу на склад");
                beginRouteHomeRecovery();
            }
            return;
        }
        if (phase == Phase.PORTAL_APPROACH && isEndPortal(portalPosition)) {
            beginDirectPortalEntry();
            return;
        }
        if (phase == Phase.FARMING) {
            if (handleRepeatedRouteFailure()) return;
            if (lootSourcePosition != null) finishLootCollection();
            else skipFailedWorkTarget();
        } else {
            recoverTravelRouteFailure();
        }
    }

    private void recoverTravelRouteFailure() {
        resetNavigation();
        if (phase == Phase.HOME_CHEST_APPROACH && homeChestPosition != null) {
            checkedHomeChests.add(homeChestPosition.toImmutable());
            homeChestPosition = null;
            setPhase(Phase.HOME_CHEST_SEARCH);
        } else if (phase == Phase.SUPPLY_APPROACH && supplyChestPosition != null) {
            checkedSupplyChests.add(supplyChestPosition.toImmutable());
            supplyChestPosition = null;
            checkedSupplyKinds.clear();
            setPhase(Phase.SUPPLY_SEARCH);
        } else if (phase == Phase.PORTAL_APPROACH) {
            portalPosition = null;
            portalApproachPosition = null;
            setPhase(Phase.PORTAL_SEARCH);
        } else if (phase == Phase.COMBAT_WAIT) {
            patrolTarget = null;
        }
        phaseTicks = 0;
        actionCooldownTicks = 0;
    }

    private void resetRouteProgress() {
        progressRouteGoal = null;
        bestRouteDistanceSq = Double.MAX_VALUE;
        routeStallTicks = 0;
    }

    private void skipFailedWorkTarget() {
        resetNavigation();
        if (targetPosition != null) {
            targetCooldownTicks.put(targetPosition.toImmutable(), TARGET_COOLDOWN);
            clearWorkTarget(false);
            actionCooldownTicks = 1;
        } else {
            patrolTarget = null;
            actionCooldownTicks = 0;
            navigationRetryTicks = 8;
        }
    }

    private boolean handleRepeatedRouteFailure() {
        BlockPos at = mc.player.getBlockPos();
        if (routeFailurePosition == null || routeFailurePosition.getSquaredDistance(at) > 4.0) {
            routeFailurePosition = at.toImmutable();
            consecutiveRouteFailures = 1;
            return false;
        }
        if (++consecutiveRouteFailures < 8) return false;
        routeFailurePosition = null;
        consecutiveRouteFailures = 0;
        say("&cЗастрял — ухожу на склад");
        beginRouteHomeRecovery();
        return true;
    }

    private void beginRouteHomeRecovery() {
        resetRouteProgress();
        resetNavigation();
        patrolTarget = null;
        clearWorkTarget(false);
        resetLootCollection();
        beginStorageReturn();
        stopMovement();
    }


    private SearchResult searchWorkTargets() {
        BlockPos origin = mc.player.getBlockPos();
        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        int radius = Math.min(8, mc.options.getViewDistance().getValue());
        boolean brush = hasBrush();
        if (searchChunkX != chunkX || searchChunkZ != chunkZ || searchChunkRadius != radius || searchHasBrush != brush) {
            searchChunkX = chunkX;
            searchChunkZ = chunkZ;
            searchChunkRadius = radius;
            searchHasBrush = brush;
            searchChunkIndex = 0;
            searchBestDistanceSq = SEARCH_MAX_SQ;
            searchBest = null;
        }
        int side = radius * 2 + 1;
        int total = side * side;
        int scanned = 0;
        while (searchChunkIndex < total && scanned < 24) {
            int ix = searchChunkIndex / side;
            int iz = searchChunkIndex % side;
            searchChunkIndex++;
            scanned++;
            WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(chunkX - radius + ix, chunkZ - radius + iz);
            if (chunk == null) continue;
            for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                if (targetCooldownTicks.containsKey(pos)) continue;
                boolean pot = isDecoratedPot(pos);
                boolean sus = brush && isSuspiciousBlock(pos);
                if (!pot && !sus) continue;
                double d = origin.getSquaredDistance(pos);
                if (d < searchBestDistanceSq) {
                    searchBestDistanceSq = d;
                    searchBest = pos.toImmutable();
                    searchBestBrushable = sus;
                }
            }
        }
        if (searchChunkIndex < total) return new SearchResult(false, null, false);
        SearchResult result = new SearchResult(true, searchBest, searchBestBrushable);
        resetWorkTargetSearch();
        return result;
    }

    private void resetWorkTargetSearch() {
        searchChunkX = Integer.MIN_VALUE;
        searchChunkZ = Integer.MIN_VALUE;
        searchChunkRadius = -1;
        searchChunkIndex = 0;
        searchBestDistanceSq = SEARCH_MAX_SQ;
        searchBest = null;
        searchBestBrushable = false;
        searchHasBrush = false;
    }

    private void tickPatrol() {
        if (patrolTarget != null) {
            double dx = mc.player.getX() - (patrolTarget.getX() + 0.5);
            double dz = mc.player.getZ() - (patrolTarget.getZ() + 0.5);
            if (dx * dx + dz * dz <= 2.25) {
                resetNavigation();
                patrolTarget = null;
            }
        }
        if (patrolTarget == null && navigationRetryTicks <= 0) {
            patrolTarget = findPatrolPosition(mc.player.getBlockPos(), ThreadLocalRandom.current());
            if (patrolTarget != null) navigationRequested = nav.navigateTo(patrolTarget, 0, true);
            navigationRetryTicks = 8;
        }
    }

    private BlockPos findPatrolPosition(BlockPos origin, ThreadLocalRandom random) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = random.nextDouble(Math.PI * 2);
            int distance = random.nextInt(10, 25);
            int x = origin.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = origin.getZ() + (int) Math.round(Math.sin(angle) * distance);
            for (int dy = 0; dy <= 6; dy++) {
                BlockPos up = new BlockPos(x, origin.getY() + dy, z);
                if (nav.isStandable(up)) return up;
                if (dy > 0) {
                    BlockPos down = new BlockPos(x, origin.getY() - dy, z);
                    if (nav.isStandable(down)) return down;
                }
            }
        }
        return null;
    }

    private void stopPatrol() {
        if (patrolTarget != null || navigationRequested || nav.isActive()) resetNavigation();
        patrolTarget = null;
        navigationRequested = false;
        navigationRetryTicks = 0;
    }

    private void submitWorkTargetRoute(boolean force) {
        if (targetPosition == null || !force && navigationRequested) return;
        BlockPos goal = targetBrushable ? targetPosition.up() : targetPosition;
        List<BlockPos> spots = targetBrushable ? List.of(goal) : potInteractionPositions(targetPosition);
        navigationRequested = spots.isEmpty() ? nav.navigateTo(goal, 0, force) : nav.navigateToAny(spots, force);
        navigationRetryTicks = 8;
    }

    private List<BlockPos> potInteractionPositions(BlockPos target) {
        BlockPos at = mc.player.getBlockPos();
        boolean occluded = !hasPlayerLineOfSight(target);
        for (int dy : new int[]{0, -1, 1, -2, 2, -3, 3}) {
            int y = target.getY() + dy;
            List<BlockPos> spots = new ArrayList<>();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    BlockPos spot = new BlockPos(target.getX() + dx, y, target.getZ() + dz);
                    if (occluded && spot.equals(at)) continue;
                    Vec3d eye = new Vec3d(spot.getX() + 0.5, spot.getY() + 1.62, spot.getZ() + 0.5);
                    if (eye.squaredDistanceTo(target.toCenterPos()) <= REACH_SQ && nav.isStandable(spot) && hasLineOfSightFrom(spot, target)) {
                        spots.add(spot);
                    }
                }
            }
            if (!spots.isEmpty()) {
                spots.sort(Comparator.comparingDouble(at::getSquaredDistance));
                return List.copyOf(spots);
            }
        }
        return List.of();
    }

    private void tickTargetCooldowns() {
        targetCooldownTicks.replaceAll((pos, ticks) -> ticks - 1);
        targetCooldownTicks.entrySet().removeIf(e -> e.getValue() <= 0);
    }


    private boolean hasLineOfSightFrom(BlockPos origin, BlockPos target) {
        Vec3d eye = new Vec3d(origin.getX() + 0.5, origin.getY() + 1.62, origin.getZ() + 0.5);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, target.toCenterPos(), RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target);
    }

    private boolean hasPlayerLineOfSight(BlockPos pos) {
        if (pos == null) return false;
        BlockHitResult hit = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), pos.toCenterPos(), RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private BlockHitResult crosshairInteractionHit(BlockPos pos) {
        if (pos != null && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && isSameInteractionTarget(pos, hit.getBlockPos()) && mc.player.getEyePos().squaredDistanceTo(hit.getPos()) <= REACH_SQ) {
            return hit;
        }
        return null;
    }

    private BlockHitResult findInteractionHit(BlockPos pos) {
        if (pos == null) return null;
        BlockHitResult crosshair = crosshairInteractionHit(pos);
        if (crosshair != null) return crosshair;
        Vec3d eye = mc.player.getEyePos();
        Vec3d center = pos.toCenterPos();
        List<Vec3d> points = new ArrayList<>();
        points.add(center);
        for (Direction d : Direction.values()) {
            points.add(center.add(d.getOffsetX() * 0.49, d.getOffsetY() * 0.49, d.getOffsetZ() * 0.49));
        }
        points.sort(Comparator.comparingDouble(eye::squaredDistanceTo));
        for (Vec3d point : points) {
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.OUTLINE,
                    RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK && isSameInteractionTarget(pos, hit.getBlockPos())
                    && eye.squaredDistanceTo(hit.getPos()) <= REACH_SQ) {
                return hit;
            }
        }
        return null;
    }

    private boolean isSameInteractionTarget(BlockPos left, BlockPos right) {
        if (left.equals(right)) return true;
        return isStorageContainer(left) && isStorageContainer(right) && left.getY() == right.getY()
                && Math.abs(left.getX() - right.getX()) + Math.abs(left.getZ() - right.getZ()) == 1;
    }

    private boolean isDecoratedPot(BlockPos pos) {
        return pos != null && mc.world != null && mc.world.getBlockState(pos).isOf(Blocks.DECORATED_POT);
    }

    private boolean isSuspiciousBlock(BlockPos pos) {
        if (pos == null || mc.world == null) return false;
        BlockState state = mc.world.getBlockState(pos);
        return state.isOf(Blocks.SUSPICIOUS_SAND) || state.isOf(Blocks.SUSPICIOUS_GRAVEL);
    }

    private boolean isTargetBlockPresent() {
        return targetBrushable ? isSuspiciousBlock(targetPosition) : isDecoratedPot(targetPosition);
    }

    private boolean isWithinInteractionReach(BlockPos pos) {
        return pos != null && mc.player.getEyePos().squaredDistanceTo(pos.toCenterPos()) <= REACH_SQ;
    }

    private boolean isStandingAboveTarget(BlockPos pos) {
        if (pos == null) return false;
        BlockPos at = mc.player.getBlockPos();
        if (at.getX() != pos.getX() || at.getZ() != pos.getZ()) return false;
        double y = mc.player.getY();
        return y >= pos.getY() + 0.7 && y <= pos.getY() + 1.35;
    }


    private boolean rotateTowardTarget(BlockPos pos) {
        if (pos == null) {
            resetTargetRotation();
            return false;
        }
        if (!mc.player.isOnGround()) {
            aimYawVelocity = 0.0F;
            aimPitchVelocity = 0.0F;
            return false;
        }
        if (!pos.equals(aimTarget)) {
            resetTargetRotation();
            aimTarget = pos.toImmutable();
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (!aimInitialized) {
            aimInitialized = true;
            aimProfileTicks = random.nextInt(18, 33);
            aimYawSpeed = random.nextFloat(10.5F, 13.5F);
            aimPitchSpeed = random.nextFloat(7.5F, 10.5F);
            targetAimYawSpeed = aimYawSpeed;
            targetAimPitchSpeed = aimPitchSpeed;
            randomizeAimOffset(random);
        } else if (--aimProfileTicks <= 0) {
            targetAimYawSpeed = random.nextFloat(10.0F, 15.0F);
            targetAimPitchSpeed = random.nextFloat(7.0F, 11.5F);
            randomizeAimOffset(random);
            aimProfileTicks = random.nextInt(18, 33);
        }
        aimYawSpeed += MathHelper.clamp(targetAimYawSpeed - aimYawSpeed, -0.25F, 0.25F);
        aimPitchSpeed += MathHelper.clamp(targetAimPitchSpeed - aimPitchSpeed, -0.2F, 0.2F);
        aimOffsetX += MathHelper.clamp(targetAimOffsetX - aimOffsetX, -0.012, 0.012);
        aimOffsetY += MathHelper.clamp(targetAimOffsetY - aimOffsetY, -0.01, 0.01);
        aimOffsetZ += MathHelper.clamp(targetAimOffsetZ - aimOffsetZ, -0.012, 0.012);

        Vec3d aim = pos.toCenterPos().add(aimOffsetX, aimOffsetY, aimOffsetZ);
        Vec3d eye = mc.player.getEyePos();
        double dx = aim.x - eye.x;
        double dy = aim.y - eye.y;
        double dz = aim.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float yawDelta = MathHelper.wrapDegrees(yaw - mc.player.getYaw());
        float pitchDelta = pitch - mc.player.getPitch();
        float yawStep = easedRotationStep(yawDelta, aimYawSpeed, 34.0F);
        float pitchStep = easedRotationStep(pitchDelta, aimPitchSpeed, 24.0F);
        aimYawVelocity += MathHelper.clamp(yawStep - aimYawVelocity, -1.75F, 1.75F);
        aimPitchVelocity += MathHelper.clamp(pitchStep - aimPitchVelocity, -1.25F, 1.25F);
        float appliedYaw = Math.abs(aimYawVelocity) > Math.abs(yawDelta) ? yawDelta : aimYawVelocity;
        float appliedPitch = Math.abs(aimPitchVelocity) > Math.abs(pitchDelta) ? pitchDelta : aimPitchVelocity;
        mc.player.setYaw(mc.player.getYaw() + appliedYaw);
        mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + appliedPitch, -90.0F, 90.0F));
        if (appliedYaw == yawDelta) aimYawVelocity *= 0.35F;
        if (appliedPitch == pitchDelta) aimPitchVelocity *= 0.35F;
        return Math.abs(yawDelta) <= 2.25F && Math.abs(pitchDelta) <= 1.75F
                && Math.abs(aimYawVelocity) <= 2.0F && Math.abs(aimPitchVelocity) <= 1.6F;
    }

    private static float easedRotationStep(float delta, float speed, float easingRange) {
        float abs = Math.abs(delta);
        if (abs < 0.001F) return 0.0F;
        float t = MathHelper.clamp(abs / easingRange, 0.0F, 1.0F);
        float smooth = t * t * (3.0F - 2.0F * t);
        float step = Math.max(abs * 0.3F, speed * smooth);
        return Math.copySign(Math.min(abs, Math.min(speed, step)), delta);
    }

    private void randomizeAimOffset(ThreadLocalRandom random) {
        targetAimOffsetX = random.nextDouble(-0.16, 0.16);
        targetAimOffsetY = random.nextDouble(-0.13, 0.15);
        targetAimOffsetZ = random.nextDouble(-0.16, 0.16);
    }

    private void resetTargetRotation() {
        aimTarget = null;
        aimInitialized = false;
        aimProfileTicks = 0;
        aimYawVelocity = 0.0F;
        aimPitchVelocity = 0.0F;
        aimYawSpeed = 12.0F;
        aimPitchSpeed = 9.0F;
        targetAimYawSpeed = 12.0F;
        targetAimPitchSpeed = 9.0F;
        aimOffsetX = aimOffsetY = aimOffsetZ = 0.0;
        targetAimOffsetX = targetAimOffsetY = targetAimOffsetZ = 0.0;
    }


    private boolean hasBrush() {
        return findBrushSlot(0, 35) != -1;
    }

    private boolean ensureBrushHeld() {
        if (mc.player.getMainHandStack().isOf(Items.BRUSH)) return true;
        int hotbar = findBrushSlot(0, 8);
        if (hotbar != -1) {
            if (initialBrushHotbarSlot == -1) initialBrushHotbarSlot = mc.player.getInventory().getSelectedSlot();
            brushHotbarSlot = hotbar;
            mc.player.getInventory().setSelectedSlot(hotbar);
            brushActionDelayTicks = 1;
            return false;
        }
        int main = findBrushSlot(9, 35);
        if (main != -1 && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
            if (initialBrushHotbarSlot == -1) initialBrushHotbarSlot = mc.player.getInventory().getSelectedSlot();
            brushHotbarSlot = initialBrushHotbarSlot;
            brushInventorySlot = main;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, main, brushHotbarSlot, SlotActionType.SWAP, mc.player);
            brushSwappedIntoHotbar = true;
            brushActionDelayTicks = 1;
        }
        return false;
    }

    private int findBrushSlot(int first, int last) {
        for (int i = first; i <= last; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.BRUSH)) return i;
        }
        return -1;
    }

    private void stopBrushUse() {
        if (mc.options != null) mc.options.useKey.setPressed(false);
        if (mc.player != null && mc.interactionManager != null && mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
        if (mc.player != null && mc.interactionManager != null && brushSwappedIntoHotbar && brushInventorySlot >= 9 && brushHotbarSlot >= 0
                && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, brushInventorySlot, brushHotbarSlot, SlotActionType.SWAP, mc.player);
        }
        if (mc.player != null && initialBrushHotbarSlot >= 0) selectHotbarSlot(8);
        brushUseRequested = false;
        brushActionDelayTicks = 0;
        initialBrushHotbarSlot = -1;
        brushInventorySlot = -1;
        brushHotbarSlot = -1;
        brushSwappedIntoHotbar = false;
    }


    private void resetNavigation() {
        nav.stop();
        navigationRequested = false;
        navigationRetryTicks = 0;
    }

    private void clearWorkTarget(boolean stopNavigation) {
        if (brushUseRequested || initialBrushHotbarSlot != -1 || brushSwappedIntoHotbar) stopBrushUse();
        if (stopNavigation) resetNavigation();
        targetPosition = null;
        targetBrushable = false;
        potBreakingRequested = false;
        recentPotBreakingTicks = 0;
        navigationRequested = false;
        navigationRetryTicks = 0;
        targetAimTicks = 0;
        resetWorkTargetSearch();
        resetTargetRotation();
    }

    private void stopMovement() {
        resetNavigation();
        releaseMovementKeys();
        if (mc.player != null) mc.player.setSprinting(false);
    }

    private boolean hasBlockingScreen() {
        return mc.currentScreen != null;
    }

    private Vec3d playerPosition() {
        return new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
    }

    private void setPhase(Phase next) {
        phase = next;
        phaseTicks = 0;
        actionCooldownTicks = 0;
        containerActionDelayTicks = 0;
    }

    private void command(String command) {
        if (mc.player != null && mc.player.networkHandler != null) mc.player.networkHandler.sendChatCommand(command);
    }

    private void say(String text) {
        ChatUtils.addChatMessage("&7[AutoEnd] " + text);
    }

    private enum Phase {
        FARMING,
        COMBAT_WAIT,
        ARENA,
        STORAGE_TRAVEL,
        FARM_RETURN,
        HOME_TRAVEL,
        HOME_CHEST_SEARCH,
        HOME_CHEST_APPROACH,
        HOME_CHEST_OPEN,
        DEPOSIT,
        SUPPLY_SEARCH,
        SUPPLY_APPROACH,
        SUPPLY_OPEN,
        SUPPLY_TRANSFER,
        PORTAL_SEARCH,
        PORTAL_APPROACH,
        PORTAL_ENTRY
    }

    private enum Supply {
        FOOD,
        INVISIBILITY,
        SPEED
    }

    private record SearchResult(boolean complete, BlockPos pos, boolean brushable) {
    }
}
