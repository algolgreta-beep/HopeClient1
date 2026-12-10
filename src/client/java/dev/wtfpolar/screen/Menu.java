package dev.wtfpolar.screen;

import net.minecraft.client.sound.Sound;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import dev.wtfpolar.Client;

import dev.wtfpolar.manager.Theme;
import dev.wtfpolar.module.impl.display.ClickGui;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.Setting;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import dev.wtfpolar.screen.editor.OverlayEditor;
import dev.wtfpolar.screen.editor.OverlayEditors;
import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.utils.animation.satoshi.Direction;
import dev.wtfpolar.utils.animation.satoshi.EaseInOutQuad;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorFormatting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.Keyboard;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.other.GuiMusicPlayer;
import dev.wtfpolar.utils.other.GuiSounds;
import dev.wtfpolar.utils.render.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.io.InputStream;
import java.util.HashMap;

public class Menu extends Screen implements IMinecraft {

    public static float S = 1.0F;

    public Menu() {
        super(Text.literal("MenuNight"));
    }

    boolean exit = false;

    public Animation glomalAnim = new Animation();

    private final HandsEditor handsEditor = HandsEditor.getInstance();

    private float scaleFix = 1F;

    double lastMouseX;
    double lastMouseY;

    public static dev.wtfpolar.manager.Theme selectedTheme;
    public static dev.wtfpolar.manager.Theme preSelectedTheme;
    public static dev.wtfpolar.manager.Theme[] themes;
    public static dev.wtfpolar.utils.animation.satoshi.Animation animation14 = new EaseInOutQuad(300, 1);
    public static dev.wtfpolar.utils.animation.satoshi.Animation animCategoryReset = new EaseInOutQuad(300, 1);
    public static dev.wtfpolar.utils.animation.satoshi.Animation animUserInfo = new EaseInOutQuad(300, 1);

    public static dev.wtfpolar.utils.animation.satoshi.Animation animation1 = new EaseInOutQuad(300, 1);
    public static dev.wtfpolar.utils.animation.satoshi.Animation animation2 = new EaseInOutQuad(300, 1);
    public static dev.wtfpolar.utils.animation.satoshi.Animation animation3 = new EaseInOutQuad(300, 1);
    public static dev.wtfpolar.utils.animation.satoshi.Animation animation4 = new EaseInOutQuad(300, 1);

    public Module select = null;
    public Category active = Category.COMBAT;

    private float scrollTarget = 0;
    private float scrollAnim = 0;
    private float maxScroll = 0;

    private float settingScrollTarget = 0;
    private float settingScrollAnim = 0;
    private float settingMaxScroll = 0;

    private SliderSetting draggingSlider = null;
    private BindSetting activeBind = null;

    private Module bindingModule = null;

    private StringSetting activeString = null;
    private String stringBuffer = "";

    private final ColorPicker colorPicker = new ColorPicker();
    private ColorSetting draggingColor = null;
    private int draggingColorBar = 0;

    public static boolean searchActive = false;

    private static String searchQuery = "";
    private long searchTypeTime = System.currentTimeMillis();

    private final dev.wtfpolar.utils.animation.satoshi.Animation animSearchFocus = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final dev.wtfpolar.utils.animation.satoshi.Animation animSearchText = new EaseInOutQuad(300, 1, Direction.BACKWARDS);
    private final dev.wtfpolar.utils.animation.satoshi.Animation animSearchEmpty = new EaseInOutQuad(300, 1, Direction.BACKWARDS);

    private static final int SEARCH_LIMIT = 24;

    private final HashMap<String, dev.wtfpolar.utils.animation.satoshi.Animation> chipAnims = new HashMap<>();

    private dev.wtfpolar.utils.animation.satoshi.Animation chipAnim(String key) {
        return chipAnims.computeIfAbsent(key, k -> new EaseInOutQuad(300, 1));
    }

    private final GrayscalePipeline grayscalePipeline = new GrayscalePipeline();
    private final ClickGuiDotsPipeline dotsPipeline = new ClickGuiDotsPipeline();
    private final ScanLinesPipeline scanLinesPipeline = new ScanLinesPipeline();
    private final MenuRaysPipeline raysPipeline = new MenuRaysPipeline();
    private final HalftoneDotsPipeline halftonePipeline = new HalftoneDotsPipeline();

    private boolean effect(String name) {
        ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
        return gui != null && gui.effect.getValue(name);
    }

    private static final class GuiParticle {
        final float x, y;
        final float maxRadius;
        final float lifeMs;
        final float drift;
        final long born = System.currentTimeMillis();

        GuiParticle(float x, float y) {
            this.x = x;
            this.y = y;
            this.maxRadius = 10F + (float) Math.random() * 7F;
            this.lifeMs = 1400F + (float) Math.random() * 700F;
            this.drift = 4F + (float) Math.random() * 6F;
        }

        float progress() {
            return (System.currentTimeMillis() - born) / lifeMs;
        }
    }

    private final java.util.List<GuiParticle> particles = new java.util.ArrayList<>();
    private long lastParticle;
    private long particleDelay = 90;

