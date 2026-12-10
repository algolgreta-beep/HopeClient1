package dev.wtfpolar.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import dev.wtfpolar.module.impl.render.Globals;

import java.util.Optional;

public final class GlobalsLogoText {
    private static final String LOGO_GLYPH = "\uE100";
    private static final Style LOGO_STYLE = Style.EMPTY.withFont(new StyleSpriteSource.Sprite(
            Identifier.ofVanilla("gui"), Identifier.of("client", "globals/winter"))).withColor(0xFFFFFF);

    private GlobalsLogoText() {}

    public static Text logo() {
        return Text.empty()
                .append(Text.literal(LOGO_GLYPH).setStyle(LOGO_STYLE))
                .append(Text.literal(" "));
    }

    public static Text markChatSender(Text message) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (message == null || mc.getNetworkHandler() == null || mc.world == null) return message;
        String plain = message.getString();
        int nameAt = -1;
        for (var entry : mc.getNetworkHandler().getPlayerList()) {
            if (!Globals.logoAllowed(entry.getProfile().id())) continue;
            String name = entry.getProfile().name();
            int at = plain.indexOf(name);
            if (at < 0 || at > 64 || !senderBoundary(plain, at, name.length())) continue;
            if (at >= 2 && plain.substring(at - 2, at).contains(LOGO_GLYPH)) continue;
            if (nameAt < 0 || at < nameAt) nameAt = at;
        }
        if (nameAt < 0) return message;

        int insertAt = nameAt;
        MutableText result = Text.empty();
        int[] offset = {0};
        message.visit((style, segment) -> {
            int end = offset[0] + segment.length();
            if (insertAt >= offset[0] && insertAt < end) {
                int split = insertAt - offset[0];
                if (split > 0) result.append(Text.literal(segment.substring(0, split)).setStyle(style));
                result.append(logo());
                result.append(Text.literal(segment.substring(split)).setStyle(style));
            } else {
                result.append(Text.literal(segment).setStyle(style));
            }
            offset[0] = end;
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static boolean senderBoundary(String text, int at, int length) {
        int end = at + length;
        if (at > 0 && (Character.isLetterOrDigit(text.charAt(at - 1)) || text.charAt(at - 1) == '_')) return false;
        if (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')) return false;
        while (end < text.length() && text.charAt(end) == ' ') end++;
        return end < text.length() && ":>»›]".indexOf(text.charAt(end)) >= 0;
    }
}
