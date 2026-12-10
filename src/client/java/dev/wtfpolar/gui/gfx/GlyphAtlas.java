package dev.wtfpolar.gui.gfx;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class GlyphAtlas {
    public final float pxRange;
    public final int texture;
    public final float cellUnits;

    private final Map<Integer, float[]> uv = new HashMap<>();

    private GlyphAtlas(float pxRange, int texture, float cellUnits) {
        this.pxRange = pxRange;
        this.texture = texture;
        this.cellUnits = cellUnits;
    }

    public static GlyphAtlas load(String base) throws IOException {
        JsonObject root = JsonParser.parseString(GlUtil.readText(base + ".json")).getAsJsonObject();
        JsonObject atlas = root.has("atlas") ? root.getAsJsonObject("atlas") : new JsonObject();
        boolean yOriginBottom = !atlas.has("yOrigin")
                || "bottom".equalsIgnoreCase(atlas.get("yOrigin").getAsString());
        float pxRange = atlas.has("distanceRange") ? atlas.get("distanceRange").getAsFloat() : 8f;

        int[] tex = GlUtil.loadTexture(base + ".png");
        Map<Integer, float[]> map = new HashMap<>();
        float extent = 1f;
        if (root.has("glyphs")) {
            for (JsonElement element : root.getAsJsonArray("glyphs")) {
                JsonObject g = element.getAsJsonObject();
                if (!g.has("unicode") || !g.has("atlasBounds")) {
                    continue;
                }
                int codepoint = g.get("unicode").getAsInt();
                JsonObject ab = g.getAsJsonObject("atlasBounds");
                float x0 = ab.get("left").getAsFloat();
                float y0 = ab.get("bottom").getAsFloat();
                float x1 = ab.get("right").getAsFloat();
                float y1 = ab.get("top").getAsFloat();
                float topPx = yOriginBottom ? (tex[2] - y1) : y0;
                map.put(codepoint, new float[]{
                        x0 / tex[1],
                        topPx / tex[2],
                        x1 / tex[1],
                        (topPx + (y1 - y0)) / tex[2]
                });
                if (g.has("planeBounds")) {
                    JsonObject pb = g.getAsJsonObject("planeBounds");
                    float w = pb.get("right").getAsFloat() - pb.get("left").getAsFloat();
                    float h = pb.get("top").getAsFloat() - pb.get("bottom").getAsFloat();
                    extent = Math.max(extent, Math.max(w, h));
                }
            }
        }
        GlyphAtlas out = new GlyphAtlas(pxRange, tex[0], extent);
        out.uv.putAll(map);
        return out;
    }

    public float[] uv(int codepoint) {
        return uv.get(codepoint);
    }
}