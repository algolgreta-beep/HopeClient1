package dev.wtfpolar.module.impl.utils;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.math.ServerUtil;
import dev.wtfpolar.utils.math.StopGPT;

@ModuleInfo(name = "AutoMine", desc = "Автошахта: анархия, сортировка лута по сундукам, выброс блоков", category = Category.PVE)
public class AutoMine extends Module {


    public final StringSetting storageAnarchy = new StringSetting(this, "Анархия для сброса", "");

    public final BooleanSetting mine = new BooleanSetting(this, "Копать шахту", true);
    public final SliderSetting reach = new SliderSetting(this, "Дальность копания", 4.3f, 3.0f, 5.0f, 0.1f)
            .setVisible(mine::getValue);
    public final BooleanSetting outline = new BooleanSetting(this, "Обводка шахты", true);

    public final MultiBooleanSetting loot = new MultiBooleanSetting(this, "Сбрасывать",
            new BooleanSetting("Алмазы", true),
            new BooleanSetting("Золото", true),
            new BooleanSetting("Древние обломки", true));
    public final StringSetting chestName = new StringSetting(this, "Сундук для ценного", "Ценное");

    public final MultiBooleanSetting trash = new MultiBooleanSetting(this, "В сундук «Мусор»",
            new BooleanSetting("Лазурит", true),
            new BooleanSetting("Редстоун", true),
            new BooleanSetting("Уголь", true));
    public final StringSetting trashName = new StringSetting(this, "Сундук для мусора", "Мусор");

    public final BooleanSetting throwBlocks = new BooleanSetting(this, "Выкидывать блоки", true);

    public final SliderSetting clickDelay = new SliderSetting(this, "Задержка кликов (мс)", 130f, 50f, 400f, 10f);
    public final BooleanSetting messages = new BooleanSetting(this, "Сообщения в чат", true);
    private long enabledAt;
    private final Map<String, Integer> deposited = new java.util.LinkedHashMap<>();


    private enum State {
        IDLE,
        JOINING,
        SETTLING,
        THROWING,
        WARPING,
        HOMING,
        REPAIR_BUY,
        REPAIR_FIX,
        MINING,
        FINDING_CHEST,
        OPENING,
        WAITING_OPEN,
        DEPOSITING,
        CLOSING
    }

    private static final double REACH = 4.5;
    private static final long JOIN_RETRY_MS = 5000L;
    private static final int JOIN_MAX_TRIES = 4;

    private State state = State.IDLE;
    private final StopGPT timer = new StopGPT();
    private final StopGPT idleTimer = new StopGPT();
    private final StopGPT retryTimer = new StopGPT();
    private long nextDelay;
    private int joinTries;

    private enum Target {
        VALUABLE, TRASH
    }

    private Target target = Target.VALUABLE;
    private boolean cleaning;
    private BlockPos targetChest;
    private final java.util.EnumMap<Target, BlockPos> confirmed = new java.util.EnumMap<>(Target.class);
    private final java.util.EnumMap<Target, Set<BlockPos>> rejected = new java.util.EnumMap<>(Target.class);
    private final Set<Target> missingWarned = java.util.EnumSet.noneOf(Target.class);
    private int openTries;
    private boolean farWarned;
    private int lastMovedSlot = -1;
    private int stuckClicks;

    @Override
    protected void onEnable() {
        enabledAt = System.currentTimeMillis();
        deposited.clear();
        reset();
        confirmed.clear();
        rejected.clear();
        missingWarned.clear();
    }

    @Override
    protected void onDisable() {
        if (state == State.DEPOSITING || state == State.WAITING_OPEN) {
            closeScreen();
        }
        stopMining();
        reset();
    }

