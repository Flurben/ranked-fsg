package dev.rankedfsg;

import dev.rankedfsg.filter.RankedFilter;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.SingleStateFeatureConfig;
import net.minecraft.world.gen.feature.StructureFeature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Ranked's 3 artificial lava pools near a village or desert temple, placed once when a new world is created. Each is a
 * vanilla lava lake: where vanilla won't place one (water, uneven ground, a village) the pool tries the next spot.
 */
public final class LavaPool {
	private static final int TRIES_PER_CHUNK = 4;

	private LavaPool() {}

	public static void placeAll(ServerWorld world) {
		WorldPlans.Plan plan = WorldPlans.get(world.getSeed());
		if (plan == null) return;
		int radius, min, max; // chunks from the structure: ideal ring, and the disk a pool may move within
		if (plan.type == RankedFilter.OverworldType.VILLAGE) { radius = 5; min = 3; max = 8; } // ~village edge, near the blacksmith
		else if (plan.type == RankedFilter.OverworldType.DESERT_TEMPLE) { radius = 3; min = 2; max = 7; }
		else return;
		Random random = new Random(world.getSeed() ^ 0x1A7AL);
		double angle = random.nextDouble() * Math.PI * 2;
		ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
		List<ChunkPos> placed = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			double a = angle + i * Math.PI * 2 / 3;
			double ix = plan.structureChunkX + Math.cos(a) * radius, iz = plan.structureChunkZ + Math.sin(a) * radius;
			List<ChunkPos> candidates = new ArrayList<>();
			for (int x = plan.structureChunkX - max; x <= plan.structureChunkX + max; x++) {
				for (int z = plan.structureChunkZ - max; z <= plan.structureChunkZ + max; z++) {
					double d = Math.hypot(x - plan.structureChunkX, z - plan.structureChunkZ);
					if (d >= min && d <= max) candidates.add(new ChunkPos(x, z));
				}
			}
			// nearest this pool's spot on the ring first; chunks in water biomes last (they would only generate chunks to fail)
			candidates.sort(Comparator.<ChunkPos>comparingInt(c -> wetBiome(generator, c) ? 1 : 0).thenComparingDouble(c -> Math.hypot(c.x - ix, c.z - iz)));
			BlockPos pos = null;
			int tried = 0;
			for (ChunkPos c : candidates) {
				if (placed.stream().anyMatch(p -> Math.abs(p.x - c.x) < 3 && Math.abs(p.z - c.z) < 3)) continue; // keep pools apart
				tried++;
				if ((pos = tryChunk(world, generator, random, c)) != null) { placed.add(c); break; }
			}
			if (Boolean.getBoolean("rankedfsg.audit")) RankedFsg.LOG.info("lava pool {}: {}", i, pos == null ? "no spot within " + max + " chunks"
				: "placed at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " after " + tried + " chunks, "
				+ Math.round(Math.hypot((pos.getX() >> 4) - plan.structureChunkX, (pos.getZ() >> 4) - plan.structureChunkZ)) + " chunks from the structure");
		}
	}

	private static BlockPos tryChunk(ServerWorld world, ChunkGenerator generator, Random random, ChunkPos c) {
		for (int t = 0; t < TRIES_PER_CHUNK; t++) {
			int x = c.getStartX() + random.nextInt(16), z = c.getStartZ() + random.nextInt(16);
			BlockPos pos = new BlockPos(x, top(world, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			if (blocked(world, pos)) continue;
			if (Feature.LAKE.generate(world, world.getStructureAccessor(), generator, random, pos,
				new SingleStateFeatureConfig(Blocks.LAVA.getDefaultState()))) return pos;
		}
		return null;
	}

	/**
	 * The world already exists, unlike for vanilla lakes: skip spots that would cut into a tree (it would float) or a
	 * village piece (vanilla only checks the lake's corner).
	 */
	private static boolean blocked(ServerWorld world, BlockPos pos) {
		for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
			int x = pos.getX() + dx, z = pos.getZ() + dz;
			BlockPos top = new BlockPos(x, top(world, Heightmap.Type.MOTION_BLOCKING, x, z) - 1, z);
			if (world.getBlockState(top).isIn(BlockTags.LOGS) || world.getBlockState(top).isIn(BlockTags.LEAVES)) return true;
		}
		int x0 = pos.getX(), z0 = pos.getZ(), x1 = x0 + 15, z1 = z0 + 15;
		for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) {
			if (world.getStructureAccessor().getStructuresWithChildren(ChunkSectionPos.from(new BlockPos(x, pos.getY(), z)), StructureFeature.VILLAGE)
				.anyMatch(s -> s.getChildren().stream().anyMatch(p -> p.getBoundingBox().intersectsXZ(x0 - 1, z0 - 1, x1 + 1, z1 + 1)))) return true;
		}
		return false;
	}

	/** World.getTopY reads 0 from a chunk that isn't loaded; getChunk loads (or generates) it first. */
	private static int top(ServerWorld world, Heightmap.Type type, int x, int z) {
		return world.getChunk(x >> 4, z >> 4).sampleHeightmap(type, x & 15, z & 15) + 1;
	}

	private static boolean wetBiome(ChunkGenerator generator, ChunkPos c) {
		for (int dx = 0; dx < 16; dx += 4) for (int dz = 0; dz < 16; dz += 4) {
			Biome.Category cat = generator.getBiomeSource().getBiomeForNoiseGen((c.getStartX() + dx) >> 2, 0, (c.getStartZ() + dz) >> 2).getCategory();
			if (cat == Biome.Category.RIVER || cat == Biome.Category.OCEAN || cat == Biome.Category.BEACH || cat == Biome.Category.SWAMP) return true;
		}
		return false;
	}
}
