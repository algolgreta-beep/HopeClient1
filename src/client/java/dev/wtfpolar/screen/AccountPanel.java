package dev.wtfpolar.screen;

import net.minecraft.util.Identifier;
import dev.wtfpolar.alt.Account;
import dev.wtfpolar.alt.AltManager;
import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.font.Fonts;

import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

import java.util.ArrayList;
import java.util.List;

public final class AccountPanel implements IMinecraft {

    private static final Identifier ICON_BACK = icon("back");
    private static final Identifier ICON_PLUS = icon("plus");
    private static final Identifier ICON_DICE = icon("dice");
    private static final Identifier ICON_MS = icon("ms");
    private static final Identifier ICON_USER = icon("user");
    private static final Identifier ICON_SEARCH = icon("search");
    private static final Identifier ICON_PIN = icon("pin");
    private static final Identifier ICON_TRASH = icon("trash");
    private static final Identifier GHOST = Identifier.of("client", "textures/mainmenu/ghost.png");

    private static final int TEXT = ColorUtil.getColor(30, 42, 56, 255);
    private static final int MUTED = ColorUtil.getColor(152, 162, 179, 255);
    private static final int SOFT = ColorUtil.getColor(112, 124, 143, 255);
    private static final int ACCENT = ColorUtil.getColor(47, 95, 187, 255);
    private static final int ACTIVE = ColorUtil.getColor(47, 111, 208, 255);
    private static final int NAVY = ColorUtil.getColor(38, 56, 82, 255);
    private static final int RED = ColorUtil.getColor(215, 91, 100, 255);
    private static final int WHITE = ColorUtil.getColor(255, 255, 255, 255);
    private static final int PANEL = ColorUtil.getColor(249, 250, 255, 255);
    private static final int BORDER = ColorUtil.getColor(228, 234, 246, 255);
    private static final int FIELD = ColorUtil.getColor(235, 240, 250, 255);
    private static final int ROW_HOVER = ColorUtil.getColor(236, 244, 255, 240);
    private static final int ROW_BORDER = ColorUtil.getColor(197, 219, 249, 230);
    private static final int RING = ColorUtil.getColor(146, 187, 245, 255);
    private static final int PINK = ColorUtil.getColor(253, 231, 233, 255);
    private static final int PINK_BORDER = ColorUtil.getColor(246, 201, 206, 255);

    private static final float PX = 64.0F;
    private static final float PY = 134.0F;
    private static final float PW = 400.0F;
    private static final float PH = 292.0F;
    private static final float PR = 14.0F;

    private static final float LX = 76.0F;
    private static final float LW = 124.0F;

    private static final float RX = 207.5F;
    private static final float RW = 244.5F;

    private static final float BACK_X = 77.0F;
    private static final float BACK_Y = 146.0F;
    private static final float BACK_S = 20.0F;

    private static final float INPUT_Y = 178.0F;
    private static final float INPUT_H = 19.0F;
    private static final float ADD_Y = 203.0F;
    private static final float ADD_H = 22.5F;
    private static final float RANDOM_Y = 231.0F;
    private static final float MS_Y = 258.0F;
    private static final float SIDE_ROW_H = 24.0F;
    private static final float CLEAR_Y = 392.0F;
    private static final float CLEAR_H = 20.0F;

    private static final float SEARCH_Y = 178.0F;
    private static final float SEARCH_H = 19.0F;
    private static final float LIST_TOP = 207.5F;
    private static final float LIST_BOTTOM = 412.0F;
    private static final float ROW_H = 32.0F;
    private static final float ROW_CARD_H = 30.0F;
    private static final float HEAD_SIZE = 18.0F;
    private static final float HEAD_X = RX + 9.0F;
    private static final float TEXT_X = RX + 34.0F;
    private static final float PIN_X = RX + RW - 51.0F;
    private static final float TRASH_X = RX + RW - 22.0F;

    private final Animation reveal = new Animation();
    private final Runnable onBack;

