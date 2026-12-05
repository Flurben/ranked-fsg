package dev.rankedfsg.filter;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Port of 1.16.1 underwater ravine carving (ChunkGenerator.carve, RavineCarver, Carver.carveRegion), reduced to what
 * decides magma: underwater ravines turn 25% of the blocks they carve at y=10 into magma blocks. The path only
 * depends on the seed, never on the blocks it cuts through, so this is exact.
 */
final class RavineSim {
	private static final float[] SINE = new float[65536];
	static {
		for (int i = 0; i < SINE.length; i++) SINE[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0);
	}

	/** Which chunks run the ocean carvers (vanilla reads the biome at the chunk's corner). */
	interface ChunkFilter { boolean test(int chunkX, int chunkZ); }

	private RavineSim() {}

	private static float sin(float f) { return SINE[(int) (f * 10430.378F) & 65535]; }
	private static float cos(float f) { return SINE[(int) (f * 10430.378F + 16384.0F) & 65535]; }
	private static int floor(double d) { int i = (int) d; return d < i ? i - 1 : i; }

	/**
	 * @return the number of y=10 blocks the underwater ravine starting in the origin chunk carves into chunks accepted
	 * by {@code oceanChunk}, or 0 if no underwater ravine starts there.
	 */
	static int magmaLevelBlocks(long worldSeed, int ox, int oz, ChunkFilter oceanChunk) {
		return magmaLevelPositions(worldSeed, ox, oz, oceanChunk).size();
	}

	/** The carved y=10 positions, packed as (x << 32) | (z & 0xFFFFFFFF). */
	static Set<Long> magmaLevelPositions(long worldSeed, int ox, int oz, ChunkFilter oceanChunk) {
		Set<Long> carved = new HashSet<>();
		Random r = new Random(worldSeed); // ChunkRandom.setCarverSeed(worldSeed + carverIndex 0, ox, oz)
		long a = r.nextLong(), b = r.nextLong();
		r.setSeed((long) ox * a ^ (long) oz * b ^ worldSeed);
		if (!(r.nextFloat() <= 0.02F)) return carved; // shouldCarve, probability 0.02

		// RavineCarver.carve
		int n = (4 * 2 - 1) * 16;
		double x = ox * 16 + r.nextInt(16);
		double y = r.nextInt(r.nextInt(40) + 8) + 20;
		double z = oz * 16 + r.nextInt(16);
		float yaw = r.nextFloat() * (float) (Math.PI * 2);
		float pitch = (r.nextFloat() - 0.5F) * 2.0F / 8.0F;
		float width = (r.nextFloat() * 2.0F + r.nextFloat()) * 2.0F;
		int branchCount = n - r.nextInt(n / 4);
		long seed = r.nextLong();

		for (int tx = ox - 8; tx <= ox + 8; tx++) {
			for (int tz = oz - 8; tz <= oz + 8; tz++) {
				if (oceanChunk.test(tx, tz)) carveRavine(seed, tx, tz, x, y, z, width, yaw, pitch, branchCount, carved);
			}
		}
		return carved;
	}

	/** RavineCarver.carveRavine for one target chunk; adds its carved blocks at y=10. */
	private static void carveRavine(long seed, int chunkX, int chunkZ, double x, double y, double z, float width, float yaw, float pitch, int branchCount, Set<Long> carved) {
		Random random = new Random(seed);
		float[] stretch = new float[256];
		float f = 1.0F;
		for (int i = 0; i < 256; ++i) {
			if (i == 0 || random.nextInt(3) == 0) f = 1.0F + random.nextFloat() * random.nextFloat();
			stretch[i] = f * f;
		}
		float g = 0.0F, h = 0.0F;
		for (int j = 0; j < branchCount; ++j) {
			double d = 1.5 + (double) (sin((float) j * (float) Math.PI / (float) branchCount) * width);
			double e = d * 3.0;
			d *= (double) random.nextFloat() * 0.25 + 0.75;
			e *= (double) random.nextFloat() * 0.25 + 0.75;
			float k = cos(pitch), l = sin(pitch);
			x += (double) (cos(yaw) * k);
			y += (double) l;
			z += (double) (sin(yaw) * k);
			pitch *= 0.7F;
			pitch += h * 0.05F;
			yaw += g * 0.05F;
			h *= 0.8F;
			g *= 0.5F;
			h += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
			g += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;
			if (random.nextInt(4) != 0) {
				if (!canCarveBranch(chunkX, chunkZ, x, z, j, branchCount, width)) break;
				carveRegionAtY10(chunkX, chunkZ, x, y, z, d, e, stretch, carved);
			}
		}
	}

	private static boolean canCarveBranch(int chunkX, int chunkZ, double x, double z, int branch, int branchCount, float baseWidth) {
		double f = x - (chunkX * 16 + 8), g = z - (chunkZ * 16 + 8);
		double h = branchCount - branch;
		double i = baseWidth + 2.0F + 16.0F;
		return f * f + g * g - h * h <= i * i;
	}

	/** Carver.carveRegion, keeping only the s == 10 layer (where underwater carvers place magma). */
	private static void carveRegionAtY10(int chunkX, int chunkZ, double x, double y, double z, double yawR, double pitchR, float[] stretch, Set<Long> carved) {
		double cx = chunkX * 16 + 8, cz = chunkZ * 16 + 8;
		if (x < cx - 16.0 - yawR * 2.0 || z < cz - 16.0 - yawR * 2.0 || x > cx + 16.0 + yawR * 2.0 || z > cz + 16.0 + yawR * 2.0) return;
		int i = Math.max(floor(x - yawR) - chunkX * 16 - 1, 0);
		int j = Math.min(floor(x + yawR) - chunkX * 16 + 1, 16);
		int k = Math.max(floor(y - pitchR) - 1, 1);
		int l = Math.min(floor(y + pitchR) + 1, 256 - 8);
		int m = Math.max(floor(z - yawR) - chunkZ * 16 - 1, 0);
		int n = Math.min(floor(z + yawR) - chunkZ * 16 + 1, 16);
		final int s = 10;
		if (!(s <= l && s > k)) return;
		double hh = ((double) s - 0.5 - y) / pitchR;
		for (int o = i; o < j; ++o) {
			double f = ((double) (o + chunkX * 16) + 0.5 - x) / yawR;
			for (int q = m; q < n; ++q) {
				double g = ((double) (q + chunkZ * 16) + 0.5 - z) / yawR;
				if (f * f + g * g >= 1.0) continue;
				// RavineCarver.isPositionExcluded
				if ((f * f + g * g) * (double) stretch[s - 1] + hh * hh / 6.0 < 1.0) {
					carved.add(((long) (chunkX * 16 + o) << 32) ^ ((chunkZ * 16 + q) & 0xFFFFFFFFL));
				}
			}
		}
	}
}
