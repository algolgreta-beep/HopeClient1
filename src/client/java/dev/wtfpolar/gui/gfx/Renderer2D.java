package dev.wtfpolar.gui.gfx;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.FloatBuffer;

public final class Renderer2D {

    public static final float CAP_HALF = 0.352f;

    private static final int RECT_STRIDE = 17;
    private static final int TEXT_STRIDE = 9;

    private static final class Batch {
        final ShaderProgram prog;
        final int vao;
        final int vbo;
        final int stride;
        final int texture;
        final float pxRange;
        FloatBuffer buf;
        int verts;

        Batch(ShaderProgram prog, int stride, int texture, float pxRange, int[] attribSizes) {
            this.prog = prog;
            this.stride = stride;
            this.texture = texture;
            this.pxRange = pxRange;
            this.vao = GL30.glGenVertexArrays();
            this.vbo = GL15.glGenBuffers();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            int offset = 0;
            for (int i = 0; i < attribSizes.length; i++) {
                GL20.glEnableVertexAttribArray(i);
                GL20.glVertexAttribPointer(i, attribSizes[i], GL11.GL_FLOAT, false, stride * 4, (long) offset * 4L);
                offset += attribSizes[i];
            }
            this.buf = MemoryUtil.memAllocFloat(stride * 6 * 512);
        }

        void ensure(int floats) {
            if (buf.remaining() < floats) {
                int cap = Math.max(buf.capacity() * 2, buf.position() + floats);
                FloatBuffer bigger = MemoryUtil.memAllocFloat(cap);
                buf.flip();
                bigger.put(buf);
                MemoryUtil.memFree(buf);
                buf = bigger;
            }
        }
    }

    private final GlState state = new GlState();
    private final FontAtlas msdfFont;
    private final FontAtlas sdfFont;
    private final FontAtlas uiMedium;
    private final FontAtlas uiSemibold;
    private final IconAtlas icons;
    private final GlyphAtlas catIcons;
    private final Batch rectB;
    private final Batch msdfB;
    private final Batch sdfB;
    private final Batch uiMedB;
    private final Batch uiSemiB;
    private final Batch iconB;
    private final Batch catB;
    private final Batch texB;
    private final ShaderProgram texProg;
    private final java.util.Map<Integer, Batch> imageBatches = new java.util.HashMap<>();

    public boolean useMsdf = true;
    public float alpha = 1f;

    private final float[] tf = new float[3];
    private final float[][] tfStack = new float[16][3];
    private int tfDepth;
    private float baseScale = 1f;
    private float baseOffX;
    private float baseOffY;

    private int fbW;
    private int fbH;
    private final float[] proj = new float[16];

    private final int[][] clips = new int[8][4];
    private int clipDepth;

    private Batch active;

    public Renderer2D() throws IOException {
        state.save();
        try {
            ShaderProgram rectProg = ShaderProgram.create("rect.vsh", "rect.fsh",
                    "Position", "Local", "Params", "Fill", "Border", "Soft");
            ShaderProgram msdfProg = ShaderProgram.create("text.vsh", "msdf.fsh",
                    "Position", "UV0", "Color", "Weight");

            ShaderProgram sdfProg = ShaderProgram.create("text.vsh", "sdf.fsh",
                    "Position", "UV0", "Color", "Weight");
            ShaderProgram sdfAlphaProg = ShaderProgram.create("text.vsh", "sdf_alpha.fsh",
                    "Position", "UV0", "Color", "Weight");
            texProg = ShaderProgram.create("text.vsh", "tex.fsh",
                    "Position", "UV0", "Color", "Weight");

            msdfFont = FontAtlas.load("/assets/client/fonts/sf_regular", true);
            sdfFont = FontAtlas.load("/assets/client/fonts/sf_medium", false);

            uiMedium = FontAtlas.load("/assets/client/fonts/sadnes_inter_medium", true);
            uiSemibold = FontAtlas.load("/assets/client/fonts/sadnes_inter_semibold", true);
            icons = IconAtlas.load("/assets/apple/fonts/sdf_icons");
            catIcons = GlyphAtlas.load("/assets/client/fonts/arbuzicons");

            int[] textAttribs = {2, 2, 4, 1};
            rectB = new Batch(rectProg, RECT_STRIDE, 0, 0f, new int[]{2, 2, 4, 4, 4, 1});
            msdfB = new Batch(msdfProg, TEXT_STRIDE, msdfFont.texture, msdfFont.pxRange, textAttribs);
            sdfB = new Batch(sdfAlphaProg, TEXT_STRIDE, sdfFont.texture, sdfFont.pxRange, textAttribs);
            uiMedB = new Batch(msdfProg, TEXT_STRIDE, uiMedium.texture, uiMedium.pxRange, textAttribs);
            uiSemiB = new Batch(msdfProg, TEXT_STRIDE, uiSemibold.texture, uiSemibold.pxRange, textAttribs);
            iconB = new Batch(sdfProg, TEXT_STRIDE, icons.texture, icons.pxRange, textAttribs);
            catB = new Batch(sdfAlphaProg, TEXT_STRIDE, catIcons.texture, catIcons.pxRange, textAttribs);
            int[] logoTex = GlUtil.loadTexture("/assets/client/textures/menu/logo.png");
            texB = new Batch(texProg, TEXT_STRIDE, logoTex[0], 0f, textAttribs);
        } finally {
            state.restore();
        }
    }