    private boolean open;
    private String input = "";
    private String search = "";
    private boolean inputFocused;
    private boolean searchFocused;

    private float scroll;
    private float scrollTarget;

    private String toastText = "";
    private long toastAt;

    private final Animation backHover = new Animation();
    private final Animation addHover = new Animation();
    private final Animation randomHover = new Animation();
    private final Animation msHover = new Animation();
    private final Animation clearHover = new Animation();

    public AccountPanel(Runnable onBack) {
        this.onBack = onBack;
    }

    private static Identifier icon(String name) {
        return Identifier.of("client", "textures/mainmenu/icons/" + name + ".png");
    }

    public void open() {
        open = true;
        reveal.run(1.0, 0.26, Easings.CUBIC_OUT);
    }

    public void close() {
        if (!open) return;
        open = false;
        inputFocused = false;
        searchFocused = false;
        reveal.run(0.0, 0.2, Easings.CUBIC_IN);
    }

    private void back() {
        close();
        if (onBack != null) onBack.run();
    }

    public boolean isOpen() {
        return open;
    }

    public float progress() {
        return reveal.get();
    }

    public boolean visible() {
        return reveal.get() > 0.004F;
    }

    public void tick() {
        reveal.update();
    }

    public void render(float rawMouseX, float rawMouseY) {
        reveal.update();
        float alpha = reveal.get();
        if (alpha <= 0.004F) return;

        float px = MenuUi.mx(rawMouseX);
        float py = MenuUi.my(rawMouseY);

        float shift = (1.0F - alpha) * -16.0F;
        MenuUi.shift(shift, 0.0F);

        int panelBorder = col(BORDER, alpha);
        for (int i = 6; i >= 1; i--) {
            float halo = i * 2.4F;
            MenuUi.rect(PX - halo, PY - halo + 3.0F, PW + halo * 2.0F, PH + halo * 2.0F,
                    col(ColorUtil.getColor(116, 148, 202, 255), alpha * 0.035F), PR + halo);
        }
        MenuUi.rect(PX, PY, PW, PH, col(PANEL, alpha), PR);
        MenuUi.outline(PX, PY, PW, PH, 0.6F, panelBorder, PR);

        renderSidebar(px, py, alpha);
        renderList(px, py, alpha);
        renderSidebarHeader(px, py, alpha);
        renderToast(alpha);

        MenuUi.shift(-shift, 0.0F);
    }

    private void renderSidebarHeader(float px, float py, float alpha) {
        boolean hovered = MenuUi.inside(px, py, BACK_X, BACK_Y, BACK_S, BACK_S);
        float hv = animate(backHover, hovered ? 1.0F : 0.0F, 0.14F);
        MenuUi.rect(BACK_X, BACK_Y, BACK_S, BACK_S, col(MenuUi.mix(WHITE, ColorUtil.getColor(236, 243, 254, 255), hv), alpha), 6.5F);
        MenuUi.outline(BACK_X, BACK_Y, BACK_S, BACK_S, 0.6F, col(BORDER, alpha), 6.5F);
        MenuUi.icon(ICON_BACK, BACK_X + 5.5F, BACK_Y + 5.5F, 9.0F, 9.0F, col(ColorUtil.getColor(62, 74, 92, 255), alpha));

        String title = "Accounts";
        MenuUi.text(Fonts.sadnesBold, title, 105.0F, 149.0F, 12.5F, col(TEXT, alpha));
        MenuUi.text(Fonts.sadnesBold, String.valueOf(AltManager.get().getAccounts().size()),
                105.0F + Fonts.sadnesBold.getWidth(title, 12.5F) + 8.0F, 152.0F, 9.5F, col(MUTED, alpha));
    }

