package dev.wtfpolar.gui.gfx;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

public final class ShatterFx {
    private static final float LIFE = 2.1f;

    private static final String VSH = "#version 330 core\n"
            + "layout(location=0) in vec2 aPos; layout(location=1) in vec2 aUv; layout(location=2) in float aAlpha;\n"
            + "uniform vec2 uScreen; out vec2 vUv; out float vAlpha;\n"
            + "void main(){ vUv=aUv; vAlpha=aAlpha; gl_Position=vec4(aPos.x/uScreen.x*2.0-1.0, 1.0-aPos.y/uScreen.y*2.0, 0.0, 1.0); }\n";
    private static final String FSH = "#version 330 core\n"
            + "in vec2 vUv; in float vAlpha; uniform sampler2D uTex; out vec4 frag;\n"
            + "void main(){ frag = texture(uTex, vUv) * vAlpha; }\n";

    private final GlState state = new GlState();
    private int program, vao, vbo, uScreen, uTex;
    private int fbo, tex, texW, texH;
    private boolean broken;

    private final List<Shard> shards = new ArrayList<>();
    private float time = -1f;
    private int screenW, screenH;
    private FloatBuffer verts;

    private static final class Shard {
        float[] lx = new float[3], ly = new float[3], u = new float[3], v = new float[3];
        float x, y, z, vx, vy, vz, rot, vr, flip, vf, radius, delay, lay, layRot;
        boolean resting;
    }

    public boolean active() {
        return time >= 0f && !shards.isEmpty();
    }

    public int beginCapture(int w, int h) {
        if (broken) return -1;
        try {
            ensureTarget(w, h);
            int prev = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
            GL11.glClearColor(0f, 0f, 0f, 0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prev);
            return fbo;
        } catch (RuntimeException e) {
            broken = true;
            return -1;
        }
    }

    public void start(float impactX, float impactY) {
        shards.clear();
        screenW = texW;
        screenH = texH;
        ByteBuffer px = MemoryUtil.memAlloc(texW * texH * 4);
        try {
            int prev = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glReadPixels(0, 0, texW, texH, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prev);
            build(px, impactX, impactY);
        } finally {
            MemoryUtil.memFree(px);
        }
        time = shards.isEmpty() ? -1f : 0f;
    }

    private int alphaAt(ByteBuffer px, float x, float y) {
        int ix = Math.max(0, Math.min(texW - 1, (int) x));
        int iy = Math.max(0, Math.min(texH - 1, texH - 1 - (int) y));
        return px.get((iy * texW + ix) * 4 + 3) & 0xFF;
    }

