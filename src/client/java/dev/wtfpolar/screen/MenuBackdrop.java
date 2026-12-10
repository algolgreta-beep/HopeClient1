package dev.wtfpolar.screen;

import net.minecraft.util.Identifier;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;

public final class MenuBackdrop {

    private static final Identifier BG = Identifier.of("client", "textures/mainmenu/winter-ja2h-wide.png");
    private static final Identifier GRAIN = Identifier.of("client", "textures/mainmenu/grain.png");
    private static final Identifier GHOST = Identifier.of("client", "textures/mainmenu/ghost.png");

    public static final float GHOST_X = 487.0F;
    public static final float GHOST_Y = 119.5F;
    public static final float GHOST_W = 329.0F;
    public static final float GHOST_H = 296.0F;

    private float offsetX;
    private float offsetY;
    private final long startedAt = System.currentTimeMillis();

    public void render(float mouseX, float mouseY, float ghostAlpha) {
        float normalizedX = mouseX / Math.max(MenuUi.sw(), 1.0F) - 0.5F;
        float normalizedY = mouseY / Math.max(MenuUi.sh(), 1.0F) - 0.5F;
        float targetX = normalizedX * 7.0F;
        float targetY = normalizedY * 5.0F;
        offsetX += (targetX - offsetX) * 0.07F;
        offsetY += (targetY - offsetY) * 0.07F;

        float time = (System.currentTimeMillis() - startedAt) / 1000.0F;

        RenderUtil.Images.texture(BG, MenuUi.x(-8.0F + offsetX * 0.7F),
                MenuUi.y(-6.0F + offsetY * 0.7F), MenuUi.z(976.0F), MenuUi.z(552.0F),
                0.0F, 0.0F, 1.0F, 1.0F, ColorUtil.getColor(255, 255, 255, 255));

        if (ghostAlpha > 0.004F) {
            float bob = (float) Math.sin(time * 0.55F) * 1.6F;
            MenuUi.texture(GHOST, GHOST_X + offsetX * 1.6F, GHOST_Y + offsetY * 1.6F + bob,
                    GHOST_W, GHOST_H, ColorUtil.getColor(255, 255, 255, Math.round(255.0F * ghostAlpha)));
        }

        int grain = ColorUtil.getColor(255, 255, 255, 255);
        float tile = 256.0F;
        for (float x = 0.0F; x < MenuUi.WIDTH + tile; x += tile) {
            for (float y = 0.0F; y < MenuUi.HEIGHT + tile; y += tile) {
                MenuUi.texture(GRAIN, x, y, tile, tile, grain);
            }
        }
    }
}