    private void renderSidebar(float px, float py, float alpha) {
        boolean inputHover = MenuUi.inside(px, py, LX, INPUT_Y, LW, INPUT_H);
        MenuUi.rect(LX, INPUT_Y, LW, INPUT_H, col(WHITE, alpha), 6.0F);
        MenuUi.outline(LX, INPUT_Y, LW, INPUT_H, inputFocused ? 1.0F : 0.6F,
                col(inputFocused ? RING : (inputHover ? ROW_BORDER : BORDER), alpha), 6.0F);
        MenuUi.icon(ICON_USER, LX + 7.0F, INPUT_Y + 5.5F, 8.0F, 8.0F, col(MUTED, alpha));

        boolean empty = input.isEmpty();
        String shown = empty && !inputFocused ? "Nickname" : input;
        MenuUi.textVC(Fonts.sadnes, shown, LX + 19.0F, INPUT_Y, INPUT_H, 6.8F, col(empty && !inputFocused ? MUTED : TEXT, alpha));
        MenuUi.textRight(Fonts.sadnes, input.length() + "/16", LX + LW - 7.0F, INPUT_Y + 6.4F, 6.2F, col(MUTED, alpha));
        if (inputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            float caret = LX + 19.0F + MenuUi.width(Fonts.sadnes, input, 6.8F) + 0.6F;
            MenuUi.rect(caret, INPUT_Y + 4.5F, 0.7F, INPUT_H - 9.0F, col(SOFT, alpha), 0.0F);
        }

        boolean addHovered = MenuUi.inside(px, py, LX, ADD_Y, LW, ADD_H);
        float ah = animate(addHover, addHovered ? 1.0F : 0.0F, 0.14F);
        MenuUi.rect(LX, ADD_Y, LW, ADD_H, col(MenuUi.mix(ColorUtil.getColor(40, 93, 181, 255),
                ColorUtil.getColor(52, 108, 201, 255), ah), alpha), 6.5F);
        MenuUi.icon(ICON_PLUS, LX + 8.0F, ADD_Y + 7.0F, 8.5F, 8.5F, col(WHITE, alpha));
        String addLabel = "Add account";
        MenuUi.textVC(Fonts.sadnesBold, addLabel, LX + LW * 0.5F - MenuUi.width(Fonts.sadnesBold, addLabel, 7.6F) * 0.5F + 5.0F,
                ADD_Y, ADD_H, 7.6F, col(WHITE, alpha));

        renderSideRow(RANDOM_Y, ICON_DICE, "Random nick", px, py, alpha,
                MenuUi.inside(px, py, LX, RANDOM_Y, LW, SIDE_ROW_H), randomHover);
        renderSideRow(MS_Y, ICON_MS, "Microsoft login", px, py, alpha,
                MenuUi.inside(px, py, LX, MS_Y, LW, SIDE_ROW_H), msHover);

        boolean clearHovered = MenuUi.inside(px, py, LX, CLEAR_Y, LW, CLEAR_H);
        float ch = animate(clearHover, clearHovered ? 1.0F : 0.0F, 0.14F);
        MenuUi.rect(LX, CLEAR_Y, LW, CLEAR_H, col(MenuUi.mix(WHITE, PINK, ch), alpha), 7.0F);
        MenuUi.outline(LX, CLEAR_Y, LW, CLEAR_H, 0.6F, col(MenuUi.mix(BORDER, PINK_BORDER, ch), alpha), 7.0F);
        MenuUi.icon(ICON_TRASH, LX + 7.0F, CLEAR_Y + 6.0F, 8.0F, 8.0F, col(RED, alpha));
        MenuUi.textVC(Fonts.sadnesBold, "Clear all", LX + 20.0F, CLEAR_Y, CLEAR_H, 7.6F, col(RED, alpha));
    }

