package dev.wtfpolar.module.impl.utils;

import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.math.ServerUtil;
import dev.wtfpolar.utils.math.StopGPT;

@ModuleInfo(name = "Auto Storage", desc = "Ручной сброс ресов в сундук с табличкой", category = Category.PVE)
public class AutoStorage extends Module {

    public final BindSetting bind = new BindSetting(this, "Бинд", -1);
    public final SliderSetting anarchy = new SliderSetting(this, "Анархия (0 = текущая)", 0.0f, 0.0f, 400.0f, 1.0f);
    public final ModeSetting mode = new ModeSetting(this, "Режим", "Только ценные", "Все предметы");
    public final ModeSetting storage = new ModeSetting(this, "Куда складывать", "Клан-хранилище", "Home key");
    public final StringSetting homeName = new StringSetting(this, "Название home", "key")
            .setVisible(() -> storage.is("Home key"));
    public final StringSetting signLabel = new StringSetting(this, "Текст таблички", "Ценное")
            .setVisible(() -> storage.is("Home key"));
    public final SliderSetting signRadius = new SliderSetting(this, "Радиус поиска", 8.0f, 3.0f, 16.0f, 1.0f)
            .setVisible(() -> storage.is("Home key"));
    public final BooleanSetting autoOpenChest = new BooleanSetting(this, "Авто-открытие", true)
            .setVisible(() -> storage.is("Home key"));

    private enum State {
        IDLE,
        SENDING_ANARCHY,
        SENDING_HOME,
        FINDING_CHEST,
        WAITING_FOR_OPEN,
        MOVING_ITEMS,
        CLOSING
    }

    private State state = State.IDLE;
    private final StopGPT timer = new StopGPT();
    public boolean triggeredByChestStealer = false;
    private long nextDelay = 0;
    private Vec3d homeStartPos = null;
    private BlockPos targetChest = null;
    private int openAttempts = 0;

    @EventHandler
    public void onKey(EventKey e) {
        if (mc.player == null || mc.world == null)
            return;

        if (e.getKey() == bind.get()) {
            trigger();
        }
    }

    public void trigger() {
        if (mc.player == null)
            return;
        if (state != State.IDLE)
            return;

        int targetAnarchy = (int) anarchy.getValue().floatValue();
        if (storage.is("Home key") && targetAnarchy > 0
                && ServerUtil.getAnarchy() != targetAnarchy) {
            homeStartPos = mc.player.getEntityPos();
            targetChest = null;
            openAttempts = 0;
            mc.player.networkHandler.sendChatCommand("an" + targetAnarchy);
            state = State.SENDING_ANARCHY;
            timer.reset();
            triggeredByChestStealer = false;
            return;
        }

        if (storage.is("Home key")) {
            startHome();
            return;
        }

        mc.player.networkHandler.sendChatCommand("clan storage");
        state = State.WAITING_FOR_OPEN;
        timer.reset();
        triggeredByChestStealer = false;
    }

    private void startHome() {
        String home = homeName.getValue().trim();
        if (home.isEmpty()) {
            home = "key";
        }
        homeStartPos = mc.player.getEntityPos();
        targetChest = null;
        openAttempts = 0;
        mc.player.networkHandler.sendChatCommand("home " + home);
        state = State.SENDING_HOME;
        timer.reset();
        triggeredByChestStealer = false;
    }

    public boolean isWorking() {
        return state != State.IDLE;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        state = State.IDLE;
        targetChest = null;
        homeStartPos = null;
        openAttempts = 0;
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player == null || mc.world == null) {
            state = State.IDLE;
            return;
        }