    public void begin(int framebufferW, int framebufferH, float designW, float designH, float uiScale) {
        state.save();
        fbW = framebufferW;
        fbH = framebufferH;
        state.applyOverlayState(fbW, fbH);

        for (int i = 0; i < 16; i++) {
            proj[i] = 0f;
        }
        proj[0] = 2f / fbW;
        proj[5] = -2f / fbH;
        proj[10] = -1f;
        proj[12] = -1f;
        proj[13] = 1f;
        proj[15] = 1f;

        float s = Math.min(fbW / designW, fbH / designH) * uiScale;
        baseScale = s;
        baseOffX = (fbW - designW * s) * 0.5f;
        baseOffY = (fbH - designH * s) * 0.5f;
        tf[0] = s;
        tf[1] = baseOffX;
        tf[2] = baseOffY;
        tfDepth = 0;
        clipDepth = 0;
        alpha = 1f;
        active = null;
    }

    public void setTarget(int fbo) {
        state.targetFbo = fbo;
    }

    public void end() {
        flush();
        state.restore();
    }

    public float baseScale() {
        return baseScale;
    }

    public float baseOffX() {
        return baseOffX;
    }

    public float baseOffY() {
        return baseOffY;
    }

    public void push() {
        tfStack[tfDepth][0] = tf[0];
        tfStack[tfDepth][1] = tf[1];
        tfStack[tfDepth][2] = tf[2];
        tfDepth++;
    }

    public void pop() {
        tfDepth--;
        tf[0] = tfStack[tfDepth][0];
        tf[1] = tfStack[tfDepth][1];
        tf[2] = tfStack[tfDepth][2];
    }

    public void translate(float dx, float dy) {
        tf[1] += dx * tf[0];
        tf[2] += dy * tf[0];
    }

    public void scaleAbout(float cx, float cy, float k) {
        float ns = tf[0] * k;
        tf[1] = tf[1] + cx * tf[0] - cx * ns;
        tf[2] = tf[2] + cy * tf[0] - cy * ns;
        tf[0] = ns;
    }

    public void pushClip(float x, float y, float w, float h) {
        flush();
        int x0 = (int) Math.floor(tf[1] + x * tf[0]);
        int y0 = (int) Math.floor(tf[2] + y * tf[0]);
        int x1 = (int) Math.ceil(tf[1] + (x + w) * tf[0]);
        int y1 = (int) Math.ceil(tf[2] + (y + h) * tf[0]);
        if (clipDepth > 0) {
            int[] p = clips[clipDepth - 1];
            int px0 = p[0];
            int py0 = fbH - (p[1] + p[3]);
            int px1 = p[0] + p[2];
            int py1 = fbH - p[1];
            x0 = Math.max(x0, px0);
            y0 = Math.max(y0, py0);
            x1 = Math.min(x1, px1);
            y1 = Math.min(y1, py1);
        }
        int[] c = clips[clipDepth++];
        c[0] = x0;
        c[1] = fbH - y1;
        c[2] = Math.max(0, x1 - x0);
        c[3] = Math.max(0, y1 - y0);
    }

    public void popClip() {
        flush();
        clipDepth--;
    }