    private void renderSideRow(float y, Identifier icon, String label, float px, float py, float alpha,
                               boolean hovered, Animation hover) {
        float hv = animate(hover, hovered ? 1.0F : 0.0F, 0.14F);
        MenuUi.rect(LX, y, LW, SIDE_ROW_H, col(MenuUi.mix(ColorUtil.getColor(253, 253, 255, 245),
                ColorUtil.getColor(240, 246, 255, 255), hv), alpha), 7.0F);
        MenuUi.outline(LX, y, LW, SIDE_ROW_H, 0.6F,
                col(MenuUi.mix(ColorUtil.getColor(238, 242, 250, 255), ROW_BORDER, hv), alpha), 7.0F);
        MenuUi.icon(icon, LX + 5.0F, y + (SIDE_ROW_H - 11.0F) * 0.5F, 11.0F, 11.0F, col(NAVY, alpha));
        MenuUi.textVC(Fonts.sadnesBold, label, LX + 21.0F, y, SIDE_ROW_H, 7.6F, col(TEXT, alpha));
    }

    private void renderList(float px, float py, float alpha) {
        boolean searchHover = MenuUi.inside(px, py, RX, SEARCH_Y, RW, SEARCH_H);
        MenuUi.rect(RX, SEARCH_Y, RW, SEARCH_H, col(WHITE, alpha), 6.0F);
        MenuUi.outline(RX, SEARCH_Y, RW, SEARCH_H, searchFocused ? 1.0F : 0.6F,
                col(searchFocused ? RING : (searchHover ? ROW_BORDER : BORDER), alpha), 6.0F);
        MenuUi.icon(ICON_SEARCH, RX + 7.0F, SEARCH_Y + 5.5F, 8.0F, 8.0F, col(MUTED, alpha));
        boolean empty = search.isEmpty();
        String shown = empty && !searchFocused ? "Search accounts" : search;
        MenuUi.textVC(Fonts.sadnes, shown, RX + 20.0F, SEARCH_Y, SEARCH_H, 6.8F, col(empty && !searchFocused ? MUTED : TEXT, alpha));

        List<Account> list = filtered();
        float viewH = LIST_BOTTOM - LIST_TOP;
        scrollTarget = clamp(scrollTarget, 0.0F, Math.max(0.0F, list.size() * ROW_H - viewH));
        scroll += (scrollTarget - scroll) * 0.35F;

        if (!list.isEmpty()) {
            Scissor.enable(MenuUi.x(RX), MenuUi.y(LIST_TOP), MenuUi.z(RW), MenuUi.z(viewH));
            for (int i = 0; i < list.size(); i++) {
                float rowY = LIST_TOP + i * ROW_H - scroll;
                if (rowY + ROW_CARD_H < LIST_TOP - 2.0F || rowY > LIST_BOTTOM + 2.0F) continue;
                renderRow(list.get(i), rowY, px, py, alpha);
            }
            Scissor.disable();
        }

        if (list.isEmpty()) renderEmpty(px, py, alpha);
    }

