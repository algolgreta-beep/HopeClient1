package dev.wtfpolar.command.impl;

import dev.wtfpolar.Client;
import dev.wtfpolar.autobuy.BuyConfig;
import dev.wtfpolar.autobuy.items.BuyItems;
import dev.wtfpolar.autobuy.logic.ItemAuthenticity;
import dev.wtfpolar.command.Command;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.math.ChatUtils;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AhCommand extends Command implements IMinecraft {

    private static final long SEARCH_DEADLINE_MS = 8000L;
    private static final long SCAN_HOLD_MS = 600L;
    private static final Pattern PRICE_PATTERN = Pattern.compile("(?:Цена|\\$):?\\s*([\\d .,]+)");

    private enum Stage { IDLE, SEARCH_WAIT, SELL_DELAY }

    private Stage stage = Stage.IDLE;
    private BuyItems.BuyItem matchedItem = null;
    private String fallbackQuery = "";
    private long searchDeadline = 0L;
    private long scanHoldUntil = 0L;
    private int refreshCount = 0;
    private int searchTries = 0;
    private int waitTicks = 0;
    private long marketMinPrice = -1L;
    private long fixedPerUnitPrice = -1L;

    public AhCommand() {
        super("ah", ".ah sell [цена за шт]", "Продаёт предмет из руки по цене рынка (как Auto Parser)");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("sell")) {
            showHelp();
            return;
        }

        if (mc.player == null || mc.interactionManager == null) {
            ChatUtils.addChatMessage("§c[AutoSell] §fНужно быть в мире.");
            return;
        }
        if (stage != Stage.IDLE) {
            ChatUtils.addChatMessage("§e[AutoSell] §fПродажа уже идёт.");
            return;
        }

        ItemStack hand = mc.player.getMainHandStack();
        if (hand.isEmpty()) {
            ChatUtils.addChatMessage("§c[AutoSell] §fВозьми предмет в руку.");
            return;
        }

        if (args.length >= 2 && args[1].matches("\\d+")) {
            fixedPerUnitPrice = Long.parseLong(args[1]);
            startSellDelay();
            ChatUtils.addChatMessage("§e[AutoSell] §7Продаю §f" + hand.getName().getString()
                    + " §7x" + hand.getCount() + " по §a$" + fixedPerUnitPrice + "§7/шт");
            return;
        }
        fixedPerUnitPrice = -1L;

        matchedItem = matchHandItem(hand);
        fallbackQuery = hand.getName().getString().trim().toLowerCase();

        String query = matchedItem != null ? matchedItem.getAhSearchQuery() : fallbackQuery;
        if (query.isBlank()) query = fallbackQuery;

        ChatUtils.addChatMessage("§e[AutoSell] §7Ищу цену: §f" + query);

        refreshCount = 0;
        searchTries = 0;
        marketMinPrice = -1L;
        sendSearch(query);
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        return List.of("sell").stream()
                .filter(s -> s.startsWith(subPrefix.toLowerCase()))
                .toList();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (stage == Stage.IDLE) return;
        if (mc.player == null || mc.interactionManager == null) {
            reset("Выход из мира");
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        if (stage == Stage.SEARCH_WAIT) {
            tickSearchWait();
        } else if (stage == Stage.SELL_DELAY) {
            doSell();
        }
    }

    private void tickSearchWait() {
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
                    clickSlot(container.syncId, refreshSlotId);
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
            sendSearch(currentQuery());
            return;
        }
        reset("Аукцион не открылся");
    }

    private void finishSearch() {
        if (mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }

        if (marketMinPrice <= 0) {
            reset("Не удалось найти цену");
            return;
        }

        long buyPrice = matchedItem != null ? BuyConfig.getPrice(matchedItem.getId()) : -1L;
        long minSellPrice = buyPrice > 0 ? Math.round(buyPrice * 1.10) : -1L;
        long fastSellPrice = Math.round(marketMinPrice * 0.95);
        long perUnit = Math.max(minSellPrice, fastSellPrice);

        ItemStack hand = mc.player.getMainHandStack();
        if (matchedItem != null && hand.getItem() != matchedItem.getItem()) {
            reset("Предмет пропал из руки");
            return;
        }

        long total = Math.max(1L, perUnit * Math.max(1, hand.getCount()));

        ChatUtils.addChatMessage("§e[AutoSell] §7Цена рынка: §a$" + marketMinPrice
                + "§7/шт §8→ §fпродаю лот за §a$" + total);
        startSellDelayWithTotal(total);
    }

    private void doSell() {
        ItemStack hand = mc.player.getMainHandStack();
        if (hand.isEmpty() || (matchedItem != null && hand.getItem() != matchedItem.getItem())) {
            reset("Предмет пропал из руки");
            return;
        }

        long total;
        if (fixedPerUnitPrice > 0) {
            total = Math.max(1L, fixedPerUnitPrice * Math.max(1, hand.getCount()));
        } else {
            total = pendingTotal;
        }

        mc.player.networkHandler.sendChatCommand("ah sell " + total);
        ChatUtils.addChatMessage("§e[AutoSell] §aОтправлен лот: §f" + hand.getName().getString()
                + " §7x" + hand.getCount() + " §a$" + total);
        stage = Stage.IDLE;
        matchedItem = null;
        fixedPerUnitPrice = -1L;
        pendingTotal = -1L;
    }

    private long pendingTotal = -1L;

    private void startSellDelay() {
        stage = Stage.SELL_DELAY;
        waitTicks = 6 + (int) (Math.random() * 9);
    }

    private void startSellDelayWithTotal(long total) {
        pendingTotal = total;
        stage = Stage.SELL_DELAY;
        waitTicks = 6 + (int) (Math.random() * 9);
    }

    private BuyItems.BuyItem matchHandItem(ItemStack hand) {
        String handName = ItemAuthenticity.normalizeName(hand.getName().getString());
        BuyItems.BuyItem best = null;
        int bestLength = -1;

        for (BuyItems.BuyItem item : BuyItems.getItems()) {
            if (item.getItem() != hand.getItem()) continue;
            String displayName = ItemAuthenticity.normalizeName(item.getDisplayName());
            if (displayName.isEmpty() || !handName.contains(displayName)) continue;
            if (displayName.length() <= bestLength) continue;
            best = item;
            bestLength = displayName.length();
        }

        if (best != null) {
            List<Text> lore = hand.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (!ItemAuthenticity.passesCheck(best, lore)) return null;
        }
        return best;
    }

    private void sendSearch(String query) {
        mc.player.networkHandler.sendChatCommand("ah search " + query);
        searchDeadline = System.currentTimeMillis() + SEARCH_DEADLINE_MS;
        stage = Stage.SEARCH_WAIT;
    }

    private String currentQuery() {
        return matchedItem != null ? matchedItem.getAhSearchQuery() : fallbackQuery;
    }

    private long scanForMinPrice(GenericContainerScreenHandler container) {
        long min = -1L;

        for (int i = 0; i < 54 && i < container.slots.size(); ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();

            String name = stack.getName().getString();
            if (name.contains("Обновить") || name.contains("Сложить") || name.contains("Взять") ||
                    name.contains("Выбросить") || name.contains("Назад") || name.contains("Вперед")) continue;

            boolean matches;
            if (matchedItem != null) {
                if (stack.getItem() != matchedItem.getItem()) continue;
                matches = ItemAuthenticity.normalizeName(name)
                        .contains(ItemAuthenticity.normalizeName(matchedItem.getDisplayName()));
                if (matches && matchedItem.getAuthCheck() == BuyItems.AuthCheck.STARRED_HEADER) {
                    matches = name.contains("★");
                }
            } else {
                matches = name.toLowerCase().contains(fallbackQuery);
            }
            if (!matches) continue;

            List<Text> lore = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (matchedItem != null && !ItemAuthenticity.passesCheck(matchedItem, lore)) continue;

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
        Matcher matcher = PRICE_PATTERN.matcher(clean);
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

    private void clickSlot(int syncId, int slotId) {
        if (mc.interactionManager != null && mc.player != null) {
            mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        }
    }

    private void reset(String reason) {
        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }
        ChatUtils.addChatMessage("§c[AutoSell] §7Отмена: §f" + reason);
        stage = Stage.IDLE;
        matchedItem = null;
        fixedPerUnitPrice = -1L;
        pendingTotal = -1L;
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§7.ah §fsell §7— продать предмет из руки по цене рынка");
        ChatUtils.addChatMessage("§7.ah §fsell <цена/шт> §7— продать по своей цене");
    }
}
