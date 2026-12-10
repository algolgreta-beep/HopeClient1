package dev.wtfpolar.screen;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.wtfpolar.alt.SkinManager;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.Render2D;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.font.Fonts;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class SkinFileScreen extends Screen implements IMinecraft {

    private static final float PANEL_W = 320.0F;
    private static final float PANEL_H = 240.0F;
    private static final float ROW_H = 21.0F;
    private static final float LIST_TOP = 34.0F;
    private static final float BOTTOM_H = 36.0F;

    private final Screen parent;
    private final boolean skin;
    private final List<Path> files = new ArrayList<>();

    private float scroll;
    private float targetScroll;

    public SkinFileScreen(Screen parent, boolean skin) {
        super(Text.literal(skin ? "Выбор скина" : "Выбор плаща"));
        this.parent = parent;
        this.skin = skin;
    }

    @Override
    protected void init() {
        reload();
    }

    @Override
    public void close() {
        mc.setScreen(parent);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    private void reload() {
        files.clear();
        Path folder = SkinManager.downloadsFolder();
        if (folder != null) {
            try (Stream<Path> stream = Files.list(folder)) {
                stream.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".png"))
                        .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                        .limit(300)
                        .forEach(files::add);
            } catch (Exception ignored) {
            }
        }
        scroll = 0.0F;
        targetScroll = 0.0F;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        float sw = mc.getWindow().getScaledWidth();
        float sh = mc.getWindow().getScaledHeight();
        float px = panelX();
        float py = panelY();
        float lx = listX();
        float ly = listY();
        float lw = listW();
        float lh = listH();

        Render2D.beginOverlay();

        RenderUtil.Render2D.rect(0, 0, sw, sh, ColorUtil.getColor(0, 0, 0, 150));
        RenderUtil.Render2D.rect(px, py, PANEL_W, PANEL_H, ColorUtil.getColor(12, 21, 34, 245), 9.0F);
        RenderUtil.Render2D.outline(px, py, PANEL_W, PANEL_H, 0.7F, ColorUtil.getColor(154, 193, 255, 45), 9.0F);

        String title = skin ? "Выбери PNG скина" : "Выбери PNG плаща";
        Fonts.sf_medium.draw(title, px + 10.0F, py + 10.0F, 8.5F,
                ColorUtil.getColor(226, 244, 248, 255));

        String hint = "Загрузки · " + files.size() + " PNG";
        float hintW = Fonts.sf_medium.getWidth(hint, 7.0F);
        Fonts.sf_medium.draw(hint, px + PANEL_W - 10.0F - hintW, py + 11.0F, 7.0F,
                ColorUtil.getColor(139, 185, 255, 200));

        float maxScroll = Math.max(0.0F, files.size() * ROW_H - lh);
        targetScroll = clamp(targetScroll, 0.0F, maxScroll);
        scroll += (targetScroll - scroll) * 0.35F;

        Scissor.enable(lx, ly, lw, lh, 4.0F);
        if (files.isEmpty()) {
            Fonts.sf_medium.draw("В Загрузках нет PNG", lx + 8.0F, ly + 10.0F, 7.5F,
                    ColorUtil.getColor(160, 170, 185, 255));
        }
        int first = Math.max(0, (int) (scroll / ROW_H));
        int last = Math.min(files.size(), first + (int) (lh / ROW_H) + 2);
        for (int i = first; i < last; i++) {
            float rowY = ly + i * ROW_H - scroll;
            boolean hovered = mouseX >= lx && mouseX <= lx + lw
                    && mouseY >= Math.max(ly, rowY) && mouseY <= Math.min(ly + lh, rowY + ROW_H - 2.0F)
                    && mouseY >= ly && mouseY <= ly + lh;
            RenderUtil.Render2D.rect(lx, rowY, lw, ROW_H - 2.0F,
                    hovered ? ColorUtil.getColor(139, 185, 255, 70) : ColorUtil.getColor(139, 185, 255, 24),
                    4.0F);
            String name = truncate(files.get(i).getFileName().toString(), lw - 14.0F, 7.5F);
            Fonts.sf_medium.draw(name, lx + 7.0F, rowY + (ROW_H - 2.0F - Fonts.sf_medium.getHeight(7.5F)) / 2.0F,
                    7.5F, ColorUtil.getColor(226, 244, 248, 255));
        }
        Scissor.disable();

        float buttonY = py + PANEL_H - 26.0F;
        renderButton(px + 8.0F, buttonY, 100.0F, "Обновить", mouseX, mouseY, false);
        renderButton(px + PANEL_W - 108.0F, buttonY, 100.0F, "Закрыть", mouseX, mouseY, true);

        Render2D.endOverlay();
    }

    private void renderButton(float x, float y, float width, String label, int mouseX, int mouseY, boolean accent) {
        boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + 18.0F;
        RenderUtil.Render2D.rect(x, y, width, 18.0F,
                hovered ? ColorUtil.getColor(139, 185, 255, 90) : ColorUtil.getColor(139, 185, 255, 38), 5.0F);
        RenderUtil.Render2D.outline(x, y, width, 18.0F, 0.65F,
                accent ? ColorUtil.getColor(139, 185, 255, 160) : ColorUtil.getColor(139, 185, 255, 77), 5.0F);
        float size = 7.5F;
        Fonts.sf_medium.draw(label, x + (width - Fonts.sf_medium.getWidth(label, size)) / 2.0F,
                y + (18.0F - Fonts.sf_medium.getHeight(size)) / 2.0F - 1.0F,
                size, ColorUtil.getColor(226, 244, 248, 255));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        float mx = (float) click.x();
        float my = (float) click.y();
        float px = panelX();
        float py = panelY();
        float buttonY = py + PANEL_H - 26.0F;

        if (my >= buttonY && my <= buttonY + 18.0F) {
            if (mx >= px + 8.0F && mx <= px + 108.0F) {
                reload();
                return true;
            }
            if (mx >= px + PANEL_W - 108.0F && mx <= px + PANEL_W - 8.0F) {
                close();
                return true;
            }
        }

        float lx = listX();
        float ly = listY();
        if (mx >= lx && mx <= lx + listW() && my >= ly && my <= ly + listH()) {
            int index = (int) ((my - ly + scroll) / ROW_H);
            if (index >= 0 && index < files.size()) {
                Path file = files.get(index);
                if (skin) {
                    SkinManager.applySkinFile(file);
                } else {
                    SkinManager.applyCapeFile(file);
                }
                close();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        float lx = listX();
        float ly = listY();
        if (mouseX >= lx && mouseX <= lx + listW() && mouseY >= ly && mouseY <= ly + listH()) {
            float maxScroll = Math.max(0.0F, files.size() * ROW_H - listH());
            targetScroll = clamp(targetScroll - (float) vertical * 22.0F, 0.0F, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private float panelX() {
        return (mc.getWindow().getScaledWidth() - PANEL_W) / 2.0F;
    }

    private float panelY() {
        return (mc.getWindow().getScaledHeight() - PANEL_H) / 2.0F;
    }

    private float listX() {
        return panelX() + 8.0F;
    }

    private float listY() {
        return panelY() + LIST_TOP;
    }

    private float listW() {
        return PANEL_W - 16.0F;
    }

    private float listH() {
        return PANEL_H - LIST_TOP - BOTTOM_H;
    }

    private String truncate(String text, float maxWidth, float size) {
        if (Fonts.sf_medium.getWidth(text, size) <= maxWidth) return text;
        String ellipsis = "...";
        int end = text.length();
        while (end > 0 && Fonts.sf_medium.getWidth(text.substring(0, end) + ellipsis, size) > maxWidth) {
            end--;
        }
        return text.substring(0, Math.max(0, end)) + ellipsis;
    }

    private float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }
}
