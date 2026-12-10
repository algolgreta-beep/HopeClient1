package dev.wtfpolar.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class PioneerMaskRenderer {
    private static final Identifier TEXTURE_ID = Identifier.of("appleclient", "pioneer/mask");
    private static final float BASE_SCALE = 0.8F;
    private static final float BASE_X = -0.0125F;
    private static final float BASE_Y = -1.4525F;
    private static final float BASE_Z = -0.0375F;
    private static final float MASK_CENTER_Y = 0.238F;
    private static final float MASK_CENTER_Z = -0.03F;
    private static final float MASK_HALF_DEPTH = 0.215F;
    private static final float MASK_FORWARD_BIAS = 0.01F;

    private static CosmeticModel baseModel;
    private static boolean loaded;
    private static boolean failed;

    private PioneerMaskRenderer() {
    }

    public static boolean ensureLoaded() {
        if (loaded) return true;
        if (failed) return false;

        try {
            NativeImage image;
            try (InputStream stream = PioneerMaskRenderer.class.getResourceAsStream(
                    "/assets/appleclient/textures/pioneer/pioner.png")) {
                if (stream == null) throw new IllegalStateException("pioneer texture missing");
                image = NativeImage.read(stream);
            }

            MinecraftClient.getInstance().getTextureManager().registerTexture(
                    TEXTURE_ID, new NativeImageBackedTexture(() -> "pioneer_mask", image));

            String geometry;
            try (InputStream stream = PioneerMaskRenderer.class.getResourceAsStream(
                    "/assets/appleclient/pioneer/pioner.geo.json")) {
                if (stream == null) throw new IllegalStateException("pioneer geometry missing");
                geometry = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }

            CosmeticModel created = new CosmeticModel("pioneer_mob_mask", "Pioner", "mask");
            created.position = ModelPosition.HEAD;
            created.rawModelJson = geometry;
            created.textureId = TEXTURE_ID;
            created.textureReady = true;
            created.scale = BASE_SCALE;
            created.x = BASE_X;
            created.y = BASE_Y;
            created.z = BASE_Z;
            baseModel = created;
            loaded = true;
            return true;
        } catch (Exception exception) {
            failed = true;
            return false;
        }
    }

    public static CosmeticModel createModel(ModelPart head) {
        if (baseModel == null) return null;

        float[] bounds = headBounds(head);
        float headCenterY = (bounds[0] + bounds[1]) * 0.5F / 16.0F;
        float headFrontZ = bounds[2] / 16.0F - MASK_FORWARD_BIAS;

        CosmeticModel created = new CosmeticModel(baseModel.id, baseModel.name, baseModel.type);
        created.position = baseModel.position;
        created.rawModelJson = baseModel.rawModelJson;
        created.animationJson = baseModel.animationJson;
        created.textureId = baseModel.textureId;
        created.textureReady = baseModel.textureReady;
        created.scale = baseModel.scale;
        created.x = baseModel.x;
        created.y = BASE_Y + (headCenterY - MASK_CENTER_Y) / BASE_SCALE;
        created.z = BASE_Z + ((headFrontZ + MASK_HALF_DEPTH) - MASK_CENTER_Z) / BASE_SCALE;
        created.yaw = baseModel.yaw;
        created.pitch = baseModel.pitch;
        created.roll = baseModel.roll;
        created.height = baseModel.height;
        return created;
    }

    public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                              ModelPart head, CosmeticModel model) {
        if (model == null || queue == null) return;

        RenderLayer layer = RenderLayers.entityCutoutNoCull(TEXTURE_ID);
        matrices.push();
        head.applyTransform(matrices);
        Matrix3f normal = new Matrix3f(matrices.peek().getNormalMatrix());
        queue.submitCustom(matrices, layer, (entry, vertexConsumer) -> {
            MatrixStack local = new MatrixStack();
            local.multiplyPositionMatrix(entry.getPositionMatrix());
            local.peek().getNormalMatrix().set(normal);
            CosmeticGeoRenderer.get().render(model, local, vertexConsumer, light, null);
        });
        matrices.pop();
    }

    private static float[] headBounds(ModelPart head) {
        float[] result = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE};
        boolean[] found = {false};
        head.forEachCuboid(new MatrixStack(), (entry, name, index, cuboid) -> {
            if (!found[0]) {
                found[0] = true;
                result[0] = cuboid.minY;
                result[1] = cuboid.maxY;
            }
            result[2] = Math.min(result[2], cuboid.minZ);
        });
        if (!found[0]) {
            result[0] = -4.0F;
            result[1] = 4.0F;
            result[2] = -6.0F;
        }
        return result;
    }
}