        switch (state) {
            case SENDING_ANARCHY -> {
                int target = (int) anarchy.getValue().floatValue();
                if (target <= 0 || ServerUtil.getAnarchy() == target) {
                    startHome();
                } else if (timer.hasTimePassed(15000)) {
                    state = State.IDLE;
                    ChatUtils.addChatMessage("AutoStorage: не удалось переключиться на анархию " + target);
                } else if (timer.hasTimePassed(4000) && mc.player.age % 40 == 0) {
                    mc.player.networkHandler.sendChatCommand("an" + target);
                }
            }
            case SENDING_HOME -> {

                boolean teleported = homeStartPos != null
                        && mc.player.getEntityPos().squaredDistanceTo(homeStartPos) > 64.0;
                if (teleported || timer.hasTimePassed(6000)) {
                    state = State.FINDING_CHEST;
                    timer.reset();
                    openAttempts = 0;
                } else if (timer.hasTimePassed(15000)) {
                    state = State.IDLE;
                    ChatUtils.addChatMessage("AutoStorage: не дождался ТП на /home " + homeName.getValue());
                }
            }
            case FINDING_CHEST -> {
                if (mc.currentScreen instanceof GenericContainerScreen) {
                    state = State.MOVING_ITEMS;
                    timer.reset();
                    nextDelay = 0;
                    return;
                }
                String label = signLabel.getValue().trim();
                if (label.isEmpty()) {
                    label = "Ценное";
                }
                BlockPos chest = findChestBySign(label);
                if (chest == null) {
                    if (timer.hasTimePassed(10000)) {
                        state = State.IDLE;
                        ChatUtils.addChatMessage("AutoStorage: сундук с табличкой «" + label + "» не найден рядом");
                    }
                    return;
                }
                targetChest = chest;
                if (!autoOpenChest.getValue()) {
                    if (timer.hasTimePassed(10000)) {
                        state = State.IDLE;
                        ChatUtils.addChatMessage("AutoStorage: сундук найден [" + chest.getX() + ", " + chest.getY() + ", " + chest.getZ() + "], открой вручную");
                    }
                    return;
                }
                double distSq = mc.player.squaredDistanceTo(chest.toCenterPos());
                if (distSq > 25.0) {
                    if (openAttempts == 0) {
                        ChatUtils.addChatMessage("AutoStorage: сундук далеко (" + (int) Math.sqrt(distSq) + " бл.), подойди ближе");
                        openAttempts++;
                    }
                    if (timer.hasTimePassed(15000)) {
                        state = State.IDLE;
                    }
                    return;
                }
                float[] rots = getRotations(chest);
                RotationProcess.update(new Rotation(smoothRotation(mc.player.getYaw(), rots[0], 30.0f),
                        smoothRotation(mc.player.getPitch(), rots[1], 30.0f)), 200, 200, 1, 1);
                if (!timer.hasTimePassed(350)) {
                    return;
                }
                BlockHitResult hit = new BlockHitResult(chest.toCenterPos(), Direction.UP, chest, false);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
                timer.reset();
                if (++openAttempts > 12) {
                    state = State.IDLE;
                    ChatUtils.addChatMessage("AutoStorage: не смог открыть сундук, вскрой вручную");
                } else {
                    state = State.WAITING_FOR_OPEN;
                }
            }
            case WAITING_FOR_OPEN -> {
                if (mc.currentScreen instanceof GenericContainerScreen) {
                    state = State.MOVING_ITEMS;
                    timer.reset();
                    nextDelay = 0;
                } else if (timer.hasTimePassed(5000)) {

                    if (targetChest != null && storage.is("Home key") && openAttempts <= 12) {
                        state = State.FINDING_CHEST;
                        timer.reset();
                    } else {
                        state = State.IDLE;
                        if (triggeredByChestStealer) {
                            triggeredByChestStealer = false;
                        }
                    }
                }
            }
            case MOVING_ITEMS -> {
                if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
                    state = State.IDLE;
                    return;
                }

                if (!timer.hasTimePassed(nextDelay))
                    return;

                processInventory(screen);
            }
            case CLOSING -> {
                if (mc.currentScreen != null) {
                    mc.currentScreen.close();
                    mc.setScreen(null);
                }
                state = State.IDLE;
                if (triggeredByChestStealer) {
                    triggeredByChestStealer = false;
                }
            }
        }
    }

    private void processInventory(GenericContainerScreen screen) {

        int rows = screen.getScreenHandler().getRows();
        int containerSize = rows * 9;
        int totalSlots = screen.getScreenHandler().slots.size();

        boolean movedItem = false;

        for (int i = containerSize; i < totalSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot.hasStack()) {
                boolean shouldMove = mode.is("Все предметы") || isValuableItem(slot.getStack());
                if (shouldMove) {
                    mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, i, 0, SlotActionType.QUICK_MOVE,
                            mc.player);

                    nextDelay = (long) MathUtil.random(120, 150);
                    timer.reset();
                    movedItem = true;
                    return;
                }
            }
        }

        if (!movedItem) {
            state = State.CLOSING;
        }
    }

    public boolean isValuableItem(ItemStack stack) {
        if (stack.getName().getString().contains("★") && stack != Items.ARROW.getDefaultStack()) {
            return true;
        }
        Item item = stack.getItem();

        return item == Items.SPLASH_POTION ||
                item == Items.DRAGON_HEAD ||
                item == Items.VILLAGER_SPAWN_EGG ||
                item == Items.ZOMBIE_VILLAGER_SPAWN_EGG ||
                item == Items.DIAMOND ||
                item == Items.DIAMOND_ORE ||
                item == Items.DEEPSLATE_DIAMOND_ORE ||
                item == Items.GOLD_INGOT ||
                item == Items.GOLD_BLOCK ||
                item == Items.GOLD_ORE ||
                item == Items.DEEPSLATE_GOLD_ORE ||
                item == Items.RAW_GOLD ||
                item == Items.NETHER_GOLD_ORE ||
                item == Items.GOLD_NUGGET ||
                item == Items.ANCIENT_DEBRIS ||
                item == Items.NETHERITE_SCRAP ||
                item == Items.NETHERITE_INGOT ||
                item == Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE ||
                item == Items.ENCHANTED_GOLDEN_APPLE ||
                item == Items.EMERALD_ORE ||
                item == Items.ENDER_EYE ||
                item == Items.TNT ||
                item == Items.NETHER_STAR ||
                item == Items.GOLDEN_APPLE ||
                item == Items.WITHER_SKELETON_SKULL ||
                item == Items.DIAMOND_BLOCK ||
                item == Items.NETHERITE_SWORD ||
                item == Items.NETHERITE_HELMET ||
                item == Items.NETHERITE_LEGGINGS ||
                item == Items.NETHERITE_CHESTPLATE ||
                item == Items.NETHERITE_BOOTS ||
                item == Items.TRIPWIRE_HOOK ||
                item == Items.BEACON ||
                item == Items.SNOWBALL ||
                item == Items.IRON_NUGGET ||
                item == Items.TOTEM_OF_UNDYING ||
                item == Items.ELYTRA ||
                item == Items.REINFORCED_DEEPSLATE;
    }

    private BlockPos findChestBySign(String label) {
        BlockPos center = mc.player.getBlockPos();
        int r = Math.max(3, Math.round(signRadius.getValue()));
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos signPos : BlockPos.iterate(center.add(-r, -4, -r), center.add(r, 4, r))) {
            if (!(mc.world.getBlockEntity(signPos) instanceof SignBlockEntity sign)) {
                continue;
            }
            String front = signText(sign, false);
            String back = signText(sign, true);
            boolean match = front.equalsIgnoreCase(label) || back.equalsIgnoreCase(label)
                    || front.toLowerCase().contains(label.toLowerCase())
                    || back.toLowerCase().contains(label.toLowerCase());
            if (!match) {
                continue;
            }
            for (BlockPos chestPos : BlockPos.iterate(signPos.add(-2, -2, -2), signPos.add(2, 2, 2))) {
                boolean isChest = mc.world.getBlockState(chestPos).getBlock() instanceof ChestBlock
                        || mc.world.getBlockState(chestPos).isOf(Blocks.BARREL)
                        || mc.world.getBlockState(chestPos).isOf(Blocks.CHEST)
                        || mc.world.getBlockState(chestPos).isOf(Blocks.TRAPPED_CHEST);
                if (!isChest) {
                    continue;
                }
                double distance = signPos.getSquaredDistance(chestPos);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = chestPos.toImmutable();
                }
            }
            if (best != null && bestDistance <= 2.0) {
                return best;
            }
        }
        return best;
    }

    private String signText(SignBlockEntity sign, boolean back) {
        StringBuilder value = new StringBuilder();
        for (int line = 0; line < 4; line++) {
            value.append((back ? sign.getBackText() : sign.getFrontText()).getMessage(line, false).getString().trim());
        }
        return value.toString().trim();
    }

    private float[] getRotations(BlockPos pos) {
        Vec3d eyesPos = mc.player.getEyePos();
        Vec3d targetPos = pos.toCenterPos();
        double dX = targetPos.x - eyesPos.x;
        double dY = targetPos.y - eyesPos.y;
        double dZ = targetPos.z - eyesPos.z;
        double dist = Math.sqrt(dX * dX + dZ * dZ);
        float yaw = (float) (Math.atan2(dZ, dX) * 180.0 / Math.PI) - 90.0f;
        float pitch = (float) (-(Math.atan2(dY, dist) * 180.0 / Math.PI));
        return new float[]{yaw, pitch};
    }

    private float smoothRotation(float current, float target, float maxStep) {
        float delta = MathHelper.wrapDegrees(target - current);
        if (delta > maxStep) {
            delta = maxStep;
        }
        if (delta < -maxStep) {
            delta = -maxStep;
        }
        return current + delta;
    }

    @Override
    public void onDisable() {
        state = State.IDLE;
        targetChest = null;
        homeStartPos = null;
        super.onDisable();
    }
}