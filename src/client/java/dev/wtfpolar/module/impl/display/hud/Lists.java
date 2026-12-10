package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.Client;
import dev.wtfpolar.gui.ModelBuilder;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.overlay.module.player.ServerHelperModule;
import dev.wtfpolar.overlay.storage.StaffStore;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;
import dev.wtfpolar.overlay.util.ItemCooldownAccess;
import dev.wtfpolar.utils.math.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.scoreboard.Team;
import net.minecraft.world.GameMode;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

final class Lists {
    private static final Comparator<Parts.Row> ROWS = Comparator.comparingDouble(r -> r.sort);
    private static final Comparator<Parts.Chip> CHIPS = Comparator.comparingDouble(c -> c.sort);

    private Lists() {
    }


    private static final Parts.TabCard keybindsCard = new Parts.TabCard("nh.keybinds");
    private static final Parts.RowList keybinds = new Parts.RowList();

    static float keybinds(Hud hud, float x, float y) {
        keybinds.begin();
        Client client = Client.get();
        if (client != null && client.moduleManager() != null) {
            for (Module module : client.moduleManager().values()) {
                if (module.isHidden() || module.getKey() <= 0 || module instanceof Hud) continue;
                String name = module.getName();
                if (name != null && name.equalsIgnoreCase("ClickGui")) continue;
                boolean on = module.isEnabled();
                if (!on && hud.onlyActiveBinds.isValue()) continue;
                Parts.Row row = keybinds.row(name);
                row.clearLead();
                row.icon = HudKit.guiIcon(ModelBuilder.iconFor(module));
                row.label = module.getBigName() == null ? name : module.getBigName();
                row.value = Keyboard.keyName(module.getKey());
                row.fade = on ? 1.0F : 0.45F;
                row.sort = (on ? 0 : 100000) + row.label.length() * 0.001;
            }
        }
        if (!keybinds.anyVisible() && HudRenderContext.isVisible()) {
            String[][] preview = {{"KillAura", "crosshairs", "R"}, {"AutoTotem", "shield-halved", "N"}, {"Sprint", "person-running", "B"}};
            for (int i = 0; i < preview.length; i++) {
                Parts.Row row = keybinds.row("preview" + i);
                row.clearLead();
                row.icon = HudKit.guiIcon(preview[i][1]);
                row.label = preview[i][0];
                row.value = preview[i][2];
                row.sort = i;
            }
        }
        return Parts.listCard(keybindsCard, keybinds, ROWS, HudKit.guiIcon("keyboard"), "Keybinds", x, y, false);
    }


    private static final Parts.TabCard potionsCard = new Parts.TabCard("nh.potions");
    private static final Parts.RowList potions = new Parts.RowList();

