package dev.wtfpolar.module.impl.display;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.joml.Vector2f;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.DragSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.ScreenBlur;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

@ModuleInfo(name = "Scoreboard", desc = "Кастомный скорборд с блюром", category = Category.RENDER)
public class CustomScoreboard extends Module {

    private static CustomScoreboard instance;

    public final DragSetting drag = new DragSetting(this, "Scoreboard", new Vector2f(-1, -1));

    private static final float PAD_X = 9f;
    private static final float PAD_Y = 8f;
    private static final float RADIUS = 11f;
    private static final float TITLE_SIZE = 8.5f;
    private static final float LINE_SIZE = 7f;
    private static final float LINE_H = 10.5f;
    private static final float BLANK_H = 5f;
    private static final float MIN_W = 96f;
    private static final int DEFAULT_COLOR = 0xFFE8E8EE;

    private static final Comparator<ScoreboardEntry> ORDER = Comparator
            .comparingInt(ScoreboardEntry::value).reversed()
            .thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);

    public CustomScoreboard() {
        instance = this;
    }

    @Override
    protected void onDisable() {
        drag.active = false;
    }

    public static boolean replacesVanilla() {
        return instance != null && instance.isEnabled();
    }

    @EventHandler
    public void onDisplay(EventDisplay e) {
        if (mc.world == null || mc.player == null) return;
        Scoreboard sb = mc.world.getScoreboard();
        ScoreboardObjective objective = sb.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) {
            drag.active = false;
            return;
        }
        drag.active = true;

        Font titleFont = Fonts.sf_bold;
        Font font = Fonts.sf_medium;

        List<Seg> title = firstLine(objective.getDisplayName());
        float titleW = width(titleFont, title, TITLE_SIZE);

        List<Line> lines = new ArrayList<>();
        float contentW = titleW;
        List<ScoreboardEntry> entries = sb.getScoreboardEntries(objective).stream()
                .filter(en -> !en.hidden())
                .sorted(ORDER)
                .limit(15)
                .toList();
        for (ScoreboardEntry entry : entries) {
            Team team = sb.getScoreHolderTeam(entry.owner());
            Line line = toLine(firstLine(Team.decorateName(team, entry.name())));
            lines.add(line);
            contentW = Math.max(contentW, width(font, line.segs, LINE_SIZE));
        }
        while (!lines.isEmpty() && lines.get(0).blank()) lines.remove(0);
        while (!lines.isEmpty() && lines.get(lines.size() - 1).blank()) lines.remove(lines.size() - 1);

        float linesH = 0;
        for (Line line : lines) linesH += line.blank() ? BLANK_H : LINE_H;
        float w = Math.max(MIN_W, contentW + PAD_X * 2);
        float h = PAD_Y + TITLE_SIZE + 9f + linesH + PAD_Y - 2f;

        if (drag.position.x < 0 || drag.position.y < 0) {
            float scaleFix = 2f / (float) mc.getWindow().getScaleFactor();
            float sw = mc.getWindow().getScaledWidth() / scaleFix;
            float sh = mc.getWindow().getScaledHeight() / scaleFix;
            drag.set(new Vector2f(sw - w - 8f, sh / 2f - h / 2f));
        }
        float x = drag.position.x;
        float y = drag.position.y;
        drag.size.set(w, h);

        int tint = ColorUtil.getColor(0, 0, 0, 150);
        if (ScreenBlur.isBlurAllowed()) {
            RenderUtil.Blur.blur(x, y, w, h, 1f, RADIUS, tint);
        } else {
            RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.getColor(0, 0, 0, 185), RADIUS);
        }
        RenderUtil.Render2D.outline(x, y, w, h, 0.5f, ColorUtil.getColor(255, 255, 255, 24), RADIUS);

        float ty = y + PAD_Y;
        drawSegments(titleFont, title, x + (w - titleW) / 2f, ty, TITLE_SIZE);
        float lineY = ty + TITLE_SIZE + 4f;
        float lineW = Math.min(w - PAD_X * 2, Math.max(40f, titleW + 16f));
        int accent = ColorUtil.client();
        RenderUtil.Render2D.rect(x + (w - lineW) / 2f, lineY, lineW, 1f, ColorUtil.replAlpha(accent, 0.85f), 0.5f);

        float ly = lineY + 5f;
        for (Line line : lines) {
            if (line.blank()) {
                ly += BLANK_H;
                continue;
            }
            float lw = width(font, line.segs, LINE_SIZE);
            float lx = line.centered ? x + (w - lw) / 2f : x + PAD_X;
            drawSegments(font, line.segs, lx, ly, LINE_SIZE);
            ly += LINE_H;
        }
    }


    private record Seg(String text, int color) {
    }

    private static final class Line {
        final List<Seg> segs;
        final boolean centered;

        Line(List<Seg> segs, boolean centered) {
            this.segs = segs;
            this.centered = centered;
        }

        boolean blank() {
            return segs.isEmpty();
        }
    }

    private static Line toLine(List<Seg> segs) {
        int leading = 0;
        boolean counting = true;
        List<Seg> out = new ArrayList<>(segs);
        while (!out.isEmpty()) {
            Seg first = out.get(0);
            String t = first.text;
            int i = 0;
            while (i < t.length() && t.charAt(i) == ' ') i++;
            if (counting) leading += i;
            if (i < t.length()) {
                out.set(0, new Seg(t.substring(i), first.color));
                break;
            }
            out.remove(0);
        }
        while (!out.isEmpty()) {
            Seg last = out.get(out.size() - 1);
            String t = last.text.stripTrailing();
            if (!t.isEmpty()) {
                out.set(out.size() - 1, new Seg(t, last.color));
                break;
            }
            out.remove(out.size() - 1);
        }
        return new Line(out, leading >= 3);
    }

    private static float width(Font font, List<Seg> segs, float size) {
        float w = 0;
        for (Seg s : segs) w += font.getWidth(s.text, size);
        return w;
    }

    private static void drawSegments(Font font, List<Seg> segs, float x, float y, float size) {
        float cx = x;
        for (Seg s : segs) {
            font.draw(s.text, cx, y, size, s.color);
            cx += font.getWidth(s.text, size);
        }
    }

    private static List<Seg> firstLine(Text text) {
        List<Seg> out = new ArrayList<>();
        if (text == null) return out;
        boolean[] stop = {false};
        boolean[] pendingCode = {false};
        int[] legacy = {0};
        text.visit((style, str) -> {
            if (stop[0]) return Optional.of(Boolean.TRUE);
            int base = style.getColor() == null ? DEFAULT_COLOR : (0xFF000000 | style.getColor().getRgb());
            int color = legacy[0] != 0 ? legacy[0] : base;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < str.length(); i++) {
                char c = str.charAt(i);
                if (pendingCode[0] || c == '\u00a7') {
                    char code;
                    if (pendingCode[0]) {
                        code = c;
                        pendingCode[0] = false;
                    } else if (i + 1 < str.length()) {
                        code = str.charAt(++i);
                    } else {
                        pendingCode[0] = true;
                        continue;
                    }
                    Formatting f = Formatting.byCode(code);
                    if (f == null) continue;
                    flush(out, sb, color);
                    if (f.isColor() && f.getColorValue() != null) {
                        legacy[0] = 0xFF000000 | f.getColorValue();
                        color = legacy[0];
                    } else if (f == Formatting.RESET) {
                        legacy[0] = 0;
                        color = base;
                    }
                } else if (c == '\n') {
                    flush(out, sb, color);
                    stop[0] = true;
                    return Optional.of(Boolean.TRUE);
                } else if (c >= ' ' && (c < '\uE000' || c > '\uF8FF')) {
                    sb.append(c);
                }
            }
            flush(out, sb, color);
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    private static void flush(List<Seg> out, StringBuilder sb, int color) {
        if (sb.length() > 0) {
            out.add(new Seg(sb.toString(), color));
            sb.setLength(0);
        }
    }
}
