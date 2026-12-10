package dev.wtfpolar.screen;

import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;

import java.util.ArrayList;
import java.util.List;

public final class ClickParticles {

    private ClickParticles() {}

    public static void add(List<Particle> list, float x, float y) {
        if (list != null) list.add(new Particle(x, y));
    }

    public static void render(List<Particle> list) {
        if (list == null || list.isEmpty()) return;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).render()) list.remove(i);
        }
    }

    public static class Particle {
        private final Animation anim = new Animation();
        private final long expireAt = System.nanoTime() + 300_000_000L;
        private final float x, y;
        private boolean fading;

        Particle(float x, float y) {
            this.x = x;
            this.y = y;
            anim.set(0);
            anim.run(1, 0.2, Easings.SINE_IN_OUT);
        }

        public boolean render() {
            if (!fading && System.nanoTime() >= expireAt) {
                fading = true;
                anim.run(0, 0.2, Easings.SINE_IN_OUT);
            }
            anim.update();
            float progress = (float) Math.max(0.0, Math.min(1.0, anim.get()));
            float scale = fading ? progress : overshoot(progress);
            float len = 3.0F * Math.max(1.0E-4F, scale);
            int alpha = Math.round(220.0F * progress);
            int color = ColorUtil.getColor(255, 255, 255, alpha);

            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(45.0 + 90.0 * i);
                float cx = x + (float) (Math.cos(angle) * len);
                float cy = y + (float) (Math.sin(angle) * len);
                RenderUtil.Render2D.rect(cx - 0.5F, cy - 0.5F, 1.0F, 1.0F, color, 0.5F);
            }
            return fading && progress <= 0.01F;
        }

        private float overshoot(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t < 0.6F) return t / 0.6F;
            if (t < 0.8F) return 1.0F + (t - 0.6F) / 0.5F * 0.5F;
            return 1.2F - (t - 0.8F) / 0.2F * 0.2F;
        }
    }
}
