package dev.wtfpolar.gui;

import dev.wtfpolar.Client;
import dev.wtfpolar.cloud.CloudConfigs;
import dev.wtfpolar.config.ConfigManager;
import dev.wtfpolar.cosmetic.AccountLink;
import dev.wtfpolar.gui.anim.Ease;
import dev.wtfpolar.gui.anim.Spring;
import dev.wtfpolar.gui.gfx.Renderer2D;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AppleClickGui {
    public static final float DW = 1920f;
    public static final float DH = 1080f;

    private static final float W = 1040f, H = 665f;
    private static final float OX = (DW - W) * 0.5f, OY = (DH - H) * 0.5f;
    private static final float RADIUS = 24f;

    private static final DateTimeFormatter SUBSCRIPTION_DATE =
            DateTimeFormatter.ofPattern("dd.MM.uuuu").withZone(ZoneId.systemDefault());

    private static final float PROFILE_Y = H - 64f;
    private boolean profileOpen;
    private byte[] profileAvatar;
    private int profileTexture;

    private static final float SIDEBAR_W = 216f;
    private static final float SCALE_X = SIDEBAR_W + 8f, SCALE_Y = H - 126f, SCALE_W = 206f, SCALE_H = 110f;
    private static final float NAV_X = 16f, NAV_W = 184f, NAV_H = 40f, NAV_GAP = 2f;
    private static final float LOGO_H = 79f;
    private static final float GROUP_H = 36f;

    private static final float MAIN_X = 233f, MAIN_W = 791f, MAIN_Y = 16f, TOP_H = 40f;
    private static final float GRID_Y = 72f, GRID_H = 577f;

    private static final float COLW = 390f, GAP = 12f;
    private static final float HEAD_H = 40f;

    private static final float COLLAPSED_H = HEAD_H + 2f;

    private static final float HEAD_CY = HEAD_H * 0.5f + 1f;

    private static final float ROW_PAD = 17f;
    private static final float INNER = COLW - 2f * ROW_PAD;
    private static final float NAME_X = 40f;
    private static final float SLIDER_LABEL_W = 148f;
    private static final float SLIDER_X = ROW_PAD + SLIDER_LABEL_W + 12f;
    private static final float SLIDER_W = 140f;
    private static final float VALUE_W = 44f;
    private static final float FIELD_W = 128f, FIELD_H = 24f;
    private static final float TOGGLE_W = 28f, TOGGLE_H = 16f;
    private static final float TOGGLE_X = COLW - ROW_PAD - TOGGLE_W;
    private static final float BIND_W = 56f, BIND_H = 20f;
    private static final float TEXT_W = 92f, TEXT_H = 20f;
    private static final float COLOR_W = 46f, COLOR_H = 14f;
    private static final float POPUP_W = 148f, POPUP_ROW = 22f;

    private static final float SEARCH_W = 220f, SEARCH_H = TOP_H;
    private static final float SEARCH_X = W - 16f - SEARCH_W, SEARCH_Y = MAIN_Y;

    private static final int H_NONE = 0, H_TOGGLE = 1, H_ROW = 2, H_CARD = 3, H_NAV = 4, H_SEARCH = 5,
            H_MODBIND = 6, H_HEADER = 7, H_RESIZE = 8,
            H_CFG_NEW = 9, H_CFG_LOAD = 10, H_CFG_SAVE = 11, H_CFG_DELETE = 12,
            H_CLOUD_REFRESH = 13, H_CLOUD_INSTALL = 14, H_CLOUD_SITE = 15;

    private static final float CFG_BTN = 30f, CFG_BTN_GAP = 6f;
    private static final float CLOUD_ROW_H = 92f;

    private static final float GRIP = 22f;
    private static final float ZOOM_MIN = 1f, ZOOM_MAX = 1.5f;

    private static final class RowState {
        final Model.Setting s;
        float dividerY, top, bottom, labelCY, descCY, ctrl;
        final Spring hover = Spring.smooth(0f);
        final Spring on = Spring.bouncy(0f);
        final Spring fill = Spring.smooth(0f);
        final Spring thumb = Spring.snappy(0f);
        final Spring open = Spring.smooth(0f);
        boolean[] sel;
        boolean listening;

        RowState(Model.Setting s) {
            this.s = s;
        }
    }

    private static final class Card {
        final Model.Module m;
        RowState[] rows = new RowState[0];
        float h;

        float fullH;

        boolean expanded;
        final Spring open = Spring.smooth(0f);
        int col;
        float tx, ty, bornAt;
        final Spring x = Spring.smooth(0f);
        final Spring y = Spring.smooth(0f);
        final Spring enable = Spring.bouncy(0f);
        final Spring hover = Spring.smooth(0f);
        final Spring dim = Spring.smooth(0f);
        float pulse;

        float badgeW = 0f;

        Card(Model.Module m) {
            this.m = m;
        }
    }

    private static final class Nav {

        int cat = -1;
        String label;
        float y;
        final Spring hover = Spring.smooth(0f);
        final Spring sel = Spring.snappy(0f);

        boolean isLabel() {
            return cat < 0;
        }
    }

    private Model.Root data;
    private final Map<Model.Module, Card> cache = new IdentityHashMap<>();
    private List<Card> view = new ArrayList<>();
    private final List<Nav> navs = new ArrayList<>();

    private boolean open;
    private final Spring openAnim = new Spring(0f, 190f, 21f);
    private float clock;
    private int cat;
    private String search = "";
    private boolean searchFocus;
    private final Spring searchF = Spring.smooth(0f);
    private final Spring headerAnim = Spring.smooth(1f);

    private float scroll, scrollTarget, contentH, scrollFade;
    private float lastScale = 1f, lastOffX, lastOffY;
    private float mx, my;
    private float pa = 1f;

    public float backdropAlpha() {
        return pa;
    }

    private float zoom = InterfaceScale.gui() / 100f;
    private boolean resizing;
    private float resizeZoom0 = 1f, resizeR0 = 1f;

    private int hType = H_NONE;
    private Card hCard;
    private RowState hRow;
    private int hNav = -1;

    private final List<String> configs = new ArrayList<>();
    private String activeConfig;
    private int hConfig = -1;
    private int hCloud = -1;
    private int confirmDelete = -1;
    private boolean createMode;
    private String createText = "";
    private boolean modelDirty;

    private Card dragCard;
    private RowState dragRow;
    private Card popCard;
    private RowState popRow;
    private boolean popupClosing;
    private RowState listenRow;
    private Card listenCard;
    private RowState editRow;
    private boolean toggleTextMode;

    public AppleClickGui(Model.Root data) {
        this.data = data;
        buildNav();
        rebuild(true);
    }

    public void setModel(Model.Root next) {
        this.data = next;
        this.cat = Math.max(0, Math.min(cat, next.categories.length - 1));
        this.search = "";
        this.searchFocus = false;
        this.scroll = 0f;
        this.scrollTarget = 0f;
        this.cache.clear();
        this.view.clear();
        this.popRow = null;
        this.popCard = null;
        this.listenRow = null;
        this.listenCard = null;
        this.editRow = null;
        this.dragRow = null;
        this.dragCard = null;
        this.navs.clear();
        buildNav();
        refreshConfigs();
        rebuild(true);
    }

    public boolean isOpen() {
        return open;
    }

    public boolean isVisible() {
        return open || openAnim.value > 0.003f || Math.abs(openAnim.velocity) > 0.01f;
    }

    public void hideNow() {
        openAnim.set(0f);
        pa = 0f;
    }

    public void open() {
        if (open) {
            return;
        }
        open = true;
        openAnim.target = 1f;
        headerAnim.set(0f);
        headerAnim.target = 1f;
        refreshConfigs();
        syncStatesFromModules();
    }

    private void syncStatesFromModules() {
        for (Card c : cache.values()) {
            if (c.m.state == null) {
                continue;
            }
            boolean on = c.m.state.getAsBoolean();
            if (on != c.m.enabled) {
                c.m.enabled = on;
                c.enable.target = on ? 1f : 0f;
                layout(c);
            }
        }
        reflow();
    }

    public void close() {
        if (!open) {
            return;
        }
        open = false;
        profileOpen = false;
        openAnim.target = 0f;
        dragRow = null;
        dragCard = null;
        searchFocus = false;
        editRow = null;
        if (listenRow != null) {
            listenRow.listening = false;
            listenRow = null;
        }
        listenCard = null;
        cancelCreate();
        discardPopup();
    }

    private void buildNav() {
        List<Nav> out = new ArrayList<>();
        if (data == null || data.categories == null) {
            return;
        }
        boolean[] used = new boolean[data.categories.length];
        String[][] groups = {
                {"Main", "COMBAT", "MOVEMENT", "PLAYER"},
                {"Render", "RENDER"},
                {"Client", "OTHER", "PVE", "CONFIG", "CLOUD"}
        };
        float y = 24f + LOGO_H + NAV_GAP;
        for (String[] group : groups) {
            List<Integer> members = new ArrayList<>();
            for (int i = 1; i < group.length; i++) {
                int idx = indexOfCategory(group[i]);
                if (idx >= 0 && !used[idx]) {
                    members.add(idx);
                }
            }
            if (members.isEmpty()) {
                continue;
            }
            Nav label = new Nav();
            label.label = group[0];
            label.y = y;
            out.add(label);
            y += GROUP_H + NAV_GAP;
            for (int idx : members) {
                used[idx] = true;
                Nav item = new Nav();
                item.cat = idx;
                item.label = data.categories[idx].name;
                item.y = y;
                out.add(item);
                y += NAV_H + NAV_GAP;
            }
        }
        List<Integer> rest = new ArrayList<>();
        for (int i = 0; i < used.length; i++) {
            if (!used[i]) {
                rest.add(i);
            }
        }
        if (!rest.isEmpty()) {
            Nav label = new Nav();
            label.label = "More";
            label.y = y;
            out.add(label);
            y += GROUP_H + NAV_GAP;
            for (int idx : rest) {
                Nav item = new Nav();
                item.cat = idx;
                item.label = data.categories[idx].name;
                item.y = y;
                out.add(item);
                y += NAV_H + NAV_GAP;
            }
        }
        navs.addAll(out);
    }

    private int indexOfCategory(String id) {
        for (int i = 0; i < data.categories.length; i++) {
            if (id.equals(data.categories[i].id)) {
                return i;
            }
        }
        return -1;
    }

    private Nav navAt(float px, float py) {
        for (Nav n : navs) {
            if (n.isLabel()) {
                continue;
            }
            if (px >= NAV_X && px <= NAV_X + NAV_W && py >= n.y && py <= n.y + NAV_H) {
                return n;
            }
        }
        return null;
    }

    private int navIndexOf(int category) {
        for (int i = 0; i < navs.size(); i++) {
            Nav n = navs.get(i);
            if (!n.isLabel() && n.cat == category) {
                return i;
            }
        }
        return -1;
    }

    private Card card(Model.Module m) {
        Card c = cache.get(m);
        if (c != null) {
            return c;
        }
        c = new Card(m);
        layout(c);
        cache.put(m, c);
        return c;
    }

    private void layout(Card c) {
        Model.Module m = c.m;
        c.enable.set(m.enabled ? 1f : 0f);
        List<Model.Setting> visible = new ArrayList<>();
        if (m.settings != null) {
            for (Model.Setting setting : m.settings) {
                if (setting.visible == null || setting.visible.get()) {
                    visible.add(setting);
                }
            }
        }
        c.rows = new RowState[visible.size()];
        float y = HEAD_H + 1f;
        for (int i = 0; i < c.rows.length; i++) {
            Model.Setting s = visible.get(i);
            RowState rs = new RowState(s);
            boolean multiline = s.desc != null && s.desc.length > 0
                    && !"mode".equals(s.kind) && !"multi".equals(s.kind) && !"slider".equals(s.kind);
            float h = "mode".equals(s.kind) || "multi".equals(s.kind) ? 48f
                    : "slider".equals(s.kind) ? 40f
                    : multiline ? 56f : 40f;
            rs.dividerY = y;
            rs.top = y + 1f;
            rs.bottom = rs.top + h;
            rs.labelCY = rs.top + (multiline ? 20f : h * 0.5f);
            rs.descCY = rs.top + 36f;
            rs.ctrl = "mode".equals(s.kind) || "multi".equals(s.kind) ? rs.top + (h - FIELD_H) * 0.5f : rs.labelCY;
            if ("slider".equals(s.kind)) {
                rs.fill.set((s.value - s.min) / Math.max(0.0001f, s.max - s.min));
            } else if ("toggle".equals(s.kind) || "check".equals(s.kind)) {
                rs.on.set(s.on ? 1f : 0f);
            } else if ("multi".equals(s.kind)) {
                rs.sel = new boolean[s.options.length];
                if (s.selected != null) {
                    for (int idx : s.selected) {
                        if (idx >= 0 && idx < rs.sel.length) {
                            rs.sel[idx] = true;
                        }
                    }
                }
            }
            c.rows[i] = rs;
            y = rs.bottom;
        }
        c.fullH = Math.max(COLLAPSED_H, y + 1f);
        c.h = COLLAPSED_H + (c.fullH - COLLAPSED_H) * Ease.clamp01(c.open.value);
    }

    private void refreshLayout() {
        Model.Setting keep = popRow != null && popRow.open.target > 0.5f ? popRow.s : null;
        Card keepCard = keep != null ? popCard : null;

        for (Card c : cache.values()) {
            layout(c);
        }
        rebuild(true);

        popRow = null;
        popCard = null;
        if (keep != null && keepCard != null) {
            for (RowState rs : keepCard.rows) {
                if (rs.s == keep) {
                    rs.open.set(1f);
                    popRow = rs;
                    popCard = keepCard;
                    popupClosing = false;
                    break;
                }
            }
        }
    }

    private void rebuild(boolean snap) {
        if (data == null || data.categories.length == 0) {
            view = new ArrayList<>();
            contentH = 0f;
            return;
        }
        if (isConfigsPage() || isCloudPage()) {
            view = new ArrayList<>();
            contentH = 0f;
            return;
        }
        List<Model.Module> mods = new ArrayList<>();
        String q = search.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            mods.addAll(Arrays.asList(data.categories[cat].modules));
        } else {
            for (Model.Category category : data.categories) {
                for (Model.Module m : category.modules) {
                    if (m.name.toLowerCase(Locale.ROOT).contains(q)) {
                        mods.add(m);
                    }
                }
            }
        }
        float[] colH = new float[2];
        int[] colCount = new int[2];
        List<Card> next = new ArrayList<>();
        for (Model.Module m : mods) {
            Card c = card(m);

            int col = colH[0] <= colH[1] ? 0 : 1;
            c.col = col;
            c.tx = MAIN_X + col * (COLW + GAP);
            c.ty = GRID_Y + colH[col];
            colH[col] += c.fullH + GAP;
            boolean wasVisible = view.contains(c);
            c.x.target = c.tx;
            c.y.target = c.ty;
            if (snap || !wasVisible) {
                c.x.set(c.tx);
                c.y.set(c.ty);
                c.bornAt = clock + 0.05f * col + 0.075f * colCount[col];
            }
            colCount[col]++;
            next.add(c);
        }
        view = next;
        contentH = Math.max(0f, Math.max(colH[0], colH[1]) - GAP);
        scrollTarget = Math.min(scrollTarget, maxScroll());
    }

    private float maxScroll() {
        if (isCloudPage()) {
            float visible = GRID_H - COLLAPSED_H - GAP;
            return Math.max(0f, cloudContentH() - visible + 14f);
        }
        if (isConfigsPage()) {
            float visible = GRID_H - COLLAPSED_H - GAP;
            return Math.max(0f, configContentH() - visible + 14f);
        }
        return Math.max(0f, contentH - GRID_H + 14f);
    }

    private boolean isConfigsPage() {
        return data != null && cat >= 0 && cat < data.categories.length
                && "CONFIG".equals(data.categories[cat].id);
    }

    private ConfigManager configManager() {
        try {
            Client client = Client.get();
            return client == null ? null : client.configManager();
        } catch (Throwable t) {
            return null;
        }
    }

    private void refreshConfigs() {
        configs.clear();
        ConfigManager manager = configManager();
        if (manager == null) {
            return;
        }
        try {
            for (String name : manager.listConfigs()) {
                if (name != null && !name.isBlank()) {
                    configs.add(name);
                }
            }
            configs.sort((a, b) -> {
                boolean ra = a.equalsIgnoreCase(ConfigManager.RESET_CONFIG);
                boolean rb = b.equalsIgnoreCase(ConfigManager.RESET_CONFIG);
                if (ra != rb) {
                    return ra ? -1 : 1;
                }
                return String.CASE_INSENSITIVE_ORDER.compare(a, b);
            });
        } catch (Throwable ignored) {
        }
    }

    private float configTop() {
        return GRID_Y + COLLAPSED_H + GAP;
    }

    private float configX(int index) {
        return MAIN_X + (index % 2) * (COLW + GAP);
    }

    private float configY(int index) {
        return configTop() + (index / 2) * (COLLAPSED_H + GAP);
    }

    private float configContentH() {
        int rows = (configs.size() + 1) / 2;
        return rows <= 0 ? 0f : rows * (COLLAPSED_H + GAP) - GAP;
    }

    private boolean isCloudPage() {
        return data != null && cat >= 0 && cat < data.categories.length
                && "CLOUD".equals(data.categories[cat].id);
    }

    private float cloudTop() {
        return GRID_Y + COLLAPSED_H + GAP;
    }

    private float cloudY(int index) {
        return cloudTop() + index * (CLOUD_ROW_H + GAP);
    }

    private float cloudContentH() {
        int count = CloudConfigs.items().size();
        return count <= 0 ? 0f : count * (CLOUD_ROW_H + GAP) - GAP;
    }

    private void openCloudSite() {
        try {
            net.minecraft.util.Util.getOperatingSystem().open(CloudConfigs.SITE);
        } catch (Throwable ignored) {
        }
    }

    private void beginCreate() {
        createMode = true;
        createText = "";
        searchFocus = false;
        editRow = null;
        listenRow = null;
        listenCard = null;
    }

    private void cancelCreate() {
        createMode = false;
        createText = "";
    }

    private void commitCreate() {
        String name = sanitizeName(createText);
        cancelCreate();
        if (name.isEmpty()) {
            return;
        }
        ConfigManager manager = configManager();
        if (manager == null) {
            return;
        }
        try {
            manager.save(name);
            activeConfig = name;
            notifyInfo("Config \"" + name + "\" saved");
        } catch (Throwable ignored) {
            return;
        }
        scroll = 0f;
        scrollTarget = 0f;
        refreshConfigs();
    }

    private static String sanitizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw.trim().replaceAll("[\\\\/:*?\"<>|]", "");
        if (name.length() > 24) {
            name = name.substring(0, 24);
        }
        return name;
    }

    private void notifyInfo(String text) {
        try {
            dev.wtfpolar.utils.notification.NotificationManager.send(text,
                    dev.wtfpolar.utils.notification.NotificationManager.Type.INFO);
        } catch (Throwable ignored) {
        }
    }

    private void notifyWarn(String text) {
        try {
            dev.wtfpolar.utils.notification.NotificationManager.send(text,
                    dev.wtfpolar.utils.notification.NotificationManager.Type.WARNING);
        } catch (Throwable ignored) {
        }
    }

    private void saveConfig(int index) {
        ConfigManager manager = configManager();
        if (manager == null || index < 0 || index >= configs.size()) {
            return;
        }
        try {
            manager.save(configs.get(index));
            activeConfig = configs.get(index);
            notifyInfo("Config \"" + configs.get(index) + "\" saved");
        } catch (Throwable ignored) {
        }
        refreshConfigs();
    }

    private void deleteConfig(int index) {
        ConfigManager manager = configManager();
        if (manager == null || index < 0 || index >= configs.size()) {
            return;
        }
        String name = configs.get(index);
        try {
            manager.delete(name);
            notifyWarn("Config \"" + name + "\" deleted");
        } catch (Throwable ignored) {
        }
        if (name.equals(activeConfig)) {
            activeConfig = null;
        }
        refreshConfigs();
        scrollTarget = Math.min(scrollTarget, maxScroll());
    }

    private void loadConfig(int index) {
        ConfigManager manager = configManager();
        if (manager == null || index < 0 || index >= configs.size()) {
            return;
        }
        String name = configs.get(index);
        try {
            if (manager.load(name)) {
                activeConfig = name;
                modelDirty = true;
                notifyInfo(name.equalsIgnoreCase(ConfigManager.RESET_CONFIG)
                        ? "Settings reset"
                        : "Config \"" + name + "\" loaded");
            }
        } catch (Throwable ignored) {
        }
    }

    private void reloadModel() {
        Model.Root next;
        try {
            next = ModelBuilder.build();
        } catch (Throwable t) {
            return;
        }
        if (next == null || next.categories == null || next.categories.length == 0) {
            return;
        }
        int keep = Math.max(0, Math.min(cat, next.categories.length - 1));
        data = next;
        cat = keep;
        cache.clear();
        view.clear();
        popRow = null;
        popCard = null;
        editRow = null;
        listenRow = null;
        listenCard = null;
        dragRow = null;
        dragCard = null;
        rebuild(true);
    }

    private void reflow() {
        if (view.isEmpty()) {
            contentH = 0f;
            return;
        }
        float[] colH = new float[2];
        for (Card c : view) {
            int col = c.col;
            c.tx = MAIN_X + col * (COLW + GAP);
            c.ty = GRID_Y + colH[col];
            c.x.target = c.tx;
            c.y.target = c.ty;
            colH[col] += c.h + GAP;
        }
        contentH = Math.max(0f, Math.max(colH[0], colH[1]) - GAP);
        scrollTarget = Math.min(scrollTarget, maxScroll());
    }

    private void toggleModule(Card c) {
        if (c == null) {
            return;
        }
        if (c.m.toggle != null) {
            c.m.toggle.run();
        }
        if (c.m.state != null) {
            c.m.enabled = c.m.state.getAsBoolean();
        } else if (c.m.toggle == null) {
            c.m.enabled = !c.m.enabled;
        }
        c.enable.target = c.m.enabled ? 1f : 0f;
        if (c.m.enabled) {
            c.pulse = 1f;
        }

        if (popCard == c) {
            popRow = null;
            popCard = null;
        }
        if (listenCard == c) {
            listenCard = null;
        }
        layout(c);
        reflow();
    }

    private void toggleExpanded(Card c) {
        if (c == null || c.fullH <= COLLAPSED_H + 0.5f) {
            return;
        }
        c.expanded = !c.expanded;
        if (!c.expanded) {
            if (popCard == c) {
                discardPopup();
            }
            if (listenCard == c) {
                listenCard = null;
            }
            if (editRow != null) {
                for (RowState rs : c.rows) {
                    if (rs == editRow) {
                        editRow = null;
                        break;
                    }
                }
            }
            if (dragCard == c) {
                dragCard = null;
                dragRow = null;
            }
        }
    }

    private void selectCategory(int i) {
        if (i == cat && search.isEmpty()) {
            return;
        }
        if (modelDirty) {
            modelDirty = false;
            reloadModel();
        }
        cat = i;
        search = "";
        searchFocus = false;
        confirmDelete = -1;
        cancelCreate();
        headerAnim.set(0f);
        headerAnim.target = 1f;
        scroll = 0f;
        scrollTarget = 0f;
        discardPopup();
        if (isConfigsPage()) {
            refreshConfigs();
        }
        if (isCloudPage()) {
            CloudConfigs.refresh(false);
        }
        rebuild(true);
    }

    private void closePopup() {
        if (popRow != null) {
            popupClosing = true;
            popRow.open.target = 0f;
        }
    }

    private void discardPopup() {
        if (popRow != null) {
            popRow.open.set(0f);
        }
        popupClosing = false;
        popRow = null;
        popCard = null;
    }

    private void update(float dt) {
        if (CloudConfigs.takeGuiDirty()) {
            refreshConfigs();
        }
        String cloudMessage = CloudConfigs.takeMessage();
        if (cloudMessage != null) {
            notifyInfo(cloudMessage);
            refreshConfigs();
        }
        clock += dt;
        openAnim.update(dt);
        headerAnim.update(dt);
        searchF.target = searchFocus ? 1f : 0f;
        searchF.update(dt);
        for (int i = 0; i < navs.size(); i++) {
            Nav n = navs.get(i);
            n.hover.set(hType == H_NAV && hNav == i ? 1f : 0f);
            boolean selected = !n.isLabel() && n.cat == cat && search.trim().isEmpty();
            n.sel.target = selected ? 1f : 0f;
            n.sel.update(dt);
        }
        scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-dt * 14f));
        if (Math.abs(scrollTarget - scroll) < 0.01f) {
            scroll = scrollTarget;
        }
        scrollFade += ((Math.abs(scrollTarget - scroll) > 0.5f || dragRow != null ? 1f : 0f) - scrollFade)
                * (1f - (float) Math.exp(-dt * 5f));

        for (Card c : view) {
            c.open.target = c.expanded ? 1f : 0f;
            c.open.update(dt);
            c.h = COLLAPSED_H + (c.fullH - COLLAPSED_H) * Ease.clamp01(c.open.value);
            c.x.update(dt);
            c.y.update(dt);
            c.enable.update(dt);
            c.hover.target = hCard == c ? 1f : 0f;
            c.hover.update(dt);
            c.dim.target = (c.m.dim && !c.m.enabled && hCard != c) ? 1f : 0f;
            c.dim.update(dt);
            c.pulse = Math.max(0f, c.pulse - dt * 1.8f);
            for (RowState rs : c.rows) {
                rs.hover.target = hRow == rs ? 1f : 0f;
                rs.hover.update(dt);
                rs.on.update(dt);
                rs.fill.update(dt);
                rs.thumb.target = (hRow == rs || dragRow == rs) && "slider".equals(rs.s.kind) ? 1f : 0f;
                rs.thumb.update(dt);
                rs.open.target = popRow == rs && !popupClosing ? 1f : 0f;
                rs.open.update(dt);
            }
        }
        reflow();
        if (popRow != null && popRow.open.target < 0.5f && popRow.open.value < 0.01f) {
            popRow = null;
            popCard = null;
            popupClosing = false;
        }
        if (dragRow != null && dragCard != null) {
            applySlider(dragCard, dragRow);
        }
    }

    private float windowY() {
        return OY + (1f - Ease.clamp01(openAnim.value)) * 16f;
    }

    private float windowScale() {
        return zoom * (0.94f + 0.06f * openAnim.value);
    }

    private void setMouse(double mxPx, double myPx) {
        float dx = (float) ((mxPx - lastOffX) / lastScale);
        float dy = (float) ((myPx - lastOffY) / lastScale);
        float cx = W * 0.5f, cy = H * 0.5f;
        mx = cx + (dx - OX - cx) / windowScale();
        my = cy + (dy - windowY() - cy) / windowScale();
    }

    private float designX(double mxPx) {
        return (float) ((mxPx - lastOffX) / lastScale);
    }

    private float designY(double myPx) {
        return (float) ((myPx - lastOffY) / lastScale);
    }

    private void beginResize(double mxPx, double myPx) {
        resizing = true;
        resizeZoom0 = zoom;
        float dx = designX(mxPx) - (OX + W * 0.5f);
        float dy = designY(myPx) - (OY + H * 0.5f);
        resizeR0 = Math.max(12f, (float) Math.sqrt(dx * dx + dy * dy));
    }

    private void pick() {
        hType = H_NONE;
        hCard = null;
        hRow = null;
        hNav = -1;
        hConfig = -1;
        hCloud = -1;
        if (!open || openAnim.value < 0.8f) {
            return;
        }
        if (mx >= W - GRIP && mx <= W && my >= H - GRIP && my <= H) {
            hType = H_RESIZE;
            return;
        }
        if (popRow != null && popRow.open.target > 0.5f) {
            float[] rc = popupRect();
            if (mx >= rc[0] && mx <= rc[0] + rc[2] && my >= rc[1] && my <= rc[1] + rc[3]) {
                return;
            }
        }
        Nav nav = navAt(mx, my);
        if (nav != null) {
            hType = H_NAV;
            hNav = navs.indexOf(nav);
            return;
        }
        if (mx >= SEARCH_X && mx <= SEARCH_X + SEARCH_W && my >= SEARCH_Y && my <= SEARCH_Y + SEARCH_H) {
            hType = H_SEARCH;
            return;
        }
        if (mx < MAIN_X || mx > MAIN_X + MAIN_W || my < GRID_Y || my > GRID_Y + GRID_H) {
            return;
        }
        if (isCloudPage()) {
            if (my <= GRID_Y + COLLAPSED_H) {
                hType = mx >= MAIN_X + MAIN_W - ROW_PAD - 102f ? H_CLOUD_SITE : H_CLOUD_REFRESH;
                return;
            }
            for (int i = 0; i < CloudConfigs.items().size(); i++) {
                float cy = cloudY(i) - scroll;
                if (my >= cy && my <= cy + CLOUD_ROW_H) {
                    hCloud = i;
                    hType = H_CLOUD_INSTALL;
                    return;
                }
            }
            return;
        }
        if (isConfigsPage()) {
            if (my <= GRID_Y + COLLAPSED_H) {
                hType = H_CFG_NEW;
                return;
            }
            for (int i = 0; i < configs.size(); i++) {
                float cx = configX(i);
                float cy = configY(i) - scroll;
                if (mx < cx || mx > cx + COLW || my < cy || my > cy + COLLAPSED_H) {
                    continue;
                }
                hConfig = i;
                if (configs.get(i).equalsIgnoreCase(ConfigManager.RESET_CONFIG)) {
                    hType = H_CFG_LOAD;
                    return;
                }
                float lx = mx - cx;
                float delX = COLW - ROW_PAD - CFG_BTN;
                float saveX = delX - CFG_BTN_GAP - CFG_BTN;
                if (lx >= delX && lx <= delX + CFG_BTN && my >= cy + 8f && my <= cy + 34f) {
                    hType = H_CFG_DELETE;
                } else if (lx >= saveX && lx <= saveX + CFG_BTN && my >= cy + 8f && my <= cy + 34f) {
                    hType = H_CFG_SAVE;
                } else {
                    hType = H_CFG_LOAD;
                }
                return;
            }
            return;
        }
        for (int i = view.size() - 1; i >= 0; i--) {
            Card c = view.get(i);
            if (cardAppearance(c) <= 0.001f) {
                continue;
            }
            float cx = c.x.value;
            float cy = cardScreenY(c);
            if (mx < cx || mx > cx + COLW || my < cy || my > cy + c.h) {
                continue;
            }
            hCard = c;
            hType = H_CARD;
            float lx = mx - cx;
            float ly = my - cy;
            if (lx >= TOGGLE_X - 4f && lx <= TOGGLE_X + TOGGLE_W + 4f
                    && ly >= HEAD_CY - TOGGLE_H * 0.5f - 6f && ly <= HEAD_CY + TOGGLE_H * 0.5f + 6f) {
                hType = H_TOGGLE;
                return;
            }
            if (c.badgeW > 0f && lx >= TOGGLE_X - 12f - c.badgeW - 4f
                    && lx <= TOGGLE_X - 12f + 4f && ly >= HEAD_CY - 11f && ly <= HEAD_CY + 11f) {
                hType = H_MODBIND;
                return;
            }
            if (ly <= COLLAPSED_H) {
                hType = H_HEADER;
                return;
            }
            if (!c.expanded) {
                return;
            }
            for (RowState rs : c.rows) {
                boolean hit;
                switch (rs.s.kind) {
                    case "mode":
                    case "multi":
                        hit = lx >= COLW - ROW_PAD - FIELD_W - 4f && lx <= COLW - ROW_PAD + 4f
                                && ly >= rs.ctrl - 4f && ly <= rs.ctrl + FIELD_H + 4f;
                        break;
                    case "slider":
                        hit = lx >= SLIDER_X - 8f && lx <= SLIDER_X + SLIDER_W + 8f
                                && ly >= rs.labelCY - 10f && ly <= rs.labelCY + 10f;
                        break;
                    case "bind":
                        hit = lx >= COLW - ROW_PAD - BIND_W && lx <= COLW - ROW_PAD
                                && ly >= rs.labelCY - BIND_H * 0.5f - 2f && ly <= rs.labelCY + BIND_H * 0.5f + 2f;
                        break;
                    default:
                        hit = ly >= rs.top && ly <= rs.bottom;
                        break;
                }
                if (hit) {
                    hRow = rs;
                    hType = H_ROW;
                    return;
                }
            }
            return;
        }
    }

    public void onMouseButton(int button, int action, double mxPx, double myPx) {
        if (!open) {
            return;
        }
        setMouse(mxPx, myPx);
        if (listenRow != null || listenCard != null) {
            if (action == GLFW.GLFW_PRESS) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    clearCapture();
                } else {
                    capture(button);
                }
            }
            return;
        }
        if (action == GLFW.GLFW_PRESS && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            cancelCreate();
            pick();
            if (hType == H_RESIZE) {

                zoom = 1f;
                InterfaceScale.setGui(100);
                return;
            }
            if (hType == H_HEADER) {

                if (popRow != null) {
                    closePopup();
                }
                toggleExpanded(hCard);
            } else if (hType == H_MODBIND) {
                setModuleBind(hCard, -1);
            } else if (hType == H_ROW && "bind".equals(hRow.s.kind)) {
                setRowBind(hRow, -1);
            } else if (popRow != null) {
                closePopup();
            }
            return;
        }
        if (action == GLFW.GLFW_PRESS && button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {

            pick();
            if (hCard != null && hType != H_NONE) {
                if (popRow != null) {
                    closePopup();
                }
                listenCard = hCard;
            }
            return;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        if (action == GLFW.GLFW_RELEASE) {
            if (resizing) {
                InterfaceScale.setGui(Math.round(zoom * 100f));
                zoom = InterfaceScale.gui() / 100f;
            }
            dragRow = null;
            dragCard = null;
            resizing = false;
            return;
        }
        if (action != GLFW.GLFW_PRESS) {
            return;
        }
        if (handleProfileClick()) return;
        pick();
        if (hType == H_RESIZE) {
            beginResize(mxPx, myPx);
            return;
        }
        RowState closedRow = null;
        if (popRow != null && popRow.open.target > 0.5f) {
            float[] rc = popupRect();
            boolean inside = mx >= rc[0] && mx <= rc[0] + rc[2] && my >= rc[1] && my <= rc[1] + rc[3];
            if (inside) {
                int idx = (int) Math.floor((my - (rc[1] + 4f)) / POPUP_ROW);
                Model.Setting s = popRow.s;
                if (idx >= 0 && idx < s.options.length) {
                    if ("multi".equals(s.kind)) {
                        popRow.sel[idx] = !popRow.sel[idx];
                        syncMulti(s, popRow);
                        closePopup();
                    } else {
                        s.index = idx;
                        closePopup();
                        sync(s);
                        refreshLayout();
                    }
                }
                return;
            }
            closedRow = popRow;
            closePopup();
        }
        pick();
        if (hType != H_SEARCH) {
            searchFocus = false;
        }
        if (listenRow != null) {
            listenRow.listening = false;
            listenRow = null;
        }
        if (hType != H_ROW || hRow != editRow) {
            editRow = null;
        }
        int pendingDelete = confirmDelete;
        confirmDelete = -1;
        if (hType != H_CFG_NEW) {
            cancelCreate();
        }
        switch (hType) {
            case H_NAV: {
                Nav n = navs.get(hNav);
                if (!n.isLabel()) {
                    selectCategory(n.cat);
                }
                break;
            }
            case H_SEARCH:
                searchFocus = true;
                break;
            case H_TOGGLE:
            case H_HEADER:
                toggleModule(hCard);
                break;
            case H_ROW:
                if (hRow != closedRow) {
                    rowClick(hCard, hRow);
                }
                break;
            case H_MODBIND:
                listenCard = hCard;
                break;
            case H_CLOUD_REFRESH:
                CloudConfigs.refresh(true);
                break;
            case H_CLOUD_SITE:
                openCloudSite();
                break;
            case H_CLOUD_INSTALL: {
                List<CloudConfigs.Item> cloudItems = CloudConfigs.items();
                if (hCloud >= 0 && hCloud < cloudItems.size()) {
                    CloudConfigs.install(cloudItems.get(hCloud));
                }
                break;
            }
            case H_CFG_NEW:
                beginCreate();
                break;
            case H_CFG_LOAD:
                loadConfig(hConfig);
                break;
            case H_CFG_SAVE:
                saveConfig(hConfig);
                break;
            case H_CFG_DELETE:
                if (pendingDelete == hConfig) {
                    deleteConfig(hConfig);
                } else {
                    confirmDelete = hConfig;
                }
                break;
            default:
                break;
        }
    }

    private void rowClick(Card c, RowState rs) {
        Model.Setting s = rs.s;
        switch (s.kind) {
            case "slider":
                dragCard = c;
                dragRow = rs;
                applySlider(c, rs);
                break;
            case "color":
                dragCard = c;
                dragRow = rs;
                applyColor(c, rs);
                break;
            case "check":
            case "toggle":
                s.on = !s.on;
                rs.on.target = s.on ? 1f : 0f;
                sync(s);
                refreshLayout();
                break;
            case "bind":
                rs.listening = true;
                listenRow = rs;
                break;
            case "button":
                sync(s);
                refreshLayout();
                break;
            case "text":
                editRow = rs;
                searchFocus = false;
                listenRow = null;
                break;
            case "mode":
            case "multi":
                if (popRow == rs && rs.open.target > 0.5f) {
                    closePopup();
                    break;
                }
                popRow = rs;
                popCard = c;
                popupClosing = false;
                rs.open.target = 1f;
                break;
            default:
                break;
        }
    }

    private void capture(int code) {
        if (listenRow != null) {
            setRowBind(listenRow, code);
            listenRow.listening = false;
            listenRow = null;
        } else if (listenCard != null) {
            setModuleBind(listenCard, code);
            listenCard = null;
        }
    }

    private void clearCapture() {
        if (listenRow != null) {
            setRowBind(listenRow, -1);
            listenRow.listening = false;
            listenRow = null;
        } else if (listenCard != null) {
            setModuleBind(listenCard, -1);
            listenCard = null;
        }
    }

    private void cancelCapture() {
        if (listenRow != null) {
            listenRow.listening = false;
            listenRow = null;
        }
        listenCard = null;
    }

    private static void setRowBind(RowState rs, int code) {
        rs.s.keyCode = code;
        rs.s.key = Keys.name(code);
        sync(rs.s);
    }

    private static void setModuleBind(Card c, int code) {
        c.m.bind = Keys.name(code);
        if (c.m.bindSync != null) {
            c.m.bindSync.accept(code);
        }
    }

    private void applySlider(Card c, RowState rs) {
        Model.Setting s = rs.s;
        float frac = Ease.clamp01((mx - (c.x.value + SLIDER_X)) / SLIDER_W);
        float v = s.min + frac * (s.max - s.min);
        if (s.step > 0f) {
            v = s.min + Math.round((v - s.min) / s.step) * s.step;
        }
        v = Math.max(s.min, Math.min(s.max, v));
        s.value = v;
        rs.fill.target = (v - s.min) / Math.max(0.0001f, s.max - s.min);
        sync(s);
    }

    private void applyColor(Card c, RowState rs) {
        Model.Setting s = rs.s;
        float left = c.x.value + COLW - ROW_PAD - COLOR_W;
        float frac = Ease.clamp01((mx - left) / COLOR_W);
        int alpha = (s.color >>> 24) & 255;
        float[] hsb = java.awt.Color.RGBtoHSB((s.color >> 16) & 255, (s.color >> 8) & 255, s.color & 255, null);
        int rgb = java.awt.Color.HSBtoRGB(frac, Math.max(0.45f, hsb[1]), Math.max(0.65f, hsb[2])) & 0xFFFFFF;
        s.color = (alpha << 24) | rgb;
        sync(s);
    }

    private static void sync(Model.Setting s) {
        if (s != null && s.sync != null) {
            s.sync.accept(s);
        }
    }

    private static void syncMulti(Model.Setting s, RowState rs) {
        int count = 0;
        for (boolean selected : rs.sel) {
            if (selected) {
                count++;
            }
        }
        int[] selected = new int[count];
        int k = 0;
        for (int i = 0; i < rs.sel.length; i++) {
            if (rs.sel[i]) {
                selected[k++] = i;
            }
        }
        s.selected = selected;
        sync(s);
    }

    public void onScroll(double dy) {
        if (!open) {
            return;
        }
        if (listenRow != null || listenCard != null) {
            if (dy != 0) {
                capture(dy > 0 ? Keys.WHEEL_UP : Keys.WHEEL_DOWN);
            }
            return;
        }
        closePopup();
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget - (float) dy * 46f));
    }

    public boolean onKey(int key, int scancode, int action) {
        if (!open) {
            return false;
        }
        if (createMode) {
            if (action == GLFW.GLFW_PRESS || action == GLFW.GLFW_REPEAT) {
                if (key == GLFW.GLFW_KEY_BACKSPACE) {
                    if (!createText.isEmpty()) {
                        createText = createText.substring(0, createText.length() - 1);
                    }
                    return true;
                }
                if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                    commitCreate();
                    return true;
                }
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    cancelCreate();
                    return true;
                }
                return true;
            }
            return false;
        }
        if (action == GLFW.GLFW_PRESS && key == GLFW.GLFW_KEY_F9) {
            toggleTextMode = true;
            return true;
        }
        if ((listenRow != null || listenCard != null) && action == GLFW.GLFW_PRESS) {
            if (key == GLFW.GLFW_KEY_DELETE) {
                clearCapture();
            } else if (key != GLFW.GLFW_KEY_ESCAPE) {
                capture(key);
            } else {
                cancelCapture();
            }
            return true;
        }
        if (editRow != null && (action == GLFW.GLFW_PRESS || action == GLFW.GLFW_REPEAT)) {
            Model.Setting s = editRow.s;
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                String value = s.text == null ? "" : s.text;
                if (!value.isEmpty()) {
                    int end = value.offsetByCodePoints(value.length(), -1);
                    s.text = value.substring(0, end);
                    sync(s);
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
                editRow = null;
                return true;
            }
            return true;
        }
        if (searchFocus && (action == GLFW.GLFW_PRESS || action == GLFW.GLFW_REPEAT)) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!search.isEmpty()) {
                    search = search.substring(0, search.length() - 1);
                    discardPopup();
                    rebuild(false);
                    scrollTarget = 0f;
                    headerAnim.set(0.4f);
                    headerAnim.target = 1f;
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
                searchFocus = false;
                return true;
            }
        }
        return false;
    }

    public void onChar(int codepoint) {
        if (!open) {
            return;
        }
        if (createMode) {
            if (codepoint < 32 || codepoint == 127 || createText.length() >= 24) {
                return;
            }
            createText = createText + new String(Character.toChars(codepoint));
            return;
        }
        if (editRow != null) {
            if (codepoint < 32 || codepoint == 127) {
                return;
            }
            Model.Setting s = editRow.s;
            String value = s.text == null ? "" : s.text;
            if (value.length() >= 128) {
                return;
            }
            s.text = value + new String(Character.toChars(codepoint));
            sync(s);
            return;
        }
        if (!searchFocus || codepoint < 32 || codepoint == 127 || search.length() >= 24) {
            return;
        }
        search = search + new String(Character.toChars(codepoint));
        scrollTarget = 0f;
        headerAnim.set(0.4f);
        headerAnim.target = 1f;
        discardPopup();
        rebuild(false);
    }

    public boolean isSearchFocused() {
        return searchFocus;
    }

    public boolean isEditing() {
        return editRow != null;
    }

    public void render(Renderer2D r, float dt, float mxPx, float myPx) {
        lastScale = r.baseScale();
        lastOffX = r.baseOffX();
        lastOffY = r.baseOffY();
        if (toggleTextMode) {
            r.useMsdf = !r.useMsdf;
            toggleTextMode = false;
        }
        if (resizing) {
            float dx = designX(mxPx) - (OX + W * 0.5f);
            float dy = designY(myPx) - (OY + H * 0.5f);
            float radius = (float) Math.sqrt(dx * dx + dy * dy);
            if (resizeR0 > 2f) {
                float z = resizeZoom0 * radius / resizeR0;
                zoom = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, z));
            }
        }
        setMouse(mxPx, myPx);
        if (resizing) {
            hType = H_RESIZE;
            hCard = null;
            hRow = null;
            hNav = -1;
        } else {
            pick();
        }
        update(dt);

        float o = openAnim.value;
        pa = Ease.clamp01(o * 1.6f);
        if (pa <= 0.001f) {
            return;
        }

        r.push();
        r.translate(OX, windowY());
        r.scaleAbout(W * 0.5f, H * 0.5f, windowScale());

        r.alpha = pa;
        drawWindow(r);
        drawSidebar(r);
        drawTopBar(r);
        drawGrid(r);
        drawPopup(r);
        if (profileOpen) drawScaleMenu(r);

        r.alpha = 1f;
        r.pop();
    }

    private void drawWindow(Renderer2D r) {

        r.rect(-4000f, -4000f, 9000f, 9000f, 0f, 0x1C000000);
        r.glow(0f, 18f, W, H, RADIUS, 0x88000000, 56f);
        r.rect(0f, 0f, W, H, RADIUS, Theme.PANEL_BG);
        drawGrip(r);
    }

    private void drawGrip(Renderer2D r) {
        boolean hot = hType == H_RESIZE || resizing;
        int dot = hot ? 0x55FFFFFF : 0x24FFFFFF;
        float bx = W - 9f, by = H - 9f;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3 - i; j++) {
                r.circle(bx - i * 5f, by - j * 5f, 1.15f, dot);
            }
        }
    }

    private void drawSidebar(Renderer2D r) {
        r.alpha = pa;
        r.rect(SIDEBAR_W, 0f, 1f, H, 0f, Theme.DIVIDER);

        float cx = SIDEBAR_W * 0.5f;

        float cy = 32f + 23.5f;
        r.logo(cx - 32f, cy - 32f, 64f, 64f, 0xFFFFFFFF);

        for (int i = 0; i < navs.size(); i++) {
            Nav n = navs.get(i);
            if (n.isLabel()) {
                r.text(n.label, NAV_X, n.y + 20f, 12f, Theme.LABEL, 0.04f);
                continue;
            }
            float sel = Ease.clamp01(n.sel.value);
            float hov = n.hover.value;
            boolean selected = !n.isLabel() && n.cat == cat && search.trim().isEmpty();
            if (sel > 0.004f) {
                r.rect(NAV_X, n.y, NAV_W, NAV_H, 8f, Theme.alpha(0xFFFFFFFF, 0.04f * sel));
            }
            if (hov > 0.5f && !selected) {
                r.rect(NAV_X, n.y, NAV_W, NAV_H, 8f, Theme.alpha(0xFFFFFFFF, 0.025f));
            }
            int iconColor = Theme.mix(Theme.mix(Theme.LABEL, Theme.MUTED, hov), Theme.ACCENT, sel);
            int textColor = Theme.mix(Theme.mix(Theme.MUTED, Theme.DIM_TEXT, hov), Theme.TEXT, sel);
            if (data != null && "CLOUD".equals(data.categories[n.cat].id)) {
                drawCloudGlyph(r, NAV_X + 22f, n.y + NAV_H * 0.5f, 16f, iconColor);
            } else {
                r.icon(categoryIcon(n.cat), NAV_X + 22f, n.y + NAV_H * 0.5f, 12f, iconColor, 0f);
            }
            r.text(n.label, NAV_X + 40f, n.y + NAV_H * 0.5f, 12f, textColor, selected ? 0.08f : 0.02f);
        }
        drawProfile(r);
    }

    private void drawProfile(Renderer2D r) {
        boolean linked = AccountLink.isLinked();
        String name = linked && !AccountLink.username.isBlank() ? AccountLink.username : "Apple ID";
        long expires = linked ? AccountLink.subUntil : 0;
        String subscription = !linked ? "\u0412\u043e\u0439\u0434\u0438 \u0432 Apple ID"
                : expires <= 0 ? "\u0411\u0435\u0437 \u043f\u043e\u0434\u043f\u0438\u0441\u043a\u0438"
                : (expires > System.currentTimeMillis() ? "\u0414\u043e " : "\u0418\u0441\u0442\u0435\u043a\u043b\u0430 ")
                        + SUBSCRIPTION_DATE.format(Instant.ofEpochMilli(expires));

        byte[] avatar = AccountLink.avatarBytes();
        if (avatar != profileAvatar) {
            r.releaseImage(profileTexture);
            profileTexture = r.uploadImage(avatar);
            profileAvatar = avatar;
        }

        float y = PROFILE_Y;
        r.rect(NAV_X, y, NAV_W, 48f, 10f, Theme.alpha(Theme.TEXT, 0.045f));
        float avatarX = NAV_X + 9f;
        if (profileTexture != 0) {
            r.roundImage(profileTexture, avatarX, y + 8f, 32f);
        } else {
            r.rect(avatarX, y + 8f, 32f, 32f, 16f, Theme.alpha(Theme.ACCENT, 0.14f));
            r.icon("user", avatarX + 16f, y + 24f, 13f, Theme.ACCENT, 0f);
        }
        float textX = avatarX + 42f;
        r.text(profileOpen ? "<" : ">", NAV_X + NAV_W - 16f, y + 24f, 10f, Theme.MUTED, 0f);
        float textWidth = NAV_X + NAV_W - textX - 25f;
        drawFit(r, name, textX, y + 17f, 12f, 9f, textWidth, Theme.TEXT, 0.07f);
        drawFit(r, subscription, textX, y + 33f, 10f, 8f, textWidth, Theme.MUTED, 0f);
    }

    private boolean handleProfileClick() {
        if (openAnim.value < 0.8f) return false;
        if (mx >= NAV_X && mx <= NAV_X + NAV_W && my >= PROFILE_Y && my <= PROFILE_Y + 48f) {
            discardPopup();
            profileOpen = !profileOpen;
            return true;
        }
        if (!profileOpen) return false;
        if (mx >= SCALE_X && mx <= SCALE_X + SCALE_W && my >= SCALE_Y && my <= SCALE_Y + SCALE_H) {
            float fraction = Ease.clamp01((mx - SCALE_X - 12f) / (SCALE_W - 24f));
            int percent = 100 + Math.round(fraction * 10f) * 5;
            float rowY = my - SCALE_Y;
            if (rowY >= 25f && rowY <= 45f) {
                InterfaceScale.setGui(percent);
                zoom = InterfaceScale.gui() / 100f;
            } else if (rowY >= 74f && rowY <= 94f) {
                InterfaceScale.setHud(percent);
            }
            return true;
        }
        profileOpen = false;
        return false;
    }

    private void drawScaleMenu(Renderer2D r) {
        r.alpha = pa;
        r.rect(SCALE_X, SCALE_Y, SCALE_W, SCALE_H, 10f, Theme.CARD_BG, 1f, Theme.CARD_BORDER);
        drawScaleRow(r, "GUI", SCALE_Y, InterfaceScale.gui());
        drawScaleRow(r, "HUD", SCALE_Y + 49f, InterfaceScale.hud());
    }

    private void drawScaleRow(Renderer2D r, String label, float y, int percent) {
        float x = SCALE_X + 12f;
        float width = SCALE_W - 24f;
        r.text(label, x, y + 17f, 11f, Theme.TEXT, 0f);
        String value = percent + "%";
        r.text(value, x + width - r.textWidth(value, 11f), y + 17f, 11f, Theme.ACCENT, 0f);
        float filled = width * (percent - 100) / 50f;
        r.rect(x, y + 33f, width, 4f, 2f, Theme.DIVIDER);
        if (filled > 0f) r.rect(x, y + 33f, filled, 4f, 2f, Theme.ACCENT);
        r.rect(x + filled - 4f, y + 31f, 8f, 8f, 4f, Theme.ACCENT);
    }

    private String categoryIcon(int category) {
        if (data == null || category < 0 || category >= data.categories.length) {
            return "bot";
        }
        String icon = data.categories[category].icon;
        return icon == null || icon.isEmpty() ? "bot" : icon;
    }

    private void drawTopBar(Renderer2D r) {
        float h = Ease.clamp01(headerAnim.value);
        float slide = (1f - h) * 8f;
        boolean searching = !search.trim().isEmpty();
        r.alpha = pa * h;

        String title;
        String subtitle;
        String icon;
        if (searching) {
            int n = view.size();
            title = "Search";
            subtitle = n + (n == 1 ? " result for \"" : " results for \"") + search.trim() + "\"";
            icon = "search";
        } else {
            title = data.categories[cat].name;
            subtitle = data.categories[cat].subtitle;
            icon = categoryIcon(cat);
        }

        if (!searching && isCloudPage()) {
            drawCloudGlyph(r, MAIN_X + 10f, 36f + slide, 19f, Theme.ACCENT);
        } else {
            r.icon(icon, MAIN_X + 8f, 36f + slide, 16f, Theme.ACCENT, 0f);
        }
        drawFit(r, title, MAIN_X + 28f, 28f + slide, 12f, 9f, 300f, Theme.TEXT, 0.07f);
        drawFit(r, subtitle, MAIN_X + 28f, 44f + slide, 12f, 8.5f, 420f, Theme.MUTED, -0.01f);

        drawSearch(r);
        r.alpha = pa;
    }

    private void drawSearch(Renderer2D r) {
        float f = searchF.value;
        boolean hot = hType == H_SEARCH;
        int border = Theme.mix(Theme.SEARCH_BORDER, Theme.CTRL_BORDER_HOT, Math.max(f * 0.8f, hot ? 0.6f : 0f));
        r.rect(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 12f, Theme.SEARCH_BG, 1f, border);

        float tx = SEARCH_X + 16f;
        float cy = SEARCH_Y + SEARCH_H * 0.5f;
        float maxW = SEARCH_W - 32f - 12f - 8f;
        if (search.isEmpty()) {
            r.text(data.search, tx, cy, 12f, Theme.LABEL, 0f);
        } else {
            r.text(fitTail(r, search, 12f, maxW), tx, cy, 12f, Theme.TEXT, 0.02f);
        }
        if (searchFocus && ((int) (clock * 2f) % 2 == 0)) {
            float caretX = tx + (search.isEmpty() ? 0f : Math.min(maxW, r.textWidth(fitTail(r, search, 12f, maxW), 12f)));
            r.rect(caretX + 1f, cy - 7f, 1f, 14f, 0f, Theme.ACCENT);
        }
        r.icon("search", SEARCH_X + SEARCH_W - 22f, cy, 12f, Theme.mix(Theme.LABEL, Theme.DIM_TEXT, f), 0f);
    }

    private void drawGrid(Renderer2D r) {
        if (isCloudPage()) {
            drawClouds(r);
            return;
        }
        if (isConfigsPage()) {
            drawConfigs(r);
            return;
        }
        r.pushClip(MAIN_X, GRID_Y, MAIN_W + 2f, GRID_H);
        for (Card c : view) {
            drawCard(r, c);
        }
        r.popClip();
        r.alpha = pa;

        float max = maxScroll();
        if (max > 1f) {
            float track = GRID_H - 12f;
            float thumbH = Math.max(28f, Math.min(track, track * GRID_H / (contentH + 14f)));
            float thumbY = GRID_Y + 6f + (track - thumbH) * (scroll / max);
            float a = 0.10f + 0.12f * scrollFade;
            r.rect(MAIN_X + MAIN_W - 4f, thumbY, 4f, thumbH, 2f, Theme.alpha(0xFFFFFFFF, a));
        }
    }

    private void drawClouds(Renderer2D r) {
        r.alpha = pa;
        CloudConfigs.refresh(false);
        boolean hot = hType == H_CLOUD_REFRESH;
        boolean siteHot = hType == H_CLOUD_SITE;
        r.rect(MAIN_X, GRID_Y, MAIN_W, COLLAPSED_H, 12f, Theme.CARD_BG, 1f,
                Theme.mix(Theme.CARD_BORDER, Theme.CARD_BORDER_HOT, (hot || siteHot) ? 1f : 0f));

        r.icon("earth-americas", MAIN_X + 21f, GRID_Y + 16f, 14f, Theme.ACCENT, 0f);
        r.text("Cloud", MAIN_X + 38f, GRID_Y + 15f, 12.5f, Theme.TEXT, 0.06f);

        String status;
        if (CloudConfigs.loading()) {
            status = "Обновляем облако…";
        } else if (!CloudConfigs.error().isEmpty()) {
            status = CloudConfigs.error();
        } else {
            int n = CloudConfigs.items().size();
            status = n + (n == 1 ? " конфиг в облаке" : " конфигов в облаке");
            if (dev.wtfpolar.cloud.CloudBridge.running()) {
                status += "  ·  установка в один клик";
            }
        }
        drawFit(r, status, MAIN_X + 38f, GRID_Y + 30f, 10.5f, 6f, MAIN_W - 38f - 220f, Theme.MUTED, 0.01f);

        float bh = 24f;
        float by = GRID_Y + (COLLAPSED_H - bh) * 0.5f;
        float siteW = 102f;
        float refW = 92f;
        float siteX = MAIN_X + MAIN_W - ROW_PAD - siteW;
        float refX = siteX - 6f - refW;
        if (siteHot) {
            r.rect(siteX, by, siteW, bh, 8f, Theme.FIELD_HOT);
        }
        int siteFg = siteHot ? Theme.TEXT : Theme.LABEL;
        r.icon("earth-americas", siteX + 14f, by + bh * 0.5f, 11f, siteFg, 0f);
        r.text("Открыть сайт", siteX + 26f, by + bh * 0.5f, 10.5f, siteFg, 0f);
        if (hot) {
            r.rect(refX, by, refW, bh, 8f, Theme.FIELD_HOT);
        }
        int refFg = hot ? Theme.TEXT : Theme.LABEL;
        r.icon("reset", refX + 14f, by + bh * 0.5f, 11f, refFg, 0f);
        r.text("Обновить", refX + 26f, by + bh * 0.5f, 10.5f, refFg, 0f);

        r.pushClip(MAIN_X, cloudTop() - 2f, MAIN_W + 2f, GRID_Y + GRID_H - cloudTop() + 2f);
        if (CloudConfigs.items().isEmpty()) {
            r.icon("earth-americas", MAIN_X + MAIN_W * 0.5f, cloudTop() + 44f, 32f, Theme.alpha(0xFFFFFFFF, 0.14f), 0f);
            r.textCenter(CloudConfigs.loading() ? "Тянем конфиги из облака…" : "В облаке пока пусто",
                    MAIN_X + MAIN_W * 0.5f, cloudTop() + 82f, 12f, Theme.LABEL, 0f);
            r.textCenter("скачай или загрузи свой на сайте", MAIN_X + MAIN_W * 0.5f,
                    cloudTop() + 100f, 11f, Theme.alpha(0xFFFFFFFF, 0.18f), 0f);
        }
        for (int i = 0; i < CloudConfigs.items().size(); i++) {
            float cy = cloudY(i) - scroll;
            if (cy + CLOUD_ROW_H < cloudTop() - 4f || cy > GRID_Y + GRID_H) {
                continue;
            }
            drawCloudRow(r, i, cy);
        }
        r.popClip();

        float max = maxScroll();
        if (max > 1f) {
            float visible = GRID_H - COLLAPSED_H - GAP;
            float track = visible - 12f;
            float thumbH = Math.max(28f, Math.min(track, track * visible / (cloudContentH() + 14f)));
            float thumbY = cloudTop() + 6f + (track - thumbH) * (scroll / max);
            float a = 0.10f + 0.12f * scrollFade;
            r.rect(MAIN_X + MAIN_W - 4f, thumbY, 4f, thumbH, 2f, Theme.alpha(0xFFFFFFFF, a));
        }
        r.alpha = pa;
    }

    private void drawCloudRow(Renderer2D r, int index, float y) {
        CloudConfigs.Item item = CloudConfigs.items().get(index);
        boolean hover = hCloud == index && hType == H_CLOUD_INSTALL;
        boolean installing = CloudConfigs.isInstalling(item);
        r.push();
        r.translate(MAIN_X, y);
        r.alpha = pa;
        r.rect(0f, 0f, MAIN_W, CLOUD_ROW_H, 12f, Theme.CARD_BG, 1f,
                Theme.mix(Theme.CARD_BORDER, Theme.CARD_BORDER_HOT, hover ? 1f : 0f));

        float img = 56f;
        float ix = 14f;
        float iy = (CLOUD_ROW_H - img) * 0.5f;
        if (item.imageBytes != null && item.texture == 0) {
            item.texture = r.uploadImage(item.imageBytes);
        }
        r.rect(ix, iy, img, img, 12f, Theme.alpha(0xFFFFFFFF, item.texture != 0 ? 0.04f : 0.055f));
        if (item.texture != 0) {
            r.image(item.texture, ix, iy, img, img);
        } else {
            CloudConfigs.loadThumb(item);
            r.icon("cube", ix + img * 0.5f, iy + img * 0.5f, 21f, Theme.alpha(0xFFFFFFFF, 0.26f), 0f);
        }

        float tx = ix + img + 14f;
        float btW = 106f;
        float titleW = MAIN_W - tx - ROW_PAD - btW - 10f;
        boolean untitled = item.title == null || item.title.isBlank();
        drawFit(r, untitled ? "Без названия" : item.title, tx, 26f, 13f, 9f, titleW, Theme.TEXT, 0.06f);

        String author = "от " + (item.author == null || item.author.isBlank() ? "user" : item.author);
        float ax = tx + r.text(author, tx, 46f, 10.5f, Theme.MUTED, 0f);
        r.circle(ax + 7f, 46f, 1.3f, Theme.alpha(0xFFFFFFFF, 0.22f));
        float mx2 = ax + 14f;
        r.icon("cube", mx2 + 5f, 45.5f, 10f, Theme.alpha(0xFFFFFFFF, 0.30f), 0f);
        float mw = r.text(item.modules + " модулей", mx2 + 13f, 46f, 10.5f, Theme.MUTED, 0f);
        float dx = mx2 + 13f + mw;
        r.circle(dx + 7f, 46f, 1.3f, Theme.alpha(0xFFFFFFFF, 0.22f));
        r.icon("disk", dx + 19f, 45.5f, 10f, Theme.alpha(0xFFFFFFFF, 0.30f), 0f);
        r.text(String.valueOf(item.downloads), dx + 27f, 46f, 10.5f, Theme.MUTED, 0f);

        if (item.tag != null && !item.tag.isBlank()) {
            float tw = r.textWidth(item.tag, 9.5f) + 16f;
            r.rect(tx, 63f, tw, 16f, 8f, Theme.alpha(Theme.ACCENT, 0.14f));
            r.text(item.tag, tx + 8f, 71f, 9.5f, Theme.ACCENT, 0f);
            drawFit(r, item.description == null ? "" : item.description.replace('\n', ' '),
                    tx + tw + 8f, 71f, 10f, 7f, titleW - tw - 8f, Theme.alpha(0xFFFFFFFF, 0.30f), 0f);
        } else {
            drawFit(r, item.description == null || item.description.isBlank() ? "Без описания"
                    : item.description.replace('\n', ' '), tx, 71f, 10.5f, 7.5f, titleW, Theme.alpha(0xFFFFFFFF, 0.34f), 0f);
        }

        float bw = btW;
        float bh = 30f;
        float bx = MAIN_W - ROW_PAD - bw;
        float by = (CLOUD_ROW_H - bh) * 0.5f;
        int fill = installing ? Theme.alpha(0xFFFFFFFF, 0.05f)
                : (hover ? Theme.ACCENT : Theme.alpha(Theme.ACCENT, 0.14f));
        r.rect(bx, by, bw, bh, 9f, fill);
        int fg = installing ? Theme.MUTED : (hover ? 0xFFFFFFFF : Theme.ACCENT);
        r.icon(installing ? "hourglass-half" : "save", bx + 19f, by + bh * 0.5f, 11f, fg, 0f);
        r.text(installing ? "Качаем…" : "Установить", bx + 30f, by + bh * 0.5f, 11f, fg, 0.03f);
        r.pop();
    }

    private void drawCloudGlyph(Renderer2D r, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float baseY = cy + s * 0.26f;
        r.rect(cx - s * 0.96f, baseY - s * 0.30f, s * 1.92f, s * 0.60f, s * 0.30f, color);
        r.circle(cx - s * 0.44f, baseY - s * 0.44f, s * 0.40f, color);
        r.circle(cx + s * 0.10f, baseY - s * 0.62f, s * 0.50f, color);
        r.circle(cx + s * 0.60f, baseY - s * 0.40f, s * 0.36f, color);
    }

    private void drawConfigs(Renderer2D r) {
        r.alpha = pa;
        boolean newHot = hType == H_CFG_NEW || createMode;
        r.rect(MAIN_X, GRID_Y, MAIN_W, COLLAPSED_H, 12f,
                createMode ? Theme.FIELD_HOT : Theme.CARD_BG, 1f,
                createMode ? Theme.alpha(Theme.ACCENT, 0.55f)
                        : Theme.mix(Theme.CARD_BORDER, Theme.CARD_BORDER_HOT, newHot ? 1f : 0f));

        if (createMode) {
            String text = createText.isEmpty() ? "Config name\u2026" : createText;
            int color = createText.isEmpty() ? Theme.LABEL : Theme.TEXT;
            float w = r.text(text, MAIN_X + ROW_PAD, GRID_Y + HEAD_CY, 12f, color, 0.02f);
            if (((int) (clock * 2f) % 2) == 0) {
                r.rect(MAIN_X + ROW_PAD + w + 1f, GRID_Y + HEAD_CY - 7f, 1f, 14f, 0f, Theme.ACCENT);
            }
            r.textRight("Enter \u2014 create \u00b7 Esc \u2014 cancel", MAIN_X + MAIN_W - ROW_PAD,
                    GRID_Y + HEAD_CY, 11.5f, Theme.LABEL, 0f);
        } else {
            r.text("New config", MAIN_X + ROW_PAD, GRID_Y + HEAD_CY, 12f,
                    Theme.mix(Theme.MUTED, Theme.TEXT, newHot ? 1f : 0f), 0.02f);
            r.textRight("saves current settings", MAIN_X + MAIN_W - ROW_PAD,
                    GRID_Y + HEAD_CY, 11.5f, Theme.LABEL, 0f);
        }

        r.pushClip(MAIN_X, configTop() - 2f, MAIN_W + 2f, GRID_Y + GRID_H - configTop() + 2f);
        if (configs.isEmpty()) {
            r.textCenter("No configs yet \u2014 press New config", MAIN_X + MAIN_W * 0.5f,
                    configTop() + 34f, 12f, Theme.LABEL, 0f);
        }
        for (int i = 0; i < configs.size(); i++) {
            float cy = configY(i) - scroll;
            if (cy + COLLAPSED_H < configTop() - 4f || cy > GRID_Y + GRID_H) {
                continue;
            }
            drawConfigCard(r, i, configX(i), cy);
        }
        r.popClip();

        float max = maxScroll();
        if (max > 1f) {
            float visible = GRID_H - COLLAPSED_H - GAP;
            float track = visible - 12f;
            float thumbH = Math.max(28f, Math.min(track, track * visible / (configContentH() + 14f)));
            float thumbY = configTop() + 6f + (track - thumbH) * (scroll / max);
            float a = 0.10f + 0.12f * scrollFade;
            r.rect(MAIN_X + MAIN_W - 4f, thumbY, 4f, thumbH, 2f, Theme.alpha(0xFFFFFFFF, a));
        }
        r.alpha = pa;
    }

    private void drawConfigCard(Renderer2D r, int index, float x, float y) {
        String name = configs.get(index);
        boolean active = name.equals(activeConfig);
        boolean hover = hConfig == index;
        boolean reset = name.equalsIgnoreCase(ConfigManager.RESET_CONFIG);
        r.push();
        r.translate(x, y);
        r.alpha = pa;
        int border = active
                ? Theme.alpha(Theme.ACCENT, 0.55f)
                : Theme.mix(Theme.CARD_BORDER, Theme.CARD_BORDER_HOT,
                hover && hType == H_CFG_LOAD ? 1f : 0f);
        r.rect(0f, 0f, COLW, COLLAPSED_H, 12f, Theme.CARD_BG, 1f, border);
        r.icon(reset ? "reset" : "folder", 23f, HEAD_CY, reset ? 15f : 14f,
                active ? Theme.ACCENT : (reset ? Theme.MUTED : Theme.LABEL), 0f);
        float delX = COLW - ROW_PAD - CFG_BTN;
        float saveX = delX - CFG_BTN_GAP - CFG_BTN;
        if (reset) {
            drawFit(r, name, NAME_X, HEAD_CY, 12f, 8.5f, COLW - NAME_X - ROW_PAD,
                    active ? Theme.TEXT : Theme.MUTED, active ? 0.06f : 0.02f);
            r.textRight("resets all settings", COLW - ROW_PAD, HEAD_CY, 11.5f, Theme.LABEL, 0f);
        } else {
            drawFit(r, name, NAME_X, HEAD_CY, 12f, 8.5f, saveX - NAME_X - 12f,
                    active ? Theme.TEXT : Theme.MUTED, active ? 0.06f : 0.02f);
            drawCfgButton(r, "save", saveX, hType == H_CFG_SAVE && hConfig == index, false);
            drawCfgButton(r, "trash", delX, hType == H_CFG_DELETE && hConfig == index, confirmDelete == index);
        }
        r.pop();
    }

    private void drawCfgButton(Renderer2D r, String icon, float x, boolean hot, boolean danger) {
        if (hot) {
            r.rect(x, HEAD_CY - CFG_BTN * 0.5f, CFG_BTN, CFG_BTN, 8f, Theme.FIELD_HOT);
        }
        int color = danger ? 0xFFFF6B6B : (hot ? Theme.TEXT : Theme.MUTED);
        r.icon(icon, x + CFG_BTN * 0.5f, HEAD_CY, 16f, color, 0f);
    }

    private float cardAppearance(Card c) {
        return Ease.outExpo(Ease.clamp01((clock - c.bornAt) / 0.6f));
    }

    private float cardScreenY(Card c) {
        return c.y.value - scroll + (1f - cardAppearance(c)) * 20f;
    }

    private void drawCard(Renderer2D r, Card c) {
        float appear = cardAppearance(c);
        if (appear <= 0.001f) {
            return;
        }
        float cx = c.x.value;
        float cy = cardScreenY(c);
        if (cy > GRID_Y + GRID_H + 4f || cy + c.h < GRID_Y - 4f) {
            return;
        }
        Model.Module m = c.m;
        float base = pa * appear;

        r.push();
        r.translate(cx, cy);
        r.alpha = base;

        boolean listening = listenCard == c;
        int border = listening ? 0xFFB9B9BE
                : Theme.mix(Theme.CARD_BORDER, Theme.CARD_BORDER_HOT, Math.max(c.hover.value * 0.8f, c.pulse));
        r.rect(0f, 0f, COLW, c.h, 12f, Theme.CARD_BG, 1f, border);

        float content = Ease.lerp(1f, 0.45f, Ease.clamp01(c.dim.value));
        r.alpha = base * content;

        boolean on = m.enabled;
        int titleColor = Theme.mix(Theme.MUTED, Theme.TEXT, Ease.clamp01(c.enable.value));
        int iconColor = Theme.mix(Theme.LABEL, Theme.ACCENT, Ease.clamp01(c.enable.value));

        boolean bound = m.bind != null && !m.bind.isEmpty();
        boolean bindHover = hCard == c && hType == H_MODBIND;
        boolean showBind = bound || listening;
        String label = listening ? "..." : (bound ? m.bind : "");
        float chipRight = TOGGLE_X - 12f;
        float bw = showBind ? Math.min(60f, Math.max(18f, r.textWidth(label, 9f) + 12f)) : 30f;
        c.badgeW = bw;
        if (showBind) {
            r.alpha = base * content;
            r.rect(chipRight - bw, HEAD_CY - 7.5f, bw, 15f, 5f, Theme.BIND_BG, 1f,
                    listening ? 0xFFB9B9BE : Theme.mix(Theme.BIND_BORDER, Theme.CTRL_BORDER_HOT, bindHover ? 1f : 0f));
            drawFitCenter(r, label, chipRight - bw * 0.5f, HEAD_CY, 9f, 7f, bw - 6f,
                    listening ? Theme.TEXT : Theme.BADGE_TEXT, 0.04f);
            r.alpha = base * content;
        }

        r.icon(moduleIcon(m), 22f, HEAD_CY, 12f, iconColor, 0f);
        float nameMax = chipRight - bw - 10f - NAME_X;
        drawFit(r, m.name, NAME_X, HEAD_CY, 12f, 8.5f, Math.max(40f, nameMax), titleColor,
                0.02f + 0.05f * Ease.clamp01(c.enable.value));
        drawSwitch(r, TOGGLE_X, HEAD_CY - TOGGLE_H * 0.5f, TOGGLE_W, TOGGLE_H, c.enable.value, c.pulse);

        float k = Ease.clamp01(c.open.value);
        if (k > 0.003f && c.h > COLLAPSED_H + 0.5f) {
            r.pushClip(0f, COLLAPSED_H, COLW, c.h - COLLAPSED_H);
            r.alpha = base * content * k;
            for (RowState rs : c.rows) {
                r.rect(1f, rs.dividerY, COLW - 2f, 1f, 0f, Theme.DIVIDER);
                drawRow(r, rs, on);
            }
            r.popClip();
            r.alpha = base * content;
        }
        r.pop();
    }

    private static String moduleIcon(Model.Module m) {
        return m.icon == null || m.icon.isEmpty() ? "bot" : m.icon;
    }

    private void drawSwitch(Renderer2D r, float x, float y, float w, float h, float e, float pulse) {
        float ec = Ease.clamp01(e);
        if (pulse > 0.01f) {
            r.glow(x - 2f, y - 2f, w + 4f, h + 4f, h * 0.5f + 2f,
                    Theme.alpha(Theme.ACCENT, 0.28f * pulse), 4f + 12f * (1f - pulse));
        }
        r.rect(x, y, w, h, h * 0.5f, Theme.mix(Theme.TOGGLE_OFF_TRACK, Theme.TOGGLE_ON_TRACK, ec));
        float kd = h - 4f;
        float kx = x + 2f + (w - 4f - kd) * e;
        r.circle(kx + kd * 0.5f, y + h * 0.5f, kd * 0.5f,
                Theme.mix(Theme.TOGGLE_OFF_KNOB, Theme.TOGGLE_ON_KNOB, ec));
    }

    private void drawRow(Renderer2D r, RowState rs, boolean moduleOn) {
        Model.Setting s = rs.s;
        float right = COLW - ROW_PAD;
        float hv = Ease.clamp01(rs.hover.value);
        int labelColor = Theme.mix(Theme.DIM_TEXT, Theme.TEXT, hv);
        int descColor = Theme.mix(Theme.LABEL, Theme.MUTED, hv);

        switch (s.kind) {
            case "slider": {
                drawFit(r, s.name, ROW_PAD, rs.labelCY, 12f, 8f, SLIDER_LABEL_W, labelColor, 0.02f);
                float barY = rs.labelCY;
                r.rect(SLIDER_X, barY - 1f, SLIDER_W, 2f, 1f, Theme.TRACK);
                float fw = Math.max(0f, Math.min(1f, rs.fill.value)) * SLIDER_W;
                if (fw > 0.5f) {
                    r.rect(SLIDER_X, barY - 1f, fw, 2f, 1f, Theme.FILL);
                }
                float kx = SLIDER_X + fw;
                float th = Math.max(0.35f, Math.min(1.15f, rs.thumb.value + 0.35f));
                if (rs.thumb.value > 0.02f) {
                    r.glow(kx - 7f, barY - 7f, 14f, 14f, 7f, Theme.alpha(Theme.ACCENT, 0.22f * rs.thumb.value), 7f);
                }
                r.circle(kx, barY, 4f * th, 0xFFFFFFFF);
                r.textRight(sliderText(s), right, rs.labelCY, 12f, Theme.TEXT, 0.06f);
                break;
            }
            case "mode":
            case "multi": {
                float fx = right - FIELD_W;
                drawFit(r, s.name, ROW_PAD, rs.labelCY, 12f, 8f, fx - ROW_PAD - 12f, labelColor, 0.02f);
                int bc = Theme.mix(Theme.CTRL_BORDER, Theme.CTRL_BORDER_HOT, Math.max(hv, rs.open.value));
                r.rect(fx, rs.ctrl, FIELD_W, FIELD_H, 8f, Theme.FIELD_BG, 1f, bc);
                drawFit(r, controlText(rs), fx + 12f, rs.ctrl + FIELD_H * 0.5f, 12f, 8f,
                        FIELD_W - 40f, Theme.CTRL_TEXT, 0f);
                r.icon("chevron", fx + FIELD_W - 14f, rs.ctrl + FIELD_H * 0.5f, 8f,
                        Theme.LABEL, rs.open.value * (float) Math.PI);
                break;
            }
            case "toggle":
            case "check": {
                boolean desc = s.desc != null && s.desc.length > 0;
                float nameCY = desc ? rs.labelCY : rs.labelCY;
                float toggleCY = desc ? rs.labelCY + 8f : rs.labelCY;
                drawFit(r, s.name, ROW_PAD, nameCY, 12f, 8f, right - ROW_PAD - TOGGLE_W - 16f,
                        labelColor, 0.02f);
                if (desc) {
                    drawFit(r, s.desc[0], ROW_PAD, rs.descCY, 12f, 8f,
                            right - ROW_PAD - TOGGLE_W - 16f, descColor, -0.02f);
                }
                drawSwitch(r, TOGGLE_X, toggleCY - TOGGLE_H * 0.5f, TOGGLE_W, TOGGLE_H, rs.on.value, 0f);
                break;
            }
            case "bind": {
                float bx = right - BIND_W;
                boolean showBind = rs.listening || (s.key != null && !s.key.isEmpty());
                drawFit(r, s.name, ROW_PAD, rs.labelCY, 12f, 8f, bx - ROW_PAD - 12f, labelColor, 0.02f);
                if (showBind) {
                    int bc = rs.listening ? 0xFFB9B9BE : Theme.mix(Theme.BIND_BORDER, Theme.CTRL_BORDER_HOT, hv);
                    r.rect(bx, rs.labelCY - BIND_H * 0.5f, BIND_W, BIND_H, 6f, Theme.BIND_BG, 1f, bc);
                    String text = rs.listening ? "..." : (s.key == null ? "" : s.key);
                    if (!text.isEmpty()) {
                        drawFitCenter(r, text, bx + BIND_W * 0.5f, rs.labelCY, 10.5f, 7f, BIND_W - 8f,
                                rs.listening ? Theme.TEXT : Theme.CTRL_TEXT, 0f);
                    }
                }
                break;
            }
            case "button": {
                float bx = right - BIND_W;
                int bc = Theme.mix(Theme.CTRL_BORDER, Theme.CTRL_BORDER_HOT, hv);
                drawFit(r, s.name, ROW_PAD, rs.labelCY, 12f, 8f, bx - ROW_PAD - 12f, labelColor, 0.02f);
                r.rect(bx, rs.labelCY - BIND_H * 0.5f, BIND_W, BIND_H, 6f, Theme.FIELD_BG, 1f, bc);
                r.textCenter("RUN", bx + BIND_W * 0.5f, rs.labelCY, 10f, Theme.CTRL_TEXT, 0.05f);
                break;
            }
            case "color": {
                float bx = right - COLOR_W;
                int bc = Theme.mix(Theme.CTRL_BORDER, Theme.CTRL_BORDER_HOT, hv);
                drawFit(r, s.name, ROW_PAD, rs.labelCY, 12f, 8f, bx - ROW_PAD - 12f, labelColor, 0.02f);
                r.rect(bx, rs.labelCY - COLOR_H * 0.5f, COLOR_W, COLOR_H, 4f, s.color, 1f, bc);
                break;
            }
            case "text": {
                float bx = right - TEXT_W;
                boolean editing = editRow == rs;
                int bc = editing ? 0xFFB9B9BE : Theme.mix(Theme.BIND_BORDER, Theme.CTRL_BORDER_HOT, hv);
                drawFit(r, s.name, ROW_PAD, rs.labelCY, 12f, 8f, bx - ROW_PAD - 12f, labelColor, 0.02f);
                r.rect(bx, rs.labelCY - TEXT_H * 0.5f, TEXT_W, TEXT_H, 6f, Theme.BIND_BG, 1f, bc);
                String value = s.text == null ? "" : s.text;
                if (value.isEmpty() && !editing) {
                    value = "\u2014";
                }
                value = editing ? fitTail(r, value, 10.5f, TEXT_W - 12f) : fit(r, value, 10.5f, TEXT_W - 12f);
                if (editing && ((int) (clock * 2f) % 2 == 0)) {
                    value = value + "|";
                }
                r.text(value, bx + 6f, rs.labelCY, 10.5f, Theme.CTRL_TEXT, 0f);
                break;
            }
            default:
                break;
        }
    }

    private static String controlText(RowState rs) {
        Model.Setting s = rs.s;
        if ("multi".equals(s.kind)) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < s.options.length; i++) {
                if (rs.sel[i]) {
                    if (sb.length() > 0) {
                        sb.append(", ");
                    }
                    sb.append(s.options[i]);
                }
            }
            return sb.length() == 0 ? "None" : sb.toString();
        }
        if (s.options == null || s.options.length == 0) {
            return "";
        }
        int idx = Math.max(0, Math.min(s.options.length - 1, s.index));
        return s.options[idx];
    }

    private static String sliderText(Model.Setting s) {
        if (s.step >= 1f) {
            return Integer.toString(Math.round(s.value));
        }
        return String.format(Locale.ROOT, "%.1f", s.value);
    }

    private static String fit(Renderer2D r, String s, float size, float maxW) {
        return fit(r, s, size, maxW, 0f);
    }

    private static String fit(Renderer2D r, String s, float size, float maxW, float weight) {
        if (s == null) {
            return "";
        }
        if (r.textWidth(s, size, weight) <= maxW) {
            return s;
        }
        String cut = s;
        while (cut.length() > 1 && r.textWidth(cut + "...", size, weight) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private static String fitTail(Renderer2D r, String s, float size, float maxW) {
        if (r.textWidth(s, size) <= maxW) {
            return s;
        }
        String cut = s;
        int start = 0;
        while (start < cut.length() - 1 && r.textWidth("..." + cut.substring(start + 1), size) > maxW) {
            start++;
        }
        return "..." + cut.substring(start + 1);
    }

    private static void drawFit(Renderer2D r, String s, float x, float cy, float size, float minSize,
                                float maxW, int color, float weight) {
        if (s == null || s.isEmpty()) {
            return;
        }
        minSize = Math.max(minSize, 10f);
        if (r.textWidth(s, size, weight) > maxW && size > minSize) {
            float k = maxW / Math.max(0.001f, r.textWidth(s, size, weight));
            size = Math.max(minSize, size * k);
        }
        size = Math.max(size, minSize);
        r.text(fit(r, s, size, maxW, weight), x, cy, size, color, weight);
    }

    private static void drawFitCenter(Renderer2D r, String s, float cx, float cy, float size, float minSize,
                                      float maxW, int color, float weight) {
        if (s == null || s.isEmpty()) {
            return;
        }
        minSize = Math.max(minSize, 10f);
        if (r.textWidth(s, size, weight) > maxW && size > minSize) {
            float k = maxW / Math.max(0.001f, r.textWidth(s, size, weight));
            size = Math.max(minSize, size * k);
        }
        size = Math.max(size, minSize);
        r.textCenter(fit(r, s, size, maxW, weight), cx, cy, size, color, weight);
    }

    private float[] popupRect() {
        float h = popRow.s.options.length * POPUP_ROW + 8f;
        float x = popCard.x.value + COLW - ROW_PAD - POPUP_W;
        float y = cardScreenY(popCard) + popRow.ctrl + FIELD_H + 6f;
        if (y + h > GRID_Y + GRID_H - 4f) {
            y = cardScreenY(popCard) + popRow.ctrl - 6f - h;
        }
        return new float[]{x, y, POPUP_W, h};
    }

    private void drawPopup(Renderer2D r) {
        if (popRow == null || popCard == null) {
            return;
        }
        float t = Ease.clamp01(popRow.open.value);
        if (t <= 0.003f) {
            return;
        }
        float[] rc = popupRect();
        Model.Setting s = popRow.s;
        float hh = rc[3] * t;
        r.alpha = pa * Ease.clamp01(t * 1.6f);
        r.glow(rc[0], rc[1] + 4f, rc[2], hh, 10f, 0x90000000, 14f);
        r.rect(rc[0], rc[1], rc[2], hh, 10f, Theme.POPUP_BG, 1f, Theme.CTRL_BORDER);
        r.pushClip(rc[0], rc[1], rc[2], hh);
        int hover = -1;
        if (mx >= rc[0] && mx <= rc[0] + rc[2] && my >= rc[1] + 4f) {
            hover = (int) Math.floor((my - (rc[1] + 4f)) / POPUP_ROW);
        }
        for (int i = 0; i < s.options.length; i++) {
            float oy = rc[1] + 4f + i * POPUP_ROW;
            boolean picked = "multi".equals(s.kind) ? popRow.sel[i] : s.index == i;
            if (i == hover) {
                r.rect(rc[0] + 4f, oy, rc[2] - 8f, POPUP_ROW - 2f, 6f, Theme.POPUP_HOVER);
            }
            drawFit(r, s.options[i], rc[0] + 12f, oy + POPUP_ROW * 0.5f - 1f, 11.5f, 8f, rc[2] - 40f,
                    picked ? Theme.TEXT : Theme.CTRL_TEXT, picked ? 0.05f : 0f);
            if (picked) {
                r.icon("check", rc[0] + rc[2] - 18f, oy + POPUP_ROW * 0.5f - 1f, 9f, Theme.ACCENT, 0f);
            }
        }
        r.popClip();
        r.alpha = pa;
    }
}
