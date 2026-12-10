package dev.wtfpolar.autobuy.logic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;
import dev.wtfpolar.autobuy.BuyConfig;
import dev.wtfpolar.autobuy.items.BuyItems;

import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AnLogic {
    private static boolean enabled;
    private static boolean sellPaused;
    private static final List<Integer> anarchyList = new ArrayList<>();
    private static int currentIndex;
    private static long lastAnarchySwitchTime;
    private static long nextAnarchySwitchDelay;
    private static long loginTime;
    private static boolean commandSent;
    private static boolean joinedAnarchy;
    private static final JsonObject parsedPrices = new JsonObject();
    private static long lastActionTime;
    private static long currentDelay;
    private static final Pattern pricePattern = Pattern.compile("(?:Цена|\\$):?\\s*([\\d .,]+)");
    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private static final List<PlayerLogic.PurchaseRecord> purchaseHistory = new ArrayList<>();
    private static final int CONTAINER_SIZE = 54;
    private static final int ROW_SIZE = 9;
    private static boolean waitingForPurchaseConfirmation;
    private static PlayerLogic.PendingPurchase pendingPurchase;
    private static long purchaseClickTime;
    private static int initialItemCount;
    private static boolean isSwitchingAnarchy;
    private static long lastAuctionRestartTime;
    private static long topEmptySince;
    private static final long TOP_EMPTY_LAG_MS = 20000L;
    private static final java.util.ArrayDeque<Long> recentPurchaseTimes = new java.util.ArrayDeque<>();
    private static long humanBreakUntil;
    private static int actionsSinceHumanPause;
    private static final int MAX_PURCHASES_PER_MINUTE = 10;
    private static final Set<Integer> clickedAuctionSlots = new HashSet<>();
    private static long lastRefreshTime;
    private static long lastInventoryUpdateAt;
    private static final ArrayDeque<BuyItems.BuyItem> priceParseQueue = new ArrayDeque<>();
    private static BuyItems.BuyItem parsingItem;
    private static long parserCommandAt;
    private static long lastParseCompletedAt;
    private static final ArrayDeque<PlayerLogic.PendingPurchase> saleQueue = new ArrayDeque<>();
    private static PlayerLogic.PendingPurchase selling;
    private static int saleStage;
    private static long saleStageAt;
    private static int originalHotbarSlot = -1;
    private static volatile boolean listingConfirmed;

    static {
        enabled = false;
        sellPaused = false;
        currentIndex = 0;
        lastAnarchySwitchTime = 0L;
        nextAnarchySwitchDelay = 60000L;
        loginTime = 0L;
        commandSent = false;
        joinedAnarchy = false;
        lastActionTime = 0L;
        currentDelay = 200L;
        waitingForPurchaseConfirmation = false;
        pendingPurchase = null;
        purchaseClickTime = 0L;
        initialItemCount = 0;
        isSwitchingAnarchy = false;
        lastAuctionRestartTime = 0L;

        for (int i = 210; i <= 228; ++i) {
            anarchyList.add(i);
        }
        for (int i = 301; i <= 315; ++i) {
            anarchyList.add(i);
        }

        PlayerLogic.loadHistoryFromDisk(purchaseHistory);
    }

    public static boolean isSellPaused() {
        return sellPaused;
    }

    public static void setSellPaused(boolean paused) {
        sellPaused = paused;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static List<PlayerLogic.PurchaseRecord> getHistory() {
        return Collections.unmodifiableList(purchaseHistory);
    }

    public static void toggle() {
        enabled = !enabled;
        if (enabled) {
            currentIndex = 0;
            commandSent = false;
            joinedAnarchy = false;
            lastAnarchySwitchTime = 0L;
            lastAuctionRestartTime = System.currentTimeMillis();
            currentDelay = getRandomDelay();
            topEmptySince = 0L;
            clickedAuctionSlots.clear();
            lastRefreshTime = 0L;
            priceParseQueue.clear();
            parsingItem = null;
            lastParseCompletedAt = 0L;
            saleQueue.clear();
            selling = null;
            saleStage = 0;
            loadPrices();
        }
        else {
            clickedAuctionSlots.clear();
            waitingForPurchaseConfirmation = false;
            pendingPurchase = null;
            priceParseQueue.clear();
            parsingItem = null;
            saleQueue.clear();
            selling = null;
            saleStage = 0;
        }
    }

    public static void onChatMessage(String message) {
        if (saleStage == 2 && message.toLowerCase(java.util.Locale.ROOT).contains("выставлен на продажу")) listingConfirmed = true;
    }

    public static void update() {
        if (!enabled) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        if (sellPaused) {
            return;
        }
        long now = System.currentTimeMillis();

        if (now < humanBreakUntil) {
            return;
        }

        if (waitingForPurchaseConfirmation && pendingPurchase != null) {
            if (now - purchaseClickTime >= 700L) {
                int currentCount = PlayerLogic.countItemsInInventory(mc.player.getInventory(), pendingPurchase.displayName);
                if (currentCount > initialItemCount) {
                    PlayerLogic.recordPurchase(pendingPurchase.itemId, pendingPurchase.quantity, pendingPurchase.unitPrice, purchaseHistory);
                    if (BuyConfig.isAutoSell()) saleQueue.addLast(pendingPurchase);
                }
                waitingForPurchaseConfirmation = false;
                pendingPurchase = null;
                lastActionTime = now;
                currentDelay = getRandomDelay();
            }
            return;
        }

        if (lastAnarchySwitchTime == 0L || now - lastAnarchySwitchTime >= nextAnarchySwitchDelay) {
            nextAnarchySwitchDelay = ThreadLocalRandom.current().nextLong(58000L, 70001L);
            isSwitchingAnarchy = true;
            switchNextAnarchy(mc);
            return;
        }

        if (joinedAnarchy && !commandSent && now - loginTime >= 11000L) {
            openAuction(mc);
            commandSent = true;
            isSwitchingAnarchy = false;
            lastAuctionRestartTime = now;
            lastActionTime = now;
            currentDelay = getRandomDelay();
            return;
        }

        if (!BuyConfig.isAutoSell() && selling != null) finishSale(mc);
        if (commandSent && BuyConfig.isAutoSell() && updateSale(mc, now)) return;
        if (commandSent && BuyConfig.isAutoParser() && updatePriceParser(mc, now)) return;

        if (commandSent && (mc.currentScreen == null || !(mc.currentScreen instanceof GenericContainerScreen))) {
            if (now - lastActionTime >= 1500L) {
                openAuction(mc);
                lastActionTime = now;
            }
            return;
        }

        if (commandSent && mc.currentScreen instanceof GenericContainerScreen) {
            if (now - lastAuctionRestartTime >= 20000L) {
                mc.player.closeHandledScreen();
                lastAuctionRestartTime = now;
                lastActionTime = now + 500L;
                return;
            }
            GenericContainerScreen screen = (GenericContainerScreen) mc.currentScreen;
            if (screen.getScreenHandler() instanceof GenericContainerScreenHandler container) {

                boolean topHasItems = false;
                int topLimit = Math.max(0, container.slots.size() - 36);
                for (int i = 0; i < topLimit && i < container.slots.size(); ++i) {
                    Slot s = container.getSlot(i);
                    if (s != null && s.hasStack()) {
                        topHasItems = true;
                        break;
                    }
                }
                if (!topHasItems) {
                    if (topEmptySince == 0L) {
                        topEmptySince = now;
                    } else if (now - topEmptySince >= TOP_EMPTY_LAG_MS) {
                        topEmptySince = 0L;
                        lastAuctionRestartTime = now;
                        isSwitchingAnarchy = true;
                        switchNextAnarchy(mc);
                        return;
                    }
                } else {
                    topEmptySince = 0L;
                }

                if (now - lastActionTime >= currentDelay) {
                    if (++actionsSinceHumanPause >= 18 && ThreadLocalRandom.current().nextInt(100) < 30) {
                        actionsSinceHumanPause = 0;
                        humanBreakUntil = now + ThreadLocalRandom.current().nextLong(4000L, 9000L);
                        return;
                    }
                    boolean itemBought = processContainerItems(mc, screen, container);
                    if (!itemBought && !waitingForPurchaseConfirmation) {
                        int refreshSlot = findRefreshSlot(container);
                        if (refreshSlot != -1 && now - lastRefreshTime >= 400L) {
                            clickSlot(mc, screen, refreshSlot, 0, SlotActionType.PICKUP);
                            clickedAuctionSlots.clear();
                            lastRefreshTime = now;
                        }
                    }
                    lastActionTime = now;
                    currentDelay = getRandomDelay();
                }
            }
        }
    }

    private static boolean updateSale(MinecraftClient mc, long now) {
        if (selling == null && !saleQueue.isEmpty()) {
            selling = saleQueue.pollFirst();
            saleStage = 0;
            saleStageAt = now;
        }
        if (selling == null) return false;
        BuyItems.BuyItem definition = BuyItems.getById(selling.itemId);
        if (definition == null || now - saleStageAt > 5000L) {
            finishSale(mc);
            return true;
        }
        if (saleStage == 0) {
            if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
                mc.player.closeHandledScreen();
                saleStageAt = now;
                return true;
            }
            originalHotbarSlot = mc.player.getInventory().getSelectedSlot();
            int destination = originalHotbarSlot;
            for (Slot slot : mc.player.playerScreenHandler.slots) {
                if (slot.inventory != mc.player.getInventory() || !slot.hasStack()) continue;
                ItemStack stack = slot.getStack();
                if (stack.getItem() != definition.getItem() || stack.getCount() != selling.quantity) continue;
                if (!normalizeName(stack.getName().getString()).contains(normalizeName(definition.getDisplayName()))) continue;
                if (slot.getIndex() < 9) mc.player.getInventory().setSelectedSlot(slot.getIndex());
                else mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot.id, destination, SlotActionType.SWAP, mc.player);
                saleStage = 1;
                saleStageAt = now;
                return true;
            }
            finishSale(mc);
            return true;
        }
        if (saleStage == 1 && now - saleStageAt >= 200L) {
            ItemStack held = mc.player.getMainHandStack();
            if (held.isEmpty() || held.getItem() != definition.getItem() || held.getCount() != selling.quantity) {
                finishSale(mc);
                return true;
            }
            long unit = BuyConfig.getSellPrice(selling.itemId);
            if (unit <= 0) unit = Math.max(1, Math.round(selling.unitPrice * BuyConfig.getSellPercentage() / 100.0));
            long total = unit * held.getCount();
            if (total <= 0 || total > 10_000_000L) {
                finishSale(mc);
                return true;
            }
            listingConfirmed = false;
            mc.player.networkHandler.sendChatCommand("ah sell " + total);
            saleStage = 2;
            saleStageAt = now;
            return true;
        }
        if (saleStage == 2) {
            if (listingConfirmed || now - saleStageAt > 3000L) finishSale(mc);
            return true;
        }
        return true;
    }

    private static void finishSale(MinecraftClient mc) {
        if (mc.player != null && originalHotbarSlot >= 0) mc.player.getInventory().setSelectedSlot(originalHotbarSlot);
        selling = null;
        saleStage = 0;
        originalHotbarSlot = -1;
        listingConfirmed = false;
        lastActionTime = System.currentTimeMillis();
    }

    private static boolean updatePriceParser(MinecraftClient mc, long now) {
        long interval = BuyConfig.getReparseMinutes() * 60_000L;
        if (parsingItem == null && priceParseQueue.isEmpty()
                && (lastParseCompletedAt == 0 || (interval > 0 && now - lastParseCompletedAt >= interval))) {
            for (BuyItems.BuyItem item : BuyItems.getItems()) {
                if (BuyConfig.isEnabled(item.getId())) priceParseQueue.addLast(item);
            }
            if (priceParseQueue.isEmpty()) {
                lastParseCompletedAt = now;
                return false;
            }
        }
        if (parsingItem == null) {
            parsingItem = priceParseQueue.pollFirst();
            if (parsingItem == null) return false;
            mc.player.networkHandler.sendChatCommand("ah search " + parsingItem.getAhSearchQuery());
            parserCommandAt = now;
            return true;
        }
        if (now - parserCommandAt < 600L) return true;
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)
                || !(screen.getScreenHandler() instanceof GenericContainerScreenHandler container)) {
            if (now - parserCommandAt > 2500L) parsingItem = null;
            return true;
        }
        long cheapestUnitPrice = Long.MAX_VALUE;
        for (int slot = 0; slot < Math.min(45, container.slots.size() - 36); slot++) {
            ItemStack stack = container.getSlot(slot).getStack();
            if (stack.isEmpty() || stack.getItem() != parsingItem.getItem()) continue;
            if (!normalizeName(stack.getName().getString()).contains(normalizeName(parsingItem.getDisplayName()))) continue;
            List<Text> tooltip = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (!ItemAuthenticity.passesCheck(parsingItem, tooltip)) continue;
            for (Text line : tooltip) {
                String text = line.getString();
                if (!text.contains("Цена") && !text.contains("$") && !text.contains("Нажмите, чтобы купить")) continue;
                long total = parsePriceFromString(text);
                if (total > 0) cheapestUnitPrice = Math.min(cheapestUnitPrice, total / Math.max(1, stack.getCount()));
            }
        }
        if (cheapestUnitPrice == Long.MAX_VALUE && now - parserCommandAt < 2500L) return true;
        if (cheapestUnitPrice < Long.MAX_VALUE) {
            BuyConfig.setPrice(parsingItem.getId(), Math.max(1L, Math.round(cheapestUnitPrice * BuyConfig.getBuyPercentage() / 100.0)));
            BuyConfig.setSellPrice(parsingItem.getId(), Math.max(1L, Math.round(cheapestUnitPrice * BuyConfig.getSellPercentage() / 100.0)));
        }
        parsingItem = null;
        parserCommandAt = now;
        if (priceParseQueue.isEmpty()) {
            lastParseCompletedAt = now;
            mc.player.networkHandler.sendChatCommand("ah");
            commandSent = true;
        }
        return true;
    }

    public static void openAuction(MinecraftClient mc) {
        if (mc.player == null) {
            return;
        }
        mc.player.networkHandler.sendChatCommand("ah");
    }

    private static void switchNextAnarchy(MinecraftClient mc) {
        if (anarchyList.isEmpty()) {
            return;
        }
        int nextAnarchy = anarchyList.get(currentIndex);
        currentIndex = (currentIndex + 1) % anarchyList.size();
        lastAnarchySwitchTime = System.currentTimeMillis();
        joinedAnarchy = false;
        commandSent = false;
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.networkHandler.sendChatCommand("an" + nextAnarchy);
                loginTime = System.currentTimeMillis();
                joinedAnarchy = true;
            }
        });
    }

    private static long getRandomDelay() {

        return switch (BuyConfig.getScanSpeed()) {
            case 0 -> 800L;
            case 1 -> 400L;
            default -> 120L;
        };
    }

    public static String normalizeName(String raw) {
        return ItemAuthenticity.normalizeName(raw);
    }

    public static long resolveMaxAllowedPrice(String itemId) {
        long configured = BuyConfig.getPrice(itemId);
        if (configured > 0L) {
            return configured;
        }
        if (parsedPrices.has(itemId)) {
            long fileValue = parsedPrices.get(itemId).getAsLong();
            if (fileValue > 0L) {
                return fileValue;
            }
        }
        return -1L;
    }

    public static long getPlayerCoins() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return -1L;
        }
        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective sidebarObjective = scoreboard.getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
        if (sidebarObjective == null) {
            return -1L;
        }
        for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(sidebarObjective)) {
            String scoreName = entry.owner();
            Team team = scoreboard.getScoreHolderTeam(scoreName);
            String prefix = team != null ? team.getPrefix().getString() : "";
            String suffix = team != null ? team.getSuffix().getString() : "";
            String fullLine = prefix + scoreName + suffix;
            String cleanName = fullLine.replaceAll("(?i)§[0-9a-fk-orx]", "").trim();
            if (!cleanName.contains("Монет:")) continue;
            String coinsStr = cleanName.substring(cleanName.indexOf("Монет:") + 6).replaceAll("[^0-9]", "");
            if (coinsStr.isEmpty()) continue;
            try {
                return Long.parseLong(coinsStr);
            } catch (NumberFormatException ignored) {
            }
        }
        return -1L;
    }

    private static boolean processContainerItems(MinecraftClient mc, GenericContainerScreen screen, GenericContainerScreenHandler container) {
        if (waitingForPurchaseConfirmation) {
            return false;
        }
        long playerCoins = getPlayerCoins();
        int cheapestSlot = -1;
        long cheapestPrice = Long.MAX_VALUE;
        PlayerLogic.PendingPurchase cheapestPurchase = null;
        for (int i = 0; i < Math.min(45, container.slots.size() - 36); ++i) {
            if (clickedAuctionSlots.contains(i)) continue;
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            String registryPath = Registries.ITEM.getId(stack.getItem()).getPath();
            if (registryPath.contains("shulker_box")) continue;
            String name = stack.getName().getString();
            if (name.contains("Обновить") || name.contains("Сложить") || name.contains("Взять") ||
                name.contains("Выбросить") || name.contains("Назад") || name.contains("Вперед")) continue;

            String normalizedName = normalizeName(name);
            BuyItems.BuyItem matchedItem = null;
            int bestMatchLength = -1;

            for (BuyItems.BuyItem item : BuyItems.getItems()) {
                if (item.getItem() != stack.getItem()) continue;
                String itemNameNorm = normalizeName(item.getDisplayName());
                if (itemNameNorm.isEmpty() || !normalizedName.contains(itemNameNorm)) continue;
                if (itemNameNorm.length() <= bestMatchLength) continue;
                matchedItem = item;
                bestMatchLength = itemNameNorm.length();
            }

            if (matchedItem == null) continue;
            if (matchedItem.getAuthCheck() == BuyItems.AuthCheck.STARRED_HEADER && !name.contains("★")) continue;

            String itemId = matchedItem.getId();
            if (!BuyConfig.isEnabled(itemId)) continue;

            long maxAllowedPrice = resolveMaxAllowedPrice(itemId);
            if (maxAllowedPrice <= 0L) continue;

            List<Text> lore = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (!ItemAuthenticity.passesCheck(matchedItem, lore)) continue;
            if (stack.isDamageable()) {
                int durability = (int) Math.round(100.0 * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage());
                if (durability < BuyConfig.getMinimumDurability()) continue;
            }

            int stackCount = Math.max(1, stack.getCount());
            for (Text text : lore) {
                String line = text.getString();
                if (!line.contains("Нажмите, чтобы купить") && !line.contains("Цена") && !line.contains("$"))
                    continue;

                long totalPrice = parsePriceFromString(line);
                if (totalPrice == -1L) continue;
                if (playerCoins != -1L && totalPrice > playerCoins) continue;

                long perUnitPrice = (totalPrice + (long) stackCount - 1L) / (long) stackCount;
                if (perUnitPrice > maxAllowedPrice) continue;

                if (totalPrice < cheapestPrice) {
                    cheapestSlot = i;
                    cheapestPrice = totalPrice;
                    cheapestPurchase = new PlayerLogic.PendingPurchase(itemId, matchedItem.getDisplayName(), stackCount, perUnitPrice);
                }
                break;
            }
        }
        if (cheapestSlot >= 0 && cheapestPurchase != null && mc.player.getInventory().getEmptySlot() >= 0
                && System.currentTimeMillis() - lastInventoryUpdateAt >= 90L) {
            waitingForPurchaseConfirmation = true;
            purchaseClickTime = System.currentTimeMillis();
            pendingPurchase = cheapestPurchase;
            initialItemCount = PlayerLogic.countItemsInInventory(mc.player.getInventory(), cheapestPurchase.displayName);
            clickedAuctionSlots.add(cheapestSlot);
            clickSlot(mc, screen, cheapestSlot, 0, SlotActionType.QUICK_MOVE);
            lastInventoryUpdateAt = purchaseClickTime;
            lastActionTime = purchaseClickTime;
            return true;
        }
        return false;
    }

    public static int findRefreshSlot(GenericContainerScreenHandler container) {
        int start = Math.max(0, 45);
        int end = Math.min(54, container.slots.size());
        for (int i = start; i < end; ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            String displayName = slot.getStack().getName().getString();
            if (normalizeName(displayName).contains("обновить")) {
                return i;
            }
        }
        return -1;
    }

    public static void clickSlot(MinecraftClient mc, GenericContainerScreen screen, int slotId, int button, SlotActionType actionType) {
        if (mc.interactionManager != null && mc.player != null && screen != null) {
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slotId, button, actionType, mc.player);
        }
    }

    private static long parsePriceFromString(String text) {
        String clean = text.replaceAll("[ \\s.,]", "");
        Matcher matcher = pricePattern.matcher(clean);
        if (matcher.find()) {
            try {
                return Long.parseLong(matcher.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        StringBuilder digits = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isDigit(c)) {
                digits.append(c);
            }
        }
        if (digits.length() > 0) {
            try {
                return Long.parseLong(digits.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return -1L;
    }

    public static void loadPrices() {
        parsedPrices.entrySet().clear();
        File file = new File("Apple" + File.separator + "autobuy" + File.separator + "parse.json");
        if (!file.exists()) {
            return;
        }
        try (FileReader reader = new FileReader(file)) {
            JsonElement jsonElement = JsonParser.parseReader(reader);
            if (jsonElement.isJsonObject()) {
                JsonObject obj = jsonElement.getAsJsonObject();
                for (String key : obj.keySet()) {
                    parsedPrices.add(key, obj.get(key));
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static JsonObject getParsedPrices() {
        return parsedPrices;
    }
}
