package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

@ModuleInfo(name = "Clawd", desc = "3D питомец Claude Code на плече, пульсирует", category = Category.RENDER)
public final class Clawd extends Module {

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/world/clawd"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(true)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer LAYER = RenderLayer.of("clawd",
            RenderSetup.builder(PIPELINE).expectedBufferSize(1 << 14).build());

    private static final float PIXEL = 1.0F / 16.0F * 0.62F;

    public final ModeSetting shoulder = new ModeSetting(this, "Плечо", "Правое", "Левое");
    public final SliderSetting size = new SliderSetting(this, "Размер", 1.0F, 0.5F, 2.0F, 0.05F);
    public final SliderSetting pulse = new SliderSetting(this, "Сила пульса", 0.14F, 0.0F, 0.35F, 0.01F);
    public final SliderSetting pulseSpeed = new SliderSetting(this, "Скорость пульса", 1.0F, 0.2F, 3.0F, 0.05F);
    public final SliderSetting offset = new SliderSetting(this, "Отступ от головы", 0.52F, 0.3F, 1.0F, 0.01F);
    public final BooleanSetting firstPerson = new BooleanSetting(this, "В первом лице", false);
    public final ColorSetting color = new ColorSetting(this, "Цвет", 0xFFDA7756);

    private final BufferAllocator allocator = new BufferAllocator(1 << 15);
    private final long startedAt = System.currentTimeMillis();

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player == null || mc.world == null) return;
        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue()) return;
        if (mc.player.isInvisible()) return;

        float tickDelta = event.getTickDelta();
        float time = (System.currentTimeMillis() - startedAt) / 1000.0F;
        Vec3d pos = mc.player.getLerpedPos(tickDelta);
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, mc.player.lastBodyYaw, mc.player.bodyYaw);

        float side = shoulder.is("Левое") ? 1.0F : -1.0F;
        float shoulderY = mc.player.getHeight() * 0.78F;

        float beat = (float) Math.sin(time * Math.PI * 2.0 * 1.1 * pulseSpeed.getValue());
        float grow = 1.0F + beat * pulse.getValue();
        float squash = 1.0F - beat * pulse.getValue() * 0.35F;
        float bob = (float) Math.abs(Math.sin(time * 3.2)) * 0.025F;

        float speed = (float) mc.player.getVelocity().horizontalLength();
        float walk = MathHelper.clamp(speed * 9.0F, 0.0F, 1.0F);
        float legSwing = (float) Math.sin(time * 14.0) * (0.4F + walk * 1.6F);

        boolean blink = (time % 3.4F) < 0.13F;

        MatrixStack matrices = event.getMatrixStack();
        matrices.push();
        matrices.translate(pos.x - cam.x, pos.y - cam.y + shoulderY + bob, pos.z - cam.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        matrices.translate(side * offset.getValue(), 0.0F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(time * 1.7) * 4.0F));
        float s = PIXEL * size.getValue();
        matrices.scale(s * grow, s * grow * squash, s * grow);

        Matrix4f m = matrices.peek().getPositionMatrix();
        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(allocator);
        VertexConsumer buf = immediate.getBuffer(LAYER);
        int base = color.getValue() | 0xFF000000;

        box(buf, m, -5, 2, -2.5F, 5, 8, 2.5F, base);
        box(buf, m, -6.2F, 4, -1.5F, -5, 6, 1.5F, base);
        box(buf, m, 5, 4, -1.5F, 6.2F, 6, 1.5F, base);

        float[] legs = {-4, -2, 1, 3};
        for (int i = 0; i < legs.length; i++) {
            float lift = Math.max(0.0F, (i % 2 == 0 ? legSwing : -legSwing)) * 0.5F;
            box(buf, m, legs[i], 0 + lift, -0.5F, legs[i] + 1, 2 + lift, 0.5F, base);
        }

        int eye = 0xFF141210;
        float eyeTop = blink ? 6.2F : 7.4F;
        float eyeBottom = blink ? 5.8F : 5.2F;
        box(buf, m, -3.2F, eyeBottom, 2.5F, -2.2F, eyeTop, 2.62F, eye);
        box(buf, m, 2.2F, eyeBottom, 2.5F, 3.2F, eyeTop, 2.62F, eye);

        immediate.draw();
        matrices.pop();
    }

    private static void box(VertexConsumer b, Matrix4f m,
                            float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
        int top = shade(argb, 1.08F);
        int front = shade(argb, 0.95F);
        int sideC = shade(argb, 0.80F);
        int bottom = shade(argb, 0.62F);
        quad(b, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, top);
        quad(b, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bottom);
        quad(b, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, front);
        quad(b, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, sideC);
        quad(b, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, sideC);
        quad(b, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, sideC);
    }

    private static void quad(VertexConsumer b, Matrix4f m,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int color) {
        b.vertex(m, ax, ay, az).color(color);
        b.vertex(m, bx, by, bz).color(color);
        b.vertex(m, cx, cy, cz).color(color);
        b.vertex(m, dx, dy, dz).color(color);
    }

    private static int shade(int argb, float k) {
        int r = MathHelper.clamp((int) (((argb >> 16) & 0xFF) * k), 0, 255);
        int g = MathHelper.clamp((int) (((argb >> 8) & 0xFF) * k), 0, 255);
        int bl = MathHelper.clamp((int) ((argb & 0xFF) * k), 0, 255);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | bl;
    }

    @Override
    protected void onDisable() {
        allocator.clear();
    }
}
