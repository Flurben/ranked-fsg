package dev.rankedfsg;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.feature.StructureFeature;

import java.util.Random;

/**
 * One of Ranked's artificial lava pools: vanilla's lava lake shape (LakeFeature), but it always generates. Vanilla
 * gives up next to water, on uneven ground and in village chunks, which left many worlds with fewer than 3 pools.
 */
public final class LavaPool {
	private LavaPool() {}

	/**
	 * Places a pool around the region's centre chunk; returns its origin (the lake's lowest corner). Prefers a spot
	 * clear of water and village buildings, then the one clear of village buildings touching the least water (its walls
	 * then hold the water back).
	 */
	public static BlockPos place(ChunkRegion region, StructureAccessor structures, Random random) {
		int cx = region.getCenterChunkX() << 4, cz = region.getCenterChunkZ() << 4;
		BlockPos clear = null, leastWet = null, any = null;
		int wet = 0, village = 0, leastWater = Integer.MAX_VALUE;
		for (int attempt = 0; attempt < 24 && clear == null; attempt++) {
			// origins from 15 blocks before the chunk to its middle: the lake and the 1-block ring the checks read stay
			// in the 3x3 chunks around this one; farther chunks have no structure references yet (that read throws)
			BlockPos o = origin(region, cx - 15 + random.nextInt(23), cz - 15 + random.nextInt(23));
			if (o == null) continue;
			int water = water(region, o);
			boolean v = inVillage(structures, o);
			if (water == 0 && !v) clear = o;
			if (water > 0) wet++;
			if (v) village++;
			if (!v && water < leastWater) { leastWater = water; leastWet = o; }
			if (any == null) any = o;
		}
		BlockPos origin = clear != null ? clear : leastWet != null ? leastWet : any;
		if (clear == null && Boolean.getBoolean("rankedfsg.audit"))
			RankedFsg.LOG.info("lava pool: no clear spot around chunk {},{} ({} next to water, {} in the village); placed touching {} water", cx >> 4, cz >> 4, wet, village, leastWater);
		if (origin == null) origin = new BlockPos(cx, Math.max(5, region.getTopY(Heightmap.Type.WORLD_SURFACE_WG, cx, cz) - 4), cz);
		build(region, origin, random);
		return origin;
	}

	/** Vanilla's lake origin: down from the surface to the first non-air block, then 4 lower. */
	private static BlockPos origin(ChunkRegion region, int x, int z) {
		BlockPos pos = new BlockPos(x, region.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z), z);
		while (pos.getY() > 5 && region.isAir(pos)) pos = pos.down();
		return pos.getY() <= 4 ? null : pos.down(4);
	}

	/** Water blocks in and around the lake's box. */
	private static int water(ChunkRegion region, BlockPos origin) {
		int n = 0;
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int x = -1; x <= 16; x++) for (int z = -1; z <= 16; z++) for (int y = 0; y < 9; y++) {
			if (region.getFluidState(m.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z)).isIn(FluidTags.WATER)) n++;
		}
		return n;
	}

	private static boolean inVillage(StructureAccessor structures, BlockPos origin) {
		int x0 = origin.getX() - 1, z0 = origin.getZ() - 1, x1 = origin.getX() + 16, z1 = origin.getZ() + 16;
		for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) {
			boolean hit = structures.getStructuresWithChildren(ChunkSectionPos.from(new BlockPos(x, origin.getY(), z)), StructureFeature.VILLAGE)
				.anyMatch(s -> s.getChildren().stream().anyMatch(p -> !street(p) && p.getBoundingBox().intersectsXZ(x0, z0, x1, z1)));
			if (hit) return true;
		}
		return false;
	}

	/** Street pieces' boxes span mostly open ground; a pool may cut a road but not a building. */
	private static boolean street(StructurePiece piece) {
		return piece instanceof PoolStructurePiece && ((PoolStructurePiece) piece).getPoolElement().toString().contains("/streets/");
	}

	/** LakeFeature's lava lake from {@code origin}, without its checks; a lake wall that would leak becomes stone. */
	private static void build(ChunkRegion region, BlockPos origin, Random random) {
		boolean[] lake = new boolean[2048];
		int blobs = random.nextInt(4) + 4;
		for (int b = 0; b < blobs; b++) {
			double d = random.nextDouble() * 6.0 + 3.0, e = random.nextDouble() * 4.0 + 2.0, f = random.nextDouble() * 6.0 + 3.0;
			double g = random.nextDouble() * (16.0 - d - 2.0) + 1.0 + d / 2.0;
			double h = random.nextDouble() * (8.0 - e - 4.0) + 2.0 + e / 2.0;
			double k = random.nextDouble() * (16.0 - f - 2.0) + 1.0 + f / 2.0;
			for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) for (int y = 1; y < 7; y++) {
				double o = (x - g) / (d / 2.0), p = (y - h) / (e / 2.0), q = (z - k) / (f / 2.0);
				if (o * o + p * p + q * q < 1.0) lake[(x * 16 + z) * 8 + y] = true;
			}
		}
		BlockState lava = Blocks.LAVA.getDefaultState(), stone = Blocks.STONE.getDefaultState();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 8; y++) {
			if (lake[(x * 16 + z) * 8 + y]) region.setBlockState(origin.add(x, y, z), y >= 4 ? Blocks.CAVE_AIR.getDefaultState() : lava, 2);
		}
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 8; y++) {
			if (!wall(lake, x, y, z)) continue;
			BlockPos pos = origin.add(x, y, z);
			BlockState state = region.getBlockState(pos);
			boolean solid = state.getMaterial().isSolid();
			// vanilla: stone around lava below the surface, half the time above it; here also wherever lava would leak
			// or water would flow in (only when every spot in the chunk was next to water)
			if ((y < 4 && !solid) || ((y < 4 || random.nextBoolean()) && solid) || state.getMaterial().isLiquid()) region.setBlockState(pos, stone, 2);
		}
	}

	private static boolean wall(boolean[] lake, int x, int y, int z) {
		return !lake[(x * 16 + z) * 8 + y] && (x < 15 && lake[((x + 1) * 16 + z) * 8 + y] || x > 0 && lake[((x - 1) * 16 + z) * 8 + y]
			|| z < 15 && lake[(x * 16 + z + 1) * 8 + y] || z > 0 && lake[(x * 16 + z - 1) * 8 + y]
			|| y < 7 && lake[(x * 16 + z) * 8 + y + 1] || y > 0 && lake[(x * 16 + z) * 8 + y - 1]);
	}
}