    private void spawnParticle(int screenWidth, int screenHeight) {
        if (System.currentTimeMillis() - lastParticle < particleDelay) return;
        lastParticle = System.currentTimeMillis();
        particleDelay = 70 + (long) (Math.random() * 90);
        if (particles.size() > 60) return;
        particles.add(new GuiParticle((float) (Math.random() * screenWidth), (float) (Math.random() * screenHeight)));
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float t = MathHelper.clamp((value - edge0) / (edge1 - edge0), 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    private void renderParticles(float globalAnim) {
        for (int i = particles.size() - 1; i >= 0; i--) {
            GuiParticle p = particles.get(i);
            float t = p.progress();
            if (t >= 1F) { particles.remove(i); continue; }
            float grow = 1F - (1F - t) * (1F - t) * (1F - t);
            float radius = p.maxRadius * grow * S;
            if (radius < 0.4F) continue;
            float fade = smoothstep(0F, 0.18F, t) * (1F - smoothstep(0.45F, 1F, t));
            float alpha = fade * globalAnim * 0.75F;
            if (alpha < 0.004F) continue;
            float thickness = 1.1F + 2.6F * (1F - grow);
            float py = p.y - p.drift * grow * S;
            RenderUtil.Render2D.outline(p.x - radius, py - radius, radius * 2, radius * 2, thickness, ColorUtil.replAlpha(ColorUtil.client(), alpha), radius);
        }
    }

    private void drawScanLines(int screenWidth, int screenHeight, float globalAnim) {
        if (globalAnim <= 0.01F) return;
        scanLinesPipeline.draw(screenWidth, screenHeight, globalAnim * 0.18F, ColorUtil.getColor(255), 4F * S, 1F, 50F, 3000F, 100F);
    }

    private final HashMap<String, Float> descHeights = new HashMap<>();

    private float descHeight(Font font, String desc) {
        return descHeights.computeIfAbsent(desc + "_" + S, d -> font.getWrappedHeight(desc, 125 * S, 6 * S));
    }

    private final HashMap<String, float[]> smoothVals = new HashMap<>();

    private float smooth(String key, float target) {
        float[] v = smoothVals.computeIfAbsent(key, k -> new float[]{target});
        v[0] += (target - v[0]) * 0.2F;
        return v[0];
    }

    private final java.util.IdentityHashMap<Setting<?>, dev.wtfpolar.utils.animation.satoshi.Animation> visAnims = new java.util.IdentityHashMap<>();

    private float visAnim(Module f, Setting<?> setting) {
        dev.wtfpolar.utils.animation.satoshi.Animation a = visAnims.computeIfAbsent(setting, k -> new EaseInOutQuad(300, 1));
        a.setDirection(setting.getVisible().get() ? Direction.FORWARDS : Direction.BACKWARDS);
        return a.getOutput();
    }

    private float chipsHeight(Iterable<String> values, float width) {
        Font font = Fonts.sf_regular;
        float px = 0, py = 0;
        for (String val : values) {
            float tw = font.getWidth(val, 6 * S) + 8 * S;
            if (px + tw > width && px > 0) { px = 0; py += 12 * S; }
            px += tw + 3 * S;
        }
        return py + 10 * S;
    }

    private final java.util.IdentityHashMap<Setting<?>, float[]> chipsHeights = new java.util.IdentityHashMap<>();

    private float chipsHeight(Setting<?> key, Iterable<String> values, float width) {
        float[] cached = chipsHeights.get(key);
        if (cached != null && cached[0] == width) return cached[1];
        float height = chipsHeight(values, width);
        chipsHeights.put(key, new float[]{width, height});
        return height;
    }

    private float modeChipsHeight(ModeSetting s, float width) {
        return chipsHeight(s, s.values, width);
    }

    private float multiChipsHeight(MultiBooleanSetting s, float width) {
        float[] cached = chipsHeights.get(s);
        if (cached != null && cached[0] == width) return cached[1];
        return chipsHeight(s, multiNames(s), width);
    }

    private String query() { return searchQuery.trim().toLowerCase(); }
    private boolean searching() { return !query().isEmpty(); }

    private boolean moduleVisible(Module f) {
        String q = query();
        if (q.isEmpty()) return f.getCategory() == active;
        return f.getName().toLowerCase().contains(q) || f.getBigName().toLowerCase().contains(q) || f.getDesc().toLowerCase().contains(q) || f.getCategory().getName().toLowerCase().contains(q);
    }

    private int searchResults() {
        int count = 0;
        for (Module f : Client.get().moduleManager().values()) if (moduleVisible(f)) count++;
        return count;
    }

    private void searchChanged() {
        searchTypeTime = System.currentTimeMillis();
        scrollTarget = 0;
    }

    private void clearSearch() {
        if (searchQuery.isEmpty()) return;
        searchQuery = "";
        searchChanged();
    }

    private java.util.List<String> multiNames(MultiBooleanSetting s) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (BooleanSetting b : s.getValues()) names.add(b.getName());
        return names;
    }

    @Override
    protected void init() {
        exit = false;
        searchActive = false;
        searchTypeTime = System.currentTimeMillis();
        bindingModule = null;
        GuiSounds.open();
        GuiMusicPlayer.start(0.15F);
        glomalAnim.run(1, 0.25F, Easings.SINE_OUT);
        selectedTheme = Client.get().guiManager().getCurrentTheme();
        preSelectedTheme = Client.get().guiManager().getCurrentTheme();
        themes = dev.wtfpolar.manager.Theme.values();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    private GifTexture gif;

    private void loadGif() {
        if (gif != null) return;
        try {
            var res = mc.getResourceManager().getResource(Identifier.of("client", "textures/gui.gif"));
            if (res.isPresent()) {
                try (InputStream in = res.get().getInputStream()) {
                    gif = new GifTexture(in);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        closeCheck();
        glomalAnim.update();
        mouseX = (int) (mouseX / scaleFix);
        mouseY = (int) (mouseY / scaleFix);
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    public void renderOverlay(DrawContext context, RenderTickCounter tickCounter) {
        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getScaleFactor();
        scaleFix = targetScale / currentScale;

        int screenWidth  = (int) (mc.getWindow().getScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getScaledHeight() / scaleFix);
        colorPicker.beginFrame();

        float globalAnim = glomalAnim.get();

        if (context != null) context.getMatrices().pushMatrix();

        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) {
            float editorMouseX = (float) (mc.mouse.getScaledX(mc.getWindow()) / scaleFix);
            float editorMouseY = (float) (mc.mouse.getScaledY(mc.getWindow()) / scaleFix);
            editor.render(screenWidth, screenHeight, editorMouseX, editorMouseY, globalAnim);
            Render2D.endOverlay();
            if (context != null) context.getMatrices().popMatrix();
            return;
        }

        if (effect("РЎРµСЂС‹Р№ С„РѕРЅ")) grayscalePipeline.draw(globalAnim);
        ScreenBlur.capture(1);
        if (effect("Р Р°Р·РјС‹РІР°С‚СЊ С„РѕРЅ")) {
            RenderUtil.Blur.blur(0, 0, screenWidth, screenHeight, globalAnim, 0, ColorUtil.getColor(0, 0));
        }
        if (effect("Р—Р°С‚РµРјРЅСЏС‚СЊ С„РѕРЅ")) {
            RenderUtil.Images.texture(Identifier.of("client","textures/frame/background.png"), 0, 0, screenWidth, screenHeight, ColorUtil.multAlpha(ColorUtil.client(), globalAnim));
        }

        float shaderMouseX = (float) (mc.mouse.getScaledX(mc.getWindow()) / scaleFix);
        float shaderMouseY = (float) (mc.mouse.getScaledY(mc.getWindow()) / scaleFix);

        if (effect("РЁРµР№РґРµСЂ")) {
            int rayBase = ColorUtil.client();
            raysPipeline.draw(globalAnim, ColorUtil.replAlpha(ColorUtil.multDark(rayBase, 0.5F), 0.9F * globalAnim), ColorUtil.replAlpha(rayBase, 0.9F * globalAnim), 0.1F, 0.08F, 0.26F);
        }

        if (effect("РўРѕС‡РєРё")) {
            halftonePipeline.draw(screenWidth, screenHeight, shaderMouseX, shaderMouseY, globalAnim * 0.1F, ColorUtil.getColor(255), 6, 0.7F, 3, 100);
        }

        if (effect("РЎРєР°РЅ Р»РёРЅРёРё")) drawScanLines(screenWidth, screenHeight, globalAnim);

        if (effect("РЎРІРµС‡РµРЅРёРµ")) {
            int glowColor = ColorUtil.replAlpha(ColorUtil.client(), globalAnim * 0.5F);
            RenderUtil.Images.texture(Identifier.of("client","textures/effects/circles_effect.png"), 0, 30 - 30 * globalAnim, screenWidth, screenHeight, glowColor);
            RenderUtil.Images.texture(Identifier.of("client","textures/effects/top_glow.png"), 0, -30 + 30 * globalAnim, screenWidth, screenHeight, glowColor);

            if (!exit && globalAnim > 0.01F && globalAnim < 0.99F) {
                float pulse = (globalAnim > 0.5F ? 1F - globalAnim : globalAnim) * 2F;
                float scale = screenWidth / 1.75F * globalAnim;
                float cx = screenWidth / 2F;
                float cy = screenHeight / 2F;
                RenderUtil.Render2D.rect(cx - scale, cy - scale, scale * 2, scale * 2, ColorUtil.getColor(255, 0.2F * pulse), scale);
                RenderUtil.Render2D.glow(cx - scale, cy - scale, scale * 2, scale * 2, ColorUtil.replAlpha(ColorUtil.client(), 0.15F * pulse), scale, 12, 1);
            }
        }

        if (effect("Р§Р°СЃС‚РёС†С‹")) {
            spawnParticle(screenWidth, screenHeight);
            renderParticles(globalAnim);
        } else if (!particles.isEmpty()) {
            particles.clear();
        }

        ScreenBlur.capture();

        S = Client.get().moduleManager().get(ClickGui.class).size.getValue();

        float w = 420 * S;
        float h = 280 * S;
        float x = screenWidth / 2F - w / 2;
        float y = screenHeight / 2F - h / 2 + (exit ? 60 * S - 60 * S * globalAnim : -60 * S + 60 * S * globalAnim);

        Font draw = Fonts.sf_regular;
        Font regular = Fonts.sf_regular;
        Font icons = Fonts.icon;
        Font guiicon = Fonts.gui;

        ScreenBlur.capture();

        float ht = 20 * S;
        float wt = 105 * S;
        float xt = x + 6 * S;
        float yt = y - 5 * S - ht;

        RenderUtil.Render2D.glow(xt, yt, wt, ht - 0.5F * S, ColorUtil.getColor(0, 0.15F * globalAnim), 7.5F * S, 15, 1);
        RenderUtil.Blur.blur(xt, yt, wt, ht, globalAnim, 7.5F * S, ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.6F), globalAnim));
        RenderUtil.Images.texture(Identifier.of("client","textures/frame/rectthemegui.png"), xt, yt, wt, ht, ColorUtil.multAlpha(ColorUtil.client(), globalAnim));

        float xtd = x + 12.5F * S;
        float ytd = yt + 6F * S;

        for (Theme theme : themes) {
            theme.animation.setDirection(theme == selectedTheme ? Direction.FORWARDS : Direction.BACKWARDS);
            float anPC = theme.animation.getOutput();

            RenderUtil.Render2D.rect(xtd + 0.75F * S * anPC, ytd + 0.75F * S * anPC, 8 * S - 1.5F * S * anPC, 8 * S - 1.5F * S * anPC, ColorUtil.replAlpha(theme.getClient(), (0.5F + 0.5F * anPC) * globalAnim), 8 * S);
            RenderUtil.Render2D.outline(xtd - 0.5F * S * anPC, ytd - 0.5F * S * anPC, 8 * S + 1 * S * anPC, 8 * S + 1 * S * anPC, 0.25F * S, ColorUtil.replAlpha(theme.getClient(), (1.0F * anPC) * globalAnim), 8 * S);
            RenderUtil.Render2D.glow(xtd + 0.75F * S * anPC, ytd + 0.75F * S * anPC, 8 * S - 1.5F * S * anPC, 8 * S - 1.5F * S * anPC, ColorUtil.replAlpha(theme.getClient(), (0.1F * anPC) * globalAnim), 8 * S, 7, 1);

            xtd += 14 * S;
        }

        RenderUtil.Render2D.glow(x, y, w, h - 0.5F * S, ColorUtil.getColor(0, 0.15F * globalAnim), 8 * S, 15, 1);
        RenderUtil.Blur.blur(x, y, w, h, globalAnim, 8 * S, ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.6F), globalAnim));
        RenderUtil.Images.texture(Identifier.of("client","textures/frame/rectgui.png"), x, y, w, h, ColorUtil.multAlpha(ColorUtil.client(), globalAnim));

        RenderUtil.Render2D.glow(x + 6 * S, y + 6 * S, 30 * S, h - 12 * S, ColorUtil.getColor(0, 0.04F * globalAnim), 6 * S, 8, 1);
        RenderUtil.Render2D.rect(x + 6 * S, y + 6 * S, 30 * S, h - 12 * S, ColorUtil.getColor(0, 0.15F * globalAnim), 6 * S);

        float xPanelMini = x + 6 * S;
        float yPanelMini = y + 6 * S;

        boolean isLogoHov = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xPanelMini + (30 * S) / 2 - (12 * S) / 2, yPanelMini + 7 * S, 12 * S, 12 * S);
        animUserInfo.setDirection(isLogoHov ? Direction.FORWARDS : Direction.BACKWARDS);

        float animL = animUserInfo.getOutput();
        float xAnimADd2 = 16 * S - 16 * S * animL;
        String sgff = "Apple" + ColorFormatting.getColor(ColorUtil.replAlpha(ColorUtil.client(), globalAnim * animL)) + " 5.0";

        RenderUtil.Render2D.glow(xPanelMini - draw.getWidth(sgff, 8 * S) - 4 * S + xAnimADd2, yPanelMini + 7 * S, 7 * S + draw.getWidth(sgff, 8 * S), 14 * S, ColorUtil.multAlpha(ColorUtil.getColor(0), globalAnim * animL * 0.1F), 4 * S, 6, 1);
        RenderUtil.Blur.blur(xPanelMini - draw.getWidth(sgff, 8 * S) - 4 * S + xAnimADd2, yPanelMini + 7 * S, 7 * S + draw.getWidth(sgff, 8 * S), 14 * S, globalAnim * animL, 4 * S, ColorUtil.multAlpha(ColorUtil.background(), globalAnim * animL * 0.2F));
        draw.draw(sgff, xPanelMini - draw.getWidth(sgff, 8 * S) + xAnimADd2, yPanelMini + 9 * S, 8 * S, ColorUtil.getColor(200, globalAnim * animL));

        RenderUtil.Render2D.glow(xPanelMini + (30 * S) / 2 - (12 * S) / 2 + 5.5F * S, yPanelMini + 14 * S, 0.1F * S, 0.1F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * animL * 0.15F), 8 * S, 12, 1);
        icons.drawCentered("A", xPanelMini + (30 * S) / 2, yPanelMini + 10 * S, 9 * S, ColorUtil.multAlpha(ColorUtil.client(), globalAnim));