    private void applyClip() {
        if (clipDepth == 0) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        } else {
            int[] c = clips[clipDepth - 1];
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(c[0], c[1], c[2], c[3]);
        }
    }

    private float rcx, rcy, rhw, rhh, rrad, rbw, rsoft;
    private float rfr, rfg, rfb, rfa, rbr, rbg, rbb, rba;

    public void rect(float x, float y, float w, float h, float radius, int fill) {
        emitRect(x, y, w, h, radius, fill, 0f, 0, 0f);
    }

    public void rect(float x, float y, float w, float h, float radius, int fill, float border, int borderColor) {
        emitRect(x, y, w, h, radius, fill, border, borderColor, 0f);
    }

    public void glow(float x, float y, float w, float h, float radius, int color, float soft) {
        emitRect(x, y, w, h, radius, color, 0f, 0, soft);
    }

    public void circle(float cx, float cy, float radius, int color) {
        emitRect(cx - radius, cy - radius, radius * 2f, radius * 2f, radius, color, 0f, 0, 0f);
    }

    private void emitRect(float x, float y, float w, float h, float radius, int fill, float border, int bcol, float soft) {
        float s = tf[0];
        float px = tf[1] + x * s;
        float py = tf[2] + y * s;
        float pw = w * s;
        float ph = h * s;
        rhw = pw * 0.5f;
        rhh = ph * 0.5f;
        rcx = px + rhw;
        rcy = py + rhh;
        rsoft = soft * s;
        rrad = Math.min(radius * s, Math.min(rhw, rhh));
        rbw = border > 0f ? Math.max(1f, border * s) : 0f;
        rfa = ca(fill) * alpha;
        rba = ca(bcol) * alpha;
        if (rfa < 0.002f && (rbw == 0f || rba < 0.002f)) {
            return;
        }
        rfr = cr(fill);
        rfg = cg(fill);
        rfb = cb(fill);
        rbr = cr(bcol);
        rbg = cg(bcol);
        rbb = cb(bcol);

        use(rectB);
        rectB.ensure(RECT_STRIDE * 6);
        float pad = 2f + rsoft;
        float x0 = rcx - rhw - pad;
        float x1 = rcx + rhw + pad;
        float y0 = rcy - rhh - pad;
        float y1 = rcy + rhh + pad;
        rvtx(x0, y0);
        rvtx(x1, y0);
        rvtx(x1, y1);
        rvtx(x0, y0);
        rvtx(x1, y1);
        rvtx(x0, y1);
    }

    private void rvtx(float x, float y) {
        FloatBuffer b = rectB.buf;
        b.put(x).put(y).put(x - rcx).put(y - rcy);
        b.put(rhw).put(rhh).put(rrad).put(rbw);
        b.put(rfr).put(rfg).put(rfb).put(rfa);
        b.put(rbr).put(rbg).put(rbb).put(rba);
        b.put(rsoft);
        rectB.verts++;
    }

    public FontAtlas font() {
        return font(0f);
    }

    public FontAtlas font(float weight) {
        if (!useMsdf) {
            return sdfFont;
        }
        return weight >= 0.04f ? uiSemibold : uiMedium;
    }

    private Batch textBatch(float weight) {
        if (!useMsdf) {
            return sdfB;
        }
        return weight >= 0.04f ? uiSemiB : uiMedB;
    }

    public float textWidth(String s, float size) {
        return textWidth(s, size, 0f);
    }

    public float textWidth(String s, float size, float weight) {
        return font(weight).width(s, size);
    }

    public float text(String s, float x, float cy, float size, int color, float weight) {
        FontAtlas f = font(weight);
        Batch b = textBatch(weight);
        float w = useMsdf ? 0f : weight;
        float cA = ca(color) * alpha;
        if (cA < 0.002f) {
            return f.width(s, size);
        }
        float cR = cr(color);
        float cG = cg(color);
        float cB = cb(color);
        float scale = tf[0];
        float baseline = Math.round(tf[2] + (cy + CAP_HALF * size) * scale);
        float fs = size * scale;
        float pen = x;
        int prev = -1;
        use(b);
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            FontAtlas.Glyph g = f.glyph(cp);
            if (g == null) {
                continue;
            }
            if (prev >= 0) {
                pen += f.kerning(prev, cp) * size;
            }
            if (g.visible) {
                float x0 = tf[1] + (pen + g.l * size) * scale;
                float y0 = baseline + g.t * fs;
                float x1 = x0 + g.w * fs;
                float y1 = y0 + g.h * fs;
                b.ensure(TEXT_STRIDE * 6);
                tvtx(b, x0, y0, g.u0, g.v0, cR, cG, cB, cA, w);
                tvtx(b, x1, y0, g.u1, g.v0, cR, cG, cB, cA, w);
                tvtx(b, x1, y1, g.u1, g.v1, cR, cG, cB, cA, w);
                tvtx(b, x0, y0, g.u0, g.v0, cR, cG, cB, cA, w);
                tvtx(b, x1, y1, g.u1, g.v1, cR, cG, cB, cA, w);
                tvtx(b, x0, y1, g.u0, g.v1, cR, cG, cB, cA, w);
            }
            pen += g.adv * size;
            prev = cp;
        }
        return pen - x;
    }

    public void textRight(String s, float xRight, float cy, float size, int color, float weight) {
        text(s, xRight - textWidth(s, size), cy, size, color, weight);
    }

    public void textCenter(String s, float cx, float cy, float size, int color, float weight) {
        text(s, cx - textWidth(s, size) * 0.5f, cy, size, color, weight);
    }

    public void icon(String name, float cx, float cy, float size, int color, float rotation) {
        float[] uv = icons.uv(name);
        if (uv == null) {
            return;
        }
        float cA = ca(color) * alpha;
        if (cA < 0.002f) {
            return;
        }
        float cR = cr(color);
        float cG = cg(color);
        float cB = cb(color);
        float scale = tf[0];
        float half = icons.cellUnits * size * 0.5f * scale;
        float px = tf[1] + cx * scale;
        float py = tf[2] + cy * scale;
        float cos = (float) Math.cos(rotation);
        float sin = (float) Math.sin(rotation);
        float ax = -half * cos + half * sin;
        float ay = -half * sin - half * cos;
        float bx = half * cos + half * sin;
        float by = half * sin - half * cos;
        float cxr = half * cos - half * sin;
        float cyr = half * sin + half * cos;
        float dx = -half * cos - half * sin;
        float dy = -half * sin + half * cos;

        use(iconB);
        iconB.ensure(TEXT_STRIDE * 6);
        tvtx(iconB, px + ax, py + ay, uv[0], uv[1], cR, cG, cB, cA, 0f);
        tvtx(iconB, px + bx, py + by, uv[2], uv[1], cR, cG, cB, cA, 0f);
        tvtx(iconB, px + cxr, py + cyr, uv[2], uv[3], cR, cG, cB, cA, 0f);
        tvtx(iconB, px + ax, py + ay, uv[0], uv[1], cR, cG, cB, cA, 0f);
        tvtx(iconB, px + cxr, py + cyr, uv[2], uv[3], cR, cG, cB, cA, 0f);
        tvtx(iconB, px + dx, py + dy, uv[0], uv[3], cR, cG, cB, cA, 0f);
    }

    public int uploadImage(byte[] png) {
        if (png == null || png.length == 0) {
            return 0;
        }
        try {
            return GlUtil.loadTexture(png)[0];
        } catch (Throwable throwable) {
            return 0;
        }
    }

    public void releaseImage(int texture) {
        if (texture == 0) return;
        flush();
        Batch batch = imageBatches.remove(texture);
        if (batch != null) {
            if (active == batch) active = null;
            GL30.glDeleteVertexArrays(batch.vao);
            GL15.glDeleteBuffers(batch.vbo);
            MemoryUtil.memFree(batch.buf);
        }
        GL11.glDeleteTextures(texture);
    }

    public void image(int texture, float x, float y, float w, float h) {
        image(texture, x, y, w, h, 0f);
    }

    public void roundImage(int texture, float x, float y, float diameter) {
        image(texture, x, y, diameter, diameter, 1f);
    }

    private void image(int texture, float x, float y, float w, float h, float mask) {
        if (texture == 0) {
            return;
        }
        Batch batch = imageBatches.get(texture);
        if (batch == null) {
            batch = new Batch(texProg, TEXT_STRIDE, texture, 0f, new int[]{2, 2, 4, 1});
            imageBatches.put(texture, batch);
        }
        float scale = tf[0];
        float px0 = tf[1] + x * scale;
        float py0 = tf[2] + y * scale;
        float px1 = tf[1] + (x + w) * scale;
        float py1 = tf[2] + (y + h) * scale;
        float a = alpha;
        use(batch);
        batch.ensure(TEXT_STRIDE * 6);
        tvtx(batch, px0, py0, 0f, 0f, 1f, 1f, 1f, a, mask);
        tvtx(batch, px1, py0, 1f, 0f, 1f, 1f, 1f, a, mask);
        tvtx(batch, px1, py1, 1f, 1f, 1f, 1f, 1f, a, mask);
        tvtx(batch, px0, py0, 0f, 0f, 1f, 1f, 1f, a, mask);
        tvtx(batch, px1, py1, 1f, 1f, 1f, 1f, 1f, a, mask);
        tvtx(batch, px0, py1, 0f, 1f, 1f, 1f, 1f, a, mask);
    }

    public void logo(float x, float y, float w, float h, int color) {
        float cA = ca(color) * alpha;
        if (cA < 0.002f) {
            return;
        }
        float cR = cr(color);
        float cG = cg(color);
        float cB = cb(color);
        float scale = tf[0];
        float px0 = tf[1] + x * scale;
        float py0 = tf[2] + y * scale;
        float px1 = tf[1] + (x + w) * scale;
        float py1 = tf[2] + (y + h) * scale;

        use(texB);
        texB.ensure(TEXT_STRIDE * 6);
        tvtx(texB, px0, py0, 0f, 0f, cR, cG, cB, cA, 0f);
        tvtx(texB, px1, py0, 1f, 0f, cR, cG, cB, cA, 0f);
        tvtx(texB, px1, py1, 1f, 1f, cR, cG, cB, cA, 0f);
        tvtx(texB, px0, py0, 0f, 0f, cR, cG, cB, cA, 0f);
        tvtx(texB, px1, py1, 1f, 1f, cR, cG, cB, cA, 0f);
        tvtx(texB, px0, py1, 0f, 1f, cR, cG, cB, cA, 0f);
    }

    public void catIcon(String glyph, float cx, float cy, float size, int color, float rotation) {
        if (glyph == null || glyph.isEmpty()) {
            return;
        }
        float[] uv = catIcons.uv(glyph.codePointAt(0));
        if (uv == null) {
            return;
        }
        drawIconQuad(catB, uv, catIcons.cellUnits, cx, cy, size, color, rotation);
    }

    private void drawIconQuad(Batch batch, float[] uv, float cellUnits,
                              float cx, float cy, float size, int color, float rotation) {
        float cA = ca(color) * alpha;
        if (cA < 0.002f) {
            return;
        }
        float cR = cr(color);
        float cG = cg(color);
        float cB = cb(color);
        float scale = tf[0];
        float half = cellUnits * size * 0.5f * scale;
        float px = tf[1] + cx * scale;
        float py = tf[2] + cy * scale;
        float cos = (float) Math.cos(rotation);
        float sin = (float) Math.sin(rotation);
        float ax = -half * cos + half * sin;
        float ay = -half * sin - half * cos;
        float bx = half * cos + half * sin;
        float by = half * sin - half * cos;
        float cxr = half * cos - half * sin;
        float cyr = half * sin + half * cos;
        float dx = -half * cos - half * sin;
        float dy = -half * sin + half * cos;

        use(batch);
        batch.ensure(TEXT_STRIDE * 6);
        tvtx(batch, px + ax, py + ay, uv[0], uv[1], cR, cG, cB, cA, 0f);
        tvtx(batch, px + bx, py + by, uv[2], uv[1], cR, cG, cB, cA, 0f);
        tvtx(batch, px + cxr, py + cyr, uv[2], uv[3], cR, cG, cB, cA, 0f);
        tvtx(batch, px + ax, py + ay, uv[0], uv[1], cR, cG, cB, cA, 0f);
        tvtx(batch, px + cxr, py + cyr, uv[2], uv[3], cR, cG, cB, cA, 0f);
        tvtx(batch, px + dx, py + dy, uv[0], uv[3], cR, cG, cB, cA, 0f);
    }

    private static void tvtx(Batch b, float x, float y, float u, float v, float r, float g, float bl, float a, float weight) {
        b.buf.put(x).put(y).put(u).put(v).put(r).put(g).put(bl).put(a).put(weight);
        b.verts++;
    }

    private void use(Batch b) {
        if (active != b) {
            flush();
            active = b;
        }
    }

    private void flush() {
        if (active == null || active.verts == 0) {
            return;
        }
        Batch b = active;
        applyClip();
        GL20.glUseProgram(b.prog.id);
        GL20.glUniformMatrix4fv(b.prog.loc("u_Proj"), false, proj);
        if (b.texture != 0) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, b.texture);
            GL20.glUniform1i(b.prog.loc("u_Atlas"), 0);
            GL20.glUniform1f(b.prog.loc("u_PxRange"), b.pxRange);
        }
        GL30.glBindVertexArray(b.vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, b.vbo);
        b.buf.flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, b.buf, GL15.GL_STREAM_DRAW);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, b.verts);
        b.buf.clear();
        b.verts = 0;
        active = null;
    }

    private static float cr(int c) {
        return ((c >> 16) & 255) / 255f;
    }

    private static float cg(int c) {
        return ((c >> 8) & 255) / 255f;
    }

    private static float cb(int c) {
        return (c & 255) / 255f;
    }

    private static float ca(int c) {
        return ((c >>> 24) & 255) / 255f;
    }
}