    private void renderRow(Account account, float rowY, float px, float py, float alpha) {
        boolean hovered = MenuUi.inside(px, py, RX, rowY, RW, ROW_CARD_H)
                && MenuUi.inside(px, py, RX, LIST_TOP, RW, LIST_BOTTOM - LIST_TOP);
        boolean selected = account.name.equalsIgnoreCase(AltManager.get().currentName());
        float hv = animate(account.hoverAnim, hovered ? 1.0F : 0.0F, 0.14F);
        float sv = animate(account.selectAnim, selected ? 1.0F : 0.0F, 0.18F);

        if (hv > 0.01F) {
            MenuUi.rect(RX, rowY, RW, ROW_CARD_H, col(ROW_HOVER, alpha * hv), 7.5F);
            MenuUi.outline(RX, rowY, RW, ROW_CARD_H, 0.6F, col(ROW_BORDER, alpha * hv), 7.5F);
        }
        if (sv > 0.01F) {
            MenuUi.rect(RX + 1.0F, rowY + 1.0F, RW - 2.0F, ROW_CARD_H - 2.0F, col(WHITE, alpha * sv), 7.0F);
            MenuUi.outline(RX + 1.0F, rowY + 1.0F, RW - 2.0F, ROW_CARD_H - 2.0F, 0.6F,
                    col(ColorUtil.getColor(238, 242, 250, 255), alpha * sv), 7.0F);
        }

        float headY = rowY + (ROW_CARD_H - HEAD_SIZE) * 0.5F;
        if (sv > 0.01F) {
            MenuUi.rect(HEAD_X - 2.5F, headY - 2.5F, HEAD_SIZE + 5.0F, HEAD_SIZE + 5.0F, col(WHITE, alpha * sv), 7.0F);
            MenuUi.outline(HEAD_X - 2.0F, headY - 2.0F, HEAD_SIZE + 4.0F, HEAD_SIZE + 4.0F, 1.4F,
                    col(RING, alpha * sv), 6.5F);
        }
        MenuUi.head(account.headUrl(), HEAD_X, headY, HEAD_SIZE, 5.0F, col(WHITE, alpha));

        MenuUi.text(Fonts.sadnesBold, account.name, TEXT_X, rowY + 6.4F, 7.6F, col(TEXT, alpha));
        String sub;
        int subColor;
        if (selected) {
            sub = "Active now";
            subColor = ACTIVE;
        } else {
            sub = "Offline В· added " + ago(account);
            subColor = MUTED;
        }
        MenuUi.text(Fonts.sadnes, sub, TEXT_X, rowY + 17.0F, 6.6F, col(subColor, alpha));

        boolean pinHovered = MenuUi.inside(px, py, PIN_X, rowY + 7.0F, 16.0F, 16.0F) && hovered;
        boolean trashHovered = MenuUi.inside(px, py, TRASH_X, rowY + 7.0F, 16.0F, 16.0F) && hovered;
        float actions = Math.max(hv, account.favorite ? 1.0F : 0.0F);
        if (actions > 0.03F) {
            if (account.favorite) {
                MenuUi.rect(PIN_X, rowY + 7.0F, 16.0F, 16.0F, col(ColorUtil.getColor(219, 233, 253, 255), alpha * actions), 5.0F);
            } else if (pinHovered) {
                MenuUi.rect(PIN_X, rowY + 7.0F, 16.0F, 16.0F, col(ColorUtil.getColor(243, 248, 255, 255), alpha * actions), 5.0F);
            }
            MenuUi.icon(ICON_PIN, PIN_X + 3.5F, rowY + 10.5F, 9.0F, 9.0F,
                    col(account.favorite ? ACCENT : (pinHovered ? NAVY : MUTED), alpha * actions));
            MenuUi.icon(ICON_TRASH, TRASH_X + 4.0F, rowY + 11.0F, 8.0F, 8.0F,
                    col(trashHovered ? RED : MUTED, alpha * actions));
        }
    }

    private void renderEmpty(float px, float py, float alpha) {
        float cx = RX + RW * 0.5F;
        boolean hasAny = !AltManager.get().getAccounts().isEmpty();
        MenuUi.texture(GHOST, cx - 15.0F, 266.0F, 30.0F, 27.0F, col(ColorUtil.getColor(198, 217, 246, 255), alpha));
        String title = hasAny ? "No accounts found" : "No accounts yet";
        MenuUi.textCentered(Fonts.sadnesBold, title, cx, 304.0F, 9.6F, col(TEXT, alpha));
        if (hasAny) {
            MenuUi.textCentered(Fonts.sadnes, "Try a different search", cx, 322.0F, 7.2F, col(MUTED, alpha));
        } else {
            MenuUi.textCentered(Fonts.sadnes, "Type a nickname on the left or roll a", cx, 321.0F, 7.2F, col(MUTED, alpha));
            MenuUi.textCentered(Fonts.sadnes, "random one", cx, 332.0F, 7.2F, col(MUTED, alpha));
        }
    }

