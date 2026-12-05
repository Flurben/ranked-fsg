package dev.rankedfsg;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Overworld seed to Nether seed, for worlds this session is about to create. The Nether generator saves its seed
 * in level.dat, so this is only needed until the world exists. Seeds not in the map keep vanilla behaviour.
 */
public final class NetherSeeds {
	private static final Map<Long, Long> PENDING = new ConcurrentHashMap<>();

	private NetherSeeds() {}

	public static void register(long overworldSeed, long netherSeed) {
		PENDING.put(overworldSeed, netherSeed);
	}

	public static long netherFor(long overworldSeed) {
		return PENDING.getOrDefault(overworldSeed, overworldSeed);
	}
}
