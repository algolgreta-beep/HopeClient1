package dev.wtfpolar.module.impl.render;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.BlockEntityTickInvoker;
import org.joml.Vector2f;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.mixin.ClientWorldAccessor;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.RenderUtils3D;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(name = "Warden ESP", desc = "Отображает сундуки с таймером типа когда откроется", category = Category.RENDER)
public class WardenESP extends Module {
	private static final Pattern TIME = Pattern.compile("(\\d{2}):(\\d{2})");
	private static final Identifier CHEST_ICON = Identifier.of("client", "pictures/minecraft/chest.png");
	private final List<Tracked> tracked = new ArrayList<>();
	private List<BlockPos> chestCache = List.of();
	private long lastScanAt;

	private final Map<Long, Long> timerCache = new HashMap<>();
	private final List<ArmorStandEntity> standCache = new ArrayList<>();
	private long standCacheAt;

	private static WardenESP INSTANCE;

	public WardenESP() {
		INSTANCE = this;
	}

	public static WardenESP get() {
		return INSTANCE;
	}

	public List<BlockPos> scanChests() {

		if (System.currentTimeMillis() - lastScanAt < 2000 && !chestCache.isEmpty()) return chestCache;
		lastScanAt = System.currentTimeMillis();
		List<BlockPos> result = new ArrayList<>();
		if (mc.world == null) return result;
		for (BlockEntityTickInvoker ticker : ((ClientWorldAccessor) mc.world).getBlockEntityTickers()) {
			BlockPos pos = ticker.getPos();
			if (ticker.isRemoved()) continue;
			if (mc.player != null && pos.getSquaredDistance(mc.player.getBlockPos()) > 16384.0d) continue;
			BlockEntity be = mc.world.getBlockEntity(pos);
			if (be != null && (be.getType() == BlockEntityType.CHEST || be.getType() == BlockEntityType.TRAPPED_CHEST)) {
				result.add(pos);
			}
		}
		chestCache = result;
		return result;
	}

	private void refreshStands() {
		long now = System.currentTimeMillis();
		if (now - standCacheAt < 500 || mc.world == null || mc.player == null) return;
		standCacheAt = now;
		standCache.clear();
		timerCache.clear();
		for (ArmorStandEntity stand : mc.world.getEntitiesByClass(ArmorStandEntity.class, mc.player.getBoundingBox().expand(256), e -> true)) {
			standCache.add(stand);
			Matcher m = TIME.matcher(stand.getName().getString());
			if (!m.find()) continue;
			long ms = ((long) Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2))) * 1000;
			BlockPos sp = stand.getBlockPos();
			timerCache.put((((long) sp.getX()) << 32) | (sp.getZ() & 0xFFFFFFFFL), ms);
		}
	}

	public long getRemainingTime(BlockPos pos) {
		if (mc.world == null || mc.player == null) return -1;
		refreshStands();
		Long ms = timerCache.get((((long) pos.getX()) << 32) | (pos.getZ() & 0xFFFFFFFFL));
		if (ms != null) return ms;
		Tracked t = findTracked(pos);
		return t == null ? -1 : t.remaining();
	}

	private Tracked findTracked(BlockPos pos) {
		for (Tracked t : tracked) if (t.pos.equals(pos)) return t;
		return null;
	}

	@EventHandler
	public void onTick(dev.wtfpolar.manager.event_impl.EventTick event) {
		if (mc.world == null || mc.player == null) return;
		if (!mc.world.getRegistryKey().getValue().toString().equals("minecraft:overworld")) return;
		List<BlockPos> chests = scanChests();
		refreshStands();
		for (ArmorStandEntity stand : standCache) {
			Matcher m = TIME.matcher(stand.getName().getString());
			if (!m.find()) continue;
			long ms = ((long) Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2))) * 1000;
			BlockPos sp = stand.getBlockPos();
			for (BlockPos chest : chests) {
				if (sp.getX() == chest.getX() && sp.getZ() == chest.getZ()) {
					Tracked t = findTracked(chest);
					if (t != null) t.update(ms);
					else tracked.add(new Tracked(chest, ms));
				}
			}
		}
		tracked.removeIf(t -> t.remaining() <= 0);
	}

	@EventHandler
	public void onDisplay(EventDisplay event) {
		if (mc.world == null || mc.player == null) return;
		if (!mc.world.getRegistryKey().getValue().toString().equals("minecraft:overworld")) return;
		Font font = Fonts.sf_medium;
		float fontSize = 6.5f;
		int background = ColorUtil.getColor(11, 11, 13, 170);

		for (BlockPos coord : scanChests()) {
			Tracked info = findTracked(coord);
			if (info == null) continue;
			Vec3d screen3 = Projection.worldSpaceToScreenSpace(new Vec3d(coord.getX() + 0.5, coord.getY() + 1, coord.getZ() + 0.5));
			if (screen3.z <= 0 || screen3.z >= 1) continue;
			Vector2f screen = new Vector2f((float) screen3.x, (float) screen3.y);

			int totalSec = (int) (info.remaining() / 1000);
			String text = String.format(Locale.US, "%02d:%02d", totalSec / 60, totalSec % 60);
			float width = 16.5f + font.getWidth(text, fontSize);
			float x = screen.x - width / 2f;
			float y = screen.y - 6f;

			RenderUtil.Blur.blur(x, y, width, 12f, 1, 3.5f, background);
			RenderUtil.Images.texture(CHEST_ICON, x + 3f, y + 2.5f, 7f, 7f, -1);
			font.draw(text, x + 3f + 8f + 2f, y + (12f - fontSize) / 2f, fontSize, -1);
		}
	}

	@EventHandler
	public void onRender3D(EventRender3D event) {
		if (mc.world == null || mc.player == null) return;
		if (!mc.world.getRegistryKey().getValue().toString().equals("minecraft:overworld")) return;
		Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
		for (BlockPos coord : scanChests()) {
			long remaining = getRemainingTime(coord);
			int color = remaining > 0
					? ColorUtil.getColor(255, 75, 75, 255)
					: ColorUtil.getColor(65, 235, 115, 255);

			double dx = coord.getX() + 0.5 - cam.x, dy = coord.getY() + 0.5 - cam.y, dz = coord.getZ() + 0.5 - cam.z;
			if (dx * dx + dy * dy + dz * dz > 96 * 96) continue;
			double x0 = coord.getX(), y0 = coord.getY(), z0 = coord.getZ();
			double x1 = x0 + 1, y1 = y0 + 1, z1 = z0 + 1;
			Vec3d[] p = {
					new Vec3d(x0, y0, z0), new Vec3d(x1, y0, z0), new Vec3d(x1, y0, z1), new Vec3d(x0, y0, z1),
					new Vec3d(x0, y1, z0), new Vec3d(x1, y1, z0), new Vec3d(x1, y1, z1), new Vec3d(x0, y1, z1)
			};
			int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
			for (int[] e : edges) RenderUtils3D.drawLineNoDepth(p[e[0]], p[e[1]], color, 2.25f);
		}
	}

	private static class Tracked {
		final BlockPos pos;
		long base;
		long setAt;

		Tracked(BlockPos pos, long base) {
			this.pos = pos;
			this.base = base;
			this.setAt = System.currentTimeMillis();
		}

		void update(long ms) {
			if (Math.abs(ms / 1000 - remaining() / 1000) > 5) {
				base = ms;
				setAt = System.currentTimeMillis();
			}
		}

		long remaining() {
			return Math.max(0, base - (System.currentTimeMillis() - setAt));
		}
	}
}
