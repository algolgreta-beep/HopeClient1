package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.overlay.module.combat.AttackAuraModule;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

import java.util.Locale;

final class Target {
    private static final String ID = "nh.target";
    private static final float W = 120.0F;
    private static final float HEAD = 20.0F;
    private static final float H = HudKit.BODY_PAD * 2.0F + HEAD;
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Animation appear = new Animation();
    private static final Animation health = new Animation();
    private static final Animation healthLag = new Animation();
    private static LivingEntity shown;
    private static long lostAt;

    private Target() {
    }

    static void render(MinecraftClient mc, float defX, float defY) {
        LivingEntity target = find(mc);
        long now = System.currentTimeMillis();
        if (target != null) {
            if (target != shown) {
                shown = target;
                health.resetTo(ratio(target));
                healthLag.resetTo(ratio(target));
            }
            lostAt = now;
        }
        boolean show = target != null || (shown != null && now - lostAt < 1200L && shown.isAlive());
        appear.update();
        appear.animateTo(show ? 1.0 : 0.0, 0.3, Easings.EASE_OUT_QUART);
        float a = appear.floatValue();
        if (a <= 0.003F || shown == null) {
            if (a <= 0.003F) shown = null;
            return;
        }
        LivingEntity e = shown;
        float[] pos = HudManager.getPosition(ID, defX, defY);
        float x = pos[0];
        float y = pos[1];
        HudManager.register(ID, x, y, W, H);
        y += (1.0F - a) * 3.0F;

        HudKit.panel(x, y, W, H, HudKit.CHIP, a);

        float hx = x + HudKit.BODY_PAD;
        float hy = y + HudKit.BODY_PAD;
        float hurt = e.hurtTime > 0 ? e.hurtTime / 10.0F : 0.0F;
        int tint = UiTheme.lerpColor(0xFFFFFFFF, 0xFFFF8080, hurt);
        float hs = HEAD * (1.0F - hurt * 0.08F);
        float ho = (HEAD - hs) / 2.0F;
        if (e instanceof AbstractClientPlayerEntity player) {
            HudKit.head(player.getSkin().body().texturePath().toString(), hx + ho, hy + ho, hs, 4.0F, HudKit.with(tint, a));
        } else {
            HudKit.rect(hx, hy, HEAD, HEAD, 4.0F, HudKit.with(0xFFFFFFFF, 0.06F * a));
            HudKit.image(HudKit.guiIcon("crosshairs"), hx + 6.0F, hy + 6.0F, 8.0F, HudKit.with(hurt > 0 ? tint : HudKit.ICON, a));
        }

        float tx = hx + HEAD + 6.0F;
        float right = x + W - HudKit.BODY_PAD;
        float line1 = hy + 4.0F;
        float hp = e.getHealth() + e.getAbsorptionAmount();
        String hpText = format(hp);
        float hpW = HudKit.width(FontFace.SEMI, hpText);
        String name = HudKit.fit(FontFace.SEMI_BOLD, e.getName().getString(), right - tx - hpW - 4.0F);
        HudKit.text(FontFace.SEMI_BOLD, name, tx, line1, HudKit.with(HudKit.TEXT, a));
        HudKit.text(FontFace.SEMI, hpText, right - hpW, line1, HudKit.with(HudKit.META, a));

        float ix = tx;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = e.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            HudKit.item(stack, ix, hy + 8.0F, HudKit.SPRITE, a);
            ix += HudKit.SPRITE + 2.0F;
        }

        float ratio = ratio(e);
        health.update();
        health.animateTo(ratio, 0.25, Easings.EASE_OUT_QUART);
        healthLag.update();
        healthLag.animateTo(ratio, 0.9, Easings.EASE_OUT_QUART);
        float barY = hy + HEAD - 2.0F;
        float barW = right - tx;
        HudKit.rect(tx, barY, barW, 2.0F, 1.0F, HudKit.with(0xFFFFFFFF, 0.08F * a));
        HudKit.rect(tx, barY, barW * HudKit.clamp01(Math.max(health.floatValue(), healthLag.floatValue())), 2.0F, 1.0F,
                HudKit.with(0xFFFFFFFF, 0.22F * a));
        HudKit.rect(tx, barY, barW * HudKit.clamp01(health.floatValue()), 2.0F, 1.0F, HudKit.with(HudKit.ICON, a));
        float absorb = e.getMaxHealth() <= 0.0F ? 0.0F : HudKit.clamp01(e.getAbsorptionAmount() / e.getMaxHealth());
        if (absorb > 0.0F) HudKit.rect(tx, barY, barW * absorb, 2.0F, 1.0F, HudKit.with(HudKit.AMBER, 0.9F * a));
    }

    private static LivingEntity find(MinecraftClient mc) {
        if (mc.player == null) return null;
        try {
            AttackAuraModule aura = AttackAuraModule.getInstance();
            if (aura.isEnabled() && aura.getTarget() instanceof LivingEntity living && living.isAlive()) return living;
        } catch (Throwable ignored) {
        }
        if (mc.targetedEntity instanceof LivingEntity living && living != mc.player && living.isAlive()) return living;
        return HudRenderContext.isVisible() ? mc.player : null;
    }

    private static float ratio(LivingEntity e) {
        return e.getMaxHealth() <= 0.0F ? 0.0F : HudKit.clamp01(e.getHealth() / e.getMaxHealth());
    }

    private static String format(float hp) {
        return String.format(Locale.ROOT, hp % 1.0F < 0.05F ? "%.0f" : "%.1f", hp) + " hp";
    }
}
