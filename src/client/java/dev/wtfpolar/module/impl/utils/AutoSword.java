package dev.wtfpolar.module.impl.utils;

import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.utils.math.ChatUtils;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(
        name = "Auto Sword",
        desc = "Покупка изумрудов в /shop, крафт и продажа через /ah sell",
        category = Category.OTHER
)
public class AutoSword extends Module {

    private static final String SHOP_COMMAND = "shop";
    private static final String SHOP_NAME = "Магазин сервера";
    private static final String SHOP_CATEGORY = "ПРЕОБРАЗОВАТЕЛЬ";

    private enum Step {
        IDLE, OPEN_SHOP, PICK_SHOP, PICK_CATEGORY, BUY, CLOSE_FOR_CRAFT, OPEN_CRAFT, CRAFT, SELL
    }

    private static final ThreadLocalRandom RND = ThreadLocalRandom.current();

    public final BindSetting startKey = new BindSetting(this, "Клавиша старт/стоп", -1);
    public final ModeSetting craftItem = new ModeSetting(this, "Что крафтить", "Меч", "Кирка");
    public final ModeSetting craftMode = new ModeSetting(this, "Крафт", "Командой", "С верстаком");
    public final SliderSetting emeraldTarget = new SliderSetting(this, "Изумрудов за цикл", 32.0F, 2.0F, 256.0F, 1.0F);
    public final SliderSetting sellAmount = new SliderSetting(this, "Сколько продавать (0 = все)", 0.0F, 0.0F, 64.0F, 1.0F);
    public final StringSetting sellPrice = new StringSetting(this, "Цена /ah sell", "25000", true);
    public final StringSetting emeraldName = new StringSetting(this, "Название изумруда", "Изумруд");
    public final StringSetting craftCommand = new StringSetting(this, "Команда верстака", "craft");
    public final BooleanSetting buySticks = new BooleanSetting(this, "Докупать палки", true);
    public final BooleanSetting loopCycle = new BooleanSetting(this, "Цикл без остановки", true);

    private Step step = Step.IDLE;
    private long waitUntil;
    private int emeraldsHave;
    private int buyAttempts;
    private int noProgress;
    private int crafted;
    private int sold;
    private long craftCommandSentAt;
    private int craftTries;
    private int craftOpenAttempts;
    private int screenMisses;
    private long lastSellAt;
    private boolean auctionFull;
    private int airSells;

    public boolean isRunning() {
        return step != Step.IDLE;
    }

    public void start() {
        if (mc.player == null) {
            return;
        }
        if (step == Step.IDLE) {
            begin();
        }
    }

    public void stop() {
        step = Step.IDLE;
    }

    @Override
    protected void onEnable() {
        step = Step.IDLE;
        screenMisses = 0;
        craftOpenAttempts = 0;
        craftCommandSentAt = 0L;
    }

    @Override
    protected void onDisable() {
        step = Step.IDLE;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player == null) {
            return;
        }
        Integer key = startKey.getValue();
        if (key != null && key != -1 && event.getKey() == key) {
            if (step == Step.IDLE) {
                start();
            } else {
                stop();
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() || mc.player == null) {
            return;
        }
        if (!(event.getPacket() instanceof GameMessageS2CPacket message)) {
            return;
        }
        String text = message.content().getString();
        if (text.contains("освободите хранилище")
                || text.contains("Не удалось выставить")
                || text.contains("больше слотов")) {
            auctionFull = true;
        }
        if (text.contains("Вы не можете продать Воздух")) {
            airSells++;
            if (airSells >= 2) {
                auctionFull = true;
            }
        }
    }

    private void begin() {
        step = Step.OPEN_SHOP;
        buyAttempts = 0;
        noProgress = 0;
        screenMisses = 0;
        crafted = 0;
        sold = 0;
        craftTries = 0;
        craftCommandSentAt = 0L;
        craftOpenAttempts = 0;
        emeraldsHave = countEmeralds();
        lastSellAt = 0L;
        auctionFull = false;
        airSells = 0;

        if (findCraftedSlot() >= 0) {
            step = Step.SELL;
            wait(150, 400);
            return;
        }
        wait(150, 400);
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (step == Step.IDLE || System.currentTimeMillis() < waitUntil) {
            return;
        }
        switch (step) {
            case OPEN_SHOP -> tickOpenShop();
            case PICK_SHOP -> tickPickShop();
            case PICK_CATEGORY -> tickPickCategory();
            case BUY -> tickBuy();
            case CLOSE_FOR_CRAFT -> tickCloseForCraft();
            case OPEN_CRAFT -> tickOpenCraft();
            case CRAFT -> tickCraft();
            case SELL -> tickSell();
            default -> {
            }
        }
    }

