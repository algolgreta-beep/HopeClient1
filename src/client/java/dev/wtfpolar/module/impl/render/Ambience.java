package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.events.orbit.EventPriority;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.FogBlurPipeline;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.ShaderSkyRenderer;

import java.awt.Color;

@ModuleInfo(name = "Ambience", desc = "Атмосфера: небо, цветокоррекция, туман", category = Category.RENDER)
public class Ambience extends Module {

	private static Ambience instance;

	public Ambience() {
		instance = this;
	}

	public static Ambience get() {
		return instance;
	}

	public final ModeSetting skyMode = new ModeSetting(this, "Небо", "Выкл", "Галактика", "Закат", "Nebula", "Aurora", "Night", "Snow", "Sky", "Star", "Glow", "Singularity", "Prism", "Lightning", "Картинки");
	public final SliderSetting skyIntensity = new SliderSetting(this, "Интенсивность", 1.0f, 0.1f, 1.0f, 0.05f).setVisible(() -> !skyMode.getValue().equals("Выкл"));
	public final SliderSetting skySpeed = new SliderSetting(this, "Скорость", 1.0f, 0.1f, 3.0f, 0.1f).setVisible(() -> !skyMode.getValue().equals("Выкл"));
	public final SliderSetting skyScale = new SliderSetting(this, "Масштаб", 1.1f, 0.45f, 3.0f, 0.05f).setVisible(() -> !skyMode.getValue().equals("Выкл"));
	public final SliderSetting skyStars = new SliderSetting(this, "Звёзды", 0.75f, 0.0f, 1.0f, 0.05f).setVisible(() -> !skyMode.getValue().equals("Выкл"));
	public final SliderSetting skyImageSize = new SliderSetting(this, "Размер картинок", 1.0f, 0.4f, 2.5f, 0.05f).setVisible(() -> skyMode.getValue().equals("Картинки"));
	public final SliderSetting skyImageMelt = new SliderSetting(this, "Плавление", 0.6f, 0.0f, 1.0f, 0.05f).setVisible(() -> skyMode.getValue().equals("Картинки"));
	public final ModeSetting skyColorType = new ModeSetting(this, "Тип цвета", "Свой", "Клиент").setVisible(() -> !skyMode.getValue().equals("Выкл"));
	public final ColorSetting skyColor1 = new ColorSetting(this, "Цвет неба 1", 0xFF79E6FF).setVisible(() -> !skyMode.getValue().equals("Выкл") && skyColorType.getValue().equals("Свой"));
	public final ColorSetting skyColor2 = new ColorSetting(this, "Цвет неба 2", 0xFFFF7AE6).setVisible(() -> !skyMode.getValue().equals("Выкл") && skyColorType.getValue().equals("Свой"));
	public final BooleanSetting vanillaSky = new BooleanSetting(this, "Ванильное небо", false).setVisible(() -> !skyMode.getValue().equals("Выкл"));

	public final ModeSetting gradeOn = new ModeSetting(this, "Цветокоррекция", "Выкл", "Вкл");
	public final ColorSetting tintColor = new ColorSetting(this, "Оттенок", new Color(80, 130, 255).getRGB()).setVisible(() -> gradeOn.getValue().equals("Вкл"));
	public final SliderSetting gradeIntensity = new SliderSetting(this, "Сила тинта", 0.25f, 0.02f, 0.70f, 0.01f).setVisible(() -> gradeOn.getValue().equals("Вкл"));
	public final SliderSetting brightness = new SliderSetting(this, "Яркость", 0.00f, -0.40f, 0.40f, 0.01f).setVisible(() -> gradeOn.getValue().equals("Вкл"));
	public final BooleanSetting vignetteOn = new BooleanSetting(this, "Виньетка", false).setVisible(() -> gradeOn.getValue().equals("Вкл"));
	public final SliderSetting vignetteStr = new SliderSetting(this, "Сила виньетки", 0.45f, 0.10f, 0.85f, 0.05f).setVisible(() -> gradeOn.getValue().equals("Вкл") && vignetteOn.getValue());

	public final ModeSetting fogOn = new ModeSetting(this, "Туман", "Выкл", "Вкл");
	public final SliderSetting fogDistance = new SliderSetting(this, "Дистанция тумана", 0.05f, 0.001f, 0.5f, 0.001f).setVisible(() -> fogOn.getValue().equals("Вкл"));
	public final SliderSetting fogSaturation = new SliderSetting(this, "Насыщенность", 0.5f, 0.05f, 0.95f, 0.05f).setVisible(() -> fogOn.getValue().equals("Вкл"));
	public final BooleanSetting fogClientColor = new BooleanSetting(this, "Цвет клиента", false).setVisible(() -> fogOn.getValue().equals("Вкл"));

