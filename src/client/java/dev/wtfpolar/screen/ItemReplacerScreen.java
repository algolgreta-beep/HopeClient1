package dev.wtfpolar.screen;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.impl.render.ItemReplacer;
import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.render.Render2D;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ItemReplacerScreen extends Screen implements IMinecraft {
    private static final float PAD = 14F;
    private static final float RAIL_W = 92F;
    private static final float CARD_W = 74F;
    private static final float CARD_H = 84F;
    private static final float CARD_GAP = 8F;

    private static final float TEXT = 6.5F;
    private static final float SMALL = 5.5F;

    private enum Tab {
        SWORD,
        AXE
    }

    private final ItemReplacer module;
    private final Screen parent;
    private final Animation openAnim = new Animation();
    private final Map<String, Float> hovered = new HashMap<>();
    private final Map<String, ItemStack> previewCache = new HashMap<>();
    private final Map<String, ItemStack> iconCache = new HashMap<>();
    private final List<String> filteredModels = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private final List<TargetRow> targetRows = new ArrayList<>();
    private final Bounds[] tabBounds = {Bounds.EMPTY, Bounds.EMPTY};

    private Tab tab = Tab.SWORD;
    private String search = "";
    private boolean searchFocused;

    private float scaleFix = 1F;
    private float screenW;
    private float screenH;
    private float mouseX;
    private float mouseY;

    private float scroll;
    private float scrollTarget;
    private float maxScroll;

    private Bounds rail = Bounds.EMPTY;
    private Bounds main = Bounds.EMPTY;
    private Bounds searchBounds = Bounds.EMPTY;
    private Bounds gridView = Bounds.EMPTY;
    private Bounds target = Bounds.EMPTY;
    private Bounds allButton = Bounds.EMPTY;
    private Bounds noneButton = Bounds.EMPTY;

    private float gridTitleY;
    private float targetPreviewH;
    private float targetRowH;
    private float targetRowY;

    public ItemReplacerScreen(ItemReplacer module, Screen parent) {
        super(Text.literal("Item Replacer"));
        this.module = module;
        this.parent = parent;
    }

    @Override
    protected void init() {
        openAnim.set(0F);
        openAnim.run(1F, 0.22F, Easings.SINE_OUT);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext context, int rawMouseX, int rawMouseY, float delta) {
        scaleFix = 2F / (float) mc.getWindow().getScaleFactor();
        screenW = mc.getWindow().getScaledWidth() / scaleFix;
        screenH = mc.getWindow().getScaledHeight() / scaleFix;
        mouseX = rawMouseX / scaleFix;
        mouseY = rawMouseY / scaleFix;

        openAnim.update();
        float alpha = openAnim.get();

        scroll += (scrollTarget - scroll) * 0.2F;
        layout();

        Render2D.beginOverlay();
        RenderUtil.Render2D.rect(0F, 0F, screenW, screenH, ColorUtil.getColor(5, 0.38F * alpha));

        drawRail(context, alpha);
        drawMain(context, alpha);
        drawTargetPanel(context, alpha);

        Render2D.endOverlay();
    }

    private void layout() {
        float winW = Math.min(screenW * 0.74F, 660F);
        float winH = Math.min(screenH * 0.80F, 440F);
        float winX = (screenW - winW) / 2F;
        float winY = (screenH - winH) / 2F;

        rail = new Bounds(winX, winY, RAIL_W, winH);

        float mainX = winX + RAIL_W + 8F;
        main = new Bounds(mainX, winY, winW - RAIL_W - 8F, winH);

        float searchW = MathUtil.clamp(main.width() * 0.27F, 150F, 230F);
        searchBounds = new Bounds(main.x() + main.width() - searchW - 12F, main.y() + 16F, searchW, 18F);

        float contentX = main.x() + 10F;
        float contentW = main.width() - 20F;
        float bodyY = main.y() + 46F;
        float bodyH = main.height() - 56F;

        float targetW = MathUtil.clamp(contentW * 0.30F, 210F, 264F);
        float gridW = contentW - targetW - 8F;

        gridTitleY = bodyY;
        gridView = new Bounds(contentX, bodyY + 22F, gridW, Math.max(40F, bodyH - 22F));
        target = new Bounds(contentX + gridW + 8F, bodyY, targetW, bodyH);

        tabBounds[0] = new Bounds(rail.x() + 8F, rail.y() + 70F, rail.width() - 16F, 52F);
        tabBounds[1] = new Bounds(rail.x() + 8F, rail.y() + 130F, rail.width() - 16F, 52F);

        rebuildFilteredModels();

        int cols = Math.max(1, (int) ((gridView.width() + CARD_GAP) / (CARD_W + CARD_GAP)));
        int rows = filteredModels.isEmpty() ? 0 : (int) Math.ceil(filteredModels.size() / (double) cols);
        float contentHeight = rows == 0 ? 0F : rows * CARD_H + (rows - 1) * CARD_GAP;

        maxScroll = Math.max(0F, contentHeight - gridView.height());
        scrollTarget = MathUtil.clamp(scrollTarget, 0F, maxScroll);
        scroll = MathUtil.clamp(scroll, 0F, maxScroll);

        cards.clear();
        for (int i = 0; i < filteredModels.size(); i++) {
            float x = gridView.x() + (i % cols) * (CARD_W + CARD_GAP);
            float y = gridView.y() - scroll + (i / cols) * (CARD_H + CARD_GAP);
            cards.add(new Card(filteredModels.get(i), new Bounds(x, y, CARD_W, CARD_H)));
        }

        targetPreviewH = MathUtil.clamp(target.height() * 0.32F, 76F, 138F);
        targetRowH = MathUtil.clamp(
                (target.height() - 22F - targetPreviewH - 34F) / (float) targetIds().length,
                19F, 28F);
        targetRowY = target.y() + 18F + targetPreviewH + 10F;

        targetRows.clear();
        String[] ids = targetIds();
        for (int i = 0; i < ids.length; i++) {
            targetRows.add(new TargetRow(ids[i], new Bounds(
                    target.x() + 8F,
                    targetRowY + i * targetRowH,
                    target.width() - 16F,
                    targetRowH - 2F
            )));
        }

        float footerY = target.y() + target.height() - 22F;
        allButton = new Bounds(target.x() + 10F, footerY, 52F, 15F);
        noneButton = new Bounds(target.x() + 66F, footerY, 52F, 15F);
    }

    private void rebuildFilteredModels() {
        String query = search.trim().toLowerCase(Locale.ROOT);
        filteredModels.clear();

        for (String model : models()) {
            if (query.isEmpty() || model.toLowerCase(Locale.ROOT).contains(query)) {
                filteredModels.add(model);
            }
        }
    }

    private void drawRail(DrawContext context, float alpha) {
        panel(rail, 10F, alpha);

        Fonts.sf_bold.draw("ITEM", rail.x() + 13F, rail.y() + 14F, 9F,
                ColorUtil.replAlpha(ColorUtil.client(), alpha));
        Fonts.sf_regular.draw("REPLACER", rail.x() + 13F, rail.y() + 27F, 5.2F,
                ColorUtil.getColor(180, alpha * 0.65F));

        drawTab(context, Tab.SWORD, tabBounds[0], "Меч", alpha);
        drawTab(context, Tab.AXE, tabBounds[1], "Топор", alpha);

        float bottomY = rail.y() + rail.height() - 28F;
        RenderUtil.Render2D.rect(rail.x() + 12F, bottomY, rail.width() - 24F, 0.5F,
                ColorUtil.getColor(255, 0.08F * alpha), 0.25F);
        Fonts.sf_regular.draw("Esc", rail.x() + 13F, bottomY + 9F, SMALL,
                ColorUtil.getColor(255, alpha * 0.35F));
        Fonts.sf_regular.draw("закрыть", rail.x() + 34F, bottomY + 9F, SMALL,
                ColorUtil.getColor(255, alpha * 0.25F));
    }

    private void drawTab(DrawContext context, Tab value, Bounds bounds, String label, float alpha) {
        boolean selected = tab == value;
        float hover = hover("tab:" + value, bounds);
        float accent = Math.max(selected ? 1F : 0F, hover);

        RenderUtil.Render2D.rect(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                ColorUtil.overCol(
                        ColorUtil.getColor(30, 0.18F * alpha),
                        ColorUtil.replAlpha(ColorUtil.client(), 0.19F * alpha), accent), 8F);
        RenderUtil.Render2D.outline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), 0.5F,
                ColorUtil.replAlpha(ColorUtil.client(), alpha * accent * 0.55F), 8F);

        if (selected) {
            RenderUtil.Render2D.rect(bounds.x(), bounds.y() + 11F, 2F, bounds.height() - 22F,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha), 1F);
        }

        ItemStack icon = icon(value == Tab.SWORD ? "iron_sword" : "iron_axe");
        drawItem(context, icon, bounds.x() + 21F, bounds.y() + bounds.height() / 2F, 1.15F, alpha);
        Fonts.sf_regular.draw(label, bounds.x() + 39F, bounds.y() + 21F, TEXT,
                ColorUtil.getColor(255, alpha * (0.48F + 0.52F * accent)));
    }

    private void drawMain(DrawContext context, float alpha) {
        panel(main, 10F, alpha);

        Fonts.sf_bold.draw("ITEM REPLACER", main.x() + 13F, main.y() + 11F, 8.5F,
                ColorUtil.getColor(235, alpha));
        Fonts.sf_regular.draw("Редактор моделей", main.x() + 13F, main.y() + 24F, SMALL,
                ColorUtil.getColor(255, alpha * 0.35F));

        drawSearch(alpha);

        Fonts.sf_regular.draw("Модели", main.x() + 10F, gridTitleY, SMALL,
                ColorUtil.getColor(255, alpha * 0.38F));
        String count = Integer.toString(filteredModels.size());
        Fonts.sf_regular.draw(count, gridView.x() + gridView.width() - Fonts.sf_regular.getWidth(count, SMALL),
                gridTitleY, SMALL, ColorUtil.getColor(255, alpha * 0.28F));

        Scissor.enable(gridView.x(), gridView.y(), gridView.width(), gridView.height(), 2F);

        if (cards.isEmpty()) {
            String empty = "Ничего не найдено";
            Fonts.sf_regular.drawCentered(empty, gridView.x() + gridView.width() / 2F,
                    gridView.y() + 18F, TEXT, ColorUtil.getColor(255, alpha * 0.28F));
        } else {
            for (Card card : cards) {
                if (card.bounds.y() + card.bounds.height() < gridView.y()
                        || card.bounds.y() > gridView.y() + gridView.height()) {
                    continue;
                }
                drawCard(context, card, alpha);
            }
        }

        Scissor.disable();
        drawGridScrollbar(alpha);
    }

    private void drawSearch(float alpha) {
        float hover = hover("search", searchBounds);
        float focus = searchFocused ? 1F : 0F;
        float accent = Math.max(hover, focus);

        RenderUtil.Render2D.rect(searchBounds.x(), searchBounds.y(), searchBounds.width(), searchBounds.height(),
                ColorUtil.overCol(ColorUtil.getColor(28, 0.22F * alpha),
                        ColorUtil.getColor(18, 0.30F * alpha), accent), 5F);
        RenderUtil.Render2D.outline(searchBounds.x(), searchBounds.y(), searchBounds.width(), searchBounds.height(),
                0.5F, ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.12F + 0.55F * focus)), 5F);

        float textY = searchBounds.y() + 5.5F;
        if (search.isEmpty()) {
            Fonts.sf_regular.draw("Поиск моделей...", searchBounds.x() + 7F, textY, SMALL,
                    ColorUtil.getColor(255, alpha * 0.28F));
        } else {
            Fonts.sf_regular.drawFadingText(search, searchBounds.x() + 7F, textY,
                    searchBounds.width() - 15F, ColorUtil.getColor(255, alpha * 0.82F), SMALL);
        }

        if (searchFocused && (System.currentTimeMillis() / 450L) % 2L == 0L) {
            float caretX = searchBounds.x() + 7F + Fonts.sf_regular.getWidth(search, SMALL);
            RenderUtil.Render2D.rect(caretX, searchBounds.y() + 5F, 0.6F, 8F,
                    ColorUtil.replAlpha(ColorUtil.client(), alpha * 0.8F), 0.3F);
        }
    }

    private void drawCard(DrawContext context, Card card, float alpha) {
        String model = card.model;
        boolean selected = model.equals(selectedModel());
        float hover = hover("card:" + tab + ":" + model, card.bounds);
        float accent = Math.max(selected ? 1F : 0F, hover);

        if (selected) {
            RenderUtil.Render2D.glow(card.bounds.x(), card.bounds.y(), card.bounds.width(), card.bounds.height(),
                    ColorUtil.replAlpha(ColorUtil.client(), 0.12F * alpha), 8F, 14F, 1F);
        }

        RenderUtil.Render2D.rect(card.bounds.x(), card.bounds.y(), card.bounds.width(), card.bounds.height(),
                ColorUtil.overCol(ColorUtil.getColor(30, 0.18F * alpha),
                        ColorUtil.replAlpha(ColorUtil.client(), 0.16F * alpha), accent), 8F);
        RenderUtil.Render2D.outline(card.bounds.x(), card.bounds.y(), card.bounds.width(), card.bounds.height(),
                0.5F, ColorUtil.replAlpha(ColorUtil.client(), alpha * (0.08F + 0.52F * accent)), 8F);

        float phase = (model.hashCode() & 0xFFFF) / 65535F;
        float spin = (System.currentTimeMillis() % 5200L) / 5200F * (float) (Math.PI * 2D) + phase * 6F;
        float squash = 0.30F + 0.70F * Math.abs((float) Math.cos(spin));
        float bob = (float) Math.sin(spin * 1.4F) * 1.4F;

        Scissor.enable(card.bounds.x() + 1F, card.bounds.y() + 1F,
                card.bounds.width() - 2F, card.bounds.height() - 16F, 2F);
        drawRotatingItem(context, preview(tab == Tab.AXE, model),
                card.bounds.x() + card.bounds.width() / 2F,
                card.bounds.y() + 31F + bob, 1.3F, squash, alpha);
        Scissor.disable();

        Fonts.sf_regular.drawFadingText(model, card.bounds.x() + 5F, card.bounds.y() + card.bounds.height() - 14F,
                card.bounds.width() - 10F,
                ColorUtil.getColor(255, alpha * (0.42F + 0.50F * accent)), 5.2F);
    }

    private void drawGridScrollbar(float alpha) {
        if (maxScroll <= 0.01F) return;

        float trackX = gridView.x() + gridView.width() - 2.5F;
        float trackY = gridView.y();
        float trackH = gridView.height();
        float thumbH = Math.max(20F, trackH * (gridView.height() / (gridView.height() + maxScroll)));
        float thumbY = trackY + (trackH - thumbH) * (scroll / maxScroll);

        RenderUtil.Render2D.rect(trackX, trackY, 2F, trackH, ColorUtil.getColor(255, 0.04F * alpha), 1F);
        RenderUtil.Render2D.rect(trackX, thumbY, 2F, thumbH,
                ColorUtil.replAlpha(ColorUtil.client(), 0.28F * alpha), 1F);
    }

    private void drawTargetPanel(DrawContext context, float alpha) {
        RenderUtil.Render2D.rect(target.x(), target.y(), target.width(), target.height(),
                ColorUtil.getColor(22, 0.46F * alpha), 9F);
        RenderUtil.Render2D.outline(target.x(), target.y(), target.width(), target.height(), 0.5F,
                ColorUtil.getColor(255, 0.06F * alpha), 9F);

        Fonts.sf_regular.draw(tab == Tab.SWORD ? "МЕЧИ" : "ТОПОРЫ",
                target.x() + 11F, target.y() + 10F, SMALL,
                ColorUtil.getColor(255, alpha * 0.35F));

        int enabled = 0;
        for (String id : targetIds()) {
            if (targetValue(id)) enabled++;
        }
        String counter = enabled + " / " + targetIds().length;
        Fonts.sf_regular.draw(counter,
                target.x() + target.width() - 11F - Fonts.sf_regular.getWidth(counter, SMALL),
                target.y() + 10F, SMALL, ColorUtil.replAlpha(ColorUtil.client(), alpha * 0.55F));

        float previewCy = target.y() + 18F + targetPreviewH / 2F;
        String selected = selectedModel();
        float phase = (selected.hashCode() & 0xFFFF) / 65535F;
        float spin = (System.currentTimeMillis() % 5200L) / 5200F * (float) (Math.PI * 2D) + phase * 6F;
        float squash = 0.30F + 0.70F * Math.abs((float) Math.cos(spin));
        float bob = (float) Math.sin(spin * 1.4F) * 2.2F;

        RenderUtil.Render2D.glow(target.x() + 20F, previewCy - 42F,
                target.width() - 40F, 84F,
                ColorUtil.replAlpha(ColorUtil.client(), 0.08F * alpha), 12F, 24F, 1F);

        Scissor.enable(target.x() + 1F, target.y() + 18F,
                target.width() - 2F, targetPreviewH, 2F);
        drawRotatingItem(context, preview(tab == Tab.AXE, selected),
                target.x() + target.width() / 2F, previewCy + bob, 2.4F, squash, alpha);
        Scissor.disable();

        Fonts.sf_medium.drawFadingText(selected,
                target.x() + 12F, target.y() + 18F + targetPreviewH - 12F,
                target.width() - 24F, ColorUtil.getColor(240, alpha), 6F);

        RenderUtil.Render2D.rect(target.x() + 10F, target.y() + 18F + targetPreviewH,
                target.width() - 20F, 0.5F, ColorUtil.getColor(255, 0.06F * alpha), 0.25F);

        for (TargetRow row : targetRows) {
            drawTargetRow(context, row, alpha);
        }

        drawMiniButton(allButton, "Все", alpha);
        drawMiniButton(noneButton, "Нет", alpha);
    }

    private void drawTargetRow(DrawContext context, TargetRow row, float alpha) {
        boolean value = targetValue(row.id);
        float hover = hover("target:" + row.id, row.bounds);

        RenderUtil.Render2D.rect(row.bounds.x(), row.bounds.y(), row.bounds.width(), row.bounds.height(),
                ColorUtil.getColor(255, (0.025F + hover * 0.05F) * alpha), 5F);

        ItemStack icon = icon(row.id);
        drawItem(context, icon, row.bounds.x() + 12F, row.bounds.y() + row.bounds.height() / 2F, 0.82F, alpha);

        Fonts.sf_regular.drawFadingText(label(row.id),
                row.bounds.x() + 25F, row.bounds.y() + row.bounds.height() / 2F - 2.6F,
                row.bounds.width() - 58F,
                ColorUtil.getColor(255, alpha * (0.58F + 0.32F * hover)), 6F);

        float toggleW = 18F;
        float toggleH = 8F;
        float toggleX = row.bounds.x() + row.bounds.width() - toggleW - 6F;
        float toggleY = row.bounds.y() + (row.bounds.height() - toggleH) / 2F;

        RenderUtil.Render2D.rect(toggleX, toggleY, toggleW, toggleH,
                ColorUtil.overCol(ColorUtil.getColor(55, 0.35F * alpha),
                        ColorUtil.replAlpha(ColorUtil.client(), 0.75F * alpha), value ? 1F : 0F), 4F);
        RenderUtil.Render2D.outline(toggleX, toggleY, toggleW, toggleH, 0.5F,
                ColorUtil.getColor(255, alpha * (0.08F + 0.20F * hover)), 4F);

        float knob = 6F;
        float knobX = toggleX + (value ? toggleW - knob - 1F : 1F);
        RenderUtil.Render2D.rect(knobX, toggleY + 1F, knob, knob,
                ColorUtil.getColor(245, alpha * (value ? 0.95F : 0.55F)), 3F);
    }

    private void drawMiniButton(Bounds bounds, String label, float alpha) {
        float hover = hover("btn:" + label, bounds);
        RenderUtil.Render2D.rect(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                ColorUtil.overCol(ColorUtil.getColor(255, 0.035F * alpha),
                        ColorUtil.getColor(255, 0.10F * alpha), hover), 4F);
        RenderUtil.Render2D.outline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), 0.5F,
                ColorUtil.getColor(255, alpha * (0.06F + 0.18F * hover)), 4F);
        Fonts.sf_regular.drawCentered(label, bounds.x() + bounds.width() / 2F,
                bounds.y() + 4.2F, SMALL, ColorUtil.getColor(255, alpha * (0.38F + 0.42F * hover)));
    }

    private void panel(Bounds bounds, float radius, float alpha) {
        RenderUtil.Blur.blur(bounds.x(), bounds.y(), bounds.width(), bounds.height(), alpha, radius,
                ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.62F), alpha));
        RenderUtil.Render2D.rect(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                ColorUtil.getColor(18, 0.30F * alpha), radius);
        RenderUtil.Render2D.outline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), 0.5F,
                ColorUtil.getColor(255, 0.11F * alpha), radius);
    }

    private void drawItem(DrawContext context, ItemStack stack, float centerX, float centerY,
                          float scale, float alpha) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(centerX * scaleFix, centerY * scaleFix);
        matrices.scale(scaleFix * scale, scaleFix * scale);
        ItemReplacer.beginPreviewRender();
        try {
            context.drawItem(stack, -8, -8);
        } finally {
            ItemReplacer.endPreviewRender();
        }
        matrices.popMatrix();
    }

    private void drawRotatingItem(DrawContext context, ItemStack stack, float centerX, float centerY,
                                  float scale, float squash, float alpha) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(centerX * scaleFix, centerY * scaleFix);
        matrices.scale(scaleFix * scale * Math.max(0.18F, squash), scaleFix * scale);
        ItemReplacer.beginPreviewRender();
        try {
            context.drawItem(stack, -8, -8);
        } finally {
            ItemReplacer.endPreviewRender();
        }
        matrices.popMatrix();
    }

    private String selectedModel() {
        return tab == Tab.SWORD ? module.swordModel.getValue() : module.axeModel.getValue();
    }

    private void selectModel(String model) {
        if (tab == Tab.SWORD) {
            module.swordModel.set(model);
        } else {
            module.axeModel.set(model);
        }
    }

    private String[] models() {
        return tab == Tab.SWORD ? ItemReplacer.SWORD_MODELS : ItemReplacer.AXE_MODELS;
    }

    private String[] targetIds() {
        return tab == Tab.SWORD ? ItemReplacer.SWORD_TARGETS : ItemReplacer.AXE_TARGETS;
    }

    private MultiBooleanSetting targets() {
        return tab == Tab.SWORD ? module.swordTargets : module.axeTargets;
    }

    private boolean targetValue(String id) {
        BooleanSetting setting = targets().get(id);
        return setting != null && setting.getValue();
    }

    private void toggleTarget(String id) {
        BooleanSetting setting = targets().get(id);
        if (setting != null) {
            setting.set(!setting.getValue());
        }
    }

    private void setAllTargets(boolean value) {
        for (String id : targetIds()) {
            BooleanSetting setting = targets().get(id);
            if (setting != null) {
                setting.set(value);
            }
        }
    }

    private ItemStack preview(boolean axe, String model) {
        return previewCache.computeIfAbsent((axe ? "axe:" : "sword:") + model,
                key -> ItemReplacer.previewStack(axe, model));
    }

    private ItemStack icon(String id) {
        return iconCache.computeIfAbsent(id, key -> {
            ItemStack stack = new ItemStack(Registries.ITEM.get(Identifier.of(key)));
            return stack.isEmpty() ? new ItemStack(Registries.ITEM.get(Identifier.of("minecraft:iron_sword"))) : stack;
        });
    }

    private String label(String id) {
        String material = id.substring(0, id.indexOf('_'));
        return switch (material) {
            case "wooden" -> "Деревянный";
            case "stone" -> "Каменный";
            case "copper" -> "Медный";
            case "iron" -> "Железный";
            case "golden" -> "Золотой";
            case "diamond" -> "Алмазный";
            case "netherite" -> "Незеритовый";
            default -> id;
        };
    }

    private float hover(String key, Bounds bounds) {
        float value = hovered.getOrDefault(key, 0F);
        float target = bounds.contains(mouseX, mouseY) ? 1F : 0F;
        value += (target - value) * 0.22F;
        hovered.put(key, value);
        return value;
    }

    private void switchTab(Tab next) {
        if (tab == next) return;
        tab = next;
        search = "";
        searchFocused = false;
        scroll = 0F;
        scrollTarget = 0F;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        }

        float mx = (float) (click.x() / scaleFix);
        float my = (float) (click.y() / scaleFix);

        if (searchBounds.contains(mx, my)) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        if (tabBounds[0].contains(mx, my)) {
            switchTab(Tab.SWORD);
            return true;
        }
        if (tabBounds[1].contains(mx, my)) {
            switchTab(Tab.AXE);
            return true;
        }

        if (allButton.contains(mx, my)) {
            setAllTargets(true);
            return true;
        }
        if (noneButton.contains(mx, my)) {
            setAllTargets(false);
            return true;
        }

        if (gridView.contains(mx, my)) {
            for (Card card : cards) {
                if (card.bounds.contains(mx, my)) {
                    selectModel(card.model);
                    return true;
                }
            }
        }

        for (TargetRow row : targetRows) {
            if (row.bounds.contains(mx, my)) {
                toggleTarget(row.id);
                return true;
            }
        }

        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (maxScroll > 0F) {
            scrollTarget = MathUtil.clamp((float) (scrollTarget - vertical * 26F), 0F, maxScroll);
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (searchFocused) {
                searchFocused = false;
                return true;
            }
            close();
            return true;
        }

        if (searchFocused) {
            if (input.key() == GLFW.GLFW_KEY_ENTER) {
                searchFocused = false;
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                scroll = 0F;
                scrollTarget = 0F;
                return true;
            }
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (searchFocused && input.isValidChar() && search.length() < 32) {
            search += input.asString();
            scroll = 0F;
            scrollTarget = 0F;
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void close() {
        mc.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record Card(String model, Bounds bounds) {
    }

    private record TargetRow(String id, Bounds bounds) {
    }

    private record Bounds(float x, float y, float width, float height) {
        private static final Bounds EMPTY = new Bounds(0F, 0F, 0F, 0F);

        private boolean contains(float px, float py) {
            return px >= x && px <= x + width && py >= y && py <= y + height;
        }
    }
}
