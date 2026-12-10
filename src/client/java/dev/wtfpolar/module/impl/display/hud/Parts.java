package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

final class Parts {
    private Parts() {
    }


    static class Lead {
        String icon;
        int iconColor = HudKit.ICON;
        ItemStack item;
        RegistryEntry<StatusEffect> effect;
        String skin;

        void clearLead() {
            this.icon = null;
            this.item = null;
            this.effect = null;
            this.skin = null;
            this.iconColor = HudKit.ICON;
        }

        boolean hasLead() {
            return this.icon != null || this.item != null || this.effect != null || this.skin != null;
        }

        float leadWidth() {
            if (this.icon != null) return HudKit.ICON_SIZE;
            return hasLead() ? HudKit.SPRITE : 0.0F;
        }

        void drawLead(float x, float cy, float a) {
            if (this.icon != null) {
                HudKit.image(this.icon, x, cy - HudKit.ICON_SIZE / 2.0F, HudKit.ICON_SIZE, HudKit.with(this.iconColor, a));
            } else if (this.item != null) {
                HudKit.item(this.item, x, cy - HudKit.SPRITE / 2.0F, HudKit.SPRITE, a);
            } else if (this.effect != null) {
                HudKit.effect(this.effect, x, cy - HudKit.SPRITE / 2.0F, HudKit.SPRITE, a);
            } else if (this.skin != null) {
                HudKit.head(this.skin, x, cy - HudKit.SPRITE / 2.0F, HudKit.SPRITE, HudKit.R_SMALL, HudKit.with(0xFFFFFFFF, a));
            }
        }
    }


    static final class Chip extends Lead {
        final String key;
        final Animation vis = new Animation();
        final Animation pos = new Animation();
        boolean visible;
        boolean placed;
        String value = "";
        FontFace valueFace = FontFace.SEMI_BOLD;
        int valueColor = HudKit.TEXT;
        String unit;
        float unitGap = 1.0F;
        int unitColor = HudKit.META;
        double sort;

        Chip(String key) {
            this.key = key;
        }

        float width() {
            float w = HudKit.PAD_X;
            if (hasLead()) w += leadWidth() + HudKit.LEAD_GAP;
            w += HudKit.width(this.valueFace, this.value);
            if (this.unit != null && !this.unit.isEmpty()) w += this.unitGap + HudKit.width(FontFace.SEMI, this.unit);
            return w + HudKit.PAD_X;
        }

        void draw(float x, float y, float a) {
            float w = width();
            HudKit.panel(x, y, w, HudKit.CHIP_H, HudKit.CHIP, a);
            float cy = y + HudKit.CHIP_H / 2.0F;
            float cx = x + HudKit.PAD_X;
            if (hasLead()) {
                drawLead(cx, cy, a);
                cx += leadWidth() + HudKit.LEAD_GAP;
            }
            HudKit.text(this.valueFace, this.value, cx, cy, HudKit.with(this.valueColor, a));
            if (this.unit != null && !this.unit.isEmpty()) {
                cx += HudKit.width(this.valueFace, this.value) + this.unitGap;
                HudKit.text(FontFace.SEMI, this.unit, cx, cy, HudKit.with(this.unitColor, a));
            }
        }
    }

    static final class ChipSet {
        final LinkedHashMap<String, Chip> chips = new LinkedHashMap<>();
        private final List<Chip> live = new ArrayList<>();

        void begin() {
            for (Chip c : this.chips.values()) c.visible = false;
        }

        Chip chip(String key) {
            Chip c = this.chips.computeIfAbsent(key, Chip::new);
            c.visible = true;
            return c;
        }

        boolean anyVisible() {
            for (Chip c : this.chips.values()) if (c.visible) return true;
            return false;
        }

        List<Chip> live(Comparator<Chip> order) {
            this.chips.values().removeIf(c -> !c.visible && c.vis.floatValue() <= 0.001F && c.vis.isFinished());
            this.live.clear();
            for (Chip c : this.chips.values()) {
                c.vis.update();
                c.vis.animateTo(c.visible ? 1.0 : 0.0, 0.3, Easings.EASE_OUT_QUART);
                this.live.add(c);
            }
            if (order != null) this.live.sort(order);
            return this.live;
        }

