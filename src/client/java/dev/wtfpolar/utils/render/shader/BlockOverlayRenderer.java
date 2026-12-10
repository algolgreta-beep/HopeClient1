/*
 * Decompiled with CFR.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.buffers.GpuBuffer
 *  com.mojang.blaze3d.pipeline.BlendFunction
 *  com.mojang.blaze3d.pipeline.RenderPipeline
 *  com.mojang.blaze3d.pipeline.RenderPipeline$Snippet
 *  com.mojang.blaze3d.platform.DepthTestFunction
 *  com.mojang.blaze3d.systems.CommandEncoder
 *  com.mojang.blaze3d.systems.RenderPass
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.blaze3d.vertex.VertexFormat
 *  com.mojang.blaze3d.vertex.VertexFormat$DrawMode
 *  com.mojang.blaze3d.vertex.VertexFormatElement
 *  net.minecraft.client.MinecraftClient
 *  net.minecraft.client.gl.Framebuffer
 *  net.minecraft.client.gl.RenderPipelines
 *  net.minecraft.client.gl.UniformType
 *  net.minecraft.util.Identifier
 *  net.minecraft.util.math.Box
 *  net.minecraft.util.math.Vec3d
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.lwjgl.system.MemoryUtil
 */
package dev.wtfpolar.utils.render.shader;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;

public class BlockOverlayRenderer {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final int UNIFORM_SIZE = 128;
    private static final int WATER_DATA_SIZE = 80;
    private static final int MAX_VERTICES = 16384;
    private static final int VERTEX_SIZE = 24;
    private static final int VERTEX_STRIDE = 5;
    private static final float[] vertices = new float[81920];
    private static int vertexCount;
    private static RenderPipeline pipeline;
    private static GpuBuffer uniformBuffer;
    private static GpuBuffer waterDataBuffer;
    private static GpuBuffer vertexBuffer;
    private static final Matrix4f projectionMatrix;
    private static final Matrix4f viewMatrix;
    private static final Matrix4f combinedMatrix;
    private static final Matrix4f identityMatrix;
    private static boolean disabledAfterError;

