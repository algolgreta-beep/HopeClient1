package dev.wtfpolar.screen.dropdown;

import dev.wtfpolar.Client;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.Setting;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.DelimiterSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.module.impl.display.ClickGui;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.Keyboard;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.utils.render.Render2D;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.ScreenBlur;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DropdownGui extends Screen {

    private static final Category[] CATS = {Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.PLAYER, Category.OTHER, Category.PVE};

    private static final float PANEL_W = 73, GAP = 6.5F, HEAD = 17.5F, ROW = 8.6F, ROW_GAP = 2.9F, INSET = 2;
    private static final float SEARCH_W = 62, SEARCH_H = 12.5F;
    private static final float CHIP_H = 6.2F, CHIP_GAP = 1.6F, LINE = 7.4F, PAD_X = 3;

    private static final int PANEL = 0xFF14161B, ROW_OFF = 0xFF24262C, ROW_HOVER = 0xFF2D3037, ROW_ON = 0xFF2B3152,
            TEXT_OFF = 0xFF8E9199, TEXT_HOVER = 0xFFC3C6CE, TEXT_ON = 0xFF9DAAFF, ACCENT = 0xFF7F8FF0,
            CHIP_OFF = 0xFF3A3D46, CHIP_ON = 0xFF5361B8;

    private static final class Panel {
        final Category cat;
        float x, y, w, h, scroll, target, max;
        final List<Module> mods = new ArrayList<>();
        Panel(Category cat) { this.cat = cat; }
    }

    private final List<Panel> panels = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();

    private float fix = 1, s = 1, sw, sh, alpha;
    private long openTime, lastFrame;
    private boolean closing;
    private long closeTime;

    private String query = "";
    private boolean searchFocus;
    private float searchX, searchY;

    private Module hoveredModule, bindModule;
    private BindSetting bindSetting;
    private StringSetting editString;
    private String editBuffer = "";
    private SliderSetting dragSlider;
    private float dragX, dragW;

    public DropdownGui() {
        super(Text.literal("Dropdown"));
        for (Category c : CATS) panels.add(new Panel(c));
    }


    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    private static ClickGui gui() { return Client.get().moduleManager().get(ClickGui.class); }

    private static String label(Category c) {
        return switch (c) {
            case COMBAT -> "Combat";
            case MOVEMENT -> "Movement";
            case RENDER -> "Render";
            case PLAYER -> "Player";
            case OTHER -> "Misc";
            case PVE -> "PVE";
        };
    }

    private static boolean in(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int a(int color, float mul) { return ColorUtil.replAlpha(color, alpha * mul); }

    private float smooth(String key, float target, float blend) {
        Float v = anim.get(key);
        if (v == null) v = target;
        v += (target - v) * blend;
        if (Math.abs(target - v) < 0.002F) v = target;
        anim.put(key, v);
        return v;
    }

    private List<Setting<?>> settings(Module m) {
        List<Setting<?>> out = new ArrayList<>();
        for (Setting<?> st : m.getSettings()) {
            try { if (st.getVisible().get()) out.add(st); } catch (Exception e) { out.add(st); }
        }
        return out;
    }

    private boolean matches(Module m) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        return (m.getName() + " " + m.getBigName()).toLowerCase(Locale.ROOT).contains(q);
    }

    private static String keyName(int key) {
        if (key <= 0) return "-";
        try {
            String n = Keyboard.keyName(key).replace("NONE", "-").replace("KEY_", "");
            return n.length() > 7 ? n.substring(0, 7) : n;
        } catch (Exception e) { return "-"; }
    }

    private static String num(float v, float inc) {
        if (inc >= 1 && v == Math.round(v)) return String.valueOf(Math.round(v));
        return String.format(Locale.US, inc >= 0.1F ? "%.1f" : "%.2f", v);
    }


    private void layout() {
        MinecraftClient mc = mc();
        fix = 2F / (float) mc.getWindow().getScaleFactor();
        sw = mc.getWindow().getScaledWidth() / fix;
        sh = mc.getWindow().getScaledHeight() / fix;
        float full = CATS.length * PANEL_W + (CATS.length - 1) * GAP;
        ClickGui g = gui();
        float user = g != null ? Math.max(0.6F, g.size.getValue()) : 1F;
        s = Math.min(user * sw * 0.94F / full, sh / 236F * user);
        float left = (sw - full * s) / 2;
        float top = 20 * s;
        searchX = (sw - SEARCH_W * s) / 2;
        searchY = sh - SEARCH_H * s - 7.5F * s;
        float bottom = searchY - 10 * s;
        for (int i = 0; i < panels.size(); i++) {
            Panel p = panels.get(i);
            p.x = left + i * (PANEL_W + GAP) * s;
            p.y = top;
            p.w = PANEL_W * s;
            p.h = Math.max(80 * s, bottom - top);
        }
    }

    private float listTop(Panel p) { return p.y + HEAD * s; }

    private float listBottom(Panel p) { return p.y + p.h - INSET * s; }

    private List<float[]> chips(List<String> values, float x, float w) {
        List<float[]> out = new ArrayList<>();
        float cx = x, cy = 0, fs = 4.4F * s, pad = 2.6F * s;
        for (String v : values) {
            float cw = Fonts.sf_regular.getWidth(v, fs) + pad * 2;
            if (cx > x && cx + cw > x + w) { cx = x; cy += (CHIP_H + CHIP_GAP) * s; }
            out.add(new float[]{cx, cy, Math.min(cw, w)});
            cx += cw + CHIP_GAP * s;
        }
        return out;
    }

    private static List<String> chipValues(Setting<?> st) {
        if (st instanceof ModeSetting md) return md.values;
        List<String> out = new ArrayList<>();
        if (st instanceof MultiBooleanSetting mb) for (BooleanSetting b : mb.getValues()) out.add(b.getName());
        return out;
    }

    private float settingH(Setting<?> st, float w) {
        if (st instanceof ModeSetting || st instanceof MultiBooleanSetting) {
            List<float[]> c = chips(chipValues(st), 0, w);
            float rows = c.isEmpty() ? 0 : c.get(c.size() - 1)[1] + CHIP_H * s;
            return LINE * s + rows;
        }
        if (st instanceof SliderSetting) return 11 * s;
        if (st instanceof StringSetting) return 15 * s;
        return LINE * s;
    }

    private float moduleH(Module m, float w) {
        float h = ROW * s;
        if (m.isExpanded()) {
            for (Setting<?> st : settings(m)) h += settingH(st, w - PAD_X * 2 * s) + 2 * s;
            h += 1.5F * s;
        }
        return h;
    }


    @Override
    protected void init() {
        super.init();
        if (!closing) openTime = System.currentTimeMillis();
        lastFrame = System.nanoTime();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (closing && System.currentTimeMillis() - closeTime > 160) { closing = false; super.close(); }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) { }

    public void renderOverlay(DrawContext context) {
        layout();
        long nowMs = System.currentTimeMillis();
        float t = closing ? 1 - Math.min(1, (nowMs - closeTime) / 160F) : Math.min(1, (nowMs - openTime) / 180F);
        alpha = t * t * (3 - 2 * t);
        long now = System.nanoTime();
        float blend = 1 - (float) Math.exp(-16 * Math.min(0.1, (now - lastFrame) / 1e9));
        lastFrame = now;

        float mx = (float) (mc().mouse.getScaledX(mc().getWindow()) / fix);
        float my = (float) (mc().mouse.getScaledY(mc().getWindow()) / fix);
        if (dragSlider != null) {
            float v = dragSlider.min + (dragSlider.max - dragSlider.min) * Math.max(0, Math.min(1, (mx - dragX) / dragW));
            float inc = dragSlider.increment > 0 ? dragSlider.increment : 0.01F;
            dragSlider.set(Math.max(dragSlider.min, Math.min(dragSlider.max, Math.round(v / inc) * inc)));
        }
        hoveredModule = null;
        float rise = (1 - alpha) * 12 * s;

        Render2D.beginOverlay();
        try {
            ClickGui g = gui();
            if (g == null || g.blur.getValue()) {
                ScreenBlur.capture();
                RenderUtil.Blur.blur(0, 0, sw, sh, alpha, 0, ColorUtil.getColor(0, 0));
            }
            float dark = g != null ? g.blurDark.getValue() : 0.3F;
            Draw.rect(0, 0, sw, sh, a(0xFF06070A, dark));

            for (Panel p : panels) drawPanel(p, mx, my, rise, blend, now);

            if (hoveredModule != null && hoveredModule.getDesc() != null && !hoveredModule.getDesc().isEmpty()) {
                float fs = 7.6F * s;
                float y = panels.get(0).y - Fonts.sf_medium.getHeight(fs) - 4.5F * s - rise;
                Fonts.sf_medium.drawCentered(hoveredModule.getDesc(), sw / 2 + 0.6F * s, y + 0.6F * s, fs, a(0xFF000000, 0.5F));
                Fonts.sf_medium.drawCentered(hoveredModule.getDesc(), sw / 2, y, fs, a(0xFFFFFFFF, 1));
            }

            float sy = searchY + rise;
            Draw.rect(searchX, sy, SEARCH_W * s, SEARCH_H * s, a(searchFocus ? 0xFF262830 : 0xFF1C1E24, 0.86F), 3 * s);
            float fs = 5.6F * s;
            String text = query.isEmpty() && !searchFocus ? "Search" : query + (searchFocus && now / 500_000_000L % 2 == 0 ? "|" : "");
            Fonts.sf_regular.drawFadingText(text, searchX + 4.5F * s, sy + (SEARCH_H * s - Fonts.sf_regular.getHeight(fs)) / 2,
                    SEARCH_W * s - 9 * s, a(query.isEmpty() ? 0xFF8D9099 : 0xFFE2E4EA, 1), fs);
        } finally {
            Render2D.endOverlay();
        }
    }

    private void drawPanel(Panel p, float mx, float my, float rise, float blend, long now) {
        float x = p.x, y = p.y + rise;
        Draw.rect(x, y, p.w, p.h, a(PANEL, 0.86F), 4 * s);

        String name = label(p.cat);
        float fs = 6.4F * s, icon = 7F * s;
        float nameW = Fonts.sf_medium.getWidth(name, fs);
        float total = icon + 4.5F * s + nameW;
        float cx = x + (p.w - total) / 2, cy = y + HEAD * s / 2 - 0.3F * s;
        Fonts.arbuz.drawCentered(p.cat.getIcon(), cx + icon / 2, cy - icon / 2 + 1 * s, icon, a(0xFFA4B1FF, 1));
        Fonts.sf_medium.draw(name, cx + icon + 4.5F * s, cy - Fonts.sf_medium.getHeight(fs) / 2 + 0.5F * s, fs, a(0xFFFFFFFF, 1));

        p.mods.clear();
        for (Module m : Client.get().moduleManager().values()) if (m.getCategory() == p.cat && matches(m)) p.mods.add(m);

        float top = listTop(p) + rise, bottom = listBottom(p) + rise;
        float rowX = x + INSET * s, rowW = p.w - INSET * 2 * s;
        float content = 0;
        for (Module m : p.mods) content += moduleH(m, rowW) + ROW_GAP * s;
        p.max = Math.max(0, content - (bottom - top));
        p.target = Math.max(0, Math.min(p.max, p.target));
        p.scroll += (p.target - p.scroll) * Math.max(blend, 0.2F);

        Scissor.enable(x, top, p.w, bottom - top, 2);
        try {
            float ry = top - p.scroll;
            for (Module m : p.mods) {
                float h = moduleH(m, rowW);
                if (ry + h >= top && ry <= bottom) drawModule(m, rowX, ry, rowW, h, mx, my, top, bottom, blend);
                ry += h + ROW_GAP * s;
            }
        } finally {
            Scissor.disable();
        }
    }

    private void drawModule(Module m, float x, float y, float w, float h, float mx, float my, float top, float bottom, float blend) {
        boolean hover = in(mx, my, x, y, w, ROW * s) && my >= top && my < bottom;
        if (hover) hoveredModule = m;
        float hv = smooth("h" + m.getName(), hover ? 1 : 0, blend);
        float en = smooth("e" + m.getName(), m.isEnabled() ? 1 : 0, blend);

        int bg = ColorUtil.overCol(ColorUtil.overCol(ROW_OFF, ROW_HOVER, hv), ROW_ON, en);
        Draw.rect(x, y, w, h, a(bg, 0.9F), 2 * s);

        float fs = 5.9F * s;
        int tc = ColorUtil.overCol(ColorUtil.overCol(TEXT_OFF, TEXT_HOVER, hv), TEXT_ON, en);
        String name = bindModule == m ? "Нажми клавишу..." : m.getBigName();
        float ty = y + (ROW * s - Fonts.sf_regular.getHeight(fs)) / 2 + 0.4F * s;
        Fonts.sf_regular.drawFadingText(name, x + 3.5F * s, ty, w - 14 * s, a(tc, 1), fs);

        List<Setting<?>> list = settings(m);
        float right = x + w - 3.5F * s;
        if (!list.isEmpty()) {
            int lc = a(ColorUtil.overCol(0xFF9A9DA6, TEXT_ON, en), 0.85F);
            float cyc = y + ROW * s / 2;
            if (m.isExpanded()) {
                float bh = 4.2F * s;
                for (int i = -1; i <= 1; i++) Draw.rect(right - 2.1F * s + i * 1.45F * s, cyc - bh / 2, 0.6F * s, bh, lc);
            } else {
                float bw = 4.2F * s;
                for (int i = -1; i <= 1; i++) Draw.rect(right - bw, cyc + i * 1.45F * s - 0.3F * s, bw, 0.6F * s, lc);
            }
            right -= 7 * s;
        }
        if (hover && bindModule != m && m.getKey() > 0) {
            String k = keyName(m.getKey());
            float ks = 4.6F * s;
            Fonts.sf_regular.draw(k, right - Fonts.sf_regular.getWidth(k, ks), y + (ROW * s - Fonts.sf_regular.getHeight(ks)) / 2 + 0.4F * s, ks, a(0xFF7D808A, 1));
        }

        if (!m.isExpanded()) return;
        float sy = y + ROW * s;
        float sx = x + PAD_X * s, swd = w - PAD_X * 2 * s;
        for (Setting<?> st : list) {
            float sh = settingH(st, swd);
            if (sy + sh >= top && sy <= bottom) drawSetting(st, sx, sy, swd, mx, my);
            sy += sh + 2 * s;
        }
    }

    private void drawSetting(Setting<?> st, float x, float y, float w, float mx, float my) {
        Font f = Fonts.sf_regular;
        float fs = 4.9F * s;
        int nameC = a(0xFFB9BCC4, 1), dimC = a(0xFF8D9099, 1);
        if (st instanceof DelimiterSetting) { f.draw(st.getName(), x, y + 1.3F * s, fs, dimC); return; }
        f.drawFadingText(st.getName(), x, y + 1.2F * s, w - 16 * s, nameC, fs);

        if (st instanceof BooleanSetting b) {
            float box = 4.6F * s, bx = x + w - box, by = y + 1.3F * s;
            Draw.rect(bx, by, box, box, a(b.getValue() ? CHIP_ON : CHIP_OFF, 1), 1.2F * s);
            if (b.getValue()) Draw.rect(bx + 1.4F * s, by + 1.4F * s, box - 2.8F * s, box - 2.8F * s, a(0xFFDDE2FF, 1), 0.6F * s);
        } else if (st instanceof SliderSetting sl) {
            String v = num(sl.getValue(), sl.increment);
            f.draw(v, x + w - f.getWidth(v, fs), y + 1.2F * s, fs, dimC);
            float ty = y + 8F * s, pct = (sl.getValue() - sl.min) / Math.max(1e-6F, sl.max - sl.min);
            Draw.rect(x, ty, w, 1.2F * s, a(CHIP_OFF, 1), 0.6F * s);
            Draw.rect(x, ty, w * Math.max(0, Math.min(1, pct)), 1.2F * s, a(ACCENT, 1), 0.6F * s);
            Draw.rect(x + w * Math.max(0, Math.min(1, pct)) - 1.4F * s, ty - 0.9F * s, 2.8F * s, 2.8F * s, a(0xFFDDE2FF, 1), 1.4F * s);
        } else if (st instanceof ModeSetting || st instanceof MultiBooleanSetting) {
            List<String> values = chipValues(st);
            int on = 0;
            if (st instanceof ModeSetting md) on = md.getIndex() + 1;
            else for (BooleanSetting b : ((MultiBooleanSetting) st).getValues()) if (b.getValue()) on++;
            String cnt = on + " / " + values.size();
            f.draw(cnt, x + w - f.getWidth(cnt, fs), y + 1.2F * s, fs, dimC);
            List<float[]> c = chips(values, x, w);
            float cs = 4.4F * s;
            for (int i = 0; i < values.size(); i++) {
                float[] r = c.get(i);
                boolean sel = st instanceof ModeSetting md ? md.is(values.get(i)) : ((MultiBooleanSetting) st).getValue(values.get(i));
                float cy = y + LINE * s + r[1];
                boolean hv = in(mx, my, r[0], cy, r[2], CHIP_H * s);
                Draw.rect(r[0], cy, r[2], CHIP_H * s, a(sel ? CHIP_ON : (hv ? 0xFF464A55 : CHIP_OFF), 1), 1.5F * s);
                f.drawCentered(values.get(i), r[0] + r[2] / 2, cy + (CHIP_H * s - f.getHeight(cs)) / 2 + 0.3F * s, cs, a(sel ? 0xFFFFFFFF : 0xFFB0B3BB, 1));
            }
        } else if (st instanceof BindSetting bs) {
            String k = bindSetting == bs ? "..." : keyName(bs.getValue());
            f.draw(k, x + w - f.getWidth(k, fs), y + 1.2F * s, fs, dimC);
        } else if (st instanceof StringSetting ss) {
            boolean edit = editString == ss;
            String v = edit ? editBuffer + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : String.valueOf(ss.getValue());
            Draw.rect(x, y + LINE * s, w, 7 * s, a(edit ? 0xFF30333C : 0xFF22242B, 1), 1.5F * s);
            f.drawFadingText(v, x + 2 * s, y + LINE * s + 1.5F * s, w - 4 * s, a(0xFFD0D3DA, 1), 4.6F * s);
        } else if (st instanceof ButtonSetting) {
            f.draw(">", x + w - f.getWidth(">", fs), y + 1.2F * s, fs, dimC);
        }
    }


    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float mx = (float) (click.x() / fix), my = (float) (click.y() / fix);
        int button = click.button();
        if (bindModule != null) { bindModule = null; return true; }
        if (bindSetting != null) {
            if (button > 1 && bindSetting.allowMouse) bindSetting.set(button);
            bindSetting = null;
            return true;
        }
        if (editString != null) { editString.set(editBuffer); editString = null; }

        if (in(mx, my, searchX, searchY, SEARCH_W * s, SEARCH_H * s)) {
            if (button == 1) query = ""; else searchFocus = true;
            return true;
        }
        searchFocus = false;

        for (Panel p : panels) {
            float top = listTop(p), bottom = listBottom(p);
            if (!in(mx, my, p.x, p.y, p.w, p.h)) continue;
            if (my < top || my >= bottom) return true;
            float rowX = p.x + INSET * s, rowW = p.w - INSET * 2 * s;
            float y = top - p.scroll;
            for (Module m : p.mods) {
                float h = moduleH(m, rowW);
                if (my >= y && my < y + h) {
                    if (my < y + ROW * s) {
                        if (button == 0) m.toggle();
                        else if (button == 1 && !settings(m).isEmpty()) m.setExpanded(!m.isExpanded());
                        else if (button == 2) bindModule = m;
                        return true;
                    }
                    float sy = y + ROW * s, sx = rowX + PAD_X * s, swd = rowW - PAD_X * 2 * s;
                    for (Setting<?> st : settings(m)) {
                        float sh = settingH(st, swd);
                        if (my >= sy && my < sy + sh) { clickSetting(st, sx, sy, swd, mx, my, button); return true; }
                        sy += sh + 2 * s;
                    }
                    return true;
                }
                y += h + ROW_GAP * s;
            }
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    private void clickSetting(Setting<?> st, float x, float y, float w, float mx, float my, int button) {
        if (st instanceof BooleanSetting b) { if (button == 0) b.set(!b.getValue()); return; }
        if (st instanceof SliderSetting sl) { if (button == 0) { dragSlider = sl; dragX = x; dragW = w; } return; }
        if (st instanceof BindSetting bs) { if (button == 0) bindSetting = bs; else if (button == 1) bs.set(-1); return; }
        if (st instanceof StringSetting ss) { editString = ss; editBuffer = String.valueOf(ss.getValue()); return; }
        if (st instanceof ButtonSetting bt) { if (button == 0) bt.press(); return; }
        if (st instanceof ModeSetting || st instanceof MultiBooleanSetting) {
            List<String> values = chipValues(st);
            List<float[]> c = chips(values, x, w);
            for (int i = 0; i < values.size(); i++) {
                float[] r = c.get(i);
                if (in(mx, my, r[0], y + LINE * s + r[1], r[2], CHIP_H * s)) {
                    if (st instanceof ModeSetting md) md.set(values.get(i));
                    else { BooleanSetting b = ((MultiBooleanSetting) st).get(values.get(i)); b.set(!b.getValue()); }
                    return;
                }
            }
            if (st instanceof ModeSetting md && my < y + LINE * s && !md.values.isEmpty()) {
                int d = button == 1 ? -1 : 1;
                md.set(md.values.get(Math.floorMod(md.getIndex() + d, md.values.size())));
            }
        }
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragSlider = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        float mx = (float) (x / fix), my = (float) (y / fix);
        for (Panel p : panels) {
            if (in(mx, my, p.x, p.y, p.w, p.h)) {
                p.target = Math.max(0, Math.min(p.max, (float) (p.target - vertical * 14 * s)));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        boolean reset = key == 256 || key == 259 || key == 261;
        if (bindModule != null) {
            if (key != 341 && key != 345) { bindModule.setKey(reset ? -1 : key); bindModule = null; }
            return true;
        }
        if (bindSetting != null) { bindSetting.set(reset ? -1 : key); bindSetting = null; return true; }
        if (editString != null) {
            if (key == 257 || key == 335) { editString.set(editBuffer); editString = null; }
            else if (key == 256) editString = null;
            else if (key == 259 && !editBuffer.isEmpty()) editBuffer = editBuffer.substring(0, editBuffer.length() - 1);
            return true;
        }
        if (searchFocus) {
            if (key == 256) { if (query.isEmpty()) searchFocus = false; else query = ""; }
            else if (key == 257 || key == 335) searchFocus = false;
            else if (key == 259 && !query.isEmpty()) query = query.substring(0, query.length() - 1);
            return true;
        }
        ClickGui g = gui();
        if (key == 256 || (g != null && key == g.getKey())) { close(); return true; }
        return false;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!input.isValidChar()) return false;
        String ch = input.asString();
        if (editString != null) {
            if (!editString.isOnlyNumber() || ch.matches("[0-9.,-]+")) editBuffer += ch;
            return true;
        }
        if (searchFocus && query.length() < 32) { query += ch; return true; }
        return false;
    }

    @Override
    public void close() {
        if (closing) return;
        closing = true;
        closeTime = System.currentTimeMillis() - Math.max(0, 160 - (System.currentTimeMillis() - openTime));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() {
        bindModule = null; bindSetting = null; editString = null; dragSlider = null;
        searchFocus = false; closing = false;
        super.removed();
    }
}