        float csgddd = 0;
        for (Category category : Category.values()) {
            csgddd += 20 * S;
        }

        float cy = y + h / 2 - csgddd / 2;

        for (Category category : Category.values()) {
            category.alphaS.setDirection(active == category ? Direction.FORWARDS : Direction.BACKWARDS);
            float anim = category.alphaS.getOutput();
            dev.wtfpolar.utils.animation.satoshi.Animation animUF = category.alphaS2;

            boolean isHv = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xPanelMini + (30 * S) / 2 - (16 * S) / 2, cy, 16 * S, 16 * S);
            animUF.setDirection(isHv ? Direction.FORWARDS : Direction.BACKWARDS);
            float animL2 = animUF.getOutput();

            String name = category.getIcon();
            RenderUtil.Render2D.outline(xPanelMini + (30 * S) / 2 - (16 * S) / 2 - 1 * S * anim + 1 * S, cy - 1 * S * anim + 1 * S, 16 * S + 2 * S * anim - 2 * S, 16 * S + 2 * S * anim - 2 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * anim), 5 * S);
            RenderUtil.Render2D.glow(xPanelMini + (30 * S) / 2 - (12 * S) / 2 + 5.8F * S, cy + 7.8F * S, 0.1F * S, 0.1F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * animL2 * 0.15F * anim), 8 * S, 9, 1);
            Fonts.arbuz.drawCentered(name, xPanelMini + (30 * S) / 2, cy + 4.5F * S, 8 * S, ColorUtil.multAlpha(ColorUtil.overCol(ColorUtil.getColor(255, 0.15F * globalAnim + 0.5F * animL2), ColorUtil.client(), anim), globalAnim));

            String sgff2 = category.getName();
            float xAnimADd = 16 * S - 16 * S * animL2;
            RenderUtil.Render2D.glow(xPanelMini - draw.getWidth(sgff2, 8 * S) - 4 * S + xAnimADd, cy + 7 * S - 6 * S, 7 * S + draw.getWidth(sgff2, 8 * S), 14 * S, ColorUtil.multAlpha(ColorUtil.getColor(0), globalAnim * animL2 * 0.1F), 4 * S, 6, 1);
            RenderUtil.Blur.blur(xPanelMini - draw.getWidth(sgff2, 8 * S) - 4 * S + xAnimADd, cy + 7 * S - 6 * S, 7 * S + draw.getWidth(sgff2, 8 * S), 14 * S, globalAnim * animL2, 4 * S, ColorUtil.multAlpha(ColorUtil.background(), globalAnim * animL2 * 0.2F));
            draw.draw(sgff2, xPanelMini - draw.getWidth(sgff2, 8 * S) + xAnimADd, cy + 9 * S - 6 * S, 8 * S, ColorUtil.getColor(200, globalAnim * animL2));

            cy += 20 * S;
        }

        float xps = x + 6 * S + 36 * S;
        float yps = y + 6 * S;

        boolean searchHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xps, yps, 140 * S, 20 * S);
        animation3.setDirection(searchHover || searchActive ? Direction.FORWARDS : Direction.BACKWARDS);
        animSearchFocus.setDirection(searchActive ? Direction.FORWARDS : Direction.BACKWARDS);
        animSearchText.setDirection(!searchQuery.isEmpty() ? Direction.FORWARDS : Direction.BACKWARDS);

        float hvs = animation3.getOutput();
        float focus = animSearchFocus.getOutput();
        float typed = animSearchText.getOutput();

        RenderUtil.Render2D.glow(xps, yps, 140 * S, 20 * S, ColorUtil.getColor(0, 0.04F * globalAnim), 6 * S, 8, 1);
        RenderUtil.Render2D.rect(xps, yps, 140 * S, 20 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.15F * globalAnim), ColorUtil.getColor(25, 0.3F * globalAnim), Math.max(hvs, focus)), 6 * S);
        RenderUtil.Render2D.outline(xps, yps, 140 * S, 20 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * focus), 6 * S);

        guiicon.draw("A", xps + 7 * S, yps + 7 * S, 6 * S, ColorUtil.overCol(ColorUtil.getColor(255, globalAnim * (0.3F + 0.5F * hvs)), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * (0.3F + 0.7F * hvs)), hvs));

        float xSearchText = xps + 6.5F * S + 11 * S;
        float wSearchText = 140 * S - (xSearchText - xps) - 8 * S;

        float hidePlaceholder = Math.max(typed, focus);
        if (hidePlaceholder < 0.99F) {
            regular.draw("Search", xSearchText, yps + 5.5F * S + 4 * S * hidePlaceholder, 7 * S, ColorUtil.getColor(255, globalAnim * (1 - hidePlaceholder) * (0.3F + 0.5F * hvs)));
        }
        if (typed > 0.01F) {
            regular.drawFadingTextReverse(searchQuery, xSearchText, yps + 5.5F * S - 4 * S * (1 - typed), wSearchText, ColorUtil.getColor(255, globalAnim * typed * (0.5F + 0.5F * Math.max(hvs, focus))), 7 * S);
        }

        boolean justTyped = System.currentTimeMillis() - searchTypeTime < 500;
        float caretTarget = focus * (justTyped || (System.currentTimeMillis() / 500) % 2 == 0 ? 1F : 0F);
        float caret = smooth("search:caret", caretTarget);
        float caretX = smooth("search:caretx", xSearchText + Math.min(regular.getWidth(searchQuery, 7 * S), wSearchText) + 1.5F * S);

        RenderUtil.Render2D.rect(caretX, yps + 6.5F * S, 0.6F * S, 6.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * caret), 0.3F * S);

        float catPanX = x + 6 * S + 36 * S + 6 * S + 140 * S;
        float catPanW = w + (6 * S - 36 * S - 6 * S - 140 * S - 12 * S - 6 * S);

        RenderUtil.Render2D.glow(catPanX, y + 6 * S, catPanW, 20 * S, ColorUtil.getColor(0, 0.04F * globalAnim), 6 * S, 8, 1);
        RenderUtil.Render2D.rect(catPanX, y + 6 * S, catPanW, 20 * S, ColorUtil.getColor(0, 0.15F * globalAnim), 6 * S);

        String catName = active.getIcon();
        Fonts.arbuz.draw(catName, catPanX + 8 * S, y + 12.7F * S + 5 * S - 5 * S * animCategoryReset.getOutput(), 7 * S, ColorUtil.multAlpha(ColorUtil.client(), globalAnim * animCategoryReset.getOutput()));
        draw.draw(active.getName(), catPanX + 20 * S, y + 11.8F * S + 5 * S - 5 * S * animCategoryReset.getOutput(), 7 * S, ColorUtil.getColor(200, globalAnim * animCategoryReset.getOutput()));

        int found = searchResults();
        String foundText = found + (found == 1 ? " result" : " results");
        float xHeader = catPanX;
        float wHeader = catPanW;
        draw.draw(foundText, xHeader + wHeader - 8 * S - draw.getWidth(foundText, 6.5F * S), y + 12.2F * S + 5 * S - 5 * S * typed, 6.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * typed));

        RenderUtil.Render2D.glow(x + 6 * S + 36 * S, y + 6 * S + 26 * S, 140 * S, h - 12 * S - 26 * S, ColorUtil.getColor(0, 0.04F * globalAnim), 7 * S, 8, 1);
        RenderUtil.Render2D.rect(x + 6 * S + 36 * S, y + 6 * S + 26 * S, 140 * S, h - 12 * S - 26 * S, ColorUtil.getColor(0, 0.15F * globalAnim), 7 * S);

        Scissor.enable(x + 6 * S + 36 * S, y + 6 * S + 26 * S, 140 * S, h - 12 * S - 26 * S, 2);

        scrollAnim += (scrollTarget - scrollAnim) * 0.2F;

        float xModule = x + 6 * S + 36 * S + 5 * S;
        float yModule = y + 6 * S + 30 * S - scrollAnim;

        float crs = animCategoryReset.getOutput();
        float listTop = y + 6 * S + 26 * S;
        float listBottom = listTop + (h - 12 * S - 26 * S);

        for (Module f : Client.get().moduleManager().values()) {
            f.getAnimation14().setDirection(moduleVisible(f) ? Direction.FORWARDS : Direction.BACKWARDS);
            float canim1 = f.getAnimation14().getOutput();

            if (canim1 > 0) {
                float descH = descHeight(draw, f.getDesc());
                float moduleH = Math.max(20 * S, 16 * S + descH + 4 * S);

                f.getAnimation16().setDirection(f.isEnabled() ? Direction.FORWARDS : Direction.BACKWARDS);
                float moduleEnable = f.getAnimation16().getOutput();

                boolean onScreen = yModule + moduleH >= listTop && yModule <= listBottom;
                boolean isHover = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xModule, yModule, 130 * S, moduleH);

                f.getAnimation12().setDirection(isHover ? Direction.FORWARDS : Direction.BACKWARDS);
                float hanim = f.getAnimation12().getOutput();
                f.animation1.setDirection(f == select ? Direction.FORWARDS : Direction.BACKWARDS);
                float selectAnim = f.animation1.getOutput();

                if (!onScreen) {
                    yModule += (moduleH + 5 * S) * canim1;
                    continue;
                }

                RenderUtil.Render2D.rect(xModule, yModule, 130 * S, moduleH, ColorUtil.overCol(ColorUtil.getColor(0, 0.15F * globalAnim * canim1), ColorUtil.getColor(25, 0.3F * globalAnim * canim1), hanim), 5 * S);
                RenderUtil.Render2D.outline(xModule - 1 * S * moduleEnable + 1 * S, yModule - 1 * S * moduleEnable + 1 * S, 130 * S + 2 * S * moduleEnable - 2 * S, moduleH + 2 * S * moduleEnable - 2 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * canim1 * moduleEnable * (1.0F - 0.3F * hanim)), 5 * S);

                RenderUtil.Render2D.rect(xModule + 130 * S - 14 * S - 5 * S, yModule + 5F * S, 14 * S, 8 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * canim1), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * canim1 * (1.0F - 0.3F * hanim)), moduleEnable), 4 * S);
                RenderUtil.Render2D.rect(xModule + 130 * S - 14 * S - 5 * S + 1.5F * S + 5.5F * S * moduleEnable, yModule + 5F * S + 1.25F * S, 5.5F * S, 5.5F * S, ColorUtil.getColor(255, globalAnim * (0.3F + 0.7F * moduleEnable) * canim1), 4 * S);

                boolean bindingNow = bindingModule == f;
                dev.wtfpolar.utils.animation.satoshi.Animation bindAct = chipAnim(f.getName() + ":modbind");
                bindAct.setDirection(bindingNow ? Direction.FORWARDS : Direction.BACKWARDS);
                float bindActive = bindAct.getOutput();

                String keyName = bindingNow ? "..." : (f.getKey() == -1 ? "n/a" : Keyboard.keyName(f.getKey()).replace("NONE", "n/a"));
                float keyW = smooth(f.getName() + ":modbindw", draw.getWidth(keyName, 6 * S) + 9 * S);
                float keyX = xModule + 130 * S - 14 * S - 5 * S - 5 * S - keyW;
                float keyY = yModule + 4F * S;

                boolean keyHover = MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, keyX, keyY, keyW, 10 * S);
                dev.wtfpolar.utils.animation.satoshi.Animation bindHov = chipAnim(f.getName() + ":modbindhov");
                bindHov.setDirection(keyHover ? Direction.FORWARDS : Direction.BACKWARDS);
                float bindHover = bindHov.getOutput();

                float pulse = bindingNow ? 0.55F + 0.45F * (float) Math.sin((System.currentTimeMillis() % 1000L) / 1000F * Math.PI * 2F) : 0F;
                float bindAccent = Math.max(bindHover * 0.5F, bindActive);

                RenderUtil.Render2D.rect(keyX, keyY, keyW, 10 * S, ColorUtil.overCol(ColorUtil.getColor(0, (0.12F + 0.13F * bindHover) * globalAnim * canim1), ColorUtil.replAlpha(ColorUtil.client(), (0.15F + 0.2F * pulse) * globalAnim * canim1), bindActive), 3 * S);
                RenderUtil.Render2D.outline(keyX, keyY, keyW, 10 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * canim1 * bindAccent * (bindingNow ? 0.4F + 0.6F * pulse : 1F)), 3 * S);
                RenderUtil.Render2D.glow(keyX, keyY, keyW, 10 * S, ColorUtil.replAlpha(ColorUtil.client(), 0.12F * globalAnim * canim1 * bindActive * pulse), 3 * S, 6, 1);

                regular.drawCentered(keyName, keyX + keyW / 2, keyY + 1.5F * S, 6 * S, ColorUtil.replAlpha(ColorUtil.overCol(ColorUtil.getColor(255), ColorUtil.client(), Math.max(bindActive, moduleEnable)), globalAnim * canim1 * (0.35F + 0.35F * moduleEnable + 0.3F * Math.max(bindHover, bindActive))));

                draw.draw(f.getBigName(), xModule + 5 * S, yModule + 5 * S, 7 * S, ColorUtil.getColor(255, globalAnim * canim1 * (0.2F + 0.6F * moduleEnable + 0.2F * hanim)));
                draw.drawWrappedText(f.getDesc(), xModule + 5 * S, yModule + 4 * S + 12 * S, 125 * S, ColorUtil.getColor(255, globalAnim * canim1 * (0.1F + 0.5F * moduleEnable + 0.2F * hanim)), 6 * S);

                RenderUtil.Render2D.rect(xModule, yModule, 130 * S, moduleH, ColorUtil.replAlpha(ColorUtil.client(), 0.3F * globalAnim * selectAnim * (0.2F + 0.5F * moduleEnable) * canim1), 5 * S);

                yModule += (moduleH + 5 * S) * canim1;
            }
        }

        animSearchEmpty.setDirection(searching() && found == 0 ? Direction.FORWARDS : Direction.BACKWARDS);
        float emptyAnim = animSearchEmpty.getOutput();

        if (emptyAnim > 0.01F) {
            float xEmpty = x + 6 * S + 36 * S + 70 * S;
            float yEmpty = y + 6 * S + 26 * S + (h - 12 * S - 26 * S) / 2 - 8 * S + 6 * S - 6 * S * emptyAnim;
            guiicon.drawCentered("A", xEmpty, yEmpty, 8 * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * emptyAnim * 0.4F));
            draw.drawCentered("РќРёС‡РµРіРѕ РЅРµ РЅР°Р№РґРµРЅРѕ", xEmpty, yEmpty + 14 * S, 7 * S, ColorUtil.getColor(255, globalAnim * emptyAnim * 0.5F));
        }

        float contentHeight = yModule + scrollAnim - (y + 6 * S + 30 * S);
        float viewHeight = h - 12 * S - 26 * S - 4 * S;
        maxScroll = Math.max(0, contentHeight - viewHeight);
        if (scrollTarget > maxScroll) scrollTarget = maxScroll;

        Scissor.reset();

        float xSetBase = x + 6 * S + 36 * S + 140 * S + 6 * S;
        float wSetBase = w - (6 * S + 36 * S + 6 * S + 140 * S + 6 * S);
        float ySetBase = y + 6 * S + 26 * S;
        float hSetBase = h - 12 * S - 26 * S;

        RenderUtil.Render2D.glow(xSetBase, ySetBase, wSetBase, hSetBase, ColorUtil.getColor(0, 0.04F * globalAnim), 7 * S, 8, 1);
        RenderUtil.Render2D.rect(xSetBase, ySetBase, wSetBase, hSetBase, ColorUtil.getColor(0, 0.15F * globalAnim), 7 * S);

        Scissor.enable(xSetBase, ySetBase, wSetBase, hSetBase, 2);

        float xSetting = xSetBase;
        float ySetting = ySetBase;
        float wSetting = wSetBase;
        float hSetting = hSetBase;

        animation2.setDirection(select != null ? Direction.FORWARDS : Direction.BACKWARDS);
        draw.drawCentered("Р’С‹Р±РµСЂРёС‚Рµ РјРѕРґСѓР»СЊ", xSetting + wSetting / 2, ySetting + 140 * S + 30 * S * animation2.getOutput(), 7 * S, ColorUtil.getColor(255, (globalAnim - animation2.getOutput()) * 0.8F));

        loadGif();
        if (gif != null) {
            gif.draw(context, (int) (xSetting + wSetting / 2 - (78 * S) / 2 - 2 * S), (int) (ySetting + 35 * S + 30 * S - 30 * S * animation2.getOutput()), (int)(78 * S), (int)(70 * S), ColorUtil.replAlpha(ColorUtil.WHITE, globalAnim - animation2.getOutput()));
        }

        settingScrollAnim += (settingScrollTarget - settingScrollAnim) * 0.2F;

        float xST = xSetting + 10 * S;
        float yST = ySetting + 10 * S - settingScrollAnim;
        float wST = wSetting - 20 * S;
        float setTop = ySetting;
        float setBottom = ySetting + hSetting;

        for (Module f : Client.get().moduleManager().values()) {
            f.animation3.setDirection(f == select ? Direction.FORWARDS : Direction.BACKWARDS);
            float fa = f.animation3.getOutput();

            if (fa > 0) {
                for (Setting setting : f.getSettings()) {

                    if (setting instanceof SliderSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            float percent = MathHelper.clamp((s.getValue() - s.min) / (s.max - s.min), 0, 1);
                            s.getAnimation().update();
                            s.getAnimation().run(percent, 0.06F, Easings.LINEAR);

                            boolean onScreen = yST + 25 * S >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, 24 * S);
                            s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = s.animation.getOutput();
                            float track = wST - 12 * S;

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, 25 * S, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, 25 * S, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, 25 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * hover), 5 * S);
                                draw.draw(s.getName(), xST + 6 * S, yST + 5 * S, 6.5F * S, ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)));

                                String val = String.valueOf((Math.round(s.getValue() * 100.0) / 100.0));
                                draw.draw(val, xST + wST - 6 * S - draw.getWidth(val, 6 * S), yST + 5.25F * S, 6 * S, ColorUtil.replAlpha(ColorUtil.client(), (globalAnim * sa) * (0.6F + 0.4F * hover)));

                                RenderUtil.Render2D.rect(xST + 6 * S, yST + 16.5F * S, track, 3 * S, ColorUtil.getColor(0, (globalAnim * sa) * (0.15F)), 1.5F * S);
                                RenderUtil.Render2D.rect(xST + 6 * S, yST + 16.5F * S, track * s.getAnimation().get(), 3 * S, ColorUtil.replAlpha(ColorUtil.client(), (globalAnim * sa) * (0.5F + 0.5F * hover)), 1.5F * S);
                                RenderUtil.Render2D.rect(xST + 6 * S + track * s.getAnimation().get() - 3 * S, yST + 15 * S, 6 * S, 6 * S, ColorUtil.getColor((int) (200 + 55 * hover), (globalAnim * sa)), 6 * S);
                                RenderUtil.Render2D.rect(xST + 6 * S + track * s.getAnimation().get() - 2 * S, yST + 16 * S, 4 * S, 4 * S, ColorUtil.replAlpha(ColorUtil.client(), (globalAnim * sa) * (0.7F + 0.3F * hover)), 6 * S);
                            }
                            if (draggingSlider == s) {
                                float perc = MathUtil.clamp(((float) lastMouseX - (xST + 6 * S)) / track, 0, 1);
                                float newVal = MathUtil.clamp(MathUtil.round(s.min + (s.max - s.min) * perc, s.increment), s.min, s.max);
                                if (s.getValue() != newVal) { s.set(newVal); GuiSounds.sliderTick(perc); }
                            }
                            yST += 30 * S * fa * vis;
                        }
                    }

                    if (setting instanceof ModeSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            float hMode = 15 * S + modeChipsHeight(s, wST - 12 * S) + 4 * S;
                            boolean onScreen = yST + hMode >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, hMode);
                            s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = s.animation.getOutput();

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, hMode, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, hMode, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, hMode, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * hover), 5 * S);

                                String current = s.getValue();
                                draw.drawFadingText(s.getName(), xST + 6 * S, yST + 4.5F * S, wST - draw.getWidth(current, 6 * S) - 16 * S, ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)), 6.5F * S);
                                draw.draw(current, xST + wST - 6 * S - draw.getWidth(current, 6 * S), yST + 4.75F * S, 6 * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.6F + 0.4F * hover)));

                                float chipMaxW = wST - 12 * S;
                                float px = 0, py = 0;
                                for (String val : s.values) {
                                    float tw = draw.getWidth(val, 6 * S) + 8 * S;
                                    if (px + tw > chipMaxW && px > 0) { px = 0; py += 12 * S; }
                                    float cx = xST + 6 * S + px;
                                    float cyy = yST + 15 * S + py;
                                    dev.wtfpolar.utils.animation.satoshi.Animation chip = chipAnim(f.getName() + ":" + s.getName() + ":" + val);
                                    chip.setDirection(val.equals(current) ? Direction.FORWARDS : Direction.BACKWARDS);
                                    float sel = chip.getOutput();

                                    RenderUtil.Render2D.rect(cx, cyy, tw, 10 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.25F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.5F * hover)), sel), 3 * S);
                                    regular.drawCentered(val, cx + tw / 2, cyy + 1.5F * S, 6 * S, ColorUtil.getColor(255, globalAnim * sa * (0.35F + 0.65F * sel) * (0.7F + 0.3F * hover)));
                                    px += tw + 3 * S;
                                }
                            }
                            yST += (hMode + 5 * S) * fa * vis;
                        }
                    }

                    if (setting instanceof MultiBooleanSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            float hMulti = 15 * S + multiChipsHeight(s, wST - 12 * S) + 4 * S;
                            boolean onScreen = yST + hMulti >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, hMulti);
                            s.getAnimation1().setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = s.getAnimation1().getOutput();

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, hMulti, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, hMulti, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, hMulti, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * hover), 5 * S);

                                int total = s.getValues().size();
                                int selectedCount = 0;
                                for (BooleanSetting b : s.getValues()) if (b.getValue()) selectedCount++;
                                String counter = selectedCount + " / " + total;

                                draw.drawFadingText(s.getName(), xST + 6 * S, yST + 4.5F * S, wST - draw.getWidth(counter, 6 * S) - 16 * S, ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)), 6.5F * S);
                                draw.draw(counter, xST + wST - 6 * S - draw.getWidth(counter, 6 * S), yST + 4.75F * S, 6 * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.6F + 0.4F * hover)));

                                float chipMaxW = wST - 12 * S;
                                float px = 0, py = 0;
                                for (BooleanSetting b : s.getValues()) {
                                    float tw = draw.getWidth(b.getName(), 6 * S) + 8 * S;
                                    if (px + tw > chipMaxW && px > 0) { px = 0; py += 12 * S; }
                                    float cx = xST + 6 * S + px;
                                    float cyy = yST + 15 * S + py;
                                    dev.wtfpolar.utils.animation.satoshi.Animation chip = chipAnim(f.getName() + ":" + s.getName() + ":" + b.getName());
                                    chip.setDirection(b.getValue() ? Direction.FORWARDS : Direction.BACKWARDS);
                                    float sel = chip.getOutput();

                                    RenderUtil.Render2D.rect(cx, cyy, tw, 10 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.25F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.5F * hover)), sel), 3 * S);
                                    regular.drawCentered(b.getName(), cx + tw / 2, cyy + 1.5F * S, 6 * S, ColorUtil.getColor(255, globalAnim * sa * (0.35F + 0.65F * sel) * (0.7F + 0.3F * hover)));
                                    px += tw + 3 * S;
                                }
                            }
                            yST += (hMulti + 5 * S) * fa * vis;
                        }
                    }

                    if (setting instanceof BooleanSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            boolean onScreen = yST + 16 * S >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, 16 * S);
                            s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = s.animation.getOutput();
                            s.animation2.setDirection(s.getValue() ? Direction.FORWARDS : Direction.BACKWARDS);
                            float sanimation2 = s.animation2.getOutput();

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, 16 * S, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, 16 * S, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, 16 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * hover), 5 * S);

                                draw.draw(s.getName(), xST + 6 * S, yST + 4 * S, 6.5F * S, ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)));
                                RenderUtil.Render2D.rect(xST + wST - 6 * S - 12 * S, yST + 4.5F * S, 12 * S, 7 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.2F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * (0.5F + 0.5F * hover)), sanimation2), 3.5F * S);
                                RenderUtil.Render2D.rect(xST + wST - 6 * S - 12 * S + 1.25F * S + 4.5F * S * sanimation2, yST + 5.75F * S, 4.5F * S, 4.5F * S, ColorUtil.getColor(255, globalAnim * sa * (0.2F + 0.4F * sanimation2 + 0.4F * hover)), 2.5F * S);
                            }
                            yST += 21 * S * fa * vis;
                        }
                    }

                    if (setting instanceof ButtonSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            boolean onScreen = yST + 16 * S >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, 16 * S);
                            dev.wtfpolar.utils.animation.satoshi.Animation btn = chipAnim(f.getName() + ":" + s.getName() + ":btn");
                            btn.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = btn.getOutput();

                            s.pressAnim.update();
                            float press = s.pressAnim.get();
                            float accent = Math.max(hover, press);

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, 16 * S, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, 16 * S, ColorUtil.overCol(ColorUtil.getColor(40, 0.15F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), 0.25F * globalAnim * sa), accent), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, 16 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * accent), 5 * S);
                                RenderUtil.Render2D.glow(xST, yST, wST, 16 * S, ColorUtil.replAlpha(ColorUtil.client(), 0.15F * globalAnim * sa * press), 5 * S, 8, 1);
                                draw.drawCentered(s.getName(), xST + wST / 2, yST + 4 * S, 6.5F * S, ColorUtil.overCol(ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)), ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa), press));
                            }
                            yST += 21 * S * fa * vis;
                        }
                    }

                    if (setting instanceof BindSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            boolean onScreen = yST + 16 * S >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, 16 * S);
                            s.animation.setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = s.animation.getOutput();

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, 16 * S, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, 16 * S, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, 16 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * hover), 5 * S);

                                boolean binding = activeBind == s;
                                dev.wtfpolar.utils.animation.satoshi.Animation bindAct = chipAnim(f.getName() + ":" + s.getName() + ":act");
                                bindAct.setDirection(binding ? Direction.FORWARDS : Direction.BACKWARDS);
                                float act = bindAct.getOutput();

                                String keyName = binding ? "..." : (s.get() == -1 ? "n/a" : Keyboard.keyName(s.get()));
                                float bw = smooth(f.getName() + ":" + s.getName() + ":bw", draw.getWidth(keyName, 6 * S) + 10 * S);

                                draw.drawFadingText(s.getName(), xST + 6 * S, yST + 4 * S, wST - bw - 16 * S, ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)), 6.5F * S);
                                RenderUtil.Render2D.rect(xST + wST - 6 * S - bw, yST + 3 * S, bw, 10 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.25F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), 0.15F * globalAnim * sa), act), 3 * S);
                                RenderUtil.Render2D.outline(xST + wST - 6 * S - bw, yST + 3 * S, bw, 10 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * act), 3 * S);
                                RenderUtil.Render2D.glow(xST + wST - 6 * S - bw, yST + 3 * S, bw, 10 * S, ColorUtil.replAlpha(ColorUtil.client(), 0.12F * globalAnim * sa * act), 3 * S, 6, 1);
                                regular.drawCentered(keyName, xST + wST - 6 * S - bw / 2, yST + 4.5F * S, 6 * S, ColorUtil.replAlpha(ColorUtil.overCol(ColorUtil.getColor(255), ColorUtil.client(), act), globalAnim * sa * (0.45F + 0.55F * Math.max(act, hover))));
                            }
                            yST += 21 * S * fa * vis;
                        }
                    }

                    if (setting instanceof StringSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            boolean onScreen = yST + 16 * S >= setTop && yST <= setBottom;
                            boolean hovS = onScreen && MathUtil.isHovered((float) lastMouseX, (float) lastMouseY, xST, yST, wST, 16 * S);
                            s.getAnimation1().setDirection(hovS ? Direction.FORWARDS : Direction.BACKWARDS);
                            float hover = s.getAnimation1().getOutput();

                            if (onScreen) {
                                RenderUtil.Render2D.glow(xST, yST, wST, 16 * S, ColorUtil.getColor(0, 0.06F * globalAnim * sa), 5 * S, 7, 1);
                                RenderUtil.Render2D.rect(xST, yST, wST, 16 * S, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                RenderUtil.Render2D.outline(xST, yST, wST, 16 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * hover), 5 * S);

                                boolean editing = activeString == s;
                                dev.wtfpolar.utils.animation.satoshi.Animation editAct = chipAnim(f.getName() + ":" + s.getName() + ":act");
                                editAct.setDirection(editing ? Direction.FORWARDS : Direction.BACKWARDS);
                                float act = editAct.getOutput();

                                String shown = editing ? stringBuffer + ((System.currentTimeMillis() / 400) % 2 == 0 ? "_" : "") : s.getValue();
                                if (shown.isEmpty()) shown = "...";

                                float bw = smooth(f.getName() + ":" + s.getName() + ":bw", Math.min(draw.getWidth(shown, 6 * S) + 10 * S, wST * 0.55F));

                                draw.drawFadingText(s.getName(), xST + 6 * S, yST + 4 * S, wST - bw - 16 * S, ColorUtil.getColor(255, (globalAnim * sa) * (0.5F + 0.5F * hover)), 6.5F * S);
                                RenderUtil.Render2D.rect(xST + wST - 6 * S - bw, yST + 3 * S, bw, 10 * S, ColorUtil.overCol(ColorUtil.getColor(0, 0.25F * globalAnim * sa), ColorUtil.replAlpha(ColorUtil.client(), 0.15F * globalAnim * sa), act), 3 * S);
                                RenderUtil.Render2D.outline(xST + wST - 6 * S - bw, yST + 3 * S, bw, 10 * S, 0.5F * S, ColorUtil.replAlpha(ColorUtil.client(), globalAnim * sa * act), 3 * S);
                                RenderUtil.Render2D.glow(xST + wST - 6 * S - bw, yST + 3 * S, bw, 10 * S, ColorUtil.replAlpha(ColorUtil.client(), 0.12F * globalAnim * sa * act), 3 * S, 6, 1);
                                regular.drawFadingText(shown, xST + wST - 6 * S - bw + 5 * S, yST + 4.5F * S, bw - 8 * S, ColorUtil.getColor(255, globalAnim * sa * (0.45F + 0.55F * Math.max(act, hover))), 6 * S);
                            }
                            yST += 21 * S * fa * vis;
                        }
                    }

                    if (setting instanceof ColorSetting s) {
                        float vis = visAnim(f, s);
                        if (vis > 0.01F) {
                            float sa = fa * vis;
                            float hCol = 16 * S;
                            if (yST + hCol >= setTop && yST <= setBottom) {
                                RenderUtil.Render2D.rect(xST, yST, wST, hCol, ColorUtil.getColor(40, 0.15F * globalAnim * sa), 5 * S);
                                draw.drawFadingText(s.getName(), xST + 6 * S, yST + 4 * S, wST - 30 * S, ColorUtil.getColor(255, globalAnim * sa), 6.5F * S);
                                colorPicker.button(s, xST + wST - 17 * S, yST + 2.5F * S, S, screenWidth, screenHeight);
                            }
                            yST += (hCol + 5 * S) * fa * vis;
                        }
                    }
                }
            }
        }

        float contentHS = yST + settingScrollAnim - (ySetting + 10 * S);
        settingMaxScroll = Math.max(0, contentHS - (hSetting - 14 * S));
        if (settingScrollTarget > settingMaxScroll) settingScrollTarget = settingMaxScroll;

        Scissor.disable();
        colorPicker.render((float) lastMouseX, (float) lastMouseY);
        Render2D.endOverlay();
        if (context != null) context.getMatrices().popMatrix();
    }

    public void openHandsEditor() { beforeEditorOpen(); handsEditor.open(); GuiSounds.editor(); }
    public void openPreviewEditor(Module target) { beforeEditorOpen(); PreviewEditor.getInstance().open(target); GuiSounds.editor(); }
    public void openCrosshairEditor() { beforeEditorOpen(); CrosshairEditor.getInstance().open(); GuiSounds.editor(); }
    private void beforeEditorOpen() { colorPicker.close(); exit = false; glomalAnim.run(1, 0.2F, Easings.QUAD_OUT); }
    @Override public void removed() { colorPicker.close(); OverlayEditors.closeAll(); super.removed(); }
    private void closeCheck() { if (exit && glomalAnim.isFinished()) { close(); GuiMusicPlayer.stop(); exit = false; } }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float mouseX = (int) (click.x() / scaleFix);
        float mouseY = (int) (click.y() / scaleFix);

        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseClicked(mouseX, mouseY, click.button()); }

        if (colorPicker.click(mouseX, mouseY, click.button())) return true;

        if (bindingModule != null) { bindingModule = null; GuiSounds.bindReset(); return true; }

        if (activeBind != null) {
            if (activeBind.allowMouse && click.button() != 0 && click.button() != 1) { activeBind.set(click.button()); GuiSounds.bindSet(); }
            else { GuiSounds.bindReset(); }
            activeBind = null; return true;
        }

        if (activeString != null) { activeString.set(stringBuffer); activeString = null; GuiSounds.editCommit(); }

        int screenWidth  = (int) (mc.getWindow().getScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getScaledHeight() / scaleFix);

        float w = 420 * S;
        float h = 280 * S;
        float x = screenWidth / 2F - w / 2;
        float y = screenHeight / 2F - h / 2;

        float ht = 20 * S;
        float wt = 78 * S;
        float xt = x + 6 * S;
        float yt = y - 5 * S - ht;

        float xps = x + 6 * S + 36 * S;
        float yps = y + 6 * S;

        if (MathUtil.isHovered(mouseX, mouseY, xps, yps, 140 * S, 20 * S)) {
            if (click.button() == 1) { clearSearch(); searchActive = false; GuiSounds.searchClear(); }
            else if (click.button() == 0) { if (!searchActive) GuiSounds.editStart(); searchActive = true; searchTypeTime = System.currentTimeMillis(); }
            return true;
        }

        searchActive = false;

        float xtd = x + 12.5F * S;
        float ytd = yt + 5.7F * S;
        int themeIndex = 0;

        for (Theme theme : themes) {
            if (MathUtil.isHovered(mouseX, mouseY, xtd, ytd, 8 * S, 8 * S) && click.button() == 0) {
                animation14.reset(); preSelectedTheme = selectedTheme; selectedTheme = theme;
                Client.get().guiManager().setGuiTheme(theme); GuiSounds.theme(themeIndex, themes.length);
            }
            xtd += 14 * S; themeIndex++;
        }

        float xPanelMini = x + 6 * S;
        float yPanelMini = y + 6 * S;
        float csgddd = 0;
        for (Category category : Category.values()) { csgddd += 20 * S; }
        float cy = y + h / 2 - csgddd / 2;
        int catIndex = 0;

        for (Category category : Category.values()) {
            if (MathUtil.isHovered(mouseX, mouseY, xPanelMini + (30 * S) / 2 - (16 * S) / 2, cy, 16 * S, 16 * S) && click.button() == 0 && (active != category || searching())) {
                clearSearch();
                if (active != category) { active = category; animCategoryReset.reset(); }
                scrollTarget = 0; GuiSounds.category(catIndex, Category.values().length);
            }
            cy += 20 * S; catIndex++;
        }

        Font draw = Fonts.sf_regular;
        float xModule = x + 6 * S + 36 * S + 5 * S;
        float yModule = y + 6 * S + 30 * S - scrollAnim;

        boolean insidePanel = MathUtil.isHovered(mouseX, mouseY, x + 6 * S + 36 * S, y + 6 * S + 26 * S, 140 * S, h - 12 * S - 26 * S);

        for (Module f : Client.get().moduleManager().values()) {
            float canim1 = f.getAnimation14().getOutput();
            if (canim1 > 0) {
                float descH = descHeight(draw, f.getDesc()) ;
                float moduleH = Math.max(20 * S, 16 * S + descH + 4 * S);

                if (insidePanel && canim1 > 0.5F && MathUtil.isHovered(mouseX, mouseY, xModule, yModule, 130 * S, moduleH)) {
                    String keyName = bindingModule == f ? "..." : (f.getKey() == -1 ? "n/a" : Keyboard.keyName(f.getKey()).replace("NONE", "n/a"));
                    float keyW = draw.getWidth(keyName, 6 * S) + 9 * S;
                    float keyX = xModule + 130 * S - 14 * S - 5 * S - 5 * S - keyW;

                    if (MathUtil.isHovered(mouseX, mouseY, keyX - 2 * S, yModule + 2F * S, keyW + 4 * S, 14 * S) && click.button() == 0) {
                        bindingModule = f; GuiSounds.bindStart(); return true;
                    }
                    if (click.button() == 2) { bindingModule = f; GuiSounds.bindStart(); return true; }
                    if (click.button() == 0) { f.setEnabled(!f.isEnabled()); }
                    if (click.button() == 1) { select = (f == select) ? null : f; settingScrollTarget = 0; settingScrollAnim = 0; GuiSounds.expand(select == f); }
                }
                yModule += (moduleH + 5 * S) * canim1;
            }
        }

        float xSetting = x + 6 * S + 36 * S + 140 * S + 6 * S;
        float ySetting = y + 6 * S + 26 * S;
        float wSetting = w - (6 * S + 36 * S + 6 * S + 140 * S + 6 * S);
        float hSetting = h - 12 * S - 26 * S;

        if (MathUtil.isHovered(mouseX, mouseY, xSetting, ySetting, wSetting, hSetting) && select != null) {
            float xST = xSetting + 10 * S;
            float yST = ySetting + 10 * S - settingScrollAnim;
            float wST = wSetting - 20 * S;

            for (Setting setting : select.getSettings()) {
                if (setting instanceof SliderSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        if (s.getVisible().get() && click.button() == 0 && MathUtil.isHovered(mouseX, mouseY, xST + 3 * S, yST + 11 * S, wST - 6 * S, 13 * S)) {
                            draggingSlider = s; GuiSounds.sliderGrab();
                        }
                        yST += 30 * S * vis;
                    }
                }
                if (setting instanceof ModeSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        float hMode = 15 * S + modeChipsHeight(s, wST - 12 * S) + 4 * S;
                        if (s.getVisible().get() && click.button() == 0) {
                            float chipMaxW = wST - 12 * S; float px = 0, py = 0; int chipIndex = 0;
                            for (String val : s.values) {
                                float tw = draw.getWidth(val, 6 * S) + 8 * S;
                                if (px + tw > chipMaxW && px > 0) { px = 0; py += 12 * S; }
                                if (MathUtil.isHovered(mouseX, mouseY, xST + 6 * S + px, yST + 15 * S + py, tw, 10 * S)) {
                                    if (!val.equals(s.getValue())) GuiSounds.chip(chipIndex, s.values.size()); s.set(val);
                                }
                                px += tw + 3 * S; chipIndex++;
                            }
                        }
                        yST += (hMode + 5 * S) * vis;
                    }
                }
                if (setting instanceof MultiBooleanSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        float hMulti = 15 * S + multiChipsHeight(s, wST - 12 * S) + 4 * S;
                        if (s.getVisible().get() && click.button() == 0) {
                            float chipMaxW = wST - 12 * S; float px = 0, py = 0;
                            for (BooleanSetting b : s.getValues()) {
                                float tw = draw.getWidth(b.getName(), 6 * S) + 8 * S;
                                if (px + tw > chipMaxW && px > 0) { px = 0; py += 12 * S; }
                                if (MathUtil.isHovered(mouseX, mouseY, xST + 6 * S + px, yST + 15 * S + py, tw, 10 * S)) { b.set(!b.getValue()); GuiSounds.chipMulti(b.getValue()); }
                                px += tw + 3 * S;
                            }
                        }
                        yST += (hMulti + 5 * S) * vis;
                    }
                }
                if (setting instanceof BooleanSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        if (s.getVisible().get() && click.button() == 0 && MathUtil.isHovered(mouseX, mouseY, xST, yST, wST, 16 * S)) { s.set(!s.getValue()); GuiSounds.toggle(s.getValue()); }
                        yST += 21 * S * vis;
                    }
                }
                if (setting instanceof ButtonSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        if (s.getVisible().get() && click.button() == 0 && MathUtil.isHovered(mouseX, mouseY, xST, yST, wST, 16 * S)) { s.press(); GuiSounds.button(); }
                        yST += 21 * S * vis;
                    }
                }
                if (setting instanceof BindSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        if (s.getVisible().get() && click.button() == 0) {
                            String keyName = s.get() == -1 ? "n/a" : Keyboard.keyName(s.get());
                            float bw = draw.getWidth(keyName, 6 * S) + 10 * S;
                            if (MathUtil.isHovered(mouseX, mouseY, xST + wST - 6 * S - bw - 2 * S, yST + 1 * S, bw + 4 * S, 14 * S)) { activeBind = s; GuiSounds.bindStart(); }
                        }
                        yST += 21 * S * vis;
                    }
                }
                if (setting instanceof StringSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        if (s.getVisible().get() && click.button() == 0) {
                            String shown = s.getValue().isEmpty() ? "..." : s.getValue();
                            float bw = Math.min(draw.getWidth(shown, 6 * S) + 10 * S, wST * 0.55F);
                            if (MathUtil.isHovered(mouseX, mouseY, xST + wST - 6 * S - bw - 2 * S, yST + 1 * S, bw + 4 * S, 14 * S)) { activeString = s; stringBuffer = s.getValue(); GuiSounds.editStart(); }
                        }
                        yST += 21 * S * vis;
                    }
                }
                if (setting instanceof ColorSetting s) {
                    float vis = visAnim(select, s);
                    if (vis > 0.01F) {
                        if (s.getVisible().get() && click.button() == 0 && MathUtil.isHovered(mouseX, mouseY, xST + wST - 17 * S, yST, 14 * S, 16 * S)) {
                            colorPicker.toggle(s); GuiSounds.picker(s.pickerOpen);
                        }
                        yST += 21 * S * vis;
                    }
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseDragged((float) (deltaX / scaleFix), (float) (deltaY / scaleFix)); }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseReleased(click.button()); }
        if (draggingSlider != null || draggingColor != null) GuiSounds.sliderRelease();
        colorPicker.release();
        draggingSlider = null; draggingColor = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { if (key == 256) editor.saveAndExit(); return true; }

        if (bindingModule != null) {
            boolean reset = key == 256 || key == 261;
            bindingModule.setKey(reset ? -1 : key); bindingModule = null;
            if (reset) GuiSounds.bindReset(); else GuiSounds.bindSet(); return true;
        }

        if (activeBind != null) {
            boolean reset = key == 256 || key == 261;
            activeBind.set(reset ? -1 : key); activeBind = null;
            if (reset) GuiSounds.bindReset(); else GuiSounds.bindSet(); return true;
        }

        if (searchActive) {
            if (key == 256) { if (!searchQuery.isEmpty()) clearSearch(); else searchActive = false; GuiSounds.searchClear(); }
            else if (key == 257 || key == 335) { searchActive = false; GuiSounds.editCommit(); }
            else if (key == 259 && !searchQuery.isEmpty()) { searchQuery = searchQuery.substring(0, searchQuery.length() - 1); searchChanged(); GuiSounds.erase(); }
            return true;
        }

        if (activeString != null) {
            if (key == 257 || key == 335) { activeString.set(stringBuffer); activeString = null; GuiSounds.editCommit(); }
            else if (key == 256) { activeString = null; GuiSounds.editCancel(); }
            else if (key == 259 && !stringBuffer.isEmpty()) { stringBuffer = stringBuffer.substring(0, stringBuffer.length() - 1); GuiSounds.erase(); }
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (searchActive) {
            if (input.isValidChar() && searchQuery.length() < SEARCH_LIMIT) { searchQuery += input.asString(); searchChanged(); GuiSounds.type(); }
            return true;
        }
        if (activeString != null) {
            if (input.isValidChar()) {
                String str = input.asString();
                if (!activeString.isOnlyNumber() || str.matches("[0-9.,-]+")) { stringBuffer += str; GuiSounds.type(); }
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean mouseScrolled(double mouseXRaw, double mouseYRaw, double horizontalAmount, double verticalAmount) {
        float mouseX = (float) (mouseXRaw / scaleFix);
        float mouseY = (float) (mouseYRaw / scaleFix);
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { return editor.mouseScrolled(mouseX, mouseY, verticalAmount); }

        int screenWidth  = (int) (mc.getWindow().getScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getScaledHeight() / scaleFix);

        float w = 420 * S;
        float h = 280 * S;
        float x = screenWidth / 2F - w / 2;
        float y = screenHeight / 2F - h / 2;

        if (MathUtil.isHovered(mouseX, mouseY, x + 6 * S + 36 * S, y + 6 * S + 26 * S, 140 * S, h - 12 * S - 26 * S)) {
            float before = scrollTarget;
            scrollTarget = MathUtil.clamp((float) (scrollTarget - verticalAmount * 25 * S), 0, maxScroll);
            if (scrollTarget != before) GuiSounds.scroll(); return true;
        }

        if (MathUtil.isHovered(mouseX, mouseY, x + 6 * S + 36 * S + 140 * S + 6 * S, y + 6 * S + 26 * S, w - (6 * S + 36 * S + 6 * S + 140 * S + 6 * S), h - 12 * S - 26 * S)) {
            float before = settingScrollTarget;
            settingScrollTarget = MathUtil.clamp((float) (settingScrollTarget - verticalAmount * 25 * S), 0, settingMaxScroll);
            if (settingScrollTarget != before) GuiSounds.scroll(); return true;
        }

        return super.mouseScrolled(mouseXRaw, mouseYRaw, horizontalAmount, verticalAmount);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() {
        OverlayEditor editor = OverlayEditors.active();
        if (editor != null) { editor.saveAndExit(); return false; }
        if (!exit) { glomalAnim.run(0, 0.3F, Easings.SINE_IN); exit = true; GuiSounds.close(); } return false;
    }
}