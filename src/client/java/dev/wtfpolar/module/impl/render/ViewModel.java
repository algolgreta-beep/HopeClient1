package dev.wtfpolar.module.impl.render;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.event_impl.RenderItemEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.math.Keyboard;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

@ModuleInfo(name = "ViewModel", category = Category.RENDER,
        desc = "Открой чат: ЛКМ тащи — двигать, колесо — размер (Shift — глубина), СКМ — сброс. Для каждого предмета своё")
public class ViewModel extends Module {

    private static ViewModel instance;

    public static ViewModel getInstance() {
        return instance;
    }

    private final Map<String, float[]> profiles = new HashMap<>();
    private final double[] last = {Double.NaN, Double.NaN, Double.NaN, Double.NaN};
    private boolean dirty;
    private long lastSave;

    public ViewModel() {
        instance = this;
        load();
    }

    private static String key(ItemStack stack) {
        return stack == null || stack.isEmpty() ? "hand" : Registries.ITEM.getId(stack.getItem()).toString();
    }

    private float[] profile(ItemStack stack, boolean create) {
        String k = key(stack);
        float[] p = profiles.get(k);
        if (p == null && create) {
            p = new float[]{0, 0, 0, 1};
            profiles.put(k, p);
        }
        return p;
    }

    private boolean editing() {
        return mc.currentScreen instanceof ChatScreen;
    }


    @EventHandler
    public void onKey(EventKey e) {
        if (!isEnabled() || !editing() || mc.player == null) return;
        boolean up = e.getKey() == Keyboard.MOUSE_WHEEL_UP.getKey();
        boolean down = e.getKey() == Keyboard.MOUSE_WHEEL_DOWN.getKey();
        if (!up && !down) {
            if (e.getKey() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                profiles.remove(key(mc.player.getMainHandStack()));
                dirty = true;
            }
            return;
        }
        float[] p = profile(mc.player.getMainHandStack(), true);
        boolean shift = GLFW.glfwGetKey(mc.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS;
        if (shift) {
            p[2] = clamp(p[2] + (up ? 0.05f : -0.05f), -2f, 2f);
        } else {
            p[3] = clamp(p[3] * (up ? 1.06f : 1f / 1.06f), 0.2f, 3f);
        }
        dirty = true;
    }


    @EventHandler
    public void onRenderItem(RenderItemEvent e) {
        if (!isEnabled() || mc.player == null) return;
        boolean main = e.getHand() == Hand.MAIN_HAND;
        ItemStack stack = mc.player.getStackInHand(e.getHand());

        if (editing()) drag(main, stack);
        else last[main ? 0 : 2] = Double.NaN;

        float[] p = profile(stack, false);
        if (p == null) return;
        float side = e.isRightHand() ? 1f : -1f;
        e.getMatrix().translate(p[0] * side, p[1], p[2]);
        saveLater();
    }

    public void applyScale(MatrixStack matrices, Hand hand) {
        if (!isEnabled() || mc.player == null) return;
        float[] p = profile(mc.player.getStackInHand(hand), false);
        if (p == null || p[3] == 1f) return;
        matrices.scale(p[3], p[3], p[3]);
    }

    private void drag(boolean main, ItemStack stack) {
        long win = mc.getWindow().getHandle();
        int button = main ? GLFW.GLFW_MOUSE_BUTTON_LEFT : GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        int i = main ? 0 : 2;
        double mx = mc.mouse.getX(), my = mc.mouse.getY();
        if (GLFW.glfwGetMouseButton(win, button) != GLFW.GLFW_PRESS) {
            last[i] = Double.NaN;
            return;
        }
        if (!Double.isNaN(last[i])) {
            double dx = mx - last[i], dy = my - last[i + 1];
            if (dx != 0 || dy != 0) {
                float[] p = profile(stack, true);
                float k = 2.4f / Math.max(1, mc.getWindow().getHeight());
                float side = main == (mc.player.getMainArm() == net.minecraft.util.Arm.RIGHT) ? 1f : -1f;
                p[0] = clamp(p[0] + (float) dx * k * side, -2f, 2f);
                p[1] = clamp(p[1] - (float) dy * k, -2f, 2f);
                dirty = true;
            }
        }
        last[i] = mx;
        last[i + 1] = my;
    }

    private static float clamp(float v, float a, float b) {
        return Math.max(a, Math.min(b, v));
    }


    private File file() {
        return new File(mc.runDirectory, "Apple/viewmodel.properties");
    }

    private void saveLater() {
        if (!dirty || System.currentTimeMillis() - lastSave < 1500) return;
        if (editing() && (GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS)) return;
        save();
    }

    private void save() {
        dirty = false;
        lastSave = System.currentTimeMillis();
        try {
            Properties pr = new Properties();
            for (var en : profiles.entrySet()) {
                float[] p = en.getValue();
                pr.setProperty(en.getKey(), p[0] + "," + p[1] + "," + p[2] + "," + p[3]);
            }
            File f = file();
            f.getParentFile().mkdirs();
            try (FileWriter w = new FileWriter(f)) {
                pr.store(w, "Apple ViewModel");
            }
        } catch (Exception ignored) {
        }
    }

    private void load() {
        try {
            File f = file();
            if (!f.exists()) return;
            Properties pr = new Properties();
            try (FileReader r = new FileReader(f)) {
                pr.load(r);
            }
            for (String k : pr.stringPropertyNames()) {
                String[] s = pr.getProperty(k).split(",");
                if (s.length < 4) continue;
                profiles.put(k, new float[]{Float.parseFloat(s[0]), Float.parseFloat(s[1]),
                        Float.parseFloat(s[2]), Float.parseFloat(s[3])});
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDisable() {
        if (dirty) save();
    }
}
