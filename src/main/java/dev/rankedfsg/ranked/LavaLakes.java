package dev.rankedfsg.ranked;

import dev.rankedfsg.RankedFsg;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.Material;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkRandom;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.SingleStateFeatureConfig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Ranked's artificial lava pools ("Generate Artificial Lava Pools", on by default). Every village, desert temple and
 * jungle temple generated inside the 500-block spawn square while the world is being set up gets its own set of
 * vanilla lava lakes, placed at the end of world setup: one per direction (north, south, west, east, shuffled per
 * structure), at a seeded distance and offset, moving chunk by chunk along and across that direction until a lake
 * fits (not in an ocean, not 10+ blocks above the structure, on flat enough ground, at least 40 blocks from the
 * structure's other pools, at most 300 blocks out).
 */
public final class LavaLakes {
	/** The lake feature treats these two configs as Ranked pools (see the LakeFeature mixin). */
	public static final SingleStateFeatureConfig LAVA = new SingleStateFeatureConfig(Blocks.LAVA.getDefaultState());
	/** Jungle temple pools: also set leaves next to the pool on fire. */
	public static final SingleStateFeatureConfig LAVA_FIRE = new SingleStateFeatureConfig(Blocks.LAVA.getDefaultState());
	/** Per lake-feature call (see the LakeFeature mixin): lava blocks placed, and whether leaves were set on fire. */
	public static final ThreadLocal<int[]> LAVA_PLACED = ThreadLocal.withInitial(() -> new int[1]);
	public static final ThreadLocal<boolean[]> FIRE_SET = ThreadLocal.withInitial(() -> new boolean[1]);
	private static final List<Vec3i> DIRECTIONS = Arrays.asList(new Vec3i(0, 0, -1), new Vec3i(0, 0, 1), new Vec3i(-1, 0, 0), new Vec3i(1, 0, 0));

	private LavaLakes() {}

	public static boolean isRanked(SingleStateFeatureConfig config) {
		return config == LAVA || config == LAVA_FIRE;
	}

	public static Lake village(BlockPos startPos, long seed) {
		return new Lake(startPos, 80, 20, 3, seed, false);
	}

	public static Lake desertTemple(BlockPos center, long seed) {
		return new Lake(center, 64, 16, 3, seed, false);
	}

	public static Lake jungleTemple(BlockPos center, long seed) {
		return new Lake(center, 40, 10, 4, seed, true);
	}

	/** Queues a structure's pools; like Ranked, only during world setup (or while none are queued). */
	public static void register(ServerWorld world, Lake lake) {
		RankedWorld state = RankedWorld.of(world);
		if (state.lakes.isEmpty() || world.getPlayers().isEmpty()) state.lakes.add(lake);
	}

	/** End of world setup: place every queued structure's pools, then redo any pool that ended up without lava. */
	public static void generateAll(ServerWorld world) {
		List<Lake> lakes = RankedWorld.of(world).lakes;
		for (Lake lake : lakes) {
			int placed = lake.generate(world);
			if (Boolean.getBoolean("rankedfsg.audit")) RankedFsg.LOG.info("artificial lava pools around {}: {} of {} placed at {}", lake.center, placed, lake.count, lake.placed);
		}
		for (Lake lake : lakes) lake.confirm(world);
	}

	/** The probe: queued pools of the structure nearest this block, after placing all queued pools (-1 if none queued). */
	public static int placedNear(ServerWorld world, BlockPos structure) {
		// in a real world each structure is inside the loaded spawn area; unloaded, its height would read as 0
		for (Lake lake : RankedWorld.of(world).lakes) world.getChunk(lake.center);
		generateAll(world);
		Lake nearest = null;
		for (Lake lake : RankedWorld.of(world).lakes) {
			if (nearest == null || lake.centerFlat.getSquaredDistance(structure.getX(), 0, structure.getZ(), false)
				< nearest.centerFlat.getSquaredDistance(structure.getX(), 0, structure.getZ(), false)) nearest = lake;
		}
		return nearest == null ? -1 : nearest.placed.size();
	}

	public static final class Lake {
		final BlockPos center, centerFlat;
		final int range, radius, count;
		final boolean fire;
		final long populationSeed;
		final List<Vec3i> directions;
		final List<BlockPos> placed = new ArrayList<>();

		Lake(BlockPos center, int range, int radius, int count, long seed, boolean fire) {
			this.center = center;
			this.centerFlat = new BlockPos(center.getX(), 0, center.getZ());
			this.range = range;
			this.radius = radius;
			this.count = count;
			this.fire = fire;
			ChunkRandom random = new ChunkRandom();
			this.populationSeed = random.setPopulationSeed(seed, center.getX(), center.getZ());
			this.directions = new ArrayList<>(DIRECTIONS);
			Collections.shuffle(this.directions, random);
		}

		public List<BlockPos> placed() {
			return placed;
		}

		/** @return how many pools are placed */
		public int generate(ServerWorld world) {
			Integer centerY = null;
			while (placed.size() < count && !directions.isEmpty()) {
				Vec3i direction = directions.get(0);
				ChunkRandom random = new ChunkRandom();
				random.setDecoratorSeed(populationSeed, DIRECTIONS.indexOf(direction), 30);
				int distance = range + random.nextInt(radius);
				int offset = random.nextInt(range * 2) - range;
				boolean alongZ = direction.getZ() != 0; // walking north/south: the chunk steps go across, in x
				BlockPos start = center.add(distance * direction.getX() + offset * direction.getZ(), 100, distance * direction.getZ() + offset * direction.getX());
				int chunkStep = 0, sideStep = 0;
				boolean[] open = {true, true}; // per side of the chunk steps: still within 300 blocks
				while (true) {
					int side = chunkStep <= 0 ? 0 : 1;
					BlockPos target = start.add((alongZ ? chunkStep : sideStep) * 16, 0, (alongZ ? sideStep : chunkStep) * 16);
					BlockPos flat = new BlockPos(target.getX(), 0, target.getZ());
					if (open[side] && !centerFlat.isWithinDistance(flat, 300.0)) open[side] = false;
					boolean tryHere = open[side];
					if (tryHere) {
						for (BlockPos p : placed) {
							if (p.isWithinDistance(flat, 40.0)) {
								tryHere = false;
								break;
							}
						}
					}
					if (tryHere) {
						int poolY = safeY(world, target.getX(), target.getZ());
						int poolMaxY = 0;
						for (int i = 1; i < 16; i++) poolMaxY = Math.max(poolMaxY, safeY(world, target.getX() + i, target.getZ() + i));
						if (centerY == null) centerY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
						ChunkRandom lakeRandom = new ChunkRandom();
						lakeRandom.setPopulationSeed(populationSeed, target.getX(), target.getZ());
						if (world.getBiome(target).getCategory() == Biome.Category.OCEAN) {
							open[side] = false;
						} else if ((centerY > poolY || poolY - centerY < 10) && poolMaxY - poolY <= 6
							&& Feature.LAKE.generate(world, world.getStructureAccessor(), world.getChunkManager().getChunkGenerator(), lakeRandom, target, fire ? LAVA_FIRE : LAVA)) {
							placed.add(flat);
							directions.remove(0);
							break;
						}
					}
					if (chunkStep > 0) {
						if (chunkStep > 16) {
							directions.remove(0);
							break;
						}
						chunkStep = -chunkStep;
					} else if (chunkStep < -4) {
						if (sideStep == 0) sideStep = -1;
						else if (sideStep == -1) sideStep = 1;
						else chunkStep = -chunkStep + 1;
					} else {
						chunkStep = -chunkStep + 1;
					}
				}
			}
			return placed.size();
		}

		/** Ranked's re-check: a placed pool with no lava in its top 9 layers is generated again from Y100 down. */
		void confirm(ServerWorld world) {
			for (BlockPos flat : placed) {
				int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, flat.getX(), flat.getZ());
				boolean lava = false;
				for (int x = 0; x < 16 && !lava; x++) {
					for (int y = -8; y <= 0 && !lava; y++) {
						for (int z = 0; z < 16 && !lava; z++) lava = world.getBlockState(flat.add(x, top + y, z)).isOf(Blocks.LAVA);
					}
				}
				if (lava) continue;
				ChunkRandom lakeRandom = new ChunkRandom();
				lakeRandom.setPopulationSeed(populationSeed, flat.getX(), flat.getZ());
				Feature.LAKE.generate(world, world.getStructureAccessor(), world.getChunkManager().getChunkGenerator(), lakeRandom, flat.up(100), fire ? LAVA_FIRE : LAVA);
			}
		}

		/** Highest block that blocks movement and isn't leaves or wood (-1 if none). */
		private static int safeY(ServerWorld world, int x, int z) {
			int y = world.getDimensionHeight();
			for (; y >= 0; y--) {
				BlockState state = world.getBlockState(new BlockPos(x, y, z));
				if (state.getMaterial().blocksMovement() && !(state.getBlock() instanceof LeavesBlock) && state.getMaterial() != Material.WOOD) break;
			}
			return y;
		}
	}
}
