package dev.rankedfsg.ranked;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.WorldPlans;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * When the Ranked changes apply. Standardized RNG: in every world while {@code standardize_rng} is on (as Ranked does in
 * all its worlds). World changes (generation, spawning, portals, loot tables): only in worlds with a filtered seed, the
 * private-room defaults of Ranked 6.1.1.
 */
public final class Ranked {
	/** Ranked removes block entities (dungeons, ocean ruin chests, mineshaft chests and spawners) inside this square. */
	public static final int CLEAN_RADIUS = 500;
	/** Ranked's lowerDragonFirstNodeHeight default: dragon node height offsets are 0-15 instead of 0-20. */
	public static final int LOWER_NODE = 5;

	private Ranked() {}

	public static boolean rng() {
		return RankedFsg.standardizeRng;
	}

	public static boolean filtered(MinecraftServer server) {
		return server != null && WorldPlans.get(server.getSaveProperties().getGeneratorOptions().getSeed()) != null;
	}

	public static boolean filtered(World world) {
		return world != null && !world.isClient && filtered(world.getServer());
	}

	public static boolean filtered(WorldAccess world) {
		return world != null && filtered(world.getWorld());
	}

	/** Rules from Ranked's RNG page that also change the world (portals, spawn point, strongholds). */
	public static boolean rngWorld(World world) {
		return rng() && filtered(world);
	}

	public static boolean nearSpawn(int x, int z) {
		return Math.abs(x) < CLEAN_RADIUS && Math.abs(z) < CLEAN_RADIUS;
	}

	/** Spawn reasons Ranked standardizes by position (sheep colour, babies, piglin gear). */
	public static boolean byPosition(SpawnReason reason) {
		return reason == SpawnReason.NATURAL || reason == SpawnReason.CHUNK_GENERATION || reason == SpawnReason.STRUCTURE;
	}
}
