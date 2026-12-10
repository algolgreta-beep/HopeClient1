package dev.wtfpolar.module.impl.utils;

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
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.other.Instance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(name = "Auto Paster", category = Category.PVE, desc = "Парсинг цен аукциона FT для автобая со случайными задержками")
public class AutoPaster extends Module {

    private static final Pattern PRICE = Pattern.compile("(?:Цена|\\$):?\\s*([\\d .,]+)");

    public final ModeSetting server = new ModeSetting(this, "Сервер", "FT", "SP");
    public final SliderSetting spInterval = new SliderSetting(this, "SP интервал (мс)", 1200.0F, 300.0F, 5000.0F, 50.0F);
    public final SliderSetting spReadDelay = new SliderSetting(this, "SP задержка чтения (мс)", 800.0F, 200.0F, 3000.0F, 50.0F);
    public final SliderSetting minInterval = new SliderSetting(this, "Мин. интервал (сек)", 3.0F, 1.0F, 10.0F, 0.5F);
    public final SliderSetting maxInterval = new SliderSetting(this, "Макс. интервал (сек)", 5.0F, 1.0F, 10.0F, 0.5F);
    public final SliderSetting readDelayMin = new SliderSetting(this, "Мин. задержка чтения (мс)", 600.0F, 200.0F, 3000.0F, 50.0F);
    public final SliderSetting readDelayMax = new SliderSetting(this, "Макс. задержка чтения (мс)", 1400.0F, 200.0F, 3000.0F, 50.0F);
    public final SliderSetting refreshes = new SliderSetting(this, "Обновлений страницы", 2.0F, 0.0F, 5.0F, 1.0F);
    public final BooleanSetting pauses = new BooleanSetting(this, "Паузы", true);
    public final SliderSetting pauseLength = new SliderSetting(this, "Длина паузы (сек)", 4.0F, 1.0F, 15.0F, 0.5F);
    public final SliderSetting pauseChance = new SliderSetting(this, "Шанс паузы (%)", 20.0F, 0.0F, 100.0F, 1.0F);
    public final BooleanSetting loop = new BooleanSetting(this, "По кругу", true);
    public final BooleanSetting chatLog = new BooleanSetting(this, "Писать в чат", true);

    {
        spInterval.setVisible(() -> isSp());
        spReadDelay.setVisible(() -> isSp());
        for (var setting : List.of(minInterval, maxInterval, readDelayMin, readDelayMax, pauseLength, pauseChance)) {
            setting.setVisible(() -> !isSp());
        }
        pauses.setVisible(() -> !isSp());
    }

    private boolean isSp() {
        return server.is("SP");
    }

    private enum Stage { IDLE, SEARCH, READ }

    private final List<BuyItems.BuyItem> queue = new ArrayList<>();
    private BuyItems.BuyItem current;
    private Stage stage = Stage.IDLE;
    private long waitUntil;
    private int refreshDone;
    private int refreshTarget;
    private long minPrice = -1L;

    public static AutoPaster get() {
        return Instance.get(AutoPaster.class);
    }

    @Override
    protected void onEnable() {
        if (!fillQueue()) {
            ChatUtils.addChatMessage("§c[AutoPaster] Нет включённых предметов в автобае.");
            setEnabled(false);
            return;
        }
        stage = Stage.IDLE;
        waitUntil = System.currentTimeMillis() + rand(300, 900);
        super.onEnable();
    }

    @Override
    protected void onDisable() {
        queue.clear();
        current = null;
        stage = Stage.IDLE;
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player == null || System.currentTimeMillis() < waitUntil) return;