    private void tickOpenShop() {
        if (mc.currentScreen instanceof GenericContainerScreen screen) {
            step = isShopScreen(screen) ? Step.PICK_CATEGORY : Step.PICK_SHOP;
            wait(250, 450);
            return;
        }
        mc.player.networkHandler.sendChatCommand(SHOP_COMMAND);
        wait(700, 1000);
    }

    private void tickPickShop() {
        GenericContainerScreen screen = container();
        if (screen == null) {
            step = Step.OPEN_SHOP;
            wait(400, 700);
            return;
        }
        Slot slot = findSlot(screen, SHOP_NAME);
        if (slot == null) {
            noProgress++;
            if (noProgress > 6) {
                fail("не нашёл «" + SHOP_NAME + "»");
            }
            wait(300, 500);
            return;
        }
        noProgress = 0;
        click(screen, slot, 0, SlotActionType.PICKUP);
        wait(500, 800);
        step = Step.PICK_CATEGORY;
    }

    private void tickPickCategory() {
        GenericContainerScreen screen = container();
        if (screen == null) {
            if (++screenMisses > 5) {
                step = Step.OPEN_SHOP;
                screenMisses = 0;
            }
            wait(300, 500);
            return;
        }
        screenMisses = 0;
        Slot emerald = findSlot(screen, emeraldName.getValue());
        Slot category = findSlot(screen, SHOP_CATEGORY);
        if (category != null) {
            click(screen, category, 0, SlotActionType.PICKUP);
            wait(500, 800);
            step = Step.BUY;
            return;
        }
        if (emerald != null) {
            step = Step.BUY;
            wait(200, 350);
            return;
        }
        noProgress++;
        if (noProgress > 8) {
            fail("не нашёл категорию «" + SHOP_CATEGORY + "» и изумруд");
        }
        wait(300, 500);
    }

    private void tickBuy() {
        GenericContainerScreen screen = container();
        if (screen == null) {
            step = Step.OPEN_SHOP;
            wait(400, 700);
            return;
        }
        emeraldsHave = countEmeralds();
        int target = (int) emeraldTarget.getValue().floatValue();
        if (buySticks.getValue() && countSticks() < sticksNeeded()) {
            Slot stickSlot = findSlot(screen, "Палка");
            if (stickSlot != null) {
                click(screen, stickSlot, 0, SlotActionType.QUICK_MOVE);
                wait(180, 320);
                return;
            }
        }
        if (emeraldsHave >= target) {
            step = Step.CLOSE_FOR_CRAFT;
            wait(200, 350);
            return;
        }

        Slot slot = findSlot(screen, emeraldName.getValue());
        if (slot == null) {
            fail("изумруд не найден в открытом окне шопа");
            return;
        }
        click(screen, slot, 0, SlotActionType.QUICK_MOVE);
        buyAttempts++;
        wait(180, 320);

        if (buyAttempts % 6 == 0) {
            int now = countEmeralds();
            if (now <= emeraldsHave) {
                noProgress++;
                if (noProgress >= 2) {
                    fail("покупка не идёт (кончились деньги или шоп блокирует)");
                    return;
                }
            } else {
                noProgress = 0;
            }
            emeraldsHave = now;
        }
        if (buyAttempts > 400) {
            fail("слишком много попыток покупки");
        }
    }