    private void build(ByteBuffer px, float ix, float iy) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        float dw = Math.max(60f, texH / 6.5f), dh = dw * 0.62f;
        float scale = texH / 1080f;
        float maxDist = (float) Math.hypot(texW, texH);
        for (int pass = 0; pass < 2; pass++) {
            float offX = pass == 0 ? 0f : dw / 2f, offY = pass == 0 ? 0f : dh / 2f;
            for (float cy = offY - dh; cy < texH + dh; cy += dh) {
                for (float cx = offX - dw; cx < texW + dw; cx += dw) {
                    float[] left = {cx - dw / 2f, cy}, right = {cx + dw / 2f, cy};
                    float[] top = {cx, cy - dh / 2f}, bottom = {cx, cy + dh / 2f};
                    addShard(px, rnd, new float[][]{left, top, right}, ix, iy, scale, maxDist);
                    addShard(px, rnd, new float[][]{left, bottom, right}, ix, iy, scale, maxDist);
                }
            }
        }
    }

    private void addShard(ByteBuffer px, ThreadLocalRandom rnd, float[][] tri, float ix, float iy, float scale, float maxDist) {
        float cx = (tri[0][0] + tri[1][0] + tri[2][0]) / 3f;
        float cy = (tri[0][1] + tri[1][1] + tri[2][1]) / 3f;
        int a = alphaAt(px, cx, cy);
        for (int k = 0; k < 3; k++) a = Math.max(a, alphaAt(px, (cx * 2f + tri[k][0]) / 3f, (cy * 2f + tri[k][1]) / 3f));
        if (a < 90) return;
        Shard s = new Shard();
        s.x = cx;
        s.y = cy;
        float r = 0f;
        for (int k = 0; k < 3; k++) {
            s.lx[k] = tri[k][0] - cx;
            s.ly[k] = tri[k][1] - cy;
            s.u[k] = Math.max(0f, Math.min(1f, tri[k][0] / texW));
            s.v[k] = Math.max(0f, Math.min(1f, 1f - tri[k][1] / texH));
            r = Math.max(r, (float) Math.hypot(s.lx[k], s.ly[k]));
        }
        s.radius = r;
        float dx = cx - ix, dy = cy - iy;
        float d = (float) Math.hypot(dx, dy) + 1f;
        s.delay = d / maxDist * 0.25f + rnd.nextFloat() * 0.06f;
        float push = (rnd.nextFloat() * 160f + 40f) * scale;
        s.vx = dx / d * push + (rnd.nextFloat() - 0.5f) * 90f * scale;
        s.vy = -(rnd.nextFloat() * 220f + 60f) * scale;
        s.vz = (rnd.nextFloat() * 700f + 500f) * scale;
        s.vr = (rnd.nextFloat() - 0.5f) * 6f;
        s.vf = (rnd.nextFloat() * 5f + 3f) * (rnd.nextBoolean() ? 1f : -1f);
        s.layRot = (rnd.nextFloat() - 0.5f) * 1.2f;
        shards.add(s);
    }

    public void render(int fbW, int fbH, float dt) {
        if (!active() || broken) return;
        time += dt;
        if (time > LIFE) {
            time = -1f;
            shards.clear();
            return;
        }
        float scale = screenH / 1080f;
        float gravity = 3000f * scale;
        float focal = screenH * 1.1f;
        float midX = screenW / 2f, midY = screenH / 2f;
        float floorY = screenH * 1.15f;
        float fade = time > LIFE - 0.55f ? (LIFE - time) / 0.55f : 1f;

        int need = shards.size() * 3 * 5;
        if (verts == null || verts.capacity() < need) {
            if (verts != null) MemoryUtil.memFree(verts);
            verts = MemoryUtil.memAllocFloat(need);
        }
        verts.clear();
        for (Shard s : shards) {
            boolean moving = time > s.delay;
            if (moving && !s.resting) {
                s.vy += gravity * dt;
                s.x += s.vx * dt;
                s.y += s.vy * dt;
                s.z += s.vz * dt;
                s.rot += s.vr * dt;
                s.flip += s.vf * dt;
                if (s.y >= floorY) {
                    s.y = floorY;
                    if (Math.abs(s.vy) < 220f * scale) {
                        s.resting = true;
                    }
                    s.vy = -s.vy * 0.25f;
                    s.vx *= 0.5f;
                    s.vz *= 0.45f;
                    s.vr *= 0.4f;
                }
            }
            if (s.resting) {
                s.x += s.vx * dt;
                s.z += s.vz * dt;
                s.vx *= Math.max(0f, 1f - dt * 6f);
                s.vz *= Math.max(0f, 1f - dt * 6f);
                s.lay = Math.min(1f, s.lay + dt * 5f);
            }
            float p = focal / (focal + Math.max(0f, s.z));
            float px = midX + (s.x - midX) * p;
            float py = midY + (s.y - midY) * p;
            float rot = s.rot + s.layRot * s.lay;
            float c = (float) Math.cos(rot), sn = (float) Math.sin(rot);
            float tumble = moving ? 0.25f + 0.75f * Math.abs((float) Math.cos(s.flip)) : 1f;
            float fy = tumble + (0.22f - tumble) * s.lay;
            float a = fade;
            for (int k = 0; k < 3; k++) {
                float lx = s.lx[k], ly = s.ly[k];
                float rx = lx * c - ly * sn, ry = (lx * sn + ly * c) * fy;
                verts.put(px + rx * p).put(py + ry * p).put(s.u[k]).put(s.v[k]).put(a);
            }
        }
        verts.flip();

        state.save();
        try {
            ensureProgram();
            state.applyOverlayState(fbW, fbH);
            GL20.glUseProgram(program);
            GL20.glUniform2f(uScreen, screenW, screenH);
            GL20.glUniform1i(uTex, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STREAM_DRAW);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, shards.size() * 3);
        } catch (RuntimeException e) {
            broken = true;
            shards.clear();
            time = -1f;
        } finally {
            state.restore();
        }
    }

    private void ensureTarget(int w, int h) {
        if (fbo != 0 && texW == w && texH == h) return;
        if (fbo != 0) {
            GL30.glDeleteFramebuffers(fbo);
            GL11.glDeleteTextures(tex);
        }
        texW = w;
        texH = h;
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        tex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL30.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL30.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
        int prevFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevFbo);
    }

    private void ensureProgram() {
        if (program != 0) return;
        int vs = compile(GL20.GL_VERTEX_SHADER, VSH), fs = compile(GL20.GL_FRAGMENT_SHADER, FSH);
        program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("shatter link: " + GL20.glGetProgramInfoLog(program));
        }
        uScreen = GL20.glGetUniformLocation(program, "uScreen");
        uTex = GL20.glGetUniformLocation(program, "uTex");
        vao = GL30.glGenVertexArrays();
        vbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 20, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 20, 8L);
        GL20.glEnableVertexAttribArray(2);
        GL20.glVertexAttribPointer(2, 1, GL11.GL_FLOAT, false, 20, 16L);
    }

    private static int compile(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("shatter shader: " + GL20.glGetShaderInfoLog(s));
        }
        return s;
    }
}
