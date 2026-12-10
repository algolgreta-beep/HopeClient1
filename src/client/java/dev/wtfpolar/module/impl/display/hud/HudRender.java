package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class HudRender {
    private static final float M = HudKit.MARGIN;

    private HudRender() {
    }

    public static void render(MinecraftClient mc, DrawContext ctx, float sw, float sh) {
        Hud hud = Hud.get();
        if (hud == null || !hud.isEnabled() || mc.player == null || mc.options.hudHidden || ctx == null) {
            return;
        }
        try {
            Toasts.tick(mc, hud);

            if (hud.on("Ватермарка")) {
                element(ctx, "nh.watermark", () -> Watermark.render(mc, hud, M, M));
            }
            if (hud.on("Кулдауны")) {
                element(ctx, "nh.cooldowns", () -> Lists.cooldowns(mc, sw / 2.0F, M));
            }
            float[] leftUsed = {0.0F};
            if (hud.on("Хоткеи")) {
                element(ctx, "nh.keybinds", () -> leftUsed[0] = Lists.keybinds(hud, M, sh * (440.0F / 1080.0F)));
            }
            if (hud.on("Броня")) {
                float y = sh * (440.0F / 1080.0F) + leftUsed[0];
                element(ctx, "nh.armor", () -> Lists.armor(mc, M, y));
            }
            float column = sh * (300.0F / 1080.0F);
            if (hud.on("Зелья")) {
                float y = column;
                float[] used = {0.0F};
                element(ctx, "nh.potions", () -> used[0] = Lists.potions(mc, hud, sw - M, y));
                column += used[0];
            }
            if (hud.on("Стафф")) {
                float y = column;
                float[] used = {0.0F};
                element(ctx, "nh.staff", () -> used[0] = Lists.staff(mc, sw - M, y));
                column += used[0];
            }
            if (hud.on("Ведомости")) {
                float y = column;
                element(ctx, "nh.warden", () -> Lists.warden(sw - M, y));
            }
            if (hud.on("Таргет худ")) {
                element(ctx, "nh.target", () -> Target.render(mc, sw / 2.0F - 60.0F, sh / 2.0F + 20.0F));
            }
            if (hud.on("Инвентарь")) {
                element(ctx, "nh.inventory", () -> Extras.inventory(mc, M, sh * 0.62F));
            }
            if (hud.on("Бинды предметов")) {
                element(ctx, "nh.hotkeys", () -> Lists.hotkeys(mc, sw / 2.0F, sh - 40.0F));
            }
            if (hud.on("Музыка")) {
                element(ctx, "nh.music", () -> Extras.music(M, sh - M - 36.0F));
            }
            if (hud.on("Уведомления")) {
                element(ctx, "nh.notify", () -> Toasts.render(sw, sh));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void element(DrawContext ctx, String id, Runnable draw) {
        ctx.createNewRootLayer();
        float scale = HudManager.animatedScale(id);
        float[] center = HudManager.getGet(id);
        boolean scaled = Math.abs(scale - 1.0F) > 0.001F && center != null;
        if (scaled) HudRenderContext.pushUniformScale(center[0], center[1], scale);
        try {
            draw.run();
        } finally {
            if (scaled) HudRenderContext.popMatrix2();
        }
    }

    public static boolean click(double x, double y, int button) {
        Hud hud = Hud.get();
        return hud != null && hud.isEnabled() && hud.on("Музыка") && Extras.musicClick(x, y, button);
    }
}
