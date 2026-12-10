package dev.wtfpolar.screen;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.RenderTickCounter;
import dev.wtfpolar.Client;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.Setting;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.DelimiterSetting;
import dev.wtfpolar.module.api.settings.impl.ListSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.module.impl.display.ClickGui;
import dev.wtfpolar.screen.editor.OverlayEditor;
import dev.wtfpolar.screen.editor.OverlayEditors;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.Keyboard;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.other.GuiMusicPlayer;
import dev.wtfpolar.utils.other.GuiSounds;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.utils.render.Render2D;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.ScreenBlur;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DropdownScreen extends Menu {

    private static final Category[] CATS = {Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.PLAYER, Category.OTHER, Category.PVE};

    private static final float PANEL_W = 105;
    private static final float GAP = 8;
    private static final float HEADER_H = 32;
    private static final float PILL_H = 20;
    private static final float ROW_H = 17;
    private static final float SEARCH_W = 150;
    private static final float SEARCH_H = 21;

    private static final class Panel {
        final Category cat;
        float x, y, w, h;
        float scroll, target, max;
        final List<Module> mods = new ArrayList<>();
        Panel(Category c) { this.cat = c; }
    }

    private final List<Panel> panels = new ArrayList<>();
    private final Map<String, Float> sm = new HashMap<>();

    private String query = "";
    private boolean searchFocus;
    private long searchTypeTime;

    private Module bindMod;
    private BindSetting bindSet;
    private StringSetting strSet;
    private String strBuf = "";
    private SliderSetting dragSlider;
    private final ColorPicker dropdownPicker = new ColorPicker();
    private ColorSetting dragColor;
    private int dragBar;

    private float fix = 1;
    private long lastFrame;
    private float layoutW, layoutX, panelsY, panelH, searchX, searchY;
    private Module descModule;

    private String label(Category c) {
        return switch (c) {
            case COMBAT -> "Combat";
            case MOVEMENT -> "Movement";
            case RENDER -> "Render";
            case PLAYER -> "Player";
            case OTHER -> "Misc";
            case PVE -> "PVE";
        };
    }

    private boolean fx(String name) {
        ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
        return gui != null && gui.effect.getValue(name);
    }

    private float smooth(String key, float target, float speed) {
        Float v = sm.get(key);
        if (v == null) v = target;
        v += (target - v) * speed;
        if (Math.abs(target - v) < 0.001F) v = target;
        sm.put(key, v);
        return v;
    }

    private boolean hov(float mx, float my, float x, float y, float w, float h) {
        return MathUtil.isHovered(mx, my, x, y, w, h);
    }

    private String q() { return query.trim().toLowerCase(Locale.ROOT); }

    private boolean modShown(Module m, Category c) {
        if (m.getCategory() != c) return false;
        String s = q();
        if (s.isEmpty()) return true;
        String t = (m.getName() + " " + m.getBigName() + " " + m.getDesc()).toLowerCase(Locale.ROOT);
        return t.contains(s);
    }

    private List<Setting<?>> visSettings(Module m) {
        List<Setting<?>> out = new ArrayList<>();
        for (Setting<?> s : m.getSettings()) {
            try {
                if (s.getVisible().get()) out.add(s);
            } catch (Exception ignored) { out.add(s); }
        }
        return out;
    }

    private String keyName(int key) {
        if (key == -1) return "-";
        try {
            String n = Keyboard.keyName(key).replace("NONE", "-").replace("KEY_", "");
            if (n.length() > 6) n = n.substring(0, 6);
            return n;
        } catch (Exception e) { return "-"; }
    }

    @Override
    protected void init() {
        super.init();
        if (panels.isEmpty()) for (Category c : CATS) panels.add(new Panel(c));
        query = "";
        searchFocus = false;
        bindMod = null; bindSet = null; strSet = null;
        dropdownPicker.release();
        dragSlider = null; dragColor = null;
        lastFrame = System.nanoTime();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (exit && glomalAnim.isFinished()) { close(); GuiMusicPlayer.stop(); GuiSounds.close(); exit = false; }
        glomalAnim.update();
    }

    private void layout(float sw, float sh, float s) {
        layoutW = CATS.length * PANEL_W * s + (CATS.length - 1) * GAP * s;
        layoutX = (sw - layoutW) / 2;
        panelsY = 30 * s;
        searchX = (sw - SEARCH_W * s) / 2;
        searchY = sh - 32 * s;
        panelH = Math.max(120 * s, searchY - panelsY - 10 * s);
        for (int i = 0; i < panels.size(); i++) {
            Panel p = panels.get(i);
            p.x = layoutX + i * (PANEL_W * s + GAP * s);
            p.y = panelsY;
            p.w = PANEL_W * s;
            p.h = panelH;
        }
    }

    private float settingH(Setting<?> st, Module m, float w, float s) {
        if (st instanceof DelimiterSetting) return 12 * s;
        if (st instanceof SliderSetting) return 22 * s;
        if (st instanceof ModeSetting md) return 13 * s + md.values.size() * 11 * s;
        if (st instanceof MultiBooleanSetting mb) return 13 * s + mb.getValues().size() * 11 * s;
        if (st instanceof ColorSetting cs) return 17 * s;
        if (st instanceof ListSetting<?> ls) return 16 * s;
        return 14 * s;
    }

    private float modH(Module m, float w, float s) {
        float h = ROW_H * s;
        if (m.isExpanded()) {
            h += 3 * s;
            for (Setting<?> st : visSettings(m)) h += settingH(st, m, w - 12 * s, s) + 2 * s;
            h += 3 * s;
        }
        return h;
    }

    @Override
    public void renderOverlay(DrawContext context, RenderTickCounter ticks) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { super.renderOverlay(context, ticks); return; }

        float cur = (float) mc.getWindow().getScaleFactor();
        fix = 2F / cur;
        float sw = mc.getWindow().getScaledWidth() / fix;
        float sh = mc.getWindow().getScaledHeight() / fix;
        float mx = (float) (mc.mouse.getScaledX(mc.getWindow()) / fix);
        float my = (float) (mc.mouse.getScaledY(mc.getWindow()) / fix);

        dropdownPicker.beginFrame();
        float ga = glomalAnim.get();
        long now = System.nanoTime();
        float blend = 1 - (float) Math.exp(-18 * Math.min(0.1, (now - lastFrame) / 1e9));
        if (blend < 0.02F) blend = 0.02F;
        if (blend > 1) blend = 1;
        lastFrame = now;

        ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
        float s = gui != null ? Math.max(0.6F, gui.size.getValue()) : 1F;
        layout(sw, sh, s);
        descModule = null;

        float rise = (1 - ga) * 26 * s;

        Render2D.beginOverlay();
        try {
            if (context != null) context.getMatrices().pushMatrix();

            if (fx("Серый фон")) {  }
            if (fx("Размывать фон")) {

                ScreenBlur.capture(1);
                RenderUtil.Blur.blur(0, 0, sw, sh, ga, 0, ColorUtil.getColor(0, 0));
            }
            if (fx("Затемнять фон")) Draw.rect(0, 0, sw, sh, ColorUtil.replAlpha(0xAA080A10, ga));

            int total = 0;
            for (Panel p : panels) {
                p.mods.clear();
                for (Module m : Client.get().moduleManager().values()) if (modShown(m, p.cat)) { p.mods.add(m); total++; }

                float px = p.x, py = p.y - rise;

                Draw.glow(px, py, p.w, p.h, ColorUtil.replAlpha(0xFF000000, ga * 0.45F), 10 * s, 14, 1);
                Draw.rect(px, py, p.w, p.h, ColorUtil.replAlpha(ColorUtil.background(), ga * 0.94F), 10 * s);
                Draw.outline(px, py, p.w, p.h, 0.6F * s, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.09F), 10 * s);

                float pillX = px + 6 * s, pillY = py + 6 * s, pillW = p.w - 12 * s;
                Draw.rect(pillX, pillY, pillW, PILL_H * s, ColorUtil.replAlpha(selectedTheme.getRect_two(), ga), 5 * s);
                Draw.outline(pillX, pillY, pillW, PILL_H * s, 0.6F * s, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.14F), 5 * s);

                String catName = label(p.cat);
                float iconS = 8 * s;
                float nameW = Fonts.sf_medium.getWidth(catName, 7.5F * s);
                float rowW = iconS + 4 * s + nameW;
                float cx = pillX + (pillW - rowW) / 2;
                float cyMid = pillY + PILL_H * s / 2;

                Fonts.arbuz.drawCentered(p.cat.getIcon(), cx + iconS / 2, cyMid - iconS / 2 + 1 * s, iconS, ColorUtil.replAlpha(0xFFFFFFFF, ga));
                float textH = Fonts.sf_medium.getHeight(7.5F * s);
                Fonts.sf_medium.draw(catName, cx + iconS + 4 * s, cyMid - textH / 2 + 0.5F * s, 7.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, ga));

                float listTop = py + HEADER_H * s + 4 * s;
                float listBot = py + p.h - 6 * s;

                float content = 0;
                for (Module m : p.mods) content += modH(m, p.w, s) + 4 * s;
                p.max = Math.max(0, content - (listBot - listTop));
                p.target = MathUtil.clamp(p.target, 0, p.max);
                p.scroll += (p.target - p.scroll) * Math.max(blend, 0.18F);
                if (Math.abs(p.target - p.scroll) < 0.1F) p.scroll = p.target;

                Scissor.enable(px, listTop, p.w, listBot - listTop, 2);
                try {
                    float y = listTop - p.scroll;
                    for (Module m : p.mods) {
                        float mh = modH(m, p.w, s);
                        if (y + mh >= listTop && y <= listBot) drawModule(m, px + 6 * s, y, p.w - 12 * s, mh, mx, my, listTop, listBot, s, ga, blend, now);
                        y += mh + 4 * s;
                    }
                    if (p.mods.isEmpty()) {
                        Fonts.sf_regular.drawCentered("пусто", px + p.w / 2, listTop + 20 * s, 7 * s, ColorUtil.replAlpha(0xFF5E5E5E, ga));
                    }
                } finally { Scissor.disable(); }

                if (p.max > 1) {
                    float track = listBot - listTop;
                    float thumb = Math.max(14 * s, track * track / (p.max + track));
                    float ty = listTop + (track - thumb) * (p.max <= 0 ? 0 : p.scroll / p.max);
                    Draw.rect(px + p.w - 4 * s, listTop + 2 * s, 1.5F * s, track - 4 * s, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.08F), 1 * s);
                    Draw.rect(px + p.w - 4 * s, ty, 1.5F * s, thumb, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.30F), 1 * s);
                }
            }

            if (descModule != null) {
                String d = descModule.getDesc();
                if (d != null && !d.isEmpty()) {
                    float fs = 7 * s;
                    float tw = Fonts.sf_regular.getWidth(d, fs);
                    float bw = tw + 22 * s;
                    float bh = 15 * s;
                    float bx = (sw - bw) / 2;
                    float by = panelsY - bh - 5 * s - rise;
                    Draw.rect(bx, by, bw, bh, ColorUtil.replAlpha(0xFF181818, ga * 0.94F), 5 * s);
                    Draw.outline(bx, by, bw, bh, 0.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.12F), 5 * s);
                    Fonts.sf_regular.drawCentered(d, sw / 2, by + (bh - Fonts.sf_regular.getHeight(fs)) / 2, fs, ColorUtil.replAlpha(0xFFD8D8D8, ga));
                }
            }

            float sx = searchX, sy = searchY - rise * 0.4F;
            Draw.rect(sx, sy, SEARCH_W * s, SEARCH_H * s, ColorUtil.replAlpha(0xFF181818, ga * 0.94F), 7 * s);
            Draw.outline(sx, sy, SEARCH_W * s, SEARCH_H * s, 0.6F * s,
                    ColorUtil.replAlpha(0xFFFFFFFF, ga * (searchFocus ? 0.30F : 0.12F)), 7 * s);
            String shown = query.isEmpty() && !searchFocus ? "Найти модуль..." : query + (searchFocus && now / 500_000_000L % 2 == 0 ? "|" : "");
            Fonts.sf_regular.drawFadingText(shown, sx + 10 * s, sy + 6.5F * s, SEARCH_W * s - 30 * s, ColorUtil.replAlpha(0xFF9A9A9A, ga), 6.5F * s);

            float lx = sx + SEARCH_W * s - 13 * s, lc = sy + SEARCH_H * s / 2;
            Draw.outline(lx - 4 * s, lc - 4 * s, 6 * s, 6 * s, 0.8F * s, ColorUtil.replAlpha(0xFF7A7A7A, ga), 3 * s);
            stroke(lx + 1.2F * s, lc + 1.2F * s, lx + 4.2F * s, lc + 4.2F * s, 1.0F * s, ColorUtil.replAlpha(0xFF7A7A7A, ga));

            dropdownPicker.render(mx, my);
            if (context != null) context.getMatrices().popMatrix();
        } finally { Render2D.endOverlay(); }
    }

    private void drawToggler(float x, float y, float w, float h, float t, float s, float a) {
        int pill = ColorUtil.overCol(ColorUtil.replAlpha(0xFF333333, a), ColorUtil.replAlpha(ColorUtil.client(), a), t);
        Draw.rect(x, y, w, h, pill, h / 2);
        float kd = h - 2.4F * s;
        float kx = x + 1.2F * s + (w - 2.4F * s - kd) * t;
        int knob = ColorUtil.overCol(ColorUtil.replAlpha(0xFF8A8A8A, a), ColorUtil.replAlpha(0xFF181818, a), t);
        Draw.rect(kx, y + 1.2F * s, kd, kd, knob, kd / 2);
    }

    private void drawCheck(float x, float y, float size, float s, int color) {
        float x1 = x + size * 0.22F, y1 = y + size * 0.54F;
        float x2 = x + size * 0.43F, y2 = y + size * 0.72F;
        float x3 = x + size * 0.80F, y3 = y + size * 0.26F;
        float dot = Math.max(0.8F * s, size * 0.16F);
        stroke(x1, y1, x2, y2, dot, color);
        stroke(x2, y2, x3, y3, dot, color);
    }

    private void stroke(float ax, float ay, float bx, float by, float dot, int color) {
        float len = (float) Math.hypot(bx - ax, by - ay);
        int steps = Math.max(1, (int) Math.ceil(len / (dot * 0.45F)));
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            Draw.rect(ax + (bx - ax) * t - dot / 2, ay + (by - ay) * t - dot / 2, dot, dot, color, dot / 2);
        }
    }

    private void marquee(Font f, String text, float x, float y, float maxW, float size, int color, String key, long now, boolean active, float s) {
        float w = f.getWidth(text, size);
        if (w <= maxW + 0.5F) { f.draw(text, x, y, size, color); return; }
        if (!active) { f.drawFadingText(text, x, y, maxW, color, size); return; }
        float over = w - maxW;
        float speed = 22 * s;
        float pause = 1.1F;
        float phase = ((key.hashCode() & 0xFF) / 255F) * 4F;
        float run = over / speed;
        float tt = (float) (now / 1e9 + phase) % (2 * pause + 2 * run);
        float off;
        if (tt < pause) off = 0;
        else if (tt < pause + run) off = (tt - pause) * speed;
        else if (tt < 2 * pause + run) off = over;
        else off = over - (tt - 2 * pause - run) * speed;
        Scissor.enable(x, y - 2 * s, maxW, size + 5 * s, 2);
        try { f.draw(text, x - off, y, size, color); } finally { Scissor.disable(); }
    }

    private void drawModule(Module m, float x, float y, float w, float h, float mx, float my,
                            float top, float bot, float s, float ga, float blend, long now) {
        boolean hovered = hov(mx, my, x, y, w, ROW_H * s) && my >= top && my < bot;
        if (hovered) descModule = m;
        float hv = smooth("h:" + m.getName(), hovered ? 1 : 0, blend);
        float en = smooth("e:" + m.getName(), m.isEnabled() ? 1 : 0, blend);
        float ex = smooth("x:" + m.getName(), m.isExpanded() ? 1 : 0, blend);

        int bg = ColorUtil.overCol(ColorUtil.replAlpha(0xFF1B1B1B, ga), ColorUtil.replAlpha(0xFF232323, ga), hv);
        Draw.rect(x, y, w, h, ColorUtil.replAlpha(bg, ga), 5 * s);
        Draw.outline(x, y, w, h, 0.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, ga * (0.09F + 0.08F * Math.max(en, hv))), 5 * s);

        boolean binding = bindMod == m;
        String nm = binding ? "Нажми клавишу..." : m.getBigName();
        int nc = ColorUtil.overCol(ColorUtil.replAlpha(0xFF8A8A8A, ga), ColorUtil.replAlpha(0xFFFFFFFF, ga), Math.max(en, hv * 0.6F));
        marquee(Fonts.sf_medium, nm, x + 5 * s, y + 4.5F * s, w - 46 * s, 6.5F * s, nc, "m:" + m.getName(), now, hovered, s);

        float pw = 12 * s, ph = 7 * s;
        float px = x + w - pw - 5 * s, py = y + (ROW_H * s - ph) / 2;
        drawToggler(px, py, pw, ph, en, s, ga);

        String kb = keyName(m.getKey());
        if (binding || hovered) {
            String ks = binding ? "..." : kb;
            float kw = Fonts.sf_regular.getWidth(ks, 6 * s) + 6 * s;
            float kx = px - 5 * s - kw, ky = py - 1 * s;
            Draw.rect(kx, ky, kw, ph + 2 * s, ColorUtil.replAlpha(0xFF101010, ga), 3 * s);
            if (binding) Draw.outline(kx, ky, kw, ph + 2 * s, 0.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.5F), 3 * s);
            Fonts.sf_regular.drawCentered(ks, kx + kw / 2, ky + 1 * s, 6 * s, ColorUtil.replAlpha(0xFF9A9A9A, ga));
        }

        if (ex > 0.02F && m.isExpanded()) {
            Draw.rect(x + 8 * s, y + ROW_H * s + 1 * s, w - 16 * s, 0.5F, ColorUtil.replAlpha(0xFFFFFFFF, ga * 0.10F * ex));
            float sy = y + ROW_H * s + 4 * s;
            for (Setting<?> st : visSettings(m)) {
                float sh = settingH(st, m, w - 12 * s, s);
                if (sy + sh >= top && sy <= bot) drawSetting(st, m, x + 6 * s, sy, w - 12 * s, sh, mx, my, s, ga * ex, blend, now);
                sy += sh + 2 * s;
            }
        }
    }

    private void drawSetting(Setting<?> st, Module m, float x, float y, float w, float h, float mx, float my, float s, float a, float blend, long now) {
        if (a < 0.03F) return;
        boolean hovered = hov(mx, my, x, y, w, h);

        if (st instanceof DelimiterSetting d) {
            Fonts.sf_regular.drawCentered(d.getName(), x + w / 2, y + 3 * s, 6 * s, ColorUtil.replAlpha(0xFF6E6E6E, a));
            return;
        }
        if (st instanceof BooleanSetting b) {
            float t = smooth("b:" + m.getName() + b.getName(), b.getValue() ? 1 : 0, blend);
            marquee(Fonts.sf_regular, b.getName(), x + 2 * s, y + 3.5F * s, w - 22 * s, 6.5F * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "n:" + m.getName() + b.getName(), now, hovered, s);
            drawToggler(x + w - 14 * s, y + (h - 7 * s) / 2, 12 * s, 7 * s, t, s, a);
            return;
        }
        if (st instanceof SliderSetting sl) {
            float p = MathUtil.clamp((sl.getValue() - sl.min) / Math.max(1e-5F, sl.max - sl.min), 0, 1);
            String v = String.valueOf(Math.round(sl.getValue() * 100.0) / 100.0);
            marquee(Fonts.sf_regular, sl.getName(), x + 2 * s, y + 2 * s, w - 34 * s, 6.5F * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "n:" + m.getName() + sl.getName(), now, hovered, s);
            Fonts.sf_regular.draw(v, x + w - 2 * s - Fonts.sf_regular.getWidth(v, 6 * s), y + 2 * s, 6 * s, ColorUtil.replAlpha(0xFF8A8A8A, a));
            float bw = w - 4 * s, by = y + 13.5F * s;
            Draw.rect(x + 2 * s, by, bw, 2.5F * s, ColorUtil.replAlpha(0xFF333333, a), 1.5F * s);
            Draw.rect(x + 2 * s, by, bw * p, 2.5F * s, ColorUtil.replAlpha(0xFFF2F2F2, a), 1.5F * s);
            Draw.rect(x + 2 * s + bw * p - 2.5F * s, by - 2.5F * s, 5 * s, 7.5F * s, ColorUtil.replAlpha(0xFFF2F2F2, a), 3 * s);
            return;
        }
        if (st instanceof ModeSetting md) {
            marquee(Fonts.sf_regular, md.getName(), x + 2 * s, y + 2 * s, w - 40 * s, 6 * s, ColorUtil.replAlpha(0xFF8A8A8A, a), "n:" + m.getName() + md.getName(), now, hovered, s);
            marquee(Fonts.sf_regular, md.getValue(), x + w - 2 * s - Math.min(Fonts.sf_regular.getWidth(md.getValue(), 6 * s), w * 0.45F), y + 2 * s, w * 0.45F, 6 * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "v:" + m.getName() + md.getName(), now, hovered, s);
            float cy = y + 13 * s;
            for (String v : md.values) {
                boolean sel = v.equals(md.getValue());
                float r = 3.5F * s;
                Draw.rect(x + 2 * s, cy + 1 * s, r * 2, r * 2, ColorUtil.replAlpha(0xFF2B2B2B, a), r);
                Draw.outline(x + 2 * s, cy + 1 * s, r * 2, r * 2, 0.5F * s, ColorUtil.replAlpha(0xFF6E6E6E, a), r);
                if (sel) Draw.rect(x + 2 * s + r - 1.5F * s, cy + 1 * s + r - 1.5F * s, 3 * s, 3 * s, ColorUtil.replAlpha(0xFFF2F2F2, a), 1.5F * s);
                marquee(Fonts.sf_regular, v, x + 11 * s, cy, w - 13 * s, 6 * s, ColorUtil.replAlpha(sel ? 0xFFFFFFFF : 0xFF8A8A8A, a), "o:" + m.getName() + md.getName() + v, now, hov(mx, my, x, cy - 1 * s, w, 11 * s), s);
                cy += 11 * s;
            }
            return;
        }
        if (st instanceof MultiBooleanSetting mb) {
            marquee(Fonts.sf_regular, mb.getName(), x + 2 * s, y + 2 * s, w - 4 * s, 6 * s, ColorUtil.replAlpha(0xFF8A8A8A, a), "n:" + m.getName() + mb.getName(), now, hovered, s);
            float cy = y + 13 * s;
            for (BooleanSetting b : mb.getValues()) {
                boolean sel = b.getValue();
                float bs = 7 * s;
                if (sel) {
                    Draw.rect(x + 2 * s, cy + 1 * s, bs, bs, ColorUtil.replAlpha(0xFFF2F2F2, a), 2 * s);
                    drawCheck(x + 2 * s, cy + 1 * s, bs, s, ColorUtil.replAlpha(0xFF181818, a));
                } else {
                    Draw.rect(x + 2 * s, cy + 1 * s, bs, bs, ColorUtil.replAlpha(0xFF2B2B2B, a), 2 * s);
                    Draw.outline(x + 2 * s, cy + 1 * s, bs, bs, 0.5F * s, ColorUtil.replAlpha(0xFF6E6E6E, a), 2 * s);
                }
                marquee(Fonts.sf_regular, b.getName(), x + 11 * s, cy, w - 13 * s, 6 * s, ColorUtil.replAlpha(sel ? 0xFFFFFFFF : 0xFF8A8A8A, a), "o:" + m.getName() + mb.getName() + b.getName(), now, hov(mx, my, x, cy - 1 * s, w, 11 * s), s);
                cy += 11 * s;
            }
            return;
        }
        if (st instanceof BindSetting bs) {
            boolean act = bindSet == bs;
            String ks = act ? "..." : keyName(bs.get());
            marquee(Fonts.sf_regular, bs.getName(), x + 2 * s, y + 3.5F * s, w - 40 * s, 6.5F * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "n:" + m.getName() + bs.getName(), now, hovered, s);
            float kw = Fonts.sf_regular.getWidth(ks, 6 * s) + 10 * s;
            Draw.rect(x + w - kw - 2 * s, y + 2 * s, kw, 11 * s, ColorUtil.replAlpha(0xFF101010, a), 3 * s);
            if (act) Draw.outline(x + w - kw - 2 * s, y + 2 * s, kw, 11 * s, 0.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, a * 0.5F), 3 * s);
            Fonts.sf_regular.drawCentered(ks, x + w - kw / 2 - 2 * s, y + 4 * s, 6 * s, ColorUtil.replAlpha(0xFF9A9A9A, a));
            return;
        }
        if (st instanceof StringSetting ss) {
            boolean act = strSet == ss;
            String v = act ? strBuf : ss.getValue();
            if (v.isEmpty()) v = "...";
            marquee(Fonts.sf_regular, ss.getName(), x + 2 * s, y + 3.5F * s, w - 60 * s, 6.5F * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "n:" + m.getName() + ss.getName(), now, hovered, s);
            float kw = Math.min(w * 0.5F, Fonts.sf_regular.getWidth(v, 6 * s) + 10 * s);
            Draw.rect(x + w - kw - 2 * s, y + 2 * s, kw, 11 * s, ColorUtil.replAlpha(0xFF101010, a), 3 * s);
            if (act) Draw.outline(x + w - kw - 2 * s, y + 2 * s, kw, 11 * s, 0.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, a * 0.5F), 3 * s);
            marquee(Fonts.sf_regular, v, x + w - kw + 3 * s, y + 4 * s, kw - 6 * s, 6 * s, ColorUtil.replAlpha(0xFF9A9A9A, a), "v:" + m.getName() + ss.getName(), now, hovered, s);
            return;
        }
        if (st instanceof ButtonSetting bt) {
            float hh = hov(mx, my, x, y, w, h) ? 1 : 0;
            Draw.rect(x + 2 * s, y + 1.5F * s, w - 4 * s, 12 * s, ColorUtil.replAlpha(ColorUtil.overCol(0xFF232323, 0xFF3A3A3A, hh), a), 3 * s);
            Fonts.sf_regular.drawCentered(bt.getName(), x + w / 2, y + 4 * s, 6.5F * s, ColorUtil.replAlpha(0xFFFFFFFF, a));
            return;
        }
        if (st instanceof ColorSetting cs) {
            marquee(Fonts.sf_regular, cs.getName(), x + 2 * s, y + 3.5F * s, w - 26 * s, 6.5F * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "n:" + m.getName() + cs.getName(), now, hovered, s);
            dropdownPicker.button(cs, x + w - 15*s, y + 2*s, s, mc.getWindow().getScaledWidth()/fix, mc.getWindow().getScaledHeight()/fix);
            return;
        }
        if (st instanceof ListSetting<?> ls) {
            String cur = String.valueOf(ls.getValue());
            marquee(Fonts.sf_regular, ls.getName(), x + 2 * s, y + 3.5F * s, w - 50 * s, 6.5F * s, ColorUtil.replAlpha(0xFFD8D8D8, a), "n:" + m.getName() + ls.getName(), now, hovered, s);
            marquee(Fonts.sf_regular, "< " + cur + " >", x + w - 2 * s - Math.min(Fonts.sf_regular.getWidth("< " + cur + " >", 6 * s), w * 0.5F), y + 3.5F * s, w * 0.5F, 6 * s, ColorUtil.replAlpha(0xFFF2F2F2, a), "v:" + m.getName() + ls.getName(), now, hovered, s);
            return;
        }
        Fonts.sf_regular.drawFadingText(st.getName(), x + 2 * s, y + 3.5F * s, w - 4 * s, ColorUtil.replAlpha(0xFF6E6E6E, a), 6 * s);
    }

    private Panel panelAt(float mx, float my) {
        for (Panel p : panels) if (hov(mx, my, p.x, p.y, p.w, p.h)) return p;
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) return ed.mouseClicked((float) (click.x() / fix), (float) (click.y() / fix), click.button());
        float mx = (float) (click.x() / fix), my = (float) (click.y() / fix);
        ClickGui g = Client.get().moduleManager().get(ClickGui.class);
        float s = g != null ? Math.max(0.6F, g.size.getValue()) : 1F;

        if (dropdownPicker.click(mx, my, click.button())) return true;
        if (bindMod != null) { bindMod = null; GuiSounds.bindReset(); return true; }
        if (bindSet != null) {
            if (click.button() != 0 && click.button() != 1 && bindSet.allowMouse) { bindSet.set(click.button()); GuiSounds.bindSet(); }
            else GuiSounds.bindReset();
            bindSet = null; return true;
        }
        if (strSet != null) { strSet.set(strBuf); strSet = null; GuiSounds.editCommit(); }

        if (hov(mx, my, searchX, searchY, SEARCH_W * s, SEARCH_H * s)) {
            if (click.button() == 1) { query = ""; GuiSounds.searchClear(); }
            else if (click.button() == 0) { searchFocus = true; searchTypeTime = System.currentTimeMillis(); GuiSounds.editStart(); }
            return true;
        }
        searchFocus = false;

        for (Panel p : panels) {
            float listTop = p.y + HEADER_H * s + 4 * s;
            float listBot = p.y + p.h - 6 * s;
            if (!hov(mx, my, p.x, p.y, p.w, p.h)) continue;
            if (my < listTop || my >= listBot) continue;
            float y = listTop - p.scroll;
            for (Module m : p.mods) {
                float mh = modH(m, p.w, s);
                if (my >= y && my < y + mh) {
                    float x = p.x + 6 * s, w = p.w - 12 * s;

                    if (my < y + ROW_H * s) {
                        float pw = 12 * s, px = x + w - pw - 5 * s;
                        float kw = Fonts.sf_regular.getWidth(keyName(m.getKey()), 6 * s) + 6 * s;
                        boolean onKey = hov(mx, my, px - 5 * s - kw, y, kw + 4 * s, ROW_H * s);
                        if (click.button() == 2 || (click.button() == 0 && onKey)) { bindMod = m; GuiSounds.bindStart(); return true; }
                        if (click.button() == 0) { m.toggle(); GuiSounds.toggle(m.isEnabled()); return true; }
                        if (click.button() == 1) {
                            if (!visSettings(m).isEmpty()) { m.setExpanded(!m.isExpanded()); GuiSounds.expand(m.isExpanded()); }
                            return true;
                        }
                    } else if (m.isExpanded()) {
                        float sy = y + ROW_H * s + 4 * s;
                        for (Setting<?> st : visSettings(m)) {
                            float sh = settingH(st, m, w - 12 * s, s);
                            if (my >= sy && my < sy + sh && clickSetting(st, m, x + 6 * s, sy, w - 12 * s, sh, mx, my, s, click.button())) return true;
                            sy += sh + 2 * s;
                        }
                    }
                    return true;
                }
                y += mh + 4 * s;
            }
            return true;
        }
        return false;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private boolean clickSetting(Setting<?> st, Module m, float x, float y, float w, float h, float mx, float my, float s, int btn) {
        if (btn != 0 && btn != 1) return false;
        if (st instanceof BooleanSetting b) {
            if (btn == 0) { b.set(!b.getValue()); GuiSounds.toggle(b.getValue()); return true; }
            return false;
        }
        if (st instanceof SliderSetting sl) {
            if (btn == 0 && hov(mx, my, x, y, w, h)) { dragSlider = sl; GuiSounds.sliderGrab(); applySlider(sl, x, w, s, mx); return true; }
            return false;
        }
        if (st instanceof ModeSetting md) {
            float cy = y + 13 * s;
            int idx = 0;
            for (String v : md.values) {
                if (hov(mx, my, x, cy - 1 * s, w, 11 * s)) {
                    if (!v.equals(md.getValue())) {
                        md.set(v);
                        if (m instanceof ClickGui clickGui && md == clickGui.theme) clickGui.applyTheme();
                        GuiSounds.chip(idx, md.values.size());
                    }
                    return true;
                }
                cy += 11 * s; idx++;
            }

            if (btn == 0 && hov(mx, my, x, y, w, 12 * s)) {
                int n = (md.getIndex() + 1) % md.values.size();
                md.set(md.values.get(n));
                if (m instanceof ClickGui clickGui && md == clickGui.theme) clickGui.applyTheme();
                GuiSounds.chip(n, md.values.size()); return true;
            }
            return false;
        }
        if (st instanceof MultiBooleanSetting mb) {
            float cy = y + 13 * s;
            for (BooleanSetting b : mb.getValues()) {
                if (hov(mx, my, x, cy - 1 * s, w, 11 * s)) { b.set(!b.getValue()); GuiSounds.chipMulti(b.getValue()); return true; }
                cy += 11 * s;
            }
            return false;
        }
        if (st instanceof BindSetting bs) {
            if (btn == 0) { bindSet = bs; GuiSounds.bindStart(); return true; }
            return false;
        }
        if (st instanceof StringSetting ss) {
            if (btn == 0) { strSet = ss; strBuf = ss.getValue(); GuiSounds.editStart(); return true; }
            return false;
        }
        if (st instanceof ButtonSetting bt) {
            if (btn == 0) { bt.press(); GuiSounds.button(); return true; }
            return false;
        }
        if (st instanceof ColorSetting cs) {
            if (btn == 0 && hov(mx, my, x+w-15*s, y, 14*s, 15*s)) { dropdownPicker.toggle(cs); GuiSounds.picker(cs.pickerOpen); return true; }
            return false;
        }
        if (st instanceof ListSetting ls) {
            int n = ls.values.size();
            if (n > 1) {
                int i = ls.getIndex() + (btn == 1 ? n - 1 : 1);
                ls.setAsObject(ls.values.get(i % n)); GuiSounds.chip(i % n, n);
            }
            return true;
        }
        return false;
    }

    private void applySlider(SliderSetting sl, float x, float w, float s, float mx) {
        float bw = w - 4 * s;
        float p = MathUtil.clamp((mx - (x + 2 * s)) / Math.max(1, bw), 0, 1);
        float v = MathUtil.clamp(MathUtil.round(sl.min + (sl.max - sl.min) * p, sl.increment), sl.min, sl.max);
        if (v != sl.getValue()) { sl.set(v); GuiSounds.sliderTick(p); }
    }

    private void applyColor(ColorSetting cs, int bar, float bx, float bw, float mx) {
        int col = cs.getValue();
        float[] hsb = java.awt.Color.RGBtoHSB((col >> 16) & 0xFF, (col >> 8) & 0xFF, col & 0xFF, null);
        float t = MathUtil.clamp((mx - bx) / Math.max(1, bw), 0, 1);
        float[] nh = {hsb[0], hsb[1], hsb[2]};
        nh[bar] = t;
        int rgb = java.awt.Color.HSBtoRGB(nh[0], nh[1], nh[2]);
        cs.set((col & 0xFF000000) | (rgb & 0x00FFFFFF));
        GuiSounds.colorTick(t);
    }

    @Override
    public boolean mouseReleased(Click click) {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) return ed.mouseReleased(click.button());
        if (dragSlider != null || dragColor != null) GuiSounds.sliderRelease();
        dropdownPicker.release();
        dragSlider = null; dragColor = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) return ed.mouseDragged((float) (dx / fix), (float) (dy / fix));
        if (dragSlider == null && dragColor == null) return true;
        float mx = (float) (click.x() / fix), my = (float) (click.y() / fix);
        ClickGui g = Client.get().moduleManager().get(ClickGui.class);
        float s = g != null ? Math.max(0.6F, g.size.getValue()) : 1F;
        for (Panel p : panels) {
            if (!hov(mx, my, p.x - 20 * s, p.y - 20 * s, p.w + 40 * s, p.h + 40 * s)) continue;
            float y = p.y + HEADER_H * s + 4 * s - p.scroll;
            for (Module m : p.mods) {
                float mh = modH(m, p.w, s);
                if (!m.isExpanded()) { y += mh + 4 * s; continue; }
                float x = p.x + 6 * s, w = p.w - 12 * s;
                float sy = y + ROW_H * s + 4 * s;
                for (Setting<?> st : visSettings(m)) {
                    float sh = settingH(st, m, w - 12 * s, s);
                    float sx = x + 6 * s, sw = w - 12 * s;
                    if (st == dragSlider && st instanceof SliderSetting sl) applySlider(sl, sx, sw, s, mx);
                    if (st == dragColor && st instanceof ColorSetting cs) {
                        float bx = sx + 2 * s, bw = sw - 4 * s;
                        applyColor(cs, dragBar, bx, bw, mx);
                    }
                    sy += sh + 2 * s;
                }
                y += mh + 4 * s;
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double rx, double ry, double hx, double vy) {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) return ed.mouseScrolled((float) (rx / fix), (float) (ry / fix), vy);
        float mx = (float) (rx / fix), my = (float) (ry / fix);
        ClickGui g = Client.get().moduleManager().get(ClickGui.class);
        float s = g != null ? Math.max(0.6F, g.size.getValue()) : 1F;
        Panel p = panelAt(mx, my);
        if (p != null) {
            float before = p.target;
            p.target = MathUtil.clamp((float) (p.target - vy * 22 * s), 0, p.max);
            if (p.target != before) GuiSounds.scroll();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) {
            if (input.key() == 256) { ed.saveAndExit(); return true; }
            return super.keyPressed(input);
        }
        int key = input.key();
        if (bindMod != null) {
            if (key != 341 && key != 345) {
                boolean reset = key == 256 || key == 259 || key == 261;
                bindMod.setKey(reset ? -1 : key);
                if (reset) GuiSounds.bindReset(); else GuiSounds.bindSet();
                bindMod = null;
            }
            return true;
        }
        if (bindSet != null) {
            boolean reset = key == 256 || key == 259 || key == 261;
            bindSet.set(reset ? -1 : key);
            if (reset) GuiSounds.bindReset(); else GuiSounds.bindSet();
            bindSet = null;
            return true;
        }
        if (searchFocus) {
            if (key == 256) { if (!query.isEmpty()) { query = ""; GuiSounds.searchClear(); } else searchFocus = false; }
            else if (key == 257 || key == 335) { searchFocus = false; GuiSounds.editCommit(); }
            else if (key == 259 && !query.isEmpty()) { query = query.substring(0, query.offsetByCodePoints(query.length(), -1)); GuiSounds.erase(); }
            return true;
        }
        if (strSet != null) {
            if (key == 257 || key == 335) { strSet.set(strBuf); strSet = null; GuiSounds.editCommit(); }
            else if (key == 256) { strSet = null; GuiSounds.editCancel(); }
            else if (key == 259 && !strBuf.isEmpty()) { strBuf = strBuf.substring(0, strBuf.offsetByCodePoints(strBuf.length(), -1)); GuiSounds.erase(); }
            return true;
        }
        if (key == 256 || key == Client.get().moduleManager().get(ClickGui.class).getKey()) { close(); return true; }
        return false;
    }

    @Override
    public boolean charTyped(CharInput input) {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) return super.charTyped(input);
        if (!input.isValidChar()) return false;
        if (searchFocus) {
            if (query.length() < 32) { query += input.asString(); searchTypeTime = System.currentTimeMillis(); GuiSounds.type(); }
            return true;
        }
        if (strSet != null) {
            String ch = input.asString();
            if (!strSet.isOnlyNumber() || ch.matches("[0-9.,-]+")) { strBuf += ch; GuiSounds.type(); }
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public boolean shouldCloseOnEsc() {
        OverlayEditor ed = OverlayEditors.active();
        if (ed != null) { ed.saveAndExit(); return false; }
        if (bindMod != null || bindSet != null || strSet != null) return false;
        if (!exit) {
            glomalAnim.run(0, 0.25F, Easings.SINE_IN);
            exit = true;
            GuiSounds.close();
        }
        return false;
    }

    @Override
    public void removed() {
        dropdownPicker.close();
        bindMod = null; bindSet = null; strSet = null;
        dropdownPicker.release();
        dragSlider = null; dragColor = null;
        searchFocus = false;
        GuiMusicPlayer.stop();
        GuiSounds.close();
        super.removed();
    }
}