    private void renderToast(float alpha) {
        if (toastAt == 0L) return;
        long elapsed = System.currentTimeMillis() - toastAt;
        if (elapsed > 2600L) {
            toastAt = 0L;
            return;
        }
        float fade = Math.min(1.0F, elapsed / 140.0F);
        if (elapsed > 2200L) fade = Math.min(fade, 1.0F - (elapsed - 2200.0F) / 400.0F);
        if (toastText.isEmpty()) return;
        MenuUi.text(Fonts.sadnes, toastText, 85.5F, 283.5F, 6.2F, col(SOFT, alpha * fade));
    }

    public boolean mouseClicked(double rawX, double rawY, int button) {
        reveal.update();
        if (reveal.get() < 0.7F) return false;
        float px = MenuUi.mx(rawX);
        float py = MenuUi.my(rawY);

        if (button == 1 || button == 2) {
            List<Account> list = filtered();
            if (px >= RX && px <= RX + RW && py >= LIST_TOP && py <= LIST_BOTTOM && !list.isEmpty()) {
                int index = (int) ((py - LIST_TOP + scroll) / ROW_H);
                if (index >= 0 && index < list.size()) {
                    float rowY = LIST_TOP + index * ROW_H - scroll;
                    if (py <= rowY + ROW_CARD_H) {
                        mc.setScreen(new SkinFileScreen(mc.currentScreen, button == 1));
                    }
                }
            }
            return true;
        }

        if (button != 0) return true;

        if (!MenuUi.inside(px, py, PX, PY, PW, PH)) {
            back();
            return true;
        }

        if (MenuUi.inside(px, py, BACK_X, BACK_Y, BACK_S, BACK_S)) {
            back();
            return true;
        }

        inputFocused = MenuUi.inside(px, py, LX, INPUT_Y, LW, INPUT_H);
        searchFocused = MenuUi.inside(px, py, RX, SEARCH_Y, RW, SEARCH_H);
        if (inputFocused || searchFocused) return true;

        if (MenuUi.inside(px, py, LX, ADD_Y, LW, ADD_H)) {
            addFromInput();
            return true;
        }
        if (MenuUi.inside(px, py, LX, RANDOM_Y, LW, SIDE_ROW_H)) {
            addAccount(AltManager.get().randomName(input));
            return true;
        }
        if (MenuUi.inside(px, py, LX, MS_Y, LW, SIDE_ROW_H)) {
            toast("Microsoft login is not available");
            return true;
        }
        if (MenuUi.inside(px, py, LX, CLEAR_Y, LW, CLEAR_H)) {
            clearAll();
            return true;
        }

        List<Account> list = filtered();
        if (px >= RX && px <= RX + RW && py >= LIST_TOP && py <= LIST_BOTTOM) {
            int index = (int) ((py - LIST_TOP + scroll) / ROW_H);
            if (index >= 0 && index < list.size()) {
                float rowY = LIST_TOP + index * ROW_H - scroll;
                if (py <= rowY + ROW_CARD_H) {
                    Account account = list.get(index);
                    if (MenuUi.inside(px, py, PIN_X, rowY + 7.0F, 16.0F, 16.0F)) {
                        AltManager.get().toggleFavorite(account);
                        scrollTarget = 0.0F;
                        return true;
                    }
                    if (MenuUi.inside(px, py, TRASH_X, rowY + 7.0F, 16.0F, 16.0F)) {
                        AltManager.get().remove(account);
                        return true;
                    }
                    AltManager.get().login(account);
                    return true;
                }
            }
        }
        return true;
    }

    public boolean mouseScrolled(double rawX, double rawY, double horizontal, double vertical) {
        if (reveal.get() < 0.7F) return false;
        float px = MenuUi.mx(rawX);
        float py = MenuUi.my(rawY);
        if (MenuUi.inside(px, py, RX, LIST_TOP - 10.0F, RW, LIST_BOTTOM - LIST_TOP + 20.0F)) {
            float viewH = LIST_BOTTOM - LIST_TOP;
            float max = Math.max(0.0F, filtered().size() * ROW_H - viewH);
            scrollTarget = clamp(scrollTarget - (float) vertical * 26.0F, 0.0F, max);
            return true;
        }
        return false;
    }

