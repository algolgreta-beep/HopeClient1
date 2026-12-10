package dev.wtfpolar.screen;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.render.Render2D;

public class AltManagerScreen extends Screen implements IMinecraft {

    private final Screen parent;
    private final MenuBackdrop backdrop = new MenuBackdrop();
    private final AccountPanel panel;

    public AltManagerScreen(Screen parent) {
        super(Text.literal("Accounts"));
        this.parent = parent;
        this.panel = new AccountPanel(() -> mc.setScreen(parent));
    }

    @Override
    protected void init() {
        if (!panel.isOpen()) panel.open();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MenuUi.frame(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
        panel.tick();
        Render2D.beginOverlay();
        backdrop.render(mouseX, mouseY, 0.0F);
        panel.render(mouseX, mouseY);
        Render2D.endOverlay();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        MenuUi.frame(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
        if (panel.mouseClicked(click.x(), click.y(), click.button())) return true;
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (panel.mouseScrolled(mouseX, mouseY, horizontal, vertical)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (panel.charTyped(input)) return true;
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        if (panel.keyPressed(keyInput)) return true;
        return super.keyPressed(keyInput);
    }

    @Override
    public void close() {
        mc.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
