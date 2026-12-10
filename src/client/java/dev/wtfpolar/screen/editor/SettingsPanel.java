package dev.wtfpolar.screen.editor;

import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.lang.Lang;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.Setting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.DelimiterSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.animation.satoshi.Animation;
import dev.wtfpolar.utils.animation.satoshi.Direction;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import static dev.wtfpolar.screen.editor.EditorTheme.CHIP_H;
import static dev.wtfpolar.screen.editor.EditorTheme.CHIP_STEP;
import static dev.wtfpolar.screen.editor.EditorTheme.DELIMITER_H;
import static dev.wtfpolar.screen.editor.EditorTheme.HEADER_H;
import static dev.wtfpolar.screen.editor.EditorTheme.PANEL_PAD;
import static dev.wtfpolar.screen.editor.EditorTheme.PANEL_W;
import static dev.wtfpolar.screen.editor.EditorTheme.PICKER_H;
import static dev.wtfpolar.screen.editor.EditorTheme.ROW_GAP;
import static dev.wtfpolar.screen.editor.EditorTheme.ROW_H;
import static dev.wtfpolar.screen.editor.EditorTheme.SLIDER_H;
import static dev.wtfpolar.screen.editor.EditorTheme.TEXT;
import static dev.wtfpolar.screen.editor.EditorTheme.VALUE_TEXT;

public final class SettingsPanel {

    private Module module;
    private String title = "";

    private float x;
    private float y;
    private boolean placed;

    private Rect bounds = Rect.EMPTY;
    private Rect headerBounds = Rect.EMPTY;
    private Rect enableBounds = Rect.EMPTY;

    private final List<PanelRow> rows = new ArrayList<>();

    private float scroll;
    private float scrollTarget;
    private float maxScroll;

    private float bottomInset = 82F;
    private boolean showEnableRow = true;

    private boolean draggingSelf;
    private float dragOffsetX;
    private float dragOffsetY;

    private SliderSetting draggingSlider;
    private Rect draggingSliderBounds = Rect.EMPTY;
    private final dev.wtfpolar.screen.ColorPicker colorPicker = new dev.wtfpolar.screen.ColorPicker();
    private float screenWidth, screenHeight;
    private ColorSetting draggingColor;
    private int draggingColorBar;
    private Rect draggingColorBounds = Rect.EMPTY;

    public Module module() {
        return module;
    }

    public Rect bounds() {
        return bounds;
    }

    public void setBottomInset(float bottomInset) {
        this.bottomInset = bottomInset;
    }

    public void setShowEnableRow(boolean showEnableRow) {
        this.showEnableRow = showEnableRow;
    }

    public void reset() {
        scroll = 0F;
        scrollTarget = 0F;
        releaseDrag();
        closePickers();
    }

    public void unplace() {
        placed = false;
    }

    public boolean isDragging() {
        return draggingSelf || draggingSlider != null || draggingColor != null;
    }

    public void releaseDrag() {
        colorPicker.release();
        draggingSelf = false;
        draggingSlider = null;
        draggingColor = null;
    }

    public void closePickers() {
        colorPicker.close();
        for (PanelRow row : rows) {
            if (row.setting instanceof ColorSetting colorSetting) colorSetting.pickerOpen = false;
        }
        draggingColor = null;
    }

