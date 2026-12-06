package dev.rankedfsg;

import dev.rankedfsg.filter.RankedFilter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the filter chose for a world (structure and spawn), keyed by overworld seed. Worldgen threads read it to place
 * Ranked's artificial lava pools and to keep block-entity structures away from spawn. Saved with the world so chunks
 * generated after a reload follow the same plan.
 */
public final class WorldPlans {
	/** Ranked's "Remove Block Entities From Spawn" (dungeons, ocean ruins, mineshafts); radius is our choice. */
	public static final int SPAWN_CLEAR_CHUNKS = 10;

	public static final class Plan {
		public final RankedFilter.OverworldType type;
		public final int structureChunkX, structureChunkZ, spawnX, spawnZ, bastionChunkX, bastionChunkZ, fortressChunkX, fortressChunkZ;

		Plan(RankedFilter.OverworldType type, int sx, int sz, int spawnX, int spawnZ, int bx, int bz, int fx, int fz) {
			this.type = type; this.structureChunkX = sx; this.structureChunkZ = sz; this.spawnX = spawnX; this.spawnZ = spawnZ;
			this.bastionChunkX = bx; this.bastionChunkZ = bz; this.fortressChunkX = fx; this.fortressChunkZ = fz;
		}

		public boolean nearSpawn(int chunkX, int chunkZ) {
			int dx = chunkX - (spawnX >> 4), dz = chunkZ - (spawnZ >> 4);
			return dx * dx + dz * dz <= SPAWN_CLEAR_CHUNKS * SPAWN_CLEAR_CHUNKS;
		}
	}

	private static final Map<Long, Plan> PLANS = new ConcurrentHashMap<>();
	private static final Map<Long, RankedFilter.Result> RESULTS = new ConcurrentHashMap<>();

	/** The filter result behind a world seed this session (null after a reload); used to reroll one half. */
	public static RankedFilter.Result result(long seed) {
		return RESULTS.get(seed);
	}

	private WorldPlans() {}

	public static void register(RankedFilter.Result r) {
		PLANS.put(r.seed, new Plan(r.type, r.overworldStructure.getX(), r.overworldStructure.getZ(), r.spawn.getX(), r.spawn.getZ(),
			r.bastion.getX(), r.bastion.getZ(), r.fortress.getX(), r.fortress.getZ()));
		NetherSeeds.register(r.seed, r.netherSeed);
		RESULTS.put(r.seed, r);
	}

	/** @return the plan for a world seed, or null for worlds this mod did not filter. */
	public static Plan get(long seed) {
		return PLANS.get(seed);
	}

	/** Server start: save a fresh world's plan, or load a saved world's plan back. */
	public static void sync(ServerWorld overworld) {
		long seed = overworld.getSeed();
		Saved saved = overworld.getPersistentStateManager().getOrCreate(Saved::new, "ranked_fsg_world");
		Plan plan = PLANS.get(seed);
		if (plan != null && saved.plan == null) {
			saved.plan = plan;
			saved.markDirty();
		} else if (saved.plan != null) {
			PLANS.put(seed, saved.plan);
		}
	}

	static final class Saved extends PersistentState {
		Plan plan;

		Saved() { super("ranked_fsg_world"); }

		@Override
		public void fromTag(CompoundTag tag) {
			if (!tag.contains("type")) return;
			plan = new Plan(RankedFilter.OverworldType.valueOf(tag.getString("type")), tag.getInt("structureChunkX"),
				tag.getInt("structureChunkZ"), tag.getInt("spawnX"), tag.getInt("spawnZ"), tag.getInt("bastionChunkX"),
				tag.getInt("bastionChunkZ"), tag.getInt("fortressChunkX"), tag.getInt("fortressChunkZ"));
		}

		@Override
		public CompoundTag toTag(CompoundTag tag) {
			if (plan != null) {
				tag.putString("type", plan.type.name());
				tag.putInt("structureChunkX", plan.structureChunkX);
				tag.putInt("structureChunkZ", plan.structureChunkZ);
				tag.putInt("spawnX", plan.spawnX);
				tag.putInt("spawnZ", plan.spawnZ);
				tag.putInt("bastionChunkX", plan.bastionChunkX);
				tag.putInt("bastionChunkZ", plan.bastionChunkZ);
				tag.putInt("fortressChunkX", plan.fortressChunkX);
				tag.putInt("fortressChunkZ", plan.fortressChunkZ);
			}
			return tag;
		}
	}

	private static final Map<Long, ChunkPos[]> POOL_CHUNKS = new ConcurrentHashMap<>();

