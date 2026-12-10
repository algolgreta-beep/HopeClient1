package dev.wtfpolar.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import dev.wtfpolar.module.impl.render.Ambience;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class SkyImagesRenderer {

    public static final String MODE_NAME = "Картинки";

    private static final int MAX_IMAGES = 16;
    private static final int MAX_SIDE = 768;
    private static final int VERTEX_SIZE = 24;
    private static final int VERTICES_PER_IMAGE = 6;
    private static final float SKY_RADIUS = 90.0F;
    private static final float DRIP_EXTRA = 0.3F;

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/sky_images"))
                    .withVertexShader(Identifier.of("client", "core/sky_images"))
                    .withFragmentShader(Identifier.of("client", "core/sky_images"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("SkyImagesData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static SkyImagesRenderer instance;

    public static SkyImagesRenderer getInstance() {
        if (instance == null) instance = new SkyImagesRenderer();
        return instance;
    }

    private static final class SkyImage {
        final String name;
        final NativeImageBackedTexture texture;
        final float aspect;
        final float seed;

        SkyImage(String name, NativeImageBackedTexture texture, float aspect, float seed) {
            this.name = name;
            this.texture = texture;
            this.aspect = aspect;
            this.seed = seed;
        }
    }

    private record Decoded(String name, int width, int height, int[] argb) {}

    private final MinecraftClient client = MinecraftClient.getInstance();
    private final List<SkyImage> images = new ArrayList<>();
    private final ConcurrentLinkedQueue<List<Decoded>> pendingUploads = new ConcurrentLinkedQueue<>();

    private GpuBuffer vertexBuffer;
    private GpuBuffer uniformBuffer;
    private ByteBuffer vertexData;
    private ByteBuffer uniformData;

    private String folderSignature = "";
    private long lastFolderCheck = 0L;
    private volatile boolean loading = false;
    private final long startTime = System.currentTimeMillis();

    private SkyImagesRenderer() {
    }

    public static File getFolder() {
        return new File(MinecraftClient.getInstance().runDirectory, "Apple/sky");
    }

    public static boolean isActive() {
        Ambience module = Ambience.get();
        return module != null && module.isEnabled() && module.skyMode.is(MODE_NAME);
    }


    private void checkFolder() {
        long now = System.currentTimeMillis();
        if (now - lastFolderCheck < 2000L || loading) return;
        lastFolderCheck = now;

        File folder = getFolder();
        if (!folder.exists()) {
            folder.mkdirs();
        }
        File[] files = listImages(folder);
        StringBuilder signature = new StringBuilder();
        for (File file : files) {
            signature.append(file.getName()).append(':').append(file.lastModified()).append(':').append(file.length()).append(';');
        }
        String newSignature = signature.toString();
        if (newSignature.equals(folderSignature)) return;
        folderSignature = newSignature;

        loading = true;
        Thread thread = new Thread(() -> {
            List<Decoded> decoded = new ArrayList<>();
            try {
                for (File file : files) {
                    if (decoded.size() >= MAX_IMAGES) break;
                    Decoded image = decode(file);
                    if (image != null) decoded.add(image);
                }
            } finally {
                pendingUploads.add(decoded);
                loading = false;
            }
        }, "sky-images-loader");
        thread.setDaemon(true);
        thread.start();
    }

    private static File[] listImages(File folder) {
        File[] files = folder.listFiles(file -> {
            if (!file.isFile()) return false;
            String name = file.getName().toLowerCase(Locale.ROOT);
            return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")
                    || name.endsWith(".bmp") || name.endsWith(".gif");
        });
        if (files == null) return new File[0];
        Arrays.sort(files, Comparator.comparing(File::getName));
        return files;
    }

    private static Decoded decode(File file) {
        try {
            BufferedImage source = ImageIO.read(file);
            if (source == null) return null;
            int width = source.getWidth();
            int height = source.getHeight();
            float scale = Math.min(1.0F, (float) MAX_SIDE / Math.max(width, height));
            int targetWidth = Math.max(1, Math.round(width * scale));
            int targetHeight = Math.max(1, Math.round(height * scale));

            BufferedImage scaled = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = scaled.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
            graphics.dispose();

            int[] argb = scaled.getRGB(0, 0, targetWidth, targetHeight, null, 0, targetWidth);
            return new Decoded(file.getName(), targetWidth, targetHeight, argb);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void applyPendingUploads() {
        List<Decoded> batch = null;
        List<Decoded> next;
        while ((next = pendingUploads.poll()) != null) {
            batch = next;
        }
        if (batch == null) return;

        clearImages();
        for (Decoded decoded : batch) {
            try {
                NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, decoded.width(), decoded.height(), false);
                for (int y = 0; y < decoded.height(); y++) {
                    for (int x = 0; x < decoded.width(); x++) {
                        nativeImage.setColorArgb(x, y, decoded.argb()[y * decoded.width() + x]);
                    }
                }
                NativeImageBackedTexture texture = new NativeImageBackedTexture(
                        () -> "client:sky_images/" + decoded.name(), nativeImage);
                texture.upload();
                float seed = (decoded.name().hashCode() & 0xFFFF) / 65535.0F;
                images.add(new SkyImage(decoded.name(), texture, (float) decoded.width() / decoded.height(), seed));
            } catch (Exception ignored) {
            }
        }
    }

    private void clearImages() {
        for (SkyImage image : images) {
            try {
                image.texture.close();
            } catch (Exception ignored) {
            }
        }
        images.clear();
    }

    private void ensureBuffers() {
        if (vertexBuffer != null) return;
        int vertexBytes = MAX_IMAGES * VERTICES_PER_IMAGE * VERTEX_SIZE;
        vertexData = MemoryUtil.memAlloc(vertexBytes);
        uniformData = MemoryUtil.memAlloc(16);
        vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:sky_images_vertices",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                vertexBytes
        );
        uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:sky_images_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                16
        );
    }


    public void render() {
        if (!isActive()) return;
        Ambience module = Ambience.get();

        checkFolder();
        applyPendingUploads();
        if (images.isEmpty()) return;

        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachmentView() == null) return;

        ensureBuffers();

        float time = (System.currentTimeMillis() - startTime) / 1000.0F * module.skySpeed.getValue();
        float sizeSetting = module.skyImageSize.getValue();
        float melt = module.skyImageMelt.getValue();
        float alpha = module.skyIntensity.getValue();

        vertexData.clear();
        int count = images.size();
        float golden = (float) (Math.PI * (3.0 - Math.sqrt(5.0)));
        for (int i = 0; i < count; i++) {
            SkyImage image = images.get(i);
            float seed = image.seed;

            float azimuth = i * golden * 2.0F + seed * 6.2831F + time * 0.035F * (0.6F + seed);
            float elevation = (float) Math.toRadians(18.0 + 42.0 * fractHash(seed * 91.7F + i)
                    + 7.0 * Math.sin(time * 0.21F + seed * 12.0F));
            Vector3f dir = new Vector3f(
                    (float) (Math.cos(elevation) * Math.cos(azimuth)),
                    (float) Math.sin(elevation),
                    (float) (Math.cos(elevation) * Math.sin(azimuth))
            );

            float angularHeight = (float) Math.toRadians(24.0 * sizeSetting * (0.8 + 0.4 * seed));
            float halfHeight = (float) Math.tan(angularHeight * 0.5F) * SKY_RADIUS;
            float halfWidth = halfHeight * image.aspect;

            Vector3f center = new Vector3f(dir).mul(SKY_RADIUS);
            Vector3f right = new Vector3f(0.0F, 1.0F, 0.0F).cross(dir).normalize();
            Vector3f up = new Vector3f(dir).cross(right).normalize();

            float roll = (float) Math.toRadians(8.0 * Math.sin(time * 0.3F + seed * 10.0F));
            Vector3f rotatedRight = new Vector3f(right).mul((float) Math.cos(roll)).add(new Vector3f(up).mul((float) Math.sin(roll)));
            Vector3f rotatedUp = new Vector3f(up).mul((float) Math.cos(roll)).sub(new Vector3f(right).mul((float) Math.sin(roll)));
            rotatedRight.mul(halfWidth);
            rotatedUp.mul(halfHeight);

            Vector3f top = new Vector3f(center).add(rotatedUp);
            Vector3f bottom = new Vector3f(center).sub(new Vector3f(rotatedUp).mul(1.0F + 2.0F * DRIP_EXTRA));
            Vector3f topLeft = new Vector3f(top).sub(rotatedRight);
            Vector3f topRight = new Vector3f(top).add(rotatedRight);
            Vector3f bottomLeft = new Vector3f(bottom).sub(rotatedRight);
            Vector3f bottomRight = new Vector3f(bottom).add(rotatedRight);

            int seedByte = (int) (seed * 255.0F);
            int meltByte = (int) (Math.max(0.0F, Math.min(1.0F, melt)) * 255.0F);
            int alphaByte = (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
            float vBottom = 1.0F + DRIP_EXTRA;

            putVertex(topLeft, 0.0F, 0.0F, seedByte, meltByte, alphaByte);
            putVertex(bottomLeft, 0.0F, vBottom, seedByte, meltByte, alphaByte);
            putVertex(bottomRight, 1.0F, vBottom, seedByte, meltByte, alphaByte);
            putVertex(topLeft, 0.0F, 0.0F, seedByte, meltByte, alphaByte);
            putVertex(bottomRight, 1.0F, vBottom, seedByte, meltByte, alphaByte);
            putVertex(topRight, 1.0F, 0.0F, seedByte, meltByte, alphaByte);
        }
        vertexData.flip();

        uniformData.clear();
        uniformData.putFloat(time);
        uniformData.putFloat(0.0F);
        uniformData.putFloat(0.0F);
        uniformData.putFloat(0.0F);
        uniformData.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(vertexBuffer.slice(0, vertexData.remaining()), vertexData);
        encoder.writeToBuffer(uniformBuffer.slice(), uniformData);

        Camera camera = client.gameRenderer.getCamera();
        Matrix4f skyModelView = camera == null
                ? new Matrix4f(RenderSystem.getModelViewMatrix()).m30(0.0f).m31(0.0f).m32(0.0f)
                : new Matrix4f().rotation(camera.getRotation().conjugate(new Quaternionf()));
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(skyModelView, COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "client:sky_images_pass",
                framebuffer.getColorAttachmentView(),
                OptionalInt.empty(),
                framebuffer.getDepthAttachmentView(),
                java.util.OptionalDouble.empty())) {

            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, vertexBuffer);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", transforms);
            renderPass.setUniform("SkyImagesData", uniformBuffer);
            for (int i = 0; i < count; i++) {
                GpuTextureView view = images.get(i).texture.getGlTextureView();
                if (view == null) continue;
                renderPass.bindTexture("Sampler0", view, sampler);
                renderPass.draw(i * VERTICES_PER_IMAGE, VERTICES_PER_IMAGE);
            }
        }
    }

    private void putVertex(Vector3f pos, float u, float v, int r, int g, int a) {
        vertexData.putFloat(pos.x);
        vertexData.putFloat(pos.y);
        vertexData.putFloat(pos.z);
        vertexData.putFloat(u);
        vertexData.putFloat(v);
        vertexData.put((byte) r);
        vertexData.put((byte) g);
        vertexData.put((byte) 0);
        vertexData.put((byte) a);
    }

    private static float fractHash(float x) {
        double s = Math.sin(x * 12.9898) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    public void reload() {
        folderSignature = "";
        lastFolderCheck = 0L;
    }

    public void close() {
        clearImages();
        if (vertexBuffer != null) { vertexBuffer.close(); vertexBuffer = null; }
        if (uniformBuffer != null) { uniformBuffer.close(); uniformBuffer = null; }
        if (vertexData != null) { MemoryUtil.memFree(vertexData); vertexData = null; }
        if (uniformData != null) { MemoryUtil.memFree(uniformData); uniformData = null; }
        folderSignature = "";
    }
}
