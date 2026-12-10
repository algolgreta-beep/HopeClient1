package dev.wtfpolar.gui.gfx;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;

final class GlUtil {
    private GlUtil() {
    }

    static byte[] read(String path) throws IOException {
        try (InputStream in = GlUtil.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing resource: " + path);
            }
            return in.readAllBytes();
        }
    }

    static String readText(String path) throws IOException {
        return new String(read(path), StandardCharsets.UTF_8);
    }

    static int[] loadTexture(String path) throws IOException {
        return decode(read(path), path);
    }

    static int[] loadTexture(byte[] bytes) throws IOException {
        return decode(bytes, "<memory>");
    }

    private static int[] decode(byte[] bytes, String label) throws IOException {
        ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
        try {
            encoded.put(bytes).flip();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer w = stack.mallocInt(1);
                IntBuffer h = stack.mallocInt(1);
                IntBuffer c = stack.mallocInt(1);
                ByteBuffer pixels = STBImage.stbi_load_from_memory(encoded, w, h, c, 4);
                if (pixels == null) {
                    throw new IOException("stb_image failed for " + label + ": " + STBImage.stbi_failure_reason());
                }
                try {
                    int id = GL11.glGenTextures();
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
                    int prevAlign   = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
                    int prevRowLen  = GL11.glGetInteger(GL12.GL_UNPACK_ROW_LENGTH);
                    int prevSkipR   = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_ROWS);
                    int prevSkipP   = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_PIXELS);
                    GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT,   1);
                    GL11.glPixelStorei(GL12.GL_UNPACK_ROW_LENGTH,  0);
                    GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS,   0);
                    GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, 0);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w.get(0), h.get(0), 0,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
                    GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT,   prevAlign);
                    GL11.glPixelStorei(GL12.GL_UNPACK_ROW_LENGTH,  prevRowLen);
                    GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS,   prevSkipR);
                    GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, prevSkipP);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                    return new int[]{id, w.get(0), h.get(0)};
                } finally {
                    STBImage.stbi_image_free(pixels);
                }
            }
        } finally {
            MemoryUtil.memFree(encoded);
        }
    }
}
