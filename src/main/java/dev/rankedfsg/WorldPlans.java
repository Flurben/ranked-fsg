package dev.rankedfsg;

import dev.rankedfsg.filter.RankedFilter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;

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

	/** Chunks that get one of Ranked's 3 artificial lava pools: a ring around the village or desert temple. */
	public static ChunkPos[] lavaPoolChunks(long seed, Plan plan) {
		double radius;
		if (plan.type == RankedFilter.OverworldType.VILLAGE) radius = 5; // at the village's edge, so within ~8 chunks of the blacksmith
		else if (plan.type == RankedFilter.OverworldType.DESERT_TEMPLE) radius = 3;
		else return new ChunkPos[0];
		double angle = new java.util.Random(seed ^ 0x1A7AL).nextDouble() * Math.PI * 2;
		ChunkPos[] out = new ChunkPos[3];
		for (int i = 0; i < 3; i++) {
			double a = angle + i * Math.PI * 2 / 3;
			out[i] = new ChunkPos(plan.structureChunkX + (int) Math.round(Math.cos(a) * radius),
				plan.structureChunkZ + (int) Math.round(Math.sin(a) * radius));
		}
		return out;
	}
}