    private void tickCloseForCraft() {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            wait(250, 450);
            return;
        }
        craftCommandSentAt = 0L;
        craftOpenAttempts = 0;
        step = Step.OPEN_CRAFT;
        wait(200, 350);
    }

    private void tickOpenCraft() {
        if (mc.player.currentScreenHandler instanceof CraftingScreenHandler) {
            craftOpenAttempts = 0;
            craftCommandSentAt = 0L;
            step = Step.CRAFT;
            wait(200, 350);
            return;
        }
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            wait(200, 350);
            return;
        }

        if (craftMode.is("Командой")) {
            long now = System.currentTimeMillis();
            if (craftCommandSentAt == 0L) {
                craftOpenAttempts++;
                if (craftOpenAttempts > 3) {
                    fail("верстак не открылся по /" + craftCommand.getValue());
                    return;
                }
                craftCommandSentAt = now;
                mc.player.networkHandler.sendChatCommand(craftCommand.getValue().trim());
                wait(600, 900);
                return;
            }
            if (now - craftCommandSentAt < 1500L) {
                return;
            }
            fail("верстак не открылся по /" + craftCommand.getValue());
            return;
        }

        BlockPos table = findCraftingTable(6);
        if (table == null) {
            fail("поставь верстак рядом или выбери режим «Командой»");
            return;
        }
        interactBlock(table);
        wait(400, 700);
    }

    private void tickCraft() {
        if (!(mc.player.currentScreenHandler instanceof CraftingScreenHandler handler)) {
            step = Step.OPEN_CRAFT;
            craftCommandSentAt = 0L;
            wait(300, 500);
            return;
        }
        boolean sword = craftItem.is("Меч");
        int needEmeralds = sword ? 2 : 3;
        if (countEmeralds() < needEmeralds || countSticks() < (sword ? 1 : 2) || freeSlots() < 1) {
            step = Step.SELL;
            wait(200, 350);
            return;
        }

        ItemStack result = handler.getSlot(0).getStack();
        if (!result.isEmpty()) {
            craftTries = 0;
            clickHandler(handler, 0, 0, SlotActionType.QUICK_MOVE);
            crafted++;
            wait(220, 380);
            return;
        }

        clearGrid(handler);
        int[] emeraldGrid = sword ? new int[]{1, 4} : new int[]{1, 2, 3};
        int[] stickGrid = sword ? new int[]{7} : new int[]{5, 8};

        for (int gridSlot : emeraldGrid) {
            if (!placeOne(handler, Items.EMERALD, gridSlot)) {
                fail("не удалось положить изумруд в сетку (нет изумрудов?)");
                return;
            }
        }
        for (int gridSlot : stickGrid) {
            if (!placeOne(handler, Items.STICK, gridSlot)) {
                fail("не удалось положить палку в сетку (нет палок?)");
                return;
            }
        }
        craftTries++;
        if (craftTries > 4) {
            fail("рецепт не подходит (проверь режим Меч/Кирка)");
            return;
        }
        wait(180, 300);
    }

    private void tickSell() {
        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            wait(250, 450);
            return;
        }
        if (auctionFull) {
            fail("аукцион заполнен: освободи слоты или арендуй на /ah rent");
            return;
        }
        int limit = (int) sellAmount.getValue().floatValue();
        if (limit > 0 && sold >= limit) {
            step = Step.IDLE;
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastSellAt < 1600L) {
            return;
        }
        int slot = findCraftedSlot();
        if (slot < 0) {
            if (crafted > sold) {
                fail("не нашёл скрафченное для продажи (в названии нет «изумруд»?)");
                return;
            }
            if (loopCycle.getValue() && limit <= 0) {
                crafted = 0;
                sold = 0;
                buyAttempts = 0;
                noProgress = 0;
                step = Step.OPEN_SHOP;
                wait(2000, 4000);
            } else {
                step = Step.IDLE;
            }
            return;
        }
        if (slot >= 9) {
            swapToHotbar(slot, 0);
            wait(250, 450);
            return;
        }
        mc.player.getInventory().setSelectedSlot(slot);
        ItemStack hand = mc.player.getMainHandStack();
        if (!isCrafted(hand)) {

            wait(150, 250);
            return;
        }
        lastSellAt = now;
        mc.player.networkHandler.sendChatCommand("ah sell " + sellPrice.getValue());
        sold++;
        wait(1800, 2600);
    }

    private GenericContainerScreen container() {
        return mc.currentScreen instanceof GenericContainerScreen screen ? screen : null;
    }

    private boolean isShopScreen(GenericContainerScreen screen) {
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT).trim();
        return title.equals("магазин") || title.contains("магазин сервера");
    }

    private Slot findSlot(GenericContainerScreen screen, String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String needle = name.toLowerCase(Locale.ROOT).trim();
        for (Slot slot : screen.getScreenHandler().slots) {
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) {
                continue;
            }
            String display = (stack.getName().getString() + ' ' + loreText(stack)).toLowerCase(Locale.ROOT);
            if (display.contains(needle)) {
                return slot;
            }
        }
        return null;
    }

    private void click(GenericContainerScreen screen, Slot slot, int button, SlotActionType type) {
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot.id, button, type, mc.player);
    }

    private void clickHandler(CraftingScreenHandler handler, int slot, int button, SlotActionType type) {
        mc.interactionManager.clickSlot(handler.syncId, slot, button, type, mc.player);
    }

    private int countEmeralds() {
        int n = 0;
        String needle = emeraldName.getValue() == null ? "" : emeraldName.getValue().trim();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.isOf(Items.EMERALD)) {
                n += stack.getCount();
                continue;
            }

            if (!needle.isEmpty()
                    && stack.getMaxCount() > 1
                    && stack.getName().getString().trim().equalsIgnoreCase(needle)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private int countSticks() {
        return countItem(Items.STICK);
    }

    private int sticksNeeded() {
        int target = (int) emeraldTarget.getValue().floatValue();
        return craftItem.is("Меч") ? Math.max(1, target / 2) : Math.max(2, (target * 2) / 3);
    }

    private int countItem(net.minecraft.item.Item item) {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isOf(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private int freeSlots() {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    private void clearGrid(CraftingScreenHandler handler) {
        for (int i = 1; i <= 9; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty()) {
                clickHandler(handler, i, 0, SlotActionType.QUICK_MOVE);
            }
        }
    }

    private boolean placeOne(CraftingScreenHandler handler, net.minecraft.item.Item item, int gridSlot) {
        int invSlot = findHandlerSlot(handler, item);
        if (invSlot < 0) {
            return false;
        }
        clickHandler(handler, invSlot, 0, SlotActionType.PICKUP);
        clickHandler(handler, gridSlot, 1, SlotActionType.PICKUP);
        if (!handler.getCursorStack().isEmpty()) {
            clickHandler(handler, invSlot, 0, SlotActionType.PICKUP);
        }
        return true;
    }

    private int findHandlerSlot(CraftingScreenHandler handler, net.minecraft.item.Item item) {
        for (int i = 10; i < handler.slots.size(); i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty() && stack.isOf(item)) {
                return i;
            }
        }
        return -1;
    }

    private BlockPos findCraftingTable(int range) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!mc.world.getBlockState(pos).isOf(net.minecraft.block.Blocks.CRAFTING_TABLE)) {
                        continue;
                    }
                    double d = mc.player.squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (d < bestDist) {
                        bestDist = d;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private void interactBlock(BlockPos pos) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d center = Vec3d.ofCenter(pos);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, center,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit.getBlockPos().equals(pos)) {
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private int findCraftedSlot() {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isCrafted(stack)) {
                return i;
            }
        }
        return -1;
    }

    private boolean isCrafted(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.isOf(Items.EMERALD) || stack.isOf(Items.EMERALD_BLOCK) || stack.isOf(Items.EMERALD_ORE)) {
            return false;
        }
        if (stack.getMaxCount() != 1) {
            return false;
        }
        String emerald = emeraldName.getValue() == null
                ? "изумруд" : emeraldName.getValue().toLowerCase(Locale.ROOT).trim();
        return !emerald.isEmpty() && stack.getName().getString().toLowerCase(Locale.ROOT).contains(emerald);
    }

    private void swapToHotbar(int fromSlot, int hotbarSlot) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, fromSlot, hotbarSlot,
                SlotActionType.SWAP, mc.player);
    }

    private static String loreText(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Text line : lore.lines()) {
            if (!sb.isEmpty()) {
                sb.append(" / ");
            }
            sb.append(line.getString());
        }
        return sb.toString();
    }

    private void wait(int minMs, int maxMs) {
        waitUntil = System.currentTimeMillis() + (maxMs <= minMs ? minMs : RND.nextLong(minMs, maxMs + 1L));
    }

    private void fail(String reason) {
        ChatUtils.addChatMessage("&7[AutoSword] &c" + reason);
        step = Step.IDLE;
    }
}