package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.Client;
import dev.wtfpolar.gui.ModelBuilder;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

final class Toasts {
    private static final String ID = "nh.notify";
    private static final long LIFE = 2600L;
    private static final long FADE = 260L;
    private static final int MAX = 5;

    private static final class Toast {
        final Parts.Chip chip = new Parts.Chip("toast");
        RegistryEntry<StatusEffect> effect;
        long start = System.currentTimeMillis();
        long end = start + LIFE;
        boolean live;
        final Animation offset = new Animation();
        boolean placed;

        Toast() {
            this.chip.unitGap = 2.0F;
        }
    }

    private static final List<Toast> toasts = new ArrayList<>();
    private static final Map<Module, Boolean> moduleState = new IdentityHashMap<>();
    private static final Map<RegistryEntry<StatusEffect>, Integer> effectSeconds = new HashMap<>();
    private static final Toast preview = new Toast();
    private static boolean primed;
    private static long scanAt;

    private Toasts() {
    }


    static void tick(MinecraftClient mc, Hud hud) {
        long now = System.currentTimeMillis();
        if (!primed || now - scanAt >= 50L) {
            scanAt = now;
            trackModules(hud);
            trackEffects(mc, hud, now);
            primed = true;
        }
        refreshLive(mc, hud, now);
    }

    private static void trackModules(Hud hud) {
        Client client = Client.get();
        if (client == null || client.moduleManager() == null) return;
        boolean notify = hud.notify.getValue("Функциях");
        for (Module module : client.moduleManager().values()) {
            if (module.isHidden()) continue;
            Boolean before = moduleState.put(module, module.isEnabled());
            if (primed && notify && before != null && before != module.isEnabled()) {
                Toast t = new Toast();
                t.chip.icon = HudKit.guiIcon(module.isEnabled() ? "circle-check" : ModelBuilder.iconFor(module));
                t.chip.iconColor = module.isEnabled() ? HudKit.ICON : HudKit.META;
                t.chip.value = module.getBigName() == null ? module.getName() : module.getBigName();
                t.chip.unit = module.isEnabled() ? "enabled" : "disabled";
                push(t);
            }
        }
    }

    private static void trackEffects(MinecraftClient mc, Hud hud, long now) {
        if (mc.player == null) {
            effectSeconds.clear();
            return;
        }
        int warn = Math.round(hud.warnSeconds.getValue());
        Map<RegistryEntry<StatusEffect>, Integer> current = new HashMap<>();
        for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
            if (effect.isInfinite()) continue;
            int seconds = effect.getDuration() / 20;
            current.put(effect.getEffectType(), seconds);
            Integer before = effectSeconds.get(effect.getEffectType());
            if (primed && hud.notify.getValue("Конце зелья") && before != null && before > warn && seconds <= warn && seconds > 0) {
                Toast t = new Toast();
                t.effect = effect.getEffectType();
                t.chip.effect = effect.getEffectType();
                t.chip.value = title(effect);
                t.chip.unit = endsIn(seconds);
                t.live = true;
                t.end = now + (seconds + 3) * 1000L;
                push(t);
            }
        }
        if (primed) {
            for (Map.Entry<RegistryEntry<StatusEffect>, Integer> old : effectSeconds.entrySet()) {
                if (current.containsKey(old.getKey())) continue;
                Toast live = liveToast(old.getKey());
                if (live != null) {
                    live.live = false;
                    live.chip.unit = "ended";
                    live.end = now + LIFE;
                } else if (hud.notify.getValue("Зелье закончилось") && old.getValue() <= 2) {
                    Toast t = new Toast();
                    t.chip.effect = old.getKey();
                    t.chip.value = old.getKey().value().getName().getString();
                    t.chip.unit = "ended";
                    push(t);
                }
            }
        }
        effectSeconds.clear();
        effectSeconds.putAll(current);
    }

    private static void refreshLive(MinecraftClient mc, Hud hud, long now) {
        if (mc.player == null) return;
        int warn = Math.round(hud.warnSeconds.getValue());
        for (Toast t : toasts) {
            if (!t.live) continue;
            StatusEffectInstance effect = mc.player.getStatusEffect(t.effect);
            if (effect == null) continue;
            int seconds = effect.getDuration() / 20;
            if (seconds > warn + 1) {
                t.live = false;
                t.chip.unit = "renewed";
                t.end = Math.min(t.end, now + 1500L);
            } else {
                t.chip.unit = endsIn(seconds);
            }
        }
    }

    private static Toast liveToast(RegistryEntry<StatusEffect> effect) {
        for (Toast t : toasts) if (t.live && t.effect == effect) return t;
        return null;
    }

    private static String title(StatusEffectInstance effect) {
        String level = HudKit.roman(effect.getAmplifier() + 1);
        String name = effect.getEffectType().value().getName().getString();
        return level.isEmpty() ? name : name + " " + level;
    }

    private static String endsIn(int seconds) {
        return "ends in " + Math.max(0, seconds) + "s";
    }

    private static void push(Toast t) {
        toasts.add(t);
        long now = System.currentTimeMillis();
        int alive = 0;
        for (int i = toasts.size() - 1; i >= 0; i--) {
            Toast x = toasts.get(i);
            if (x.end > now && ++alive > MAX) x.end = Math.min(x.end, now);
        }
    }


    static void render(float sw, float sh) {
        long now = System.currentTimeMillis();
        Iterator<Toast> it = toasts.iterator();
        while (it.hasNext()) {
            if (now > it.next().end + FADE) it.remove();
        }
        List<Toast> shown = toasts;
        if (toasts.isEmpty() && HudRenderContext.isVisible()) {
            preview.chip.clearLead();
            preview.chip.icon = HudKit.guiIcon("circle-check");
            preview.chip.value = "AutoTotem";
            preview.chip.unit = "enabled";
            preview.start = now - 1000L;
            preview.end = now + 1000L;
            shown = List.of(preview);
        }
        if (shown.isEmpty()) return;

        float[] pos = HudManager.getPosition(ID, sw / 2.0F, sh * 0.68F);
        float cx = pos[0];
        float top = pos[1];
        float maxW = 0.0F;
        float stack = 0.0F;
        for (Toast t : shown) {
            float a = alpha(t, now);
            float w = t.chip.width();
            maxW = Math.max(maxW, w);
            t.offset.update();
            if (!t.placed) {
                t.placed = true;
                t.offset.resetTo(stack);
            } else {
                t.offset.animateTo(stack, 0.3, Easings.EASE_OUT_QUART);
            }
            if (a > 0.003F) t.chip.draw(cx - w / 2.0F, top + t.offset.floatValue() + (1.0F - a) * 4.0F, a);
            stack += (HudKit.CHIP_H + HudKit.GAP) * a;
        }
        HudManager.registerElement(ID, cx - maxW / 2.0F, top, Math.max(maxW, 1.0F), Math.max(HudKit.CHIP_H, stack - HudKit.GAP), cx, top);
    }

    private static float alpha(Toast t, long now) {
        float in = HudKit.clamp01((now - t.start) / (float) FADE);
        float out = HudKit.clamp01((t.end + FADE - now) / (float) FADE);
        float a = Math.min(in, out);
        return 1.0F - (1.0F - a) * (1.0F - a);
    }
}
