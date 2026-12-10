package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.events.orbit.EventPriority;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(
        name = "Target Esp",
        desc = "Отображение цели ауры",
        category = Category.RENDER
)
public class TargetEsp extends Module {
    private static final Identifier TEX_UNION = Identifier.of("client", "textures/visuals/union.png");
    private static final Identifier TEX_P1 = Identifier.of("client", "textures/visuals/particles_1.png");
    private static final Identifier TEX_P2 = Identifier.of("client", "textures/visuals/particles_2.png");
    private static final Identifier SPIRITS_GLOW = Identifier.of("client", "textures/visuals/spirits_glow.png");
    private static final Identifier TEX_P3 = Identifier.of("client", "textures/visuals/particles_3.png");

    public static TargetEsp get() {
        return Instance.get(TargetEsp.class);
    }

    public ModeSetting type = new ModeSetting(this,"Режим","Молнии","Созвездие","Картинка","Духи","Кольцо","Кубики","Куб");

    public SliderSetting cubeSize = new SliderSetting(this,"Размер куба",1.15F,0.6F,2.5F,0.05F).setVisible(() -> type.is("Куб"));
    public SliderSetting cubeRotateSpeed = new SliderSetting(this,"Скорость вращения куба",1.2F,0.2F,4.0F,0.05F).setVisible(() -> type.is("Куб"));
    public SliderSetting cubeThickness = new SliderSetting(this,"Толщина куба",2.2F,0.6F,5.0F,0.1F).setVisible(() -> type.is("Куб"));
    public BooleanSetting cubeColorOnHit = new BooleanSetting(this,"Цвет куба при ударе",true).setVisible(() -> type.is("Куб"));
    public BooleanSetting cubeGlow = new BooleanSetting(this,"Свечение куба",true).setVisible(() -> type.is("Куб"));

    public SliderSetting constStars = new SliderSetting(this,"Количество звёзд",14,6,24,1).setVisible(() -> type.is("Созвездие"));
    public SliderSetting constRadius = new SliderSetting(this,"Радиус созвездия",1.0F,0.6F,1.8F,0.05F).setVisible(() -> type.is("Созвездие"));
    public SliderSetting constSpeed = new SliderSetting(this,"Скорость созвездия",1.0F,0.2F,3.0F,0.05F).setVisible(() -> type.is("Созвездие"));
    public BooleanSetting constLinkLines = new BooleanSetting(this,"Нити между звёздами",true).setVisible(() -> type.is("Созвездие"));
    public BooleanSetting constCometsOn = new BooleanSetting(this,"Кометы",true).setVisible(() -> type.is("Созвездие"));


