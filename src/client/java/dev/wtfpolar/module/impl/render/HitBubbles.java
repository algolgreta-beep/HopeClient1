package dev.wtfpolar.module.impl.render;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import dev.wtfpolar.manager.event_impl.AttackEvent;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.utils.render.RenderUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(name = "HitBubbles", desc = "Переливающиеся пузырьки при атаке", category = Category.RENDER)
public final class HitBubbles extends Module {
    private static final int LIMIT = 64;
    private static final int[] COLORS = {0xA8DAFF, 0xD4B1FF, 0xFFBBDD, 0x98F5E1};

    private final SliderSetting count = new SliderSetting(this, "Количество", 6, 1, 12, 1);
    private final SliderSetting size = new SliderSetting(this, "Размер", 12, 5, 24, 1);
    private final SliderSetting lifetime = new SliderSetting(this, "Время жизни", 1.3f, 0.5f, 2.5f, 0.1f);
    private final BooleanSetting glow = new BooleanSetting(this, "Свечение", true);
    private final List<Bubble> bubbles = new ArrayList<>();

    private record Bubble(Vec3d origin, Vec3d drift, float scale, float phase,
                          int color, long born, float seconds) { }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.world == null || mc.player == null || event.isCancelled()
                || !(event.getTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        long now = System.nanoTime();
        for (int i = 0; i < count.getValue().intValue(); i++) {
            Vec3d origin = target.getEntityPos().add(
                    random.nextDouble(-0.25, 0.25) * target.getWidth(),
                    target.getHeight() * random.nextDouble(0.3, 0.85),
                    random.nextDouble(-0.25, 0.25) * target.getWidth());
            bubbles.add(new Bubble(origin,
                    new Vec3d(random.nextDouble(-0.55, 0.55), random.nextDouble(0.65, 1.2), random.nextDouble(-0.55, 0.55)),
                    random.nextFloat(0.65f, 1.15f), random.nextFloat(0, 6.2832f),
                    COLORS[random.nextInt(COLORS.length)], now, lifetime.getValue()));
        }
        if (bubbles.size() > LIMIT) bubbles.subList(0, bubbles.size() - LIMIT).clear();
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.world == null || mc.player == null) {
            bubbles.clear();
            return;
        }
        long now = System.nanoTime();
        bubbles.removeIf(b -> (now - b.born) * 1.0e-9 >= b.seconds);
        if (mc.options.hudHidden) return;
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        for (Bubble bubble : bubbles) {
            float t = MathHelper.clamp((float) ((now - bubble.born) * 1.0e-9 / bubble.seconds), 0, 1);
            float travel = 1 - (1 - t) * (1 - t);
            double sway = Math.sin(t * 5 + bubble.phase) - Math.sin(bubble.phase);
            Vec3d position = bubble.origin.add(bubble.drift.multiply(travel)).add(sway * 0.06, 0, -sway * 0.04);
            Vec3d screen = Projection.projectPoint(position);
            if (screen == null || camera.squaredDistanceTo(position) > 48 * 48) continue;
            if (mc.world.raycast(new RaycastContext(camera, position, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player)).getType() != HitResult.Type.MISS) continue;
            float appear = Math.min(1, t / 0.14f);
            appear = 1 - (1 - appear) * (1 - appear) * (1 - appear);
            float fade = 1 - MathHelper.clamp((t - 0.55f) / 0.45f, 0, 1);
            fade = fade * fade * (3 - 2 * fade);
            float radius = size.getValue() * bubble.scale * appear
                    * (float) MathHelper.clamp(3 / Math.max(0.5, camera.distanceTo(position)), 0.25, 1.5)
                    * (1 + t * 0.12f);
            if (radius < 0.5f || fade < 0.01f) continue;
            float x = (float) screen.x;
            float y = (float) screen.y;
            if (x < -radius * 2 || y < -radius * 2 || x > mc.getWindow().getScaledWidth() + radius * 2
                    || y > mc.getWindow().getScaledHeight() + radius * 2) continue;
            drawBubble(x, y, radius, bubble.color, appear * fade);
        }
    }

    private void drawBubble(float x, float y, float r, int color, float alpha) {
        if (glow.getValue()) {
            Draw.glow(x - r, y - r, r * 2, r * 2,
                    tint(color, alpha * 0.18f), r, r * 0.8f, 1f);
        }
        RenderUtil.Render2D.gradientRect(x - r, y - r, r * 2, r * 2,
                new int[]{tint(0xFFFFFF, alpha * 0.12f), tint(color, alpha * 0.06f),
                        tint(color, alpha * 0.25f), tint(color, alpha * 0.12f)}, r);
        RenderUtil.Render2D.outline(x - r, y - r, r * 2, r * 2,
                Math.max(0.65f, r * 0.065f), tint(color, alpha * 0.78f), r);
        RenderUtil.Render2D.rect(x - r * 0.48f, y - r * 0.58f, r * 0.52f, r * 0.19f,
                tint(0xFFFFFF, alpha * 0.85f), r * 0.095f);
        disc(x - r * 0.57f, y - r * 0.22f, r * 0.07f, tint(0xFFFFFF, alpha * 0.65f));
        disc(x + r * 0.37f, y + r * 0.48f, r * 0.1f, tint(color, alpha * 0.65f));
    }

    private static void disc(float x, float y, float radius, int color) {
        RenderUtil.Render2D.rect(x - radius, y - radius, radius * 2, radius * 2, color, radius);
    }

    private static int tint(int rgb, float opacity) {
        return (MathHelper.clamp(Math.round(opacity * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        bubbles.clear();
    }

    @Override
    public void onDisable() {
        bubbles.clear();
        super.onDisable();
    }
}
