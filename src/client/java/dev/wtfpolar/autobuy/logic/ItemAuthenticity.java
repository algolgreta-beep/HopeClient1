package dev.wtfpolar.autobuy.logic;

import net.minecraft.text.Text;
import dev.wtfpolar.autobuy.items.BuyItems;

import java.util.List;
import java.util.regex.Pattern;

public class ItemAuthenticity {
    private static final Pattern MARKER_PREFIX = Pattern.compile("^\\[★+\\]");

    public static String normalizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String stripped = raw.replaceAll("§.", "");
        return stripped.trim().toLowerCase();
    }

    public static boolean hasAuthenticStarredHeader(List<Text> lore, String displayName) {
        if (lore.isEmpty()) {
            return false;
        }
        String rawFirst = lore.get(0).getString().replaceAll("§.", "").trim();
        if (!MARKER_PREFIX.matcher(rawFirst).find()) {
            return false;
        }
        return normalizeName(rawFirst).contains(normalizeName(displayName));
    }

    public static boolean hasOriginalMarker(List<Text> lore) {
        for (Text t : lore) {
            String norm = normalizeName(t.getString());
            if (norm.contains("оригинальный предмет")) {
                return true;
            }
        }
        return false;
    }

    public static boolean passesCheck(BuyItems.BuyItem definition, List<Text> lore) {
        return switch (definition.getAuthCheck()) {
            case STARRED_HEADER -> hasAuthenticStarredHeader(lore, definition.getDisplayName());
            case ORIGINAL_MARKER -> hasOriginalMarker(lore);
            default -> true;
        };
    }
}
