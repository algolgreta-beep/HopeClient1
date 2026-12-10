package dev.wtfpolar.module.impl.display.interfaceimpl;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import dev.wtfpolar.Client;
import dev.wtfpolar.cosmetic.AccountLink;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.impl.DragSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.module.impl.display.InterFace;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.notification.NotificationManager;
import dev.wtfpolar.utils.render.ItemRender;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.font.Fonts;
import dev.wtfpolar.utils.math.ServerUtil;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class HaloHud implements IMinecraft {
    private static int back() { return ColorUtil.replAlpha(ColorUtil.background(), 0.8F); }
    private static int tile() { return ColorUtil.replAlpha(ColorUtil.interpolateColor(ColorUtil.background(), ColorUtil.client(), 0.12F), 0.94F); }
    private static int text() { return ColorUtil.getColor(244, 245, 248); }
    private static int muted() { return ColorUtil.getColor(151, 161, 181); }
    private static int accent() { return ColorUtil.client(); }
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private float scale;
    private LivingEntity lastTarget;
    private long targetSeen;
    private InterFace hud;
    private EventDisplay display;
    private final java.util.Map<String, Identifier> icons = new java.util.HashMap<>();
    private final java.util.Map<String, Float> cooldownDurations = new java.util.HashMap<>();
    private float displayedHealth;
    private long healthFrame;

    private record Row(String name, String detail, Identifier texture, ItemStack item, String symbol) {
        Row(String name, String detail) { this(name, detail, null, ItemStack.EMPTY, "user-fill"); }
    }

    public void render(InterFace hud, EventDisplay event) {
        this.hud = hud;
        this.display = event;
        scale = hud.sizeHud.getValue();

        DragSetting[] legacyPositions = {hud.haloArray, hud.haloCoordinates, hud.haloPotions,
                hud.haloStaff, hud.haloCooldowns, hud.haloTarget, hud.haloNotifications};
        for (DragSetting drag : legacyPositions) {
            boolean old = (Math.abs(drag.targetPosition.x - 329F) < 0.5F
                    && Math.abs(drag.targetPosition.y - 88F) < 0.5F)
                    || (Math.abs(drag.targetPosition.x - 608F) < 0.5F)
                    || (Math.abs(drag.targetPosition.y - 216F) < 0.5F);
            if (old) drag.set(new org.joml.Vector2f(-1F, -1F));
        }
        float right = (mc.getWindow().getFramebufferWidth() / 2F) - 10 * scale;
        if (!(mc.currentScreen instanceof ChatScreen) && hud.haloPotions.targetPosition.y > 40F)
            hud.haloPotions.set(new org.joml.Vector2f(right - 98 * scale, 10 * scale));
        if (hud.waterMark.active) {
            if (hud.waterMark.targetPosition.x == 0F && hud.waterMark.targetPosition.y == 0F)
                hud.waterMark.set(new org.joml.Vector2f(10 * scale, 10 * scale));
            place(hud.waterMark, 10 * scale, 10 * scale);
            watermark(hud.waterMark);
        }
        if (hud.information.active) {
            place(hud.haloArray, 10 * scale, 52 * scale);
            float end = arrayList(hud.haloArray);
            coordinates(hud.haloCoordinates);
            place(hud.haloStaff, 10 * scale, Math.max(177 * scale, end + 7 * scale));
            staff(hud.haloStaff);
        }
        if (hud.potion.active) {
            List<Row> effects = new ArrayList<>();
            mc.player.getStatusEffects().forEach(effect -> {
                int seconds = Math.max(0, effect.getDuration() / 20);
                effects.add(new Row(effect.getEffectType().value().getName().getString() + (effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : ""),
                        effect.isInfinite() ? "**:**" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60),
                        net.minecraft.client.gui.hud.InGameHud.getEffectTexture(effect.getEffectType()), ItemStack.EMPTY, null));
            });
            float potionHeight = 0;
            if (!effects.isEmpty() || mc.currentScreen instanceof ChatScreen) {
                place(hud.haloPotions, right - 98 * scale, 10 * scale);
                potionHeight = card(hud.haloPotions, 98 * scale, "Зелья", "Время", "flask-fill", effects);
            } else {
                hud.haloPotions.active = false;
            }
            place(hud.haloCooldowns, right - 98 * scale, 10 * scale + (potionHeight > 0 ? potionHeight + 7 * scale : 0));
            cooldowns(hud.haloCooldowns, event);
        }
    }

    private void watermark(DragSetting drag) {
        float x = drag.position.x, y = drag.position.y;
        panel(x, y, 17 * scale, 17 * scale);
        RenderUtil.Render2D.rect(x + 5 * scale, y + 5 * scale, 7 * scale, 7 * scale, accent(), 3.5F * scale);
        RenderUtil.Render2D.rect(x + 6.7F * scale, y + 6.7F * scale, 3.6F * scale, 3.6F * scale, ColorUtil.getColor(17, 18, 22), 1.8F * scale);
        String[] values = {AccountLink.displayName(mc.getSession().getUsername()), mc.getCurrentFps() + "fps", ping() + "ms", LocalTime.now().format(CLOCK)};
        float width = stats(values, new String[]{"user-fill", "monitor-fill", "wifi-high-bold", "clock-fill"}, x + 20 * scale, y, 17 * scale);
        String server = mc.getCurrentServerEntry() == null ? "Singleplayer" : mc.getCurrentServerEntry().address;
        stats(new String[]{server, String.format(Locale.ROOT, "%.0ftps", ServerUtil.TPS)},
                new String[]{"globe-simple-fill", "gauge-fill"}, x + 20 * scale, y + 20 * scale, 15 * scale);
        drag.size.set(width + 20 * scale, 35 * scale);
    }

    private float arrayList(DragSetting drag) {
        float x = drag.position.x, y = drag.position.y, maxWidth = 0;
        List<Module> active = Client.get().moduleManager().values().stream()
                .filter(module -> module.isEnabled() && !module.isHidden() && !module.getName().equalsIgnoreCase("InterFace"))
                .sorted(Comparator.comparingDouble((Module module) -> Fonts.sadnesBold.getWidth(module.getBigName(), 6 * scale)).reversed())
                .limit(Math.max(1, (int)(((mc.getWindow().getFramebufferHeight() / 2F) - 130 * scale) / (15 * scale)))).toList();
        for (Module module : active) {
            String name = module.getBigName();
            String mode = module.getSettings().stream().filter(setting -> setting instanceof ModeSetting && setting.getVisible().get())
                    .map(setting -> ((ModeSetting)setting).getValue()).findFirst().orElse("");
            float width = Fonts.sadnesBold.getWidth(name, 6 * scale) + 19 * scale;
            if (!mode.isEmpty()) width += Fonts.sadnes.getWidth(mode, 6 * scale) + 2 * scale;
            panel(x, y, width, 13 * scale);
            Fonts.arbuz.drawCentered(module.getCategory().getIcon(), x + 7.5F * scale, y + 4 * scale, 7 * scale, accent());
            text(name, x + 14 * scale, y + 3.5F * scale, 6 * scale, text(), true);
            if (!mode.isEmpty()) text(mode, x + 16 * scale + Fonts.sadnesBold.getWidth(name, 6 * scale), y + 3.5F * scale, 6 * scale, muted(), false);
            y += 15 * scale;
            maxWidth = Math.max(maxWidth, width);
        }
        drag.size.set(maxWidth, Math.max(13 * scale, y - drag.position.y - 2 * scale));
        drag.active = !active.isEmpty();
        return y;
    }

    private void staff(DragSetting drag) {
        List<Row> rows = new ArrayList<>();
        if (mc.getNetworkHandler() != null) mc.getNetworkHandler().getPlayerList().forEach(player -> {
            String display = player.getDisplayName() == null ? player.getProfile().name() : player.getDisplayName().getString();
            String lower = display.toLowerCase(Locale.ROOT);
            if (lower.matches(".*(admin|moder|staff|helper|админ|модер|хелпер).*")) {
                String role = lower.matches(".*(admin|админ).*" ) ? "Админ" : lower.matches(".*(moder|модер).*" ) ? "Модер" : "Хелпер";
                rows.add(new Row(player.getProfile().name(), role, null, ItemStack.EMPTY, "head:" + player.getProfile().name()));
            }
        });
        if (!rows.isEmpty() || mc.currentScreen instanceof ChatScreen) card(drag, 98 * scale, "Персонал", String.valueOf(rows.size()), "shield-check-fill", rows);
        else drag.active = false;
    }

    private void cooldowns(DragSetting drag, EventDisplay event) {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && mc.player.getItemCooldownManager().isCoolingDown(stack)) {
                String name = stack.getName().getString();
                if (rows.stream().noneMatch(row -> row.name.equals(name)))
                    {
                        float progress = mc.player.getItemCooldownManager().getCooldownProgress(stack, event.getPartialTicks());
                        float duration = cooldownDurations.computeIfAbsent(name, ignored -> 0F);
                        if (progress < 0.99F) duration = Math.max(duration, 1F / Math.max(0.0001F,
                                progress - mc.player.getItemCooldownManager().getCooldownProgress(stack, event.getPartialTicks() + 1)));
                        cooldownDurations.put(name, duration);
                        int seconds = (int)Math.ceil(progress * duration / 20F);
                        rows.add(new Row(name, String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60), null, stack, null));
                    }
            }
        }
        cooldownDurations.keySet().removeIf(name -> rows.stream().noneMatch(row -> row.name.equals(name)));
        if (!rows.isEmpty() || mc.currentScreen instanceof ChatScreen) card(drag, 98 * scale, "Cooldowns", "Time", "timer-fill", rows);
        else drag.active = false;
    }

    private float card(DragSetting drag, float width, String title, String secondary, String symbol, List<Row> rows) {
        float x = drag.position.x, y = drag.position.y;
        float height = (20 + rows.size() * 11.5F) * scale;
        for (Row row : rows) width = Math.max(width, Fonts.sadnes.getWidth(row.name, 6 * scale) + Fonts.sadnes.getWidth(row.detail, 6 * scale) + (row.item.isEmpty() ? 30 : 39) * scale);
        drag.active = true;
        drag.size.set(width, height);
        panel(x, y, width, height);
        icon(symbol, x + 6 * scale, y + 6 * scale, 6 * scale);
        text(title, x + 15 * scale, y + 6 * scale, 6 * scale, text(), true);
        rightText(secondary, x + width - 6 * scale, y + 6 * scale, 5.5F * scale, muted());
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float ry = y + (19.5F + i * 11.5F) * scale;
            if (row.texture != null) {
                var matrices = display.getDrawContext().getMatrices();
                float compensation = 2F / (float) mc.getWindow().getScaleFactor();
                matrices.pushMatrix(); matrices.translate((x + 6 * scale) * compensation, (ry - scale) * compensation);
                matrices.scale(7 * scale / 12 * compensation, 7 * scale / 12 * compensation);
                display.getDrawContext().drawGuiTexture(RenderPipelines.GUI_TEXTURED, row.texture, 0, 0, 12, 12, ColorUtil.getColor(255));
                matrices.popMatrix();
            } else if (!row.item.isEmpty()) drawItem(row.item, x + 6 * scale, ry - scale, 7F / 16 * scale, display);
            else if (row.symbol != null && row.symbol.startsWith("head:"))
                RenderUtil.Images.url("https://minotar.net/helm/" + row.symbol.substring(5) + "/64.png", x + 6 * scale, ry - scale,
                        7 * scale, 7 * scale, 1, 1.5F * scale, ColorUtil.getColor(255));
            else icon(row.symbol, x + 6 * scale, ry, 6 * scale);
            text(row.name, x + 16 * scale, ry, 6 * scale, text(), false);
            if (title.equals("Персонал")) text(row.detail, x + 18 * scale + Fonts.sadnes.getWidth(row.name, 6 * scale), ry, 6 * scale, muted(), false);
            else if (!row.item.isEmpty()) {
                rightText(row.detail, x + width - 15 * scale, ry, 6 * scale, text());
                float progress = mc.player.getItemCooldownManager().getCooldownProgress(row.item, display.getPartialTicks());
                RenderUtil.Render2D.roundedCircleProgress(display.getDrawContext(), x + width - 8.5F * scale, ry + 3 * scale,
                        2.5F * scale, 0.7F * scale, progress, ColorUtil.getColor(255, 0.1F), accent(), accent());
            } else rightText(row.detail, x + width - 6 * scale, ry, 6 * scale, text());
        }
        return height;
    }

    private void coordinates(DragSetting drag) {
        place(drag, 10 * scale, (mc.getWindow().getFramebufferHeight() / 2F) - 25 * scale);
        float width = stats(new String[]{String.format(Locale.ROOT, "%.0fx %.0fy %.0fz", mc.player.getX(), mc.player.getY(), mc.player.getZ()),
                String.format(Locale.ROOT, "%.1fbps", mc.player.getVelocity().horizontalLength() * 20)},
                new String[]{"map-pin-fill", "sneaker-move-fill"}, drag.position.x, drag.position.y, 15 * scale);
        drag.size.set(width, 15 * scale);
        drag.active = true;
    }

    public void target(DragSetting drag, EventDisplay event) {
        LivingEntity next = null;
        if (Client.get().moduleManager().get(AttackAura.class).isEnabled()) next = AttackAura.target;
        if (next == null && mc.targetedEntity != null) next = mc.targetedEntity.getEntity();
        if (mc.currentScreen instanceof ChatScreen) next = mc.player;
        if (next != null) {
            if (next != lastTarget) displayedHealth = next.getHealth();
            lastTarget = next; targetSeen = System.currentTimeMillis();
        }
        if (lastTarget == null || lastTarget.isRemoved() || System.currentTimeMillis() - targetSeen > 600) { drag.active = false; return; }
        place(drag, (mc.getWindow().getFramebufferWidth() / 2F) / 2F, (mc.getWindow().getFramebufferHeight() / 2F) * (731F / 1080F));
        float x = drag.position.x, y = drag.position.y + 21 * scale;
        float width = Math.max(108 * scale, Fonts.sadnesBold.getWidth(lastTarget.getName().getString(), 6 * scale) + 61 * scale);
        ItemStack[] equipment = {
                lastTarget.getEquippedStack(EquipmentSlot.HEAD),
                lastTarget.getEquippedStack(EquipmentSlot.CHEST), lastTarget.getEquippedStack(EquipmentSlot.LEGS),
                lastTarget.getEquippedStack(EquipmentSlot.FEET), lastTarget.getMainHandStack(), lastTarget.getOffHandStack()
        };
        panel(x, y - 21 * scale, 60 * scale, 18 * scale);
        panel(x + 63 * scale, y - 21 * scale, 18 * scale, 18 * scale);
        panel(x + 84 * scale, y - 21 * scale, 18 * scale, 18 * scale);
        for (int i = 0; i < equipment.length; i++) {
            ItemStack stack = equipment[i];
            if (stack.isEmpty()) continue;
            float itemX = x + (i < 4 ? 3 + i * 14 : i == 4 ? 66 : 87) * scale;
            drawItem(stack, itemX, y - 18 * scale, 12F / 16 * scale, event);
        }
        panel(x, y, width, 25 * scale);
        face(lastTarget, x + 4 * scale, y + 4 * scale, 17 * scale, event.getPartialTicks());
        text(lastTarget.getName().getString(), x + 26 * scale, y + 6 * scale, 6 * scale, text(), true);
        rightText(String.format(Locale.ROOT, "%.1fhp", lastTarget.getHealth()), x + width - 6 * scale, y + 6 * scale, 6 * scale, text());
        long now = System.nanoTime();
        float dt = healthFrame == 0 ? 0 : Math.min(0.1F, (now - healthFrame) / 1_000_000_000F);
        healthFrame = now;
        displayedHealth += (lastTarget.getHealth() - displayedHealth) * (1 - (float)Math.exp(-12 * dt));
        RenderUtil.Render2D.rect(x + 26 * scale, y + 17.5F * scale, width - 32 * scale, 1.5F * scale, tile(), 0.75F * scale);
        float fill = (width - 32 * scale) * Math.max(0, Math.min(1, displayedHealth / Math.max(1, lastTarget.getMaxHealth())));
        if (fill > 0) RenderUtil.Render2D.rect(x + 26 * scale, y + 17.5F * scale, fill, 1.5F * scale, accent(), 0.75F * scale);
        drag.size.set(width, 46 * scale);
        drag.active = true;
    }

    public void notifications(DragSetting drag) {
        var entries = NotificationManager.entries();
        synchronized (entries) {
            entries.removeIf(NotificationManager.Entry::isExpired);
            int count = Math.min(4, entries.size());
            float maxWidth = 105 * scale;
            for (int i = entries.size() - count; i < entries.size(); i++)
                maxWidth = Math.max(maxWidth, Fonts.sadnes.getWidth(entries.get(i).text, 6 * scale) + 30 * scale);
            place(drag, (mc.getWindow().getFramebufferWidth() / 2F) - maxWidth - 10 * scale,
                    (mc.getWindow().getFramebufferHeight() / 2F) - 96 * scale);
            drag.size.set(maxWidth, Math.max(15 * scale, count * 18 * scale - 3 * scale));
            drag.active = count > 0 || mc.currentScreen instanceof ChatScreen;
            if (count == 0 && drag.active) {
                panel(drag.position.x, drag.position.y, maxWidth, 15 * scale);
                icon("bell-simple-fill", drag.position.x + 5 * scale, drag.position.y + 4 * scale, 6 * scale);
                text("Уведомления", drag.position.x + 16 * scale, drag.position.y + 4 * scale, 6 * scale, text(), false);
            }
            for (int i = 0; i < count; i++) {
                var entry = entries.get(entries.size() - count + i);
                float width = Fonts.sadnes.getWidth(entry.text, 6 * scale) + 12 * scale;
                float x = drag.position.x + maxWidth - width;
                float y = drag.position.y + i * 18 * scale;
                panel(x, y, width, 15 * scale);
                panel(x - 18 * scale, y, 15 * scale, 15 * scale);
                if (entry.type == NotificationManager.Type.MODULE) {
                    if (entry.text.contains("деактивирована"))
                        iconFlipped("toggle-right-fill", x - 13.5F * scale, y + 2.5F * scale, 6 * scale);
                    else icon("toggle-right-fill", x - 13.5F * scale, y + 2.5F * scale, 6 * scale);
                } else {
                    icon("bell-simple-fill", x - 13.5F * scale, y + 2.5F * scale, 6 * scale);
                }
                text(entry.text, x + 6 * scale, y + 4 * scale, 6 * scale, text(), false);
            }
        }
    }

    private void place(DragSetting drag, float x, float y) {
        if (Float.isFinite(drag.targetPosition.x) && Float.isFinite(drag.targetPosition.y)
                && drag.targetPosition.x >= 0 && drag.targetPosition.y >= 0
                && Float.isFinite(drag.position.x) && Float.isFinite(drag.position.y)) return;
        drag.set(new org.joml.Vector2f(x, y));
        drag.animationX.set(x);
        drag.animationY.set(y);
    }

    private int ping() {
        var handler = mc.getNetworkHandler();
        var entry = handler == null ? null : handler.getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }

    private void panel(float x, float y, float width, float height) {
        for (int i = 3; i > 0; i--) RenderUtil.Render2D.rect(x - i * scale, y - i * scale + 2 * scale,
                width + 2 * i * scale, height + 2 * i * scale, ColorUtil.getColor(0, 0, 0, 8), (4 + i) * scale);
        RenderUtil.Blur.glass(x, y, width, height, 1, 4 * scale, back(), 0, 0, 0, 0);
    }

    private void icon(String name, float x, float y, float size) {
        if (name == null) return;
        x = Math.round(x * 2F) / 2F;
        y = Math.round((y + 0.75F * scale) * 2F) / 2F;
        Identifier texture = icons.computeIfAbsent(name, key -> Identifier.of("client", "textures/halo/" + key + ".png"));
        RenderUtil.Images.texture(texture, x, y, size, size, accent());
    }

    private void iconFlipped(String name, float x, float y, float size) {
        if (name == null) return;
        x = Math.round(x * 2F) / 2F;
        y = Math.round((y + 0.75F * scale) * 2F) / 2F;
        Identifier texture = icons.computeIfAbsent(name, key -> Identifier.of("client", "textures/halo/" + key + ".png"));
        RenderUtil.Images.texture(texture, x, y, size, size, 1F, 0F, 0F, 1F, muted());
    }

    private float stats(String[] values, String[] symbols, float x, float y, float height) {
        float width = 12 * scale;
        for (String value : values) width += Fonts.sadnes.getWidth(value, 6 * scale) + 11 * scale;
        width += (values.length - 1) * 10.5F * scale;
        panel(x, y, width, height);
        float cursor = x + 6 * scale;
        for (int i = 0; i < values.length; i++) {
            icon(symbols[i], cursor, y + (height - 8 * scale) / 2 - 0.75F * scale, 8 * scale);
            text(values[i], cursor + 11 * scale, y + (height - 6 * scale) / 2, 6 * scale, text(), i == 0);
            cursor += Fonts.sadnes.getWidth(values[i], 6 * scale) + 11 * scale;
            if (i + 1 < values.length) {
                RenderUtil.Render2D.rect(cursor + 5 * scale, y + (height - 6 * scale) / 2, 0.5F * scale, 6 * scale, ColorUtil.getColor(255, 0.08F));
                cursor += 10.5F * scale;
            }
        }
        return width;
    }

    private void drawItem(ItemStack stack, float x, float y, float itemScale, EventDisplay event) {
        if (ItemRender.needsContextRender(stack)) {
            float compensation = 2F / (float) mc.getWindow().getScaleFactor();
            var matrices = event.getDrawContext().getMatrices();
            matrices.pushMatrix();
            matrices.translate(x * compensation, y * compensation);
            matrices.scale(itemScale * compensation, itemScale * compensation);
            event.getDrawContext().drawItem(stack, 0, 0);
            matrices.popMatrix();
        }
        else ItemRender.drawItem(stack, x, y, itemScale, 1);
    }

    @SuppressWarnings("unchecked")
    private void face(LivingEntity entity, float x, float y, float size, float delta) {
        var base = mc.getEntityRenderDispatcher().getRenderer(entity);
        if (base instanceof LivingEntityRenderer<?, ?, ?>) {
            var renderer = (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>) base;
            var state = renderer.getAndUpdateRenderState(entity, delta);
            RenderUtil.Images.texture(renderer.getTexture(state), x, y, size, size,
                    8F / 64, 8F / 64, 16F / 64, 16F / 64, ColorUtil.getColor(255), 0, 3 * scale);
        }
    }

    private void text(String value, float x, float y, float size, int color, boolean bold) {
        float pixels = 2F;
        x = Math.round(x * pixels) / pixels;
        y = Math.round(y * pixels) / pixels;
        if (bold) Fonts.sadnesBold.draw(value, x, y, size, color);
        else Fonts.sadnes.draw(value, x, y, size, color);
    }

    private void rightText(String value, float right, float y, float size, int color) {
        text(value, right - Fonts.sadnes.getWidth(value, size), y, size, color, false);
    }
}
