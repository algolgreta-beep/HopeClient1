package dev.wtfpolar.screen;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.autobuy.BuyConfig;
import dev.wtfpolar.autobuy.items.BuyItems;
import dev.wtfpolar.autobuy.logic.AnLogic;
import dev.wtfpolar.autobuy.logic.PlayerLogic;
import dev.wtfpolar.module.impl.utils.AutoBuy;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.font.Fonts;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class AutoBuyScreen extends Screen implements IMinecraft {
    private static final int PANEL = 0xF3191A20;
    private static final int INNER = 0xEF22242B;
    private static final int EDGE = 0xFF373B49;
    private static final int ACCENT = 0xFF638DFF;
    private static final int WHITE = 0xFFF3F4F8;
    private static final int MUTED = 0xFF9DA3B5;
    private static final SimpleDateFormat CLOCK = new SimpleDateFormat("HH:mm:ss");
    private final Screen parent;
    private float x, y, scale;
    private float gridScroll, historyScroll;
    private String search = "";
    private String selectedId;
    private String editing;
    private final StringBuilder input = new StringBuilder();

    public AutoBuyScreen(Screen parent) {
        super(Text.literal("AutoBuy"));
        this.parent = parent;
        BuyConfig.load();
    }

    private float width() { return 512.0f; }
    private float height() { return 300.0f; }

    private void rect(float rx, float ry, float rw, float rh, int color, float radius) {
        RenderUtil.Render2D.rect(rx, ry, rw, rh, color, radius);
    }

    private void label(String value, float lx, float ly, float size, int color) {
        Fonts.sf_regular.draw(value, lx, ly, size, color);
    }

    private void bold(String value, float lx, float ly, float size, int color) {
        Fonts.sf_bold.draw(value, lx, ly, size, color);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) { }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        int guiScale = mc.getWindow().calculateScaleFactor(mc.options.getGuiScale().getValue(), mc.forcesUnicodeFont());
        scale = 2.0f / guiScale;
        float sw = mc.getWindow().getScaledWidth() / scale;
        float sh = mc.getWindow().getScaledHeight() / scale;
        x = (sw - width()) / 2;
        y = (sh - height()) / 2;
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(scale, scale);
        rect(0, 0, sw, sh, 0x88000000, 0);
        rect(x, y, width(), height(), PANEL, 7);
        RenderUtil.Render2D.outline(x, y, width(), height(), 0.8f, EDGE, 7);
        bold("AutoBuy", x + 21, y + 9, 8, WHITE);
        label("в списке " + enabledCount(), x + 68, y + 11, 5, MUTED);
        bold("×", x + 493, y + 7, 10, MUTED);
        rect(x + 8, y + 23, 496, 0.6f, EDGE, 0);

        renderSearch();
        renderGrid(context);
        renderHistory(context);
        renderSettings();
        context.getMatrices().popMatrix();
        super.render(context, mouseX, mouseY, deltaTicks);
    }

    private void renderSearch() {
        rect(x + 8, y + 30, 300, 17, INNER, 4);
        label(editing != null && editing.equals("search") ? search + "_" : (search.isEmpty() ? "Поиск предметов..." : search),
                x + 15, y + 35, 6, search.isEmpty() ? MUTED : WHITE);
    }

    private List<BuyItems.BuyItem> filtered() {
        String query = search.toLowerCase(Locale.ROOT).trim();
        List<BuyItems.BuyItem> list = new ArrayList<>();
        for (BuyItems.BuyItem item : BuyItems.getItems()) {
            if (query.isEmpty() || item.getDisplayName().toLowerCase(Locale.ROOT).contains(query)
                    || item.getId().toLowerCase(Locale.ROOT).contains(query)) list.add(item);
        }
        return list;
    }

    private void renderGrid(DrawContext context) {
        rect(x + 8, y + 52, 300, 164, INNER, 4);
        List<BuyItems.BuyItem> items = filtered();
        gridScroll = Math.max(0, Math.min(gridScroll, Math.max(0, items.size() * 26 - 164)));
        Scissor.enable(x + 8, y + 52, 300, 164, 4);
        float rowY = y + 54 - gridScroll;
        for (BuyItems.BuyItem item : items) {
            if (rowY + 24 >= y + 52 && rowY < y + 216) {
                boolean chosen = BuyConfig.isEnabled(item.getId());
                rect(x + 10, rowY, 296, 24, item.getId().equals(selectedId) ? 0xFF30384A : 0xFF292C35, 3);
                context.drawItem(item.createIcon(), (int) x + 14, (int) rowY + 4);
                bold(item.getDisplayName(), x + 35, rowY + 5, 6, WHITE);
                long price = BuyConfig.getPrice(item.getId());
                label(price > 0 ? "$" + price : "цена не задана", x + 36, rowY + 14, 4.5f, MUTED);
                rect(x + 286, rowY + 6, 12, 12, chosen ? ACCENT : EDGE, 3);
                if (chosen) bold("✓", x + 288, rowY + 7, 6, WHITE);
            }
            rowY += 26;
        }
        Scissor.disable();
        label("Выбрано: " + enabledCount() + " / " + BuyItems.getItems().size(), x + 12, y + 219, 5, MUTED);
    }

    private void renderHistory(DrawContext context) {
        rect(x + 8, y + 230, 300, 62, INNER, 4);
        bold("История покупок", x + 15, y + 235, 6, WHITE);
        List<PlayerLogic.PurchaseRecord> history = AnLogic.getHistory();
        historyScroll = Math.max(0, Math.min(historyScroll, Math.max(0, history.size() * 16 - 43)));
        Scissor.enable(x + 10, y + 247, 296, 42, 2);
        float rowY = y + 248 - historyScroll;
        for (PlayerLogic.PurchaseRecord entry : history) {
            if (rowY + 16 >= y + 247 && rowY < y + 290) {
                label(entry.displayName + " x" + entry.quantity, x + 15, rowY, 5, WHITE);
                label("$" + entry.unitPrice + "  " + CLOCK.format(new Date(entry.timestamp)), x + 190, rowY, 5, MUTED);
            }
            rowY += 16;
        }
        if (history.isEmpty()) label("Пока нет покупок", x + 15, y + 251, 5, MUTED);
        Scissor.disable();
    }

    private void renderSettings() {
        float sx = x + 316;
        rect(sx, y + 30, 188, 262, INNER, 4);
        bold("Управление", sx + 8, y + 36, 7, WHITE);
        button(sx + 8, y + 50, 82, 18, AnLogic.isEnabled() ? "Автобай: ВКЛ" : "Автобай: ВЫКЛ", AnLogic.isEnabled());
        button(sx + 98, y + 50, 82, 18, BuyConfig.isAutoParser() ? "Парсер: ВКЛ" : "Парсер: ВЫКЛ", BuyConfig.isAutoParser());
        bold("Скорость", sx + 8, y + 75, 5.5f, MUTED);
        button(sx + 57, y + 72, 123, 15, new String[]{"Slow", "Medium", "Ultrabuy"}[BuyConfig.getScanSpeed()], true);
        rect(sx + 7, y + 94, 174, 0.6f, EDGE, 0);
        bold(selectedId == null ? "Цены для выбранного предмета" : itemName(selectedId), sx + 8, y + 101, 5.8f, WHITE);
        field(sx + 8, y + 115, 82, "Покупка до", selectedId == null ? -1 : BuyConfig.getPrice(selectedId), "buy");
        field(sx + 98, y + 115, 82, "Продажа от", selectedId == null ? -1 : BuyConfig.getSellPrice(selectedId), "sell");
        field(sx + 8, y + 146, 82, "Прочность от, %", BuyConfig.getMinimumDurability(), "durability");
        field(sx + 98, y + 146, 82, "Скидка, %", BuyConfig.getRelistDiscount(), "discount");
        field(sx + 8, y + 177, 82, "Покупка, %", BuyConfig.getBuyPercentage(), "buyPercent");
        field(sx + 98, y + 177, 82, "Продажа, %", BuyConfig.getSellPercentage(), "sellPercent");
        field(sx + 8, y + 208, 82, "Перепарс, мин", BuyConfig.getReparseMinutes(), "reparse");
        button(sx + 98, y + 217, 82, 18, BuyConfig.isAutoSell() ? "Продажа: ВКЛ" : "Продажа: ВЫКЛ", BuyConfig.isAutoSell());
        rect(sx + 7, y + 238, 174, 0.6f, EDGE, 0);
        label("Настройки сохраняются автоматически", sx + 8, y + 247, 4.7f, MUTED);
    }

    private void field(float fx, float fy, float fw, String title, long value, String id) {
        label(title, fx, fy, 4.8f, MUTED);
        rect(fx, fy + 9, fw, 18, 0xFF171A22, 3);
        String shown = editing != null && editing.equals(id) ? input + "_" : value > 0 ? Long.toString(value) : "0";
        bold(shown, fx + 5, fy + 14, 6, WHITE);
    }

    private void button(float bx, float by, float bw, float bh, String title, boolean active) {
        rect(bx, by, bw, bh, active ? 0xFF344969 : 0xFF353741, 3);
        Fonts.sf_bold.drawCentered(title, bx + bw / 2, by + (bh - 6) / 2, 5.5f, active ? WHITE : MUTED);
    }

    private int enabledCount() {
        int count = 0;
        for (BuyItems.BuyItem item : BuyItems.getItems()) if (BuyConfig.isEnabled(item.getId())) count++;
        return count;
    }

    private String itemName(String id) {
        BuyItems.BuyItem item = BuyItems.getById(id);
        return item == null ? id : item.getDisplayName();
    }

    private boolean inside(double mx, double my, float rx, float ry, float rw, float rh) {
        return mx >= rx && mx <= rx + rw && my >= ry && my <= ry + rh;
    }

    private void commit() {
        if (editing == null || editing.equals("search")) { editing = null; return; }
        try {
            long value = Long.parseLong(input.toString());
            switch (editing) {
                case "buy" -> { if (selectedId != null) BuyConfig.setPrice(selectedId, value); }
                case "sell" -> { if (selectedId != null) BuyConfig.setSellPrice(selectedId, value); }
                case "durability" -> BuyConfig.setMinimumDurability((int) value);
                case "discount" -> BuyConfig.setRelistDiscount((int) value);
                case "buyPercent" -> BuyConfig.setBuyPercentage((int) value);
                case "sellPercent" -> BuyConfig.setSellPercentage((int) value);
                case "reparse" -> BuyConfig.setReparseMinutes((int) value);
            }
        } catch (NumberFormatException ignored) { }
        editing = null;
        input.setLength(0);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x() / scale, my = click.y() / scale;
        if (inside(mx, my, x + 488, y + 3, 22, 22)) { close(); return true; }
        if (inside(mx, my, x + 8, y + 30, 300, 17)) { commit(); editing = "search"; return true; }
        commit();
        if (inside(mx, my, x + 8, y + 52, 300, 164)) {
            List<BuyItems.BuyItem> items = filtered();
            int index = (int) ((my - (y + 54) + gridScroll) / 26);
            if (index >= 0 && index < items.size()) {
                BuyItems.BuyItem item = items.get(index);
                selectedId = item.getId();
                if (mx >= x + 281) BuyConfig.toggle(selectedId);
                return true;
            }
        }
        float sx = x + 316;
        if (inside(mx, my, sx + 8, y + 50, 82, 18)) { AutoBuy.get().toggle(); return true; }
        if (inside(mx, my, sx + 98, y + 50, 82, 18)) { BuyConfig.setAutoParser(!BuyConfig.isAutoParser()); return true; }
        if (inside(mx, my, sx + 57, y + 72, 123, 15)) { BuyConfig.setScanSpeed((BuyConfig.getScanSpeed() + 1) % 3); return true; }
        if (inside(mx, my, sx + 98, y + 217, 82, 18)) { BuyConfig.setAutoSell(!BuyConfig.isAutoSell()); return true; }
        String[] fields = {"buy", "sell", "durability", "discount", "buyPercent", "sellPercent", "reparse"};
        for (int i = 0; i < fields.length; i++) {
            int column = i % 2, row = i / 2;
            float fx = sx + 8 + column * 90, fy = y + 115 + row * 31;
            if (inside(mx, my, fx, fy + 9, 82, 18)) {
                if ((i == 0 || i == 1) && selectedId == null) return true;
                editing = fields[i];
                input.setLength(0);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        double mx = mouseX / scale, my = mouseY / scale;
        if (inside(mx, my, x + 8, y + 52, 300, 164)) {
            gridScroll -= (float) verticalAmount * 30;
            return true;
        }
        if (inside(mx, my, x + 8, y + 230, 300, 62)) {
            historyScroll -= (float) verticalAmount * 20;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput key) {
        if (editing != null) {
            if (key.key() == GLFW.GLFW_KEY_ENTER) { commit(); return true; }
            if (key.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (editing.equals("search")) { if (!search.isEmpty()) search = search.substring(0, search.length() - 1); }
                else if (!input.isEmpty()) input.deleteCharAt(input.length() - 1);
                return true;
            }
            if (key.key() == GLFW.GLFW_KEY_ESCAPE) { commit(); return true; }
        }
        return super.keyPressed(key);
    }

    @Override
    public boolean charTyped(CharInput inputChar) {
        if (editing != null) {
            char c = (char) inputChar.codepoint();
            if (editing.equals("search")) { if (!Character.isISOControl(c) && search.length() < 60) search += c; }
            else if (Character.isDigit(c) && input.length() < 10) input.append(c);
            return true;
        }
        return super.charTyped(inputChar);
    }

    @Override
    public void close() {
        commit();
        mc.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}
