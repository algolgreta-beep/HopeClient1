package dev.wtfpolar.utils.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.wtfpolar.module.impl.render.NewYearHat;

import java.util.HashMap;
import java.util.Map;

public class NewYearHatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private static final Identifier TEX = Identifier.of("client", "textures/cosmetic/newyear_hat.png");
    private static final Identifier TEX_TEXT = Identifier.of("client", "textures/cosmetic/newyear_hat_text.png");

    private static final float[] RED = {0.0F, 0.0F, 0.5F, 0.5F};
    private static final float[] FUR = {0.5F, 0.0F, 1.0F, 0.5F};

    private final Map<Integer, float[]> anim = new HashMap<>();

    public NewYearHatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || queue == null || state == null || state.spectator) return;
        NewYearHat hat = NewYearHat.get();
        if (hat == null || !hat.isEnabled()) return;

        Entity entity = mc.world.getEntityById(state.id);
        if (!(entity instanceof AbstractClientPlayerEntity player)) return;
        if (player.isInvisible()) return;
        boolean local = mc.player != null && player == mc.player;
        if (local && mc.options.getPerspective().isFirstPerson()) return;
        if (!local && hat.onlySelf.getValue()) return;

        float scale = Math.max(0.6F, hat.scale.getValue());
        float speed = Math.max(0.2F, hat.speed.getValue());

        long now = System.nanoTime();
        float[] a = this.anim.computeIfAbsent(state.id, k -> new float[]{0.0F, 0.0F, 0.0F});
        float dt = a[2] == 0.0F ? 0.016F : Math.min(0.25F, (now - (long) a[2]) / 1_000_000_000.0F);
        if (dt <= 0.0F || dt > 1.0F) dt = 0.016F;
        a[2] = now;

        double vx = player.getVelocity().x;
        double vz = player.getVelocity().z;
        float vSpeed = MathHelper.sqrt((float) (vx * vx + vz * vz));
        float targetAmp = MathHelper.clamp(vSpeed / 0.20F, 0.0F, 1.0F);
        a[1] += (targetAmp - a[1]) * (1.0F - (float) Math.exp(-10.0F * dt));
        if (a[1] < 0.002F) a[1] = 0.0F;

        a[0] += (vSpeed * 20.0F) * 3.6F * dt * speed;
        if (a[0] > (float) (Math.PI * 200.0)) a[0] %= (float) (Math.PI * 2.0);

        final float phase = a[0];
        final float amp = a[1];

        matrices.push();
        this.getContextModel().head.applyTransform(matrices);

        queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(TEX), (entry, vc) -> {
            MatrixStack stack = new MatrixStack();
            stack.multiplyPositionMatrix(entry.getPositionMatrix());
            drawHat(stack, vc, light, speed, scale, phase, amp);
        });

        queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(TEX_TEXT), (entry, vc) -> {
            MatrixStack stack = new MatrixStack();
            stack.multiplyPositionMatrix(entry.getPositionMatrix());
            drawSign(stack, vc, light, speed, scale, phase, amp);
        });

        matrices.pop();
    }

    private static float nowSeconds() {
        return (float) ((System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000.0);
    }

    private static float[] sway(float t, float phase, float amp) {
        float idleZ = (float) Math.sin(t * 1.05F) * 2.6F;
        float idleX = (float) Math.sin(t * 0.73F + 1.1F) * 1.9F;
        float walkZ = (float) Math.sin(phase * 0.9F) * 2.3F * amp;
        float walkX = (float) Math.sin(phase * 1.8F + 0.5F) * 1.2F * amp;
        float bounce = Math.abs((float) Math.sin(phase)) * 0.45F * amp;
        return new float[]{idleZ + walkZ, idleX + walkX, bounce};
    }

    private void drawHat(MatrixStack ms, VertexConsumer vc, int light, float speed, float scale, float phase, float amp) {
        float t = nowSeconds() * speed;
        float[] s = sway(t, phase, amp);
        float swayZ = s[0], swayX = s[1], bounce = s[2];

        ms.push();
        ms.scale(scale / 16.0F, scale / 16.0F, scale / 16.0F);
        ms.translate(0.0F, -8.0F - bounce * 0.5F, 0.0F);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(swayZ * 0.5F));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swayX * 0.5F));

        box(ms, vc, light, -4.75F, -1.0F, -4.75F, 4.75F, 0.4F, 4.75F, FUR);

        box(ms, vc, light, -4.6F, -2.6F, -4.6F, 4.6F, -1.0F, 4.6F, RED);

        ms.push();
        ms.translate(0.0F, -1.0F, 0.0F);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swayX * 0.9F));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(swayZ * 0.9F));
        box(ms, vc, light, -4.0F, -2.1F, -4.0F, 4.0F, 0.0F, 4.0F, RED);

        ms.push();
        ms.translate(0.0F, -2.1F, 0.0F);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swayX * 0.8F + 2.0F));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(swayZ * 0.8F - 1.5F));
        box(ms, vc, light, -3.1F, -2.2F, -3.1F, 3.1F, 0.0F, 3.1F, RED);

        ms.push();
        ms.translate(0.0F, -2.2F, 0.0F);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swayX * 0.7F + 4.0F));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(swayZ * 0.7F - 3.0F));
        box(ms, vc, light, -2.1F, -2.3F, -2.1F, 2.1F, 0.0F, 2.1F, RED);

        ms.push();
        ms.translate(0.0F, -2.3F, 0.0F);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swayX * 0.6F + 7.0F));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(swayZ * 0.6F - 5.0F));
        box(ms, vc, light, -1.15F, -1.5F, -1.15F, 1.15F, 0.0F, 1.15F, RED);

        float freq = 3.2F + amp * 7.0F;
        float bob = (float) Math.sin(t * freq) * (0.18F + 0.22F * amp);
        float puff = 0.96F + (float) Math.sin(t * freq + 0.7F) * (0.06F + 0.06F * amp);
        ms.push();
        ms.translate(0.0F, -1.5F + bob, 0.0F);
        ms.scale(puff, puff, puff);
        box(ms, vc, light, -0.95F, -1.7F, -0.95F, 0.95F, 0.0F, 0.95F, FUR);
        ms.pop();

        ms.pop();
        ms.pop();
        ms.pop();
        ms.pop();
        ms.pop();
    }

    private void drawSign(MatrixStack ms, VertexConsumer vc, int light, float speed, float scale, float phase, float amp) {
        float t = nowSeconds() * speed;
        float[] s = sway(t, phase, amp);

        ms.push();
        ms.scale(scale / 16.0F, scale / 16.0F, scale / 16.0F);
        ms.translate(0.0F, -8.0F - s[2] * 0.5F, 0.0F);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s[0] * 0.5F));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(s[1] * 0.5F));

        float halfW = 3.675F;
        float yTop = -1.1F;
        float yBot = -2.5F;
        float z = -4.64F;
        Matrix4f p = ms.peek().getPositionMatrix();
        Matrix3f n = ms.peek().getNormalMatrix();
        quad(vc, p, n, light,
                -halfW, yTop, z, halfW, yTop, z, halfW, yBot, z, -halfW, yBot, z,
                0.0F, 0.0F, -1.0F, 1.0F, 0.0F, 0.0F, 1.0F);
        ms.pop();
    }

    private static void box(MatrixStack ms, VertexConsumer vc, int light,
                            float x0, float y0, float z0, float x1, float y1, float z1, float[] uv) {
        Matrix4f p = ms.peek().getPositionMatrix();
        Matrix3f n = ms.peek().getNormalMatrix();
        float u0 = uv[0], v0 = uv[1], u1 = uv[2], v1 = uv[3];
        quad(vc, p, n, light, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0.0F, -1.0F, 0.0F, u0, v0, u1, v1);
        quad(vc, p, n, light, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0.0F, 1.0F, 0.0F, u0, v0, u1, v1);
        quad(vc, p, n, light, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, 0.0F, 0.0F, 1.0F, u0, v0, u1, v1);
        quad(vc, p, n, light, x1, y0, z0, x1, y1, z0, x0, y1, z0, x0, y0, z0, 0.0F, 0.0F, -1.0F, u0, v0, u1, v1);
        quad(vc, p, n, light, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, -1.0F, 0.0F, 0.0F, u0, v0, u1, v1);
        quad(vc, p, n, light, x1, y0, z1, x1, y1, z1, x1, y1, z0, x1, y0, z0, 1.0F, 0.0F, 0.0F, u0, v0, u1, v1);
    }

    private static void quad(VertexConsumer vc, Matrix4f p, Matrix3f n, int light,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz,
                             float u0, float v0, float u1, float v1) {
        Vector3f nn = n.transform(new Vector3f(nx, ny, nz));
        float tx = nn.x(), ty = nn.y(), tz = nn.z();
        vc.vertex(p, ax, ay, az).color(1.0F, 1.0F, 1.0F, 1.0F).texture(u0, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(tx, ty, tz);
        vc.vertex(p, bx, by, bz).color(1.0F, 1.0F, 1.0F, 1.0F).texture(u1, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(tx, ty, tz);
        vc.vertex(p, cx, cy, cz).color(1.0F, 1.0F, 1.0F, 1.0F).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(tx, ty, tz);
        vc.vertex(p, dx, dy, dz).color(1.0F, 1.0F, 1.0F, 1.0F).texture(u0, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(tx, ty, tz);
    }
}