    public boolean charTyped(CharInput input) {
        if (reveal.get() < 0.7F) return false;
        if (!input.isValidChar()) return false;
        String value = input.asString();
        if (value == null || value.isEmpty()) return false;
        if (inputFocused) {
            if (this.input.length() >= 16) return true;
            char c = value.charAt(0);
            if (!Character.isLetterOrDigit(c) && c != '_') return true;
            this.input += value;
            return true;
        }
        if (searchFocused) {
            if (search.length() >= 20) return true;
            search += value;
            scrollTarget = 0.0F;
            return true;
        }
        return false;
    }

    public boolean keyPressed(KeyInput keyInput) {
        if (reveal.get() < 0.7F) return false;
        int key = keyInput.key();
        boolean ctrl = (keyInput.modifiers() & 2) != 0;

        if (key == 256) {
            back();
            return true;
        }
        if (key == 257 || key == 335) {
            if (inputFocused) {
                addFromInput();
                return true;
            }
            return false;
        }
        if (key == 259) {
            if (inputFocused && !input.isEmpty()) {
                input = input.substring(0, input.length() - 1);
                return true;
            }
            if (searchFocused && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                return true;
            }
            return false;
        }
        if (key == 86 && ctrl) {
            String clip = mc.keyboard == null ? null : mc.keyboard.getClipboard();
            if (clip == null) return false;
            if (inputFocused) {
                input = sanitize(clip);
                return true;
            }
            if (searchFocused) {
                search = clip.trim();
                return true;
            }
        }
        return false;
    }

    private void addFromInput() {
        addAccount(input);
    }

    private void addAccount(String raw) {
        String name = sanitize(raw);
        if (name.isEmpty()) {
            toast("Type a nickname first");
            return;
        }
        Account account = AltManager.get().add(name);
        if (account == null) {
            toast("This account already exists");
            return;
        }
        input = "";
        search = "";
        scrollTarget = 0.0F;
        scroll = 0.0F;
        toast(name + " added");
    }

    private void clearAll() {
        List<Account> accounts = AltManager.get().getAccounts();
        if (accounts.isEmpty()) {
            toast("There are no accounts");
            return;
        }
        for (Account account : new ArrayList<>(accounts)) AltManager.get().remove(account);
        scrollTarget = 0.0F;
        scroll = 0.0F;
        toast("All accounts removed");
    }

    private void toast(String text) {
        toastText = text;
        toastAt = System.currentTimeMillis();
    }

    private List<Account> filtered() {
        String query = search.trim().toLowerCase();
        List<Account> list = new ArrayList<>();
        for (Account account : AltManager.get().getAccounts()) {
            if (account.name == null) continue;
            if (query.isEmpty() || account.name.toLowerCase().contains(query)) list.add(account);
        }
        list.sort((first, second) -> {
            if (first.favorite != second.favorite) return first.favorite ? -1 : 1;
            return Long.compare(second.created, first.created);
        });
        return list;
    }

    private String ago(Account account) {
        long days = (System.currentTimeMillis() - account.created) / 86_400_000L;
        if (days <= 0L) return "today";
        if (days == 1L) return "yesterday";
        if (days < 30L) return days + " days ago";
        long months = days / 30L;
        if (months == 1L) return "a month ago";
        if (months < 12L) return months + " months ago";
        return (months / 12L) + " years ago";
    }

    private String sanitize(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim().replaceAll("\\s+", "");
        StringBuilder builder = new StringBuilder();
        for (char c : trimmed.toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == '_') builder.append(c);
            if (builder.length() >= 16) break;
        }
        return builder.toString();
    }

    private float animate(Animation animation, float target, float duration) {
        if (Math.abs(animation.getToValue() - target) > 0.001F) {
            animation.run(target, duration, Easings.CUBIC_OUT);
        }
        animation.update();
        return animation.get();
    }

    private static int col(int color, float alpha) {
        return MenuUi.alpha(color, alpha);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}

