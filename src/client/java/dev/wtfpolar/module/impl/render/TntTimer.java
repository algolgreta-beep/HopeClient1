package dev.wtfpolar.module.impl.render;

import net.minecraft.entity.TntEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.Locale;

@ModuleInfo(name = "TNT Timer", desc = "Таймер до взрыва динамита и дистанция до него", category = Category.RENDER)
public class TntTimer extends Module {
	private static final double SAFE = 8.0;
	private static final double DANGER = 4.0;

	@EventHandler
	public void onDisplay(EventDisplay event) {
		if (mc.world == null || mc.player == null) return;
		Font font = Fonts.sf_medium;
		float size = 6.5f;
		int bg = ColorUtil.getColor(11, 11, 13, 170);

		for (Entity e : mc.world.getEntities()) {
			int fuse;
			if (e instanceof TntEntity tnt) fuse = tnt.getFuse();
			else if (e instanceof TntMinecartEntity cart && cart.isPrimed()) fuse = cart.getFuseTicks();
			else continue;

			double dist = mc.player.distanceTo(e);
			if (dist > 64) continue;

			Vec3d pos = e.getLerpedPos(1.0f).add(0, e.getHeight() + 0.4, 0);
			Vec3d s = Projection.worldSpaceToScreenSpace(pos);
			if (s.z <= 0 || s.z >= 1) continue;

			int color = dist > SAFE ? ColorUtil.getColor(80, 220, 110, 255)
					: dist > DANGER ? ColorUtil.getColor(240, 200, 60, 255)
					: ColorUtil.getColor(240, 70, 70, 255);

			String time = String.format(Locale.US, "%.1fс", Math.max(0, fuse) / 20.0);
			String meters = String.format(Locale.US, "%.1fм", dist);
			float tw = font.getWidth(time, size);
			float mw = font.getWidth(meters, size);
			float w = 4f + 4f + tw + 5f + mw + 4f;
			float h = 12f;
			float x = (float) s.x - w / 2f;
			float y = (float) s.y - h / 2f;

			RenderUtil.Blur.blur(x, y, w, h, 1, 3.5f, bg);
			RenderUtil.Render2D.rect(x + 3f, y + 4f, 4f, 4f, color, 2f);
			float ty = y + (h - size) / 2f;
			font.draw(time, x + 10f, ty, size, color);
			font.draw(meters, x + 10f + tw + 5f, ty, size, ColorUtil.getColor(200, 200, 205, 255));
		}
	}
}