        static float rowWidth(List<Chip> chips) {
            float w = 0.0F;
            for (Chip c : chips) w += (c.width() + HudKit.GAP) * c.vis.floatValue();
            return Math.max(0.0F, w - HudKit.GAP);
        }

        static void drawRow(List<Chip> chips, float x, float y, float a) {
            float offset = 0.0F;
            for (Chip c : chips) {
                c.pos.update();
                if (!c.placed) {
                    c.placed = true;
                    c.pos.resetTo(offset);
                } else {
                    c.pos.animateTo(offset, 0.3, Easings.EASE_OUT_QUART);
                }
                float v = c.vis.floatValue();
                if (v > 0.003F) c.draw(x + c.pos.floatValue(), y + (1.0F - v) * 3.0F, a * v);
                offset += (c.width() + HudKit.GAP) * v;
            }
        }
    }


    static final class Row extends Lead {
        final String key;
        final Animation vis = new Animation();
        boolean visible;
        String label = "";
        int labelColor = HudKit.TEXT;
        String meta;
        String value;
        int valueColor = HudKit.META;
        float fade = 1.0F;
        double sort;

        Row(String key) {
            this.key = key;
        }

        float width() {
            float w = 0.0F;
            if (hasLead()) w += leadWidth() + HudKit.LEAD_GAP;
            w += HudKit.width(FontFace.SEMI, this.label);
            if (this.meta != null) w += 2.0F + HudKit.width(FontFace.SEMI, this.meta);
            if (this.value != null) w += 8.0F + HudKit.width(FontFace.SEMI, this.value);
            return w;
        }

        void draw(float x, float y, float w, float a) {
            float fa = a * this.fade;
            float cy = y + HudKit.ROW_H / 2.0F;
            float cx = x;
            if (hasLead()) {
                drawLead(cx, cy, fa);
                cx += leadWidth() + HudKit.LEAD_GAP;
            }
            HudKit.text(FontFace.SEMI, this.label, cx, cy, HudKit.with(this.labelColor, fa));
            if (this.meta != null) {
                HudKit.text(FontFace.SEMI, this.meta, cx + HudKit.width(FontFace.SEMI, this.label) + 2.0F, cy, HudKit.with(HudKit.META, fa));
            }
            if (this.value != null) {
                float vw = HudKit.width(FontFace.SEMI, this.value);
                HudKit.text(FontFace.SEMI, this.value, x + w - vw, cy, HudKit.with(this.valueColor, fa));
            }
        }
    }

    static final class RowList {
        final LinkedHashMap<String, Row> rows = new LinkedHashMap<>();
        private final List<Row> live = new ArrayList<>();

        void begin() {
            for (Row r : this.rows.values()) r.visible = false;
        }

        Row row(String key) {
            Row r = this.rows.computeIfAbsent(key, Row::new);
            r.visible = true;
            return r;
        }

        boolean anyVisible() {
            for (Row r : this.rows.values()) if (r.visible) return true;
            return false;
        }

        int count() {
            int n = 0;
            for (Row r : this.rows.values()) if (r.visible && !r.key.startsWith("preview")) n++;
            return n;
        }

        List<Row> live(Comparator<Row> order) {
            this.rows.values().removeIf(r -> !r.visible && r.vis.floatValue() <= 0.001F && r.vis.isFinished());
            this.live.clear();
            for (Row r : this.rows.values()) {
                r.vis.update();
                r.vis.animateTo(r.visible ? 1.0 : 0.0, 0.35, Easings.EASE_OUT_QUART);
                this.live.add(r);
            }
            if (order != null) this.live.sort(order);
            return this.live;
        }

        float contentHeight() {
            float h = 0.0F;
            for (Row r : this.live) h += (HudKit.ROW_H + HudKit.ROW_GAP) * r.vis.floatValue();
            return Math.max(0.0F, h - HudKit.ROW_GAP);
        }

        float contentWidth() {
            float w = 0.0F;
            for (Row r : this.live) w = Math.max(w, r.width());
            return w;
        }
    }


