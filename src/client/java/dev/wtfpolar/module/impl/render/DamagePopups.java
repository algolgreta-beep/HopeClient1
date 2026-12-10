package dev.wtfpolar.module.impl.render;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(
        name = "Damage Popups",
        category = Category.RENDER,
        desc = "Красивые всплывающие цифры урона и лечения"
)
public class DamagePopups extends Module {

    private static final long LIFE = 1100L;
    private static final double RANGE = 48.0;

    private final Map<Integer, Float> health = new HashMap<>();
    private final List<Popup> popups = new ArrayList<>();

    private static final class Popup {
        final Vec3d origin;
        final double driftX, driftZ;
        final String text;
        final int color;
        final boolean big;
        final long born = System.currentTimeMillis();

        Popup(Vec3d origin, String text, int color, boolean big) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            this.origin = origin;
            this.driftX = r.nextDouble(-0.35, 0.35);
            this.driftZ = r.nextDouble(-0.35, 0.35);
            this.text = text;
            this.color = color;
            this.big = big;
        }
    }

    @Override
    public void onDisable() {
        health.clear();
        popups.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.world == null || mc.player == null) {
            health.clear();
            popups.clear();
            return;
        }
        Map<Integer, Float> seen = new HashMap<>();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == mc.player) continue;
            if (mc.player.squaredDistanceTo(entity) > RANGE * RANGE) continue;
            float hp = living.getHealth() + living.getAbsorptionAmount();
            Float prev = health.get(entity.getId());
            seen.put(entity.getId(), hp);
            if (prev == null || !living.isAlive() && hp <= 0 && prev <= 0) continue;
            float diff = hp - prev;
            if (Math.abs(diff) < 0.5f) continue;
            Vec3d at = new Vec3d(entity.getX(), entity.getY() + entity.getHeight() * 0.85, entity.getZ());
            if (diff < 0) {
                float dmg = -diff;
                boolean big = dmg >= 6f;
                popups.add(new Popup(at, format(dmg), damageColor(dmg), big));
            } else {
                popups.add(new Popup(at, "+" + format(diff), 0xFF5CFF8A, false));
            }
        }
        health.clear();
        health.putAll(seen);
        if (popups.size() > 60) popups.subList(0, popups.size() - 60).clear();
    }

    @EventHandler
    public void onDisplay(EventDisplay e) {
        if (mc.world == null || mc.player == null || popups.isEmpty()) return;
        long now = System.currentTimeMillis();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();

        Iterator<Popup> it = popups.iterator();
        while (it.hasNext()) {
            Popup p = it.next();
            float t = (now - p.born) / (float) LIFE;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float rise = easeOutCubic(t);
            Vec3d pos = p.origin.add(p.driftX * rise, 0.9 * rise, p.driftZ * rise);
            Vec3d screen = Projection.projectPoint(pos);
            if (screen == null) continue;

            double dist = cam.distanceTo(pos);
            float distScale = (float) MathHelper.clamp(7.0 / Math.max(dist, 0.1), 0.45, 1.3);
            float pop = t < 0.12f ? easeOutBack(t / 0.12f) : 1f;
            float alpha = t > 0.6f ? 1f - (t - 0.6f) / 0.4f : 1f;
            float size = (p.big ? 13f : 10f) * distScale * pop;
            if (size < 1f || alpha <= 0.02f) continue;

            float w = Fonts.sf_bold.getWidth(p.text, size);
            float h = Fonts.sf_bold.getHeight(size);
            float x = (float) screen.x - w / 2f;
            float y = (float) screen.y - h / 2f;

            int shadow = withAlpha(0xFF000000, alpha * 0.55f);
            float o = Math.max(0.6f, size * 0.07f);
            Fonts.sf_bold.draw(p.text, x + o, y + o, size, shadow);
            if (p.big) {
                int glow = withAlpha(p.color, alpha * 0.35f);
                Fonts.sf_bold.draw(p.text, x - o, y, size, glow);
                Fonts.sf_bold.draw(p.text, x + o, y - o, size, glow);
            }
            Fonts.sf_bold.draw(p.text, x, y, size, withAlpha(p.color, alpha));
        }
    }

    private static String format(float v) {
        float hearts = v / 2f;
        String s = hearts == Math.floor(hearts)
                ? String.valueOf((int) hearts)
                : String.format(Locale.US, "%.1f", hearts);
        return s + "❤";
    }

    private static int damageColor(float dmg) {
        if (dmg >= 10f) return 0xFFFF3B5C;
        if (dmg >= 6f) return 0xFFFF7A2E;
        if (dmg >= 3f) return 0xFFFFC23D;
        return 0xFFFFF2B0;
    }

    private static int withAlpha(int color, float a) {
        int alpha = MathHelper.clamp((int) (((color >>> 24) & 0xFF) * a), 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private static float easeOutCubic(float t) {
        float f = 1f - t;
        return 1f - f * f * f;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1f;
        float f = t - 1f;
        return 1f + c3 * f * f * f + c1 * f * f;
    }
}
