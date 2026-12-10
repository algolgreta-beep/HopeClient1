package dev.wtfpolar.screen;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import dev.wtfpolar.alt.AltManager;
import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.Render2D;
import dev.wtfpolar.utils.render.font.Fonts;

public final class MainMenuScreen extends Screen implements IMinecraft {

    private static final Identifier ICON_CUBE = Identifier.of("client", "textures/mainmenu/icons/cube.png");
    private static final Identifier ICON_GLOBE = Identifier.of("client", "textures/mainmenu/icons/globe.png");
    private static final Identifier ICON_GEAR = Identifier.of("client", "textures/mainmenu/icons/gear.png");
    private static final Identifier ICON_POWER = Identifier.of("client", "textures/mainmenu/icons/power.png");
    private static final Identifier ICON_BRAND = Identifier.of("client", "textures/mainmenu/icons/brand.png");

    private static final int TEXT = ColorUtil.getColor(30, 42, 56, 255);
    private static final int MUTED = ColorUtil.getColor(152, 162, 179, 255);
    private static final int NAVY = ColorUtil.getColor(64, 82, 108, 255);
    private static final int RED = ColorUtil.getColor(215, 91, 100, 255);
    private static final int BORDER = ColorUtil.getColor(226, 233, 245, 255);
    private static final int HOVER_BORDER = ColorUtil.getColor(184, 209, 246, 255);
    private static final int ACCENT = ColorUtil.getColor(47, 95, 187, 255);

    private static final float CARD_X = 64.0F;
    private static final float CARD_Y = 198.5F;
    private static final float CARD_W = 131.0F;
    private static final float CARD_H = 117.5F;
    private static final float CARD_GAP = 5.0F;

    private static final float CHIP_X = 64.5F;
    private static final float CHIP_Y = 317.5F;
    private static final float CHIP_W = 186.0F;
    private static final float CHIP_H = 35.0F;

    private static final float GEAR_X = 257.0F;
    private static final float POWER_X = 296.0F;
    private static final float BUTTON_Y = 317.5F;
    private static final float BUTTON_S = 34.0F;

    private final MenuBackdrop backdrop = new MenuBackdrop();
    private final AccountPanel accounts = new AccountPanel(null);
    private final Animation cardHoverA = new Animation();
    private final Animation cardHoverB = new Animation();
    private final Animation chipHover = new Animation();
    private final Animation gearHover = new Animation();
    private final Animation powerHover = new Animation();

    public MainMenuScreen() {
        super(Text.literal("Apple Main Menu"));
    }

    @Override
    protected void init() {
        AltManager.get().bootstrap();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        float sw = mc.getWindow().getScaledWidth();
        float sh = mc.getWindow().getScaledHeight();
        MenuUi.frame(sw, sh);
        accounts.tick();

        float panel = accounts.progress();
        float menu = 1.0F - panel;

        Render2D.beginOverlay();
        backdrop.render(mouseX, mouseY, menu);
        if (menu > 0.01F) renderMenu(mouseX, mouseY, menu);
        if (accounts.visible()) accounts.render(mouseX, mouseY);
        Render2D.endOverlay();
    }

    private void renderMenu(float mouseX, float mouseY, float alpha) {
        float px = MenuUi.mx(mouseX);
        float py = MenuUi.my(mouseY);
        int a = Math.round(255.0F * alpha);

        MenuUi.texture(ICON_BRAND, 63.5F, 47.5F, 15.5F, 14.5F, ColorUtil.getColor(255, 255, 255, a));
        MenuUi.text(Fonts.sadnesBold, "Apple", 86.0F, 49.0F, 11.0F, ColorUtil.getColor(30, 42, 56, a));

        renderCard(0, CARD_X, ICON_CUBE, "Singleplayer", cardHoverA, px, py, alpha);
        renderCard(1, CARD_X + CARD_W + CARD_GAP, ICON_GLOBE, "Multiplayer", cardHoverB, px, py, alpha);

        boolean chipHovered = MenuUi.inside(px, py, CHIP_X, CHIP_Y, CHIP_W, CHIP_H);
        float chv = animate(chipHover, chipHovered ? 1.0F : 0.0F, 0.15F);
        MenuUi.rect(CHIP_X, CHIP_Y, CHIP_W, CHIP_H,
                ColorUtil.getColor(252, 253, 255, Math.round(244.0F * alpha)), 10.0F);
        MenuUi.rect(CHIP_X, CHIP_Y, CHIP_W, CHIP_H,
                MenuUi.alpha(ColorUtil.getColor(233, 242, 254, 255), alpha * chv), 10.0F);
        MenuUi.outline(CHIP_X, CHIP_Y, CHIP_W, CHIP_H, 0.6F,
                MenuUi.alpha(MenuUi.mix(BORDER, HOVER_BORDER, chv), alpha), 10.0F);

        String current = AltManager.get().currentName();
        MenuUi.head("https://minotar.net/helm/" + current + "/64.png", CHIP_X + 7.5F, CHIP_Y + 7.5F, 20.0F, 5.5F,
                ColorUtil.getColor(255, 255, 255, a));
        MenuUi.text(Fonts.sadnesBold, current, CHIP_X + 34.5F, CHIP_Y + 10.0F, 7.8F, ColorUtil.getColor(30, 42, 56, a));
        MenuUi.text(Fonts.sadnes, "Account", CHIP_X + 34.5F, CHIP_Y + 20.5F, 6.2F, ColorUtil.getColor(152, 162, 179, a));

        renderIconButton(GEAR_X, ICON_GEAR, NAVY, gearHover, px, py, alpha);
        renderIconButton(POWER_X, ICON_POWER, NAVY, powerHover, px, py, alpha);
    }

