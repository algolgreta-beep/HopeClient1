package dev.wtfpolar.module.impl.render.lyrics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.font.Font;

public class LyricParticle3D {
    private final String text;
    private final Vec3d basePosition;
    private final long spawnTimeMs;
    private final long durationMs;
    private final float floatHeight;
    private final float tiltSign;
    private boolean forceExpire = false;

    public LyricParticle3D(String text, Vec3d basePosition, long spawnTimeMs, long durationMs, float floatHeight) {
        this.text = text;
        this.basePosition = basePosition;
        this.spawnTimeMs = spawnTimeMs;
        this.durationMs = durationMs;
        this.floatHeight = floatHeight;
        this.tiltSign = Math.random() > 0.5 ? 1.0f : -1.0f;
    }

    public Vec3d getBasePosition() {
        return basePosition;
    }

    public void dismiss() {
        this.forceExpire = true;
    }

    public boolean isDead(long nowMs) {
        return forceExpire || (nowMs - spawnTimeMs >= durationMs);
    }

    public String getText() {
        return text;
    }

    public void render(Camera camera, Font font, String animMode, int colorRgb, long nowMs) {
        try {
            renderInternal(camera, font, animMode, colorRgb, nowMs);
        } catch (Throwable ignored) {
        }
    }

    private void renderInternal(Camera camera, Font font, String animMode, int colorRgb, long nowMs) {
        long elapsed = nowMs - spawnTimeMs;
        if (elapsed < 0 || elapsed > durationMs || forceExpire) return;

        float progress = MathHelper.clamp((float) elapsed / (float) durationMs, 0.0f, 1.0f);

        float alpha = 1.0f;
        double offsetY = 0.0;
        float animScale = 1.0f;
        String displayText = this.text;

        switch (animMode) {
            case "Typewriter" -> {
                if (progress < 0.30f) {
                    float typeProgress = progress / 0.30f;
                    int visibleChars = Math.min(this.text.length(), (int) Math.ceil(this.text.length() * typeProgress));
                    displayText = this.text.substring(0, Math.max(1, visibleChars));
                    alpha = Math.min(1.0f, progress / 0.08f);
                    offsetY = progress * (floatHeight * 0.2);
                } else if (progress < 0.75f) {
                    displayText = this.text;
                    alpha = 1.0f;
                    offsetY = progress * (floatHeight * 0.2);
                } else {
                    float eraseProgress = (progress - 0.75f) / 0.25f;
                    int remainingChars = Math.max(0, this.text.length() - (int) Math.floor(this.text.length() * eraseProgress));
                    displayText = this.text.substring(0, remainingChars);
                    alpha = 1.0f - (eraseProgress * 0.7f);
                    offsetY = progress * (floatHeight * 0.2);
                }
            }
            case "PopScale" -> {
                if (progress < 0.18f) {
                    float t = progress / 0.18f;
                    alpha = easeOutCubic(t);
                    animScale = 0.35f + 0.65f * easeOutBack(t);
                    offsetY = -0.04 * (1.0f - easeOutCubic(t));
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                    animScale = 1.0f;
                    offsetY = 0.0;
                } else {
                    float t = (progress - 0.80f) / 0.20f;
                    alpha = 1.0f - easeInCubic(t);
                    animScale = 1.0f - 0.05f * t;
                    offsetY = 0.03 * easeInCubic(t);
                }
            }
            case "KineticSlide" -> {
                if (progress < 0.20f) {
                    float t = progress / 0.20f;
                    alpha = easeOutCubic(t);
                    offsetY = -0.15 * (1.0f - easeOutCubic(t));
                    animScale = 0.92f + 0.08f * t;
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                    offsetY = 0.0;
                    animScale = 1.0f;
                } else {
                    float t = (progress - 0.80f) / 0.20f;
                    alpha = 1.0f - easeInCubic(t);
                    offsetY = 0.05 * easeInCubic(t);
                    animScale = 1.0f - 0.04f * t;
                }
            }
            case "Fade" -> {
                if (progress < 0.15f) {
                    alpha = progress / 0.15f;
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                } else {
                    alpha = 1.0f - ((progress - 0.80f) / 0.20f);
                }
            }
            default -> {
                if (progress < 0.15f) {
                    float t = progress / 0.15f;
                    alpha = easeOutCubic(t);
                    offsetY = -0.06 * (1.0f - easeOutCubic(t));
                    animScale = 0.93f + 0.07f * easeOutBack(t);
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                    offsetY = 0.0;
                    animScale = 1.0f;
                } else {
                    float t = (progress - 0.80f) / 0.20f;
                    alpha = 1.0f - easeInCubic(t);
                    offsetY = 0.04 * easeInCubic(t);
                    animScale = 1.0f - 0.03f * t;
                }
            }
        }

        alpha = MathHelper.clamp(alpha, 0.0f, 1.0f);
        if (alpha <= 0.001f || displayText == null || displayText.isBlank()) return;

        Vec3d camPos = camera.getCameraPos();
        Vec3d worldPos = basePosition.add(0.0, offsetY, 0.0);

        float cameraYaw = MinecraftClient.getInstance().player != null ? MinecraftClient.getInstance().player.getYaw() : 0.0F;
        float cameraPitch = MinecraftClient.getInstance().player != null ? MinecraftClient.getInstance().player.getPitch() : 0.0F;
        double yawRad = Math.toRadians(cameraYaw);
        double pitchRad = Math.toRadians(cameraPitch);
        Vec3d forward = new Vec3d(-Math.sin(yawRad) * Math.cos(pitchRad), -Math.sin(pitchRad), Math.cos(yawRad) * Math.cos(pitchRad));
        if (worldPos.subtract(camPos).dotProduct(forward) <= 0.0) return;

        Vec3d screen;
        try {
            screen = Projection.worldSpaceToScreenSpace(worldPos);
        } catch (Throwable t) {
            return;
        }
        if (screen == null || screen.equals(Vec3d.ZERO)) return;
        if (Double.isNaN(screen.x) || Double.isNaN(screen.y) || Double.isInfinite(screen.x) || Double.isInfinite(screen.y)) return;

        double dist = Math.max(0.8, camPos.distanceTo(worldPos));
        float size = (float) (26.0 * animScale * (2.6 / dist));
        size = MathHelper.clamp(size, 5.0f, 42.0f);

        int alphaInt = (int) (alpha * 255.0f);
        int finalColor = (alphaInt << 24) | (colorRgb & 0x00FFFFFF);

        font.drawCentered(displayText, (float) screen.x, (float) screen.y, size, finalColor);
    }

    private static float easeOutCubic(float t) {
        return 1.0f - (float) Math.pow(1.0f - t, 3);
    }

    private static float easeInCubic(float t) {
        return (float) Math.pow(t, 3);
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1.0f;
        return 1.0f + c3 * (float) Math.pow(t - 1.0f, 3) + c1 * (float) Math.pow(t - 1.0f, 2);
    }
}
