package dev.wtfpolar.utils.render.font;

import java.util.LinkedHashMap;
import java.util.Map;

public class Fonts {

    private static final Map<String, String> FONT_REGISTRY = new LinkedHashMap<>();
    public static final Font sadnes = register("sadnes_inter_medium", "sadnes_inter_medium");
    public static final Font sadnesBold = register("sadnes_inter_semibold", "sadnes_inter_semibold");

    public static final Font sf_bold = register("sf_bold", "sf_bold");
    public static final Font sf_medium = register("sf_medium", "sf_medium");
    public static final Font sf_regular = register("sf_regular", "sf_regular");

    public static final Font icon = register("client_icons", "client_icons");
    public static final Font category = register("category", "category");
    public static final Font gui = register("icongui", "icongui");
    public static final Font hudIcons = register("hud_icons", "hud_icons");
    public static final Font deluxeIcons = register("deluxe_icons", "deluxe_icons");
    public static final Font deluxeSemi = register("deluxe_semi", "deluxe_semi");
    public static final Font deluxeSemiBold = register("deluxe_semi_bold", "deluxe_semi_bold");
    public static final Font delta_watermark = register("delta_watermark", "delta_watermark");
    public static final Font arbuz = register("arbuzicons", "arbuzicons");
    public static final Font gt_regular = register("gt_regular", "gt_regular");

    public static final Font icons = register("delta_icons", "icons");

    public static final Font nametagIcons = register("nametag_icons", "dimasik/icons");
    public static final Font nametagExtraIcons = register("nametag_extra_icons", "other/icons");

    private static Font register(String name, String path) {
        FONT_REGISTRY.put(name, path);
        return new Font(name);
    }

    public static Map<String, String> getRegistry() {
        return FONT_REGISTRY;
    }

    private Fonts() {}
}