	/**
	 * Chunks that get one of Ranked's 3 artificial lava pools: spread on a ring around the village or desert temple,
	 * each moved to the nearest chunk clear of river, ocean, beach and swamp biomes, of ground at sea level (a pool
	 * next to water floods) and of other villages.
	 */
	public static ChunkPos[] lavaPoolChunks(long seed, Plan plan, ChunkGenerator generator) {
		return POOL_CHUNKS.computeIfAbsent(seed, s -> choosePoolChunks(s, plan, generator));
	}

	private static ChunkPos[] choosePoolChunks(long seed, Plan plan, ChunkGenerator generator) {
		int radius, min, max; // chunks from the structure: ideal ring, and the disk a pool may move within
		if (plan.type == RankedFilter.OverworldType.VILLAGE) { radius = 5; min = 3; max = 8; } // ~village edge, near the blacksmith
		else if (plan.type == RankedFilter.OverworldType.DESERT_TEMPLE) { radius = 3; min = 2; max = 7; }
		else return new ChunkPos[0];
		double angle = new java.util.Random(seed ^ 0x1A7AL).nextDouble() * Math.PI * 2;
		// other villages nearby (a desert temple's neighbour, a second village): their buildings span ~5 chunks
		List<com.seedfinding.mccore.util.pos.CPos> villages = RankedFilter.villagesNear(seed, plan.structureChunkX, plan.structureChunkZ, max + 6);
		villages.removeIf(v -> v.getX() == plan.structureChunkX && v.getZ() == plan.structureChunkZ);
		ChunkPos[] out = new ChunkPos[3];
		for (int i = 0; i < 3; i++) {
			double a = angle + i * Math.PI * 2 / 3;
			double ix = plan.structureChunkX + Math.cos(a) * radius, iz = plan.structureChunkZ + Math.sin(a) * radius;
			// every chunk of the disk, closest to this pool's ideal spot first (a coast can leave a whole side wet)
			List<ChunkPos> candidates = new ArrayList<>();
			for (int x = plan.structureChunkX - max; x <= plan.structureChunkX + max; x++) {
				for (int z = plan.structureChunkZ - max; z <= plan.structureChunkZ + max; z++) {
					double d = Math.hypot(x - plan.structureChunkX, z - plan.structureChunkZ);
					if (d >= min && d <= max) candidates.add(new ChunkPos(x, z));
				}
			}
			candidates.sort(java.util.Comparator.comparingDouble(c -> Math.hypot(c.x - ix, c.z - iz)));
			for (ChunkPos c : candidates) {
				if (farFromOthers(out, i, c) && villages.stream().noneMatch(v -> Math.hypot(v.getX() - c.x, v.getZ() - c.z) <= 5) && dry(generator, c)) { out[i] = c; break; }
			}
			if (out[i] == null) { // nothing dry within reach: LavaPool picks the least wet spot and walls the water off
				for (ChunkPos c : candidates) if (farFromOthers(out, i, c)) { out[i] = c; break; }
				if (Boolean.getBoolean("rankedfsg.audit")) dev.rankedfsg.RankedFsg.LOG.info("lava pool {}: no dry chunk clear of villages within {} chunks", i, max);
			}
		}
		return out;
	}

	/** Pools at least 3 chunks apart, so they stay three separate pools. */
	private static boolean farFromOthers(ChunkPos[] chosen, int count, ChunkPos c) {
		for (int j = 0; j < count; j++) if (Math.abs(chosen[j].x - c.x) < 3 && Math.abs(chosen[j].z - c.z) < 3) return false;
		return true;
	}

	/** No water biome and no ground at sea level under the area a pool placed from this chunk can cover ({@code LavaPool}: 16 blocks either side). */
	private static boolean dry(ChunkGenerator generator, ChunkPos c) {
		BiomeSource biomes = generator.getBiomeSource();
		for (int dx = -16; dx <= 24; dx += 4) for (int dz = -16; dz <= 24; dz += 4) { // LavaPool's area, on the 4-block biome grid
			int x = (c.x << 4) + dx, z = (c.z << 4) + dz;
			Biome.Category cat = biomes.getBiomeForNoiseGen(x >> 2, 0, z >> 2).getCategory();
			if (cat == Biome.Category.RIVER || cat == Biome.Category.OCEAN || cat == Biome.Category.BEACH || cat == Biome.Category.SWAMP) return false;
			if (dx % 8 == 0 && dz % 8 == 0 && generator.getHeightOnGround(x, z, Heightmap.Type.OCEAN_FLOOR_WG) <= generator.getSeaLevel()) return false;
		}
		return true;
	}
}