    public static void init() {
        if (pipeline != null) {
            return;
        }
        try {
            VertexFormat format = VertexFormat.builder().add("inPosition", VertexFormatElement.POSITION).add("inColor", VertexFormatElement.COLOR).add("inUV", VertexFormatElement.UV).build();
            pipeline = RenderPipelines.register((RenderPipeline)RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[0]).withLocation(Identifier.of((String)"releon", (String)"pipeline/world/block_overlay")).withVertexShader(Identifier.of((String)"mre", (String)"core/block_overlay")).withFragmentShader(Identifier.of((String)"mre", (String)"core/block_overlay")).withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES).withUniform("Uniforms", UniformType.UNIFORM_BUFFER).withUniform("BlockOverlayData", UniformType.UNIFORM_BUFFER).withBlend(BlendFunction.TRANSLUCENT).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).build());
            uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockOverlayShader3D Uniforms", 136, 128L);
            waterDataBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockOverlayShader3D Data", 136, 80L);
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockOverlayShader3D Vertices", 40, 393216L);
        }
        catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    public static void setMatrices(Matrix4f projection, Matrix4f view) {
        projectionMatrix.set((Matrix4fc)projection);
        viewMatrix.set((Matrix4fc)view);
    }

    public static void begin() {
        if (disabledAfterError) {
            return;
        }
        if (pipeline == null) {
            BlockOverlayRenderer.init();
        }
        vertexCount = 0;
    }

    public static void box(Box box) {
        float x1 = (float)box.minX;
        float y1 = (float)box.minY;
        float z1 = (float)box.minZ;
        float x2 = (float)box.maxX;
        float y2 = (float)box.maxY;
        float z2 = (float)box.maxZ;
        Vec3d cam = BlockOverlayRenderer.mc.gameRenderer.getCamera().getCameraPos();
        float rx1 = (float)((double)x1 - cam.x);
        float ry1 = (float)((double)y1 - cam.y);
        float rz1 = (float)((double)z1 - cam.z);
        float rx2 = (float)((double)x2 - cam.x);
        float ry2 = (float)((double)y2 - cam.y);
        float rz2 = (float)((double)z2 - cam.z);
        BlockOverlayRenderer.quad(rx1, ry1, rz1, rx2, ry1, rz1, rx2, ry1, rz2, rx1, ry1, rz2);
        BlockOverlayRenderer.quad(rx1, ry2, rz1, rx1, ry2, rz2, rx2, ry2, rz2, rx2, ry2, rz1);
        BlockOverlayRenderer.quad(rx1, ry1, rz1, rx1, ry2, rz1, rx2, ry2, rz1, rx2, ry1, rz1);
        BlockOverlayRenderer.quad(rx1, ry1, rz2, rx2, ry1, rz2, rx2, ry2, rz2, rx1, ry2, rz2);
        BlockOverlayRenderer.quad(rx1, ry1, rz1, rx1, ry1, rz2, rx1, ry2, rz2, rx1, ry2, rz1);
        BlockOverlayRenderer.quad(rx2, ry1, rz1, rx2, ry2, rz1, rx2, ry2, rz2, rx2, ry1, rz2);
    }

    private static void quad(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4) {
        BlockOverlayRenderer.addVertex(x1, y1, z1, 0.0f, 0.0f);
        BlockOverlayRenderer.addVertex(x2, y2, z2, 1.0f, 0.0f);
        BlockOverlayRenderer.addVertex(x3, y3, z3, 1.0f, 1.0f);
        BlockOverlayRenderer.addVertex(x1, y1, z1, 0.0f, 0.0f);
        BlockOverlayRenderer.addVertex(x3, y3, z3, 1.0f, 1.0f);
        BlockOverlayRenderer.addVertex(x4, y4, z4, 0.0f, 1.0f);
    }

    private static void addVertex(float x2, float y2, float z2, float u2, float v2) {
        if (!(vertexCount < 16384 && Float.isFinite(x2) && Float.isFinite(y2) && Float.isFinite(z2) && Float.isFinite(u2) && Float.isFinite(v2))) {
            return;
        }
        int offset = vertexCount++ * 5;
        BlockOverlayRenderer.vertices[offset] = x2;
        BlockOverlayRenderer.vertices[offset + 1] = y2;
        BlockOverlayRenderer.vertices[offset + 2] = z2;
        BlockOverlayRenderer.vertices[offset + 3] = u2;
        BlockOverlayRenderer.vertices[offset + 4] = v2;
    }

    public static void end(int color, float alpha, float time, float scale) {
        BlockOverlayRenderer.end(color, 0xFFFFFF, alpha, time, scale);
    }

    public static void end(int color, int patternColor, float alpha, float time, float scale) {
        BlockOverlayRenderer.end(color, patternColor, alpha, time, scale, 1.0f);
    }

    public static void end(int color, int patternColor, float alpha, float time, float scale, float intensity) {
        BlockOverlayRenderer.end(color, patternColor, alpha, time, scale, intensity, 0);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void end(int color, int patternColor, float alpha, float time, float scale, float intensity, int mode) {
        if (disabledAfterError) {
            return;
        }
        if (pipeline == null || vertexCount == 0 || uniformBuffer == null || waterDataBuffer == null || vertexBuffer == null) {
            return;
        }
        if (!(Float.isFinite(alpha) && Float.isFinite(time) && Float.isFinite(scale) && Float.isFinite(intensity))) {
            vertexCount = 0;
            return;
        }
        alpha = Math.clamp(alpha, 0.0f, 1.0f);
        scale = Math.clamp(scale, 0.05f, 4.0f);
        intensity = Math.clamp(intensity, 0.2f, 2.5f);
        int count = Math.min(vertexCount, 16384);
        Matrix4f combined = combinedMatrix.set((Matrix4fc)projectionMatrix).mul((Matrix4fc)viewMatrix);
        if (!BlockOverlayRenderer.isFiniteMatrix(combined)) {
            vertexCount = 0;
            return;
        }
        ByteBuffer uniformData = MemoryUtil.memAlloc((int)128);
        BlockOverlayRenderer.putMatrix(uniformData, combined);
        BlockOverlayRenderer.putMatrix(uniformData, identityMatrix);
        uniformData.flip();
        ByteBuffer waterData = MemoryUtil.memAlloc((int)80);
        float baseRed = (float)(color >> 16 & 0xFF) / 255.0f;
        float baseGreen = (float)(color >> 8 & 0xFF) / 255.0f;
        float baseBlue = (float)(color & 0xFF) / 255.0f;
        float highlightRed = (float)(patternColor >> 16 & 0xFF) / 255.0f;
        float highlightGreen = (float)(patternColor >> 8 & 0xFF) / 255.0f;
        float highlightBlue = (float)(patternColor & 0xFF) / 255.0f;
        waterData.putFloat(baseRed).putFloat(baseGreen).putFloat(baseBlue).putFloat(alpha);
        waterData.putFloat(highlightRed).putFloat(highlightGreen).putFloat(highlightBlue).putFloat(1.0f);
        waterData.putFloat(time);
        waterData.putFloat(scale);
        waterData.putFloat(intensity);
        waterData.putFloat(Math.clamp((long)mode, 0, 3));
        waterData.flip();
        ByteBuffer vertexData = MemoryUtil.memAlloc((int)(count * 24));
        for (int i2 = 0; i2 < count; ++i2) {
            int offset = i2 * 5;
            vertexData.putFloat(vertices[offset]).putFloat(vertices[offset + 1]).putFloat(vertices[offset + 2]);
            vertexData.putInt(-1);
            vertexData.putFloat(vertices[offset + 3]).putFloat(vertices[offset + 4]);
        }
        vertexData.flip();
        try {
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.writeToBuffer(uniformBuffer.slice(), uniformData);
            encoder.writeToBuffer(waterDataBuffer.slice(), waterData);
            encoder.writeToBuffer(vertexBuffer.slice(), vertexData);
            Framebuffer framebuffer = mc.getFramebuffer();
            if (framebuffer == null || framebuffer.getColorAttachmentView() == null || framebuffer.getDepthAttachmentView() == null) {
                vertexCount = 0;
                return;
            }
            try (RenderPass pass = encoder.createRenderPass(() -> "BlockOverlayShader3D", framebuffer.getColorAttachmentView(), OptionalInt.empty(), framebuffer.getDepthAttachmentView(), OptionalDouble.empty());){
                pass.setPipeline(pipeline);
                pass.setUniform("Uniforms", uniformBuffer);
                pass.setUniform("BlockOverlayData", waterDataBuffer);
                pass.setVertexBuffer(0, vertexBuffer);
                pass.draw(0, count);
            }
        }
        catch (Throwable ignored) {
            disabledAfterError = true;
        }
        finally {
            MemoryUtil.memFree((Buffer)uniformData);
            MemoryUtil.memFree((Buffer)waterData);
            MemoryUtil.memFree((Buffer)vertexData);
        }
        vertexCount = 0;
    }

    private static boolean isFiniteMatrix(Matrix4f m2) {
        return Float.isFinite(m2.m00()) && Float.isFinite(m2.m01()) && Float.isFinite(m2.m02()) && Float.isFinite(m2.m03()) && Float.isFinite(m2.m10()) && Float.isFinite(m2.m11()) && Float.isFinite(m2.m12()) && Float.isFinite(m2.m13()) && Float.isFinite(m2.m20()) && Float.isFinite(m2.m21()) && Float.isFinite(m2.m22()) && Float.isFinite(m2.m23()) && Float.isFinite(m2.m30()) && Float.isFinite(m2.m31()) && Float.isFinite(m2.m32()) && Float.isFinite(m2.m33());
    }

    public static void reload() {
        pipeline = null;
        disabledAfterError = false;
    }

    private static void putMatrix(ByteBuffer buffer, Matrix4f matrix) {
        buffer.putFloat(matrix.m00()).putFloat(matrix.m01()).putFloat(matrix.m02()).putFloat(matrix.m03());
        buffer.putFloat(matrix.m10()).putFloat(matrix.m11()).putFloat(matrix.m12()).putFloat(matrix.m13());
        buffer.putFloat(matrix.m20()).putFloat(matrix.m21()).putFloat(matrix.m22()).putFloat(matrix.m23());
        buffer.putFloat(matrix.m30()).putFloat(matrix.m31()).putFloat(matrix.m32()).putFloat(matrix.m33());
    }

    static {
        projectionMatrix = new Matrix4f();
        viewMatrix = new Matrix4f();
        combinedMatrix = new Matrix4f();
        identityMatrix = new Matrix4f();
    }
}
