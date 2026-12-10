package dev.wtfpolar.module.impl.render;

import net.minecraft.block.*;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.preview.*;
import dev.wtfpolar.module.api.settings.impl.*;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.JumpShockwaveRenderer;
import java.util.*;

@ModuleInfo(name = "Jump Circle", desc = "Ударные круги при прыжках", category = Category.RENDER)
public class JumpCircle extends Module implements ModulePreview {
    private static JumpCircle instance;
    private final List<Circle> circles = new ArrayList<>();
    private final Map<UUID, PlayerState> states = new HashMap<>();
    private final JumpShockwaveRenderer renderer = new JumpShockwaveRenderer();
    public final BooleanSetting themeColor = new BooleanSetting(this, "Цвет клиента", true);
    public final ColorSetting color = new ColorSetting(this, "Свой цвет", 0xFFBA68FF).setVisible(() -> !themeColor.getValue());
    public final SliderSetting radius = new SliderSetting(this, "Радиус", 1.5f, 0.5f, 2.5f, 0.1f);
    public final SliderSetting width = new SliderSetting(this, "Ширина", 1f, 0.05f, 1.5f, 0.05f);
    public final SliderSetting strength = new SliderSetting(this, "Сила", 2f, 0.1f, 2f, 0.1f);
    public final SliderSetting expandTime = new SliderSetting(this, "Расширение (мс)", 800, 100, 800, 25);
    public final SliderSetting fadeTime = new SliderSetting(this, "Затухание (мс)", 1500, 200, 1500, 25);
    private final PreviewSettings previewSettings = PreviewSettings.of(this, 3.5f, 0f, 2f);

    public JumpCircle() { instance = this; }
    public static JumpCircle getInstance() { return instance; }
    @Override public PreviewSettings previewSettings() { return previewSettings; }
    @Override public void previewSpawn(PreviewContext ctx) { spawn(ctx.anchor().add(0, 0.01, 0)); }
    @Override public void previewStop() { circles.clear(); }
    @Override protected void onDisable() { circles.clear(); states.clear(); renderer.close(); }

    @EventHandler public void onTick(EventTick event) {
        if (mc.world == null || mc.player == null) { circles.clear(); states.clear(); return; }
        Set<UUID> present = new HashSet<>();
        for (PlayerEntity player : java.util.List.of(mc.player)) {
            UUID id = player.getUuid();
            present.add(id);
            Vec3d pos = player.getEntityPos();
            boolean grounded = player.isOnGround();
            PlayerState state = states.get(id);
            if (state == null) { states.put(id, new PlayerState(grounded, pos)); continue; }
            if (grounded) state.ground = pos;
            if (state.grounded && !grounded && (pos.y - state.lastY > 0.02 || player.getVelocity().y > 0))
                spawn(new Vec3d(state.ground.x, groundY(state.ground), state.ground.z));
            state.grounded = grounded;
            state.lastY = pos.y;
        }
        states.keySet().retainAll(present);
    }

    private double groundY(Vec3d pos) {
        BlockPos origin = BlockPos.ofFloored(pos);
        double x = pos.x - origin.getX(), z = pos.z - origin.getZ(), best = Double.NEGATIVE_INFINITY;
        for (int y = origin.getY() + 1; y >= origin.getY() - 2; y--) {
            BlockPos at = new BlockPos(origin.getX(), y, origin.getZ());
            BlockState block = mc.world.getBlockState(at);
            for (Box box : block.getOutlineShape(mc.world, at).getBoundingBoxes()) {
                if (x < box.minX || x > box.maxX || z < box.minZ || z > box.maxZ) continue;
                double top = y + box.maxY;
                if ((Math.abs(top - pos.y) <= 0.01 || block.isOf(Blocks.SNOW) && top >= pos.y - 0.01 && top <= pos.y + 0.13) && top > best) best = top;
            }
        }
        return (best == Double.NEGATIVE_INFINITY ? pos.y : best) + 0.01;
    }

    private void spawn(Vec3d pos) {
        circles.add(new Circle(pos, System.currentTimeMillis(), radius.getValue(), width.getValue(), strength.getValue(),
                expandTime.getValue(), fadeTime.getValue(), themeColor.getValue() ? ColorUtil.getClientColor1(1) : color.getValue()));
        if (circles.size() > 48) circles.remove(0);
    }

    public void renderShockwaves(Matrix4f position, Matrix4f projection, Camera camera) {
        if (!isEnabled() || mc.world == null || camera == null || circles.isEmpty()) return;
        long now = System.currentTimeMillis();
        circles.removeIf(c -> now - c.born > c.expand + c.fade);
        if (circles.isEmpty()) return;
        Matrix4f inverse = new Matrix4f(projection).mul(position).invert();
        Vec3d eye = camera.getCameraPos();
        int count = 0;
        for (Circle c : circles) {
            if (++count > 12) break;
            float age = now - c.born, r, intensity;
            if (age < c.expand) {
                float t = age / c.expand;
                r = 1 - (1 - t) * (1 - t) * (1 - t);
                intensity = r;
            } else {
                float t = Math.min(1, (age - c.expand) / c.fade);
                r = 1 + 0.18f * t;
                intensity = (1 - t) * (1 - t);
            }
            if (r <= 0.001f || intensity <= 0.001f) continue;
            float life = Math.min(1, age / (c.expand + c.fade));
            renderer.render(mc.getFramebuffer(), inverse,
                    (float)(c.pos.x-eye.x), (float)(c.pos.y-eye.y), (float)(c.pos.z-eye.z),
                    c.radius*r, c.width*(1-0.5f*life), c.color, intensity, c.strength*intensity);
        }
    }

    private record Circle(Vec3d pos, long born, float radius, float width, float strength,
                          float expand, float fade, int color) {}
    private static final class PlayerState {
        boolean grounded;
        double lastY;
        Vec3d ground;
        PlayerState(boolean grounded, Vec3d pos) { this.grounded=grounded; lastY=pos.y; ground=pos; }
    }
}