    public void layout(Module module, String title, float defaultX, float defaultY,
                       float screenW, float screenH, EditorWidgets widgets) {

        screenWidth=screenW; screenHeight=screenH;
        scroll += (scrollTarget - scroll) * 0.2F;

        rows.clear();
        this.module = module;
        this.title = title;

        if (module == null) {
            bounds = Rect.EMPTY;
            enableBounds = Rect.EMPTY;
            headerBounds = Rect.EMPTY;
            return;
        }

        if (!placed) {
            x = defaultX;
            y = defaultY;
            placed = true;
        }

        x = MathUtil.clamp(x, 4F, Math.max(4F, screenW - PANEL_W - 4F));
        y = MathUtil.clamp(y, 4F, Math.max(4F, screenH - HEADER_H - 30F));

        float rowX = x + PANEL_PAD;
        float rowW = PANEL_W - PANEL_PAD * 2;
        float top = y + 5F + HEADER_H + 3F;

        headerBounds = new Rect(rowX, y + 5F, rowW, HEADER_H);

        float maxBottom = screenH - bottomInset;
        float viewH = Math.max(60F, maxBottom - top);

        float rowY = top - scroll;

        if (showEnableRow) {
            enableBounds = new Rect(rowX, rowY, rowW, ROW_H);
            rowY += ROW_H + ROW_GAP;
        } else {
            enableBounds = Rect.EMPTY;
        }

        for (Setting<?> setting : module.getSettings()) {

            boolean supported = setting instanceof BooleanSetting
                    || setting instanceof SliderSetting
                    || setting instanceof ModeSetting
                    || setting instanceof ColorSetting
                    || setting instanceof ButtonSetting
                    || setting instanceof DelimiterSetting;
            if (!supported) continue;

            Animation appear = widgets.anim(module.getName() + ":" + setting.getName() + ":vis");
            appear.setDirection(setting.getVisible().get() ? Direction.FORWARDS : Direction.BACKWARDS);

            float vis = appear.getOutput();
            if (vis <= 0.01F) continue;

            PanelRow row = new PanelRow(setting, setting.getName());
            row.vis = vis;

            float height = ROW_H;

            if (setting instanceof SliderSetting) {
                height = SLIDER_H;
            } else if (setting instanceof DelimiterSetting) {
                height = DELIMITER_H;
            } else if (setting instanceof ModeSetting mode) {
                height = ROW_H + 2F + chipsHeight(mode.values, rowW - 12F) + 2F;

            }

            row.bounds = new Rect(rowX, rowY, rowW, height);

            if (setting instanceof ModeSetting mode) {
                layoutChips(row, mode, rowX + 6F, rowY + ROW_H + 2F, rowW - 12F);
            }

            rows.add(row);
            rowY += (height + ROW_GAP) * vis;
        }

        float content = rowY + scroll - top;
        maxScroll = Math.max(0F, content - viewH);
        scrollTarget = MathUtil.clamp(scrollTarget, 0F, maxScroll);

        float panelH = 5F + HEADER_H + 3F + Math.min(content, viewH) + 5F;
        bounds = new Rect(x, y, PANEL_W, panelH);
    }

    private void layoutChips(PanelRow row, ModeSetting mode, float chipX, float chipY, float width) {
        row.chips.clear();

        Font font = Fonts.sf_regular;
        float px = 0F;
        float py = 0F;

        for (String value : mode.values) {
            float tw = font.getWidth(Lang.tr(value), VALUE_TEXT) + 7F;
            if (px + tw > width && px > 0F) {
                px = 0F;
                py += CHIP_STEP;
            }

            row.chips.add(new Rect(chipX + px, chipY + py, tw, CHIP_H));
            px += tw + 2.5F;
        }
    }

    private float chipsHeight(List<String> values, float width) {
        Font font = Fonts.sf_regular;
        float px = 0F;
        float py = 0F;

        for (String value : values) {
            float tw = font.getWidth(Lang.tr(value), VALUE_TEXT) + 7F;
            if (px + tw > width && px > 0F) {
                px = 0F;
                py += CHIP_STEP;
            }
            px += tw + 2.5F;
        }

        return py + CHIP_H;
    }