        switch (stage) {
            case IDLE -> nextItem();
            case SEARCH -> {
                if (!(mc.currentScreen instanceof GenericContainerScreen)) {
                    finishItem();
                    return;
                }
                stage = Stage.READ;
            }
            case READ -> read();
        }
    }

    private void nextItem() {
        if (queue.isEmpty()) {
            if (!loop.isValue() || !fillQueue()) {
                ChatUtils.addChatMessage("§a[AutoPaster] Парсинг завершён.");
                setEnabled(false);
                return;
            }
        }
        if (mc.currentScreen != null) {
            waitUntil = System.currentTimeMillis() + (isSp() ? 500 : rand(500, 1000));
            return;
        }
        current = queue.remove(0);
        minPrice = -1L;
        refreshDone = 0;
        refreshTarget = Math.round(refreshes.getValue());
        if (!isSp() && refreshTarget > 0 && ThreadLocalRandom.current().nextInt(4) == 0) refreshTarget--;

        mc.player.networkHandler.sendChatCommand("ah search " + current.getAhSearchQuery());
        stage = Stage.SEARCH;
        waitUntil = System.currentTimeMillis() + readDelay();
    }

    private void read() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)
                || !(screen.getScreenHandler() instanceof GenericContainerScreenHandler container)) {
            finishItem();
            return;
        }
        long found = scanMinPrice(container);
        if (found != -1L && (minPrice == -1L || found < minPrice)) minPrice = found;

        if (refreshDone < refreshTarget) {
            int slot = findRefreshSlot(container);
            if (slot != -1) {
                mc.interactionManager.clickSlot(container.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
                refreshDone++;
                waitUntil = System.currentTimeMillis() + (isSp() ? 450 : rand(350, 850));
                return;
            }
        }
        finishItem();
    }

    private void finishItem() {
        if (current != null && minPrice != -1L) {
            double multiplier = (100.0 - BuyConfig.getDiscountPercentage()) / 100.0;
            long price = Math.round(minPrice * multiplier);
            BuyConfig.setPrice(current.getId(), price);
            if (chatLog.isValue()) {
                ChatUtils.addChatMessage("§7[AutoPaster] §f" + current.getDisplayName()
                        + " §7мин: §e" + minPrice + " §7→ покупка до §a" + price);
            }
        }
        if (mc.currentScreen instanceof GenericContainerScreen) mc.player.closeHandledScreen();
        current = null;
        stage = Stage.IDLE;

        long delay = interval();
        if (!isSp() && pauses.isValue() && ThreadLocalRandom.current().nextFloat() * 100f < pauseChance.getValue()) {
            long pause = Math.round(pauseLength.getValue() * 1000 * (0.9 + ThreadLocalRandom.current().nextDouble() * 0.2));
            delay += pause;
            if (chatLog.isValue()) ChatUtils.addChatMessage("§7[AutoPaster] Пауза " + String.format("%.1f", pause / 1000.0) + " сек");
        }
        waitUntil = System.currentTimeMillis() + delay;
    }

    private long interval() {
        if (isSp()) return Math.round(spInterval.getValue());
        float lo = Math.min(minInterval.getValue(), maxInterval.getValue());
        float hi = Math.max(minInterval.getValue(), maxInterval.getValue());
        int steps = Math.max(0, Math.round(hi - lo));
        float base = lo + ThreadLocalRandom.current().nextInt(steps + 1);
        double jitter = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.8;
        return Math.max(300L, Math.round((base + jitter) * 1000));
    }

    private long readDelay() {
        if (isSp()) return Math.round(spReadDelay.getValue());
        return rand(Math.round(Math.min(readDelayMin.getValue(), readDelayMax.getValue())),
                Math.round(Math.max(readDelayMin.getValue(), readDelayMax.getValue())));
    }

    private static long rand(long min, long max) {
        return max <= min ? min : ThreadLocalRandom.current().nextLong(min, max + 1);
    }

    private boolean fillQueue() {
        queue.clear();
        for (BuyItems.BuyItem item : BuyItems.getItems()) {
            if (BuyConfig.isEnabled(item.getId())) queue.add(item);
        }
        if (!isSp()) Collections.shuffle(queue);
        return !queue.isEmpty();
    }

    private long scanMinPrice(GenericContainerScreenHandler container) {
        if (current == null) return -1L;
        long min = -1L;
        String target = ItemAuthenticity.normalizeName(current.getDisplayName());
        for (int i = 0; i < 45 && i < container.slots.size(); i++) {
            Slot slot = container.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            if (stack.getItem() != current.getItem()) continue;
            if (Registries.ITEM.getId(stack.getItem()).getPath().contains("shulker_box")) continue;
            if (!ItemAuthenticity.normalizeName(stack.getName().getString()).contains(target)) continue;

            List<Text> lore = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (!ItemAuthenticity.passesCheck(current, lore)) continue;

            int count = Math.max(1, stack.getCount());
            for (Text text : lore) {
                String line = text.getString();
                if (!line.contains("Цена") && !line.contains("$") && !line.contains("Стоимость")) continue;
                long total = parsePrice(line);
                if (total <= 0) continue;
                long perUnit = Math.round((double) total / count);
                if (min == -1L || perUnit < min) min = perUnit;
            }
        }
        return min;
    }

    private int findRefreshSlot(GenericContainerScreenHandler container) {
        for (int i = 45; i < 54 && i < container.slots.size(); i++) {
            Slot slot = container.getSlot(i);
            if (slot != null && slot.hasStack()
                    && ItemAuthenticity.normalizeName(slot.getStack().getName().getString()).contains("обновить")) {
                return i;
            }
        }
        return -1;
    }

    private long parsePrice(String text) {
        String clean = text.replaceAll("[\\s.,](?=\\d{3}\\b)", "");
        Matcher m = PRICE.matcher(clean);
        if (m.find()) {
            try {
                return Long.parseLong(m.group(1).replaceAll("[\\s.,]", ""));
            } catch (NumberFormatException ignored) {}
        }
        String digits = text.replaceAll("[^\\d]", "");
        if (!digits.isEmpty() && digits.length() < 16) {
            try {
                return Long.parseLong(digits);
            } catch (NumberFormatException ignored) {}
        }
        return -1L;
    }
}
