package dev.wtfpolar.module.impl.render;

import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

@ModuleInfo(name = "Zoom", desc = "Плавный зум", category = Category.RENDER, autoEnabled = true)
public class Zoom extends Module {

    public final BindSetting zoomKey = new BindSetting(this, "Клавиша зума", GLFW.GLFW_KEY_V);
    public final ModeSetting mode = new ModeSetting(this, "На что зумить", "Весь экран", "Весь экран", "Плечо камеры");
    public final SliderSetting power = new SliderSetting(this, "Сила зума", 4.0F, 1.5F, 12.0F, 0.5F);
    public final SliderSetting limit = new SliderSetting(this, "Как далеко", 10.0F, 2.0F, 30.0F, 0.5F);
    public final SliderSetting smooth = new SliderSetting(this, "Плавность", 70.0F, 0.0F, 98.0F, 2.0F);
    public final BooleanSetting scroll = new BooleanSetting(this, "Колесом ближе/дальше", true);

    private static Zoom instance;

    private float current = 1.0F;
    private float wheelMul = 1.0F;
    private long lastNanos;

    public Zoom() {
        instance = this;
    }

    public static Zoom get() {
        return instance;
    }

    private boolean down() {
        if (!isEnabled()) return false;
        if (mc.getWindow() == null || mc.player == null || mc.world == null) return false;
        if (mc.currentScreen != null) return false;
        int k = zoomKey.getValue();
        if (k <= 0) return false;
        return InputUtil.isKeyPressed(mc.getWindow(), k);
    }

    public float applyFov(float baseFov) {
        tick();
        return baseFov / Math.max(1.0F, current);
    }

    public float cameraDolly() {
        if (!mode.is("Плечо камеры")) return 0.0F;
        float p = Math.max(1.0F, current);
        if (p <= 1.001F) return 0.0F;
        return (1.0F - 1.0F / p) * 4.0F;
    }

    public boolean consumeScroll(boolean up) {
        if (!isEnabled() || !scroll.getValue() || !down()) return false;
        float base = Math.max(0.5F, power.getValue());
        float max = Math.max(base, limit.getValue());
        float step = 1.15F;
        wheelMul = Math.max(0.4F, Math.min(wheelMul * (up ? step : 1.0F / step), max / base));
        return true;
    }

    private void tick() {
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1_000_000_000.0F);
        lastNanos = now;
        boolean hold = down();
        float target = hold ? Math.min(Math.max(0.5F, power.getValue()) * wheelMul, Math.max(power.getValue(), limit.getValue())) : 1.0F;
        float s = Math.max(0.0F, Math.min(0.98F, smooth.getValue() / 100.0F));
        float rate = 4.0F + (1.0F - s) * 42.0F;
        float k = 1.0F - (float) Math.exp(-rate * dt);
        current += (target - current) * k;
        if (Math.abs(target - current) < 0.002F) current = target;
        if (!hold && current <= 1.002F) wheelMul = 1.0F;
    }
}