	public final BooleanSetting wetWorld = new BooleanSetting(this, "Мокрый мир", false);
	public final SliderSetting wetReflection = new SliderSetting(this, "Сила отражений", 70.0f, 0.0f, 100.0f, 5.0f).setVisible(() -> wetWorld.getValue());
	public final SliderSetting wetAmount = new SliderSetting(this, "Влажность", 60.0f, 0.0f, 100.0f, 5.0f).setVisible(() -> wetWorld.getValue());
	public final ModeSetting wetQuality = new ModeSetting(this, "Качество отражений", "Среднее", "Низкое", "Высокое").setVisible(() -> wetWorld.getValue());

	public float getWetSteps() {
		String q = wetQuality.getValue();
		if (q.equals("Низкое")) return 14.0f;
		if (q.equals("Высокое")) return 40.0f;
		return 24.0f;
	}

	@Override
	protected void onEnable() {
		applySky();
	}

	@Override
	protected void onDisable() {
		ShaderSkyRenderer.getInstance().setEnabled(false);
		dev.wtfpolar.utils.render.SkyImagesRenderer.getInstance().close();
	}

	@EventHandler
	public void onWorldLoad(WorldLoadEvent event) {
		if (isEnabled()) applySky();
	}

	private void applySky() {
		ShaderSkyRenderer renderer = ShaderSkyRenderer.getInstance();
		renderer.invalidate();
		renderer.setEnabled(!skyMode.getValue().equals("Выкл"));
	}

	@EventHandler
	public void onTick(dev.wtfpolar.manager.event_impl.EventTick event) {
		ShaderSkyRenderer renderer = ShaderSkyRenderer.getInstance();
		boolean should = isEnabled() && !skyMode.getValue().equals("Выкл");
		if (renderer.isEnabled() != should) {
			renderer.invalidate();
			renderer.setEnabled(should);
		}
	}

	public static int getSkyColor1() {
		Ambience a = get();
		if (a == null) return 0xFF79E6FF;
		if (a.skyColorType.getValue().equals("Клиент")) return ColorUtil.getClientColor1(1);
		return a.skyColor1.getValue();
	}

	public static int getSkyColor2() {
		Ambience a = get();
		if (a == null) return 0xFFFF7AE6;
		if (a.skyColorType.getValue().equals("Клиент")) return ColorUtil.multDark(ColorUtil.getClientColor1(1), 0.25f);
		return a.skyColor2.getValue();
	}

	@EventHandler(priority = EventPriority.HIGHEST)
	public void onRender3D(EventRender3D e) {
		if (mc.player == null || mc.world == null) return;

		if (fogOn.getValue().equals("Вкл")) {
			int color1 = ColorUtil.getClientColor1(1);
			int color2 = ColorUtil.getClientColor1(1);
			int color3 = ColorUtil.getClientColor1(270);
			int color4 = ColorUtil.getClientColor1(270);
			FogBlurPipeline.draw(
					fogDistance.getValue(),
					Math.max(0.0f, Math.min(1.0f, 1.0f - fogSaturation.getValue())),
					fogClientColor.getValue(),
					color1, color2, color3, color4
			);
		}

		if (gradeOn.getValue().equals("Вкл")) {
			float w = mc.getWindow().getFramebufferWidth() / 2.0f;
			float h = mc.getWindow().getFramebufferHeight() / 2.0f;

			int c = tintColor.getValue();
			int cr = (c >> 16) & 0xFF;
			int cg = (c >> 8) & 0xFF;
			int cb = c & 0xFF;

			RenderUtil.Render2D.rect(0, 0, w, h, ColorUtil.getColor(cr, cg, cb, clamp255(gradeIntensity.getValue() * 255f)));

			float bright = brightness.getValue();
			if (bright < -0.005f) {
				RenderUtil.Render2D.rect(0, 0, w, h, ColorUtil.getColor(0, 0, 0, clamp255(-bright * 255f)));
			} else if (bright > 0.005f) {
				RenderUtil.Render2D.rect(0, 0, w, h, ColorUtil.getColor(255, 255, 255, clamp255(bright * 255f)));
			}

			if (vignetteOn.getValue()) drawVignette(w, h, vignetteStr.getValue());
		}
	}

	private void drawVignette(float w, float h, float strength) {
		int vs = clamp255(strength * 255f);
		int dark = ColorUtil.getColor(0, 0, 0, vs);
		int clear = ColorUtil.getColor(0, 0, 0, 0);

		float ew = w * 0.52f;
		float eh = h * 0.52f;

		RenderUtil.Render2D.gradientRect(0, 0, w, eh, new int[]{dark, dark, clear, clear}, 0f);
		RenderUtil.Render2D.gradientRect(0, h - eh, w, eh, new int[]{clear, clear, dark, dark}, 0f);
		RenderUtil.Render2D.gradientRect(0, 0, ew, h, new int[]{dark, clear, clear, dark}, 0f);
		RenderUtil.Render2D.gradientRect(w - ew, 0, ew, h, new int[]{clear, dark, dark, clear}, 0f);
	}

	private static int clamp255(float v) {
		return (int) Math.max(0, Math.min(255, v));
	}
}
