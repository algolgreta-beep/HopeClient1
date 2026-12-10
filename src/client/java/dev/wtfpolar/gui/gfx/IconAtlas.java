package dev.wtfpolar.gui.gfx;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class IconAtlas {
    private static final class JIcon {
        String name;
        int x, y;
    }

    private static final class JAtlas {
        float pxRange;
        float cell;
        float scale;
        float base;
        JIcon[] icons;
    }

    public final float pxRange;
    public final int texture;
    public final float cellUnits;

    private final Map<String, float[]> uv = new HashMap<>();

    private IconAtlas(float pxRange, int texture, float cellUnits) {
        this.pxRange = pxRange;
        this.texture = texture;
        this.cellUnits = cellUnits;
    }

    public static IconAtlas load(String base) throws IOException {
        JAtlas j = new Gson().fromJson(GlUtil.readText(base + ".json"), JAtlas.class);
        int[] tex = GlUtil.loadTexture(base + ".png");
        IconAtlas atlas = new IconAtlas(j.pxRange, tex[0], j.cell / (j.scale * j.base));
        for (JIcon icon : j.icons) {
            atlas.uv.put(icon.name, new float[]{
                    icon.x / (float) tex[1],
                    icon.y / (float) tex[2],
                    (icon.x + j.cell) / (float) tex[1],
                    (icon.y + j.cell) / (float) tex[2]});
        }
        return atlas;
    }

    public float[] uv(String name) {
        return uv.get(name);
    }
}
