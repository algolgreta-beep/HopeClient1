package dev.wtfpolar.utils.math;

import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorUtil;
import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

import java.awt.*;

@UtilityClass
public class ChatUtils implements IMinecraft {

    public void addChatMessage(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.inGameHud == null || mc.inGameHud.getChatHud() == null) {
            System.out.println("[Nightly Logs] " + text);
            return;
        }

        Text message = Text.literal(    "").append(gradientText("Apple", new Color(ColorUtil.fade(90)),new Color(ColorUtil.fade(180)))).append(Text.literal(" » ").formatted(Formatting.GRAY)).append(Text.literal(legacyColors(text)).formatted(Formatting.WHITE));

        mc.inGameHud.getChatHud().addMessage(message);
    }

    public void addChatMessageDev(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.inGameHud == null || mc.inGameHud.getChatHud() == null) {
            System.out.println("[Nightly Logs] " + text);
            return;
        }

        Text message = Text.literal(    "").append(gradientText("Apple [Dev]", new Color(ColorUtil.fade(90)),new Color(ColorUtil.fade(180)))).append(Text.literal(" » ").formatted(Formatting.GRAY)).append(Text.literal(legacyColors(text)).formatted(Formatting.WHITE));

        mc.inGameHud.getChatHud().addMessage(message);
    }

    public Text gradientText(String text, Color start, Color end) {
        Text result = Text.empty();
        int length = text.length();

        for (int i = 0; i < length; i++) {
            float ratio = i / (float) (length - 1);
            int r = (int) (start.getRed()   * (1 - ratio) + end.getRed()   * ratio);
            int g = (int) (start.getGreen() * (1 - ratio) + end.getGreen() * ratio);
            int b = (int) (start.getBlue()  * (1 - ratio) + end.getBlue()  * ratio);

            TextColor mcColor = TextColor.fromRgb((r << 16) | (g << 8) | b);

            Text charText = Text.literal(String.valueOf(text.charAt(i)))
                    .copy()
                    .styled(style -> style.withColor(mcColor));

            result = result.copy().append(charText);
        }
        return result;
    }

    public static Text solidText(String text, int color) {
        TextColor mcColor = TextColor.fromRgb(color);
        return Text.literal(text)
                .styled(style -> style.withColor(mcColor));
    }

    public static String legacyColors(String text) {
        if (text == null || text.indexOf('&') < 0) {
            return text;
        }
        char[] chars = text.toCharArray();
        for (int i = 0; i + 1 < chars.length; i++) {
            if (chars[i] != '&') {
                continue;
            }
            char next = Character.toLowerCase(chars[i + 1]);
            boolean code = (next >= '0' && next <= '9')
                    || (next >= 'a' && next <= 'f')
                    || next == 'k' || next == 'l' || next == 'm'
                    || next == 'n' || next == 'o' || next == 'r';
            if (code) {
                chars[i] = '§';
            }
        }
        return new String(chars);
    }

}