    public void draw(EditorWidgets widgets, float alpha) {
        if (module == null || bounds.width() <= 0F) return;

        colorPicker.beginFrame();
        Rect b = bounds;

        RenderUtil.Render2D.glow(b.x(), b.y(), b.width(), b.height() - 0.5F,
                ColorUtil.getColor(0, 0.15F * alpha), 8, 15, 1);

        RenderUtil.Blur.blur(b.x(), b.y(), b.width(), b.height(), alpha, 8,
                ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.6F), alpha));

        RenderUtil.Render2D.outline(b.x(), b.y(), b.width(), b.height(), 0.5F,
                ColorUtil.replAlpha(ColorUtil.client(), alpha * 0.35F), 8);

        Rect header = headerBounds;

        widgets.drawRowBackground(header, widgets.rowHover(module.getName() + ":header", header), alpha);

        Fonts.category.draw("U", header.x() + 6F, header.y() + 5.2F, 6.5F,
                ColorUtil.multAlpha(ColorUtil.client(), alpha));
        Fonts.sf_regular.draw(title, header.x() + 17F, header.y() + 4.4F, 6.5F,
                ColorUtil.getColor(200, alpha));

        Scissor.enable(b.x(), b.y() + 5 + HEADER_H + 3, b.width(), b.height() - (5 + HEADER_H + 3) - 5, 2);

        if (showEnableRow) {
            widgets.drawToggleRow(enableBounds, Lang.tr("Вкл/Выкл"), module.isEnabled(),
                    module.getName() + ":enabled", alpha);
        }

        for (PanelRow row : rows) {
            drawRow(widgets, row, alpha);
        }

        Scissor.disable();
        colorPicker.render(widgets.mouseX(), widgets.mouseY());
    }

    private void drawRow(EditorWidgets widgets, PanelRow row, float parentAlpha) {
        String key = module.getName() + ":" + row.label;
        Setting<?> setting = row.setting;
        Rect b = row.bounds;

        float alpha = parentAlpha * row.vis;
        if (alpha <= 0.01F) return;

        if (setting instanceof DelimiterSetting) {
            Font font = Fonts.sf_regular;
            String label = Lang.tr(row.label);
            float labelW = font.getWidth(label, VALUE_TEXT);

            font.draw(label, b.x() + 2F, b.y() + 4F, VALUE_TEXT,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * 0.85F));
            RenderUtil.Render2D.rect(b.x() + labelW + 6F, b.y() + 5.75F,
                    Math.max(0F, b.width() - labelW - 8F), 0.5F, ColorUtil.getColor(255, alpha * 0.12F), 0.25F);
            return;
        }

        if (setting instanceof BooleanSetting booleanSetting) {
            widgets.drawToggleRow(b, Lang.tr(row.label), booleanSetting.getValue(), key, alpha);
            return;
        }

        if (setting instanceof SliderSetting slider) {
            float hover = widgets.rowHover(key, b);

            widgets.drawRowBackground(b, hover, alpha);

            Font font = Fonts.sf_regular;
            font.draw(Lang.tr(row.label), b.x() + 6, b.y() + 3.2F, TEXT,
                    ColorUtil.getColor(255, alpha * (0.5F + 0.5F * hover)));

            String value = String.valueOf(Math.round(slider.getValue() * 100.0) / 100.0);
            font.draw(value, b.x() + b.width() - 6 - font.getWidth(value, VALUE_TEXT), b.y() + 3.5F, VALUE_TEXT,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.6F + 0.4F * hover)));

            float track = b.width() - 12;
            float percent = MathHelper.clamp(
                    (slider.getValue() - slider.min) / (slider.max - slider.min), 0F, 1F);
            float shown = widgets.smooth(key + ":pc", percent);

            RenderUtil.Render2D.rect(b.x() + 6, b.y() + 13F, track, 2.5F,
                    ColorUtil.getColor(0, alpha * 0.15F), 1.25F);
            RenderUtil.Render2D.rect(b.x() + 6, b.y() + 13F, track * shown, 2.5F,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.5F + 0.5F * hover)), 1.25F);
            RenderUtil.Render2D.rect(b.x() + 6 + track * shown - 2.5F, b.y() + 11.75F, 5, 5,
                    ColorUtil.getColor((int) (200 + 55 * hover), alpha), 5);
            RenderUtil.Render2D.rect(b.x() + 6 + track * shown - 1.75F, b.y() + 12.5F, 3.5F, 3.5F,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.7F + 0.3F * hover)), 5);
            return;
        }

        if (setting instanceof ModeSetting mode) {
            float hover = widgets.rowHover(key, b);

            widgets.drawRowBackground(b, hover, alpha);

            Font font = Fonts.sf_regular;
            String current = Lang.tr(mode.getValue());

            font.drawFadingText(Lang.tr(row.label), b.x() + 6, b.y() + 3.2F,
                    b.width() - font.getWidth(current, VALUE_TEXT) - 16,
                    ColorUtil.getColor(255, alpha * (0.5F + 0.5F * hover)), TEXT);

            font.draw(current, b.x() + b.width() - 6 - font.getWidth(current, VALUE_TEXT), b.y() + 3.5F, VALUE_TEXT,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.6F + 0.4F * hover)));

            for (int i = 0; i < row.chips.size(); i++) {
                Rect chip = row.chips.get(i);
                String value = mode.values.get(i);

                Animation anim = widgets.anim(key + ":chip:" + value);
                anim.setDirection(value.equals(mode.getValue()) ? Direction.FORWARDS : Direction.BACKWARDS);
                float selected = anim.getOutput();

                RenderUtil.Render2D.rect(chip.x(), chip.y(), chip.width(), chip.height(), ColorUtil.overCol(
                        ColorUtil.getColor(0, 0.25F * alpha),
                        ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.5F + 0.5F * hover)), selected), 2.5F);

                font.drawCentered(Lang.tr(value), chip.centerX(), chip.y() + 1.4F, VALUE_TEXT,
                        ColorUtil.getColor(255, alpha * (0.35F + 0.65F * selected) * (0.7F + 0.3F * hover)));
            }
            return;
        }

        if (setting instanceof ColorSetting color) {
            float hover = widgets.rowHover(key, b);
            widgets.drawRowBackground(b, hover, alpha);
            Fonts.sf_regular.drawFadingText(Lang.tr(row.label), b.x()+6, b.y()+3.2F, b.width()-30, ColorUtil.getColor(255, alpha), TEXT);
            if (b.y()+b.height()>=bounds.y()+HEADER_H+8 && b.y()<=bounds.y()+bounds.height()-5)
                colorPicker.button(color, b.x()+b.width()-17, b.y()+2, 1, screenWidth, screenHeight);
            return;
        }

        if (setting instanceof ButtonSetting buttonSetting) {
            float hover = widgets.rowHover(key, b);

            buttonSetting.pressAnim.update();
            float press = buttonSetting.pressAnim.get();
            float accent = Math.max(hover, press);

            RenderUtil.Render2D.glow(b.x(), b.y(), b.width(), b.height(),
                    ColorUtil.getColor(0, 0.06F * alpha), 5, 7, 1);
            RenderUtil.Render2D.rect(b.x(), b.y(), b.width(), b.height(), ColorUtil.overCol(
                    ColorUtil.getColor(40, 0.15F * alpha),
                    ColorUtil.replAlpha(ColorUtil.client(), 0.25F * alpha), accent), 5);
            RenderUtil.Render2D.outline(b.x(), b.y(), b.width(), b.height(), 0.5F,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * accent), 4);

            Fonts.sf_regular.drawCentered(Lang.tr(row.label), b.centerX(), b.y() + 3.2F, TEXT,
                    ColorUtil.getColor(255, alpha * (0.5F + 0.5F * hover)));
        }
    }

    public boolean handleClick(float mouseX, float mouseY, int button) {
        if (colorPicker.click(mouseX, mouseY, button)) return true;
        if (module == null || !bounds.contains(mouseX, mouseY)) return false;

        if (headerBounds.contains(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                draggingSelf = true;
                dragOffsetX = mouseX - x;
                dragOffsetY = mouseY - y;
            }
            return true;
        }

        if (showEnableRow && enableBounds.contains(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                module.setEnabled(!module.isEnabled(), false);
            }
            return true;
        }

        for (PanelRow row : rows) {
            if (!row.bounds.contains(mouseX, mouseY)) continue;

            Setting<?> setting = row.setting;

            if (setting instanceof BooleanSetting booleanSetting) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) booleanSetting.set(!booleanSetting.getValue());
            } else if (setting instanceof SliderSetting slider) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    draggingSlider = slider;
                    draggingSliderBounds = row.bounds;
                    applySlider(slider, row.bounds, mouseX);
                }
            } else if (setting instanceof ModeSetting mode) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    for (int i = 0; i < row.chips.size(); i++) {
                        if (row.chips.get(i).contains(mouseX, mouseY)) {
                            mode.set(mode.values.get(i));
                            break;
                        }
                    }
                }
            } else if (setting instanceof ColorSetting color) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mouseX >= row.bounds.x()+row.bounds.width()-17) colorPicker.toggle(color);
            } else if (setting instanceof ButtonSetting buttonSetting) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) buttonSetting.press();
            }

            return true;
        }

        return true;
    }

    public boolean handleScroll(float mouseX, float mouseY, double verticalAmount) {
        if (module == null || !bounds.contains(mouseX, mouseY)) return false;
        scrollTarget = MathUtil.clamp((float) (scrollTarget - verticalAmount * 18F), 0F, maxScroll);
        return true;
    }

    public boolean rawMouseMoved(float mouseX, float mouseY) {
        if (draggingSelf) {
            x = mouseX - dragOffsetX;
            y = mouseY - dragOffsetY;
            return true;
        }
        if (draggingSlider != null) {
            applySlider(draggingSlider, draggingSliderBounds, mouseX);
            return true;
        }
        if (draggingColor != null) {
            applyColorDrag(mouseX);
            return true;
        }
        return false;
    }

    private void applySlider(SliderSetting setting, Rect sliderBounds, float mouseX) {
        float trackX = sliderBounds.x() + 6F;
        float trackW = Math.max(1F, sliderBounds.width() - 12F);
        float progress = MathHelper.clamp((mouseX - trackX) / trackW, 0F, 1F);
        setting.set(MathHelper.clamp(
                MathUtil.round(setting.min + (setting.max - setting.min) * progress, setting.increment),
                setting.min, setting.max));
    }

    private void applyColorDrag(float mouseX) {
        if (draggingColor == null) return;

        int argb = draggingColor.getValue();
        float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);

        float t = MathUtil.clamp((mouseX - (draggingColorBounds.x() + 6F))
                / Math.max(1F, draggingColorBounds.width() - 12F), 0F, 1F);

        float[] next = {hsb[0], hsb[1], hsb[2]};
        next[draggingColorBar] = t;

        int rgb = Color.HSBtoRGB(next[0], next[1], next[2]);
        draggingColor.set((argb & 0xFF000000) | (rgb & 0x00FFFFFF));
    }

    private static final class PanelRow {
        private final Setting<?> setting;
        private final String label;
        private final List<Rect> chips = new ArrayList<>();
        private Rect bounds = Rect.EMPTY;
        private float vis = 1F;

        private PanelRow(Setting<?> setting, String label) {
            this.setting = setting;
            this.label = label;
        }
    }
}