    static final class TabCard {
        final String id;
        final Animation appear = new Animation();
        final Animation width = new Animation();
        final Animation height = new Animation();
        private boolean init;
        float x, y, w, h, a;

        TabCard(String id) {
            this.id = id;
        }

        static float tabWidth(String title) {
            return HudKit.PAD_X + HudKit.ICON_SIZE + HudKit.LEAD_GAP + HudKit.width(FontFace.SEMI_BOLD, title) + HudKit.PAD_X;
        }

        boolean begin(boolean show, float bodyW, float bodyH, float anchorX, float defY, boolean anchorRight) {
            this.appear.update();
            this.appear.animateTo(show ? 1.0 : 0.0, 0.35, Easings.EASE_OUT_QUART);
            this.width.update();
            this.height.update();
            if (!this.init) {
                this.init = true;
                this.width.resetTo(bodyW);
                this.height.resetTo(bodyH);
            } else if (show) {
                this.width.animateTo(bodyW, 0.4, Easings.EASE_OUT_QUART);
                this.height.animateTo(bodyH, 0.4, Easings.EASE_OUT_QUART);
            }
            this.a = this.appear.floatValue();
            if (this.a <= 0.003F) return false;
            this.w = Math.max(1.0F, this.width.floatValue());
            float bh = Math.max(1.0F, this.height.floatValue());
            this.h = HudKit.CHIP_H + 1.0F + bh;
            float[] pos = HudManager.getPosition(this.id, anchorRight ? anchorX - this.w : anchorX, defY);
            this.x = pos[0];
            this.y = pos[1];
            HudManager.register(this.id, this.x, this.y, this.w, this.h);
            this.y += (1.0F - this.a) * 3.0F;
            return true;
        }

        float bodyHeight() {
            return this.h - HudKit.CHIP_H - 1.0F;
        }

        void drawTab(String icon, String title) {
            float tw = tabWidth(title);
            HudKit.panel(this.x, this.y, tw, HudKit.CHIP_H, HudKit.TAB, this.a);
            float cy = this.y + HudKit.CHIP_H / 2.0F;
            HudKit.image(icon, this.x + HudKit.PAD_X, cy - HudKit.ICON_SIZE / 2.0F, HudKit.ICON_SIZE, HudKit.with(HudKit.ICON, this.a));
            HudKit.text(FontFace.SEMI_BOLD, title, this.x + HudKit.PAD_X + HudKit.ICON_SIZE + HudKit.LEAD_GAP, cy, HudKit.with(HudKit.TEXT, this.a));
        }

        float bodyY() {
            return this.y + HudKit.CHIP_H + 1.0F;
        }

        void drawBody() {
            HudKit.panel(this.x, bodyY(), this.w, bodyHeight(), HudKit.BODY, this.a);
        }

        void drawRows(List<Row> rows) {
            drawBody();
            float rx = this.x + HudKit.BODY_PAD;
            float rw = this.w - HudKit.BODY_PAD * 2.0F;
            float ry = bodyY() + HudKit.BODY_PAD;
            for (Row r : rows) {
                float v = r.vis.floatValue();
                if (v > 0.003F) r.draw(rx - (1.0F - v) * 4.0F, ry, rw, this.a * v);
                ry += (HudKit.ROW_H + HudKit.ROW_GAP) * v;
            }
        }
    }

    static float listCard(TabCard card, RowList list, Comparator<Row> order, String icon, String title,
                          float anchorX, float defY, boolean anchorRight) {
        List<Row> rows = list.live(order);
        float bodyW = Math.max(Math.max(TabCard.tabWidth(title), 92.0F), list.contentWidth() + HudKit.BODY_PAD * 2.0F);
        float bodyH = list.contentHeight() + HudKit.BODY_PAD * 2.0F;
        if (!card.begin(list.anyVisible(), bodyW, bodyH, anchorX, defY, anchorRight)) return 0.0F;
        card.drawTab(icon, title);
        card.drawRows(rows);
        return (card.h + 9.0F) * card.a;
    }
}
