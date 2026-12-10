package dev.wtfpolar.utils.render.shader;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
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
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;

public final class BlockGlowRenderer {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final int MATRIX_UNIFORM_SIZE = 64;
    private static final int DATA_UNIFORM_SIZE = 96;
    private static final int VERTEX_SIZE = 24;
    private static final int MAX_LINE_VERTICES = 12288;
    private static final int MAX_FACE_VERTICES = 6144;
    private static final float SIDE_EPSILON = 1.0E-4f;
    private static final BlendFunction PREMULTIPLIED = new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA);
    private static final Matrix4f COMBINED = new Matrix4f();
    private static final float[] SIDE = new float[3];
    private static RenderPipeline linePipeline;
    private static RenderPipeline facePipeline;
    private static GpuBuffer matrixBuffer;
    private static GpuBuffer dataBuffer;
    private static GpuBuffer lineVertexBuffer;
    private static GpuBuffer faceVertexBuffer;
    private static ByteBuffer lineVertices;
    private static ByteBuffer faceVertices;
    private static boolean disabledAfterError;
    private static Vec3d cameraPos;
    private static float ribbonHalfWidth;

    private BlockGlowRenderer() {
    }

    private static boolean init() {
        if (linePipeline != null && facePipeline != null) {
            return true;
        }
        try {
            VertexFormat format = VertexFormat.builder().add("inPosition", VertexFormatElement.POSITION).add("inColor", VertexFormatElement.COLOR).add("inUV", VertexFormatElement.UV).build();
            Identifier shader = Identifier.of("mre", "core/block_glow");
            linePipeline = RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[0]).withLocation(Identifier.of("apple", "pipeline/world/block_glow_lines")).withVertexShader(shader).withFragmentShader(shader).withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES).withUniform("Uniforms", UniformType.UNIFORM_BUFFER).withUniform("BlockGlowData", UniformType.UNIFORM_BUFFER).withBlend(PREMULTIPLIED).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).build();
            facePipeline = RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[0]).withLocation(Identifier.of("apple", "pipeline/world/block_glow_faces")).withVertexShader(shader).withFragmentShader(shader).withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES).withUniform("Uniforms", UniformType.UNIFORM_BUFFER).withUniform("BlockGlowData", UniformType.UNIFORM_BUFFER).withBlend(PREMULTIPLIED).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false).withCull(false).build();
            if (matrixBuffer == null) {
                matrixBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockGlow3D Matrices", 136, 64L);
            }
            if (dataBuffer == null) {
                dataBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockGlow3D Data", 136, 96L);
            }
            if (lineVertexBuffer == null) {
                lineVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockGlow3D Line Vertices", 40, 294912L);
            }
            if (faceVertexBuffer == null) {
                faceVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "BlockGlow3D Face Vertices", 40, 147456L);
            }
            if (lineVertices == null) {
                lineVertices = MemoryUtil.memAlloc((int)294912);
            }
            if (faceVertices == null) {
                faceVertices = MemoryUtil.memAlloc((int)147456);
            }
            return true;
        }
        catch (Throwable throwable) {
            BlockGlowRenderer.fail(throwable);
            return false;
        }
    }

    private static boolean ready() {
        return !disabledAfterError && linePipeline != null && facePipeline != null && lineVertices != null && faceVertices != null && matrixBuffer != null && dataBuffer != null && lineVertexBuffer != null && faceVertexBuffer != null;
    }

    public static void begin(float halfWidth) {
        if (disabledAfterError || !BlockGlowRenderer.init()) {
            return;
        }
        lineVertices.clear();
        faceVertices.clear();
        cameraPos = BlockGlowRenderer.MC.gameRenderer.getCamera().getCameraPos();
        ribbonHalfWidth = Math.clamp(Float.isFinite(halfWidth) ? halfWidth : 0.3f, 0.02f, 2.0f);
    }

    public static void edge(double x1, double y1, double z1, double x2, double y2, double z2, float alpha) {
        if (!BlockGlowRenderer.ready() || lineVertices.remaining() < 144) {
            return;
        }
        float ax2 = (float)(x1 - BlockGlowRenderer.cameraPos.x);
        float ay2 = (float)(y1 - BlockGlowRenderer.cameraPos.y);
        float az2 = (float)(z1 - BlockGlowRenderer.cameraPos.z);
        float bx2 = (float)(x2 - BlockGlowRenderer.cameraPos.x);
        float by2 = (float)(y2 - BlockGlowRenderer.cameraPos.y);
        float bz2 = (float)(z2 - BlockGlowRenderer.cameraPos.z);
        if (!BlockGlowRenderer.isFinite(ax2, ay2, az2) || !BlockGlowRenderer.isFinite(bx2, by2, bz2)) {
            return;
        }
        float dx2 = bx2 - ax2;
        float dy2 = by2 - ay2;
        float dz2 = bz2 - az2;
        float length = (float)Math.sqrt(dx2 * dx2 + dy2 * dy2 + dz2 * dz2);
        if (length < 1.0E-5f) {
            return;
        }
        float width = ribbonHalfWidth;
        BlockGlowRenderer.side(dx2 /= length, dy2 /= length, dz2 /= length, (ax2 + bx2) * 0.5f, (ay2 + by2) * 0.5f, (az2 + bz2) * 0.5f, SIDE);
        float overlap = Math.min(width * 0.5f, 0.12f);
        float sx = ax2 - dx2 * overlap;
        float sy = ay2 - dy2 * overlap;
        float sz = az2 - dz2 * overlap;
        float ex2 = bx2 + dx2 * overlap;
        float ey2 = by2 + dy2 * overlap;
        float ez2 = bz2 + dz2 * overlap;
        float far = length + overlap;
        ByteBuffer buffer = lineVertices;
        BlockGlowRenderer.putVertex(buffer, sx - SIDE[0] * width, sy - SIDE[1] * width, sz - SIDE[2] * width, false, false, alpha, -overlap, far);
        BlockGlowRenderer.putVertex(buffer, sx + SIDE[0] * width, sy + SIDE[1] * width, sz + SIDE[2] * width, true, false, alpha, -overlap, far);
        BlockGlowRenderer.putVertex(buffer, ex2 + SIDE[0] * width, ey2 + SIDE[1] * width, ez2 + SIDE[2] * width, true, false, alpha, far, -overlap);
        BlockGlowRenderer.putVertex(buffer, sx - SIDE[0] * width, sy - SIDE[1] * width, sz - SIDE[2] * width, false, false, alpha, -overlap, far);
        BlockGlowRenderer.putVertex(buffer, ex2 + SIDE[0] * width, ey2 + SIDE[1] * width, ez2 + SIDE[2] * width, true, false, alpha, far, -overlap);
        BlockGlowRenderer.putVertex(buffer, ex2 - SIDE[0] * width, ey2 - SIDE[1] * width, ez2 - SIDE[2] * width, false, false, alpha, far, -overlap);
    }

    public static void fill(Box box, float alpha) {
        if (!BlockGlowRenderer.ready() || box == null || faceVertices.remaining() < 864) {
            return;
        }
        float x1 = (float)(box.minX - BlockGlowRenderer.cameraPos.x);
        float y1 = (float)(box.minY - BlockGlowRenderer.cameraPos.y);
        float z1 = (float)(box.minZ - BlockGlowRenderer.cameraPos.z);
        float x2 = (float)(box.maxX - BlockGlowRenderer.cameraPos.x);
        float y2 = (float)(box.maxY - BlockGlowRenderer.cameraPos.y);
        float z2 = (float)(box.maxZ - BlockGlowRenderer.cameraPos.z);
        if (!BlockGlowRenderer.isFinite(x1, y1, z1) || !BlockGlowRenderer.isFinite(x2, y2, z2)) {
            return;
        }
        BlockGlowRenderer.quad(x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, alpha);
        BlockGlowRenderer.quad(x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, alpha);
        BlockGlowRenderer.quad(x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, alpha);
        BlockGlowRenderer.quad(x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, alpha);
        BlockGlowRenderer.quad(x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, alpha);
        BlockGlowRenderer.quad(x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, alpha);
    }

    public static void end(BlockGlowParameters style, Box envelope, Matrix4fc projection, Matrix4fc view) {
        if (!BlockGlowRenderer.ready() || style == null || envelope == null || projection == null || view == null) {
            return;
        }
        int lineCount = lineVertices.position() / 24;
        int faceCount = faceVertices.position() / 24;
        if (lineCount == 0 && faceCount == 0) {
            return;
        }
        Matrix4f combined = COMBINED.set(projection).mul(view);
        if (!combined.isFinite()) {
            lineVertices.clear();
            faceVertices.clear();
            return;
        }
        ByteBuffer matrixData = MemoryUtil.memAlloc((int)64);
        ByteBuffer data = MemoryUtil.memAlloc((int)96);
        try {
            combined.get(matrixData);
            matrixData.position(0).limit(64);
            BlockGlowRenderer.putColor(data, style.coreColor(), style.coreStrength());
            BlockGlowRenderer.putColor(data, style.glowColor(), style.glowStrength());
            data.putFloat(ribbonHalfWidth).putFloat(BlockGlowRenderer.safe(style.coreSigma(), 0.03f)).putFloat(BlockGlowRenderer.safe(style.glowSigma(), 0.12f)).putFloat(BlockGlowRenderer.safe(style.time(), 0.0f));
            data.putFloat(BlockGlowRenderer.safe(style.sweep(), 0.0f)).putFloat(BlockGlowRenderer.safe(style.sweepSpeed(), 1.0f)).putFloat(BlockGlowRenderer.safe(style.pulse(), 0.0f)).putFloat(BlockGlowRenderer.safe(style.fillAlpha(), 0.0f));
            data.putFloat((float)(envelope.minX - BlockGlowRenderer.cameraPos.x)).putFloat((float)(envelope.minY - BlockGlowRenderer.cameraPos.y)).putFloat((float)(envelope.minZ - BlockGlowRenderer.cameraPos.z)).putFloat(0.0f);
            data.putFloat((float)envelope.getLengthX()).putFloat((float)envelope.getLengthY()).putFloat((float)envelope.getLengthZ()).putFloat(0.0f);
            data.flip();
            lineVertices.flip();
            faceVertices.flip();
            Framebuffer target = MC.getFramebuffer();
            if (target == null || target.getColorAttachmentView() == null || target.getDepthAttachmentView() == null) {
                return;
            }
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.writeToBuffer(matrixBuffer.slice(), matrixData);
            encoder.writeToBuffer(dataBuffer.slice(), data);
            if (faceCount > 0) {
                encoder.writeToBuffer(faceVertexBuffer.slice(), faceVertices);
                BlockGlowRenderer.draw(encoder, target, facePipeline, faceVertexBuffer, faceCount, "BlockGlow3D faces");
            }
            if (lineCount > 0) {
                encoder.writeToBuffer(lineVertexBuffer.slice(), lineVertices);
                BlockGlowRenderer.draw(encoder, target, linePipeline, lineVertexBuffer, lineCount, "BlockGlow3D lines");
            }
        }
        catch (Throwable throwable) {
            BlockGlowRenderer.fail(throwable);
        }
        finally {
            MemoryUtil.memFree((Buffer)matrixData);
            MemoryUtil.memFree((Buffer)data);
            lineVertices.clear();
            faceVertices.clear();
        }
    }

    public static void reload() {
        linePipeline = null;
        facePipeline = null;
        disabledAfterError = false;
    }

    private static void draw(CommandEncoder encoder, Framebuffer target, RenderPipeline pipeline, GpuBuffer vertices, int count, String name) {
        try (RenderPass pass = encoder.createRenderPass(() -> name, target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty());){
            pass.setPipeline(pipeline);
            pass.setUniform("Uniforms", matrixBuffer);
            pass.setUniform("BlockGlowData", dataBuffer);
            pass.setVertexBuffer(0, vertices);
            pass.draw(0, count);
        }
    }

    private static void quad(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, float alpha) {
        ByteBuffer buffer = faceVertices;
        BlockGlowRenderer.putVertex(buffer, x1, y1, z1, false, true, alpha, 0.0f, 0.0f);
        BlockGlowRenderer.putVertex(buffer, x2, y2, z2, false, true, alpha, 1.0f, 0.0f);
        BlockGlowRenderer.putVertex(buffer, x3, y3, z3, false, true, alpha, 1.0f, 1.0f);
        BlockGlowRenderer.putVertex(buffer, x1, y1, z1, false, true, alpha, 0.0f, 0.0f);
        BlockGlowRenderer.putVertex(buffer, x3, y3, z3, false, true, alpha, 1.0f, 1.0f);
        BlockGlowRenderer.putVertex(buffer, x4, y4, z4, false, true, alpha, 0.0f, 1.0f);
    }

    private static void side(float dx2, float dy2, float dz2, float px2, float py2, float pz2, float[] out) {
        float sx = dy2 * pz2 - dz2 * py2;
        float sy = dz2 * px2 - dx2 * pz2;
        float sz = dx2 * py2 - dy2 * px2;
        float length = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (length < 1.0E-4f) {
            if (Math.abs(dy2) < 0.9f) {
                sx = -dz2;
                sy = 0.0f;
                sz = dx2;
            } else {
                sx = 0.0f;
                sy = dz2;
                sz = -dy2;
            }
            length = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (length < 1.0E-4f) {
                out[0] = 1.0f;
                out[1] = 0.0f;
                out[2] = 0.0f;
                return;
            }
        }
        out[0] = sx / length;
        out[1] = sy / length;
        out[2] = sz / length;
    }

    private static void putVertex(ByteBuffer buffer, float x2, float y2, float z2, boolean side, boolean face, float alpha, float u2, float v2) {
        buffer.putFloat(x2).putFloat(y2).putFloat(z2);
        buffer.put(side ? (byte)-1 : 0).put((byte)0).put(face ? (byte)-1 : 0).put((byte)Math.round(Math.clamp(Float.isFinite(alpha) ? alpha : 0.0f, 0.0f, 1.0f) * 255.0f));
        buffer.putFloat(u2).putFloat(v2);
    }

    private static void putColor(ByteBuffer buffer, int color, float strength) {
        buffer.putFloat((float)(color >> 16 & 0xFF) / 255.0f).putFloat((float)(color >> 8 & 0xFF) / 255.0f).putFloat((float)(color & 0xFF) / 255.0f).putFloat(Math.clamp(BlockGlowRenderer.safe(strength, 1.0f), 0.0f, 4.0f));
    }

    private static float safe(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    private static boolean isFinite(float x2, float y2, float z2) {
        return Float.isFinite(x2) && Float.isFinite(y2) && Float.isFinite(z2);
    }

    private static void fail(Throwable throwable) {
        if (!disabledAfterError) {
            disabledAfterError = true;
            throwable.printStackTrace();
        }
    }

    static {
        cameraPos = Vec3d.ZERO;
        ribbonHalfWidth = 0.3f;
    }

    public record BlockGlowParameters(int coreColor, int glowColor, float coreStrength, float glowStrength, float coreSigma, float glowSigma, float time, float sweep, float sweepSpeed, float pulse, float fillAlpha) {
    }
}

