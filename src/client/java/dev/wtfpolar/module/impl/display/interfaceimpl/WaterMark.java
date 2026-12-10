package dev.wtfpolar.module.impl.display.interfaceimpl;

import dev.wtfpolar.module.api.settings.impl.DragSetting;
import dev.wtfpolar.cosmetic.AccountLink;
import dev.wtfpolar.module.impl.display.InterFace;
import dev.wtfpolar.theme.ThemeColor;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.RollingText;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

public class WaterMark implements element {

    private static float S = 1.0F;

    private static float TEXT = 5.5F * S;
    private static float ICON = 5F * S;
    private static float LOGO = 6F * S;

    private static float H = 16F * S;
    private static float RADIUS = 5F * S;

    private static float ICON_Y = 5.5F * S;
    private static float TEXT_Y = 4.4F * S;

    private final RollingText fpsText = new RollingText(3F);
    private final RollingText pingText = new RollingText(3F);

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        S = InterFace.getInstance().sizeHud.getValue() * 1.1F;
        TEXT = 5.5F * S;
        ICON = 5F * S;
        LOGO = 6F * S;
        H = 16F * S;
        RADIUS = 5F * S;
        ICON_Y = 5.5F * S;
        TEXT_Y = 4.4F * S;

        Font fonts = Fonts.sf_medium;
        Font bold = Fonts.sf_bold;

        String clientName = "white";
        String user = AccountLink.displayName(mc.getSession().getUsername());

        int pings = 0;
        if (mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) {
                pings = entry.getLatency();
            }
        }

        fpsText.set(String.valueOf(mc.getCurrentFps()));
        pingText.set(String.valueOf(pings));

        float padX = 7F * S;
        float gap = 4F * S;
        float sepGap = 6F * S;

        float nameW = bold.getWidth(clientName, TEXT + 1.2F * S);
        float userW = fonts.getWidth(user, TEXT);
        float fpsW = fpsText.width(fonts, TEXT) + fonts.getWidth("fps", TEXT);
        float pingW = pingText.width(fonts, TEXT) + fonts.getWidth("ms", TEXT);

        float w2 = padX * 2 + nameW + 3F * S + userW
                + sepGap + 5F * S + 8F * S + fpsW
                + sepGap + 5F * S + 8F * S + pingW;

        RenderUtil.Render2D.glow(x, y, H, H - 0.5F, ColorUtil.getColor(0, 0.1F), RADIUS, 8, 1);
        RenderUtil.Blur.liquidGlass(x, y, H, H, 1, RADIUS, ColorUtil.replAlpha(ColorUtil.background(), InterFace.getInstance().alphaHUD.getValue()));
        Fonts.hudIcons.drawCentered("A", x + H / 2, y + 5.1F * S, LOGO, ColorUtil.getClientColor(1));

        float px = x + H + 4F * S;

        RenderUtil.Render2D.glow(px, y, w2, H - 0.5F, ColorUtil.getColor(0, 0.1F), RADIUS, 8, 1);
        RenderUtil.Blur.liquidGlass(px, y, w2, H, 1, RADIUS, ColorUtil.replAlpha(ColorUtil.background(), InterFace.getInstance().alphaHUD.getValue()));

        float cur = px + padX;

        bold.draw(clientName, cur, y + TEXT_Y - 0.7F * S, TEXT + 1.2F * S, ColorUtil.getClientColor(1));
        RenderUtil.Render2D.rect(cur, y + H - 3.4F * S, nameW, 1.0F * S, ColorUtil.getClientColor1(1), 0.5F * S, 0.5F * S, 0.5F * S, 0.5F * S);
        cur += nameW + 3F * S;

        fonts.draw(user, cur, y + TEXT_Y, TEXT, ThemeColor.getTextColor());
        cur += userW + sepGap;

        Fonts.icon.draw("C", cur, y + ICON_Y, ICON, ThemeColor.getSeparatorColor());
        cur += 5F * S;
        Fonts.hudIcons.draw("C", cur, y + ICON_Y, ICON, ThemeColor.getHudColor());
        cur += 8F * S;
        cur += drawValue(fonts, fpsText, "fps", cur, y + TEXT_Y) + sepGap;

        Fonts.icon.draw("C", cur, y + ICON_Y, ICON, ThemeColor.getSeparatorColor());
        cur += 5F * S;
        Fonts.hudIcons.draw("S", cur, y + ICON_Y, ICON, ThemeColor.getHudColor());
        cur += 8F * S;
        drawValue(fonts, pingText, "ms", cur, y + TEXT_Y);

        dragSetting.size.set(H + 4F * S + w2, H);
    }

    private float drawValue(Font font, RollingText value, String suffix, float x, float y) {
        value.draw(font, x, y, TEXT, ThemeColor.getTextColor());

        float width = value.width(font, TEXT);

        font.draw(suffix, x + width, y, TEXT, ColorUtil.getColor(200));

        return width + font.getWidth(suffix, TEXT);
    }
}
