package dev.wtfpolar.module.impl.utils;

import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.utils.aura.RayTraceUtil;
import dev.wtfpolar.utils.math.ChatUtils;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(
        name = "Auto Milk",
        desc = "Сам ебет корову как мать пионера",
        category = Category.PVE
)
public class AutoMilk extends Module {

    private static final double COW_INTERACT_RANGE = 4.5;
    private static final long SEARCH_DEADLINE_MS = 8000L;
    private static final long SCAN_HOLD_MS = 600L;
    private static final long SELL_BLOCK_MS = 60_000L;

    private final SliderSetting searchRange = new SliderSetting(this, "Радиус поиска", 6, 3, 6, 1);
    private final SliderSetting milkToSell = new SliderSetting(this, "Молока до продажи", 1, 1, 27, 1);
    private final BooleanSetting autoSell = new BooleanSetting(this, "Авто продажа", true);
    private final ModeSetting sellMode = new ModeSetting(this, "Продажа", "Пачкой", "По одному");
    private final StringSetting searchQuery = new StringSetting(this, "Запрос /ah search", "молоко");
    private final BooleanSetting marketPrice = new BooleanSetting(this, "Цена с рынка", true);
    private final StringSetting underMarket = new StringSetting(this, "Дешевле рынка на", "999", true)
            .setVisible(() -> marketPrice.getValue());
    private final StringSetting fixedPrice = new StringSetting(this, "Своя цена", "100000", true)
            .setVisible(() -> !marketPrice.getValue());
    private final BooleanSetting autoCraft = new BooleanSetting(this, "Крафтить вёдра", true);
    private final BooleanSetting autoStorage = new BooleanSetting(this, "Забирать из хранилища", true);
    private final SliderSetting storageCheckSec = new SliderSetting(this, "Проверять хранилище (сек)", 30, 10, 300, 5)
            .setVisible(() -> autoStorage.getValue());
    private final SliderSetting storagePauseSec = new SliderSetting(this, "Пауза перед забором (сек)", 60, 0, 600, 5)
            .setVisible(() -> autoStorage.getValue());

    private enum Mode { DECIDE, SELL_WAIT, SELL_PREPARE,
            SELLGUI_OPEN, SELLGUI_WAIT, SELLGUI_MOVE, SELLGUI_CONFIRM,
            CRAFT_OPEN, CRAFT_FILL,
            STORAGE_OPEN, STORAGE_NAV, STORAGE_WAIT, STORAGE_COLLECT }

    private Mode mode = Mode.DECIDE;
    private int waitTicks = 0;
    private int cowAimTicks = 0;
    private int tableAimTicks = 0;
    private int milkFailTicks = 0;
    private int noTableTicks = 0;
    private int craftFails = 0;
    private int searchTries = 0;
    private int refreshCount = 0;
    private int prevMilkCount = -1;
    private int soldCount = 0;
    private int craftedCount = 0;
    private long searchDeadline = 0L;
    private long scanHoldUntil = 0L;
    private long marketMinPrice = -1L;
    private long sellPrice = -1L;
    private boolean marketFailWarned = false;
    private long lastResourceWarn = 0L;
    private long sellBlockedUntil = 0L;
    private int sellGuiMoved = 0;
    private int confirmTries = 0;
    private long sellGuiDeadline = 0L;
    private int storageTries = 0;
    private long storageDeadline = 0L;
    private long storageCooldownUntil = 0L;
    private int storagePrevSyncId = -1;
    private int storageCollected = 0;
    private boolean storageHadMilk = false;
    private int storagePages = 0;
    private CowEntity targetCow = null;
    private final Map<Integer, Long> cowBlacklist = new HashMap<>();
    private final Pattern pricePattern = Pattern.compile("(?:Цена|\\$):?\\s*([\\d .,]+)");

    @Override
    public void onEnable() {
        if (mc.player == null || mc.world == null) {
            this.toggle();
            return;
        }
        resetState();

        storageCooldownUntil = System.currentTimeMillis() + storagePauseMs();
        waitTicks = randomTicks(3, 6);
    }

    private long storagePauseMs() {
        return (long) (storagePauseSec.getValue().floatValue() * 1000F);
    }