    private void renderCard(int index, float x, Identifier icon, String label, Animation hover, float px, float py, float alpha) {
        boolean hovered = MenuUi.inside(px, py, x, CARD_Y, CARD_W, CARD_H);
        float hv = animate(hover, hovered ? 1.0F : 0.0F, 0.16F);
        float lift = hv * 1.5F;
        float y = CARD_Y - lift;
        int a = Math.round(255.0F * alpha);

        MenuUi.rect(x, y, CARD_W, CARD_H, ColorUtil.getColor(252, 253, 255, Math.round((236.0F + 8.0F * hv) * alpha)), 12.0F);
        MenuUi.outline(x, y, CARD_W, CARD_H, 0.6F,
                MenuUi.alpha(MenuUi.mix(BORDER, HOVER_BORDER, hv), alpha), 12.0F);
        MenuUi.rect(x, y, CARD_W, CARD_H * 0.5F,
                MenuUi.alpha(ColorUtil.getColor(255, 255, 255, 80), alpha * hv), 12.0F);
        MenuUi.rect(x + 12.0F, y + 15.0F, 24.0F, 24.0F,
                ColorUtil.getColor(241, 246, 255, Math.round((246.0F + 9.0F * hv) * alpha)), 7.0F);
        MenuUi.texture(icon, x + 19.0F, y + 22.0F, 10.0F, 10.0F, ColorUtil.getColor(255, 255, 255, a));
        MenuUi.text(Fonts.sadnesBold, label, x + 12.5F, y + 91.0F, 9.4F, ColorUtil.getColor(30, 42, 56, a));
    }

    private void renderIconButton(float x, Identifier icon, int iconColor, Animation hover, float px, float py, float alpha) {
        boolean hovered = MenuUi.inside(px, py, x, BUTTON_Y, BUTTON_S, BUTTON_S);
        float hv = animate(hover, hovered ? 1.0F : 0.0F, 0.15F);
        MenuUi.rect(x, BUTTON_Y, BUTTON_S, BUTTON_S, ColorUtil.getColor(252, 253, 255, Math.round(244.0F * alpha)), 10.0F);
        MenuUi.rect(x, BUTTON_Y, BUTTON_S, BUTTON_S,
                MenuUi.alpha(ColorUtil.getColor(233, 242, 254, 255), alpha * hv), 10.0F);
        MenuUi.outline(x, BUTTON_Y, BUTTON_S, BUTTON_S, 0.6F,
                MenuUi.alpha(MenuUi.mix(BORDER, HOVER_BORDER, hv), alpha), 10.0F);
        int color = icon == ICON_POWER ? MenuUi.mix(iconColor, RED, hv) : iconColor;
        MenuUi.icon(icon, x + 11.0F, BUTTON_Y + 11.0F, 12.0F, 12.0F,
                MenuUi.alpha(color, alpha * (0.75F + 0.25F * hv)));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        MenuUi.frame(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
        if (accounts.visible()) {
            if (accounts.progress() > 0.7F) accounts.mouseClicked(click.x(), click.y(), click.button());
            return true;
        }
        if (click.button() != 0) return super.mouseClicked(click, doubled);

        float px = MenuUi.mx(click.x());
        float py = MenuUi.my(click.y());

        if (MenuUi.inside(px, py, CARD_X, CARD_Y, CARD_W, CARD_H)) {
            mc.setScreen(new SelectWorldScreen(this));
            return true;
        }
        if (MenuUi.inside(px, py, CARD_X + CARD_W + CARD_GAP, CARD_Y, CARD_W, CARD_H)) {
            mc.setScreen(new MultiplayerScreen(this));
            return true;
        }
        if (MenuUi.inside(px, py, CHIP_X, CHIP_Y, CHIP_W, CHIP_H)) {
            accounts.open();
            return true;
        }
        if (MenuUi.inside(px, py, GEAR_X, BUTTON_Y, BUTTON_S, BUTTON_S)) {
            mc.setScreen(new OptionsScreen(this, mc.options));
            return true;
        }
        if (MenuUi.inside(px, py, POWER_X, BUTTON_Y, BUTTON_S, BUTTON_S)) {
            mc.scheduleStop();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (accounts.visible()) {
            if (accounts.progress() > 0.7F) accounts.mouseScrolled(mouseX, mouseY, horizontal, vertical);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (accounts.visible() && accounts.progress() > 0.7F) return accounts.charTyped(input);
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        if (accounts.visible()) {
            if (accounts.progress() > 0.7F) accounts.keyPressed(keyInput);
            return true;
        }
        return super.keyPressed(keyInput);
    }

    private float animate(Animation animation, float target, float duration) {
        if (Math.abs(animation.getToValue() - target) > 0.001F) {
            animation.run(target, duration, Easings.CUBIC_OUT);
        }
        animation.update();
        return animation.get();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