    private final BufferAllocator boxAllocator = new BufferAllocator(1 << 18);
    private float animationNurik = 0.0F;
    private long currentTimeSpirits = 0;
    public LivingEntity target = null;
    public Animation alpha = new Animation();
    public Animation alpha_2 = new Animation();

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        boxAllocator.clear();
        target = null;
        resetCubeState();
        resetConstellation();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        target = null;
        resetCubeState();
        resetConstellation();
    }

    private void renderCorner(MatrixStack matrices,
                              VertexConsumer consumer,
                              float x,
                              float y,
                              float rotation,
                              float scale,
                              int c1,
                              int c2,
                              int c3,
                              int c4,
                              float alpha) {

        matrices.push();

        matrices.translate(x, y, 0);

        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotation));

        matrices.scale(scale * 0.6F , scale * 0.6F , 1F);

        Matrix4f mat = matrices.peek().getPositionMatrix();

        drawGradientQuad(
                consumer,
                mat,
                c1,
                c2,
                c3,
                c4,
                (int)(255 * alpha)
        );

        matrices.pop();
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onRender(EventRender3D e) {

        alpha.update();

        LivingEntity currentTarget = AttackAura.target;

        if (currentTarget != null) {
            target = currentTarget;
        }

        if (mc.world == null || mc.player == null) return;

        alpha.run(currentTarget != null ? 1 : 0, 0.2F, Easings.SINE_OUT);
        float alphaPC = alpha.get();

        VertexConsumerProvider.Immediate immediate = VertexConsumerProvider.immediate(boxAllocator);
        if (alphaPC > 0.001f && target != null && type.is("Картинка")) {

            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 20D));

            alpha_2.update();
            alpha_2.run(hurtPC,0.12F,Easings.SINE_OUT);

            int redColor = ColorUtil.getColor(185, 80, 80, (int) (255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(0), alphaPC), redColor, alpha_2.get());
            int color2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(90), alphaPC), redColor, alpha_2.get());
            int color3 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(180), alphaPC), redColor, alpha_2.get());
            int color4 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(360), alphaPC), redColor,alpha_2.get());

            MatrixStack matrices = e.getMatrixStack();

            VertexConsumer consumer = immediate
                    .getBuffer(RotationProcess.ROMB_ESP.apply(TEX_UNION));

            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            double x = lerpedPos.x;
            double y = lerpedPos.y;
            double z = lerpedPos.z;

            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            matrices.push();
            matrices.translate(x - cameraPos.x, y - cameraPos.y + target.getHeight() / 1.75F, z - cameraPos.z);

            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));

            long currentTimeMillis = System.currentTimeMillis();
            float rotate = (float) MathUtil.clamps(0, 360 * 2,
                    ((Math.sin(currentTimeMillis / (1000D)) + 1F) / 2F) * 360 * 2);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotate));

            Matrix4f bloomMatrix = matrices.peek().getPositionMatrix();
            float size = (0.7F );
            float offset = 0.3F * size;

            float hitAnim = alpha_2.get();

            long time = System.currentTimeMillis();
            float rotation = 0;

            float sizeA = 0.1F;

            float xan = 0.2F - 0.2F * alphaPC;

            renderCorner(matrices, consumer, offset + sizeA * hitAnim + xan, offset + sizeA * hitAnim + xan, 135, size, color, color2, color3, color4, alphaPC);
            renderCorner(matrices, consumer, -offset - sizeA * hitAnim - xan, offset + sizeA * hitAnim + xan, -135   , size, color, color2, color3, color4, alphaPC);
            renderCorner(matrices, consumer, -offset - sizeA * hitAnim - xan, -offset - sizeA * hitAnim - xan, -45 , size, color, color2, color3, color4, alphaPC);
            renderCorner(matrices, consumer, offset + sizeA * hitAnim + xan, -offset - sizeA * hitAnim - xan, 45 , size, color, color2, color3, color4, alphaPC);

            matrices.pop();
        }

        if (alphaPC > 0.001f && target != null && type.is("Кольцо")) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));

            double duration = 1200;
            double elapsed  = System.currentTimeMillis() % duration;
            boolean side    = elapsed > duration / 2.0;
            double raw      = elapsed / (duration / 2.0);
            raw = side ? (raw - 1.0) : 1.0 - raw;
            double progress = raw < 0.5
                    ? 2.0 * raw * raw
                    : 1.0 - Math.pow(-2.0 * raw + 2.0, 2.0) / 2.0;

            float height2 = target.getHeight() ;
            double eased  = (height2 / 1.7) * (progress > 0.5 ? 1.0 - progress : progress) * (side ? -1 : 1) /0.7;

            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            matrices.push();
            matrices.translate(lerpedPos.x - cameraPos.x, lerpedPos.y - cameraPos.y, lerpedPos.z - cameraPos.z);
            Matrix4f matrix = matrices.peek().getPositionMatrix();

            float radius = (target.getWidth() - 0.1F) + 0.35F - 0.35F * alphaPC;
            float yBase  = (float)(height2 * progress);
            float yTop   = (float)(height2 * progress + eased);

            VertexConsumer fillBuf = immediate.getBuffer(RotationProcess.RING_FILL_LAYER);
            for (int seg = 0; seg < 360; seg += 3) {
                float a0 = (float) Math.toRadians(seg);
                float a1 = (float) Math.toRadians(seg + 3);
                int c0 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(seg ), alphaPC), redColor, hurtPC);
                int c1 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade((seg  )), alphaPC), redColor, hurtPC);
                float x0 = (float)(Math.cos(a0) * radius), z0 = (float)(Math.sin(a0) * radius);
                float x1 = (float)(Math.cos(a1) * radius), z1 = (float)(Math.sin(a1) * radius);
                fillBuf.vertex(matrix, x0, yBase, z0).color(ColorUtil.replAlpha(c0, (int)(120 * alphaPC)));
                fillBuf.vertex(matrix, x1, yBase, z1).color(ColorUtil.replAlpha(c1, (int)(120 * alphaPC)));
                fillBuf.vertex(matrix, x1, yTop,  z1).color(ColorUtil.replAlpha(c1, 0));
                fillBuf.vertex(matrix, x0, yTop,  z0).color(ColorUtil.replAlpha(c0, 0));
            }

            VertexConsumer lineBuf = immediate.getBuffer(RotationProcess.RING_LINE_LAYER);
            for (int seg = 0; seg < 360; seg += 3) {
                float a0 = (float) Math.toRadians(seg);
                float a1 = (float) Math.toRadians(seg + 3);
                int c =ColorUtil.multAlpha(ColorUtil.overCol(ColorUtil.multBright(ColorUtil.fade(1),0.7F),redColor,hurtPC), alphaPC);
                lineBuf.vertex(matrix, (float)(Math.cos(a0) * radius), yBase, (float)(Math.sin(a0) * radius)).color(ColorUtil.replAlpha(c, (int)(150 * alphaPC)));
                lineBuf.vertex(matrix, (float)(Math.cos(a1) * radius), yBase, (float)(Math.sin(a1) * radius)).color(ColorUtil.replAlpha(c, (int)(150 * alphaPC)));
            }

            matrices.pop();
        }
        if (alphaPC > 0.001f && target != null && type.is("Духи")) {
            alphaPC = (float) alpha.getValue();
            alpha_2.update();
            float hurtPC = (float) Math.sin((double) target.hurtTime * (Math.PI / 20D));
            alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            int redColor = ColorUtil.getColor(200, 70, 70, (int) (255.0F * alphaPC));
            int espColor = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(1), alphaPC), redColor, alpha_2.get());

            MatrixStack matrices = e.getMatrixStack();
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            float pt = e.getTickDelta();
            double bx = MathHelper.lerp(pt, target.lastRenderX, target.getX());
            double by = MathHelper.lerp(pt, target.lastRenderY, target.getY());
            double bz = MathHelper.lerp(pt, target.lastRenderZ, target.getZ());
            double t = System.currentTimeMillis() / 384.61539872299335;
            double tv = System.currentTimeMillis() / 666.6666666666666;
            VertexConsumer buffer = immediate.getBuffer(RotationProcess.ROMB_ESP.apply(SPIRITS_GLOW));
            int er = (espColor >> 16) & 0xFF, eg = (espColor >> 8) & 0xFF, eb = espColor & 0xFF;
            float radius = 0.65F;

            for (int k = 0; k < 4; k++) {
                for (int j = 0; j < 24; j++) {
                    float kf = j / 24.0F;
                    double tj = t - j * 0.05;
                    double tvj = tv - j * 0.05;
                    double cyc = (Math.sin(tvj) + 1.0) * 0.5;
                    double baseAngle = Math.toRadians(k * 90.0 + tj * 50.0 % 360.0);
                    double offX = Math.cos(baseAngle) * radius;
                    double offZ = Math.sin(baseAngle) * radius;
                    double offY = k % 2 == 0 ? 0.1F + 1.6999999F * cyc : 1.8F - 1.6999999F * cyc;
                    float sizeFactor = 1.0F - kf * 0.6F;
                    float half = 0.6F * sizeFactor * 0.5F;
                    int a = MathHelper.clamp((int) (200.0F * alphaPC * sizeFactor), 0, 255);
                    if (a <= 0) continue;
                    float dim = 1.0F - kf * 0.7F;
                    int r = (int) (er * dim), g = (int) (eg * dim), b = (int) (eb * dim);

                    matrices.push();
                    matrices.translate(bx + offX - cameraPos.x, by + offY - cameraPos.y, bz + offZ - cameraPos.z);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
                    Matrix4f m = matrices.peek().getPositionMatrix();
                    buffer.vertex(m, -half, -half, 0).texture(0F, 1F).color(r, g, b, a);
                    buffer.vertex(m, -half, half, 0).texture(0F, 0F).color(r, g, b, a);
                    buffer.vertex(m, half, half, 0).texture(1F, 0F).color(r, g, b, a);
                    buffer.vertex(m, half, -half, 0).texture(1F, 1F).color(r, g, b, a);
                    matrices.pop();
                }
                radius *= -1.0F;
            }
        }

        if (alphaPC > 0.001f && target != null && type.is("Кубики")) {
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin(hurtTicks * (Math.PI / 10.0));

            alpha_2.update();
            alpha_2.run(hurtPC,0.1F,Easings.SINE_OUT);

            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0f * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(1), alphaPC), redColor, alpha_2.get());

            MatrixStack matrices = e.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d targetPos = target.getLerpedPos(e.getTickDelta());

            long speed_f = 40 ;

            long currentTime = System.currentTimeMillis();
            if (currentTimeSpirits == 0) {
                currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - currentTimeSpirits;
            if (timeDiff > 0) {
                animationNurik += (float) (5L * timeDiff) / speed_f;
            }
            currentTimeSpirits = currentTime;

            float time =animationNurik - 12 * alpha_2.get();
            int cound = 12;
            float width = target.getWidth() * 1.5f ;
            float sizeFI = (1f - 0.3F * alpha_2.get()) * alphaPC;

            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f ;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(camera.getRotation());
                float gs = 0.6f * sizeFI;
                matrices.scale(gs, gs, gs);
                drawGradientQuad(immediate.getBuffer(RotationProcess.ROMB_ESP.apply(TEX_P1)),
                        matrices.peek().getPositionMatrix(),
                        ColorUtil.multAlpha(color, 0.3f), ColorUtil.multAlpha(color, 0.3f),
                        ColorUtil.multAlpha(color, 0.3f), ColorUtil.multAlpha(color, 0.3f),
                        (int)(alphaPC * 0.35f * 255));
                matrices.pop();
            }

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f ;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                Vec3d cubePos = new Vec3d(x, y, z);
                Vector3f directionToTarget = new Vector3f(
                        (float)(targetPos.x - cubePos.x),
                        (float)(targetPos.y - cubePos.y),
                        (float)(targetPos.z - cubePos.z)
                ).normalize();

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), directionToTarget));
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float size = 0.06f * sizeFI;
                drawCubeFillTESP(immediate.getBuffer(RotationProcess.RING_FILL_LAYER), matrix, size,
                        ColorUtil.replAlpha(color, (int)(alphaPC * 0.2f * 255)));
                matrices.pop();
            }

            for (int i = 0; i < 360; i += cound) {
                float val = 1.2f - 0.5f ;
                float sin = (float)(Math.sin((float) Math.toRadians(i + time)) * width * val);
                float cos = (float)(Math.cos((float) Math.toRadians(i + time)) * width * val);

                double x = targetPos.x + sin;
                double z = targetPos.z + cos;
                double y = targetPos.y + target.getHeight() * Math.abs(MathUtil.sin(i));

                Vec3d cubePos = new Vec3d(x, y, z);
                Vector3f directionToTarget = new Vector3f(
                        (float)(targetPos.x - cubePos.x),
                        (float)(targetPos.y - cubePos.y),
                        (float)(targetPos.z - cubePos.z)
                ).normalize();

                matrices.push();
                matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
                matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), directionToTarget));
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float size = 0.06f * sizeFI;
                drawCubeOutlineTESP(immediate.getBuffer(RotationProcess.RING_LINE_LAYER), matrix, size,
                        ColorUtil.replAlpha(color, (int)(alphaPC * 255)));
                matrices.pop();
            }
        }

        if (type.is("Куб")) {

            renderTargetCubeFragments(e, immediate);

            if (alphaPC > 0.001f && target != null) {
                renderTargetCube(e, target, alphaPC, immediate);
            }
        }

        if (type.is("Созвездие") && alphaPC > 0.001f && target != null) {
            renderConstellation(e, target, alphaPC, immediate);
        }

        if (type.is("Молнии") && alphaPC > 0.001f && target != null) {
            renderLightning(e, target, alphaPC, immediate);
        }

        immediate.draw();
    }

    private static final Identifier BOLT_GLOW = Identifier.of("apple", "textures/particles/glow.png");
    private float boltTime;
    private long boltLast = System.currentTimeMillis();
    private float[] boltPts = new float[192];
    private float[] boltNrm = new float[192];
    private float[] boltScale = new float[64];
    private int boltCount;
    private final java.util.ArrayList<float[]> boltBranches = new java.util.ArrayList<>();
    private float[] boltSpriteBuf = new float[5 * 64];
    private int boltSpriteCount;
    private float boltThin;
    private float boltGlow;
    private int boltColor;
    private int boltGlowColor;
    private Quaternionf boltCamRot;
    private final Vector3f boltTmp = new Vector3f();
    private VertexConsumer boltQuads;
    private VertexConsumer boltSprites;
    private Matrix4f boltMat;

    private static float boltHash(int a, int b, int c) {
        int h = a * 668265261 + b * 374761393 + c * -1640531535;
        h ^= h >>> 15;
        h *= -2048144789;
        h ^= h >>> 13;
        return (h >>> 8) / 8388608.0F - 1.0F;
    }

    private static float boltNoise(int a, int b, int step, float frac) {
        return MathHelper.lerp(frac * frac * (3.0F - 2.0F * frac), boltHash(a, b, step), boltHash(a, b, step + 1));
    }

    private static int boltLerp(int c1, int c2, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int a = (int) MathHelper.lerp(t, (c1 >>> 24) & 255, (c2 >>> 24) & 255);
        int r = (int) MathHelper.lerp(t, (c1 >> 16) & 255, (c2 >> 16) & 255);
        int g = (int) MathHelper.lerp(t, (c1 >> 8) & 255, (c2 >> 8) & 255);
        int b = (int) MathHelper.lerp(t, c1 & 255, c2 & 255);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int boltMulAlpha(int c, float k) {
        int a = MathHelper.clamp((int) (((c >>> 24) & 255) * k), 0, 255);
        return a << 24 | (c & 0xFFFFFF);
    }

    private void boltAdd(float x, float y, float z) {
        if (boltCount * 3 + 3 > boltPts.length) {
            boltPts = java.util.Arrays.copyOf(boltPts, boltPts.length * 2);
            boltNrm = java.util.Arrays.copyOf(boltNrm, boltNrm.length * 2);
            boltScale = java.util.Arrays.copyOf(boltScale, boltScale.length * 2);
        }
        boltPts[boltCount * 3] = x;
        boltPts[boltCount * 3 + 1] = y;
        boltPts[boltCount * 3 + 2] = z;
        boltCount++;
    }

    private void boltSplit(float x0, float y0, float z0, float x1, float y1, float z1,
                           int depth, int seed, int branchLevel, int step, float frac) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
        if (depth <= 0 || len < 1.0E-4F) {
            boltAdd(x1, y1, z1);
            return;
        }
        float ux = dx / len, uy = dy / len, uz = dz / len;
        float rx = Math.abs(uy) < 0.9F ? 0.0F : 1.0F;
        float ry = Math.abs(uy) < 0.9F ? 1.0F : 0.0F;
        float ax = -uz * ry, ay = uz * rx, az = ux * ry - uy * rx;
        float al = MathHelper.sqrt(ax * ax + ay * ay + az * az);
        if (al < 1.0E-5F) al = 1.0F;
        ax /= al; ay /= al; az /= al;
        float bx = uy * az - uz * ay, by = uz * ax - ux * az, bz = ux * ay - uy * ax;
        float n0 = boltNoise(seed, 0, step, frac);
        float n1 = boltNoise(seed, 1, step, frac);
        float amp = len * 0.3F;
        float mx = (x0 + x1) * 0.5F + (ax * n0 + bx * n1) * amp;
        float my = (y0 + y1) * 0.5F + (ay * n0 + by * n1) * amp;
        float mz = (z0 + z1) * 0.5F + (az * n0 + bz * n1) * amp;
        boltSplit(x0, y0, z0, mx, my, mz, depth - 1, seed * 2 + 7, branchLevel, step, frac);
        boltSplit(mx, my, mz, x1, y1, z1, depth - 1, seed * 2 + 9, branchLevel, step, frac);
        if (branchLevel < 1 && depth >= 2 && boltNoise(seed, 2, step, frac) > 0.55F) {
            float b0 = boltNoise(seed, 3, step, frac);
            float b1 = boltNoise(seed, 4, step, frac);
            float vx = ux * 0.4F + ax * b0 + bx * b1;
            float vy = uy * 0.4F + ay * b0 + by * b1;
            float vz = uz * 0.4F + az * b0 + bz * b1;
            float vl = MathHelper.sqrt(vx * vx + vy * vy + vz * vz);
            if (vl < 1.0E-5F) vl = 1.0F;
            float bl = len * 0.75F;
            boltBranches.add(new float[]{mx, my, mz, mx + vx / vl * bl, my + vy / vl * bl, mz + vz / vl * bl,
                    Math.min(depth - 1, 3), seed * 3 + 13, branchLevel + 1, 0.55F});
        }
    }

    private void boltSprite(float cx, float cy, float cz, float size, int color) {
        if ((boltSpriteCount + 1) * 5 > boltSpriteBuf.length) {
            boltSpriteBuf = java.util.Arrays.copyOf(boltSpriteBuf, boltSpriteBuf.length * 2);
        }
        int o = boltSpriteCount * 5;
        boltSpriteBuf[o] = cx;
        boltSpriteBuf[o + 1] = cy;
        boltSpriteBuf[o + 2] = cz;
        boltSpriteBuf[o + 3] = size;
        boltSpriteBuf[o + 4] = Float.intBitsToFloat(color);
        boltSpriteCount++;
    }

    private void boltFlushSprites() {
        float[][] corners = {{-1f, -1f, 0f, 0f}, {-1f, 1f, 0f, 1f}, {1f, 1f, 1f, 1f}, {1f, -1f, 1f, 0f}};
        for (int n = 0; n < boltSpriteCount; n++) {
            int o = n * 5;
            float cx = boltSpriteBuf[o], cy = boltSpriteBuf[o + 1], cz = boltSpriteBuf[o + 2], size = boltSpriteBuf[o + 3];
            int color = Float.floatToRawIntBits(boltSpriteBuf[o + 4]);
            for (float[] c : corners) {
                boltCamRot.transform(boltTmp.set(c[0] * size, c[1] * size, 0f));
                boltSprites.vertex(boltMat, cx + boltTmp.x, cy + boltTmp.y, cz + boltTmp.z).texture(c[2], c[3]).color(color);
            }
        }
    }

    private void boltStrip(float widthMul, boolean taper) {
        if (boltCount < 2) return;
        for (int i = 0; i < boltCount; i++) {
            float px = boltPts[i * 3], py = boltPts[i * 3 + 1], pz = boltPts[i * 3 + 2];
            float ax = 0, ay = 0, az = 0, bx = 0, by = 0, bz = 0;
            boolean hasA = i > 0, hasB = i < boltCount - 1;
            if (hasA) {
                float dx = px - boltPts[i * 3 - 3], dy = py - boltPts[i * 3 - 2], dz = pz - boltPts[i * 3 - 1];
                ax = dy * pz - dz * py; ay = dz * px - dx * pz; az = dx * py - dy * px;
                float l = MathHelper.sqrt(ax * ax + ay * ay + az * az);
                if (l < 1.0E-6F) hasA = false; else { ax /= l; ay /= l; az /= l; }
            }
            if (hasB) {
                float dx = boltPts[i * 3 + 3] - px, dy = boltPts[i * 3 + 4] - py, dz = boltPts[i * 3 + 5] - pz;
                bx = dy * pz - dz * py; by = dz * px - dx * pz; bz = dx * py - dy * px;
                float l = MathHelper.sqrt(bx * bx + by * by + bz * bz);
                if (l < 1.0E-6F) hasB = false; else { bx /= l; by /= l; bz /= l; }
            }
            float miter = 1.0F, nx, ny, nz;
            if (hasA && hasB) {
                if (ax * bx + ay * by + az * bz < 0.0F) { bx = -bx; by = -by; bz = -bz; }
                nx = ax + bx; ny = ay + by; nz = az + bz;
                float l = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
                if (l < 1.0E-6F) { nx = ax; ny = ay; nz = az; }
                else {
                    nx /= l; ny /= l; nz /= l;
                    miter = 1.0F / Math.max(nx * ax + ny * ay + nz * az, 0.35F);
                }
            } else if (hasA) { nx = ax; ny = ay; nz = az; }
            else if (hasB) { nx = bx; ny = by; nz = bz; }
            else { nx = 0; ny = 0; nz = 0; }
            boltNrm[i * 3] = nx; boltNrm[i * 3 + 1] = ny; boltNrm[i * 3 + 2] = nz;
            boltScale[i] = miter;
        }
        float thin = boltThin * widthMul;
        float glow = boltGlow * widthMul;
        for (int i = 0; i < boltCount - 1; i++) {
            float t0 = 1.0F, t1 = 1.0F;
            if (taper) {
                float k = MathHelper.clamp(((float) i / (boltCount - 1) - 0.35F) / 0.65F, 0.0F, 1.0F);
                t0 = 1.0F - 0.75F * k * k * (3.0F - 2.0F * k);
                k = MathHelper.clamp(((float) (i + 1) / (boltCount - 1) - 0.35F) / 0.65F, 0.0F, 1.0F);
                t1 = 1.0F - 0.75F * k * k * (3.0F - 2.0F * k);
            }
            float ox0 = boltNrm[i * 3] * thin * boltScale[i] * t0;
            float oy0 = boltNrm[i * 3 + 1] * thin * boltScale[i] * t0;
            float oz0 = boltNrm[i * 3 + 2] * thin * boltScale[i] * t0;
            float ox1 = boltNrm[i * 3 + 3] * thin * boltScale[i + 1] * t1;
            float oy1 = boltNrm[i * 3 + 4] * thin * boltScale[i + 1] * t1;
            float oz1 = boltNrm[i * 3 + 5] * thin * boltScale[i + 1] * t1;
            float x0 = boltPts[i * 3], y0 = boltPts[i * 3 + 1], z0 = boltPts[i * 3 + 2];
            float x1 = boltPts[i * 3 + 3], y1 = boltPts[i * 3 + 4], z1 = boltPts[i * 3 + 5];
            boltQuads.vertex(boltMat, x0 - ox0, y0 - oy0, z0 - oz0).color(boltColor);
            boltQuads.vertex(boltMat, x1 - ox1, y1 - oy1, z1 - oz1).color(boltColor);
            boltQuads.vertex(boltMat, x1 + ox1, y1 + oy1, z1 + oz1).color(boltColor);
            boltQuads.vertex(boltMat, x0 + ox0, y0 + oy0, z0 + oz0).color(boltColor);
            if (widthMul >= 1.0F && i % 3 == 1) {
                boltSprite((x0 + x1) * 0.5F, (y0 + y1) * 0.5F, (z0 + z1) * 0.5F, glow * (t0 + t1) * 0.75F, boltGlowColor);
            }
        }
    }

    private void boltSegment(float x0, float y0, float z0, float x1, float y1, float z1,
                             int seed, int step, float frac, boolean taper) {
        boltBranches.clear();
        boltCount = 0;
        boltAdd(x0, y0, z0);
        boltSplit(x0, y0, z0, x1, y1, z1, 4, seed, 0, step, frac);
        boltStrip(1.0F, taper);
        for (int i = 0; i < boltBranches.size(); i++) {
            float[] b = boltBranches.get(i);
            boltCount = 0;
            boltAdd(b[0], b[1], b[2]);
            boltSplit(b[0], b[1], b[2], b[3], b[4], b[5], (int) b[6], (int) b[7], (int) b[8], step, frac);
            boltStrip(b[9], true);
        }
        boltBranches.clear();
    }

    private void renderLightning(EventRender3D e, LivingEntity entity, float alphaPC, VertexConsumerProvider.Immediate immediate) {
        long now = System.currentTimeMillis();
        boltTime += Math.min(now - boltLast, 100L) / 1000.0F;
        boltLast = now;
        int step = (int) boltTime;
        float frac = boltTime - step;
        float hurt = entity.hurtTime / 10.0F;
        float height = entity.getHeight();
        float radius = entity.getWidth() * 0.75F + 0.16F;
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        float tickDelta = e.getTickDelta();
        Vec3d lerped = entity.getLerpedPos(tickDelta);
        float ex = (float) (lerped.x - cam.x);
        float ey = (float) (lerped.y - cam.y);
        float ez = (float) (lerped.z - cam.z);

        boltThin = height * 0.005F;
        boltGlow = height * 0.09F;
        boltCamRot = mc.gameRenderer.getCamera().getRotation();
        MatrixStack matrices = e.getMatrixStack();
        boltMat = matrices.peek().getPositionMatrix();
        boltSpriteCount = 0;
        boltQuads = immediate.getBuffer(RotationProcess.RING_FILL_LAYER);

        for (int idx = 0; idx < 3; idx++) {
            float cycle = boltTime * 1.3F + idx / 3.0F;
            int cycleStep = (int) Math.floor(cycle);
            float life = cycle - cycleStep;
            float vis = MathHelper.clamp(life / 0.08F, 0.0F, 1.0F)
                    * (1.0F - MathHelper.clamp((life - 0.42F) / 0.3F, 0.0F, 1.0F))
                    * MathHelper.clamp(0.85F + 0.15F * boltNoise(idx, 900, step, frac), 0.0F, 1.0F)
                    * alphaPC;
            if (vis < 0.003921569F) continue;

            int base = boltLerp(0xFFFFFFFF, 0xFFFF4040, hurt);
            boltColor = boltMulAlpha(base | 0xFF000000, vis);
            boltGlowColor = boltMulAlpha(boltColor, 0.13F);

            float startAng = boltHash(idx, 11, cycleStep) * (float) Math.PI;
            float turns = 0.6F + 0.5F * Math.abs(boltHash(idx, 12, cycleStep));
            float dir = boltHash(idx, 13, cycleStep) >= 0.0F ? 1.0F : -1.0F;
            float top = height * (0.85F + 0.05F * boltHash(idx, 14, cycleStep));
            float drop = height * 0.67F;
            float rad = radius * (1.0F + 0.12F * boltHash(idx, 15, cycleStep));
            float bob = height * 0.16F * MathHelper.sin(boltTime * 1.7F + idx * 2.1F);
            float px = 0, py = 0, pz = 0;
            for (int k = 0; k <= 3; k++) {
                float t = k / 3.0F;
                float ang = startAng + boltTime * 0.9F + dir * turns * (float) (Math.PI * 2) * t;
                float x = ex + MathHelper.cos(ang) * rad;
                float y = ey + top - drop * t + bob;
                float z = ez + MathHelper.sin(ang) * rad;
                if (k > 0) {
                    boltSegment(px, py, pz, x, y, z, (idx * 131 + k) * 17 + cycleStep * 101 | 1, step, frac, k == 3);
                }
                px = x; py = y; pz = z;
            }
        }

        immediate.draw(RotationProcess.RING_FILL_LAYER);
        if (boltSpriteCount > 0) {
            boltSprites = immediate.getBuffer(RotationProcess.ROMB_ESP.apply(BOLT_GLOW));
            boltFlushSprites();
            immediate.draw(RotationProcess.ROMB_ESP.apply(BOLT_GLOW));
            boltSpriteCount = 0;
        }
    }

    private static final RenderPipeline CUBE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/aura_target_cube"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    private static final RenderLayer CUBE_LAYER = RenderLayer.of(
            "aura_target_cube",
            RenderSetup.builder(CUBE_PIPELINE)
                    .translucent()
                    .expectedBufferSize(1 << 14)
                    .build()
    );

    private float cubeRotationY;
    private float cubeRotationX;
    private float cubeTargetY;
    private float cubeTargetX;
    private float cubeHitFlash;
    private int cubePrevHurtTime;
    private long cubeLastUpdate = System.currentTimeMillis();
    private LivingEntity cubeTrackedTarget;
    private Vec3d cubeLastCenter;
    private float cubeLastHalf = 0.6F;
    private double cubeLastFeetY;
    private boolean cubeShattered;
    private final java.util.List<CubeFragment> cubeFragments = new java.util.ArrayList<>();
    private final java.util.Random cubeRandom = new java.util.Random();
    private Matrix4f cubeMatrix;

    @EventHandler
    public void onCubeTick(EventTick event) {
        if (!type.is("Куб")) return;

        updateCubeFragments();

        LivingEntity trackedTarget = cubeTrackedTarget;
        if (trackedTarget == null) {
            return;
        }

        boolean dead = trackedTarget.isRemoved()
                || trackedTarget.getHealth() <= 0.0F
                || trackedTarget.isDead();
        if (dead) {
            if (!cubeShattered && cubeLastCenter != null) {
                shatterCube();
            }
            cubeShattered = true;
            cubeTrackedTarget = null;
            cubePrevHurtTime = 0;
            return;
        }

        int hurt = trackedTarget.hurtTime;
        if (hurt > cubePrevHurtTime) {
            int quartersY = 1 + cubeRandom.nextInt(3);
            int quartersX = cubeRandom.nextInt(2);
            float directionY = cubeRandom.nextBoolean() ? 1.0F : -1.0F;
            float directionX = cubeRandom.nextBoolean() ? 1.0F : -1.0F;
            cubeTargetY += directionY * 90.0F * quartersY;
            cubeTargetX += directionX * 90.0F * quartersX;
            cubeHitFlash = 1.0F;
        }
        cubePrevHurtTime = hurt;
    }

    public void resetCubeState() {
        cubeRotationY = 0.0F;
        cubeRotationX = 0.0F;
        cubeTargetY = 0.0F;
        cubeTargetX = 0.0F;
        cubeHitFlash = 0.0F;
        cubePrevHurtTime = 0;
        cubeLastUpdate = System.currentTimeMillis();
        cubeTrackedTarget = null;
        cubeLastCenter = null;
        cubeLastHalf = 0.6F;
        cubeLastFeetY = 0.0D;
        cubeShattered = false;
        cubeFragments.clear();
        cubeMatrix = null;
    }

    private float[][] buildCubeArms(float half) {
        float armLength = half * 0.46F;
        float inner = half - armLength;
        float[][] arms = new float[24][];
        int index = 0;
        for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideY = -1; sideY <= 1; sideY += 2) {
                for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                    float cornerX = sideX * half;
                    float cornerY = sideY * half;
                    float cornerZ = sideZ * half;
                    arms[index++] = new float[]{cornerX, cornerY, cornerZ, sideX * inner, cornerY, cornerZ};
                    arms[index++] = new float[]{cornerX, cornerY, cornerZ, cornerX, sideY * inner, cornerZ};
                    arms[index++] = new float[]{cornerX, cornerY, cornerZ, cornerX, cornerY, sideZ * inner};
                }
            }
        }
        return arms;
    }

    public void renderTargetCube(EventRender3D event, LivingEntity renderTarget, float alphaProgress,
                                 VertexConsumerProvider.Immediate immediate) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d feetPos = renderTarget.getLerpedPos(event.getTickDelta());
        float entityHeight = renderTarget.getHeight();
        float entityWidth = renderTarget.getWidth();

        if (renderTarget.isAlive()) {
            if (cubeTrackedTarget != renderTarget) {
                cubePrevHurtTime = renderTarget.hurtTime;
            }
            cubeTrackedTarget = renderTarget;
            cubeShattered = false;
        }

        float appear = (float) Easings.SINE_IN_OUT.ease(MathHelper.clamp(alphaProgress, 0.0F, 1.0F));
        if (appear <= 0.001F) {
            return;
        }

        float half = (entityWidth * 0.5F + 0.08F)
                * cubeSize.getValue()
                * (0.55F + 0.45F * appear);
        Vec3d center = feetPos.add(0.0D, entityHeight * 0.5D, 0.0D);
        cubeLastCenter = center;
        cubeLastHalf = half;
        cubeLastFeetY = feetPos.y;

        long now = System.currentTimeMillis();
        float deltaTime = MathHelper.clamp((now - cubeLastUpdate) / 1000.0F, 0.0F, 0.1F);
        cubeLastUpdate = now;
        float ease = 1.0F - (float) Math.exp(-(6.0F + cubeRotateSpeed.getValue() * 3.0F) * deltaTime);
        cubeRotationY += (cubeTargetY - cubeRotationY) * ease;
        cubeRotationX += (cubeTargetX - cubeRotationX) * ease;
        if (Math.abs(cubeTargetY - cubeRotationY) < 0.05F) {
            cubeRotationY = cubeTargetY;
        }
        if (Math.abs(cubeTargetX - cubeRotationX) < 0.05F) {
            cubeRotationX = cubeTargetX;
        }
        cubeHitFlash = Math.max(0.0F, cubeHitFlash - deltaTime * 2.2F);

        int baseColor = getCubeEspColor();
        int color = baseColor;
        if (cubeColorOnHit.getValue() && cubeHitFlash > 0.0F) {
            color = blendCubeColor(baseColor, ColorUtil.getColor(255, 25, 25, 255), cubeHitFlash);
        }
        color = multiplyCubeAlpha(replaceCubeAlpha(color, 190), appear);

        Quaternionf rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(cubeRotationY))
                .rotateX((float) Math.toRadians(cubeRotationX));

        float coreHalf = getCubeDistanceScale(cameraPos, center.x, center.y, center.z)
                * cubeThickness.getValue() * 0.5F;
        VertexConsumer consumer = immediate.getBuffer(CUBE_LAYER);
        double relativeX = center.x - cameraPos.x;
        double relativeY = center.y - cameraPos.y;
        double relativeZ = center.z - cameraPos.z;

        cubeMatrix = event.getMatrixStack().peek().getPositionMatrix();
        for (float[] arm : buildCubeArms(half)) {
            drawCubeEdgeBar(consumer, rotation, relativeX, relativeY, relativeZ, arm, coreHalf, color);
        }
        for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideY = -1; sideY <= 1; sideY += 2) {
                for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                    drawCornerCube(consumer, rotation, relativeX, relativeY, relativeZ,
                            sideX * half, sideY * half, sideZ * half, coreHalf, color);
                }
            }
        }
        immediate.draw(CUBE_LAYER);

        if (cubeGlow.getValue()) {
            renderCubeGlow(event, rotation, relativeX, relativeY, relativeZ,
                    half, coreHalf, baseColor, appear, immediate);
        }
    }

    private void renderCubeGlow(EventRender3D event, Quaternionf rotation,
                                double relativeX, double relativeY, double relativeZ,
                                float half, float coreHalf, int baseColor, float appear,
                                VertexConsumerProvider.Immediate immediate) {
        RenderLayer glowLayer = RotationProcess.ROMB_ESP.apply(TEX_P2);
        VertexConsumer glowConsumer = immediate.getBuffer(glowLayer);
        MatrixStack matrices = event.getMatrixStack();
        Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();
        int glowColor = multiplyCubeAlpha(replaceCubeAlpha(baseColor, 55), 0.45F * appear);
        float glowSize = coreHalf * 5.0F;

        for (float[] arm : buildCubeArms(half)) {
            for (int index = 0; index <= 2; index++) {
                float progress = index * 0.5F;
                float localX = arm[0] + (arm[3] - arm[0]) * progress;
                float localY = arm[1] + (arm[4] - arm[1]) * progress;
                float localZ = arm[2] + (arm[5] - arm[2]) * progress;
                Vector3f point = rotation.transform(new Vector3f(localX, localY, localZ));
                drawCubeGlowSprite(glowConsumer, matrices, cameraRotation,
                        relativeX + point.x, relativeY + point.y, relativeZ + point.z,
                        glowSize, glowColor);
            }
        }
        for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideY = -1; sideY <= 1; sideY += 2) {
                for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                    Vector3f point = rotation.transform(
                            new Vector3f(sideX * half, sideY * half, sideZ * half)
                    );
                    drawCubeGlowSprite(glowConsumer, matrices, cameraRotation,
                            relativeX + point.x, relativeY + point.y, relativeZ + point.z,
                            glowSize * 1.2F, glowColor);
                }
            }
        }
        immediate.draw(glowLayer);
    }

    private void drawCubeGlowSprite(VertexConsumer consumer, MatrixStack matrices,
                                    Quaternionf cameraRotation, double x, double y, double z,
                                    float size, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(cameraRotation);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        cubeGlowVertex(consumer, matrix, -size, -size, 0.0F, 0.0F, 1.0F, color);
        cubeGlowVertex(consumer, matrix, size, -size, 0.0F, 1.0F, 1.0F, color);
        cubeGlowVertex(consumer, matrix, size, size, 0.0F, 1.0F, 0.0F, color);
        cubeGlowVertex(consumer, matrix, -size, size, 0.0F, 0.0F, 0.0F, color);
        matrices.pop();
    }

    private void cubeGlowVertex(VertexConsumer consumer, Matrix4f matrix,
                                float x, float y, float z, float u, float v, int color) {
        consumer.vertex(matrix, x, y, z)
                .color(color)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F);
    }

    private void drawCornerCube(VertexConsumer consumer, Quaternionf rotation,
                                double relativeX, double relativeY, double relativeZ,
                                float centerX, float centerY, float centerZ,
                                float thickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        Vector3f n000 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY - thickness, centerZ - thickness));
        Vector3f n100 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY - thickness, centerZ - thickness));
        Vector3f n110 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY + thickness, centerZ - thickness));
        Vector3f n010 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY + thickness, centerZ - thickness));
        Vector3f n001 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY - thickness, centerZ + thickness));
        Vector3f n101 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY - thickness, centerZ + thickness));
        Vector3f n111 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX + thickness, centerY + thickness, centerZ + thickness));
        Vector3f n011 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(centerX - thickness, centerY + thickness, centerZ + thickness));

        faceCubeQuad(consumer, cubeMatrix, n000, n100, n110, n010, color);
        faceCubeQuad(consumer, cubeMatrix, n001, n011, n111, n101, color);
        faceCubeQuad(consumer, cubeMatrix, n000, n001, n101, n100, color);
        faceCubeQuad(consumer, cubeMatrix, n010, n110, n111, n011, color);
        faceCubeQuad(consumer, cubeMatrix, n000, n010, n011, n001, color);
        faceCubeQuad(consumer, cubeMatrix, n100, n101, n111, n110, color);
    }

    private void drawCubeEdgeBar(VertexConsumer consumer, Quaternionf rotation,
                                 double relativeX, double relativeY, double relativeZ,
                                 float[] arm, float thickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        Vector3f start = new Vector3f(arm[0], arm[1], arm[2]);
        Vector3f end = new Vector3f(arm[3], arm[4], arm[5]);
        Vector3f direction = new Vector3f(end).sub(start);

        Vector3f firstNormal;
        Vector3f secondNormal;
        if (Math.abs(direction.x) > 1.0E-5F) {
            firstNormal = new Vector3f(0.0F, thickness, 0.0F);
            secondNormal = new Vector3f(0.0F, 0.0F, thickness);
        } else if (Math.abs(direction.y) > 1.0E-5F) {
            firstNormal = new Vector3f(thickness, 0.0F, 0.0F);
            secondNormal = new Vector3f(0.0F, 0.0F, thickness);
        } else {
            firstNormal = new Vector3f(thickness, 0.0F, 0.0F);
            secondNormal = new Vector3f(0.0F, thickness, 0.0F);
        }

        Vector3f start00 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).sub(firstNormal).sub(secondNormal));
        Vector3f start10 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).add(firstNormal).sub(secondNormal));
        Vector3f start11 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).add(firstNormal).add(secondNormal));
        Vector3f start01 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(start).sub(firstNormal).add(secondNormal));
        Vector3f end00 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).sub(firstNormal).sub(secondNormal));
        Vector3f end10 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).add(firstNormal).sub(secondNormal));
        Vector3f end11 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).add(firstNormal).add(secondNormal));
        Vector3f end01 = cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ,
                new Vector3f(end).sub(firstNormal).add(secondNormal));

        emitCubeBox(consumer, start00, start10, start11, start01, end00, end10, end11, end01, color);
    }

    private Vector3f cubeLocalToRelative(Quaternionf rotation,
                                         double relativeX, double relativeY, double relativeZ,
                                         Vector3f local) {
        rotation.transform(local);
        local.add((float) relativeX, (float) relativeY, (float) relativeZ);
        return local;
    }

    private void emitCubeBox(VertexConsumer consumer,
                             Vector3f start00, Vector3f start10, Vector3f start11, Vector3f start01,
                             Vector3f end00, Vector3f end10, Vector3f end11, Vector3f end01,
                             int color) {
        faceCubeQuad(consumer, cubeMatrix, start00, end00, end10, start10, color);
        faceCubeQuad(consumer, cubeMatrix, start10, end10, end11, start11, color);
        faceCubeQuad(consumer, cubeMatrix, start11, end11, end01, start01, color);
        faceCubeQuad(consumer, cubeMatrix, start01, end01, end00, start00, color);
    }

    private void faceCubeQuad(VertexConsumer consumer, Matrix4f matrix,
                              Vector3f first, Vector3f second, Vector3f third, Vector3f fourth,
                              int color) {
        consumer.vertex(matrix, first.x, first.y, first.z).color(color);
        consumer.vertex(matrix, second.x, second.y, second.z).color(color);
        consumer.vertex(matrix, third.x, third.y, third.z).color(color);
        consumer.vertex(matrix, fourth.x, fourth.y, fourth.z).color(color);
    }

    private void shatterCube() {
        float half = cubeLastHalf;
        Vec3d center = cubeLastCenter;
        Quaternionf rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(cubeRotationY))
                .rotateX((float) Math.toRadians(cubeRotationX));
        double groundY = cubeLastFeetY + 0.05D;

        for (float[] arm : buildCubeArms(half)) {
            Vector3f start = rotation.transform(new Vector3f(arm[0], arm[1], arm[2]));
            Vector3f end = rotation.transform(new Vector3f(arm[3], arm[4], arm[5]));
            Vec3d worldStart = center.add(start.x, start.y, start.z);
            Vec3d worldEnd = center.add(end.x, end.y, end.z);
            Vec3d fragmentCenter = worldStart.add(worldEnd).multiply(0.5D);
            Vector3f offset = new Vector3f(
                    (float) (worldEnd.x - fragmentCenter.x),
                    (float) (worldEnd.y - fragmentCenter.y),
                    (float) (worldEnd.z - fragmentCenter.z)
            );

            Vec3d outward = fragmentCenter.subtract(center);
            if (outward.lengthSquared() < 1.0E-6D) {
                outward = new Vec3d(cubeRandom.nextDouble() - 0.5D, 0.0D,
                        cubeRandom.nextDouble() - 0.5D);
            }
            outward = outward.normalize();
            double speed = 0.12D + cubeRandom.nextDouble() * 0.14D;
            Vec3d velocity = outward.multiply(speed).add(
                    (cubeRandom.nextDouble() - 0.5D) * 0.06D,
                    0.08D + cubeRandom.nextDouble() * 0.16D,
                    (cubeRandom.nextDouble() - 0.5D) * 0.06D
            );

            Vector3f axis = new Vector3f(
                    cubeRandom.nextFloat() - 0.5F,
                    cubeRandom.nextFloat() - 0.5F,
                    cubeRandom.nextFloat() - 0.5F
            );
            if (axis.lengthSquared() < 1.0E-6F) {
                axis.set(0.0F, 1.0F, 0.0F);
            }
            axis.normalize();
            float angularSpeed = 0.12F + cubeRandom.nextFloat() * 0.28F;
            int maxAge = 50 + cubeRandom.nextInt(30);
            cubeFragments.add(new CubeFragment(fragmentCenter, offset, velocity, axis,
                    angularSpeed, groundY, maxAge));
        }
    }

    private void updateCubeFragments() {
        java.util.Iterator<CubeFragment> iterator = cubeFragments.iterator();
        while (iterator.hasNext()) {
            CubeFragment fragment = iterator.next();
            fragment.previousCenter = fragment.center;
            fragment.previousOffset = new Vector3f(fragment.offset);
            fragment.center = fragment.center.add(fragment.velocity);
            fragment.velocity = new Vec3d(
                    fragment.velocity.x * 0.98D,
                    fragment.velocity.y - 0.028D,
                    fragment.velocity.z * 0.98D
            );

            if (fragment.center.y <= fragment.groundY && fragment.velocity.y < 0.0D) {
                fragment.center = new Vec3d(fragment.center.x, fragment.groundY, fragment.center.z);
                fragment.velocity = new Vec3d(
                        fragment.velocity.x * 0.55D,
                        -fragment.velocity.y * 0.38D,
                        fragment.velocity.z * 0.55D
                );
                fragment.angularSpeed *= 0.6F;
            }

            Quaternionf spin = new Quaternionf().fromAxisAngleRad(
                    fragment.axis.x, fragment.axis.y, fragment.axis.z, fragment.angularSpeed
            );
            fragment.offset = spin.transform(new Vector3f(fragment.offset));
            fragment.age++;
            if (fragment.age >= fragment.maxAge) {
                iterator.remove();
            }
        }
    }

    public void renderTargetCubeFragments(EventRender3D event, VertexConsumerProvider.Immediate immediate) {
        if (cubeFragments.isEmpty()) return;

        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        int baseColor = getCubeEspColor();
        VertexConsumer consumer = immediate.getBuffer(CUBE_LAYER);
        cubeMatrix = event.getMatrixStack().peek().getPositionMatrix();
        float delta = event.getTickDelta();

        for (CubeFragment fragment : cubeFragments) {
            float life = 1.0F - (float) fragment.age / Math.max(1, fragment.maxAge);
            float fade = life > 0.3F ? 1.0F : Math.max(0.0F, life / 0.3F);
            if (fade <= 0.0F) {
                continue;
            }

            Vec3d center = new Vec3d(
                    MathHelper.lerp(delta, fragment.previousCenter.x, fragment.center.x),
                    MathHelper.lerp(delta, fragment.previousCenter.y, fragment.center.y),
                    MathHelper.lerp(delta, fragment.previousCenter.z, fragment.center.z)
            );
            Vector3f offset = new Vector3f(fragment.previousOffset).lerp(fragment.offset, delta);
            double relativeX = center.x - cameraPos.x;
            double relativeY = center.y - cameraPos.y;
            double relativeZ = center.z - cameraPos.z;
            float coreHalf = getCubeDistanceScale(cameraPos, center.x, center.y, center.z)
                    * cubeThickness.getValue() * 0.5F;
            int color = multiplyCubeAlpha(replaceCubeAlpha(baseColor, 255), fade);

            drawCubeFragmentBar(consumer,
                    (float) (relativeX - offset.x), (float) (relativeY - offset.y),
                    (float) (relativeZ - offset.z),
                    (float) (relativeX + offset.x), (float) (relativeY + offset.y),
                    (float) (relativeZ + offset.z),
                    coreHalf, color);
        }
        immediate.draw(CUBE_LAYER);
    }

    private void drawCubeFragmentBar(VertexConsumer consumer,
                                     float startX, float startY, float startZ,
                                     float endX, float endY, float endZ,
                                     float thickness, int color) {
        if (((color >> 24) & 0xFF) <= 0) {
            return;
        }
        Vector3f start = new Vector3f(startX, startY, startZ);
        Vector3f end = new Vector3f(endX, endY, endZ);
        Vector3f direction = new Vector3f(end).sub(start);
        if (direction.lengthSquared() < 1.0E-10F) {
            return;
        }
        direction.normalize();
        Vector3f reference = Math.abs(direction.y) < 0.99F
                ? new Vector3f(0.0F, 1.0F, 0.0F)
                : new Vector3f(1.0F, 0.0F, 0.0F);
        Vector3f firstNormal = new Vector3f();
        direction.cross(reference, firstNormal).normalize().mul(thickness);
        Vector3f secondNormal = new Vector3f();
        direction.cross(firstNormal, secondNormal).normalize().mul(thickness);

        Vector3f start00 = new Vector3f(start).sub(firstNormal).sub(secondNormal);
        Vector3f start10 = new Vector3f(start).add(firstNormal).sub(secondNormal);
        Vector3f start11 = new Vector3f(start).add(firstNormal).add(secondNormal);
        Vector3f start01 = new Vector3f(start).sub(firstNormal).add(secondNormal);
        Vector3f end00 = new Vector3f(end).sub(firstNormal).sub(secondNormal);
        Vector3f end10 = new Vector3f(end).add(firstNormal).sub(secondNormal);
        Vector3f end11 = new Vector3f(end).add(firstNormal).add(secondNormal);
        Vector3f end01 = new Vector3f(end).sub(firstNormal).add(secondNormal);
        emitCubeBox(consumer, start00, start10, start11, start01,
                end00, end10, end11, end01, color);
    }

    private float getCubeDistanceScale(Vec3d cameraPos, double worldX, double worldY, double worldZ) {
        double deltaX = worldX - cameraPos.x;
        double deltaY = worldY - cameraPos.y;
        double deltaZ = worldZ - cameraPos.z;
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        return (float) Math.max(0.1D, distance * 0.007D);
    }

    private int getCubeEspColor() {
        int color = ColorUtil.getClientColor1(1);
        if (((color >> 24) & 0xFF) == 0) {
            color |= 0xFF000000;
        }
        return color;
    }

    private int multiplyCubeAlpha(int color, float multiplier) {
        int alpha = MathHelper.clamp((int) (((color >> 24) & 0xFF) * multiplier), 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private int replaceCubeAlpha(int color, int alpha) {
        return (MathHelper.clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    private int blendCubeColor(int first, int second, float factor) {
        float clampedFactor = MathHelper.clamp(factor, 0.0F, 1.0F);
        int firstRed = (first >> 16) & 0xFF;
        int firstGreen = (first >> 8) & 0xFF;
        int firstBlue = first & 0xFF;
        int firstAlpha = (first >> 24) & 0xFF;
        int secondRed = (second >> 16) & 0xFF;
        int secondGreen = (second >> 8) & 0xFF;
        int secondBlue = second & 0xFF;
        int secondAlpha = (second >> 24) & 0xFF;
        int red = (int) (firstRed + (secondRed - firstRed) * clampedFactor);
        int green = (int) (firstGreen + (secondGreen - firstGreen) * clampedFactor);
        int blue = (int) (firstBlue + (secondBlue - firstBlue) * clampedFactor);
        int alpha = (int) (firstAlpha + (secondAlpha - firstAlpha) * clampedFactor);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private static class CubeFragment {
        private Vec3d previousCenter;
        private Vec3d center;
        private Vector3f previousOffset;
        private Vector3f offset;
        private Vec3d velocity;
        private final Vector3f axis;
        private float angularSpeed;
        private final double groundY;
        private final int maxAge;
        private int age;

        private CubeFragment(Vec3d center, Vector3f offset, Vec3d velocity, Vector3f axis,
                             float angularSpeed, double groundY, int maxAge) {
            this.previousCenter = center;
            this.center = center;
            this.previousOffset = new Vector3f(offset);
            this.offset = offset;
            this.velocity = velocity;
            this.axis = axis;
            this.angularSpeed = angularSpeed;
            this.groundY = groundY;
            this.maxAge = maxAge;
        }
    }


    private static final Identifier CONST_GLOW = TEX_P2;
    private static final int CONST_MAX_STARS = 24;
    private static final int CONST_COMETS = 3;

    private final Vector3f[] constDirs = new Vector3f[CONST_MAX_STARS];
    private final float[] constPhase = new float[CONST_MAX_STARS];
    private final float[] constSize = new float[CONST_MAX_STARS];
    private int[][] constLinks = new int[0][];
    private int constBuiltCount = -1;
    private int constBuiltFor = Integer.MIN_VALUE;

    private final int[] cometLink = new int[CONST_COMETS];
    private final boolean[] cometForward = new boolean[CONST_COMETS];
    private final float[] cometProgress = new float[CONST_COMETS];
    private final float[] cometSpeed = new float[CONST_COMETS];

    private float constTime;
    private float constAngle;
    private float constHit;
    private float constWave = 1.0F;
    private int constPrevHurt;
    private float constDeath;
    private LivingEntity constTracked;
    private long constLastUpdate = System.currentTimeMillis();
    private final java.util.Random constRandom = new java.util.Random();

    private void resetConstellation() {
        constBuiltCount = -1;
        constBuiltFor = Integer.MIN_VALUE;
        constHit = 0.0F;
        constWave = 1.0F;
        constPrevHurt = 0;
        constDeath = 0.0F;
        constTracked = null;
        constLastUpdate = System.currentTimeMillis();
    }

    private void buildConstellation(int count, int seed) {
        java.util.Random random = new java.util.Random(seed * 31L + count);
        float golden = (float) (Math.PI * (3.0 - Math.sqrt(5.0)));
        for (int i = 0; i < count; i++) {
            float y = 1.0F - (i + 0.5F) / count * 2.0F;
            float r = (float) Math.sqrt(Math.max(0.0F, 1.0F - y * y));
            float theta = golden * i + (random.nextFloat() - 0.5F) * 0.9F;
            Vector3f dir = new Vector3f(
                    (float) Math.cos(theta) * r,
                    y + (random.nextFloat() - 0.5F) * 0.25F,
                    (float) Math.sin(theta) * r
            ).normalize();
            constDirs[i] = dir;
            constPhase[i] = random.nextFloat() * (float) (Math.PI * 2.0);
            constSize[i] = 0.7F + random.nextFloat() * 0.6F;
        }

        java.util.List<int[]> links = new java.util.ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int i = 0; i < count; i++) {
            int first = -1;
            int second = -1;
            float firstDist = Float.MAX_VALUE;
            float secondDist = Float.MAX_VALUE;
            for (int j = 0; j < count; j++) {
                if (i == j) continue;
                float dist = constDirs[i].distanceSquared(constDirs[j]);
                if (dist < firstDist) {
                    second = first;
                    secondDist = firstDist;
                    first = j;
                    firstDist = dist;
                } else if (dist < secondDist) {
                    second = j;
                    secondDist = dist;
                }
            }
            for (int j : new int[]{first, second}) {
                if (j < 0) continue;
                long key = (long) Math.min(i, j) * 1000L + Math.max(i, j);
                if (seen.add(key)) {
                    links.add(new int[]{Math.min(i, j), Math.max(i, j)});
                }
            }
        }
        constLinks = links.toArray(new int[0][]);
        for (int c = 0; c < CONST_COMETS; c++) {
            cometLink[c] = random.nextInt(Math.max(1, constLinks.length));
            cometForward[c] = random.nextBoolean();
            cometProgress[c] = random.nextFloat();
            cometSpeed[c] = 0.9F + random.nextFloat() * 0.8F;
        }
        constBuiltCount = count;
        constBuiltFor = seed;
    }

    private void advanceComet(int c) {
        int[] link = constLinks[cometLink[c]];
        int endStar = cometForward[c] ? link[1] : link[0];
        java.util.List<Integer> options = new java.util.ArrayList<>();
        for (int i = 0; i < constLinks.length; i++) {
            if (i == cometLink[c]) continue;
            if (constLinks[i][0] == endStar || constLinks[i][1] == endStar) options.add(i);
        }
        if (options.isEmpty()) {
            cometForward[c] = !cometForward[c];
        } else {
            int next = options.get(constRandom.nextInt(options.size()));
            cometLink[c] = next;
            cometForward[c] = constLinks[next][0] == endStar;
        }
        cometProgress[c] = 0.0F;
    }

    public void renderConstellation(EventRender3D event, LivingEntity renderTarget, float alphaProgress,
                                    VertexConsumerProvider.Immediate immediate) {
        int count = MathHelper.clamp(constStars.getValue().intValue(), 4, CONST_MAX_STARS);
        if (constBuiltCount != count || constBuiltFor != renderTarget.getId()) {
            buildConstellation(count, renderTarget.getId());
            constPrevHurt = renderTarget.hurtTime;
            constDeath = 0.0F;
        }

        long now = System.currentTimeMillis();
        float dt = MathHelper.clamp((now - constLastUpdate) / 1000.0F, 0.0F, 0.1F);
        constLastUpdate = now;
        float speedMul = constSpeed.getValue();
        constTime += dt * speedMul;
        constAngle += dt * speedMul * 0.55F;

        if (constTracked != renderTarget) {
            constTracked = renderTarget;
            constPrevHurt = renderTarget.hurtTime;
        }
        int hurt = renderTarget.hurtTime;
        if (hurt > constPrevHurt) {
            constHit = 1.0F;
            constWave = 0.0F;
        }
        constPrevHurt = hurt;
        constHit = Math.max(0.0F, constHit - dt * 1.8F);
        constWave = Math.min(1.0F, constWave + dt * 1.6F);

        boolean dead = !renderTarget.isAlive() || renderTarget.getHealth() <= 0.0F;
        constDeath = dead ? Math.min(1.0F, constDeath + dt * 1.2F) : Math.max(0.0F, constDeath - dt * 4.0F);

        float appear = (float) Easings.SINE_IN_OUT.ease(MathHelper.clamp(alphaProgress, 0.0F, 1.0F));
        float deathFade = 1.0F - constDeath;
        float visibility = appear * deathFade;
        if (visibility <= 0.003F) return;

        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d feet = renderTarget.getLerpedPos(event.getTickDelta());
        Vec3d center = feet.add(0.0D, renderTarget.getHeight() * 0.55D, 0.0D);
        float hitEase = constHit * constHit;
        float baseRadius = (Math.max(renderTarget.getWidth(), renderTarget.getHeight()) * 0.5F + 0.25F)
                * constRadius.getValue();
        float radius = baseRadius * (0.55F + 0.45F * appear) * (1.0F + 0.28F * hitEase)
                * (1.0F + constDeath * constDeath * 2.6F);

        Quaternionf rotation = new Quaternionf()
                .rotateY(constAngle)
                .rotateX(0.32F * (float) Math.sin(constAngle * 0.7F))
                .rotateZ(0.18F * (float) Math.cos(constAngle * 0.45F));

        int hitRed = ColorUtil.getColor(255, 60, 70, 255);
        Vector3f[] points = new Vector3f[count];
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            float breathe = 1.0F + 0.07F * (float) Math.sin(constTime * 2.2F + constPhase[i]);
            Vector3f local = rotation.transform(new Vector3f(constDirs[i])).mul(radius * breathe);
            points[i] = new Vector3f(
                    (float) (center.x - cameraPos.x) + local.x,
                    (float) (center.y - cameraPos.y) + local.y,
                    (float) (center.z - cameraPos.z) + local.z
            );
            int theme = ColorUtil.fade(i * 18);
            colors[i] = blendCubeColor(theme | 0xFF000000, hitRed, hitEase * 0.85F);
        }

        float distScale = getCubeDistanceScale(cameraPos, center.x, center.y, center.z);
        Matrix4f matrix = event.getMatrixStack().peek().getPositionMatrix();
        RenderLayer glowLayer = RotationProcess.ROMB_ESP.apply(CONST_GLOW);
        VertexConsumer consumer = immediate.getBuffer(glowLayer);

        if (constLinkLines.getValue()) {
            float lineWidth = Math.max(0.012F, distScale * 1.6F) * (1.0F + hitEase * 0.8F);
            for (int[] link : constLinks) {
                Vector3f a = points[link[0]];
                Vector3f b = points[link[1]];
                float flicker = 0.75F + 0.25F * (float) Math.sin(constTime * 3.0F + constPhase[link[0]] + constPhase[link[1]]);
                float lineAlpha = (0.32F + 0.5F * hitEase) * flicker * visibility;
                drawGlowLine(consumer, matrix, a, b, lineWidth,
                        multiplyCubeAlpha(colors[link[0]], lineAlpha),
                        multiplyCubeAlpha(colors[link[1]], lineAlpha));
            }
        }

        Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();
        for (int i = 0; i < count; i++) {
            float twinkle = 0.65F + 0.35F * (float) Math.sin(constTime * 4.0F + constPhase[i] * 3.0F);
            float size = (0.085F + distScale * 2.0F) * constSize[i] * (0.8F + 0.4F * twinkle)
                    * (1.0F + hitEase * 0.6F);
            drawGlowSprite(consumer, matrix, cameraRotation, points[i], size * 2.4F,
                    multiplyCubeAlpha(colors[i], 0.35F * visibility * twinkle));
            drawGlowSprite(consumer, matrix, cameraRotation, points[i], size,
                    multiplyCubeAlpha(blendCubeColor(colors[i], 0xFFFFFFFF, 0.45F), visibility));
        }

        if (constCometsOn.getValue() && constLinks.length > 0) {
            for (int c = 0; c < CONST_COMETS; c++) {
                if (cometLink[c] >= constLinks.length) cometLink[c] = 0;
                cometProgress[c] += dt * speedMul * cometSpeed[c] * (1.0F + hitEase * 3.0F);
                while (cometProgress[c] >= 1.0F) advanceComet(c);

                int[] link = constLinks[cometLink[c]];
                Vector3f from = points[cometForward[c] ? link[0] : link[1]];
                Vector3f to = points[cometForward[c] ? link[1] : link[0]];
                int cometColor = blendCubeColor(colors[cometForward[c] ? link[1] : link[0]], 0xFFFFFFFF, 0.6F);
                for (int k = 0; k < 7; k++) {
                    float p = cometProgress[c] - k * 0.07F;
                    if (p < 0.0F) break;
                    Vector3f pos = new Vector3f(from).lerp(to, p);
                    float tail = 1.0F - k / 7.0F;
                    float size = (0.05F + distScale * 1.4F) * (0.4F + 0.6F * tail);
                    drawGlowSprite(consumer, matrix, cameraRotation, pos, size,
                            multiplyCubeAlpha(cometColor, tail * tail * visibility));
                }
            }
        }

        if (constWave < 1.0F) {
            float waveEase = 1.0F - (1.0F - constWave) * (1.0F - constWave) * (1.0F - constWave);
            float waveRadius = baseRadius * (0.6F + waveEase * 1.9F);
            float waveAlpha = (1.0F - constWave) * visibility;
            int segments = 48;
            float waveY = (float) (center.y - cameraPos.y) - renderTarget.getHeight() * 0.35F;
            for (int s = 0; s < segments; s++) {
                float angle = (float) (Math.PI * 2.0 * s / segments) + constAngle * 0.5F;
                Vector3f pos = new Vector3f(
                        (float) (center.x - cameraPos.x) + (float) Math.cos(angle) * waveRadius,
                        waveY,
                        (float) (center.z - cameraPos.z) + (float) Math.sin(angle) * waveRadius
                );
                int waveColor = colors[s % count];
                drawGlowSprite(consumer, matrix, cameraRotation, pos, 0.07F + distScale,
                        multiplyCubeAlpha(waveColor, waveAlpha * 0.8F));
            }
        }

        immediate.draw(glowLayer);
    }

    private void drawGlowSprite(VertexConsumer consumer, Matrix4f matrix, Quaternionf cameraRotation,
                                Vector3f pos, float size, int color) {
        if (((color >> 24) & 0xFF) <= 0) return;
        Vector3f right = cameraRotation.transform(new Vector3f(size, 0.0F, 0.0F));
        Vector3f up = cameraRotation.transform(new Vector3f(0.0F, size, 0.0F));
        glowVertex(consumer, matrix, pos.x - right.x - up.x, pos.y - right.y - up.y, pos.z - right.z - up.z, 0.0F, 1.0F, color);
        glowVertex(consumer, matrix, pos.x + right.x - up.x, pos.y + right.y - up.y, pos.z + right.z - up.z, 1.0F, 1.0F, color);
        glowVertex(consumer, matrix, pos.x + right.x + up.x, pos.y + right.y + up.y, pos.z + right.z + up.z, 1.0F, 0.0F, color);
        glowVertex(consumer, matrix, pos.x - right.x + up.x, pos.y - right.y + up.y, pos.z - right.z + up.z, 0.0F, 0.0F, color);
    }

    private void drawGlowLine(VertexConsumer consumer, Matrix4f matrix, Vector3f a, Vector3f b,
                              float width, int colorA, int colorB) {
        if (((colorA >> 24) & 0xFF) <= 0 && ((colorB >> 24) & 0xFF) <= 0) return;
        Vector3f dir = new Vector3f(b).sub(a);
        Vector3f toCamera = new Vector3f(a).add(b).mul(-0.5F);
        Vector3f side = dir.cross(toCamera, new Vector3f());
        if (side.lengthSquared() < 1.0E-10F) return;
        side.normalize().mul(width);
        glowVertex(consumer, matrix, a.x - side.x, a.y - side.y, a.z - side.z, 0.5F, 0.0F, colorA);
        glowVertex(consumer, matrix, a.x + side.x, a.y + side.y, a.z + side.z, 0.5F, 1.0F, colorA);
        glowVertex(consumer, matrix, b.x + side.x, b.y + side.y, b.z + side.z, 0.5F, 1.0F, colorB);
        glowVertex(consumer, matrix, b.x - side.x, b.y - side.y, b.z - side.z, 0.5F, 0.0F, colorB);
    }

    private void glowVertex(VertexConsumer consumer, Matrix4f matrix,
                            float x, float y, float z, float u, float v, int color) {
        consumer.vertex(matrix, x, y, z).texture(u, v).color(color);
    }

    private static void drawCubeFillTESP(VertexConsumer buf, Matrix4f m, float s, int color) {

        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);

        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m, -s, -s, -s).color(color);

        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m,  s,  s, -s).color(color);

        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m, -s, -s, -s).color(color);
        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m, -s,  s,  s).color(color);

        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);

        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m, -s, -s, -s).color(color);
        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
    }

    private static void drawCubeOutlineTESP(VertexConsumer buf, Matrix4f m, float s, int color) {

        buf.vertex(m, -s, -s, -s).color(color); buf.vertex(m,  s, -s, -s).color(color);
        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m,  s, -s,  s).color(color);
        buf.vertex(m,  s, -s,  s).color(color); buf.vertex(m, -s, -s,  s).color(color);
        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m, -s, -s, -s).color(color);

        buf.vertex(m, -s,  s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
        buf.vertex(m,  s,  s, -s).color(color); buf.vertex(m,  s,  s,  s).color(color);
        buf.vertex(m,  s,  s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);
        buf.vertex(m, -s,  s,  s).color(color); buf.vertex(m, -s,  s, -s).color(color);

        buf.vertex(m, -s, -s, -s).color(color); buf.vertex(m, -s,  s, -s).color(color);
        buf.vertex(m,  s, -s, -s).color(color); buf.vertex(m,  s,  s, -s).color(color);
        buf.vertex(m,  s, -s,  s).color(color); buf.vertex(m,  s,  s,  s).color(color);
        buf.vertex(m, -s, -s,  s).color(color); buf.vertex(m, -s,  s,  s).color(color);
    }

    private static void drawGradientQuad(VertexConsumer buffer, Matrix4f matrix,int color,int color2,int color3,int color4, int alpha) {

        buffer.vertex(matrix, -0.5f, -0.5f, 0.0f).color(ColorUtil.replAlpha(color, alpha)).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, 0.5f, -0.5f, 0.0f).color(ColorUtil.replAlpha(color2, alpha)).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, 0.5f, 0.5f, 0.0f).color(ColorUtil.replAlpha(color3, alpha)).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
        buffer.vertex(matrix, -0.5f, 0.5f, 0.0f).color(ColorUtil.replAlpha(color4, alpha)).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 0, 1);
    }
}
