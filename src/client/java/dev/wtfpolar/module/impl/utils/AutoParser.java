package dev.wtfpolar.module.impl.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import dev.wtfpolar.autobuy.BuyConfig;
import dev.wtfpolar.autobuy.items.BuyItems;
import dev.wtfpolar.autobuy.logic.ItemAuthenticity;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.other.Instance;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(name = "Auto Parser", category = Category.PVE, desc = "Автоматический парсинг цен и продажа предметов")
public class AutoParser extends Module {
    private static final int CONTAINER_SIZE = 54;
    private static final int ROW_SIZE = 9;
    private static final long SELL_DELAY = 3000L;

    public static AutoParser get() {
        return Instance.get(AutoParser.class);
    }

    private final List<BuyItems.BuyItem> queue = new ArrayList<>();
    private BuyItems.BuyItem currentItem = null;
    private final JsonObject parsedPrices = new JsonObject();
    private int stage = 0;
    private long delayTimer = 0L;
    private int refreshCount = 0;
    private long lastMinPrice = -1L;
    private final Pattern pricePattern = Pattern.compile("(?:Цена|\\$):?\\s*([\\d .,]+)");

    private boolean shouldSell = true;
    private long lastSellTime = 0L;

    @Override
    protected void onEnable() {
        queue.clear();
        parsedPrices.entrySet().clear();
        resetTracking();

        for (BuyItems.BuyItem item : BuyItems.getItems()) {
            if (!BuyConfig.isEnabled(item.getId())) continue;
            queue.add(item);
        }

        if (queue.isEmpty()) {
            setEnabled(false);
            return;
        }

        stage = 1;
        super.onEnable();
    }

    @Override
    protected void onDisable() {
        resetTracking();
        queue.clear();
        stage = 0;
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (!isEnabled() || mc.player == null) {
            return;
        }

        if (stage == 1 && System.currentTimeMillis() >= delayTimer) {
            if (queue.isEmpty()) {
                saveJson();
                setEnabled(false);
                return;
            }
            currentItem = queue.remove(0);
            mc.player.networkHandler.sendChatCommand("ah search " + currentItem.getAhSearchQuery());
            delayTimer = System.currentTimeMillis() + 900L;
            stage = 2;
        }

        if (stage == 2 && System.currentTimeMillis() >= delayTimer) {
            if (mc.currentScreen instanceof GenericContainerScreen screen) {
                if (screen.getScreenHandler() instanceof GenericContainerScreenHandler container) {
                    long currentInvMin = scanForMinPrice(container);
                    if (currentInvMin != -1L && (lastMinPrice == -1L || currentInvMin < lastMinPrice)) {
                        lastMinPrice = currentInvMin;
                    }

                    if (refreshCount < 2) {
                        int refreshSlotId = findRefreshSlot(container);
                        if (refreshSlotId != -1) {
                            clickSlot(screen, refreshSlotId);
                            ++refreshCount;
                            delayTimer = System.currentTimeMillis() + 450L;
                        } else {
                            proceedToNextProduct();
                        }
                    } else {
                        proceedToNextProduct();
                    }
                }
            } else {
                proceedToNextProduct();
            }
        }
    }

    private void resetTracking() {
        currentItem = null;
        refreshCount = 0;
        lastMinPrice = -1L;
    }

    private void proceedToNextProduct() {
        if (lastMinPrice != -1L) {
            double multiplier = (100.0 - (double) BuyConfig.getDiscountPercentage()) / 100.0;
            long discountedPrice = Math.round((double) lastMinPrice * multiplier);
            parsedPrices.addProperty(currentItem.getId(), discountedPrice);

            if (shouldSell) {
                tryAutoSell(currentItem, lastMinPrice);
            }
        } else {
            parsedPrices.addProperty(currentItem.getId(), -1);
        }

        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }

        resetTracking();
        stage = 1;
        delayTimer = System.currentTimeMillis() + 300L;
    }

    private void tryAutoSell(BuyItems.BuyItem item, long marketPrice) {
        if (mc.player == null) return;

        long now = System.currentTimeMillis();
        if (now - lastSellTime < SELL_DELAY) {
            return;
        }

        ItemStack handStack = mc.player.getMainHandStack();
        if (handStack.isEmpty()) {
            return;
        }

        if (handStack.getItem() != item.getItem()) {
            return;
        }

        String normHandName = ItemAuthenticity.normalizeName(handStack.getName().getString());
        String normItemName = ItemAuthenticity.normalizeName(item.getDisplayName());
        if (!normHandName.contains(normItemName)) {
            return;
        }

        long buyPrice = BuyConfig.getPrice(item.getId());
        if (buyPrice <= 0) {
            buyPrice = marketPrice;
        }

        long minSellPrice = (long) (buyPrice * 1.10);

        long fastSellPrice = (long) (marketPrice * 0.95);

        long finalSellPrice = Math.max(minSellPrice, fastSellPrice);

        int stackCount = handStack.getCount();
        long totalSellPrice = finalSellPrice * stackCount;

        new Thread(() -> {
            try {
                Thread.sleep(SELL_DELAY);
                mc.execute(() -> {
                    mc.player.networkHandler.sendChatCommand("ah sell " + totalSellPrice);
                });
            } catch (InterruptedException ignored) {
            }
        }).start();

        lastSellTime = now;
    }

    private long scanForMinPrice(GenericContainerScreenHandler container) {
        if (currentItem == null) {
            return -1L;
        }
        long min = -1L;
        String normalizedTarget = ItemAuthenticity.normalizeName(currentItem.getDisplayName());

        for (int i = 0; i < 54 && i < container.slots.size(); ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();

            if (currentItem.getItem() != stack.getItem()) continue;
            String registryPath = Registries.ITEM.getId(stack.getItem()).getPath();
            if (registryPath.contains("shulker_box")) continue;

            String name = stack.getName().getString();
            if (name.contains("Обновить") || name.contains("Сложить") || name.contains("Взять") ||
                name.contains("Выбросить") || name.contains("Назад") || name.contains("Вперед")) continue;

            String normalizedName = ItemAuthenticity.normalizeName(name);
            if (!normalizedName.contains(normalizedTarget)) continue;

            List<Text> lore = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (!ItemAuthenticity.passesCheck(currentItem, lore)) continue;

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
        int start = Math.max(0, 45);
        int end = Math.min(54, container.slots.size());
        for (int i = start; i < end; ++i) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            String displayName = slot.getStack().getName().getString();
            if (ItemAuthenticity.normalizeName(displayName).contains("обновить")) {
                return i;
            }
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

    private void clickSlot(GenericContainerScreen screen, int slotId) {
        if (mc.interactionManager != null && mc.player != null) {
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        }
    }

    private void saveJson() {
        File dir = new File("Nightix" + File.separator + "autobuy");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File file = new File(dir, "parse.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(file)) {
            gson.toJson(parsedPrices, writer);
        } catch (IOException ignored) {
        }
    }
}