    private void reset() {
        state = State.IDLE;
        targetChest = null;
        cleaning = false;
        farmAnarchy = 0;
        joinTries = 0;
        openTries = 0;
        farWarned = false;
        lastMovedSlot = -1;
        stuckClicks = 0;
        timer.reset();
        idleTimer.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        targetChest = null;
        rejected.clear();
        confirmed.clear();
        missingWarned.clear();
        cleaning = false;
        if (state != State.HOMING) homeTried = false;
        mineTarget = null;
        oreCache.clear();
        unreachable.clear();
        protectedBlocks.clear();
        noDiamondSince = 0L;
        releaseKeys();
        if (state != State.JOINING && state != State.SETTLING) {
            state = State.IDLE;
        }
    }


    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        switch (state) {
            case IDLE -> tickIdle();
            case JOINING -> tickJoining();
            case SETTLING -> {
                if (timer.hasTimePassed(2500)) {
                    if (!joiningStorage) say("§aНа анархии " + targetAnarchy() + ", продолжаю");
                    joiningStorage = false;
                    state = State.IDLE;
                    fastIdle = true;
                }
            }
            case HOMING -> {
                releaseKeys();
                if (timer.hasTimePassed(9000)) {
                    state = State.FINDING_CHEST;
                    timer.reset();
                }
            }
            case THROWING -> tickThrowing();
            case WARPING -> tickWarping();
            case REPAIR_BUY -> tickRepairBuy();
            case REPAIR_FIX -> tickRepairFix();
            case MINING -> tickMining();
            case FINDING_CHEST -> tickFindChest();
            case OPENING -> tickOpening();
            case WAITING_OPEN -> tickWaitingOpen();
            case DEPOSITING -> tickDepositing();
            case CLOSING -> {
                closeScreen();
                state = State.IDLE;
                idleTimer.reset();
            }
        }
    }

    private final StopGPT screenTimer = new StopGPT();

    private void tickIdle() {
        if (mc.currentScreen == null) {
            screenTimer.reset();
        } else if (mc.currentScreen instanceof GenericContainerScreen && screenTimer.hasTimePassed(3000)) {
            mc.player.closeHandledScreen();
        }
        if (mc.currentScreen != null || (!fastIdle && !idleTimer.hasTimePassed(1000))) return;
        fastIdle = false;

        if (!missingWarned.isEmpty() && retryTimer.hasTimePassed(10000)) {
            missingWarned.clear();
        }
        if (junkDue()) {
            state = State.THROWING;
            timer.reset();
            nextDelay = 0;
            return;
        }
        if (!cleaning && depositDue()) {
            cleaning = hasItems(Target.VALUABLE) || hasItems(Target.TRASH);
            if (cleaning) {
                refillTried = false;
                refillAttempts = 0;
            }
        }
        if (!cleaning && !refillTried && !rowReady() && !missingWarned.contains(Target.VALUABLE)) {
            cleaning = true;
        }
        if (cleaning) {
            int sa = storageAnarchyNumber();
            boolean anyLeft = (hasItems(Target.VALUABLE) && !missingWarned.contains(Target.VALUABLE))
                    || (hasItems(Target.TRASH) && !missingWarned.contains(Target.TRASH))
                    || (!refillTried && !rowReady() && !missingWarned.contains(Target.VALUABLE));
            if (anyLeft && sa > 0 && ServerUtil.getAnarchy() != sa) {
                if (farmAnarchy == 0) farmAnarchy = ServerUtil.getAnarchy();
                joiningStorage = true;
                joinTries = 0;
                sendJoin();
                state = State.JOINING;
                return;
            }
            for (Target t : Target.values()) {
                if (hasItems(t) && !missingWarned.contains(t)) {
                    startDeposit(t);
                    return;
                }
            }
            if (!refillTried && !rowReady() && !missingWarned.contains(Target.VALUABLE)) {
                startDeposit(Target.VALUABLE);
                return;
            }
            cleaning = false;
            homeTried = false;
        }

        if (farmAnarchy > 0 && ServerUtil.getAnarchy() != farmAnarchy) {
            joiningStorage = false;
            joinTries = 0;
            sendJoin();
            state = State.JOINING;
            return;
        }

        if (mine.getValue() && region() != null) {
            if (!nearMine()) {
                warpTries = 0;
                sendWarp();
                state = State.WARPING;
                return;
            }
            state = State.MINING;
            stuckTimer.reset();
            emptyTimer.reset();
        }
    }

    private boolean regionHasDiamonds(Box box) {
        if (box == null || mc.world == null) return false;
        for (int x = (int) box.minX; x < (int) box.maxX; x++) {
            for (int y = (int) box.minY; y < (int) box.maxY; y++) {
                for (int z = (int) box.minZ; z < (int) box.maxZ; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (isDiamond(mc.world.getBlockState(p).getBlock())
                            && !unreachable.containsKey(p) && safeToOpen(p)) return true;
                }
            }
        }
        return false;
    }

    private boolean homeTried;

    private static final int FREE_SLOTS_LEFT = 2;
    private static final int DIAMOND_DEPOSIT = 9 * 64;
    private static final int GOLD_DEPOSIT = 9 * 64;

    private boolean depositDue() {
        return diamondCount() >= DIAMOND_DEPOSIT || goldCount() >= GOLD_DEPOSIT;
    }

    private int goldCount() {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            Item item = st.getItem();
            if (item == Items.GOLD_INGOT || item == Items.RAW_GOLD || item == Items.GOLD_ORE
                    || item == Items.DEEPSLATE_GOLD_ORE || item == Items.NETHER_GOLD_ORE
                    || item == Items.GOLD_NUGGET) {
                n += st.getCount();
            } else if (item == Items.GOLD_BLOCK || item == Items.RAW_GOLD_BLOCK) {
                n += st.getCount() * 9;
            }
        }
        return n;
    }

    private int diamondCount() {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isOf(Items.DIAMOND) || st.isOf(Items.DIAMOND_ORE) || st.isOf(Items.DEEPSLATE_DIAMOND_ORE)) n += st.getCount();
            else if (st.isOf(Items.DIAMOND_BLOCK)) n += st.getCount() * 9;
        }
        return n;
    }

    private int trashSlots() {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            if (isTrash(mc.player.getInventory().getStack(i))) n++;
        }
        return n;
    }

    private int valuableSlots() {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            if (!isRowDiamond(i) && isValuable(mc.player.getInventory().getStack(i))) n++;
        }
        return n;
    }

    private void startDeposit(Target t) {
        refillClicks = null;
        target = t;
        state = State.FINDING_CHEST;
        timer.reset();
        openTries = 0;
        farWarned = false;
    }


    private int farmAnarchy;
    private static final int[] FARM_ANARCHIES = {
            101, 102, 103, 104, 105, 106, 107, 108,
            201, 202, 203, 204, 205, 206, 207, 208, 209, 210,
            301, 302, 303, 304, 305, 501, 502, 503, 601, 602, 603
    };

    private boolean nextFarmAnarchy() {
        int current = farmAnarchy > 0 ? farmAnarchy : ServerUtil.getAnarchy();
        for (int i = 0; i < FARM_ANARCHIES.length; i++) {
            if (FARM_ANARCHIES[i] == current) {
                farmAnarchy = FARM_ANARCHIES[(i + 1) % FARM_ANARCHIES.length];
                return true;
            }
        }
        farmAnarchy = FARM_ANARCHIES[0];
        return true;
    }

    private int targetAnarchy() {
        return farmAnarchy > 0 ? farmAnarchy : ServerUtil.getAnarchy();
    }

    private boolean joiningStorage;

    private int joinTarget() {
        return joiningStorage ? storageAnarchyNumber() : targetAnarchy();
    }

    private int storageAnarchyNumber() {
        String v = storageAnarchy.getValue() == null ? "" : storageAnarchy.getValue().replaceAll("[^0-9]", "");
        if (v.isEmpty()) return 0;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void sendJoin() {
        joinTries++;
        mc.player.networkHandler.sendChatCommand("an" + joinTarget());
        timer.reset();
        if (joinTries == 1) say((joiningStorage ? "Иду на склад, анархия " : "Захожу на анархию ") + joinTarget() + "…");
    }

    private void tickJoining() {
        if (ServerUtil.getAnarchy() == joinTarget()) {
            state = State.SETTLING;
            timer.reset();
            return;
        }
        if (!timer.hasTimePassed(JOIN_RETRY_MS)) return;
        if (joinTries >= JOIN_MAX_TRIES) {
            if (joiningStorage) {
                say("§cНе пускает на анархию склада " + joinTarget() + ", копаю дальше");
                joiningStorage = false;
                cleaning = false;
                missingWarned.add(Target.VALUABLE);
                missingWarned.add(Target.TRASH);
                retryTimer.reset();
                state = State.IDLE;
                return;
            }
            int failed = targetAnarchy();
            nextFarmAnarchy();
            joinTries = 0;
            say("§cНе зашёл на анархию " + failed + ", пробую " + targetAnarchy());
        }
        sendJoin();
    }


    private boolean hasItems(Target t) {
        for (int i = 0; i < 36; i++) {
            if (isRowDiamond(i)) continue;
            if (matches(t, mc.player.getInventory().getStack(i))) return true;
        }
        return false;
    }

    private boolean isRowDiamond(int invSlot) {
        ItemStack stack = mc.player.getInventory().getStack(invSlot);
        return stack.getCount() == 1 && ((invSlot >= 9 && invSlot < 18 && stack.isOf(Items.DIAMOND))
                || (invSlot >= 27 && invSlot < 36 && stack.isOf(Items.GOLD_INGOT)));
    }

    private boolean matches(Target t, ItemStack stack) {
        return t == Target.VALUABLE ? isValuable(stack) : isTrash(stack);
    }

    private boolean isValuable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item == Items.DIAMOND || item == Items.DIAMOND_ORE
                || item == Items.DEEPSLATE_DIAMOND_ORE || item == Items.DIAMOND_BLOCK) {
            return true;
        }
        if (item == Items.GOLD_INGOT || item == Items.RAW_GOLD
                || item == Items.GOLD_ORE || item == Items.DEEPSLATE_GOLD_ORE || item == Items.NETHER_GOLD_ORE
                || item == Items.GOLD_NUGGET || item == Items.GOLD_BLOCK || item == Items.RAW_GOLD_BLOCK) {
            return true;
        }
        return loot.getValue("Древние обломки") && (item == Items.ANCIENT_DEBRIS || item == Items.NETHERITE_SCRAP);
    }

    private boolean isTrash(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (trash.getValue("Лазурит") && (item == Items.LAPIS_LAZULI || item == Items.LAPIS_ORE
                || item == Items.DEEPSLATE_LAPIS_ORE || item == Items.LAPIS_BLOCK)) {
            return true;
        }
        if (trash.getValue("Редстоун") && (item == Items.REDSTONE || item == Items.REDSTONE_ORE
                || item == Items.DEEPSLATE_REDSTONE_ORE || item == Items.REDSTONE_BLOCK)) {
            return true;
        }
        if (item == Items.IRON_INGOT || item == Items.RAW_IRON || item == Items.IRON_ORE
                || item == Items.DEEPSLATE_IRON_ORE || item == Items.RAW_IRON_BLOCK || item == Items.IRON_NUGGET
                || item == Items.COPPER_INGOT || item == Items.RAW_COPPER || item == Items.COPPER_ORE
                || item == Items.DEEPSLATE_COPPER_ORE || item == Items.QUARTZ || item == Items.EMERALD) {
            return true;
        }
        return trash.getValue("Уголь") && (item == Items.COAL || item == Items.COAL_ORE
                || item == Items.DEEPSLATE_COAL_ORE || item == Items.COAL_BLOCK);
    }


    private static final Set<Item> JUNK_BLOCKS = Set.of(
            Items.COBBLESTONE, Items.STONE, Items.COBBLED_DEEPSLATE, Items.DEEPSLATE,
            Items.DIRT, Items.ROOTED_DIRT, Items.GRAVEL, Items.FLINT, Items.SAND, Items.SANDSTONE,
            Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF, Items.CALCITE,
            Items.DRIPSTONE_BLOCK, Items.POINTED_DRIPSTONE, Items.SMOOTH_BASALT,
            Items.NETHERRACK, Items.BASALT, Items.BLACKSTONE, Items.SOUL_SAND, Items.SOUL_SOIL,
            Items.END_STONE, Items.CLAY_BALL, Items.MOSS_BLOCK, Items.GLOW_LICHEN);

    private boolean isJunkBlock(ItemStack stack) {
        return stack != null && !stack.isEmpty() && JUNK_BLOCKS.contains(stack.getItem());
    }

    private final StopGPT junkTimer = new StopGPT();
    private final StopGPT lootSortTimer = new StopGPT();

    private void organizeMiningLoot() {
        if (mc.player == null || mc.interactionManager == null || mc.currentScreen != null
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !lootSortTimer.hasTimePassed(650)) return;
        var handler = mc.player.playerScreenHandler;
        if (!handler.getCursorStack().isEmpty()) return;
        for (int kind = 0; kind < 2; kind++) {
            Item wanted = kind == 0 ? Items.DIAMOND : Items.GOLD_INGOT;
            int start = kind == 0 ? 9 : 27;
            for (int source = 0; source < 36; source++) {
                if (source >= start && source < start + 9) continue;
                if (!mc.player.getInventory().getStack(source).isOf(wanted)) continue;
                for (int dest = start; dest < start + 9; dest++) {
                    if (mc.player.getInventory().getStack(dest).isOf(wanted)) continue;
                    int from = source < 9 ? 36 + source : source;
                    mc.interactionManager.clickSlot(handler.syncId, from, 0, SlotActionType.PICKUP, mc.player);
                    mc.interactionManager.clickSlot(handler.syncId, dest, 0, SlotActionType.PICKUP, mc.player);
                    if (!handler.getCursorStack().isEmpty())
                        mc.interactionManager.clickSlot(handler.syncId, from, 0, SlotActionType.PICKUP, mc.player);
                    lootSortTimer.reset();
                    return;
                }
            }
        }
    }

    private boolean hasDiamondOrGoldCapacity() {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) return true;
            if (stack.getCount() >= stack.getMaxCount()) continue;
            Item item = stack.getItem();
            if (item == Items.DIAMOND || item == Items.DIAMOND_ORE
                    || item == Items.DEEPSLATE_DIAMOND_ORE || item == Items.DIAMOND_BLOCK
                    || item == Items.GOLD_INGOT || item == Items.RAW_GOLD
                    || item == Items.GOLD_ORE || item == Items.DEEPSLATE_GOLD_ORE
                    || item == Items.NETHER_GOLD_ORE || item == Items.GOLD_NUGGET
                    || item == Items.GOLD_BLOCK || item == Items.RAW_GOLD_BLOCK) {
                return true;
            }
        }
        return false;
    }

    private boolean junkDue() {
        if (!hasJunkBlocks()) return false;
        if (hasDiamondOrGoldCapacity()) return false;
        return junkTimer.hasTimePassed(120_000L) || emptySlots() <= FREE_SLOTS_LEFT + 1;
    }

    private boolean hasJunkBlocks() {
        if (!throwBlocks.getValue()) return false;
        for (int i = 0; i < 36; i++) {
            if (isJunkBlock(mc.player.getInventory().getStack(i))) return true;
        }
        return false;
    }

    private void tickThrowing() {
        if (mc.currentScreen != null) {
            state = State.IDLE;
            return;
        }
        if (hasDiamondOrGoldCapacity()) {
            junkTimer.reset();
            state = State.IDLE;
            fastIdle = true;
            return;
        }
        if (!timer.hasTimePassed(nextDelay)) return;
        var handler = mc.player.playerScreenHandler;
        for (int i = 9; i <= 44; i++) {
            if (isJunkBlock(handler.getSlot(i).getStack())) {
                mc.interactionManager.clickSlot(handler.syncId, i, 1, SlotActionType.THROW, mc.player);
                float base = clickDelay.getValue();
                nextDelay = (long) MathUtil.random(base, base * 1.35f);
                timer.reset();
                return;
            }
        }
        junkTimer.reset();
        state = State.IDLE;
        fastIdle = true;
    }


    private static final int BOTTLES_NEEDED = 192;

    private final StopGPT repairTimer = new StopGPT();
    private long repairDelay;
    private int repairPhase;
    private int buyFails;
    private int lastBottleCount;
    private int lastBuySlot = -1;
    private int refreshClicks;
    private int repairPickSlot = -1;
    private int repairBottleHotbar = -1;
    private int thrown;
    private int durabilityAtStart;

    private int pickaxeSlot() {
        int best = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (!s.isIn(net.minecraft.registry.tag.ItemTags.PICKAXES)) continue;
            if (best < 0 || s.getMaxDamage() - s.getDamage() > mc.player.getInventory().getStack(best).getMaxDamage()
                    - mc.player.getInventory().getStack(best).getDamage()) {
                best = i;
            }
        }
        return best;
    }

    private static boolean isWorn(ItemStack s) {
        if (s == null || !s.isDamageable()) return false;
        int left = s.getMaxDamage() - s.getDamage();
        return left <= Math.max(40, s.getMaxDamage() * 4 / 100);
    }

    private int bottleCount() {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isOf(Items.EXPERIENCE_BOTTLE)) n += st.getCount();
        }
        return n;
    }

    private int emptySlots() {
        int n = 0;
        for (int i = 0; i < 36; i++) if (mc.player.getInventory().getStack(i).isEmpty()) n++;
        return n;
    }

    private void startRepair() {
        if (bottleCount() > 0) {
            say("Кирка почти сломана — чиню пузырьками");
            beginFix();
            return;
        }
        if (emptySlots() < 3 && (hasItems(Target.VALUABLE) || hasItems(Target.TRASH)) && missingWarned.isEmpty()) {
            cleaning = true;
            state = State.IDLE;
            fastIdle = true;
            return;
        }
        say("Кирка почти сломана — иду на аукцион за пузырьками опыта");
        state = State.REPAIR_BUY;
        repairPhase = 0;
        buyFails = 0;
        refreshClicks = 0;
        lastBuySlot = -1;
        repairTimer.reset();
        repairDelay = (long) MathUtil.random(900f, 1800f);
    }

    private void tickRepairBuy() {
        if (!repairTimer.hasTimePassed(repairDelay)) return;
        switch (repairPhase) {
            case 0 -> {
                if (mc.currentScreen != null) mc.player.closeHandledScreen();
                mc.player.networkHandler.sendChatCommand("ah search Пузырек опыта");
                repairPhase = 1;
                nextRepairStep(6000);
            }
            case 1 -> {
                if (mc.currentScreen instanceof GenericContainerScreen) {
                    repairPhase = 2;
                    nextRepairStep((long) MathUtil.random(500f, 900f));
                } else if (repairTimer.hasTimePassed(6000)) {
                    if (++buyFails >= 3) {
                        finishBuy("§cАукцион не открывается");
                    } else {
                        repairPhase = 0;
                        nextRepairStep(2000);
                    }
                }
            }
            case 2 -> buyStep();
            case 3 -> {
                int now = bottleCount();
                if (now > lastBottleCount) {
                    buyFails = 0;
                } else if (++buyFails >= 3) {
                    finishBuy("§cНе получается купить (нет денег?)");
                    return;
                }
                repairPhase = 2;
                nextRepairStep((long) MathUtil.random(350f, 700f));
            }
        }
    }

    private long auctionLotPrice(ItemStack stack) {
        for (var text : stack.getTooltip(net.minecraft.item.Item.TooltipContext.DEFAULT, mc.player, net.minecraft.item.tooltip.TooltipType.BASIC)) {
            String line = text.getString().replaceAll("§.", "");
            String lower = line.toLowerCase(Locale.ROOT);
            if (!lower.contains("цена") && !lower.contains("стоимость") && !lower.contains("$")) continue;
            var match = java.util.regex.Pattern.compile("[0-9][0-9 ,.\\u00a0]*").matcher(line);
            if (match.find()) {
                try { return Long.parseLong(match.group().replaceAll("[^0-9]", "")); }
                catch (NumberFormatException ignored) { }
            }
        }
        return Long.MAX_VALUE;
    }

    private void buyStep() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            repairPhase = 0;
            nextRepairStep(1500);
            return;
        }
        if (bottleCount() >= BOTTLES_NEEDED || emptySlots() == 0) {
            finishBuy(null);
            return;
        }
        var handler = screen.getScreenHandler();
        int top = Math.min(45, Math.max(0, handler.slots.size() - 36));
        double cheapest = Double.MAX_VALUE;
        int bestSlot = -1;
        for (int i = 0; i < top; i++) {
            ItemStack st = handler.getSlot(i).getStack();
            if (!st.isOf(Items.EXPERIENCE_BOTTLE) || i == lastBuySlot) continue;
            long price = auctionLotPrice(st);
            if (price <= 0L || price == Long.MAX_VALUE) continue;
            double unit = (double) price / Math.max(1, st.getCount());
            if (unit < cheapest) {
                cheapest = unit;
                bestSlot = i;
            }
        }
        if (bestSlot < 0) {
            int refresh = -1;
            for (int i = top; i < handler.slots.size() - 36; i++) {
                if (handler.getSlot(i).getStack().getName().getString().toLowerCase(Locale.ROOT).contains("обновить")) refresh = i;
            }
            if (refresh >= 0 && refreshClicks++ < 2) {
                mc.interactionManager.clickSlot(handler.syncId, refresh, 0, SlotActionType.PICKUP, mc.player);
                lastBuySlot = -1;
                nextRepairStep((long) MathUtil.random(900f, 1500f));
                return;
            }
            finishBuy(bottleCount() > 0 ? null : "§cНа аукционе нет пузырьков опыта");
            return;
        }
        lastBottleCount = bottleCount();
        lastBuySlot = bestSlot;
        mc.interactionManager.clickSlot(handler.syncId, bestSlot, 0, SlotActionType.QUICK_MOVE, mc.player);
        repairPhase = 3;
        nextRepairStep((long) MathUtil.random(600f, 950f));
    }

    private void finishBuy(String error) {
        if (mc.currentScreen instanceof GenericContainerScreen) mc.player.closeHandledScreen();
        if (bottleCount() > 0) {
            say("Купил " + bottleCount() + " пузырьков, чиню кирку");
            beginFix();
            return;
        }
        say(error == null ? "§cНе смог купить пузырьки" : error);
        setEnabled(false);
    }

    private void nextRepairStep(long delay) {
        repairTimer.reset();
        repairDelay = delay;
    }

    private void beginFix() {
        state = State.REPAIR_FIX;
        repairPhase = 0;
        thrown = 0;
        repairPickSlot = pickaxeSlot();
        repairBottleHotbar = -1;
        nextRepairStep((long) MathUtil.random(400f, 800f));
    }

    private void tickRepairFix() {
        if (mc.currentScreen != null) mc.player.closeHandledScreen();
        if (!repairTimer.hasTimePassed(repairDelay)) return;
        var inv = mc.player.getInventory();
        int sync = mc.player.playerScreenHandler.syncId;
        switch (repairPhase) {
            case 0 -> {
                if (repairPickSlot < 0) {
                    endFix("§cКирка пропала");
                    return;
                }
                mc.interactionManager.clickSlot(sync, 36 + repairPickSlot, 40, SlotActionType.SWAP, mc.player);
                repairPhase = 1;
                nextRepairStep((long) MathUtil.random(250f, 450f));
            }
            case 1 -> {
                ItemStack off = mc.player.getOffHandStack();
                if (!off.isIn(net.minecraft.registry.tag.ItemTags.PICKAXES)) {
                    endFix("§cНе получилось взять кирку во вторую руку");
                    return;
                }
                durabilityAtStart = off.getMaxDamage() - off.getDamage();
                if (!prepareBottles()) {
                    endFix(null);
                    return;
                }
                repairPhase = 2;
                nextRepairStep((long) MathUtil.random(250f, 450f));
            }
            case 2 -> {
                ItemStack off = mc.player.getOffHandStack();
                if (!off.isIn(net.minecraft.registry.tag.ItemTags.PICKAXES) || off.getDamage() <= 2) {
                    endFix(null);
                    return;
                }
                if (thrown >= 64 && off.getMaxDamage() - off.getDamage() <= durabilityAtStart) {
                    endFix("§cКирка не чинится — на ней нет «Починки»?");
                    return;
                }
                if (!inv.getStack(repairBottleHotbar).isOf(Items.EXPERIENCE_BOTTLE) && !prepareBottles()) {
                    endFix(null);
                    return;
                }
                inv.setSelectedSlot(repairBottleHotbar);
                if (silentLook(mc.player.getYaw(), 90f) > 10f) return;
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                mc.player.swingHand(Hand.MAIN_HAND);
                thrown++;
                nextRepairStep((long) MathUtil.random(140f, 260f));
            }
        }
    }

    private boolean prepareBottles() {
        var inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (i != repairPickSlot && inv.getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) {
                repairBottleHotbar = i;
                return true;
            }
        }
        int from = -1;
        for (int i = 9; i < 36; i++) {
            if (inv.getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) {
                from = i;
                break;
            }
        }
        if (from < 0) return false;
        int to = repairPickSlot == 8 ? 7 : 8;
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, from, to, SlotActionType.SWAP, mc.player);
        repairBottleHotbar = to;
        return true;
    }

    private void endFix(String error) {
        if (repairPickSlot >= 0 && mc.player.getOffHandStack().isIn(net.minecraft.registry.tag.ItemTags.PICKAXES)) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, 36 + repairPickSlot, 40, SlotActionType.SWAP, mc.player);
            mc.player.getInventory().setSelectedSlot(repairPickSlot);
        }
        if (error != null) {
            say(error);
            setEnabled(false);
            return;
        }
        int pick = pickaxeSlot();
        if (pick >= 0 && isWorn(mc.player.getInventory().getStack(pick))) {
            if (bottleCount() == 0) {
                startRepair();
                return;
            }
        }
        say("§aКирка починена, копаю дальше");
        state = State.IDLE;
        fastIdle = true;
    }


    private int warpTries;
    private final StopGPT warpTimer = new StopGPT();

    private boolean nearMine() {
        return region().expand(24.0).contains(mc.player.getEntityPos());
    }

    private void sendWarp() {
        stopMining();
        warpTries++;
        mc.player.networkHandler.sendChatCommand("warp mine");
        warpTimer.reset();
    }

    private void tickWarping() {
        if (nearMine()) {
            state = State.MINING;
            stuckTimer.reset();
            return;
        }
        releaseKeys();
        if (!warpTimer.hasTimePassed(9000)) return;
        if (warpTries >= 3) {
            say("§cНе получилось телепортироваться на /warp mine");
            state = State.IDLE;
            idleTimer.reset();
            return;
        }
        sendWarp();
    }


    private static final RenderPipeline BOX_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/automine/box"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build());
    private static final RenderLayer BOX_LAYER = RenderLayer.of("automine_box",
            RenderSetup.builder(BOX_PIPELINE).expectedBufferSize(1 << 12).build());

    private final BufferAllocator allocator = new BufferAllocator(1 << 16);
    private final StopGPT stuckTimer = new StopGPT();
    private final StopGPT emptyTimer = new StopGPT();
    private static final long ORE_LOAD_WAIT_MS = 6000L;
    private boolean oreFound;
    private final Map<BlockPos, Long> unreachable = new HashMap<>();
    private boolean fastIdle;
    private BlockPos mineTarget;
    private Direction mineFace;
    private BlockPos walkTarget;
    private boolean emptyWarned, fullWarned;
    private Vec3d lastPos;

    private static final Box REGION = new Box(69, 76, -9, 90, 86, 12);

    private Box region() {
        return REGION;
    }

    private boolean wantsCleaning() {
        if (junkDue()) return true;
        if (!depositDue()) return false;
        return (hasItems(Target.VALUABLE) && !missingWarned.contains(Target.VALUABLE))
                || (hasItems(Target.TRASH) && !missingWarned.contains(Target.TRASH));
    }

    private void tickMining() {
        Box box = region();
        if (!mine.getValue() || box == null || mc.currentScreen != null) {
            stopMining();
            state = State.IDLE;
            return;
        }
        organizeMiningLoot();
        if (mc.player.age % 10 == 0) {
            if ((farmAnarchy > 0 && ServerUtil.getAnarchy() != farmAnarchy) || wantsCleaning()) {
                stopMining();
                state = State.IDLE;
                fastIdle = true;
                return;
            }
        }
        if (mc.player.getInventory().getEmptySlot() == -1 && !hasJunkBlocks()) {
            if (!fullWarned) {
                fullWarned = true;
                say("§eИнвентарь полон, а сундуки вне досягаемости — жду");
            }
            stopMining();
            return;
        }
        fullWarned = false;

        int pick = pickaxeSlot();
        if (pick < 0) {
            say("§cНет кирки на хотбаре — выключаюсь");
            setEnabled(false);
            return;
        }
        if (isWorn(mc.player.getInventory().getStack(pick))) {
            stopMining();
            startRepair();
            return;
        }

        long now = System.currentTimeMillis();
        unreachable.values().removeIf(t -> now - t > 30000L);

        oreFound = false;
        boolean busy = tickOres(box);
        if (oreFound) {
            emptyWarned = false;
            emptyTimer.reset();
        }
        if (busy && oreFound) return;
        stopMining();
        if (!emptyTimer.hasTimePassed(ORE_LOAD_WAIT_MS)) return;
        int refill = mineRefillSeconds();
        if (refill >= 0 && refill < 60) {
            if (!refillWaitWarned) {
                refillWaitWarned = true;
                say("Шахта обновится через " + refill + " сек — жду");
            }
            return;
        }
        refillWaitWarned = false;
        nextFarmAnarchy();
        say("Руд в шахте не видно — проверяю анархию " + farmAnarchy);
        emptyTimer.reset();
        state = State.IDLE;
        fastIdle = true;
        return;
    }



    private boolean refillWaitWarned;

    private boolean refillSoon() {
        int t = mineRefillSeconds();
        return t >= 0 && t < 60;
    }
    private static final java.util.regex.Pattern MINE_TIME = java.util.regex.Pattern.compile("^(\\d{1,2}):(\\d{2})$");

    private int mineRefillSeconds() {
        List<net.minecraft.entity.decoration.ArmorStandEntity> stands = new ArrayList<>();
        for (net.minecraft.entity.Entity en : mc.world.getEntities()) {
            if (en instanceof net.minecraft.entity.decoration.ArmorStandEntity a && a.hasCustomName()
                    && a.squaredDistanceTo(mc.player) < 120 * 120) stands.add(a);
        }
        double titleY = Double.NaN;
        double tx = 0, tz = 0;
        for (var a : stands) {
            String n = Formatting.strip(a.getName().getString()).toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "");
            if (n.contains("автошахт")) { titleY = a.getY(); tx = a.getX(); tz = a.getZ(); break; }
        }
        if (Double.isNaN(titleY)) return -1;
        int best = -1;
        double bestD = 4.0;
        for (var a : stands) {
            if (Math.abs(a.getX() - tx) > 1.5 || Math.abs(a.getZ() - tz) > 1.5) continue;
            var m = MINE_TIME.matcher(Formatting.strip(a.getName().getString()).trim());
            if (!m.matches()) continue;
            double d = Math.abs(a.getY() - titleY);
            if (d < bestD) {
                bestD = d;
                best = Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
            }
        }
        return best;
    }

    private final Set<BlockPos> protectedBlocks = new HashSet<>();
    private BlockPos breakingPos;
    private long breakingSince;

    private void breakTarget(Vec3d eye) {
        if (!mineTarget.equals(breakingPos)) {
            breakingPos = mineTarget.toImmutable();
            breakingSince = System.currentTimeMillis();
        } else if (System.currentTimeMillis() - breakingSince > 4500L) {
            protectedBlocks.add(breakingPos);
            unreachable.put(breakingPos, System.currentTimeMillis());
            mc.interactionManager.cancelBlockBreaking();
            mineTarget = null;
            breakingPos = null;
            return;
        }
        selectBestTool(mc.world.getBlockState(mineTarget));
        Vec3d aim = aimPoint(mineTarget, mineFace);
        double dx = aim.x - eye.x, dy = aim.y - eye.y, dz = aim.z - eye.z;
        float yaw = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        float pitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -90f, 90f);
        if (silentLook(yaw, pitch) > 14.0f) return;
        mc.interactionManager.updateBlockBreakingProgress(mineTarget, mineFace == null ? Direction.UP : mineFace);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private float silentLook(float yaw, float pitch) {
        Rotation cur = new Rotation(mc.player);
        float delta = cur.getDelta(new Rotation(yaw, pitch));
        float ease = MathHelper.clamp(delta / 30f, 0.55f, 1f);
        float yawSpeed = MathUtil.random(30f, 45f) * ease;
        float pitchSpeed = MathUtil.random(22f, 34f) * ease;
        float jitterY = MathUtil.random(-0.6f, 0.6f), jitterP = MathUtil.random(-0.4f, 0.4f);
        RotationProcess.update(new Rotation(yaw + jitterY, MathHelper.clamp(pitch + jitterP, -90f, 90f)),
                yawSpeed, pitchSpeed, 30f, 24f, 4, 60, false);
        return new Rotation(mc.player).getDelta(new Rotation(yaw, pitch));
    }

    private static Vec3d aimPoint(BlockPos pos, Direction face) {
        Vec3d c = Vec3d.ofCenter(pos);
        if (face == null) return c;
        return c.add(face.getOffsetX() * 0.45, face.getOffsetY() * 0.45, face.getOffsetZ() * 0.45);
    }

    private boolean isClimbable(BlockPos pos) {
        var st = mc.world.getBlockState(pos);
        return st.isOf(Blocks.LADDER) || st.isOf(Blocks.VINE) || st.isOf(Blocks.SCAFFOLDING)
                || st.isOf(Blocks.TWISTING_VINES) || st.isOf(Blocks.WEEPING_VINES);
    }

    private boolean solid(BlockPos pos) {
        return !mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty();
    }

    private boolean isMineable(BlockPos pos) {
        if (protectedBlocks.contains(pos)) return false;
        BlockState st = mc.world.getBlockState(pos);
        if (st.isAir() || !st.getFluidState().isEmpty()) return false;
        if (st.getHardness(mc.world, pos) < 0) return false;
        if (mc.world.getBlockEntity(pos) != null) return false;
        if (isWood(st)) return false;
        if (st.calcBlockBreakingDelta(mc.player, mc.world, pos) <= 0f) return false;
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue;
            if (!mc.world.getBlockState(pos.offset(d)).getFluidState().isEmpty()) return false;
        }
        return true;
    }

    private static boolean isWood(BlockState st) {
        return st.isIn(net.minecraft.registry.tag.BlockTags.CLIMBABLE)
                || st.isIn(net.minecraft.registry.tag.BlockTags.LOGS)
                || st.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)
                || st.isIn(net.minecraft.registry.tag.BlockTags.PLANKS)
                || st.isIn(net.minecraft.registry.tag.BlockTags.WOODEN_FENCES)
                || st.isIn(net.minecraft.registry.tag.BlockTags.WOODEN_SLABS)
                || st.isIn(net.minecraft.registry.tag.BlockTags.WOODEN_STAIRS);
    }

    private Direction visibleFace(Vec3d eye, BlockPos pos) {
        Box b = new Box(pos).contract(0.05);
        for (int i = -1; i < 8; i++) {
            Vec3d point = i < 0 ? b.getCenter() : new Vec3d(
                    (i & 1) == 0 ? b.minX : b.maxX,
                    (i & 2) == 0 ? b.minY : b.maxY,
                    (i & 4) == 0 ? b.minZ : b.maxZ);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, point,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) return hit.getSide();
        }
        return null;
    }

    private void selectBestTool(BlockState st) {
        var inv = mc.player.getInventory();
        int best = inv.getSelectedSlot();
        float bestSpeed = isWorn(inv.getStack(best)) ? -1f : inv.getStack(best).getMiningSpeedMultiplier(st);
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            if (isWorn(s)) continue;
            float sp = s.getMiningSpeedMultiplier(st);
            if (sp > bestSpeed + 0.01f) {
                bestSpeed = sp;
                best = i;
            }
        }
        if (best != inv.getSelectedSlot()) inv.setSelectedSlot(best);
    }

    private void stopMining() {
        releaseKeys();
        if (mineTarget != null && mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
        mineTarget = null;
        walkTarget = null;
        oreTarget = null;
        breakingPos = null;
    }

    private void releaseKeys() {
        if (mc.options == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
        mc.options.sneakKey.setPressed(false);
    }


    private final List<BlockPos> oreCache = new ArrayList<>();
    private BlockPos oreTarget;

    private boolean isWantedOre(BlockState st) {
        Block b = st.getBlock();
        return b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE || b == Blocks.ANCIENT_DEBRIS
                || b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE;
    }

    private static boolean isDiamond(Block b) {
        return b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE;
    }

    private boolean isDiamondAt(BlockPos p) {
        return isDiamond(mc.world.getBlockState(p).getBlock());
    }

    private long noDiamondSince;

    private boolean goldTimeLeft() {
        return noDiamondSince != 0L && System.currentTimeMillis() - noDiamondSince < 150_000L;
    }

    private boolean nearGold(Vec3d eye, BlockPos p) {
        Block b = mc.world.getBlockState(p).getBlock();
        if (b != Blocks.GOLD_ORE && b != Blocks.DEEPSLATE_GOLD_ORE && b != Blocks.NETHER_GOLD_ORE) return false;
        double r = reach.getValue() + 1.5;
        return eye.squaredDistanceTo(Vec3d.ofCenter(p)) <= r * r && Math.abs(p.getY() - mc.player.getBlockY()) <= 2;
    }

    private boolean candidate(BlockPos p) {
        return !unreachable.containsKey(p) && isWantedOre(mc.world.getBlockState(p)) && safeToOpen(p);
    }

    private static int oreColor(Block b) {
        if (b == Blocks.ANCIENT_DEBRIS) return 0xFFB0603A;
        if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE) return 0xFFFFD84A;
        return 0xFF35E6FF;
    }

    private void scanOres(Box box) {
        oreCache.clear();
        for (int x = (int) box.minX; x < (int) box.maxX; x++) {
            for (int y = (int) box.minY; y < (int) box.maxY; y++) {
                for (int z = (int) box.minZ; z < (int) box.maxZ; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (isWantedOre(mc.world.getBlockState(p))) oreCache.add(p);
                }
            }
        }
    }

    private boolean tickOres(Box box) {
        if (oreCache.isEmpty() || mc.player.age % 20 == 0) scanOres(box);
        boolean anyDiamond = false;
        for (BlockPos p : oreCache) {
            if (isDiamondAt(p) && candidate(p)) {
                anyDiamond = true;
                break;
            }
        }
        if (anyDiamond) noDiamondSince = 0L;
        else if (noDiamondSince == 0L) noDiamondSince = System.currentTimeMillis();

        ItemEntity drop = nearestDrop(box);
        if (drop != null) {
            oreTarget = null;
            mineTarget = null;
            moveTowards(drop.getEntityPos(), drop.getBlockPos(), true);
            return true;
        }

        Vec3d eye = mc.player.getEyePos();
        if (oreTarget != null && (!isWantedOre(mc.world.getBlockState(oreTarget)) || unreachable.containsKey(oreTarget))) {
            oreTarget = null;
        }
        if (oreTarget != null && !isDiamondAt(oreTarget) && !nearGold(eye, oreTarget) && mc.player.age % 10 == 0) {
            for (BlockPos p : oreCache) {
                if (isDiamondAt(p) && candidate(p)) {
                    oreTarget = null;
                    mineTarget = null;
                    break;
                }
            }
        }
        if (oreTarget == null) {
            double best = Double.MAX_VALUE;
            for (BlockPos p : oreCache) {
                if (!candidate(p)) continue;
                double d = eye.squaredDistanceTo(Vec3d.ofCenter(p));
                if (p.getY() > mc.player.getBlockY() + 2) d += 64;
                if (!isDiamondAt(p) && !nearGold(eye, p)) d += 100000;
                if (d < best) {
                    best = d;
                    oreTarget = p;
                }
            }
        }
        if (oreTarget == null) return false;
        oreFound = true;

        double r = reach.getValue();
        Vec3d center = Vec3d.ofCenter(oreTarget);
        double dist = Math.sqrt(eye.squaredDistanceTo(center));
        boolean above = oreTarget.getY() >= mc.player.getBlockY() + 2;
        double hd = Math.hypot(center.x - mc.player.getX(), center.z - mc.player.getZ());
        if (dist > r && above && canJumpReach(eye, r, dist, hd)) {
            return jumpReach(eye, r);
        }
        if (dist <= r) {
            releaseKeys();
            if (mc.player.isClimbing()) mc.options.sneakKey.setPressed(true);
            Direction face = visibleFace(eye, oreTarget);
            if (face != null) {
                mineTarget = oreTarget;
                mineFace = face;
            } else {
                BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, center,
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
                BlockPos obstacle = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
                if (obstacle == null || !isMineable(obstacle)) {
                    unreachable.put(oreTarget, System.currentTimeMillis());
                    oreTarget = null;
                    mineTarget = null;
                    return true;
                }
                mineTarget = obstacle;
                mineFace = hit.getSide();
            }
            if (attemptFailed(mineTarget)) {
                giveUp();
                return true;
            }
            stuckTimer.reset();
            breakTarget(eye);
            return true;
        }

        mineTarget = null;
        moveTowards(center, oreTarget, true);
        return true;
    }

    private BlockPos attemptPos;
    private long attemptStart;
    private boolean triedJump;

    private boolean attemptFailed(BlockPos target) {
        long now = System.currentTimeMillis();
        if (!target.equals(attemptPos)) {
            attemptPos = target;
            attemptStart = now;
            triedJump = false;
            return false;
        }
        BlockState st = mc.world.getBlockState(target);
        float delta = st.calcBlockBreakingDelta(mc.player, mc.world, target);
        long need = delta > 0f ? (long) (Math.min(1f / delta, 400f) * 50f * 1.5f) : 20000L;
        return now - attemptStart > need + 2500L;
    }

    private void giveUp() {
        if (oreTarget != null) unreachable.put(oreTarget, System.currentTimeMillis());
        if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        oreTarget = null;
        mineTarget = null;
        attemptPos = null;
        triedJump = false;
        releaseKeys();
    }

    private boolean canJumpReach(Vec3d eye, double r, double dist, double hd) {
        if (dist > r + 1.0 || hd > 1.8) return false;
        if (!mc.player.isOnGround() && !mc.options.jumpKey.isPressed()) return false;
        BlockPos head = mc.player.getBlockPos().up(2);
        if (solid(head)) return false;
        Vec3d apex = eye.add(0, 1.15, 0);
        Vec3d c = Vec3d.ofCenter(oreTarget);
        if (apex.squaredDistanceTo(c) > r * r) return false;
        return visibleFace(apex, oreTarget) != null;
    }

    private boolean jumpReach(Vec3d eye, double r) {
        mc.options.forwardKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
        if (attemptFailed(oreTarget)) {
            giveUp();
            return true;
        }
        Vec3d center = Vec3d.ofCenter(oreTarget);
        Vec3d aim = aimPoint(oreTarget, Direction.DOWN);
        double dx = aim.x - eye.x, dy = aim.y - eye.y, dz = aim.z - eye.z;
        float yaw = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        float pitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -90f, 90f);
        mc.options.jumpKey.setPressed(mc.player.isOnGround());
        if (eye.squaredDistanceTo(center) <= r * r) {
            Direction face = visibleFace(eye, oreTarget);
            if (face != null) {
                mineTarget = oreTarget;
                mineFace = face;
                breakTarget(eye);
                stuckTimer.reset();
                return true;
            }
        }
        silentLook(yaw, pitch);
        stuckTimer.reset();
        return true;
    }

    private ItemEntity nearestDrop(Box box) {
        ItemEntity best = null;
        double bestD = 8.0 * 8.0;
        for (ItemEntity item : mc.world.getEntitiesByClass(ItemEntity.class, box.expand(2.0),
                it -> isValuable(it.getStack()) || isTrash(it.getStack()))) {
            if (unreachable.containsKey(item.getBlockPos())) continue;
            double d = item.squaredDistanceTo(mc.player);
            if (item.getStack().isOf(Items.DIAMOND)) d -= 1000;
            if (d < bestD) {
                bestD = d;
                best = item;
            }
        }
        return best;
    }

    private boolean safeToOpen(BlockPos p) {
        for (Direction d : Direction.values()) {
            if (!mc.world.getBlockState(p.offset(d)).getFluidState().isEmpty()) return false;
        }
        return true;
    }

    private void moveTowards(Vec3d goal, BlockPos key, boolean dig) {
        Vec3d pos = mc.player.getEntityPos();
        BlockPos feet = mc.player.getBlockPos();
        double dx = goal.x - pos.x, dz = goal.z - pos.z;
        double hd = Math.sqrt(dx * dx + dz * dz);

        if (!key.equals(walkTarget)) {
            walkTarget = key;
            stuckTimer.reset();
            lastPos = pos;
        }

        if (hd > 0.7) {
            Direction step = Math.abs(dx) > Math.abs(dz)
                    ? (dx > 0 ? Direction.EAST : Direction.WEST)
                    : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
            BlockPos next = feet.offset(step);
            if (dig) {
                boolean up = goal.y > pos.y + 0.9;
                BlockPos[] cells = up
                        ? new BlockPos[]{feet.up(2), next.up(2), next.up()}
                        : new BlockPos[]{next.up(), next};
                for (BlockPos cell : cells) {
                    if (!mc.world.getBlockState(cell).getFluidState().isEmpty()) continue;
                    if (!solid(cell) || isClimbable(cell)) continue;
                    if (protectedBlocks.contains(cell)) continue;
                    if (!isMineable(cell)) {
                        unreachable.put(key, System.currentTimeMillis());
                        releaseKeys();
                        return;
                    }
                    mc.options.forwardKey.setPressed(true);
                    mc.options.sprintKey.setPressed(true);
                    mc.options.jumpKey.setPressed(false);
                    mineTarget = cell;
                    mineFace = cell.equals(feet.up(2)) ? Direction.DOWN : step.getOpposite();
                    breakTarget(mc.player.getEyePos());
                    stuckTimer.reset();
                    return;
                }
            }
            float yaw = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
            silentLook(yaw, 15f);
            mineTarget = null;
            mc.options.forwardKey.setPressed(true);
            mc.options.sprintKey.setPressed(true);
            mc.player.setSprinting(true);
            boolean onGround = mc.player.isOnGround();
            BlockPos ahead = feet.offset(Direction.fromHorizontalDegrees(yaw));
            boolean stepAhead = solid(ahead) && !solid(ahead.up()) && !solid(feet.up(2));
            boolean stepUp = stepAhead && mc.player.horizontalCollision && !solid(ahead.up(2));
            mc.options.jumpKey.setPressed((onGround && stepUp) || mc.player.isTouchingWater());
        } else {
            releaseKeys();
            if (dig && goal.y < pos.y - 0.5) {
                BlockPos below = feet.down();
                if (isMineable(below)) {
                    mineTarget = below;
                    mineFace = Direction.UP;
                    breakTarget(mc.player.getEyePos());
                    stuckTimer.reset();
                    return;
                }
            }
            if (dig) unreachable.put(key, System.currentTimeMillis());
        }

        if (stuckTimer.hasTimePassed(1500)) {
            if (lastPos != null && pos.squaredDistanceTo(lastPos) < 0.25) {
                if (stuckTimer.hasTimePassed(5000)) {
                    unreachable.put(key, System.currentTimeMillis());
                    walkTarget = null;
                    releaseKeys();
                }
            } else {
                lastPos = pos;
                stuckTimer.reset();
            }
        }
    }


    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (!outline.getValue() || mc.player == null || mc.world == null) return;
        Box box = region();
        if (box == null) return;
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f m = e.getMatrixStack().peek().getPositionMatrix();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        VertexConsumer buf = immediate.getBuffer(BOX_LAYER);

        int col = ColorUtil.replAlpha(ColorUtil.client(), 200 / 255f);
        boxLines(buf, m, cam, box, col);
        boxLines(buf, m, cam, box.contract(0.02), ColorUtil.replAlpha(col, 90 / 255f));
        {
            for (BlockPos p : oreCache) {
                BlockState st = mc.world.getBlockState(p);
                if (isWantedOre(st)) boxLines(buf, m, cam, new Box(p).contract(0.01), oreColor(st.getBlock()));
            }
        }
        if (oreTarget != null) {
            boxLines(buf, m, cam, new Box(oreTarget).expand(0.06), 0xFFFFFFFF);
        }
        if (mineTarget != null) {
            boxLines(buf, m, cam, new Box(mineTarget), 0xFFFF4040);
        }
        immediate.draw();
    }

    private static void boxLines(VertexConsumer b, Matrix4f m, Vec3d cam, Box box, int c) {
        float x0 = (float) (box.minX - cam.x), y0 = (float) (box.minY - cam.y), z0 = (float) (box.minZ - cam.z);
        float x1 = (float) (box.maxX - cam.x), y1 = (float) (box.maxY - cam.y), z1 = (float) (box.maxZ - cam.z);
        line(b, m, x0, y0, z0, x1, y0, z0, c);
        line(b, m, x1, y0, z0, x1, y0, z1, c);
        line(b, m, x1, y0, z1, x0, y0, z1, c);
        line(b, m, x0, y0, z1, x0, y0, z0, c);
        line(b, m, x0, y1, z0, x1, y1, z0, c);
        line(b, m, x1, y1, z0, x1, y1, z1, c);
        line(b, m, x1, y1, z1, x0, y1, z1, c);
        line(b, m, x0, y1, z1, x0, y1, z0, c);
        line(b, m, x0, y0, z0, x0, y1, z0, c);
        line(b, m, x1, y0, z0, x1, y1, z0, c);
        line(b, m, x1, y0, z1, x1, y1, z1, c);
        line(b, m, x0, y0, z1, x0, y1, z1, c);
    }

    private static void line(VertexConsumer b, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        b.vertex(m, x0, y0, z0).color(c);
        b.vertex(m, x1, y1, z1).color(c);
    }


    private void tickFindChest() {
        if (mc.currentScreen != null) return;
        boolean refill = target == Target.VALUABLE && !refillTried && !rowReady();
        if (!hasItems(target) && !refill) {
            state = State.IDLE;
            return;
        }

        BlockPos chest = pickChest();
        if (chest == null && !homeTried) {
            homeTried = true;
            releaseKeys();
            say("Склада рядом нет — /home");
            mc.player.networkHandler.sendChatCommand("home");
            state = State.HOMING;
            timer.reset();
            return;
        }
        if (chest == null) {
            if (!missingWarned.contains(target)) {
                say("§eНе вижу сундук «" + name() + "» рядом. Поставь у него табличку «" + name() + "»");
            }
            releaseKeys();
            markMissing();
            state = State.IDLE;
            idleTimer.reset();
            return;
        }
        double dist = Math.sqrt(mc.player.getEyePos().squaredDistanceTo(chest.toCenterPos()));
        if (dist > REACH - 0.3) {
            if (!farWarned) {
                farWarned = true;
                walkStartedAt = System.currentTimeMillis();
                say("Иду складывать в «" + name() + "»");
            }
            moveTowards(chest.toCenterPos(), chest, false);
            if (unreachable.containsKey(chest) || System.currentTimeMillis() - walkStartedAt > 45000L) {
                unreachable.remove(chest);
                say("§cНе могу дойти до сундука «" + name() + "»");
                releaseKeys();
                markMissing();
                state = State.IDLE;
                idleTimer.reset();
            }
            return;
        }

        releaseKeys();
        targetChest = chest;
        state = State.OPENING;
        timer.reset();
    }

    private long walkStartedAt;

    private void tickOpening() {
        if (targetChest == null) {
            state = State.FINDING_CHEST;
            return;
        }
        float[] rot = rotationsTo(targetChest);
        RotationProcess.update(new Rotation(
                smooth(mc.player.getYaw(), rot[0], 35f),
                smooth(mc.player.getPitch(), rot[1], 35f)), 200, 200, 1, 1);
        if (!timer.hasTimePassed(300)) return;

        BlockHitResult hit = new BlockHitResult(targetChest.toCenterPos(), Direction.UP, targetChest, false);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
        openTries++;
        state = State.WAITING_OPEN;
        timer.reset();
    }

    private void tickWaitingOpen() {
        if (mc.currentScreen instanceof GenericContainerScreen screen) {
            String title = Formatting.strip(screen.getTitle().getString());
            boolean titleMatch = title != null && title.toLowerCase(Locale.ROOT).contains(name().toLowerCase(Locale.ROOT));
            boolean signMatch = hasSignNear(targetChest);
            if (titleMatch || signMatch) {
                confirmed.put(target, targetChest);
                state = State.DEPOSITING;
                timer.reset();
                nextDelay = 150;
                lastMovedSlot = -1;
                stuckClicks = 0;
            } else {
                rejectedFor(target).add(targetChest);
                if (targetChest.equals(confirmed.get(target))) confirmed.remove(target);
                closeScreen();
                state = State.FINDING_CHEST;
                timer.reset();
            }
            return;
        }
        if (timer.hasTimePassed(2500)) {
            if (openTries >= 3) {
                say("§cСундук не открывается (приват?), пропускаю");
                rejectedFor(target).add(targetChest);
                openTries = 0;
            }
            state = State.FINDING_CHEST;
            timer.reset();
        }
    }

    private void tickDepositing() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            state = State.IDLE;
            idleTimer.reset();
            return;
        }
        if (!timer.hasTimePassed(nextDelay)) return;

        GenericContainerScreenHandler handler = screen.getScreenHandler();
        int containerSize = handler.getRows() * 9;
        int total = handler.slots.size();

        if (refillClicks != null && !refillClicks.isEmpty()) {
            int[] click = refillClicks.remove(0);
            mc.interactionManager.clickSlot(handler.syncId, click[0], click[1], SlotActionType.PICKUP, mc.player);
            nextDelay = (long) MathUtil.random(380f, 560f);
            timer.reset();
            return;
        }
        if (refillClicks != null) {
            refillClicks = null;
            refillAttempts++;
            refillTried = rowReady() || refillAttempts >= 2;
        }

        for (int i = containerSize; i < total; i++) {
            Slot slot = handler.getSlot(i);
            if (!slot.hasStack() || !matches(target, slot.getStack())) continue;
            int inv = i - containerSize + 9;
            if (inv >= 36) inv -= 36;
            if (isRowDiamond(inv)) continue;
            if (i == lastMovedSlot) {
                if (++stuckClicks >= 2) {
                    say("§cСундук «" + name() + "» заполнен!");
                    markMissing();
                    state = State.CLOSING;
                    return;
                }
            } else {
                stuckClicks = 0;
            }
            String cat = category(slot.getStack());
            if (cat != null) deposited.merge(cat, slot.getStack().getCount(), Integer::sum);
            mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
            lastMovedSlot = i;
            float base = clickDelay.getValue();
            nextDelay = (long) MathUtil.random(base, base * 1.35f);
            timer.reset();
            return;
        }

        if (target == Target.VALUABLE && !refillTried && !rowReady()) {
            if (refillClicks == null) {
                refillClicks = planRefill(handler, containerSize);
                if (refillClicks == null) {
                    refillTried = true;
                    say("§eВ «" + name() + "» не хватает алмазов/золота или места для раскладки");
                    state = State.CLOSING;
                    return;
                }
                nextDelay = (long) MathUtil.random(450f, 650f);
                timer.reset();
                return;
            }
            if (!refillClicks.isEmpty()) {
                int[] c = refillClicks.remove(0);
                mc.interactionManager.clickSlot(handler.syncId, c[0], c[1], SlotActionType.PICKUP, mc.player);
                nextDelay = (long) MathUtil.random(380f, 560f);
                timer.reset();
                return;
            }
            refillClicks = null;
            refillAttempts++;
            refillTried = refillAttempts >= 2;
            say("§aРазложил алмазы и золото по слотам");
        }
        refillClicks = null;
        say("§aСложил в «" + name() + "»");
        state = State.CLOSING;
    }

    private boolean refillTried;
    private int refillAttempts;
    private List<int[]> refillClicks;

    private boolean rowReady() {
        for (int i = 9; i < 18; i++) {
            if (!mc.player.getInventory().getStack(i).isOf(Items.DIAMOND)) return false;
        }
        for (int i = 27; i < 36; i++) {
            if (!mc.player.getInventory().getStack(i).isOf(Items.GOLD_INGOT)) return false;
        }
        return true;
    }

    private List<int[]> planRefill(GenericContainerScreenHandler handler, int containerSize) {
        if (!handler.getCursorStack().isEmpty()) return null;
        List<int[]> clicks = new ArrayList<>();
        ItemStack[] inventory = new ItemStack[36];
        for (int i = 0; i < 36; i++) inventory[i] = mc.player.getInventory().getStack(i).copy();
        for (int kind = 0; kind < 2; kind++) {
            Item wanted = kind == 0 ? Items.DIAMOND : Items.GOLD_INGOT;
            int start = kind == 0 ? 9 : 27;
            boolean available = false;
            for (int source = 0; source < containerSize; source++) {
                if (handler.getSlot(source).getStack().isOf(wanted)) { available = true; break; }
            }
            if (!available) continue;
            List<Integer> destinations = new ArrayList<>();
            for (int inv = start; inv < start + 9; inv++) {
                if (inventory[inv].isOf(wanted)) continue;
                if (!inventory[inv].isEmpty()) {
                    int spare = -1;
                    for (int i = 0; i < 27; i++) {
                        if (i >= 9 && i < 18) continue;
                        if (inventory[i].isEmpty()) { spare = i; break; }
                    }
                    if (spare < 0) continue;
                    clicks.add(new int[]{containerSize + inv - 9, 0});
                    clicks.add(new int[]{spare < 9 ? containerSize + 27 + spare : containerSize + spare - 9, 0});
                    inventory[spare] = inventory[inv];
                    inventory[inv] = ItemStack.EMPTY;
                }
                destinations.add(containerSize + inv - 9);
            }
            int placed = 0;
            for (int source = 0; source < containerSize && placed < destinations.size(); source++) {
                ItemStack stack = handler.getSlot(source).getStack();
                if (!stack.isOf(wanted)) continue;
                clicks.add(new int[]{source, 0});
                int count = Math.min(stack.getCount(), destinations.size() - placed);
                for (int i = 0; i < count; i++) clicks.add(new int[]{destinations.get(placed++), 1});
                clicks.add(new int[]{source, 0});
            }
        }
        return clicks.isEmpty() ? null : clicks;
    }

    private BlockPos pickChest() {
        BlockPos known = confirmed.get(target);
        if (known != null && isChest(known)) return known;
        BlockPos other = confirmed.get(target == Target.VALUABLE ? Target.TRASH : Target.VALUABLE);

        Vec3d eyes = mc.player.getEyePos();
        String label = name().toLowerCase(Locale.ROOT);

        BlockPos bestSign = null;
        double bestSignD = 48.0 * 48.0;
        int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
        for (int cx = pcx - 3; cx <= pcx + 3; cx++) {
            for (int cz = pcz - 3; cz <= pcz + 3; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                for (BlockPos bp : mc.world.getChunk(cx, cz).getBlockEntityPositions()) {
                    if (!(mc.world.getBlockEntity(bp) instanceof SignBlockEntity sign)) continue;
                    if (!signText(sign, false).contains(label) && !signText(sign, true).contains(label)) continue;
                    for (BlockPos c : BlockPos.iterate(bp.add(-1, -1, -1), bp.add(1, 1, 1))) {
                        if (!isChest(c)) continue;
                        BlockPos chest = c.toImmutable();
                        if (rejectedFor(target).contains(chest) || chest.equals(other)) continue;
                        double d = eyes.squaredDistanceTo(chest.toCenterPos());
                        if (d < bestSignD) {
                            bestSignD = d;
                            bestSign = chest;
                        }
                    }
                }
            }
        }
        if (bestSign != null) return bestSign;

        BlockPos center = mc.player.getBlockPos();
        BlockPos bestAny = null;
        double bestAnyD = REACH * REACH;
        for (BlockPos pos : BlockPos.iterate(center.add(-5, -3, -5), center.add(5, 3, 5))) {
            if (!isChest(pos)) continue;
            BlockPos p = pos.toImmutable();
            if (rejectedFor(target).contains(p) || p.equals(other)) continue;
            double d = eyes.squaredDistanceTo(p.toCenterPos());
            if (d < bestAnyD) {
                bestAnyD = d;
                bestAny = p;
            }
        }
        return bestAny;
    }

    private boolean isChest(BlockPos pos) {
        var bs = mc.world.getBlockState(pos);
        return bs.getBlock() instanceof ChestBlock || bs.isOf(Blocks.BARREL);
    }

    private boolean hasSignNear(BlockPos chest) {
        if (chest == null) return false;
        String label = name().toLowerCase(Locale.ROOT);
        for (BlockPos p : BlockPos.iterate(chest.add(-1, -1, -1), chest.add(1, 1, 1))) {
            if (mc.world.getBlockEntity(p) instanceof SignBlockEntity sign) {
                if (signText(sign, false).contains(label) || signText(sign, true).contains(label)) return true;
            }
        }
        return false;
    }

    private static String signText(SignBlockEntity sign, boolean back) {
        StringBuilder sb = new StringBuilder();
        for (int line = 0; line < 4; line++) {
            sb.append((back ? sign.getBackText() : sign.getFrontText()).getMessage(line, false).getString()).append(' ');
        }
        String s = Formatting.strip(sb.toString());
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }


    private String name() {
        StringSetting setting = target == Target.VALUABLE ? chestName : trashName;
        String n = setting.getValue() == null ? "" : setting.getValue().trim();
        return n.isEmpty() ? (target == Target.VALUABLE ? "Ценное" : "Мусор") : n;
    }

    private void markMissing() {
        if (missingWarned.isEmpty()) retryTimer.reset();
        missingWarned.add(target);
    }

    private Set<BlockPos> rejectedFor(Target t) {
        return rejected.computeIfAbsent(t, k -> new HashSet<>());
    }

    private void closeScreen() {
        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }
    }

    private float[] rotationsTo(BlockPos pos) {
        Vec3d eyes = mc.player.getEyePos();
        Vec3d target = pos.toCenterPos();
        double dx = target.x - eyes.x, dy = target.y - eyes.y, dz = target.z - eyes.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, h));
        return new float[]{yaw, pitch};
    }

    private static float smooth(float current, float target, float maxStep) {
        float delta = MathHelper.wrapDegrees(target - current);
        return current + MathHelper.clamp(delta, -maxStep, maxStep);
    }

    private void say(String text) {
        if (messages.getValue()) ChatUtils.addChatMessage("§7[AutoMine] §f" + text);
    }


    private String category(ItemStack st) {
        if (st == null || st.isEmpty()) return null;
        Item it = st.getItem();
        if (it == Items.DIAMOND || it == Items.DIAMOND_ORE || it == Items.DEEPSLATE_DIAMOND_ORE || it == Items.DIAMOND_BLOCK) return "Алмазы";
        if (it == Items.ANCIENT_DEBRIS || it == Items.NETHERITE_SCRAP) return "Обломки";
        if (isValuable(st)) return "Золото";
        if (isTrash(st)) return "Мусор";
        return null;
    }
}