    static float potions(MinecraftClient mc, Hud hud, float rightX, float y) {
        potions.begin();
        int warn = Math.round(hud.warnSeconds.getValue());
        if (mc.player != null) {
            for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
                potionRow(effect, warn, effect.getEffectType().getIdAsString());
            }
        }
        if (!potions.anyVisible() && HudRenderContext.isVisible()) {
            potionRow(new StatusEffectInstance(StatusEffects.SPEED, 20 * 90, 1), warn, "preview0");
            potionRow(new StatusEffectInstance(StatusEffects.STRENGTH, 20 * 160, 2), warn, "preview1");
            potionRow(new StatusEffectInstance(StatusEffects.REGENERATION, 20 * 26, 1), warn, "preview2");
        }
        return Parts.listCard(potionsCard, potions, ROWS, HudKit.guiIcon("flask"), "Potions", rightX, y, true);
    }

    private static void potionRow(StatusEffectInstance effect, int warn, String key) {
        Parts.Row row = potions.row(key);
        row.clearLead();
        row.effect = effect.getEffectType();
        boolean harmful = effect.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL;
        int seconds = effect.getDuration() / 20;
        row.label = effect.getEffectType().value().getName().getString();
        String level = HudKit.roman(effect.getAmplifier() + 1);
        row.meta = level.isEmpty() ? null : level;
        row.labelColor = harmful ? HudKit.RED : HudKit.TEXT;
        row.value = effect.isInfinite() ? "**:**" : HudKit.clock(seconds);
        boolean ending = !effect.isInfinite() && seconds <= warn;
        if (ending) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 160.0);
            row.valueColor = dev.wtfpolar.overlay.ui.UiTheme.lerpColor(HudKit.META, HudKit.AMBER, pulse);
        } else {
            row.valueColor = HudKit.META;
        }
        row.sort = (harmful ? 1_000_000 : 0) - (effect.isInfinite() ? 999_999 : seconds);
    }


    private static final Pattern NICK = Pattern.compile("^\\w{3,16}$");
    private static final Pattern STAFF_PREFIX = Pattern.compile(
            ".*(mod|der|adm|help|wne|мод|хелп|помо|адм|владе|отри|таф|taf|curat|курато|dev|раз|supp|сапп|yt|ютуб).*");
    private static final Parts.TabCard staffCard = new Parts.TabCard("nh.staff");
    private static final Parts.RowList staff = new Parts.RowList();
    private static final Map<String, Long> firstSeen = new HashMap<>();
    private static long staffScanAt;
    private static Object staffWorld;

    static float staff(MinecraftClient mc, float rightX, float y) {
        long now = System.currentTimeMillis();
        if (now - staffScanAt >= 250L) {
            staffScanAt = now;
            scanStaff(mc, now);
        }
        for (Parts.Row row : staff.rows.values()) {
            Long since = firstSeen.get(row.key);
            if (since != null) row.value = HudKit.clock((int) ((now - since) / 1000L));
        }
        if (!staff.anyVisible() && HudRenderContext.isVisible()) {
            String[][] preview = {{"del1very", "Admin", "20:14"}, {"zx", "Moder", "10:26"}, {"prism", "Helper", "5:38"}};
            for (int i = 0; i < preview.length; i++) {
                Parts.Row row = staff.row("preview" + i);
                row.clearLead();
                row.skin = offlineSkin(preview[i][0]);
                row.label = preview[i][0];
                row.meta = preview[i][1];
                row.value = preview[i][2];
                row.sort = i;
            }
        }
        String title = "Staff";
        return Parts.listCard(staffCard, staff, ROWS, HudKit.guiIcon("shield-halved"), title, rightX, y, true);
    }

    private static void scanStaff(MinecraftClient mc, long now) {
        staff.begin();
        if (mc.getNetworkHandler() == null || mc.world == null) {
            firstSeen.clear();
            return;
        }
        if (mc.world != staffWorld) {
            staffWorld = mc.world;
            firstSeen.clear();
        }
        Set<String> online = new HashSet<>();
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().name();
            if (name == null || name.isEmpty()) continue;
            Team team = mc.world.getScoreboard().getScoreHolderTeam(name);
            String prefix = team == null ? "" : team.getPrefix().getString().trim();
            if (prefix.isEmpty() && entry.getDisplayName() != null) {
                prefix = entry.getDisplayName().getString().replace(name, "").trim();
            }
            boolean known = StaffStore.contains2(name);
            if (!known && !NICK.matcher(name).matches()) continue;
            if (!known && !StaffStore.isStaffName(prefix)
                    && (prefix.isEmpty() || !STAFF_PREFIX.matcher(prefix.toLowerCase(Locale.ROOT)).matches())) continue;
            online.add(name);
            firstSeen.putIfAbsent(name, now);
            Parts.Row row = staff.row(name);
            row.clearLead();
            row.skin = entry.getSkinTextures().body().texturePath().toString();
            row.label = name;
            row.meta = cleanRank(prefix);
            boolean spectator = entry.getGameMode() == GameMode.SPECTATOR;
            row.labelColor = spectator ? HudKit.AMBER : HudKit.TEXT;
            row.sort = firstSeen.get(name);
        }
        firstSeen.keySet().retainAll(online);
    }

    private static String cleanRank(String prefix) {
        String s = prefix.replaceAll("§.", "").replaceAll("[\\[\\]|•·]", " ").trim();
        if (s.isEmpty()) return "Staff";
        return s.length() > 12 ? s.substring(0, 12) : s;
    }

    private static String offlineSkin(String name) {
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return DefaultSkinHelper.getSkinTextures(uuid).body().texturePath().toString();
    }


    private static final String COOLDOWNS = "nh.cooldowns";
    private static final Parts.ChipSet cooldowns = new Parts.ChipSet();

    static void cooldowns(MinecraftClient mc, float centerX, float y) {
        cooldowns.begin();
        if (mc.player != null) {
            ItemCooldownManager manager = mc.player.getItemCooldownManager();
            Set<Item> seen = new HashSet<>();
            int size = mc.player.getInventory().size();
            for (int i = 0; i <= size; i++) {
                ItemStack stack = i == size ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(i);
                if (stack.isEmpty() || !seen.add(stack.getItem())) continue;
                if (manager.getCooldownProgress(stack, 0.0F) <= 0.001F) continue;
                int ticks = ((ItemCooldownAccess) manager).remainingCooldownTicks(stack);
                cooldownChip(Registries.ITEM.getId(stack.getItem()).toString(), stack, ticks);
            }
        }
        if (!cooldowns.anyVisible() && HudRenderContext.isVisible()) {
            cooldownChip("preview0", new ItemStack(Items.ENDER_PEARL), 240);
            cooldownChip("preview1", new ItemStack(Items.GOLDEN_APPLE), 80);
            cooldownChip("preview2", new ItemStack(Items.TOTEM_OF_UNDYING), 760);
        }
        chipRow(COOLDOWNS, cooldowns, centerX, y, true);
    }

    private static void cooldownChip(String key, ItemStack stack, int ticks) {
        Parts.Chip chip = cooldowns.chip(key);
        chip.clearLead();
        chip.item = stack.copyWithCount(1);
        int seconds = (int) Math.ceil(ticks / 20.0);
        chip.value = String.valueOf(seconds);
        chip.unit = "s";
        chip.sort = key.hashCode();
    }


    private static final String HOTKEYS = "nh.hotkeys";
    private static final Parts.ChipSet hotkeys = new Parts.ChipSet();

    static void hotkeys(MinecraftClient mc, float centerX, float bottomY) {
        hotkeys.begin();
        if (mc.player != null) {
            ItemCooldownManager manager = mc.player.getItemCooldownManager();
            List<ServerHelperModule.ServerHelperEntry> entries;
            try {
                entries = ServerHelperModule.getInstance2().collectActive();
            } catch (Throwable ignored) {
                entries = List.of();
            }
            int index = 0;
            for (ServerHelperModule.ServerHelperEntry entry : entries) {
                if (!entry.getKeybindSetting().isBound()) continue;
                ItemStack shown = ItemStack.EMPTY;
                int count = 0;
                int size = mc.player.getInventory().size();
                for (int i = 0; i < size; i++) {
                    ItemStack stack = mc.player.getInventory().getStack(i);
                    if (entry.matches(stack)) {
                        count += stack.getCount();
                        if (shown.isEmpty()) shown = stack;
                    }
                }
                if (shown.isEmpty() && entry.getItem() != null) shown = new ItemStack(entry.getItem());
                Parts.Chip chip = hotkeys.chip(entry.getKeybindSetting().name + "#" + index);
                chip.clearLead();
                if (shown.isEmpty()) chip.icon = HudKit.icon("zap");
                else chip.item = shown.copyWithCount(1);
                chip.valueColor = count > 0 ? HudKit.TEXT : HudKit.META;
                float cd = shown.isEmpty() ? 0.0F : manager.getCooldownProgress(shown, 0.0F);
                if (cd > 0.001F) {
                    int ticks = ((ItemCooldownAccess) manager).remainingCooldownTicks(shown);
                    chip.value = String.valueOf((int) Math.ceil(ticks / 20.0));
                    chip.unit = "s";
                } else {
                    chip.value = entry.getKeybindSetting().getKeyName();
                    chip.unit = null;
                }
                chip.sort = index++;
            }
        }
        if (!hotkeys.anyVisible() && HudRenderContext.isVisible()) {
            Object[][] preview = {{Items.TOTEM_OF_UNDYING, "Y"}, {Items.ENDER_PEARL, "M"}, {Items.GOLDEN_APPLE, "K"}};
            for (int i = 0; i < preview.length; i++) {
                Parts.Chip chip = hotkeys.chip("preview" + i);
                chip.clearLead();
                chip.item = new ItemStack((Item) preview[i][0]);
                chip.value = (String) preview[i][1];
                chip.unit = null;
                chip.sort = i;
            }
        }
        chipRow(HOTKEYS, hotkeys, centerX, bottomY - HudKit.CHIP_H, true);
    }


    private static final Parts.TabCard wardenCard = new Parts.TabCard("nh.warden");
    private static final Parts.RowList warden = new Parts.RowList();
    private static final dev.wtfpolar.module.impl.player.WardenTest.Report WARDEN_EXAMPLE =
            new dev.wtfpolar.module.impl.player.WardenTest.Report(27, 28, 75, 1, 26, 27, 28, 23);

    static float warden(float rightX, float y) {
        warden.begin();
        dev.wtfpolar.module.impl.player.WardenTest module =
                Client.get().moduleManager().get(dev.wtfpolar.module.impl.player.WardenTest.class);
        dev.wtfpolar.module.impl.player.WardenTest.Report r = module != null && module.isEnabled() ? module.report()
                : HudRenderContext.isVisible() ? WARDEN_EXAMPLE : null;
        if (r != null) {
            wardenRow(0, "location-dot", "Обход", r.patrolStep() + "/" + r.patrolTotal(), HudKit.META);
            wardenRow(1, "cube", "Залутано", String.valueOf(r.looted()), HudKit.ICON);
            wardenRow(2, "list", "Точки / таймеры", r.ready() + "/" + r.timers(), HudKit.META);
            wardenRow(3, "check", "Проверено", r.checked() + "/" + r.total(), HudKit.META);
            wardenRow(4, "hourglass-half", "Ближайший", r.nearestSeconds() < 0 ? "-" : HudKit.clock(r.nearestSeconds()), HudKit.META);
        }
        return Parts.listCard(wardenCard, warden, ROWS, HudKit.guiIcon("shield-halved"), "Ведомости", rightX, y, true);
    }

    private static void wardenRow(int i, String icon, String label, String value, int valueColor) {
        Parts.Row row = warden.row("w" + i);
        row.clearLead();
        row.icon = HudKit.guiIcon(icon);
        row.label = label;
        row.value = value;
        row.valueColor = valueColor;
        row.sort = i;
    }


    private static final Parts.TabCard armorCard = new Parts.TabCard("nh.armor");
    private static final Parts.RowList armor = new Parts.RowList();
    private static final net.minecraft.entity.EquipmentSlot[] ARMOR_SLOTS = {
            net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST,
            net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET,
            net.minecraft.entity.EquipmentSlot.OFFHAND};

    static float armor(MinecraftClient mc, float x, float y) {
        armor.begin();
        boolean any = false;
        if (mc.player != null) {
            for (int i = 0; i < ARMOR_SLOTS.length; i++) {
                ItemStack stack = mc.player.getEquippedStack(ARMOR_SLOTS[i]);
                if (stack.isEmpty()) continue;
                any = true;
                armorRow("a" + i, stack, i);
            }
        }
        if (!any && HudRenderContext.isVisible()) {
            Item[] preview = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
            for (int i = 0; i < preview.length; i++) {
                ItemStack stack = new ItemStack(preview[i]);
                stack.setDamage(stack.getMaxDamage() * (i * 23 % 70) / 100);
                armorRow("preview" + i, stack, i);
            }
        }
        return Parts.listCard(armorCard, armor, ROWS, HudKit.guiIcon("shield-halved"), "Armor", x, y, false);
    }

    private static void armorRow(String key, ItemStack stack, int sort) {
        Parts.Row row = armor.row(key);
        row.clearLead();
        row.item = stack.copyWithCount(1);
        row.label = stack.getName().getString();
        row.meta = stack.getCount() > 1 ? "x" + stack.getCount() : null;
        if (stack.isDamageable() && stack.getMaxDamage() > 0) {
            int pct = Math.round(100.0F * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage());
            row.value = pct + "%";
            row.valueColor = pct <= 15 ? HudKit.RED : pct <= 35 ? HudKit.AMBER : HudKit.META;
        } else {
            row.value = null;
        }
        row.sort = sort;
    }


    private static final Map<String, dev.wtfpolar.overlay.util.Animation> rowAppear = new HashMap<>();

    private static void chipRow(String id, Parts.ChipSet set, float anchorX, float y, boolean centered) {
        List<Parts.Chip> chips = set.live(CHIPS);
        float w = Parts.ChipSet.rowWidth(chips);
        dev.wtfpolar.overlay.util.Animation appear = rowAppear.computeIfAbsent(id, k -> new dev.wtfpolar.overlay.util.Animation());
        appear.update();
        appear.animateTo(set.anyVisible() ? 1.0 : 0.0, 0.3, dev.wtfpolar.overlay.util.Easings.EASE_OUT_QUART);
        float a = appear.floatValue();
        if (a <= 0.003F || chips.isEmpty()) return;
        float[] pos = HudManager.getPosition(id, centered ? anchorX : anchorX, y);
        float cx = pos[0];
        float top = pos[1];
        float left = centered ? cx - w / 2.0F : cx;
        HudManager.registerElement(id, left, top, Math.max(w, 1.0F), HudKit.CHIP_H, cx, top);
        Parts.ChipSet.drawRow(chips, left, top, a);
    }
}
