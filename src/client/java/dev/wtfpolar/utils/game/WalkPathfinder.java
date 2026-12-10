package dev.wtfpolar.utils.game;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class WalkPathfinder {
	private static final int MAX_NODES = 20000;
	private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

	private WalkPathfinder() {}

	public static List<BlockPos> find(BlockPos from, BlockPos to) {
		return find(from, to, true);
	}

	public static List<BlockPos> find(BlockPos from, BlockPos to, boolean allowStepUp) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) return List.of();

		record Node(BlockPos pos, double g, double f) {}
		PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::f));
		Map<BlockPos, Double> gScore = new HashMap<>();
		Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
		Set<BlockPos> closed = new HashSet<>();

		open.add(new Node(from, 0, heuristic(from, to)));
		gScore.put(from, 0.0);

		int iterations = 0;
		while (!open.isEmpty() && iterations++ < MAX_NODES) {
			Node current = open.poll();
			if (closed.contains(current.pos)) continue;
			closed.add(current.pos);

			if (current.pos.getSquaredDistance(to) <= 2.25 || Math.abs(current.pos.getX() - to.getX()) + Math.abs(current.pos.getZ() - to.getZ()) <= 1) {
				return buildPath(cameFrom, current.pos);
			}

			for (int[] d : DIRS) {
				BlockPos next = step(mc, current.pos, d[0], d[1], allowStepUp);
				if (next == null || closed.contains(next)) continue;
				double cost = current.g + (d[0] != 0 && d[1] != 0 ? 1.41 : 1.0) + Math.abs(next.getY() - current.pos.getY()) * 0.5;
				if (cost < gScore.getOrDefault(next, Double.MAX_VALUE)) {
					gScore.put(next, cost);
					cameFrom.put(next, current.pos);
					open.add(new Node(next, cost, cost + heuristic(next, to)));
				}
			}
		}
		return List.of();
	}

	private static BlockPos step(MinecraftClient mc, BlockPos pos, int dx, int dz, boolean allowStepUp) {

		if (dx != 0 && dz != 0
				&& (!passable(mc, pos.add(dx, 0, 0)) || !passable(mc, pos.add(0, 0, dz))
				|| !passable(mc, pos.add(dx, 1, 0)) || !passable(mc, pos.add(0, 1, dz)))) {
			return null;
		}
		BlockPos flat = pos.add(dx, 0, dz);
		if (walkable(mc, flat)) return flat;

		if (allowStepUp) {
			BlockPos up = pos.add(dx, 1, dz);
			if (walkable(mc, up) && walkable(mc, pos.up()) && headFree(mc, pos.up().up())) return up;
		}

		for (int i = 1; i <= 3; i++) {
			BlockPos down = pos.add(dx, -i, dz);
			if (walkable(mc, down) && headFree(mc, pos.add(dx, 0, dz)) ) return down;
			if (!headFree(mc, pos.add(dx, -(i - 1), dz))) break;
		}
		return null;
	}

	private static boolean walkable(MinecraftClient mc, BlockPos pos) {
		return passable(mc, pos) && passable(mc, pos.up()) && solid(mc, pos.down());
	}

	private static boolean passable(MinecraftClient mc, BlockPos pos) {
		var state = mc.world.getBlockState(pos);
		return state.isAir() || state.getCollisionShape(mc.world, pos).isEmpty();
	}

	private static boolean solid(MinecraftClient mc, BlockPos pos) {
		var state = mc.world.getBlockState(pos);
		return !state.isAir() && !state.getCollisionShape(mc.world, pos).isEmpty();
	}

	private static boolean headFree(MinecraftClient mc, BlockPos pos) {
		return passable(mc, pos);
	}

	private static double heuristic(BlockPos a, BlockPos b) {
		return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
	}

	private static List<BlockPos> buildPath(Map<BlockPos, BlockPos> cameFrom, BlockPos end) {
		List<BlockPos> path = new ArrayList<>();
		BlockPos cur = end;
		while (cur != null) {
			path.add(0, cur);
			cur = cameFrom.get(cur);
		}
		return smooth(path);
	}

	private static List<BlockPos> smooth(List<BlockPos> path) {
		if (path.size() <= 2) return path;
		List<BlockPos> out = new ArrayList<>();
		int i = 0;
		while (i < path.size() - 1) {
			int j = path.size() - 1;
			while (j > i + 1 && !clearLine(path.get(i), path.get(j))) j--;
			out.add(path.get(i));
			i = j;
		}
		out.add(path.get(path.size() - 1));
		return out;
	}

	private static boolean clearLine(BlockPos a, BlockPos b) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) return false;
		int steps = Math.max(1, (int) (Math.sqrt(a.getSquaredDistance(b)) * 3));
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			int x = (int) Math.round(a.getX() + (b.getX() - a.getX()) * t);
			int y = (int) Math.round(a.getY() + (b.getY() - a.getY()) * t);
			int z = (int) Math.round(a.getZ() + (b.getZ() - a.getZ()) * t);
			BlockPos p = new BlockPos(x, y, z);
			if (!mc.world.getBlockState(p).isAir() || !mc.world.getBlockState(p.up()).isAir()) return false;
		}
		return true;
	}
}
