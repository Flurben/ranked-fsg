package dev.rankedfsg.layout;

import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * Ranked's "open terrain check" between two Nether points. Ranked does not publish its thresholds; this one is ours:
 * walking the straight line in 2-block steps, a step is open if a 2-tall air gap exists within 12 blocks of the line's
 * height. The path passes when 50% of steps are open and no solid stretch is longer than 32 blocks (calibrated so
 * ordinary Nether passes and walls of 44+ blocks fail; Ranked's own numbers are unpublished).
 */
final class OpenTerrain {
	static final int VERTICAL_SLACK = 12, MAX_SOLID_RUN = 32;
	static final double MIN_OPEN = 0.5;
	/** Measured values of the last check on this thread, for the log. */
	static final ThreadLocal<String> LAST = new ThreadLocal<>();

	private OpenTerrain() {}

	static boolean open(ServerWorld world, double[] from, double[] to) {
		double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
		int steps = Math.max(1, (int) (Math.sqrt(dx * dx + dz * dz) / 2));
		// terrain + carvers is all this needs; load every chunk on the line at once
		java.util.LinkedHashSet<net.minecraft.util.math.ChunkPos> needed = new java.util.LinkedHashSet<>();
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			needed.add(new net.minecraft.util.math.ChunkPos((int) Math.floor(from[0] + dx * t) >> 4, (int) Math.floor(from[2] + dz * t) >> 4));
		}
		Map<Long, Chunk> chunks = new HashMap<>();
		for (Chunk c : Probe.load(world, new java.util.ArrayList<>(needed), ChunkStatus.LIQUID_CARVERS)) chunks.put(c.getPos().toLong(), c);
		int open = 0, run = 0, maxRun = 0;
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			int x = (int) Math.floor(from[0] + dx * t), y = (int) Math.round(from[1] + dy * t), z = (int) Math.floor(from[2] + dz * t);
			Chunk c = chunks.get(net.minecraft.util.math.ChunkPos.toLong(x >> 4, z >> 4));
			boolean ok = false;
			for (int off = 0; off <= VERTICAL_SLACK && !ok; off++) {
				ok = air(c, m, x, y + off, z) || air(c, m, x, y - off, z);
			}
			if (ok) { open++; run = 0; } else { run++; maxRun = Math.max(maxRun, run); }
		}
		LAST.set(String.format("%.0f%% open, longest solid stretch %d blocks", 100.0 * open / (steps + 1), maxRun * 2));
		return open >= MIN_OPEN * (steps + 1) && maxRun * 2 <= MAX_SOLID_RUN;
	}

	private static boolean air(Chunk c, BlockPos.Mutable m, int x, int y, int z) {
		if (y < 1 || y > 126) return false;
		BlockState a = c.getBlockState(m.set(x, y, z)), b = c.getBlockState(m.set(x, y + 1, z));
		return a.isAir() && b.isAir();
	}
}
