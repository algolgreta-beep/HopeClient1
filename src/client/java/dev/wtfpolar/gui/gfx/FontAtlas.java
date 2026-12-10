package dev.wtfpolar.gui.gfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class FontAtlas {
    public static final class Glyph {
        public float adv;
        public float l, t;
        public float w, h;
        public float u0, v0, u1, v1;
        public boolean visible;
    }

    public final boolean msdf;
    public final float pxRange;
    public final int texture;
    public final int texW;
    public final int texH;

    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final Map<Long, Float> kerning = new HashMap<>();

    private FontAtlas(boolean msdf, float pxRange, int texture, int texW, int texH) {
        this.msdf = msdf;
        this.pxRange = pxRange;
        this.texture = texture;
        this.texW = texW;
        this.texH = texH;
    }

    public static FontAtlas load(String base, boolean msdf) throws IOException {
        JsonObject root = JsonParser.parseString(GlUtil.readText(base + ".json")).getAsJsonObject();
        JsonObject atlas = root.has("atlas") ? root.getAsJsonObject("atlas") : new JsonObject();

        float em = 1f;
        if (root.has("metrics")) {
            em = optFloat(root.getAsJsonObject("metrics"), "emSize", 1f);
        }
        if (em <= 0f) {
            em = 1f;
        }
        float pxRange = optFloat(atlas, "distanceRange", 8f);
        boolean yOriginBottom = !atlas.has("yOrigin")
                || "bottom".equalsIgnoreCase(atlas.get("yOrigin").getAsString());

        int[] tex = GlUtil.loadTexture(base + ".png");
        FontAtlas out = new FontAtlas(msdf, pxRange, tex[0], tex[1], tex[2]);
        if (!root.has("glyphs")) {
            return out;
        }
        for (JsonElement element : root.getAsJsonArray("glyphs")) {
            JsonObject g = element.getAsJsonObject();
            int codepoint = codepoint(g);
            if (codepoint < 0) {
                continue;
            }
            Glyph glyph = new Glyph();
            glyph.adv = optFloat(g, "advance", 0f) / em;
            if (g.has("atlasBounds") && g.has("planeBounds")) {
                JsonObject ab = g.getAsJsonObject("atlasBounds");
                JsonObject pb = g.getAsJsonObject("planeBounds");
                float ax0 = optFloat(ab, "left", 0f);
                float ay0 = optFloat(ab, "bottom", 0f);
                float ax1 = optFloat(ab, "right", 0f);
                float ay1 = optFloat(ab, "top", 0f);
                float pl = optFloat(pb, "left", 0f) / em;
                float pbot = optFloat(pb, "bottom", 0f) / em;
                float pr = optFloat(pb, "right", 0f) / em;
                float ptop = optFloat(pb, "top", 0f) / em;

                glyph.visible = ax1 > ax0 && ay1 > ay0;
                glyph.l = pl;
                glyph.t = -ptop;
                glyph.w = pr - pl;
                glyph.h = ptop - pbot;

                float topPx = yOriginBottom ? (tex[2] - ay1) : ay0;
                glyph.u0 = ax0 / tex[1];
                glyph.u1 = ax1 / tex[1];
                glyph.v0 = topPx / tex[2];
                glyph.v1 = (topPx + (ay1 - ay0)) / tex[2];
            }
            out.glyphs.put(codepoint, glyph);
        }

        if (root.has("kerning")) {
            JsonArray pairs = root.getAsJsonArray("kerning");
            for (JsonElement element : pairs) {
                JsonArray pair = element.getAsJsonArray();
                if (pair.size() >= 3) {
                    int a = pair.get(0).getAsInt();
                    int b = pair.get(1).getAsInt();
                    out.kerning.put(key(a, b), pair.get(2).getAsFloat() / em);
                }
            }
        }
        return out;
    }

    private static int codepoint(JsonObject g) {
        if (g.has("unicode")) {
            return g.get("unicode").getAsInt();
        }
        if (g.has("id")) {
            return g.get("id").getAsInt();
        }
        if (g.has("char")) {
            String value = g.get("char").getAsString();
            if (!value.isEmpty()) {
                return value.codePointAt(0);
            }
        }
        return -1;
    }

    private static float optFloat(JsonObject object, String name, float fallback) {
        return object.has(name) ? object.get(name).getAsFloat() : fallback;
    }

    private static long key(int a, int b) {
        return ((long) a << 32) | (b & 0xFFFFFFFFL);
    }

    public Glyph glyph(int codepoint) {
        Glyph g = glyphs.get(codepoint);
        return g != null ? g : glyphs.get((int) '?');
    }

    public float kerning(int a, int b) {
        Float v = kerning.get(key(a, b));
        return v != null ? v : 0f;
    }

    public float width(String s, float size) {
        float pen = 0f;
        int prev = -1;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            Glyph g = glyph(cp);
            if (g == null) {
                continue;
            }
            if (prev >= 0) {
                pen += kerning(prev, cp) * size;
            }
            pen += g.adv * size;
            prev = cp;
        }
        return pen;
    }
}