    @Override
    public void onDisable() {
        if (mc.player != null
                && (mc.currentScreen instanceof GenericContainerScreen || mc.currentScreen instanceof CraftingScreen)) {
            mc.player.closeHandledScreen();
        }
        resetState();
    }

    private void resetState() {
        mode = Mode.DECIDE;
        waitTicks = 0;
        cowAimTicks = 0;
        tableAimTicks = 0;
        milkFailTicks = 0;
        noTableTicks = 0;
        craftFails = 0;
        searchTries = 0;
        refreshCount = 0;
        prevMilkCount = -1;
        soldCount = 0;
        craftedCount = 0;
        searchDeadline = 0L;
        scanHoldUntil = 0L;
        marketMinPrice = -1L;
        sellPrice = -1L;
        lastResourceWarn = 0L;
        sellBlockedUntil = 0L;
        sellGuiMoved = 0;
        confirmTries = 0;
        sellGuiDeadline = 0L;
        storageTries = 0;
        storageDeadline = 0L;
        storageCooldownUntil = 0L;
        storagePrevSyncId = -1;
        storageCollected = 0;
        storageHadMilk = false;
        storagePages = 0;
        targetCow = null;
        cowBlacklist.clear();
    }

    @EventHandler
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.interactionManager == null || mc.world == null) return;
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (mode == Mode.DECIDE) {
            decide();
        } else if (mode == Mode.SELL_WAIT) {
            tickSellWait();
        } else if (mode == Mode.SELL_PREPARE) {
            tickSellPrepare();
        } else if (mode == Mode.SELLGUI_OPEN) {
            tickSellGuiOpen();
        } else if (mode == Mode.SELLGUI_WAIT) {
            tickSellGuiWait();
        } else if (mode == Mode.SELLGUI_MOVE) {
            tickSellGuiMove();
        } else if (mode == Mode.SELLGUI_CONFIRM) {
            tickSellGuiConfirm();
        } else if (mode == Mode.CRAFT_OPEN) {
            tickCraftOpen();
        } else if (mode == Mode.CRAFT_FILL) {
            tickCraftFill();
        } else if (mode == Mode.STORAGE_OPEN) {
            tickStorageOpen();
        } else if (mode == Mode.STORAGE_NAV) {
            tickStorageNav();
        } else if (mode == Mode.STORAGE_WAIT) {
            tickStorageWait();
        } else if (mode == Mode.STORAGE_COLLECT) {
            tickStorageCollect();
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!isEnabled() || mc.player == null || event.isSend()) return;
        if (!(event.getPacket() instanceof GameMessageS2CPacket packet)) return;

        String msg = packet.content().getString().toLowerCase();

        if (msg.contains("не удалось выставить")) {
            sellBlockedUntil = System.currentTimeMillis() + SELL_BLOCK_MS;
            ChatUtils.addChatMessage("§e[AutoMilk] §cАукцион не принял лот (нет свободных слотов?) — пауза продажи на минуту.");
        }
    }

    private void decide() {
        cleanCowBlacklist();

        if (autoStorage.getValue() && System.currentTimeMillis() >= storageCooldownUntil) {
            if (hasFreeInventorySpace()) {
                storageTries = 0;
                storageDeadline = 0L;
                storageCollected = 0;
                storageHadMilk = false;
                storagePages = 0;
                mode = Mode.STORAGE_OPEN;
                waitTicks = randomTicks(1, 3);
                return;
            }
            storageCooldownUntil = System.currentTimeMillis() + 120_000L;
        }

        int milk = countInventory(Items.MILK_BUCKET);
        int buckets = countInventory(Items.BUCKET);
        int iron = countInventory(Items.IRON_INGOT);

        if (autoSell.getValue() && System.currentTimeMillis() >= sellBlockedUntil
                && milk > 0 && (buckets == 0 || milk >= (int) milkToSell.getValue().floatValue())) {
            startSell();
            return;
        }

        if (buckets > 0) {
            tickMilking(milk);
            return;
        }

        if (autoCraft.getValue() && iron >= 3) {
            mode = Mode.CRAFT_OPEN;
            waitTicks = randomTicks(1, 3);
            return;
        }

        long nowMs = System.currentTimeMillis();
        if (nowMs - lastResourceWarn > 300_000L) {
            lastResourceWarn = nowMs;
            ChatUtils.addChatMessage("§e[AutoMilk] §7Продано за сессию: §a" + soldCount
                    + "§7, скрафчено вёдер: §a" + craftedCount
                    + "§7. Закончились вёдра и железо — жду хранилище/железо.");
        }
        waitTicks = randomTicks(60, 120);
    }

    private void tickMilking(int currentMilk) {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            waitTicks = 1;
            return;
        }

        if (prevMilkCount != -1 && currentMilk != prevMilkCount) {
            milkFailTicks = 0;
        }
        prevMilkCount = currentMilk;

        CowEntity cow = nearestCow();
        if (cow == null) {
            cowAimTicks = 0;
            targetCow = null;
            waitTicks = 30;
            return;
        }

        if (targetCow != cow) {
            targetCow = cow;
            cowAimTicks = 0;
            milkFailTicks = 0;
        }

        int bucketSlot = findInventorySlot(Items.BUCKET);
        if (bucketSlot == -1) {
            mode = Mode.DECIDE;
            return;
        }
        moveToHotbar(bucketSlot, 0);
        mc.player.getInventory().setSelectedSlot(0);

        lookAtCow(cow);
        if (cowAimTicks++ < randomTicks(1, 2)) {
            waitTicks = 1;
            return;
        }

        if (!RayTraceUtil.rayTraceEntity(MathHelper.wrapDegrees(mc.player.getYaw()), mc.player.getPitch(), COW_INTERACT_RANGE, cow)) {
            waitTicks = 1;
            return;
        }

        mc.interactionManager.interactEntity(mc.player, cow, Hand.MAIN_HAND);
        cowAimTicks = 0;
        waitTicks = randomTicks(2, 4);

        if (++milkFailTicks > 40) {
            cowBlacklist.put(cow.getId(), System.currentTimeMillis() + 15000L);
            milkFailTicks = 0;
            targetCow = null;
        }
    }

    private void startSell() {
        marketMinPrice = -1L;
        refreshCount = 0;
        searchTries = 0;
        sendSearchCommand();
    }

    private void sendSearchCommand() {
        String query = searchQuery.getValue().trim();
        if (query.isEmpty()) query = "молоко";
        mc.player.networkHandler.sendChatCommand("ah search " + query);
        searchDeadline = System.currentTimeMillis() + SEARCH_DEADLINE_MS;
        mode = Mode.SELL_WAIT;
    }

    private void tickSellWait() {
        long now = System.currentTimeMillis();

        if (mc.currentScreen instanceof GenericContainerScreen screen
                && screen.getScreenHandler() instanceof GenericContainerScreenHandler container) {

            if (now < scanHoldUntil) return;

            long found = scanForMinPrice(container);
            if (found != -1L && (marketMinPrice == -1L || found < marketMinPrice)) {
                marketMinPrice = found;
            }

            if (refreshCount < 2) {
                int refreshSlotId = findRefreshSlot(container);
                if (refreshSlotId != -1) {
                    clickSlot(container.syncId, refreshSlotId, 0, SlotActionType.PICKUP);
                    refreshCount++;
                    scanHoldUntil = System.currentTimeMillis() + SCAN_HOLD_MS;
                    return;
                }
            }
            finishSearch();
            return;
        }

        if (now < searchDeadline) return;

        searchTries++;
        if (searchTries <= 2) {
            sendSearchCommand();
            return;
        }
        finishSearch();
    }

    private void finishSearch() {
        if (mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }

        if (marketPrice.getValue()) {
            if (marketMinPrice <= 0) {
                if (!marketFailWarned) {
                    ChatUtils.addChatMessage("§e[AutoMilk] §cНе удалось найти молоко на рынке — повторю поиск позже.");
                    marketFailWarned = true;
                }
                marketMinPrice = -1L;
                searchTries = 0;
                mode = Mode.DECIDE;
                waitTicks = randomTicks(60, 120);
                return;
            }
            long underbid = parsePrice(underMarket.getValue(), 999L);
            sellPrice = Math.max(1L, marketMinPrice - underbid);
            marketFailWarned = false;
        } else {
            sellPrice = parsePrice(fixedPrice.getValue(), 0);
        }

        if (sellPrice <= 0) {
            ChatUtils.addChatMessage("§e[AutoMilk] §cНе удалось определить цену молока — попробую через минуту.");
            marketMinPrice = -1L;
            searchTries = 0;
            sellBlockedUntil = System.currentTimeMillis() + 60_000L;
            mode = Mode.DECIDE;
            waitTicks = randomTicks(60, 120);
            return;
        }

        if (sellMode.is("Пачкой")) {
            mode = Mode.SELLGUI_OPEN;
        } else {
            mode = Mode.SELL_PREPARE;
        }
        waitTicks = 0;
    }

    private void tickSellPrepare() {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            waitTicks = 1;
            return;
        }

        ItemStack hand = mc.player.getMainHandStack();
        if (hand.getItem() == Items.MILK_BUCKET) {
            mc.player.networkHandler.sendChatCommand("ah sell " + sellPrice);
            soldCount++;

            storageCooldownUntil = System.currentTimeMillis() + storagePauseMs();
            mode = Mode.DECIDE;
            waitTicks = randomTicks(2, 4);
            return;
        }

        int slot = findInventorySlot(Items.MILK_BUCKET);
        if (slot == -1) {
            mode = Mode.DECIDE;
            waitTicks = 1;
            return;
        }
        moveToHotbar(slot, 0);
        mc.player.getInventory().setSelectedSlot(0);
        waitTicks = 1;
    }

    private void tickSellGuiOpen() {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            waitTicks = 1;
            return;
        }
        mc.player.networkHandler.sendChatCommand("ah sellgui " + sellPrice);
        sellGuiMoved = 0;
        confirmTries = 0;
        sellGuiDeadline = System.currentTimeMillis() + 6000L;
        mode = Mode.SELLGUI_WAIT;
        waitTicks = randomTicks(1, 2);
    }

    private void tickSellGuiWait() {
        if (mc.currentScreen instanceof GenericContainerScreen
                && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
            mode = Mode.SELLGUI_MOVE;
            waitTicks = 1;
            return;
        }
        if (System.currentTimeMillis() >= sellGuiDeadline) {
            ChatUtils.addChatMessage("§e[AutoMilk] §7sellgui не открылся — продаю по одному.");
            mode = Mode.SELL_PREPARE;
            waitTicks = randomTicks(2, 4);
        }
    }

    private void tickSellGuiMove() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler container)) {
            mode = Mode.DECIDE;
            waitTicks = randomTicks(20, 40);
            return;
        }
        int slotId = findPlayerMilkHandlerSlot(container);
        if (slotId == -1) {
            if (sellGuiMoved == 0) {

                ChatUtils.addChatMessage("§e[AutoMilk] §7В sellgui нечего класть — закрываю.");
                mc.player.closeHandledScreen();
                mode = Mode.DECIDE;
                waitTicks = randomTicks(20, 40);
                return;
            }
            mode = Mode.SELLGUI_CONFIRM;
            waitTicks = 1;
            return;
        }
        clickSlot(container.syncId, slotId, 0, SlotActionType.QUICK_MOVE);
        sellGuiMoved++;
        waitTicks = randomTicks(1, 2);
    }

    private void tickSellGuiConfirm() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler container)) {
            finishSellGui();
            return;
        }
        int confirm = findConfirmSlot(container);
        if (confirm == -1) {
            confirmTries++;
            if (confirmTries > 8) {
                ChatUtils.addChatMessage("§e[AutoMilk] §cКнопка подтверждения не найдена — закрываю.");
                mc.player.closeHandledScreen();
                mode = Mode.DECIDE;
                waitTicks = randomTicks(20, 40);
                return;
            }
            waitTicks = 1;
            return;
        }
        clickSlot(container.syncId, confirm, 0, SlotActionType.PICKUP);
        soldCount += sellGuiMoved;
        ChatUtils.addChatMessage("§e[AutoMilk] §7Выставил пачкой: §a" + sellGuiMoved
                + "§7 шт. по §a" + sellPrice);
        finishSellGui();
    }

    private void finishSellGui() {
        if (mc.currentScreen != null && mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        sellGuiMoved = 0;
        confirmTries = 0;

        storageCooldownUntil = System.currentTimeMillis() + storagePauseMs();
        mode = Mode.DECIDE;
        waitTicks = randomTicks(10, 20);
    }

    private int findPlayerMilkHandlerSlot(GenericContainerScreenHandler container) {
        for (Slot slot : container.slots) {
            if (!(slot.inventory instanceof PlayerInventory)) continue;
            if (slot.getIndex() >= 36) continue;
            if (slot.getStack().getItem() == Items.MILK_BUCKET) {
                return slot.id;
            }
        }
        return -1;
    }

    private int findConfirmSlot(GenericContainerScreenHandler container) {
        for (int i = 0; i < container.slots.size(); i++) {
            Slot slot = container.slots.get(i);
            if (slot.inventory instanceof PlayerInventory) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;
            String lower = stack.getName().getString().toLowerCase(Locale.ROOT);
            if (lower.contains("выстав") || lower.contains("продать") || lower.contains("подтверд")
                    || lower.contains("confirm") || lower.contains("sell")) {
                return slot.id;
            }
        }
        return -1;
    }

    private void tickStorageOpen() {
        long now = System.currentTimeMillis();

        if (mc.currentScreen instanceof GenericContainerScreen screen
                && screen.getScreenHandler() instanceof GenericContainerScreenHandler container) {
            storagePrevSyncId = container.syncId;
            storageDeadline = now + SEARCH_DEADLINE_MS;
            mode = Mode.STORAGE_NAV;
            waitTicks = randomTicks(1, 3);
            return;
        }

        if (now < storageDeadline) return;

        if (++storageTries > 3) {
            postponeStorage("§e[AutoMilk] §cНе смог открыть аукцион для хранилища — попробую позже.");
            return;
        }
        mc.player.networkHandler.sendChatCommand("ah");
        storageDeadline = now + SEARCH_DEADLINE_MS;
    }

    private void tickStorageNav() {
        long now = System.currentTimeMillis();

        if (!(mc.currentScreen instanceof GenericContainerScreen screen)
                || !(screen.getScreenHandler() instanceof GenericContainerScreenHandler container)) {
            if (now < storageDeadline) return;
            postponeStorage(null);
            return;
        }
        if (now < scanHoldUntil) return;

        int buttonSlot = findTopSlotByName(container, "хранилищ");
        if (buttonSlot != -1) {
            storagePrevSyncId = container.syncId;
            clickSlot(container.syncId, buttonSlot, 0, SlotActionType.PICKUP);
            storageDeadline = now + SEARCH_DEADLINE_MS;
            mode = Mode.STORAGE_WAIT;
            return;
        }

        if (screen.getTitle().getString().toLowerCase().contains("хранилищ")) {
            mode = Mode.STORAGE_COLLECT;
            scanHoldUntil = System.currentTimeMillis() + SCAN_HOLD_MS;
            return;
        }

        postponeStorage("§e[AutoMilk] §cКнопка хранилища не найдена на аукционе.");
    }

    private void tickStorageWait() {
        long now = System.currentTimeMillis();

        if (mc.currentScreen instanceof GenericContainerScreen screen
                && screen.getScreenHandler() instanceof GenericContainerScreenHandler container
                && (container.syncId != storagePrevSyncId
                    || screen.getTitle().getString().toLowerCase().contains("хранилищ"))) {
            mode = Mode.STORAGE_COLLECT;
            scanHoldUntil = now + SCAN_HOLD_MS;
            waitTicks = 0;
            return;
        }

        if (now < storageDeadline) return;
        postponeStorage("§e[AutoMilk] §cХранилище не открылось — попробую позже.");
    }

    private void tickStorageCollect() {
        long now = System.currentTimeMillis();

        if (!(mc.currentScreen instanceof GenericContainerScreen screen)
                || !(screen.getScreenHandler() instanceof GenericContainerScreenHandler container)
                || !screen.getTitle().getString().toLowerCase().contains("хранилищ")) {
            finishStorage();
            return;
        }
        if (now < scanHoldUntil || waitTicks > 0) {
            if (waitTicks > 0) waitTicks--;
            return;
        }

        int topSlots = container.slots.size() - 36;
        for (int i = 0; i < topSlots; ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            if (slot.getStack().getItem() != Items.MILK_BUCKET) continue;

            clickSlot(container.syncId, i, 0, SlotActionType.QUICK_MOVE);
            storageCollected++;
            storageHadMilk = true;
            scanHoldUntil = now + 250L;
            waitTicks = randomTicks(1, 2);
            return;
        }

        if (storageHadMilk && storagePages < 5) {
            int nextSlot = findTopSlotByName(container, "вперед");
            if (nextSlot != -1) {
                storagePrevSyncId = container.syncId;
                clickSlot(container.syncId, nextSlot, 0, SlotActionType.PICKUP);
                storagePages++;
                scanHoldUntil = now + 400L;
                waitTicks = randomTicks(1, 2);
                return;
            }
        }

        finishStorage();
    }

    private void finishStorage() {
        if (mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }
        if (storageCollected > 0) {
            ChatUtils.addChatMessage("§e[AutoMilk] §7Забрал из хранилища молока: §a" + storageCollected
                    + "§7 — продам по цене рынка.");
        }
        storageCooldownUntil =
                System.currentTimeMillis() + (long) (storageCheckSec.getValue() * 1000F);
        storageCollected = 0;
        mode = Mode.DECIDE;
        waitTicks = randomTicks(10, 20);
    }

    private void postponeStorage(String message) {
        if (mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }
        if (message != null) {
            ChatUtils.addChatMessage(message);
        }
        storageCooldownUntil = System.currentTimeMillis() + 60_000L;
        mode = Mode.DECIDE;
        waitTicks = randomTicks(20, 40);
    }

    private boolean hasFreeInventorySpace() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) return true;
        }
        return false;
    }

    private int findTopSlotByName(GenericContainerScreenHandler container, String needle) {
        int topSlots = container.slots.size() - 36;
        for (int i = 0; i < topSlots; ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            if (slot.getStack().getName().getString().toLowerCase().contains(needle)) return i;
        }
        return -1;
    }

    private boolean isServiceItem(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase().trim();
        if (name.isEmpty()) return true;
        return name.contains("обновить") || name.contains("назад") || name.contains("вперед")
                || name.contains("страниц") || name.contains("информац") || name.contains("баланс")
                || name.contains("хранилищ") || name.contains("поиск") || name.contains("категор")
                || name.contains("меню") || name.contains("закрыть") || name.contains("продать")
                || name.contains("мои лоты") || name.contains("настройки") || name.contains("фильтр");
    }

    private void tickCraftOpen() {
        if (mc.currentScreen instanceof CraftingScreen) {
            mode = Mode.CRAFT_FILL;
            tableAimTicks = 0;
            waitTicks = randomTicks(1, 3);
            return;
        }

        BlockHitResult hit = mc.crosshairTarget instanceof BlockHitResult blockHit
                && mc.world.getBlockState(blockHit.getBlockPos()).isOf(Blocks.CRAFTING_TABLE)
                ? blockHit
                : null;
        BlockPos table = hit != null ? hit.getBlockPos() : findNearbyCraftingTable();
        if (table == null) {
            tableAimTicks = 0;
            if (++noTableTicks > 50) {
                ChatUtils.addChatMessage("§e[AutoMilk] §cРядом нет верстака — поставь и включи заново.");
                setEnabled(false);
                return;
            }
            waitTicks = 20;
            return;
        }
        noTableTicks = 0;

        lookAtBlock(table);
        if (hit == null && tableAimTicks++ < randomTicks(1, 2)) {
            waitTicks = 1;
            return;
        }
        if (hit == null) {
            Vec3d hitVec = new Vec3d(table.getX() + 0.5, table.getY() + 1.0, table.getZ() + 0.5);
            hit = new BlockHitResult(hitVec, Direction.UP, table, false);
        }
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        tableAimTicks = 0;
        waitTicks = randomTicks(2, 4);
    }

    private void tickCraftFill() {
        if (!(mc.currentScreen instanceof CraftingScreen)
                || !(mc.player.currentScreenHandler instanceof CraftingScreenHandler handler)) {
            mode = Mode.CRAFT_OPEN;
            waitTicks = randomTicks(2, 4);
            return;
        }

        ItemStack result = handler.getSlot(0).getStack();
        if (!result.isEmpty() && result.getItem() == Items.BUCKET) {
            clickSlot(handler.syncId, 0, 0, SlotActionType.QUICK_MOVE);
            craftedCount++;
            craftFails = 0;
            waitTicks = randomTicks(1, 3);
            return;
        }

        if (countInventory(Items.IRON_INGOT) < 3) {
            clearCraftGrid(handler);
            mode = Mode.DECIDE;
            waitTicks = randomTicks(2, 4);
            return;
        }

        if (placeRecipe(handler)) {
            waitTicks = 1;
            return;
        }

        if (++craftFails >= 3) {
            clearCraftGrid(handler);
            ChatUtils.addChatMessage("§e[AutoMilk] §cНе удалось положить железо в верстак — выключаюсь.");
            setEnabled(false);
            return;
        }
        clearCraftGrid(handler);
        waitTicks = randomTicks(2, 4);
    }

    private boolean placeRecipe(CraftingScreenHandler handler) {
        if (!putSlot(handler, 1, Items.IRON_INGOT)) return false;
        if (!putSlot(handler, 3, Items.IRON_INGOT)) return false;
        return putSlot(handler, 5, Items.IRON_INGOT);
    }

    private boolean putSlot(CraftingScreenHandler handler, int craftSlot, Item item) {
        ItemStack current = handler.getSlot(craftSlot).getStack();
        if (current.getItem() == item) return true;
        if (!current.isEmpty()) return false;

        int invSlot = findInventorySlot(item);
        if (invSlot == -1) return false;

        int screenSlot = craftingPlayerSlot(invSlot);
        clickSlot(handler.syncId, screenSlot, 0, SlotActionType.PICKUP);
        clickSlot(handler.syncId, craftSlot, 1, SlotActionType.PICKUP);
        clickSlot(handler.syncId, screenSlot, 0, SlotActionType.PICKUP);
        return true;
    }

    private void clearCraftGrid(CraftingScreenHandler handler) {
        for (int i = 1; i <= 9; i++) {
            if (!handler.getSlot(i).getStack().isEmpty()) {
                clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE);
            }
        }
    }

    private long scanForMinPrice(GenericContainerScreenHandler container) {
        String query = searchQuery.getValue().trim().toLowerCase();
        if (query.isEmpty()) query = "молок";

        long min = -1L;
        for (int i = 0; i < 54 && i < container.slots.size(); ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();

            String name = stack.getName().getString();
            if (name.contains("Обновить") || name.contains("Сложить") || name.contains("Взять") ||
                    name.contains("Выбросить") || name.contains("Назад") || name.contains("Вперед")) continue;

            if (stack.getItem() != Items.MILK_BUCKET && !name.toLowerCase().contains(query)) continue;

            List<Text> lore = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            int stackCount = Math.max(1, stack.getCount());
            for (Text text : lore) {
                String line = text.getString();
                if (!line.contains("Нажмите, чтобы купить") && !line.contains("Цена") &&
                        !line.contains("$") && !line.contains("Стоимость") && !line.contains("руб"))
                    continue;

                long totalPrice = parsePriceFromString(line);
                if (totalPrice == -1L) continue;

                long perUnitPrice = Math.round((double) totalPrice / (double) stackCount);
                if (min != -1L && perUnitPrice >= min) continue;
                min = perUnitPrice;
            }
        }
        return min;
    }

    private int findRefreshSlot(GenericContainerScreenHandler container) {
        int end = Math.min(54, container.slots.size());
        for (int i = 45; i < end; ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            if (slot.getStack().getName().getString().toLowerCase().contains("обновить")) return i;
        }
        return -1;
    }

    private long parsePriceFromString(String text) {
        String clean = text.replaceAll("[\\s.,](?=\\d{3}\\b)", "");
        Matcher matcher = pricePattern.matcher(clean);
        if (matcher.find()) {
            try {
                String val = matcher.group(1).replaceAll("[\\s.,]", "");
                return Long.parseLong(val);
            } catch (NumberFormatException ignored) {
            }
        }
        String digitsOnly = text.replaceAll("[^\\d]", "");
        if (!digitsOnly.isEmpty()) {
            try {
                return Long.parseLong(digitsOnly);
            } catch (NumberFormatException ignored) {
            }
        }
        return -1L;
    }

    private long parsePrice(String value, long fallback) {
        String digits = value == null ? "" : value.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return fallback;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private BlockPos findNearbyCraftingTable() {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        for (int y = -2; y <= 2; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos pos = origin.add(x, y, z);
                    if (!mc.world.getBlockState(pos).isOf(Blocks.CRAFTING_TABLE)) continue;
                    double distance = mc.player.squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private CowEntity nearestCow() {
        CowEntity best = null;
        double bestDistance = searchRange.getValue() * searchRange.getValue();
        long now = System.currentTimeMillis();

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof CowEntity cow)) continue;
            if (!cow.isAlive()) continue;
            Long banUntil = cowBlacklist.get(cow.getId());
            if (banUntil != null && banUntil > now) continue;
            double distance = cow.squaredDistanceTo(mc.player);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = cow;
            }
        }
        return best;
    }

    private void cleanCowBlacklist() {
        long now = System.currentTimeMillis();
        cowBlacklist.values().removeIf(until -> until <= now);
    }

    private int countInventory(Item item) {
        int count = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() == item) count += stack.getCount();
        }
        return count;
    }

    private int findInventorySlot(Item item) {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).getItem() == item) return i;
        }
        return -1;
    }

    private void moveToHotbar(int inventorySlot, int hotbarSlot) {
        if (inventorySlot == hotbarSlot) return;
        int screenSlot = inventorySlot < 9 ? inventorySlot + 36 : inventorySlot;
        clickSlot(mc.player.currentScreenHandler.syncId, screenSlot, hotbarSlot, SlotActionType.SWAP);
    }

    private int craftingPlayerSlot(int inventorySlot) {
        return inventorySlot < 9 ? inventorySlot + 37 : inventorySlot + 1;
    }

    private void clickSlot(int syncId, int slot, int button, SlotActionType actionType) {
        mc.interactionManager.clickSlot(syncId, slot, button, actionType, mc.player);
    }

    private void lookAtCow(CowEntity cow) {
        Vec3d target = new Vec3d(cow.getX(), cow.getY(), cow.getZ()).add(
                randomDouble(-0.18, 0.18),
                MathHelper.clamp(cow.getHeight() * randomDouble(0.45, 0.78), 0.45, 1.35),
                randomDouble(-0.18, 0.18)
        );
        updateRotationTo(target);
    }

    private void lookAtBlock(BlockPos pos) {
        Vec3d target = Vec3d.ofCenter(pos).add(randomDouble(-0.12, 0.12), randomDouble(-0.08, 0.10), randomDouble(-0.12, 0.12));
        updateRotationTo(target);
    }

    private void updateRotationTo(Vec3d target) {
        Vec3d eyes = mc.player.getEyePos();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(dy, horizontal)), -90.0, 90.0);

        float factor = randomFloat(0.58F, 0.82F);
        Rotation rotation = new Rotation(
                MathHelper.wrapDegrees(mc.player.getYaw() + MathHelper.wrapDegrees(yaw - mc.player.getYaw()) * factor),
                MathHelper.clamp(mc.player.getPitch() + (pitch - mc.player.getPitch()) * factor, -90.0F, 90.0F)
        );
        RotationProcess.update(rotation, randomFloat(13.0F, 24.0F), randomFloat(11.0F, 21.0F), randomTicks(1, 2), 2);
    }

    private int randomTicks(int min, int max) {
        if (max <= min) return min;
        return min + (int) Math.floor(Math.random() * (max - min + 1));
    }

    private float randomFloat(float min, float max) {
        return min + (float) Math.random() * (max - min);
    }

    private double randomDouble(double min, double max) {
        return min + Math.random() * (max - min);
    }
}
