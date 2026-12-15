package dev.rankedfsg.ranked;

import net.minecraft.world.gen.ChunkRandom;

/** Implemented by ChunkRegion: Ranked's per-chunk random for village chest loot seeds. */
public interface ChunkLootSeeds {
	ChunkRandom rankedfsg$lootRandom(int chunkStartX, int chunkStartZ);
}
